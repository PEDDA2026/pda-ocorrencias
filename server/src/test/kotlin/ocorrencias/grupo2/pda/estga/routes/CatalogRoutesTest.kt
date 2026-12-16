package ocorrencias.grupo2.pda.estga.routes

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.api.CategoryDto
import ocorrencias.grupo2.pda.estga.api.GeoItemDto
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.repositories.CatalogRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CatalogRoutesTest {

    private val categories = listOf(
        CategoryDto(1, "💥 Acidente", 1000),
        CategoryDto(2, "🕳️ Buraco na via pública", 1000),
        CategoryDto(3, "🔥 Incêndio", 15000),
    )

    private val distritos = listOf(
        GeoItemDto("01", "Aveiro"),
        GeoItemDto("06", "Coimbra"),
        GeoItemDto("31", "Ilha da Madeira"),
    )

    private val concelhosByDistrito = mapOf(
        "01" to listOf(
            GeoItemDto("0101", "Águeda"),
            GeoItemDto("0105", "Aveiro"),
            GeoItemDto("0110", "Ílhavo"),
        ),
        "06" to listOf(
            GeoItemDto("0603", "Coimbra"),
        ),
    )

    private val freguesiasByConcelho = mapOf(
        "0110" to listOf(
            GeoItemDto("011001", "Gafanha da Encarnação"),
            GeoItemDto("011002", "Gafanha da Nazaré"),
            GeoItemDto("011003", "Gafanha do Carmo"),
            GeoItemDto("011005", "Ílhavo (São Salvador)"),
        ),
    )

    private val fakeCatalog = object : CatalogRepository {
        override suspend fun listCategories(): List<CategoryDto> = categories
        override suspend fun listDistritos(): List<GeoItemDto> = distritos
        override suspend fun listConcelhos(distritoId: String): List<GeoItemDto> =
            concelhosByDistrito[distritoId]
                ?: throw ErroNegocio(HttpStatusCode.NotFound, "Distrito não encontrado.")

        override suspend fun listFreguesias(concelhoId: String): List<GeoItemDto> =
            freguesiasByConcelho[concelhoId]
                ?: throw ErroNegocio(HttpStatusCode.NotFound, "Concelho não encontrado.")
    }

    private fun catalogTest(
        block: suspend ApplicationTestBuilder.() -> Unit,
    ) = testApplication {
        application {
            module(catalog = fakeCatalog)
        }
        block()
    }

    @Test
    fun categoriesRouteIsPublicAndReturnsAllCategories() = catalogTest {
        val response = client.get("/categorias")
        assertEquals(HttpStatusCode.OK, response.status)
        val result = Json.decodeFromString<List<CategoryDto>>(response.bodyAsText())
        assertEquals(categories, result)
    }

    @Test
    fun geoCascadeRoutesReturnOrderedListsAnd404ForUnknownIds() = catalogTest {
        val distritosRes = client.get("/geo/distritos")
        assertEquals(HttpStatusCode.OK, distritosRes.status)
        val distritosList = Json.decodeFromString<List<GeoItemDto>>(distritosRes.bodyAsText())
        assertEquals(listOf("Aveiro", "Coimbra", "Ilha da Madeira"), distritosList.map { it.name })

        val aveiroConcelhosRes = client.get("/geo/distritos/01/concelhos")
        assertEquals(HttpStatusCode.OK, aveiroConcelhosRes.status)
        val aveiroConcelhos = Json.decodeFromString<List<GeoItemDto>>(aveiroConcelhosRes.bodyAsText())
        assertTrue(aveiroConcelhos.any { it.name == "Ílhavo" })
        assertFalse(aveiroConcelhos.any { it.name == "Coimbra" })

        val ilhavoFreguesiasRes = client.get("/geo/concelhos/0110/freguesias")
        assertEquals(HttpStatusCode.OK, ilhavoFreguesiasRes.status)
        val ilhavoFreguesias = Json.decodeFromString<List<GeoItemDto>>(ilhavoFreguesiasRes.bodyAsText())
        assertTrue(ilhavoFreguesias.isNotEmpty())
        assertTrue(ilhavoFreguesias.all { it.id.startsWith("0110") })

        assertEquals(
            HttpStatusCode.NotFound,
            client.get("/geo/distritos/99/concelhos").status,
        )
        assertEquals(
            HttpStatusCode.NotFound,
            client.get("/geo/concelhos/9999/freguesias").status,
        )
    }
}
