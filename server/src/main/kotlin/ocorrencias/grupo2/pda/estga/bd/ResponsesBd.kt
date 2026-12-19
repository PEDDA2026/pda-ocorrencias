package ocorrencias.grupo2.pda.estga.bd

import ocorrencias.grupo2.pda.estga.api.CreateResponseRequest
import java.util.UUID

/**
 * A stored response and the author of the incident it answers.
 * [isRepeated] when an earlier request with the same client id had already created it.
 */
data class CreatedResponse(
    val id: Int,
    val incidentAuthorId: Int,
    val isRepeated: Boolean = false,
)

suspend fun SessaoBd.createResponse(
    incidentId: Int,
    userId: Int,
    request: CreateResponseRequest,
    photos: List<String>,
): CreatedResponse =
    chamarFuncao(
        "pr_create_response",
        incidentId,
        userId,
        request.description.trim(),
        photos.toTypedArray(),
        request.clientId?.let(UUID::fromString),
    ) { rs ->
        CreatedResponse(
            id = rs.getInt("response_id"),
            incidentAuthorId = rs.getInt("author_id"),
            isRepeated = rs.getBoolean("is_repeated"),
        )
    }.single()
