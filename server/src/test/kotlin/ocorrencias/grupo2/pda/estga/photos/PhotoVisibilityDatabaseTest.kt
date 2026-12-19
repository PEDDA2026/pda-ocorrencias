package ocorrencias.grupo2.pda.estga.photos

import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.statement.readRawBytes
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.runBlocking
import ocorrencias.grupo2.pda.estga.api.CreateIncidentRequest
import ocorrencias.grupo2.pda.estga.auth.JwtService
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.bd.BaseDados
import ocorrencias.grupo2.pda.estga.bd.DbConfig
import ocorrencias.grupo2.pda.estga.bd.Migracoes
import ocorrencias.grupo2.pda.estga.bd.createIncident
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.repositories.AccountsRepository
import ocorrencias.grupo2.pda.estga.repositories.DatabasePhotoVisibilityLookup
import org.junit.Assume.assumeTrue
import java.nio.file.Files
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class PhotoVisibilityDatabaseTest {

    private val jpegBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte())

    @Test
    fun `photos of a visible incident are public`() = withFixture { fx ->
        for (photo in fx.photos) {
            fx.assertVisible(true, photo, userId = null)
            for (userId in fx.outsiderIds) fx.assertVisible(true, photo, userId)
        }
    }

    @Test
    fun `hiding an incident immediately restricts its photos to the author and platform manager`() = withFixture { fx ->
        for (photo in fx.photos) fx.assertVisible(true, photo, userId = null)

        fx.hideIncident()

        for (photo in fx.photos) {
            fx.assertVisible(false, photo, userId = null)
            for (userId in fx.outsiderIds) fx.assertVisible(false, photo, userId)
            fx.assertVisible(true, photo, fx.authorId)
            fx.assertVisible(true, photo, fx.managerId)
        }
    }

    @Test
    fun `unknown photo is not visible even to the platform manager`() = withFixture { fx ->
        fx.assertVisible(false, "unknown-${fx.incidentPhoto}", userId = null)
        fx.assertVisible(false, "unknown-${fx.incidentPhoto}", fx.managerId)
    }

    @Test
    fun `photo route follows the visibility stored in the database`() = withFixture { fx ->
        val jwtService = JwtService("photo-visibility-test-secret", "incidents-api", "incidents-app")

        testApplication {
            // No photoVisibilityLookup: this covers the default wiring.
            application {
                module(
                    bd = fx.bd,
                    photosStorage = fx.storage,
                    jwtService = jwtService,
                    accountsRepository = AccountsRepository(fx.bd),
                )
            }
            suspend fun getPhoto(userId: Int? = null) = client.get("/photos/${fx.incidentPhoto}") {
                userId?.let { bearerAuth(jwtService.generateToken(it)) }
            }

            val visible = getPhoto()
            assertEquals(HttpStatusCode.OK, visible.status)
            assertContentEquals(jpegBytes, visible.readRawBytes())

            fx.hideIncident()
            assertEquals(HttpStatusCode.NotFound, getPhoto().status)
            assertEquals(HttpStatusCode.OK, getPhoto(fx.authorId).status)

            execUpdate(fx.bd, "UPDATE users SET is_blocked = true WHERE id = ?", fx.authorId)
            assertEquals(HttpStatusCode.Forbidden, getPhoto(fx.authorId).status)
        }
    }

    private inner class Fixture(
        val bd: BaseDados,
        val storage: PhotosStorage,
        val authorId: Int,
        val managerId: Int,
        val outsiderIds: List<Int>,
        val incidentId: Int,
        val incidentPhoto: String,
        responsePhotos: List<String>,
    ) {
        private val lookup = DatabasePhotoVisibilityLookup(bd)

        val photos = responsePhotos + incidentPhoto

        fun hideIncident() = execUpdate(bd, "UPDATE incident SET is_hidden = true WHERE id = ?", incidentId)

        suspend fun assertVisible(expected: Boolean, photo: String, userId: Int?) =
            assertEquals(expected, lookup.isVisible(photo, userId), "photo=$photo userId=$userId")
    }

    private fun withFixture(block: suspend (Fixture) -> Unit) {
        val baseConfig = runCatching { DbConfig.load() }.getOrNull()
        assumeTrue("Ficheiro .env não encontrado — a ignorar testes de integração à BD.", baseConfig != null)

        val testConfig = baseConfig!!.copy(schema = "teste")
        val reachable = runCatching {
            testConfig.openConnection().use { conn ->
                conn.createStatement().use { it.execute("CREATE SCHEMA IF NOT EXISTS teste") }
            }
            true
        }.getOrElse { false }
        assumeTrue("BD inacessível — a ignorar testes de integração.", reachable)

        BaseDados.ligar(testConfig, maximoLigacoes = 4).use { bd ->
            runBlocking {
                Migracoes.migrar(bd)
                val categoryId = bd.executarSelect("SELECT id FROM category ORDER BY id LIMIT 1") { it.getInt("id") }
                    .firstOrNull()
                assumeTrue("É necessária pelo menos 1 categoria para o teste.", categoryId != null)

                val entityId = bd.executarSelect(
                    "INSERT INTO entity (name) VALUES (?) RETURNING id",
                    "Entidade ${UUID.randomUUID()}",
                ) { it.getInt("id") }.single()
                val tempDir = Files.createTempDirectory("pda-photo-visibility-test")
                val userIds = mutableListOf<Int>()
                try {
                    val storage = PhotosStorage(photosDir = tempDir)
                    val authorId = insertUser(bd, Roles.CITIZEN).also(userIds::add)
                    val otherCitizenId = insertUser(bd, Roles.CITIZEN).also(userIds::add)
                    val managerId = insertUser(bd, Roles.PLATFORM_MANAGER).also(userIds::add)
                    val technicianId = insertUser(bd, Roles.TECHNICIAN, entityId).also(userIds::add)
                    val entityManagerId = insertUser(bd, Roles.ENTITY_MANAGER, entityId).also(userIds::add)

                    suspend fun createIncident(reporterId: Int, photos: List<String>) = bd.createIncident(
                        userId = reporterId,
                        request = CreateIncidentRequest(
                            title = "Ocorrência com fotos",
                            x = -8.6575,
                            y = 40.6305,
                            categoryIds = listOf(categoryId!!),
                        ),
                        freguesiaId = null,
                        photos = photos,
                    ).id

                    // This and the second response photo misalign ids across tables, so a wrong join fails.
                    createIncident(otherCitizenId, photos = emptyList())

                    val incidentPhoto = storage.save(jpegBytes)
                    val incidentId = createIncident(authorId, photos = listOf(incidentPhoto))

                    // Written by the other citizen: authoring the response must not grant access.
                    val responsePhotos = List(2) { "${UUID.randomUUID()}.jpeg" }
                    val responseId = bd.executarSelect(
                        "INSERT INTO response (incident_id, user_id, description) VALUES (?, ?, 'Resposta') RETURNING id",
                        incidentId,
                        otherCitizenId,
                    ) { it.getInt("id") }.single()
                    for (photo in responsePhotos) {
                        execUpdate(bd, "INSERT INTO response_foto (response_id, foto) VALUES (?, ?)", responseId, photo)
                    }

                    block(
                        Fixture(
                            bd = bd,
                            storage = storage,
                            authorId = authorId,
                            managerId = managerId,
                            outsiderIds = listOf(otherCitizenId, technicianId, entityManagerId),
                            incidentId = incidentId,
                            incidentPhoto = incidentPhoto,
                            responsePhotos = responsePhotos,
                        ),
                    )
                } finally {
                    tempDir.toFile().deleteRecursively()
                    // Incidents first: their responses also reference the users.
                    userIds.forEach { execUpdate(bd, "DELETE FROM incident WHERE reporter_user_id = ?", it) }
                    userIds.forEach { execUpdate(bd, "DELETE FROM users WHERE id = ?", it) }
                    execUpdate(bd, "DELETE FROM entity WHERE id = ?", entityId)
                }
            }
        }
    }

    private suspend fun insertUser(bd: BaseDados, role: String, entityId: Int? = null): Int {
        val unique = UUID.randomUUID().toString()
        return bd.executarSelect(
            "INSERT INTO users (name, email, password, entity_id, role_id) " +
                "VALUES (?, ?, 'h', ?, (SELECT id FROM roles WHERE role = ?)) RETURNING id",
            "Foto $unique",
            "foto-$unique@pda.pt",
            entityId,
            role,
        ) { it.getInt("id") }.single()
    }

    private fun execUpdate(bd: BaseDados, sql: String, vararg params: Any?) {
        bd.dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                params.forEachIndexed { index, value -> stmt.setObject(index + 1, value) }
                stmt.executeUpdate()
            }
        }
    }
}
