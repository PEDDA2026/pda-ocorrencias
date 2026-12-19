package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import ocorrencias.grupo2.pda.estga.bd.PageRequest
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.incidents.IncidentFilter

/** Parameters shared by the `/management` routes. */
internal fun ApplicationCall.managementPage(): PageRequest {
    val q = request.queryParameters
    return PageRequest(
        page = q["page"]?.toIntOrNull() ?: IncidentFilter.DEFAULT_PAGE,
        pageSize = q["pageSize"]?.toIntOrNull() ?: IncidentFilter.DEFAULT_PAGE_SIZE,
    )
}

internal fun ApplicationCall.searchText(): String? =
    request.queryParameters["q"]?.trim()?.takeIf { it.isNotEmpty() }?.also(::rejectNullCharacter)

internal fun ApplicationCall.managementId(parameter: String, errorMessage: String): Int =
    parameters[parameter]?.toIntOrNull()?.takeIf { it > 0 }
        ?: throw ErroNegocio(HttpStatusCode.BadRequest, errorMessage)

/** Trims a required name and checks its length. */
internal fun validateRequiredName(rawName: String, maxLength: Int): String {
    val name = rawName.trim()
    if (name.isEmpty()) {
        throw ErroNegocio(HttpStatusCode.BadRequest, "O nome é obrigatório.")
    }
    if (name.length > maxLength) {
        throw ErroNegocio(HttpStatusCode.BadRequest, "O nome não pode exceder $maxLength caracteres.")
    }
    rejectNullCharacter(name)
    return name
}

/** PostgreSQL cannot store it, and would answer with an internal error. */
internal fun rejectNullCharacter(text: String) {
    if ('\u0000' in text) {
        throw ErroNegocio(HttpStatusCode.BadRequest, "O texto não pode conter o carácter nulo.")
    }
}
