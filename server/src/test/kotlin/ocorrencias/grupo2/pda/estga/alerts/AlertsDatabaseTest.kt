package ocorrencias.grupo2.pda.estga.alerts

import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.api.AlertAreaDto
import ocorrencias.grupo2.pda.estga.api.AlertAreaRequest
import ocorrencias.grupo2.pda.estga.api.LoginResponse
import ocorrencias.grupo2.pda.estga.api.NotificationDto
import ocorrencias.grupo2.pda.estga.api.RegisterRequest
import ocorrencias.grupo2.pda.estga.auth.JwtService
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.bd.BaseDados
import ocorrencias.grupo2.pda.estga.bd.DbConfig
import ocorrencias.grupo2.pda.estga.bd.Migracoes
import ocorrencias.grupo2.pda.estga.bd.alertAreas
import ocorrencias.grupo2.pda.estga.bd.followArea
import ocorrencias.grupo2.pda.estga.bd.markNotificationRead
import ocorrencias.grupo2.pda.estga.bd.unfollowArea
import ocorrencias.grupo2.pda.estga.comum.PasswordHasher
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.repositories.AccountsRepository
import org.junit.Assume.assumeTrue
import org.postgresql.util.PSQLException
import java.time.OffsetDateTime
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class AlertsDatabaseTest {

    private val jwtService = JwtService(
        secret = "test-secret-for-alerts-database",
        issuer = "incidents-api",
        audience = "incidents-app",
    )

    @Test
    fun followConcelhoExpandsToFreguesiasIsIdempotentAndUnfollowRemovesThem() = withTestDb { bd, config ->
        Migracoes.migrar(bd)
        val suffix = UUID.randomUUID()
        val email = "alertas.$suffix@example.pt"
        val createdUserIds = mutableListOf<Int>()

        try {
            val (concelhoId, expectedFreguesias) = bd.executarSelect(
                """
                SELECT f.concelho_id, COUNT(*) AS total
                FROM freguesia f
                GROUP BY f.concelho_id
                HAVING COUNT(*) > 1
                ORDER BY COUNT(*) ASC, f.concelho_id ASC
                LIMIT 1
                """.trimIndent()
            ) { rs -> rs.getString(1).trim() to rs.getInt(2) }.single()

            assertTrue(expectedFreguesias > 1)

            testApplication {
                application {
                    module(
                        versaoEsquema = 1,
                        bd = bd,
                        jwtService = jwtService,
                        accountsRepository = AccountsRepository(bd),
                    )
                }

                val reg = registerCitizen(client, "Cidadão Alertas", email)
                createdUserIds += reg.user.id

                // Seguir um concelho cria uma linha por freguesia
                val followFirst = client.post("/contas/eu/areas-alerta") {
                    bearerAuth(reg.token)
                    contentType(ContentType.Application.Json)
                    setBody(Json.encodeToString(AlertAreaRequest("CONCELHO", concelhoId)))
                }
                assertEquals(HttpStatusCode.NoContent, followFirst.status)

                val listAfterFirst = client.get("/contas/eu/areas-alerta") { bearerAuth(reg.token) }
                assertEquals(HttpStatusCode.OK, listAfterFirst.status)
                val areasFirst = Json.decodeFromString<List<AlertAreaDto>>(listAfterFirst.bodyAsText())
                assertEquals(expectedFreguesias, areasFirst.size)
                assertTrue(areasFirst.all { it.concelhoId == concelhoId })

                // Seguir outra vez não duplica
                val followAgain = client.post("/contas/eu/areas-alerta") {
                    bearerAuth(reg.token)
                    contentType(ContentType.Application.Json)
                    setBody(Json.encodeToString(AlertAreaRequest("CONCELHO", concelhoId)))
                }
                assertEquals(HttpStatusCode.NoContent, followAgain.status)

                val countInDb = bd.executarSelect(
                    "SELECT COUNT(*) FROM notification_place WHERE user_id = ?",
                    reg.user.id,
                ) { rs -> rs.getInt(1) }.single()
                assertEquals(expectedFreguesias, countInDb)

                // Deixar remove todas as freguesias desse concelho
                val unfollow = client.delete("/contas/eu/areas-alerta") {
                    bearerAuth(reg.token)
                    parameter("type", "CONCELHO")
                    parameter("areaId", concelhoId)
                }
                assertEquals(HttpStatusCode.NoContent, unfollow.status)

                val listAfterUnfollow = client.get("/contas/eu/areas-alerta") { bearerAuth(reg.token) }
                val areasAfterUnfollow = Json.decodeFromString<List<AlertAreaDto>>(listAfterUnfollow.bodyAsText())
                assertTrue(areasAfterUnfollow.isEmpty())

                // Deixar uma área que não se segue não dá erro
                val unfollowAgain = client.delete("/contas/eu/areas-alerta") {
                    bearerAuth(reg.token)
                    parameter("type", "CONCELHO")
                    parameter("areaId", concelhoId)
                }
                assertEquals(HttpStatusCode.NoContent, unfollowAgain.status)

                // Área inexistente → 404 (PD404)
                val missingArea = client.post("/contas/eu/areas-alerta") {
                    bearerAuth(reg.token)
                    contentType(ContentType.Application.Json)
                    setBody(Json.encodeToString(AlertAreaRequest("CONCELHO", "9999")))
                }
                assertEquals(HttpStatusCode.NotFound, missingArea.status)
            }
        } finally {
            cleanupUsers(config, createdUserIds)
        }
    }

    @Test
    fun technicianOrManagerFollowingAreaRaisesPD403() = withTestDb { bd, config ->
        Migracoes.migrar(bd)
        val suffix = UUID.randomUUID()
        val createdUserIds = mutableListOf<Int>()
        var entityId: Int? = null

        try {
            val concelhoId = bd.executarSelect(
                "SELECT id FROM concelho ORDER BY id LIMIT 1"
            ) { rs -> rs.getString(1).trim() }.single()

            entityId = bd.executarSelect(
                "INSERT INTO entity (name, is_blocked) VALUES (?, false) RETURNING id",
                "Entidade Teste Alertas $suffix",
            ) { rs -> rs.getInt(1) }.single()

            val hash = PasswordHasher.hash("SecurePassword123!")

            val techId = bd.executarSelect(
                """
                INSERT INTO users (name, email, password, entity_id, role_id)
                VALUES (?, ?, ?, ?, (SELECT id FROM roles WHERE role = ?))
                RETURNING id
                """.trimIndent(),
                "Técnico Alertas",
                "tech.alertas.$suffix@example.pt",
                hash,
                entityId,
                Roles.TECHNICIAN,
            ) { rs -> rs.getInt(1) }.single()
            createdUserIds += techId

            val managerId = bd.executarSelect(
                """
                INSERT INTO users (name, email, password, entity_id, role_id)
                VALUES (?, ?, ?, ?, (SELECT id FROM roles WHERE role = ?))
                RETURNING id
                """.trimIndent(),
                "Gestor Alertas",
                "gestor.alertas.$suffix@example.pt",
                hash,
                entityId,
                Roles.ENTITY_MANAGER,
            ) { rs -> rs.getInt(1) }.single()
            createdUserIds += managerId

            // Chamadas diretas às procedures/funções da BD → PD403
            for (nonCitizenId in listOf(techId, managerId)) {
                val followErr = assertFailsWith<PSQLException> {
                    bd.followArea(nonCitizenId, "CONCELHO", concelhoId)
                }
                assertEquals("PD403", followErr.sqlState)

                val unfollowErr = assertFailsWith<PSQLException> {
                    bd.unfollowArea(nonCitizenId, "CONCELHO", concelhoId)
                }
                assertEquals("PD403", unfollowErr.sqlState)

                val listErr = assertFailsWith<PSQLException> {
                    bd.alertAreas(nonCitizenId)
                }
                assertEquals("PD403", listErr.sqlState)
            }

            // Via HTTP → 403
            testApplication {
                application {
                    module(
                        versaoEsquema = 1,
                        bd = bd,
                        jwtService = jwtService,
                        accountsRepository = AccountsRepository(bd),
                    )
                }

                val res = client.post("/contas/eu/areas-alerta") {
                    bearerAuth(jwtService.generateToken(techId))
                    contentType(ContentType.Application.Json)
                    setBody(Json.encodeToString(AlertAreaRequest("CONCELHO", concelhoId)))
                }
                assertEquals(HttpStatusCode.Forbidden, res.status)
            }
        } finally {
            cleanupUsers(config, createdUserIds)
            entityId?.let { id ->
                config.openConnection().use { conn ->
                    conn.prepareStatement("DELETE FROM entity WHERE id = ?").use { stmt ->
                        stmt.setInt(1, id)
                        stmt.executeUpdate()
                    }
                }
            }
        }
    }

    @Test
    fun notificationsSinceFilterAndMarkReadOwnershipPD404() = withTestDb { bd, config ->
        Migracoes.migrar(bd)
        val suffix = UUID.randomUUID()
        val createdUserIds = mutableListOf<Int>()

        try {
            testApplication {
                application {
                    module(
                        versaoEsquema = 1,
                        bd = bd,
                        jwtService = jwtService,
                        accountsRepository = AccountsRepository(bd),
                    )
                }

                val regA = registerCitizen(client, "Notif A", "notif.a.$suffix@example.pt")
                val regB = registerCitizen(client, "Notif B", "notif.b.$suffix@example.pt")
                createdUserIds += listOf(regA.user.id, regB.user.id)

                val t1 = OffsetDateTime.parse("2026-12-10T10:00:00Z")
                val t2 = OffsetDateTime.parse("2026-12-11T10:00:00Z")
                val t3 = OffsetDateTime.parse("2026-12-12T10:00:00Z")

                val n1 = insertNotification(config, regA.user.id, "Alerta antigo", t1)
                val n2 = insertNotification(config, regA.user.id, "Alerta médio", t2)
                val n3 = insertNotification(config, regA.user.id, "Alerta recente", t3)
                val nOther = insertNotification(config, regB.user.id, "Alerta de B", t3)

                // Todas as notificações de A, ordenadas das mais recentes para as mais antigas
                val allRes = client.get("/notificacoes") { bearerAuth(regA.token) }
                assertEquals(HttpStatusCode.OK, allRes.status)
                val all = Json.decodeFromString<List<NotificationDto>>(allRes.bodyAsText())
                assertEquals(listOf(n3, n2, n1), all.map { it.id })

                // ?limite=2 devolve apenas as 2 mais recentes
                val limitedRes = client.get("/notificacoes") {
                    bearerAuth(regA.token)
                    parameter("limite", "2")
                }
                val limited = Json.decodeFromString<List<NotificationDto>>(limitedRes.bodyAsText())
                assertEquals(listOf(n3, n2), limited.map { it.id })

                // ?desde=t1 só devolve as posteriores (t3, t2)
                val sinceRes = client.get("/notificacoes") {
                    bearerAuth(regA.token)
                    parameter("desde", t1.toInstant().toString())
                }
                assertEquals(HttpStatusCode.OK, sinceRes.status)
                val sinceItems = Json.decodeFromString<List<NotificationDto>>(sinceRes.bodyAsText())
                assertEquals(listOf(n3, n2), sinceItems.map { it.id })

                // Marcar como lida (aceita {"lida": true})
                val markRes = client.patch("/notificacoes/$n2") {
                    bearerAuth(regA.token)
                    contentType(ContentType.Application.Json)
                    setBody("""{"lida": true}""")
                }
                assertEquals(HttpStatusCode.NoContent, markRes.status)

                val afterMark = Json.decodeFromString<List<NotificationDto>>(
                    client.get("/notificacoes") { bearerAuth(regA.token) }.bodyAsText()
                )
                assertEquals(true, afterMark.first { it.id == n2 }.isRead)
                assertEquals(false, afterMark.first { it.id == n3 }.isRead)

                // Notificação de outro utilizador → HTTP 404 e SQL PD404
                val otherHttpRes = client.patch("/notificacoes/$nOther") {
                    bearerAuth(regA.token)
                    contentType(ContentType.Application.Json)
                    setBody("""{"lida": true}""")
                }
                assertEquals(HttpStatusCode.NotFound, otherHttpRes.status)

                val sqlError = assertFailsWith<PSQLException> {
                    bd.markNotificationRead(regA.user.id, nOther, true)
                }
                assertEquals("PD404", sqlError.sqlState)
            }
        } finally {
            cleanupUsers(config, createdUserIds)
        }
    }

    private suspend fun registerCitizen(
        client: HttpClient,
        name: String,
        email: String,
    ): LoginResponse {
        val response = client.post("/contas") {
            contentType(ContentType.Application.Json)
            setBody(Json.encodeToString(RegisterRequest(name, email, "SecurePassword123!")))
        }
        assertEquals(HttpStatusCode.Created, response.status)
        return Json.decodeFromString(response.bodyAsText())
    }

    private fun insertNotification(
        config: DbConfig,
        userId: Int,
        message: String,
        createdAt: OffsetDateTime,
    ): Int =
        config.openConnection().use { conn ->
            conn.prepareStatement(
                """
                INSERT INTO notification (user_id, message, created_at)
                VALUES (?, ?, ?)
                RETURNING id
                """.trimIndent()
            ).use { stmt ->
                stmt.setInt(1, userId)
                stmt.setString(2, message)
                stmt.setObject(3, createdAt)
                stmt.executeQuery().use { rs ->
                    rs.next()
                    rs.getInt(1)
                }
            }
        }

    private fun loadAvailableTestConfig(): DbConfig {
        val baseConfig = runCatching { DbConfig.load() }.getOrNull()
        assumeTrue("Ficheiro .env não encontrado — a ignorar testes de integração à BD.", baseConfig != null)

        val testConfig = baseConfig!!.copy(schema = "teste")
        val reachable = runCatching {
            testConfig.openConnection().use { conn ->
                conn.createStatement().use { stmt ->
                    stmt.execute("CREATE SCHEMA IF NOT EXISTS teste")
                }
            }
            true
        }.getOrElse { false }
        assumeTrue("BD inacessível — a ignorar testes de integração.", reachable)
        return testConfig
    }

    private fun withTestDb(block: suspend (BaseDados, DbConfig) -> Unit) {
        val config = loadAvailableTestConfig()
        BaseDados.ligar(config, maximoLigacoes = 4).use { bd ->
            runBlocking {
                block(bd, config)
            }
        }
    }

    private fun cleanupUsers(config: DbConfig, userIds: List<Int>) {
        if (userIds.isEmpty()) return
        config.openConnection().use { conn ->
            conn.prepareStatement("DELETE FROM users WHERE id = ?").use { stmt ->
                for (id in userIds) {
                    stmt.setInt(1, id)
                    stmt.executeUpdate()
                }
            }
        }
    }
}
