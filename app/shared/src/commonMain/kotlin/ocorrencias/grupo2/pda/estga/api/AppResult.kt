package ocorrencias.grupo2.pda.estga.api

sealed interface AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>
    data class Error(
        val message: String,
        val statusCode: Int? = null,
    ) : AppResult<Nothing>
}