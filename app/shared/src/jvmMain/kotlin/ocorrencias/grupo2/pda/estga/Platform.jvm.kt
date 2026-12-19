package ocorrencias.grupo2.pda.estga

class JVMPlatform: Platform {
    override val name: String = "Java ${System.getProperty("java.version")}"
    override val apiId: String = "desktop"
}

actual fun getPlatform(): Platform = JVMPlatform()

// Variável de ambiente PDA_SERVIDOR_URL_DESKTOP (se definida ao correr) ou o valor do .env na compilação
// (omissão: http://localhost:8080).
actual val defaultServerBaseUrl: String =
    System.getenv("PDA_SERVIDOR_URL_DESKTOP")?.takeIf { it.isNotBlank() } ?: ServerConfig.DESKTOP_URL