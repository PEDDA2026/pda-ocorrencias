package ocorrencias.grupo2.pda.estga.offline

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.CategoryDto
import java.io.File
import java.io.IOException

/** Guarda em [file] as últimas categorias recebidas, para se poder reportar sem ligação. */
class CategoryCache(
    private val file: File,
    private val fetch: suspend () -> AppResult<List<CategoryDto>>,
) {
    suspend fun load(): AppResult<List<CategoryDto>> {
        val result = fetch()
        return withContext(Dispatchers.IO) {
            try {
                when (result) {
                    is AppResult.Success -> result.also { file.writeText(Json.encodeToString(it.data)) }
                    is AppResult.Error -> AppResult.Success(Json.decodeFromString<List<CategoryDto>>(file.readText()))
                }
            } catch (_: IOException) {
                result
            } catch (_: SerializationException) {
                result
            }
        }
    }
}
