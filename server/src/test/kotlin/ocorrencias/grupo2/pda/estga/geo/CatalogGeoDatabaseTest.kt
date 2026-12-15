package ocorrencias.grupo2.pda.estga.geo

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.api.CategoryDto
import ocorrencias.grupo2.pda.estga.api.GeoItemDto
import ocorrencias.grupo2.pda.estga.auth.JwtService
import ocorrencias.grupo2.pda.estga.bd.BaseDados
import ocorrencias.grupo2.pda.estga.bd.DbConfig
import ocorrencias.grupo2.pda.estga.bd.Migracoes
import ocorrencias.grupo2.pda.estga.bd.listConcelhos
import ocorrencias.grupo2.pda.estga.bd.listFreguesias
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.repositories.AccountsRepository
import org.junit.Assume.assumeTrue
import org.postgresql.util.PSQLException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CatalogGeoDatabaseTest {

    private val jwtService = JwtService(
        secret = "test-secret-for-catalog-geo-db",
        issuer = "incidents-api",
        audience = "incidents-app",
    )

    @Test
    fun categoriesEndpointReturnsSeededCategories() = withTestDb { bd ->
        Migracoes.migrar(bd)

        testApplication {
            application {
                module(
                    versaoEsquema = 1,
                    bd = bd,
                    jwtService = jwtService,
                    accountsRepository = AccountsRepository(bd),
                )
            }

            val response = client.get("/categorias")
            assertEquals(HttpStatusCode.OK, response.status)
            val categories = Json.decodeFromString<List<CategoryDto>>(response.bodyAsText())

            assertTrue(categories.size >= 13, "Esperava pelo menos 13 categorias semeadas.")
            assertTrue(categories.any { it.name.contains("Acidente") && it.radiusMeters == 1000 })
            assertTrue(categories.any { it.name.contains("Incêndio") && it.radiusMeters == 15000 })
            assertTrue(categories.all { it.id > 0 && it.name.isNotBlank() && it.radiusMeters in 100..100000 })
        }
    }

    @Test
    fun geoCascadeReturnsOrderedDistritosAveiroConcelhosAndIlhavoFreguesias() = withTestDb { bd ->
        Migracoes.migrar(bd)

        testApplication {
            application {
                module(
                    versaoEsquema = 1,
                    bd = bd,
                    jwtService = jwtService,
                    accountsRepository = AccountsRepository(bd),
                )
            }

            // 1. /geo/distritos devolve os distritos ordenados (incluindo Açores e Madeira — decisão O)
            val distritosRes = client.get("/geo/distritos")
            assertEquals(HttpStatusCode.OK, distritosRes.status)
            val distritos = Json.decodeFromString<List<GeoItemDto>>(distritosRes.bodyAsText())

            assertEquals(29, distritos.size)

            val expectedOrderedDistritos = bd.executarSelect(
                "SELECT id, name FROM distrito ORDER BY name, id"
            ) { rs -> GeoItemDto(rs.getString("id").trim(), rs.getString("name")) }
            assertEquals(expectedOrderedDistritos, distritos)

            val aveiro = distritos.first { it.name == "Aveiro" }
            val madeira = distritos.firstOrNull { it.name.contains("Madeira") }
            val acoresIsland = distritos.firstOrNull { it.name.contains("São Miguel") || it.name.contains("Santa Maria") }
            assertTrue(madeira != null, "Madeira deve existir no nível de distrito.")
            assertTrue(acoresIsland != null, "Ilhas dos Açores devem existir no nível de distrito.")

            // 2. Os concelhos de Aveiro incluem Ílhavo e não incluem Coimbra
            val concelhosRes = client.get("/geo/distritos/${aveiro.id}/concelhos")
            assertEquals(HttpStatusCode.OK, concelhosRes.status)
            val concelhosAveiro = Json.decodeFromString<List<GeoItemDto>>(concelhosRes.bodyAsText())

            val expectedOrderedConcelhos = bd.executarSelect(
                "SELECT id, name FROM concelho WHERE distrito_id = ? ORDER BY name, id",
                aveiro.id,
            ) { rs -> GeoItemDto(rs.getString("id").trim(), rs.getString("name")) }
            assertEquals(expectedOrderedConcelhos, concelhosAveiro)

            val ilhavo = concelhosAveiro.firstOrNull { it.name == "Ílhavo" }
            assertTrue(ilhavo != null, "Concelhos de Aveiro devem incluir Ílhavo.")
            assertFalse(
                concelhosAveiro.any { it.name == "Coimbra" },
                "Concelhos de Aveiro não podem incluir Coimbra.",
            )

            // 3. As freguesias de Ílhavo só pertencem a Ílhavo
            val freguesiasRes = client.get("/geo/concelhos/${ilhavo.id}/freguesias")
            assertEquals(HttpStatusCode.OK, freguesiasRes.status)
            val freguesiasIlhavo = Json.decodeFromString<List<GeoItemDto>>(freguesiasRes.bodyAsText())

            assertTrue(freguesiasIlhavo.isNotEmpty())
            assertTrue(freguesiasIlhavo.all { it.id.startsWith(ilhavo.id) })

            val expectedFreguesias = bd.executarSelect(
                "SELECT id, name FROM freguesia WHERE concelho_id = ? ORDER BY name, id",
                ilhavo.id,
            ) { rs -> GeoItemDto(rs.getString("id").trim(), rs.getString("name")) }
            assertEquals(expectedFreguesias, freguesiasIlhavo)
        }
    }

    @Test
    fun nonexistentDistritoOrConcelhoReturns404AndPD404() = withTestDb { bd ->
        Migracoes.migrar(bd)

        testApplication {
            application {
                module(
                    versaoEsquema = 1,
                    bd = bd,
                    jwtService = jwtService,
                    accountsRepository = AccountsRepository(bd),
                )
            }

            assertEquals(
                HttpStatusCode.NotFound,
                client.get("/geo/distritos/99/concelhos").status,
            )
            assertEquals(
                HttpStatusCode.NotFound,
                client.get("/geo/distritos/invalido/concelhos").status,
            )
            assertEquals(
                HttpStatusCode.NotFound,
                client.get("/geo/concelhos/9999/freguesias").status,
            )
            assertEquals(
                HttpStatusCode.NotFound,
                client.get("/geo/concelhos/invalido/freguesias").status,
            )
        }

        val distritoErr = assertFailsWith<PSQLException> { bd.listConcelhos("99") }
        assertEquals("PD404", distritoErr.sqlState)

        val concelhoErr = assertFailsWith<PSQLException> { bd.listFreguesias("9999") }
        assertEquals("PD404", concelhoErr.sqlState)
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

    private fun withTestDb(block: suspend (BaseDados) -> Unit) {
        val config = loadAvailableTestConfig()
        BaseDados.ligar(config, maximoLigacoes = 4).use { bd ->
            runBlocking {
                block(bd)
            }
        }
    }
}
