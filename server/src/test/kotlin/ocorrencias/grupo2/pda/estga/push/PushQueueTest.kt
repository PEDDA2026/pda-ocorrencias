package ocorrencias.grupo2.pda.estga.push

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import ocorrencias.grupo2.pda.estga.repositories.DeviceRepository
import kotlin.test.Test
import kotlin.test.assertEquals

class PushQueueTest {

    private val devices = object : DeviceRepository {
        override suspend fun save(installationId: String, userId: Int) = Unit
        override suspend fun delete(installationId: String, userId: Int) = Unit
        override suspend fun deleteInvalid(installationId: String) = Unit
        override suspend fun findByUsers(userIds: Collection<Int>) = userIds.map { "fid-$it" }
    }

    private fun event(incidentId: Int) = PushEvent(listOf(1), incidentId, "x")

    @Test
    fun `publish does not wait and close sends what is left in order`() = runBlocking {
        val firebase = CompletableDeferred<Unit>() // Firebase "lento": só responde quando deixarmos
        val sent = mutableListOf<String?>()
        val queue = PushQueue(PushSender(devices) { ids, data ->
            firebase.await()
            sent += data["ocorrenciaId"]
            PushResult(ids.size, emptyList())
        })

        (1..3).forEach { queue.publish(event(it)) }
        assertEquals(emptyList(), sent.toList())

        firebase.complete(Unit)
        queue.close()
        assertEquals(listOf<String?>("1", "2", "3"), sent)
    }

    @Test
    fun `a failed push does not stop the next ones`() = runBlocking {
        val sent = mutableListOf<String?>()
        val queue = PushQueue(PushSender(devices) { ids, data ->
            if (data["ocorrenciaId"] == "1") error("Firebase em baixo")
            sent += data["ocorrenciaId"]
            PushResult(ids.size, emptyList())
        })

        queue.publish(event(1))
        queue.publish(event(2))
        queue.close()
        assertEquals(listOf<String?>("2"), sent)
    }

    @Test
    fun `publishing after close is ignored`() = runBlocking {
        var calls = 0
        val queue = PushQueue(PushSender(devices) { _, _ -> calls++; PushResult(1, emptyList()) })

        queue.close()
        queue.publish(event(1))
        assertEquals(0, calls)
    }
}
