package ocorrencias.grupo2.pda.estga.api

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class IncidentsApiDetailTest {

    private data class RequestRecord(
        val method: String,
        val path: String,
        val body: String,
    )

    private fun withJsonServer(
        reply: (RequestRecord) -> Pair<Int, String>,
        block: suspend (ApiClient, List<RequestRecord>) -> Unit,
    ) {
        val requests = CopyOnWriteArrayList<RequestRecord>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            exchange.use {
                val record = RequestRecord(
                    method = exchange.requestMethod,
                    path = exchange.requestURI.path,
                    body = exchange.requestBody.readBytes().decodeToString(),
                )
                requests += record
                val (status, jsonBody) = reply(record)
                val bytes = jsonBody.encodeToByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(status, if (bytes.isEmpty()) -1 else bytes.size.toLong())
                if (bytes.isNotEmpty()) {
                    exchange.responseBody.write(bytes)
                }
            }
        }
        server.start()
        val client = ApiClient("http://127.0.0.1:${server.address.port}", InMemorySessionStore())
        try {
            runBlocking { block(client, requests) }
        } finally {
            client.close()
            server.stop(0)
        }
    }

    @Test
    fun `getIncident decodes detail including forwardedEntities`() {
        val dto = IncidentDetailDto(
            id = 42,
            title = "Semáforo avariado",
            description = "Intermitente desde manhã",
            x = -8.4437,
            y = 40.5744,
            dateIso8601 = "2026-12-20T10:00:00Z",
            isHidden = false,
            state = StateDto(1, "REPORTADA", "#E08A00", "#FEF3C7"),
            reporterName = "Maria",
            reporterId = 3,
            freguesia = FreguesiaDto("010121", "Águeda e Borralha", "Águeda e Borralha", "0101", "Águeda", "01", "Aveiro"),
            photos = listOf("foto1.jpg"),
            categories = listOf(CategoryDto(1, "Sinalização", 500)),
            validationsCount = 2,
            invalidationsCount = 0,
            interactionsCount = 5,
            assignedTechnicians = emptyList(),
            responses = emptyList(),
            userValidated = true,
            forwardedEntities = listOf("Câmara Municipal de Águeda", "Infraestruturas de Portugal"),
        )

        withJsonServer({ 200 to ApiClient.json.encodeToString(dto) }) { client, requests ->
            val result = IncidentsApi(client).getIncident(42)

            assertEquals(AppResult.Success(dto), result)
            val request = requests.single()
            assertEquals("GET", request.method)
            assertEquals("/incidents/42", request.path)
        }
    }

    @Test
    fun `getIncident reads the entity of each response and tolerates missing and unknown fields`() {
        fun response(id: Int, extra: String = "") =
            """{"id":$id,"description":"A caminho","dateIso8601":"2026-12-20T11:00:00Z","userId":8,""" +
                """"userName":"Rui","userRole":"TECNICO","photos":["r.jpg"]$extra}"""

        val responses = listOf(
            response(1, ""","entityName":"Câmara Municipal de Águeda""""),
            response(2),
            response(3, ""","campoNovo":{"a":1}"""),
        )
        val body = """
            {"id":42,"title":"Buraco","description":"","x":-8.4,"y":40.5,"dateIso8601":"2026-12-20T10:00:00Z",
            "isHidden":false,"state":{"id":1,"state":"REPORTADA","textColor":"#E08A00","bgColor":"#FEF3C7"},
            "reporterName":"Maria","reporterId":3,"freguesia":null,"photos":[],"categories":[],
            "validationsCount":0,"invalidationsCount":0,"interactionsCount":0,"assignedTechnicians":[],
            "responses":[${responses.joinToString(",")}]}
        """.trimIndent()

        withJsonServer({ 200 to body }) { client, _ ->
            val incident = assertIs<AppResult.Success<IncidentDetailDto>>(IncidentsApi(client).getIncident(42)).data

            val expected = ResponseDto(1, "A caminho", "2026-12-20T11:00:00Z", 8, "Rui", "TECNICO", listOf("r.jpg"))
            assertEquals(
                listOf(
                    expected.copy(entityName = "Câmara Municipal de Águeda"),
                    expected.copy(id = 2),
                    expected.copy(id = 3),
                ),
                incident.responses,
            )
        }
    }

    @Test
    fun `validateIncident and invalidateIncident post coordinates and decode counts`() {
        val position = ValidateIncidentRequest(x = -8.4437, y = 40.5744)

        withJsonServer({ req ->
            when (req.path) {
                "/incidents/7/validations" -> 200 to """{"validationsCount":3}"""
                "/incidents/7/invalidations" -> 200 to """{"invalidationsCount":2}"""
                else -> 404 to """{"codigo":404,"mensagem":"Não encontrado"}"""
            }
        }) { client, requests ->
            val api = IncidentsApi(client)

            assertEquals(AppResult.Success(ValidationsCountDto(3)), api.validateIncident(7, position))
            assertEquals(AppResult.Success(InvalidationsCountDto(2)), api.invalidateIncident(7, position))

            assertEquals(2, requests.size)
            assertEquals("POST", requests[0].method)
            assertEquals("/incidents/7/validations", requests[0].path)
            assertEquals(position, ApiClient.json.decodeFromString<ValidateIncidentRequest>(requests[0].body))

            assertEquals("POST", requests[1].method)
            assertEquals("/incidents/7/invalidations", requests[1].path)
            assertEquals(position, ApiClient.json.decodeFromString<ValidateIncidentRequest>(requests[1].body))
        }
    }

    @Test
    fun `setInteraction uses PUT for true and DELETE for false`() {
        withJsonServer({ req ->
            when (req.method) {
                "PUT" -> 200 to """{"interactionsCount":6}"""
                "DELETE" -> 200 to """{"interactionsCount":5}"""
                else -> 405 to ""
            }
        }) { client, requests ->
            val api = IncidentsApi(client)

            assertEquals(AppResult.Success(InteractionsCountDto(6)), api.setInteraction(9, isRelevant = true))
            assertEquals(AppResult.Success(InteractionsCountDto(5)), api.setInteraction(9, isRelevant = false))

            assertEquals(listOf("PUT /incidents/9/interaction", "DELETE /incidents/9/interaction"), requests.map { "${it.method} ${it.path}" })
        }
    }

    @Test
    fun `transitionIncident posts transition payload via IncidentsApi and EntityApi`() {
        val transition = TransitionIncidentRequest(state = "TÉCNICO ATRIBUÍDO", technicianId = 15)

        withJsonServer({ 204 to "" }) { client, requests ->
            assertEquals(AppResult.Success(Unit), IncidentsApi(client).transitionIncident(12, transition))
            assertEquals(AppResult.Success(Unit), EntityApi(client).transitionIncident(12, transition))

            assertEquals(2, requests.size)
            for (req in requests) {
                assertEquals("POST", req.method)
                assertEquals("/incidents/12/transitions", req.path)
                assertEquals(transition, ApiClient.json.decodeFromString<TransitionIncidentRequest>(req.body))
            }
        }
    }

    @Test
    fun `transitionIncident propagates server rejection message`() {
        withJsonServer({
            409 to """{"codigo":409,"mensagem":"Transição inválida."}"""
        }) { client, _ ->
            val result = IncidentsApi(client).transitionIncident(12, TransitionIncidentRequest(state = "FECHADA"))
            val rejected = assertIs<AppResult.Rejected>(result)
            assertEquals(409, rejected.statusCode)
            assertEquals("Transição inválida.", rejected.message)
        }
    }
}
