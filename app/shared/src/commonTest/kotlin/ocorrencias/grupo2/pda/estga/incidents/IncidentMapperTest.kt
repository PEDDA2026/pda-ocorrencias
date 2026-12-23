package ocorrencias.grupo2.pda.estga.incidents

import ocorrencias.grupo2.pda.estga.api.CategoryDto
import ocorrencias.grupo2.pda.estga.api.FreguesiaDto
import ocorrencias.grupo2.pda.estga.api.IncidentDetailDto
import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.api.ResponseDto
import ocorrencias.grupo2.pda.estga.api.StateDto
import ocorrencias.grupo2.pda.estga.geo.Coordinate
import ocorrencias.grupo2.pda.estga.geo.distanceMeters
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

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
    fun toFeedItem_comUserLocationCalculaDistanciaHaversineMesmoComDtoZero() {
        val summary = IncidentSummaryDto(
            id = 11,
            title = "Buraco na estrada",
            category = "🕳️ Buraco na via pública",
            state = StateDto(id = 1, state = "REPORTADA", textColor = "#E08A00", bgColor = "#FEF3C7"),
            freguesiaName = "Glória e Vera Cruz",
            concelhoName = "Aveiro",
            distanceMeters = 0,
            validationsCount = 2,
            interactionsCount = 3,
            dateIso8601 = "2026-12-16T12:00:00.000Z",
            isHidden = false,
            photos = emptyList(),
            x = -8.6594,
            y = 40.6332,
        )
        val userLocation = Coordinate(lat = 40.6305, lon = -8.6575)
        val expectedMeters = distanceMeters(userLocation, Coordinate(lat = 40.6332, lon = -8.6594)).roundToInt()

        val feedItem = IncidentMapper.toFeedItem(summary, userLocation = userLocation)

        assertTrue(expectedMeters > 0)
        assertEquals(expectedMeters, feedItem.distanceMeters)
        assertEquals("a $expectedMeters m", feedItem.formatDistance())
        assertEquals("Glória e Vera Cruz · Aveiro · a $expectedMeters m", feedItem.formatLocationLine())
    }

    @Test
    fun toFeedItem_semUserLocationEComDtoZeroOmiteDistancia() {
        val summary = IncidentSummaryDto(
            id = 12,
            title = "Poste apagado",
            category = "💡 Iluminação pública",
            state = StateDto(id = 1, state = "REPORTADA", textColor = "#E08A00", bgColor = "#FEF3C7"),
            freguesiaName = "Glória e Vera Cruz",
            concelhoName = "Aveiro",
            distanceMeters = 0,
            validationsCount = 1,
            interactionsCount = 0,
            dateIso8601 = "2026-12-16T12:00:00.000Z",
            isHidden = false,
            photos = emptyList(),
            x = -8.6594,
            y = 40.6332,
        )

        val feedItem = IncidentMapper.toFeedItem(summary)

        assertNull(feedItem.distanceMeters)
        assertNull(feedItem.formatDistance())
        assertEquals("Glória e Vera Cruz · Aveiro", feedItem.formatLocationLine())
    }

    @Test
    fun toFeedItem_comUserLocationNasMesmasCoordenadasDevolveZero() {
        val summary = IncidentSummaryDto(
            id = 13,
            title = "Passadeira desgastada",
            category = "🕳️ Buraco na via pública",
            state = StateDto(id = 1, state = "REPORTADA", textColor = "#E08A00", bgColor = "#FEF3C7"),
            freguesiaName = "Glória e Vera Cruz",
            concelhoName = "Aveiro",
            distanceMeters = 0,
            validationsCount = 0,
            interactionsCount = 0,
            dateIso8601 = "2026-12-16T12:00:00.000Z",
            isHidden = false,
            photos = emptyList(),
            x = -8.6594,
            y = 40.6332,
        )
        val userLocation = Coordinate(lat = 40.6332, lon = -8.6594)

        val feedItem = IncidentMapper.toFeedItem(summary, userLocation = userLocation)

        assertEquals(0, feedItem.distanceMeters)
        assertEquals("a 0 m", feedItem.formatDistance())
        assertEquals("Glória e Vera Cruz · Aveiro · a 0 m", feedItem.formatLocationLine())
    }

    @Test
    fun toFeedItem_comCoordenadasZeroUsaFallbackDoDto() {
        val userLocation = Coordinate(lat = 40.6305, lon = -8.6575)
        val summaryWithPositiveFallback = IncidentSummaryDto(
            id = 14,
            title = "Sem coordenadas com fallback",
            category = "🕳️ Buraco na via pública",
            state = StateDto(id = 1, state = "REPORTADA", textColor = "#E08A00", bgColor = "#FEF3C7"),
            freguesiaName = "Glória e Vera Cruz",
            concelhoName = "Aveiro",
            distanceMeters = 420,
            validationsCount = 0,
            interactionsCount = 0,
            dateIso8601 = "2026-12-16T12:00:00.000Z",
            isHidden = false,
            photos = emptyList(),
            x = 0.0,
            y = 0.0,
        )
        val summaryWithZeroFallback = summaryWithPositiveFallback.copy(id = 15, distanceMeters = 0)

        assertEquals(420, IncidentMapper.toFeedItem(summaryWithPositiveFallback, userLocation).distanceMeters)
        assertNull(IncidentMapper.toFeedItem(summaryWithZeroFallback, userLocation).distanceMeters)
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
            categories = listOf(CategoryDto(id = 1, name = "Inundação", radiusMeters = 10000)),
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
