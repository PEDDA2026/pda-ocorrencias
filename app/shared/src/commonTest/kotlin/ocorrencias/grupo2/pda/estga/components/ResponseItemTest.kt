package ocorrencias.grupo2.pda.estga.components

import ocorrencias.grupo2.pda.estga.api.ResponseDto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

class ResponseItemTest {

    private val dto = ResponseDto(
        id = 3,
        description = "Equipa no local.",
        dateIso8601 = "2026-12-20T14:00:00Z",
        userId = 8,
        userName = "Técnico Um",
        userRole = "TECNICO",
        photos = listOf("a.jpg", "b.jpg"),
        entityName = "Câmara Municipal de Águeda",
    )

    @Test
    fun `response item copies author, entity, text, photos and date`() {
        assertEquals(
            ResponseItem(
                id = 3,
                authorName = "Técnico Um",
                authorEntity = "Câmara Municipal de Águeda",
                description = "Equipa no local.",
                createdAtMillis = Instant.parse("2026-12-20T14:00:00Z").toEpochMilliseconds(),
                photoRefs = listOf("a.jpg", "b.jpg"),
            ),
            dto.toResponseItem(),
        )
    }

    @Test
    fun `response without entity keeps it empty`() {
        assertNull(dto.copy(entityName = null).toResponseItem().authorEntity)
    }
}
