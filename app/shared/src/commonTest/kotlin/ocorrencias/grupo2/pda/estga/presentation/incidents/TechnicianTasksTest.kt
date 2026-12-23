package ocorrencias.grupo2.pda.estga.presentation.incidents

import ocorrencias.grupo2.pda.estga.api.StateDto
import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem
import ocorrencias.grupo2.pda.estga.incidents.IncidentFilter
import ocorrencias.grupo2.pda.estga.incidents.IncidentStateUi
import ocorrencias.grupo2.pda.estga.incidents.IncidentStates
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TechnicianTasksTest {

    private fun item(id: Int, state: String) = IncidentFeedItem(
        id = id,
        title = "Ocorrência #$id",
        category = "🕳️ Buraco na via pública",
        state = IncidentStateUi.fromDto(StateDto(1, state)),
        freguesiaName = "Glória e Vera Cruz",
        concelhoName = "Aveiro",
        validationsCount = 0,
        likesCount = 0,
        minutesAgo = 0,
    )

    private val allStates = listOf(
        item(1, IncidentStates.REPORTED),
        item(2, IncidentStates.ASSIGNED_TECHNICIAN),
        item(3, IncidentStates.IN_ANALYSIS),
        item(4, IncidentStates.CLOSED),
    )

    @Test
    fun `splits incidents into open and closed by state`() {
        val sections = FeedState(incidents = allStates).technicianSections()

        assertEquals(listOf(1, 2, 3), sections.open.map { it.id })
        assertEquals(listOf(4), sections.closed.map { it.id })
        assertEquals("Por resolver (3)", sections.openTitle)
        assertEquals("Concluídas (1)", sections.closedTitle)
    }

    @Test
    fun `open count is exact once a closed task arrived and closed count keeps the plus`() {
        val sections = FeedState(incidents = allStates, hasMore = true).technicianSections()

        assertEquals("Por resolver (3)", sections.openTitle)
        assertEquals("Concluídas (1+)", sections.closedTitle)
    }

    @Test
    fun `hides closed section while only open tasks have arrived`() {
        val sections = FeedState(incidents = allStates.take(3), hasMore = true).technicianSections()

        assertEquals("Por resolver (3+)", sections.openTitle)
        assertNull(sections.closedTitle)
    }

    @Test
    fun `hides closed section when only open tasks are requested`() {
        val sections = FeedState(
            incidents = allStates.take(3),
            filter = IncidentFilter(includeClosed = false),
        ).technicianSections()

        assertEquals("Por resolver (3)", sections.openTitle)
        assertNull(sections.closedTitle)
    }

    @Test
    fun `empty list shows both sections with zero`() {
        val sections = FeedState().technicianSections()

        assertEquals("Por resolver (0)", sections.openTitle)
        assertEquals("Concluídas (0)", sections.closedTitle)
    }
}
