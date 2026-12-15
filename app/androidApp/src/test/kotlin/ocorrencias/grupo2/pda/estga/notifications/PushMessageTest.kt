package ocorrencias.grupo2.pda.estga.notifications

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PushMessageTest {
    private val valid = mapOf(
        "notificacaoId" to "7",
        "ocorrenciaId" to "123",
        "texto" to "Nova ocorrência em Águeda",
    )

    @Test
    fun readsValidData() {
        assertEquals(PushMessage(7, 123, "Nova ocorrência em Águeda"), PushMessage.fromData(valid))
    }

    @Test
    fun rejectsMissingFields() {
        valid.keys.forEach { key -> assertNull(PushMessage.fromData(valid - key), "sem $key") }
    }

    @Test
    fun rejectsInvalidValues() {
        assertNull(PushMessage.fromData(valid + ("ocorrenciaId" to "abc")))
        assertNull(PushMessage.fromData(valid + ("texto" to " ")))
    }
}
