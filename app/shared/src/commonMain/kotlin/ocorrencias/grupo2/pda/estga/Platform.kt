package ocorrencias.grupo2.pda.estga

interface Platform {
    val name: String

    /** Value of the `X-PDA-Plataforma` header sent to the API. */
    val apiId: String
}

expect fun getPlatform(): Platform
expect val defaultServerBaseUrl: String