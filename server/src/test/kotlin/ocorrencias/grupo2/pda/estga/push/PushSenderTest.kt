package ocorrencias.grupo2.pda.estga.push

import kotlinx.coroutines.runBlocking
import ocorrencias.grupo2.pda.estga.repositories.DeviceRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PushSenderTest {

    private class FakeDevices(val byUser: MutableMap<String, Int>) : DeviceRepository {
        override suspend fun save(installationId: String, userId: Int) { byUser[installationId] = userId }
        override suspend fun delete(installationId: String, userId: Int) { byUser.remove(installationId, userId) }
        override suspend fun deleteInvalid(installationId: String) { byUser.remove(installationId) }
        override suspend fun findByUsers(userIds: Collection<Int>) = byUser.filterValues { it in userIds }.keys.toList()
    }

    private val devices = FakeDevices(mutableMapOf("a1" to 1, "a2" to 1, "b1" to 2, "c1" to 3))

    @Test
    fun `sends only to the devices of the given users`() = runBlocking {
        var sentTo = emptyList<String>()
        var sentData = emptyMap<String, String>()
        val sender = PushSender(devices) { ids, data ->
            sentTo = ids
            sentData = data
            PushResult(ids.size, emptyList())
        }

        assertEquals(3, sender.send(listOf(1, 2), incidentId = 123, text = "Olá"))
        assertEquals(setOf("a1", "a2", "b1"), sentTo.toSet())
        // As mesmas chaves que a app lê em PushMessage.fromData
        assertEquals(setOf("notificacaoId", "ocorrenciaId", "texto"), sentData.keys)
        assertEquals("123", sentData["ocorrenciaId"])
        assertEquals("Olá", sentData["texto"])
        assertTrue(sentData.getValue("notificacaoId").toInt() > 0)
    }

    @Test
    fun `invalid devices are deleted`() = runBlocking {
        val sender = PushSender(devices) { ids, _ -> PushResult(ids.size - 1, listOf("a1")) }

        assertEquals(1, sender.send(listOf(1), 1, "x"))
        assertEquals(setOf("a2", "b1", "c1"), devices.byUser.keys)
    }

    @Test
    fun `a failure while sending is not thrown`() = runBlocking {
        val sender = PushSender(devices) { _, _ -> error("Firebase em baixo") }

        assertEquals(0, sender.send(listOf(1), 1, "x"))
    }

    @Test
    fun `nothing is sent without devices or without a client`() = runBlocking {
        var calls = 0
        val sender = PushSender(devices) { _, _ -> calls++; PushResult(0, emptyList()) }

        sender.send(listOf(99), 1, "x")
        sender.send(emptyList(), 1, "x")
        assertEquals(0, calls)
        assertEquals(0, PushSender(devices, client = null).send(listOf(1), 1, "x"))
    }
}
