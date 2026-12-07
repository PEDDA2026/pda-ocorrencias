package ocorrencias.grupo2.pda.estga.api

import io.ktor.client.request.get
import io.ktor.http.encodeURLPathPart

/**
 * Contrato para obtenção de fotos remotas (permite implementações fake em testes/previews).
 */
interface PhotoSource {
    suspend fun getPhoto(ref: String): AppResult<ByteArray>
}

/**
 * Fotos: obtenção das fotos das ocorrências e respostas a partir do servidor.
 */
open class PhotosApi(
    private val client: ApiClient = ApiClient.default,
) : PhotoSource {

    override suspend fun getPhoto(ref: String): AppResult<ByteArray> {
        val path = buildPhotoPath(ref)
        return client.request("Erro ao carregar foto") {
            get(path)
        }
    }

    suspend fun getDefaultPhoto(): AppResult<ByteArray> = getPhoto(DEFAULT_REF)

    companion object {
        const val DEFAULT_REF = "default"

        internal fun buildPhotoPath(ref: String): String {
            val normalizedRef = ref.trim().ifEmpty { DEFAULT_REF }
            return "photos/${normalizedRef.encodeURLPathPart()}"
        }
    }
}
