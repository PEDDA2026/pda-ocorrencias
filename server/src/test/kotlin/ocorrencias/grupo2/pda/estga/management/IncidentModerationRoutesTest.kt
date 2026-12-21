package ocorrencias.grupo2.pda.estga.management

import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import ocorrencias.grupo2.pda.estga.api.ManagedIncidentDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.bd.PageRequest
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.push.PushEvent
import ocorrencias.grupo2.pda.estga.repositories.IncidentModeration
import ocorrencias.grupo2.pda.estga.repositories.ModerationFilter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IncidentModerationRoutesTest {
    private val filters = mutableListOf<ModerationFilter>()
    private val removed = mutableListOf<Int>()
    private val restored = mutableListOf<Int>()
    private val pushes = mutableListOf<PushEvent>()
    private var removeError: ErroNegocio? = null

    private val fake = object : IncidentModeration {
        override suspend fun list(filter: ModerationFilter, request: PageRequest): Page<ManagedIncidentDto> {
            filters += filter
            return Page(emptyList(), 0, request.page, request.pageSize, false)
        }

        override suspend fun remove(incidentId: Int): Int {
            removeError?.let { throw it }
            removed += incidentId
            return CITIZEN_ID
        }

        override suspend fun restore(incidentId: Int) {
            restored += incidentId
        }
    }

    private fun test(
        publishPush: (PushEvent) -> Unit = { pushes += it },
        block: suspend ManagementClient.() -> Unit,
    ) = managementRoutesTest(
        configure = { jwt, accounts ->
            module(
                jwtService = jwt,
                accountsRepository = accounts,
                incidentModeration = fake,
                publishPush = publishPush,
            )
        },
        block = block,
    )

    @Test
    fun `only platform managers are accepted`() = test {
        assertOnlyPlatformManagers(
            HttpMethod.Get to "/management/incidents",
            HttpMethod.Post to "/management/incidents/7/removal",
            HttpMethod.Delete to "/management/incidents/7/removal",
        )
        assertTrue(filters.isEmpty() && removed.isEmpty() && restored.isEmpty())
    }

    @Test
    fun `filters are passed on and none means every incident`() = test {
        get("/management/incidents")
        get("/management/incidents?q=&removed=&flagged=&freguesiaId=")
        get("/management/incidents?q=poste&removed=true&flagged=true&freguesiaId=010103")
        get("/management/incidents?removed=false&flagged=false&freguesiaId=%090101AA%09")
        assertEquals(
            listOf(
                ModerationFilter(),
                ModerationFilter(),
                ModerationFilter("poste", isRemoved = true, onlyFlagged = true, freguesiaId = "010103"),
                ModerationFilter(isRemoved = false, freguesiaId = "0101AA"),
            ),
            filters.toList(),
        )
    }

    @Test
    fun `malformed filter query parameters are rejected with 400`() = test {
        val invalidQueries = listOf(
            "removed=invalid",
            "removed=1",
            "removed=TRUE",
            "removed=yes",
            "flagged=invalid",
            "flagged=1",
            "flagged=TRUE",
            "flagged=yes",
            "freguesiaId=not-a-dicofre",
            "freguesiaId=010103999",
            "freguesiaId=123",
            "freguesiaId=0101ab",
        )
        for (query in invalidQueries) {
            get("/management/incidents?$query").assertError(HttpStatusCode.BadRequest)
        }
        assertTrue(filters.isEmpty())
    }

    @Test
    fun `removing notifies the author and restoring does not`() = test {
        assertEquals(HttpStatusCode.NoContent, post("/management/incidents/7/removal").status)
        assertEquals(HttpStatusCode.NoContent, delete("/management/incidents/7/removal").status)
        assertEquals(listOf(7), removed.toList())
        assertEquals(listOf(7), restored.toList())
        assertEquals(
            listOf(PushEvent(listOf(CITIZEN_ID), 7, "A sua ocorrência foi removida pela gestão da plataforma.")),
            pushes.toList(),
        )
    }

    @Test
    fun `a rejected removal sends no push`() = test {
        removeError = ErroNegocio(HttpStatusCode.Conflict, "A ocorrência já está removida.")
        post("/management/incidents/7/removal").assertError(HttpStatusCode.Conflict)
        assertTrue(pushes.isEmpty())
    }

    @Test
    fun `a push failure does not fail the removal`() = test(publishPush = { error("Push indisponível.") }) {
        assertEquals(HttpStatusCode.NoContent, post("/management/incidents/7/removal").status)
        assertEquals(listOf(7), removed.toList())
    }

    @Test
    fun `an invalid id is rejected with 400`() = test {
        for (id in listOf("abc", "0")) {
            post("/management/incidents/$id/removal").assertError(HttpStatusCode.BadRequest)
            delete("/management/incidents/$id/removal").assertError(HttpStatusCode.BadRequest)
        }
        assertTrue(removed.isEmpty() && restored.isEmpty())
    }
}
