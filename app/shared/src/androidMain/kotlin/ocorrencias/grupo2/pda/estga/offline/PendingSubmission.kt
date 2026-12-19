package ocorrencias.grupo2.pda.estga.offline

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import ocorrencias.grupo2.pda.estga.api.CreateIncidentRequest
import ocorrencias.grupo2.pda.estga.api.CreateResponseRequest

/** Envio à espera de ligação. O `clientId` do pedido evita duplicados se já tiver chegado ao servidor. */
@Serializable
sealed interface PendingSubmission {
    val clientId: String?

    @Serializable
    @SerialName("incident")
    data class Incident(val request: CreateIncidentRequest) : PendingSubmission {
        override val clientId: String? get() = request.clientId
    }

    @Serializable
    @SerialName("response")
    data class Response(val incidentId: Int, val request: CreateResponseRequest) : PendingSubmission {
        override val clientId: String? get() = request.clientId
    }
}

/** Conteúdo de `pedido.json`; a fotografia de índice `n` está no ficheiro `foto<n>`. */
@Serializable
internal data class StoredSubmission(
    val userId: Int,
    val submission: PendingSubmission,
    val photoTypes: List<String>,
)
