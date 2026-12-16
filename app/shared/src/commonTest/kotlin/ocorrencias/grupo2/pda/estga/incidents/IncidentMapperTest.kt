package ocorrencias.grupo2.pda.estga.incidents

import ocorrencias.grupo2.pda.estga.api.CategoryDto
import ocorrencias.grupo2.pda.estga.api.FreguesiaDto
import ocorrencias.grupo2.pda.estga.api.IncidentDetailDto
import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.api.ResponseDto
import ocorrencias.grupo2.pda.estga.api.StateDto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class IncidentMapperTest {

    @Test
    fun toFeedItem_converteSummaryDtoParaIncidentFeedItem() {
        val summary = IncidentSummaryDto(
            id = 10,
            title = "Buraco na estrada",
            category = "🕳️ Buraco na via pública",
            state = StateDto(id = 1, state = "REPORTADA", textColor = "#E08A00", bgColor = "#FEF3C7"),
            freguesiaName = "Glória e Vera Cruz",
            concelhoName = "Aveiro",
            distanceMeters = 350,
            validationsCount = 5,
            interactionsCount = 12,
            dateIso8601 = "2026-12-16T12:00:00.000Z",
            isHidden = false,
            photos = listOf("photo1.jpg")
        )

        val feedItem = IncidentMapper.toFeedItem(summary)

        assertEquals(10, feedItem.id)
        assertEquals("Buraco na estrada", feedItem.title)
        assertEquals("🕳️ Buraco na via pública", feedItem.category)
        assertEquals("REPORTADA", feedItem.state.dbCode)
        assertEquals("Glória e Vera Cruz", feedItem.freguesiaName)
        assertEquals("Aveiro", feedItem.concelhoName)
        assertEquals(350, feedItem.distanceMeters)
        assertEquals(5, feedItem.validationsCount)
        assertEquals(12, feedItem.likesCount)
    }

    @Test
    fun toDomain_converteDetailDtoParaDomainModel() {
        val detail = IncidentDetailDto(
            id = 42,
            title = "Inundação na avenida",
            description = "Água a subir rapidamente junto ao canal.",
            x = -8.6575,
            y = 40.6303,
            dateIso8601 = "2026-12-16T10:30:00.000Z",
            isHidden = false,
            state = StateDto(id = 3, state = "EM ANÁLISE", textColor = "#1976C9", bgColor = "#DBEAFE"),
            reporterName = "João Silva",
            reporterId = 7,
            freguesia = FreguesiaDto(
                id = "010517",
                name = "Glória e Vera Cruz",
                officialName = "União das freguesias de Glória e Vera Cruz",
                concelhoId = "0105",
                concelhoName = "Aveiro",
                distritoId = "01",
                distritoName = "Aveiro"
            ),
            photos = listOf("foto1.jpg", "foto2.jpg"),
            categories = listOf(CategoryDto(id = 1, category = "Inundação", validationRadius = 10000.0)),
            validationsCount = 8,
            invalidationsCount = 1,
            interactionsCount = 15,
            assignedTechnicians = emptyList(),
            responses = listOf(
                ResponseDto(
                    id = 100,
                    description = "Técnico a caminho.",
                    dateIso8601 = "2026-12-16T11:00:00.000Z",
                    userId = 99,
                    userName = "Carlos Técnico",
                    userRole = "TECNICO",
                    photos = listOf("resp1.jpg")
                )
            )
        )

        val incident = IncidentMapper.toDomain(detail)

        assertEquals(42, incident.id)
        assertEquals("Inundação na avenida", incident.title)
        assertEquals("Água a subir rapidamente junto ao canal.", incident.description)
        assertEquals(-8.6575, incident.x)
        assertEquals(40.6303, incident.y)
        assertEquals("EM ANÁLISE", incident.state.state)

        assertNotNull(incident.freguesia)
        assertEquals("Glória e Vera Cruz", incident.freguesia?.name)
        assertEquals("Aveiro", incident.freguesia?.concelho?.name)
        assertEquals("Aveiro", incident.freguesia?.concelho?.distrito?.name)

        assertEquals(2, incident.fotos.size)
        assertEquals("foto1.jpg", incident.fotos[0].photo)

        assertEquals(1, incident.responses.size)
        assertEquals("Técnico a caminho.", incident.responses[0].description)
        assertEquals("Carlos Técnico", incident.responses[0].user.name)
        assertEquals(1, incident.responses[0].photos.size)
        assertEquals("resp1.jpg", incident.responses[0].photos[0].photo)
    }
}
