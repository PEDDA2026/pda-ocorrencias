package ocorrencias.grupo2.pda.estga.photos

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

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
 */
suspend fun <T> PhotosStorage.withSavedPhotos(
    photos: List<ByteArray>,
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

        return operation(savedReferences.toList())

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
            withContext(NonCancellable + Dispatchers.IO) {
                savedReferences.asReversed().forEach { reference ->
                    try {
                        delete(reference)
                    } catch (cleanupFailure: Exception) {
                        originalFailure.addSuppressed(cleanupFailure)
                    }
                }
            }
        }

        throw originalFailure
    }
}