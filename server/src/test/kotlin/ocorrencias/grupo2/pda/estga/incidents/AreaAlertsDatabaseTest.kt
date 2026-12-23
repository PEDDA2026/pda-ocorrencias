package ocorrencias.grupo2.pda.estga.incidents

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import ocorrencias.grupo2.pda.estga.api.AlertAreaRequest
import ocorrencias.grupo2.pda.estga.api.CreateIncidentRequest
import ocorrencias.grupo2.pda.estga.api.EntityAreaRequest
import ocorrencias.grupo2.pda.estga.api.NotificationDto
import ocorrencias.grupo2.pda.estga.api.SaveEntityRequest
import ocorrencias.grupo2.pda.estga.api.TransitionIncidentRequest
import ocorrencias.grupo2.pda.estga.api.UpdateIncidentRequest
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.bd.CreatedIncident
import ocorrencias.grupo2.pda.estga.bd.createIncident
import ocorrencias.grupo2.pda.estga.bd.editEntity
import ocorrencias.grupo2.pda.estga.bd.entityIncidentCounts
import ocorrencias.grupo2.pda.estga.bd.followArea
import ocorrencias.grupo2.pda.estga.bd.incidentPage
import ocorrencias.grupo2.pda.estga.bd.notifications
import ocorrencias.grupo2.pda.estga.bd.transitionIncident
import ocorrencias.grupo2.pda.estga.bd.updateIncident
import ocorrencias.grupo2.pda.estga.repositories.IncidentScope
import org.postgresql.util.PSQLException
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Who is alerted about a new incident and which entities it is routed to (PEDDA-20). */
class AreaAlertsDatabaseTest {

    @Test
    fun `follower of the freguesia gets one unread alert with the place of the incident`() = withIncidentFixture { fx ->
        val followerId = fx.newFollower()

        val created = fx.create()

        assertEquals(CreatedIncident(created.id, notifiedUserIds = listOf(followerId)), created)
        val alert = fx.bd.notifications(followerId).single()
        assertEquals(
            NotificationDto(
                id = alert.id,
                incidentId = created.id,
                type = "INCIDENT_ALERT",
                message = "Nova ocorrência numa área que segues.",
                isRead = false,
                createdAt = alert.createdAt,
                incidentTitle = "Ocorrência ${fx.unique}",
                freguesiaName = "Glória e Vera Cruz",
                concelhoName = "Aveiro",
            ),
            alert,
        )
    }

    @Test
    fun `author, other freguesias and blocked or deleted accounts are not alerted`() = withIncidentFixture { fx ->
        val followerId = fx.newFollower()
        val elsewhereId = fx.newFollower(OTHER_FREGUESIA)
        val blockedId = fx.newFollower()
        fx.update("UPDATE users SET is_blocked = true WHERE id = ?", blockedId)
        // Only marked, so the followed area is still there and the rule itself is tested.
        val deletedId = fx.newFollower()
        fx.update("UPDATE users SET is_deleted = true WHERE id = ?", deletedId)
        fx.bd.followArea(fx.authorId, AlertAreaRequest.TYPE_FREGUESIA, FREGUESIA)

        assertEquals(listOf(followerId), fx.create().notifiedUserIds)

        for (userId in listOf(fx.authorId, elsewhereId, blockedId, deletedId)) {
            assertEquals(emptyList(), fx.bd.notifications(userId), "user $userId")
        }
    }

    @Test
    fun `repeated submission alerts nobody again`() = withIncidentFixture { fx ->
        val followerId = fx.newFollower()
        val clientId = UUID.randomUUID().toString()

        val first = fx.create(clientId = clientId)
        val second = fx.create(clientId = clientId)

        assertEquals(listOf(followerId), first.notifiedUserIds)
        assertEquals(CreatedIncident(first.id, isRepeated = true), second)
        assertEquals(listOf<Int?>(first.id), fx.alertedIncidents(followerId))
    }

    @Test
    fun `simultaneous submissions with the same id alert each follower once`() = withIncidentFixture { fx ->
        val followerIds = listOf(fx.newFollower(), fx.newFollower())
        val clientId = UUID.randomUUID().toString()

        val created = coroutineScope {
            (1..8).map { async(Dispatchers.IO) { fx.create(clientId = clientId) } }.awaitAll()
        }

        assertEquals(listOf(followerIds), created.map { it.notifiedUserIds }.filter { it.isNotEmpty() })
        for (followerId in followerIds) {
            assertEquals(listOf<Int?>(created.first().id), fx.alertedIncidents(followerId))
        }
    }

