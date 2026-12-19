package ocorrencias.grupo2.pda.estga.offline

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.CreateIncidentRequest
import ocorrencias.grupo2.pda.estga.api.CreateResponseRequest
import ocorrencias.grupo2.pda.estga.components.LocalPhoto
import java.io.IOException
import java.nio.file.Files
import java.util.UUID
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OfflineQueueTest {

    private val root = Files.createTempDirectory("pda-fila-test").toFile()
    private val directory = root.resolve("fila")
    private val sent = mutableListOf<Pair<PendingSubmission, List<LocalPhoto>>>()
    private val logs = mutableListOf<String>()
    private var time = 1_000L
    private var reply: suspend (PendingSubmission) -> AppResult<*> = { AppResult.Success(Unit) }

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    private fun queue() = OfflineQueue(
        directory = directory,
        send = { submission, photos ->
            sent += submission to photos
            reply(submission)
        },
        log = logs::add,
        now = { time },
    )

    private fun incident(title: String) = PendingSubmission.Incident(
        CreateIncidentRequest(
            title = title,
            x = -8.6,
            y = 40.6,
            categoryIds = listOf(1),
            clientId = UUID.randomUUID().toString(),
        ),
    )

    private val photos = listOf(LocalPhoto(byteArrayOf(1, 2), "image/jpeg"), LocalPhoto(byteArrayOf(3), "image/png"))

    private fun folders(): List<String> = directory.list().orEmpty().sorted()

    @Test
    fun `submissions are sent in order with their photos, even if the clock goes back`() = runBlocking {
        val queue = queue()
        val response = PendingSubmission.Response(7, CreateResponseRequest("A caminho", UUID.randomUUID().toString()))
        val submissions = listOf(incident("Primeira"), response, incident("Terceira"), incident("Quarta"))
        for ((index, submission) in submissions.withIndex()) {
            time = listOf(5_000L, 5_000L, 10L, 6_000L)[index]
            queue.add(1, submission, photos)
        }
        assertEquals(4, queue.pendingCount.value)
        assertTrue(folders().first().matches(Regex("5000-[0-9a-f-]{36}")))

        queue.synchronize(1)

        assertEquals(submissions.map { it to photos }, sent)
        assertEquals(emptyList(), folders())
        assertEquals(0, queue.pendingCount.value)
    }

    @Test
    fun `temporary problems stop the queue and keep everything`() = runBlocking {
        val queue = queue()
        queue.add(1, incident("Primeira"), photos)
        queue.add(1, incident("Segunda"), emptyList())
        val before = folders()
        val problems = listOf(
            AppResult.NoConnection(),
            AppResult.ServerFailure(statusCode = 500),
            AppResult.ServerFailure(statusCode = 503),
            AppResult.Rejected("Sessão expirada", 401),
            AppResult.Rejected("Conta bloqueada", 403, "CONTA_BLOQUEADA"),
            AppResult.Rejected("Tempo esgotado", 408),
            AppResult.Rejected("Demasiados pedidos", 429),
        )

        for (problem in problems) {
            sent.clear()
            reply = { problem }
            queue.synchronize(1)
            assertEquals(1, sent.size, "$problem")
            assertEquals(before, folders(), "$problem")
        }
        assertEquals(2, queue.pendingCount.value)
    }

    @Test
    fun `refused submissions leave the queue, are logged without personal data and do not stop it`() = runBlocking {
        val queue = queue()
        val statuses = listOf(400, 403, 404, 409, 413, 415)
        for (status in statuses) queue.add(1, incident("Recusa $status"), photos)
        queue.add(1, incident("Aceite"), photos)
        reply = { submission ->
            val status = (submission as PendingSubmission.Incident).request.title.substringAfter(' ', "").toIntOrNull()
            if (status == null) AppResult.Success(Unit) else AppResult.Rejected("mensagem privada", status)
        }

        queue.synchronize(1)

        assertEquals(7, sent.size)
        assertEquals(emptyList(), folders())
        assertEquals(statuses.size, logs.size)
        statuses.zip(logs).forEach { (status, log) -> assertTrue("$status" in log) }
        assertFalse(logs.any { "privada" in it || "Recusa" in it })
    }

    @Test
    fun `submissions wait for the account that made them`() = runBlocking {
        val queue = queue()
        val mine = incident("Minha")
        val other = incident("De outra conta")
        queue.add(2, other, emptyList())
        queue.add(1, mine, emptyList())

        queue.synchronize(1)
        assertEquals(listOf<PendingSubmission>(mine), sent.map { it.first })
        assertEquals(1, queue.pendingCount.value)

        queue.synchronize(2)
        assertEquals(listOf<PendingSubmission>(mine, other), sent.map { it.first })
    }

    @Test
    fun `reopened queue keeps its submissions and clears interrupted ones`() = runBlocking {
        val submission = incident("Guardada")
        queue().add(1, submission, photos)
        directory.resolve(".tmp-interrompido").mkdirs()
        directory.resolve(".tmp-interrompido/foto0").writeBytes(byteArrayOf(1))

        val reopened = queue()
        reopened.synchronize(99)
        assertEquals(1, reopened.pendingCount.value)
        assertFalse(directory.resolve(".tmp-interrompido").exists())

        reopened.synchronize(1)
        assertEquals(listOf(submission to photos), sent.toList())
    }

    @Test
    fun `broken folders are set aside and do not block the queue`() = runBlocking {
        directory.resolve("1-sem-pedido").mkdirs()
        directory.resolve("2-json-estragado").mkdirs()
        directory.resolve("2-json-estragado/pedido.json").writeText("{")
        val queue = queue()
        queue.add(1, incident("Sem foto"), photos)
        assertTrue(directory.listFiles().orEmpty().single { it.name.startsWith("1000-") }.resolve("foto1").delete())
        val good = incident("Boa")
        queue.add(1, good, photos)

        queue.synchronize(1)
        queue.synchronize(1)

        assertEquals(listOf(good to photos), sent.toList())
        assertEquals(0, queue.pendingCount.value)
        assertEquals(3, logs.size)
        assertEquals(3, folders().count { it.startsWith(".ilegivel-") })
    }

    @Test
    fun `simultaneous synchronizations send each submission once and adding does not wait for them`() = runBlocking {
        val queue = queue()
        val submissions = (1..3).map { incident("Ocorrência $it") }
        for (submission in submissions) queue.add(1, submission, emptyList())
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        reply = {
            started.complete(Unit)
            release.await()
            AppResult.Success(Unit)
        }

        val synchronizations = List(2) { async(Dispatchers.Default) { queue.synchronize(1) } }
        started.await()
        val late = incident("Durante o envio")
        queue.add(1, late, emptyList())
        release.complete(Unit)
        synchronizations.forEach { it.await() }

        assertEquals(submissions + late, sent.map { it.first })
        assertEquals(0, queue.pendingCount.value)
    }

    @Test
    fun `cancelled synchronization keeps the submission for a retry with the same id`() = runBlocking {
        val queue = queue()
        val submission = incident("Interrompida")
        queue.add(1, submission, emptyList())
        val started = CompletableDeferred<Unit>()
        reply = {
            started.complete(Unit)
            CompletableDeferred<AppResult<*>>().await()
        }
        val synchronization = launch { queue.synchronize(1) }
        started.await()
        synchronization.cancel()
        synchronization.join()

        reply = { AppResult.Success(Unit) }
        queue.synchronize(1)

        assertEquals(listOf<PendingSubmission>(submission, submission), sent.map { it.first })
        assertEquals(0, queue.pendingCount.value)
    }

    @Test
    fun `submission that cannot be stored is reported`() = runBlocking {
        root.resolve("fila").writeText("não é uma pasta")

        assertFailsWith<IOException> { queue().add(1, incident("Sem espaço"), photos) }
        Unit
    }
}
