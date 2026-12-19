package ocorrencias.grupo2.pda.estga.api

import ocorrencias.grupo2.pda.estga.components.LocalPhoto
import ocorrencias.grupo2.pda.estga.rules.IncidentValidationError
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IncidentsApiUploadTest {

    private val incident = CreateIncidentRequest(
        title = "Buraco na estação \"velha\"",
        description = "Junto à passadeira",
        x = -8.6575,
        y = 40.6305,
        categoryIds = listOf(1, 3),
    )
    private val session = Session("token-de-teste", AuthUserResponse(1, "Utilizador", "teste@example.com", "CIDADAO"))

    // Every byte value, so any text conversion on the way would corrupt the photo.
    private val photos = listOf("image/jpeg", "image/png", "image/webp").mapIndexed { index, mimeType ->
        LocalPhoto(ByteArray(1_000 + index) { (it + index).toByte() }, mimeType, "férias $index.jpg")
    }

    private fun created(id: Int) = 201 to """{"id":$id}""".encodeToByteArray()

    @Test
    fun `incident is sent as one multipart request with a known length`() = withServer({ created(42) }) { server ->
        server.sessionStore.save(session)

        val result = IncidentsApi(server.client).createIncident(incident, photos)

        assertEquals(AppResult.Success(CreateIncidentResponse(42)), result)
        val request = server.requests.single()
        assertEquals("POST", request.method)
        assertEquals("/incidents", request.path)
        assertEquals(request.body.size.toString(), request.headers.getFirst("Content-Length"))
        assertNull(request.headers.getFirst("Transfer-Encoding"))
        assertEquals("desktop", request.headers.getFirst("X-PDA-Plataforma"))
        assertEquals("Bearer token-de-teste", request.headers.getFirst("Authorization"))

        val parts = request.parts()
        assertEquals(listOf("dados", "foto0", "foto1", "foto2"), parts.map { it.name })
        assertFalse("filename" in parts.first().headers)
        assertEquals(
            incident,
            ApiClient.json.decodeFromString<CreateIncidentRequest>(parts.first().body.decodeToString()),
        )
        for ((part, photo) in parts.drop(1).zip(photos)) {
            assertTrue("filename=" in part.headers)
            assertTrue("Content-Type: ${photo.mimeType}" in part.headers)
            assertContentEquals(photo.bytes, part.body)
        }
    }

    @Test
    fun `response is sent to its incident and photos are optional`() = withServer({ created(7) }) { server ->
        val result = IncidentsApi(server.client).createResponse(5, CreateResponseRequest("Já está reparado"))

        assertEquals(AppResult.Success(CreateResponseResponse(7)), result)
        val request = server.requests.single()
        assertEquals("/incidents/5/responses", request.path)
        assertEquals("""{"description":"Já está reparado"}""", request.parts().single().body.decodeToString())
    }

    @Test
    fun `seventh photo is refused without a request`() = withServer({ created(1) }) { server ->
        val api = IncidentsApi(server.client)
        val tooMany = List(7) { photos.first() }

        for (result in listOf(
            api.createIncident(incident, tooMany),
            api.createResponse(5, CreateResponseRequest("Texto"), tooMany),
        )) {
            assertEquals(IncidentValidationError.TOO_MANY_PHOTOS.message, assertIs<AppResult.Rejected>(result).message)
        }
        assertEquals(0, server.requests.size)

        assertIs<AppResult.Success<*>>(api.createIncident(incident, tooMany.drop(1)))
    }

    @Test
    fun `server message reaches the caller`() = withServer(
        { 409 to """{"codigo":409,"mensagem":"A ocorrência está fechada."}""".encodeToByteArray() },
    ) { server ->
        val result = IncidentsApi(server.client).createResponse(5, CreateResponseRequest("Texto"), photos)

        assertEquals(AppResult.Rejected("A ocorrência está fechada.", 409), result)
    }

    @Test
    fun `failed upload is not repeated`() {
        val dropConnection: Pair<Int, ByteArray>? = null
        for (failure in listOf(503 to ByteArray(0), 401 to ByteArray(0), dropConnection)) {
            withServer({ if (it.method == "GET") 200 to ByteArray(1) else failure }) { server ->
                server.sessionStore.save(session)
                // Leaves an open connection: the engine is keener to retry on a reused one.
                PhotosApi(server.client).getDefaultPhoto()

                val result = IncidentsApi(server.client).createIncident(incident, photos)

                assertEquals(failure?.first, assertIs<AppResult.Error>(result).statusCode)
                assertEquals(1, server.requests.count { it.method == "POST" })
            }
        }
    }

    private class Part(val name: String, val headers: String, val body: ByteArray)

    // ISO-8859-1 keeps one char per byte, so the binary parts survive the split.
    private fun RecordedRequest.parts(): List<Part> {
        val boundary = headers.getFirst("Content-Type").substringAfter("boundary=").trim('"')
        return body.toString(Charsets.ISO_8859_1)
            .substringBeforeLast("\r\n--$boundary--")
            .removePrefix("--$boundary\r\n")
            .split("\r\n--$boundary\r\n")
            .map { part ->
                val partHeaders = part.substringBefore("\r\n\r\n")
                Part(
                    name = Regex("""[; ]name="?(\w+)""").find(partHeaders)!!.groupValues[1],
                    headers = partHeaders,
                    body = part.substringAfter("\r\n\r\n").toByteArray(Charsets.ISO_8859_1),
                )
            }
    }

    @Test
    fun `edit is a json patch with only the changed fields`() =
        withServer({ 204 to ByteArray(0) }) { server ->
            val result = IncidentsApi(server.client).updateIncident(7, UpdateIncidentRequest(title = "Outro título"))

            assertEquals(AppResult.Success(Unit), result)
            val request = server.requests.single()
            assertEquals("PATCH /incidents/7", "${request.method} ${request.path}")
            assertEquals("application/json", request.headers.getFirst("Content-Type"))
            assertEquals("""{"title":"Outro título"}""", request.body.decodeToString())
        }

    @Test
    fun `refused edit keeps the message and the error code`() {
        val body = """{"codigo":409,"mensagem":"Já não pode ser editada.","codigoErro":"ESTADO"}""".encodeToByteArray()

        withServer({ 409 to body }) { server ->
            val result = IncidentsApi(server.client).updateIncident(7, UpdateIncidentRequest(title = "Outro título"))

            assertEquals(AppResult.Rejected("Já não pode ser editada.", 409, "ESTADO"), result)
        }
    }
}
