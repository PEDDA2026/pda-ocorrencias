package ocorrencias.grupo2.pda.estga.push

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.slf4j.LoggerFactory

/** Aviso a enviar às contas [userIds]; tocar na notificação abre [incidentId]. */
data class PushEvent(
    val userIds: Collection<Int>,
    val incidentId: Int,
    val text: String,
)

/**
 * Fila de avisos: as rotas publicam com [publish] e respondem logo; uma corrotina
 * fica a ouvir e envia-os um a um pelo [PushSender] (telemóveis na tabela `device`,
 * entrega pelo Firebase).
 *
 * A fila está só em memória: o que estiver por enviar perde-se se o servidor for abaixo.
 */
class PushQueue(private val sender: PushSender) {
    private val log = LoggerFactory.getLogger(PushQueue::class.java)
    private val events = Channel<PushEvent>(CAPACITY)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val listener = scope.launch {
        for (event in events) {
            sender.send(event.userIds, event.incidentId, event.text)
        }
    }

    /** Não espera pelo envio. Chamar só depois de a operação estar gravada na BD. */
    fun publish(event: PushEvent) {
        if (events.trySend(event).isFailure) {
            log.warn("Push da ocorrência {} descartado: fila cheia ou servidor a parar.", event.incidentId)
        }
    }

    /** Deixa de aceitar avisos e dá alguns segundos para enviar os que faltam. */
    suspend fun close() {
        events.close()
        withTimeoutOrNull(CLOSE_TIMEOUT_MS) { listener.join() }
            ?: log.warn("Servidor parado com notificações push por enviar.")
        scope.cancel()
    }

    private companion object {
        const val CAPACITY = 1_000
        const val CLOSE_TIMEOUT_MS = 5_000L
    }
}
