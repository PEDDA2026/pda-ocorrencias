package ocorrencias.grupo2.pda.estga.api

import io.ktor.client.request.delete
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart

/** Telemóvel da conta com sessão iniciada, para receber notificações push. */
class DevicesApi(
    private val client: ApiClient = ApiClient.default,
) {
    /** Pode repetir-se. Se o telemóvel estava noutra conta, passa para esta. */
    suspend fun registerDevice(installationId: String): AppResult<Unit> =
        client.request("Erro ao registar o telemóvel") {
            put("contas/eu/dispositivo") {
                contentType(ContentType.Application.Json)
                setBody(RegisterDeviceRequest(installationId))
            }
        }

    suspend fun deleteDevice(installationId: String): AppResult<Unit> =
        client.request("Erro ao remover o telemóvel") {
            delete("contas/eu/dispositivo/${installationId.encodeURLPathPart()}")
        }
}
