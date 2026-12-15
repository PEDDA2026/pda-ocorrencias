package ocorrencias.grupo2.pda.estga.push

import kotlinx.coroutines.CancellationException
import ocorrencias.grupo2.pda.estga.repositories.DeviceRepository
import org.slf4j.LoggerFactory
import kotlin.random.Random

/** Resultado de um envio: quantos telemóveis aceitaram e quais já não existem. */
data class PushResult(
    val sentCount: Int,
    val invalidInstallationIds: List<String>,
)

/** Quem entrega as mensagens (o Firebase; um falso nos testes). */
fun interface PushClient {
    suspend fun send(installationIds: List<String>, data: Map<String, String>): PushResult
}

/**
 * Envia notificações push a contas (PEDDA-54).
 *
 * Nunca lança erros: uma falha no envio fica no log e não estraga o pedido que o originou.
 * Chamar depois de a operação estar gravada na BD, fora da transação.
 *
 * @param client `null` = sem chave do Firebase: não envia nada.
 */
class PushSender(
    private val devices: DeviceRepository,
    private val client: PushClient?,
) {
    private val log = LoggerFactory.getLogger(PushSender::class.java)

    /**
     * Envia [text] aos telemóveis das contas [userIds]; tocar na notificação abre [incidentId].
     * O texto passa pelo Firebase: curto e sem dados pessoais.
     *
     * @return número de telemóveis a que o Firebase aceitou entregar.
     */
    suspend fun send(userIds: Collection<Int>, incidentId: Int, text: String): Int {
        if (client == null || userIds.isEmpty()) return 0

        return try {
            val installationIds = devices.findByUsers(userIds)
            if (installationIds.isEmpty()) return 0

            // Chaves lidas pela app em PushMessage.fromData
            val result = client.send(
                installationIds,
                mapOf(
                    "notificacaoId" to Random.nextInt(1, Int.MAX_VALUE).toString(),
                    "ocorrenciaId" to incidentId.toString(),
                    "texto" to text,
                ),
            )
            result.invalidInstallationIds.forEach { devices.deleteInvalid(it) }
            result.sentCount
        } catch (erro: CancellationException) {
            throw erro
        } catch (erro: Exception) {
            log.error("Falha ao enviar push da ocorrência {}", incidentId, erro)
            0
        }
    }
}
