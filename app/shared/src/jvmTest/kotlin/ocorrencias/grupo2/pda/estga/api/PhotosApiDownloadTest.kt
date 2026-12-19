package ocorrencias.grupo2.pda.estga.api

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs

class PhotosApiDownloadTest {

    private val photo = ByteArray(300) { it.toByte() }

    @Test
    fun `photo is requested with the token only when there is a session`() = withServer({ 200 to photo }) { server ->
        val api = PhotosApi(server.client)

        assertContentEquals(photo, assertIs<AppResult.Success<ByteArray>>(api.getPhoto("a.jpeg")).data)
        server.sessionStore.save(Session("token-de-teste", AuthUserResponse(1, "U", "teste@example.com", "CIDADAO")))
        api.getPhoto("a.jpeg")

        assertEquals(
            listOf(null, "Bearer token-de-teste"),
            server.requests.map { it.headers.getFirst("Authorization") },
        )
    }

    @Test
    fun `missing photo is told apart from a failure by its 404`() = withServer(
        { 404 to """{"codigo":404,"mensagem":"Fotografia não encontrada."}""".encodeToByteArray() },
    ) { server ->
        assertEquals(
            AppResult.Rejected("Fotografia não encontrada.", 404),
            PhotosApi(server.client).getPhoto("a.jpeg"),
        )
    }
}
