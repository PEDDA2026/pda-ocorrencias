package ocorrencias.grupo2.pda.estga

import android.os.Build

class AndroidPlatform : Platform {
    override val name: String = "Android ${Build.VERSION.SDK_INT}"
    override val apiId: String = "android"
}

actual fun getPlatform(): Platform = AndroidPlatform()

@Volatile
private var androidServerBaseUrl: String = "http://127.0.0.1:8080"

/** Called at application startup before creating the shared API client. */
fun configureAndroidServerBaseUrl(baseUrl: String) {
    androidServerBaseUrl = baseUrl
}

actual val defaultServerBaseUrl: String
    get() = androidServerBaseUrl
