package ocorrencias.grupo2.pda.estga.api

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.defaultServerBaseUrl
import ocorrencias.grupo2.pda.estga.getPlatform

/**
 * Cliente HTTP partilhado por todas as classes `*Api`.
 *
 * Cada função de uma `*Api` faz o pedido dentro de [request], que trata de forma
 * igual para todos: sucesso, servidor recusou (4xx), falha do servidor (5xx) e
 * sem ligação. Os caminhos são relativos a [baseUrl] (ex.: `get("states")`).
 *
 * O motor HTTP é o que estiver no classpath de cada plataforma (OkHttp no
 * Android e no desktop).
 */
class ApiClient(
    val baseUrl: String = defaultServerBaseUrl,
    val sessionStore: SessionStore = InMemorySessionStore(),
) {
    private val serverUrl = Url(baseUrl.trimEnd('/') + "/")
    private val platformId = getPlatform().apiId

    @PublishedApi
    internal val httpClient: HttpClient = HttpClient {
        expectSuccess = false
        install(ContentNegotiation) {
            json(json)
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 15_000
            connectTimeoutMillis = 10_000
            socketTimeoutMillis = 15_000
        }
        defaultRequest {
            val sameServer = url.host.isEmpty() ||
                (url.host == serverUrl.host && url.protocol == serverUrl.protocol && url.port == serverUrl.port)
            url(baseUrl.trimEnd('/') + "/")
            if (sameServer) {
                header(PLATFORM_HEADER, platformId)
                sessionStore.read()?.let { bearerAuth(it.token) }
            }
        }
    }

    /**
     * Faz o pedido [call] e devolve o corpo como [T] num [AppResult].
     * [fallbackMessage] é usado quando o servidor recusa sem enviar mensagem.
     */
    suspend inline fun <reified T> request(
        fallbackMessage: String = "O pedido não foi aceite pelo servidor.",
        noinline call: suspend HttpClient.() -> HttpResponse,
    ): AppResult<T> = execute(fallbackMessage, call) { it.body<T>() }

    @PublishedApi
    internal suspend fun <T> execute(
        fallbackMessage: String,
        call: suspend HttpClient.() -> HttpResponse,
        decode: suspend (HttpResponse) -> T,
    ): AppResult<T> {
        val response = try {
            httpClient.call()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return AppResult.NoConnection()
        }

        val status = response.status.value
        if (status in 200..299) {
            return try {
                AppResult.Success(decode(response))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppResult.ServerFailure("Resposta inesperada do servidor.", status)
            }
        }

        val error = try {
            json.decodeFromString<ApiErrorResponse>(response.bodyAsText())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        val sessionRejected = (status == HttpStatusCode.Unauthorized.value &&
            error?.codigoErro != "CREDENCIAIS_INVALIDAS") ||
            (status == HttpStatusCode.Forbidden.value && error?.codigoErro == "CONTA_BLOQUEADA")
        val authorization = response.call.request.headers[HttpHeaders.Authorization]
        if (sessionRejected && authorization?.startsWith("Bearer ") == true) {
            withContext(Dispatchers.IO) {
                try {
                    sessionStore.clearIfTokenMatches(authorization.removePrefix("Bearer "))
                } catch (_: IllegalStateException) {
                    return@withContext
                }
            }
        }
        return errorFromStatus(status, error?.mensagem, fallbackMessage, error?.codigoErro)
    }

    /** Fecha o motor HTTP quando o proprietário das APIs termina. */
    fun close() {
        httpClient.close()
    }

    companion object {
        /** Plataforma que faz o pedido: `android` ou `desktop`. */
        const val PLATFORM_HEADER = "X-PDA-Plataforma"

        val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        /** Instância usada por omissão pelas classes `*Api`. */
        val default: ApiClient by lazy { ApiClient() }
    }
}

/** Traduz uma resposta de erro HTTP no [AppResult.Error] certo. Sem Ktor: testável à parte. */
internal fun errorFromStatus(
    status: Int,
    serverMessage: String?,
    fallbackMessage: String,
    errorCode: String? = null,
): AppResult.Error = when (status) {
    in 400..499 -> AppResult.Rejected(
        message = serverMessage?.takeIf { it.isNotBlank() } ?: "$fallbackMessage (HTTP $status)",
        statusCode = status,
        errorCode = errorCode,
    )
    else -> AppResult.ServerFailure(statusCode = status)
}
