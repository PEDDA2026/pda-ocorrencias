package ocorrencias.grupo2.pda.estga.repositories

import ocorrencias.grupo2.pda.estga.photos.PhotoOperationRolledBackException
import org.postgresql.util.PSQLException

/**
 * Reports [PhotoOperationRolledBackException] only when PostgreSQL itself rejected the statement.
 * After any other failure (e.g. a lost connection) the write may have been committed,
 * so the error propagates unchanged and its photographs are kept.
 */
internal suspend fun <T> reportingPhotoRollback(write: suspend () -> T): T = try {
    write()
} catch (erro: PSQLException) {
    throw if (erro.isServerRejection()) PhotoOperationRolledBackException(erro) else erro
}

/** SQLSTATE classes: our own rules, invalid data, integrity, and missing routine or permission. */
private val REJECTION_CLASSES = setOf("PD", "22", "23", "42")

private fun PSQLException.isServerRejection(): Boolean =
    serverErrorMessage != null && sqlState?.take(2) in REJECTION_CLASSES
