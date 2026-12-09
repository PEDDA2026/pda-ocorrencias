package ocorrencias.grupo2.pda.estga.routes

import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.api.FreguesiaDto
import ocorrencias.grupo2.pda.estga.comum.ErroApi
import ocorrencias.grupo2.pda.estga.geo.FreguesiasTeste
import ocorrencias.grupo2.pda.estga.geo.LocalizadorFreguesias
import ocorrencias.grupo2.pda.estga.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Testes da rota `GET /geo/freguesia?lat=..&lon=..`.
 * Não precisam da BD nem do ficheiro real: usam o ficheiro pequeno de [FreguesiasTeste].
 */
class GeoRoutesTest {

    private fun comFreguesias(
        freguesias: LocalizadorFreguesias? = FreguesiasTeste.localizador(),
        bloco: suspend ApplicationTestBuilder.() -> Unit,
    ) = testApplication {
        application { module(freguesias = freguesias) }
        bloco()
    }

    private suspend fun HttpResponse.erro(): ErroApi = Json.decodeFromString(bodyAsText())

    @Test
    fun pontoConhecidoDa200ComOsIdsDaBd() = comFreguesias {
        val resposta = client.get("/geo/freguesia?lat=0.2&lon=0.2")
        assertEquals(HttpStatusCode.OK, resposta.status)
        assertTrue(resposta.contentType()?.match(ContentType.Application.Json) == true)
        val f: FreguesiaDto = Json.decodeFromString(resposta.bodyAsText())
        assertEquals(
            FreguesiaDto(
                id = "010101", name = "A", officialName = "União das freguesias de A",
                concelhoId = "0101", concelhoName = "Concelho A", distritoId = "01", distritoName = "Distrito A",
            ),
            f,
        )
    }

    @Test
    fun latELonVaoParaOSitioCerto() = comFreguesias {
        val f: FreguesiaDto = Json.decodeFromString(client.get("/geo/freguesia?lat=0.5&lon=2.5").bodyAsText())
        assertEquals("020202", f.id)
        assertEquals(HttpStatusCode.NotFound, client.get("/geo/freguesia?lat=2.5&lon=0.5").status)
    }

    @Test
    fun pontoForaDeQualquerFreguesiaDa404() = comFreguesias {
        val resposta = client.get("/geo/freguesia?lat=5&lon=5")
        assertEquals(HttpStatusCode.NotFound, resposta.status)
        assertEquals(404, resposta.erro().codigo)
    }

    @Test
    fun coordenadasInvalidasDao400() = comFreguesias {
        val casos = listOf(
            "/geo/freguesia",
            "/geo/freguesia?lat=40.6",
            "/geo/freguesia?lon=-8.6",
            "/geo/freguesia?lat=abc&lon=-8.6",
            "/geo/freguesia?lat=91&lon=-8.6",
            "/geo/freguesia?lat=40.6&lon=-181",
            "/geo/freguesia?lat=NaN&lon=-8.6",
            "/geo/freguesia?lat=Infinity&lon=-8.6",
        )
        for (caminho in casos) {
            val resposta = client.get(caminho)
            assertEquals(HttpStatusCode.BadRequest, resposta.status, caminho)
            assertEquals(400, resposta.erro().codigo, caminho)
        }
    }

    @Test
    fun semLimitesConfiguradosDa503() = comFreguesias(freguesias = null) {
        val resposta = client.get("/geo/freguesia?lat=0.2&lon=0.2")
        assertEquals(HttpStatusCode.ServiceUnavailable, resposta.status)
        assertEquals(503, resposta.erro().codigo)
    }

    @Test
    fun semLimitesUmPedidoInvalidoContinuaASer400() = comFreguesias(freguesias = null) {
        assertEquals(HttpStatusCode.BadRequest, client.get("/geo/freguesia?lat=x&lon=y").status)
    }
}
