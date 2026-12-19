package ocorrencias.grupo2.pda.estga.rules

import ocorrencias.grupo2.pda.estga.api.CreateIncidentRequest
import ocorrencias.grupo2.pda.estga.api.UpdateIncidentRequest
import ocorrencias.grupo2.pda.estga.geo.Coordinate

enum class IncidentValidationError(val message: String) {
    INVALID_TITLE(
        "O título deve ter entre ${IncidentValidation.TITLE_MIN_LENGTH} e " +
            "${IncidentValidation.TITLE_MAX_LENGTH} caracteres.",
    ),
    MISSING_CATEGORY("Selecione pelo menos uma categoria."),
    INVALID_COORDINATES("A localização da ocorrência não é válida."),
    TOO_MANY_PHOTOS("Pode anexar no máximo ${IncidentValidation.MAX_PHOTOS} fotografias."),
}

/** Rules for creating and editing an incident, shared by the server and the clients. */
object IncidentValidation {
    const val TITLE_MIN_LENGTH = 5
    const val TITLE_MAX_LENGTH = 150
    const val MAX_PHOTOS = 6

    /** Surrounding whitespace does not count. Public so the form can check it before there is a position. */
    fun isValidTitle(title: String): Boolean =
        title.trim().length in TITLE_MIN_LENGTH..TITLE_MAX_LENGTH

    /** Returns every error, in [IncidentValidationError] order; an empty list means the request is valid. */
    fun validate(request: CreateIncidentRequest, photoCount: Int): List<IncidentValidationError> = buildList {
        if (!isValidTitle(request.title)) add(IncidentValidationError.INVALID_TITLE)
        if (request.categoryIds.isEmpty()) add(IncidentValidationError.MISSING_CATEGORY)
        if (!hasValidCoordinates(request.x, request.y)) add(IncidentValidationError.INVALID_COORDINATES)
        if (photoCount > MAX_PHOTOS) add(IncidentValidationError.TOO_MANY_PHOTOS)
    }

    /** Same rules, only for the fields that change. */
    fun validate(request: UpdateIncidentRequest): List<IncidentValidationError> = buildList {
        if (request.title != null && !isValidTitle(request.title)) add(IncidentValidationError.INVALID_TITLE)
        if (request.categoryIds?.isEmpty() == true) add(IncidentValidationError.MISSING_CATEGORY)
        if ((request.x != null || request.y != null) && !hasValidCoordinates(request.x, request.y)) {
            add(IncidentValidationError.INVALID_COORDINATES)
        }
    }

    // NaN and infinities fall outside both ranges. Constructing a Coordinate would throw instead.
    private fun hasValidCoordinates(x: Double?, y: Double?): Boolean =
        x != null && x in Coordinate.MIN_LONGITUDE..Coordinate.MAX_LONGITUDE &&
            y != null && y in Coordinate.MIN_LATITUDE..Coordinate.MAX_LATITUDE
}
