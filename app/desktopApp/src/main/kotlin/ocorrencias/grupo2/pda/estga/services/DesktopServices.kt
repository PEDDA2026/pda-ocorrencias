package ocorrencias.grupo2.pda.estga.services

import ocorrencias.grupo2.pda.estga.components.LocalPhoto
import ocorrencias.grupo2.pda.estga.defaultServerBaseUrl
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.io.FilenameFilter
import java.net.URI

/**
 * Serviços específicos da plataforma Desktop (URL do servidor, abertura de ligações
 * no navegador e seleção + validação + compressão de fotos locais).
 */
class DesktopServices(
    val serverUrl: String = resolveServerUrl(),
    private val compressor: DesktopImageCompressor = DesktopImageCompressor.Default,
    private val filePicker: (max: Int, parent: Frame?) -> List<File> = { _, parent ->
        openNativePhotoDialog(parent, compressor)
    },
    private val urlOpener: (URI) -> Boolean = ::openUriOnHost,
) {
    /**
     * Abre [url] no navegador predefinido do sistema operativo.
     * Usa `Desktop.getDesktop().browse(...)` quando suportado; caso contrário, recorre a `xdg-open` em Linux.
     */
    fun openLink(url: String): Boolean {
        val normalized = url.trim()
        if (normalized.isEmpty()) return false

        val uri = runCatching { URI(normalized) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return false
        if (uri.host.isNullOrBlank()) return false

        return runCatching { urlOpener(uri) }.getOrDefault(false)
    }

    /**
     * Abre o diálogo nativo para escolher até [max] fotos (normalmente `MAX_PHOTOS - jáEscolhidas`),
     * valida extensão + magic bytes, comprime cada foto e corta a lista ao limite [max].
     */
    fun choosePhotos(max: Int, parent: Frame? = null): List<LocalPhoto> {
        if (max <= 0) return emptyList()
        val selectedFiles = filePicker(max, parent)
        return processSelectedFiles(selectedFiles, max)
    }

    internal fun processSelectedFiles(files: List<File>, max: Int): List<LocalPhoto> {
        if (max <= 0 || files.isEmpty()) return emptyList()

        val result = mutableListOf<LocalPhoto>()
        for (file in files) {
            if (result.size >= max) break
            if (!file.isFile || !file.canRead()) continue
            if (!compressor.hasSupportedExtension(file.name)) continue

            val rawBytes = runCatching { file.readBytes() }.getOrNull() ?: continue
            if (compressor.detectFormat(rawBytes) == null) continue

            val compressed = compressor.compressToLocalPhoto(rawBytes, file.name) ?: continue
            result += compressed
        }
        return result
    }

    companion object {
        const val MAX_PHOTOS = 6
        private const val WINDOWS_IMAGE_FILTER = "*.jpg;*.jpeg;*.png;*.webp"

        fun remainingPhotoSlots(currentCount: Int): Int =
            (MAX_PHOTOS - currentCount.coerceAtLeast(0)).coerceAtLeast(0)

        /**
         * Endereço único do servidor (usado por todas as APIs, incluindo `TilesApi` — sem URL separado para o mapa).
         * Prioridade: `PDA_SERVIDOR_URL` → `PDA_SERVIDOR_URL_DESKTOP` → [fallback] (`.env` / `http://localhost:8080`).
         */
        fun resolveServerUrl(
            env: (String) -> String? = System::getenv,
            fallback: String = defaultServerBaseUrl,
        ): String = env("PDA_SERVIDOR_URL")?.trim()?.takeIf { it.isNotEmpty() }
            ?: env("PDA_SERVIDOR_URL_DESKTOP")?.trim()?.takeIf { it.isNotEmpty() }
            ?: fallback

        private fun openNativePhotoDialog(
            parent: Frame?,
            compressor: DesktopImageCompressor,
        ): List<File> {
            val dialog = FileDialog(parent, "Escolher fotos", FileDialog.LOAD)
            return try {
                dialog.isMultipleMode = true
                dialog.file = WINDOWS_IMAGE_FILTER
                dialog.filenameFilter = FilenameFilter { _, name ->
                    name != null && compressor.hasSupportedExtension(name)
                }
                dialog.isVisible = true
                dialog.files?.toList().orEmpty()
            } finally {
                dialog.dispose()
            }
        }

        private fun openUriOnHost(uri: URI): Boolean {
            if (Desktop.isDesktopSupported()) {
                val desktop = Desktop.getDesktop()
                if (desktop.isSupported(Desktop.Action.BROWSE)) {
                    desktop.browse(uri)
                    return true
                }
            }
            val osName = System.getProperty("os.name").orEmpty().lowercase()
            if ("linux" in osName) {
                ProcessBuilder("xdg-open", uri.toString()).start()
                return true
            }
            return false
        }
    }
}
