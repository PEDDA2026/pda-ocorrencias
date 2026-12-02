package ocorrencias.grupo2.pda.estga

class JVMPlatform: Platform {
    override val name: String = "Java ${System.getProperty("java.version")}"
}

actual fun getPlatform(): Platform = JVMPlatform()

actual val defaultServerBaseUrl: String = "http://localhost:8080"