package ocorrencias.grupo2.pda.estga

import android.os.Build

class AndroidPlatform : Platform {
    override val name: String = "Android ${Build.VERSION.SDK_INT}"
}

actual fun getPlatform(): Platform = AndroidPlatform()

// Vem de PDA_SERVIDOR_URL_ANDROID no .env (omissão: http://127.0.0.1:8080).
// Com 127.0.0.1 usar `adb reverse tcp:8080 tcp:8080` (funciona mesmo com a VPN da UA ligada e em telemóveis USB).
// Mudar para o URL HTTPS público em produção.
actual val defaultServerBaseUrl: String = ServerConfig.ANDROID_URL