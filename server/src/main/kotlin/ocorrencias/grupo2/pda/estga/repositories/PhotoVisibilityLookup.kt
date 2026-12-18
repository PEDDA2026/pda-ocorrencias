package ocorrencias.grupo2.pda.estga.repositories

import ocorrencias.grupo2.pda.estga.bd.SessaoBd
import ocorrencias.grupo2.pda.estga.bd.photoVisible

/**
 * Determines whether a photograph is visible to the requesting user.
 *
 * A null userId represents an anonymous visitor.
 * Implementations must enforce the visibility rules of the
 * associated incident or response.
 */
fun interface PhotoVisibilityLookup {
    suspend fun isVisible(
        reference: String,
        userId: Int?,
    ): Boolean
}

class DatabasePhotoVisibilityLookup(private val bd: SessaoBd) : PhotoVisibilityLookup {
    override suspend fun isVisible(reference: String, userId: Int?): Boolean =
        bd.photoVisible(reference, userId)
}
