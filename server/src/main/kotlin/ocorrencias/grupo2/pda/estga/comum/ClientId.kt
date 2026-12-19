package ocorrencias.grupo2.pda.estga.comum

import io.ktor.http.HttpStatusCode
import java.util.UUID

/** The optional id a client gives to a submission, so that repeating it creates nothing new. */
fun requireValidClientId(clientId: String?) {
    if (clientId == null) return
    try {
        UUID.fromString(clientId)
    } catch (_: IllegalArgumentException) {
        throw ErroNegocio(HttpStatusCode.BadRequest, "O identificador do envio não é válido.")
    }
}
