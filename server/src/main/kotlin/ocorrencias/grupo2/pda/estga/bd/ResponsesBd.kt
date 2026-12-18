package ocorrencias.grupo2.pda.estga.bd

import ocorrencias.grupo2.pda.estga.api.CreateResponseRequest

/** A stored response and the author of the incident it answers. */
data class CreatedResponse(
    val id: Int,
    val incidentAuthorId: Int,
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
    ) { rs ->
        CreatedResponse(
            id = rs.getInt("response_id"),
            incidentAuthorId = rs.getInt("author_id"),
        )
    }.single()
