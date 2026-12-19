package ocorrencias.grupo2.pda.estga.photos

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory

private val log = LoggerFactory.getLogger("PhotoPersistence")

/**
 * Indicates that a business operation failed and its changes
 * were confirmed not to have been committed.
 */
class PhotoOperationRolledBackException(
    cause: Throwable,
) : RuntimeException(cause)

/**
 * Persists photographs and executes a business operation using
 * their generated references.
 *
 * Photographs are removed when persistence fails before the
 * business operation starts or when rollback is confirmed.
 *
 * If the business operation outcome is unknown, photographs
 * are retained to avoid breaking committed database references.
 *
 * [usesPhotos] tells whether the result refers to these photographs;
 * a repeated request does not, so they are removed.
 */
suspend fun <T> PhotosStorage.withSavedPhotos(
    photos: List<ByteArray>,
    usesPhotos: (T) -> Boolean = { true },
    operation: suspend (List<String>) -> T,
): T {
    val savedReferences = mutableListOf<String>()
    var operationStarted = false

    try {
        photos.forEach { bytes ->
            withContext(Dispatchers.IO) {
                val reference = save(bytes)
                savedReferences.add(reference)
            }
        }

        currentCoroutineContext().ensureActive()

        operationStarted = true

        val result = operation(savedReferences.toList())
        if (!usesPhotos(result)) {
            deleteAll(savedReferences).forEach { log.warn("Unused photograph not removed", it) }
        }
        return result

    } catch (failure: Throwable) {
        val confirmedRollback =
            failure is PhotoOperationRolledBackException

        val originalFailure =
            if (confirmedRollback) {
                failure.cause ?: failure
            } else {
                failure
            }

        if (!operationStarted || confirmedRollback) {
            deleteAll(savedReferences).forEach(originalFailure::addSuppressed)
        }

        throw originalFailure
    }
}

/** Deletes every photograph and returns the failures. */
private suspend fun PhotosStorage.deleteAll(references: List<String>): List<Exception> =
    withContext(NonCancellable + Dispatchers.IO) {
        references.asReversed().mapNotNull { reference ->
            try {
                delete(reference)
                null
            } catch (failure: Exception) {
                failure
            }
        }
    }