    @Test
    fun `incident without freguesia is created and alerts nobody`() = withIncidentFixture { fx ->
        val followerId = fx.newFollower()

        val created = fx.create(freguesiaId = null)

        assertEquals(CreatedIncident(created.id), created)
        assertEquals(emptyList(), fx.alertedIncidents(followerId))
    }

    @Test
    fun `failed creation leaves neither the incident nor its alerts`() = withIncidentFixture { fx ->
        val existing = fx.create(photos = listOf(fx.photo(1)))
        val followerId = fx.newFollower()
        val incidentsBefore = fx.authorIncidentCount()

        val error = assertFailsWith<PSQLException> { fx.create(photos = listOf(fx.photo(1))) }

        assertEquals("23505", error.sqlState)
        assertEquals(incidentsBefore, fx.authorIncidentCount())
        assertEquals(emptyList(), existing.notifiedUserIds)
        assertEquals(emptyList(), fx.alertedIncidents(followerId))
    }

    @Test
    fun `editing the incident changes the entities that see it and alerts nobody`() = withIncidentFixture { fx ->
        val (pothole, danger) = fx.routingCategories()
        fx.setScope(fx.entityId, FREGUESIA, pothole)
        fx.setScope(fx.otherEntityId, OTHER_FREGUESIA, danger)
        val followerId = fx.newFollower()
        val newPlaceFollowerId = fx.newFollower(OTHER_FREGUESIA)
        val id = fx.create(categoryIds = listOf(pothole)).id
        assertEquals(listOf(fx.entityId), fx.entitiesSeeing(id))

        fx.bd.updateIncident(id, fx.authorId, UpdateIncidentRequest(categoryIds = listOf(danger)), null)
        assertEquals(emptyList(), fx.entitiesSeeing(id))

        fx.bd.updateIncident(id, fx.authorId, UpdateIncidentRequest(x = -8.6, y = 40.6), OTHER_FREGUESIA)
        assertEquals(listOf(fx.otherEntityId), fx.entitiesSeeing(id))

        assertEquals(listOf<Int?>(id), fx.alertedIncidents(followerId))
        assertEquals(emptyList(), fx.alertedIncidents(newPlaceFollowerId))
    }

    @Test
    fun `alerts of a hidden incident are only listed to its author`() = withIncidentFixture { fx ->
        val followerId = fx.newFollower()
        val visibleId = fx.create().id
        val hiddenId = fx.create().id
        fx.update(
            "INSERT INTO notification (user_id, incident_id, type, message) VALUES (?, ?, 'INCIDENT_RESPONSE', 'Resposta')",
            fx.authorId,
            hiddenId,
        )
        assertEquals(setOf<Int?>(visibleId, hiddenId), fx.alertedIncidents(followerId).toSet())

        fx.update("UPDATE incident SET is_hidden = true WHERE id = ?", hiddenId)

        // The hidden one is newer: it must not use up the limit either.
        assertEquals(listOf<Int?>(visibleId), fx.bd.notifications(followerId, limit = 1).map { it.incidentId })
        assertEquals(listOf<Int?>(visibleId), fx.alertedIncidents(followerId))
        assertEquals(
            listOf<Pair<Int?, String?>>(hiddenId to "Ocorrência ${fx.unique}"),
            fx.bd.notifications(fx.authorId).map { it.incidentId to it.incidentTitle },
        )
    }

    @Test
    fun `incident reaches once every entity with its freguesia and one of its categories`() = withIncidentFixture { fx ->
        val (pothole, danger) = fx.routingCategories()
        val categories = listOf(pothole, danger)
        fx.setScope(fx.entityId, FREGUESIA, pothole, danger)
        fx.setScope(fx.otherEntityId, FREGUESIA, danger)

        val id = fx.create(categoryIds = categories).id
        val outsideId = fx.create(freguesiaId = null, categoryIds = categories).id

        assertEquals(listOf(fx.entityId, fx.otherEntityId), fx.entitiesSeeing(id))
        assertEquals(emptyList(), fx.entitiesSeeing(outsideId))

        // Right category in another freguesia, and right freguesia with another category.
        fx.setScope(fx.entityId, OTHER_FREGUESIA, pothole, danger)
        fx.setScope(fx.otherEntityId, FREGUESIA, fx.otherCategory())
        assertEquals(emptyList(), fx.entitiesSeeing(id))

        // Routing is calculated, so incidents created before the change are included.
        fx.setScope(fx.entityId, FREGUESIA, pothole)
        assertEquals(listOf(fx.entityId), fx.entitiesSeeing(id))
    }

