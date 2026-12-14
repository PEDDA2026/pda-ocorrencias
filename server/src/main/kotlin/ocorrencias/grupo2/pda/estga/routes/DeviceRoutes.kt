package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import ocorrencias.grupo2.pda.estga.api.RegisterDeviceRequest
import ocorrencias.grupo2.pda.estga.auth.user
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.repositories.DeviceRepository

// O mesmo limite da coluna device.installation_id
private const val MAX_INSTALLATION_ID_LENGTH = 255

/**
 * Telemóvel da conta com sessão iniciada, para receber push (PEDDA-54).
 *
 *   PUT    /contas/eu/dispositivo        {"installationId": "..."}  → 204 (pode repetir-se)
 *   DELETE /contas/eu/dispositivo/{installationId}                  → 204 (ao terminar sessão)
 */
fun Route.deviceRoutes(devices: DeviceRepository) {
    authenticate("jwt") {
        route("/contas/eu/dispositivo") {
            put {
                val installationId = validInstallationId(call.receive<RegisterDeviceRequest>().installationId)
                devices.save(installationId, call.user().userId)
                call.respond(HttpStatusCode.NoContent)
            }
            delete("/{installationId}") {
                val installationId = validInstallationId(call.parameters["installationId"])
                devices.delete(installationId, call.user().userId)
                call.respond(HttpStatusCode.NoContent)
            }
        }
    }
}

private fun validInstallationId(value: String?): String =
    value?.trim()?.takeIf { it.isNotEmpty() && it.length <= MAX_INSTALLATION_ID_LENGTH }
        ?: throw ErroNegocio(HttpStatusCode.BadRequest, "Id de instalação inválido.")
