package ocorrencias.grupo2.pda.estga.repositories

import ocorrencias.grupo2.pda.estga.api.CreateIncidentRequest
import ocorrencias.grupo2.pda.estga.bd.SessaoBd
import ocorrencias.grupo2.pda.estga.bd.createIncident
import ocorrencias.grupo2.pda.estga.photos.PhotoOperationRolledBackException
import org.postgresql.util.PSQLException

/** Creates an incident with photographs that are already stored and returns its id. */
fun interface IncidentCreator {
    suspend fun create(
        userId: Int,
        request: CreateIncidentRequest,
        freguesiaId: String?,
        photos: List<String>,
    ): Int
}

/**
 * Reports [PhotoOperationRolledBackException] only when PostgreSQL itself rejected the statement.
 * After any other failure (e.g. a lost connection) the incident may have been committed,
 * so the error propagates unchanged and its photographs are kept.
 */
class DatabaseIncidentCreator(private val bd: SessaoBd) : IncidentCreator {
    override suspend fun create(
        userId: Int,
        request: CreateIncidentRequest,
        freguesiaId: String?,
        photos: List<String>,
    ): Int = try {
        bd.createIncident(userId, request, freguesiaId, photos)
    } catch (erro: PSQLException) {
        throw if (erro.isServerRejection()) PhotoOperationRolledBackException(erro) else erro
    }
}

/** SQLSTATE classes: our own rules, invalid data, integrity, and missing routine or permission. */
private val REJECTION_CLASSES = setOf("PD", "22", "23", "42")

private fun PSQLException.isServerRejection(): Boolean =
    serverErrorMessage != null && sqlState?.take(2) in REJECTION_CLASSES