    @Test
    fun `every entity with a technician keeps seeing the incident after losing its area and category`() = withIncidentFixture { fx ->
        val (pothole, danger) = fx.routingCategories()
        fx.setScope(fx.entityId, FREGUESIA, pothole)
        fx.setScope(fx.otherEntityId, FREGUESIA, pothole)
        val takenId = fx.create(categoryIds = listOf(pothole)).id
        val untakenId = fx.create(categoryIds = listOf(pothole)).id
        fx.bd.transitionIncident(
            takenId,
            fx.managerId,
            TransitionIncidentRequest("TÉCNICO ATRIBUÍDO", fx.technicianId),
        )
        fx.bd.transitionIncident(
            takenId,
            fx.otherManagerId,
            TransitionIncidentRequest("TÉCNICO ATRIBUÍDO", fx.otherTechnicianId),
        )
        assertEquals(listOf(fx.entityId, fx.otherEntityId), fx.entitiesSeeing(takenId))

        fx.setScope(fx.entityId, OTHER_FREGUESIA, danger)

        assertEquals(listOf(fx.entityId, fx.otherEntityId), fx.entitiesSeeing(takenId))
        assertEquals(listOf(fx.otherEntityId), fx.entitiesSeeing(untakenId))
        assertEquals(1L, fx.assignedCount(fx.entityId))

        fx.setScope(fx.otherEntityId, OTHER_FREGUESIA, danger)

        assertEquals(listOf(fx.entityId, fx.otherEntityId), fx.entitiesSeeing(takenId))
        assertEquals(emptyList(), fx.entitiesSeeing(untakenId))
        assertEquals(1L, fx.assignedCount(fx.otherEntityId))
    }

    private suspend fun IncidentFixture.newFollower(freguesiaId: String = FREGUESIA): Int =
        newUser(Roles.CITIZEN).also { bd.followArea(it, AlertAreaRequest.TYPE_FREGUESIA, freguesiaId) }

    private suspend fun IncidentFixture.create(
        freguesiaId: String? = FREGUESIA,
        categoryIds: List<Int>? = null,
        clientId: String? = null,
        photos: List<String> = emptyList(),
    ): CreatedIncident = bd.createIncident(
        userId = authorId,
        request = CreateIncidentRequest(
            title = "Ocorrência $unique",
            x = -8.6575,
            y = 40.6305,
            categoryIds = categoryIds ?: listOf(otherCategory()),
            clientId = clientId,
        ),
        freguesiaId = freguesiaId,
        photos = photos,
    )

    private suspend fun IncidentFixture.alertedIncidents(userId: Int): List<Int?> =
        bd.notifications(userId).map { it.incidentId }

    private suspend fun IncidentFixture.authorIncidentCount(): Int =
        bd.executarSelect("SELECT count(*) FROM incident WHERE reporter_user_id = ?", authorId) { it.getInt(1) }.single()

    private suspend fun IncidentFixture.categoryId(name: String): Int =
        bd.executarSelect("SELECT id FROM category WHERE category LIKE ?", "%$name") { it.getInt("id") }.single()

    private suspend fun IncidentFixture.routingCategories(): Pair<Int, Int> =
        categoryId("Buraco na via pública") to categoryId("Perigo na Via")

    private suspend fun IncidentFixture.otherCategory(): Int = categoryId("Queda de Árvore")

    private suspend fun IncidentFixture.setScope(entityId: Int, freguesiaId: String, vararg categoryIds: Int) =
        bd.editEntity(
            entityId,
            SaveEntityRequest(
                name = "Entidade $unique-$entityId",
                categoryIds = categoryIds.toList(),
                areas = listOf(EntityAreaRequest("FREGUESIA", freguesiaId)),
            ),
        )

    /** The fixture entities whose listing has the incident; one that lists it twice appears twice. */
    private suspend fun IncidentFixture.entitiesSeeing(incidentId: Int): List<Int> =
        listOf(entityId, otherEntityId).flatMap { entity ->
            bd.incidentPage(IncidentScope.ForEntity(entity), IncidentFilter(text = unique), pageSize = 50)
                .items.filter { it.id == incidentId }.map { entity }
        }

    private suspend fun IncidentFixture.assignedCount(entityId: Int): Long =
        bd.entityIncidentCounts(entityId).single { it.state == "TÉCNICO ATRIBUÍDO" }.total

    private companion object {
        /** Glória e Vera Cruz, the freguesia of (40.6305, -8.6575). */
        const val FREGUESIA = "010517"

        /** Aguada de Cima. */
        const val OTHER_FREGUESIA = "010103"
    }
}
