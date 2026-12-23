package ocorrencias.grupo2.pda.estga.presentation.incidents

import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem
import ocorrencias.grupo2.pda.estga.rules.StateMachine

/** Tarefas do técnico separadas em por resolver e concluídas, com os títulos das secções. */
data class TechnicianTaskSections(
    val open: List<IncidentFeedItem>,
    val closed: List<IncidentFeedItem>,
    val openTitle: String,
    val closedTitle: String?, // null = secção escondida
)

/** O servidor manda as abertas primeiro: uma fechada já carregada quer dizer que não há mais abertas. */
fun FeedState.technicianSections(): TechnicianTaskSections {
    val (closed, open) = incidents.partition { StateMachine.isClosed(it.state.dbCode) }
    val openCount = if (!hasMore || closed.isNotEmpty()) "${open.size}" else "${open.size}+"
    val closedCount = if (!hasMore) "${closed.size}" else "${closed.size}+"
    val hideClosed = !filter.includeClosed || (closed.isEmpty() && hasMore)
    return TechnicianTaskSections(
        open = open,
        closed = closed,
        openTitle = "Por resolver ($openCount)",
        closedTitle = if (hideClosed) null else "Concluídas ($closedCount)",
    )
}
