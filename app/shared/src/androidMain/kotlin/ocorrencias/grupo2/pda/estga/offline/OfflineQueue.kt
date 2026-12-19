package ocorrencias.grupo2.pda.estga.offline

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.components.LocalPhoto
import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * Fila de envios feitos sem ligação (PEDDA-55).
 *
 * Cada envio é uma pasta `<epochMs>-<uuid>` em [directory], com `pedido.json` e as fotografias.
 * É escrita numa pasta temporária e só entra na fila com o nome final, por isso nunca fica a meio.
 */
class OfflineQueue(
    private val directory: File,
    private val send: suspend (PendingSubmission, List<LocalPhoto>) -> AppResult<*>,
    private val log: (String) -> Unit = {},
    private val now: () -> Long = System::currentTimeMillis,
) {
    // Separados para que guardar um envio não espere pela rede.
    private val synchronizing = Mutex()
    private val files = Mutex()
    private var prepared = false

    private val _pendingCount = MutableStateFlow(0)

    /** Envios pendentes neste dispositivo, de todas as contas. É conhecido depois do primeiro uso da fila. */
    val pendingCount: StateFlow<Int> = _pendingCount.asStateFlow()

    /** Guarda um envio de [userId] no fim da fila. Lança [IOException] se não o conseguir guardar. */
    suspend fun add(userId: Int, submission: PendingSubmission, photos: List<LocalPhoto>) = changeFiles {
        val id = submission.clientId ?: UUID.randomUUID().toString()
        val temporary = directory.resolve("$TEMPORARY_PREFIX$id")
        try {
            if (!temporary.mkdirs()) throw IOException("Não foi possível criar a pasta do envio.")
            photos.forEachIndexed { index, photo -> temporary.photo(index).writeBytes(photo.bytes) }
            val stored = StoredSubmission(userId, submission, photos.map { it.mimeType })
            temporary.resolve(REQUEST_FILE).writeText(Json.encodeToString(stored))

            // Maior do que o último, para manter a ordem mesmo que o relógio recue.
            val time = maxOf(now(), (pending().lastOrNull()?.time ?: 0) + 1)
            if (!temporary.renameTo(directory.resolve("$time-$id"))) {
                throw IOException("Não foi possível guardar o envio.")
            }
        } catch (failure: IOException) {
            temporary.deleteRecursively()
            throw failure
        }
    }

    /**
     * Envia por ordem os pedidos de [userId]. Um envio aceite ou recusado pelo servidor sai da fila;
     * um problema temporário pára a sincronização e mantém os restantes para a próxima vez.
     */
    suspend fun synchronize(userId: Int) = synchronizing.withLock {
        for (folder in changeFiles { pending() }) {
            val (stored, photos) = read(folder) ?: continue
            if (stored.userId != userId) continue

            val result = send(stored.submission, photos)
            if (result is AppResult.Error) {
                if (!result.isFinal()) return@withLock
                log("Envio ${folder.name} recusado pelo servidor (HTTP ${result.statusCode}) e retirado da fila.")
            }
            changeFiles { remove(folder) }
        }
    }

    private suspend fun <T> changeFiles(block: () -> T): T = files.withLock {
        withContext(Dispatchers.IO) {
            if (!prepared) {
                directory.listFiles { file -> file.name.startsWith(TEMPORARY_PREFIX) }?.forEach(File::deleteRecursively)
                prepared = true
            }
            try {
                block()
            } finally {
                _pendingCount.value = pending().size
            }
        }
    }

    private fun pending(): List<File> =
        directory.listFiles { file -> file.time != null }.orEmpty().sortedWith(compareBy({ it.time }, { it.name }))

    private suspend fun read(folder: File): Pair<StoredSubmission, List<LocalPhoto>>? =
        try {
            withContext(Dispatchers.IO) {
                val stored = Json.decodeFromString<StoredSubmission>(folder.resolve(REQUEST_FILE).readText())
                stored to stored.photoTypes.mapIndexed { index, type ->
                    LocalPhoto(bytes = folder.photo(index).readBytes(), mimeType = type)
                }
            }
        } catch (_: IOException) {
            setAside(folder)
        } catch (_: SerializationException) {
            setAside(folder)
        }

    /** Uma pasta ilegível nunca poderá ser enviada: sai da fila, mas os ficheiros ficam no dispositivo. */
    private suspend fun setAside(folder: File): Nothing? {
        log("Envio ${folder.name} ilegível, posto de lado.")
        changeFiles { folder.renameTo(directory.resolve("$UNREADABLE_PREFIX${folder.name}")) }
        return null
    }

    /** Muda primeiro o nome, para que uma interrupção não deixe na fila uma pasta incompleta. */
    private fun remove(folder: File) {
        val temporary = directory.resolve("$TEMPORARY_PREFIX${folder.name}")
        if (folder.renameTo(temporary)) temporary.deleteRecursively() else log("Envio ${folder.name} não removido.")
    }

    private fun File.photo(index: Int): File = resolve("foto$index")

    private val File.time: Long? get() = name.substringBefore('-').toLongOrNull()

    private fun AppResult.Error.isFinal(): Boolean =
        this is AppResult.Rejected && statusCode in FINAL_STATUS_CODES && errorCode != "CONTA_BLOQUEADA"

    private companion object {
        const val REQUEST_FILE = "pedido.json"
        const val TEMPORARY_PREFIX = ".tmp-"
        const val UNREADABLE_PREFIX = ".ilegivel-"

        // Recusas de negócio: repetir daria o mesmo resultado.
        val FINAL_STATUS_CODES = setOf(400, 403, 404, 409, 413, 415)
    }
}
