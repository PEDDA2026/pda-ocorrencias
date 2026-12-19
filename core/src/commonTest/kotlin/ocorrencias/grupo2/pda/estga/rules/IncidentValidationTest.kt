package ocorrencias.grupo2.pda.estga.rules

import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.api.CreateIncidentRequest
import ocorrencias.grupo2.pda.estga.api.CreateIncidentResponse
import ocorrencias.grupo2.pda.estga.api.UpdateIncidentRequest
import ocorrencias.grupo2.pda.estga.geo.Coordinate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IncidentValidationTest {

    private val validRequest = CreateIncidentRequest(
        title = "Buraco na estrada",
        description = "Buraco fundo junto à passadeira.",
        x = -8.4437,
        y = 40.5744,
        categoryIds = listOf(1),
    )

    private fun errorsOf(request: CreateIncidentRequest, photoCount: Int = 0) =
        IncidentValidation.validate(request, photoCount)

    @Test
    fun `limits match the requirements`() {
        assertEquals(5, IncidentValidation.TITLE_MIN_LENGTH)
        assertEquals(150, IncidentValidation.TITLE_MAX_LENGTH)
        assertEquals(6, IncidentValidation.MAX_PHOTOS)
    }

    @Test
    fun `title length must be within the limits`() {
        val expectedByLength = mapOf(
            IncidentValidation.TITLE_MIN_LENGTH - 1 to false,
            IncidentValidation.TITLE_MIN_LENGTH to true,
            IncidentValidation.TITLE_MAX_LENGTH to true,
            IncidentValidation.TITLE_MAX_LENGTH + 1 to false,
        )

        expectedByLength.forEach { (length, isValid) ->
            val title = "a".repeat(length)
            val expectedErrors = if (isValid) emptyList() else listOf(IncidentValidationError.INVALID_TITLE)

            assertEquals(isValid, IncidentValidation.isValidTitle(title), "length $length")
            assertEquals(expectedErrors, errorsOf(validRequest.copy(title = title)), "length $length")
        }
    }

    @Test
    fun `whitespace around the title does not count`() {
        val tooShort = "a".repeat(IncidentValidation.TITLE_MIN_LENGTH - 1)
        val longest = "a".repeat(IncidentValidation.TITLE_MAX_LENGTH)

        assertFalse(IncidentValidation.isValidTitle("  $tooShort  "))
        assertFalse(IncidentValidation.isValidTitle(" ".repeat(IncidentValidation.TITLE_MIN_LENGTH)))
        assertTrue(IncidentValidation.isValidTitle("  $longest  "))
    }

    @Test
    fun `at least one category is required`() {
        assertEquals(
            listOf(IncidentValidationError.MISSING_CATEGORY),
            errorsOf(validRequest.copy(categoryIds = emptyList())),
        )
    }

    @Test
    fun `description can be omitted`() {
        val request = CreateIncidentRequest(
            title = "Buraco na estrada",
            x = -8.4437,
            y = 40.5744,
            categoryIds = listOf(1),
        )

        assertEquals(emptyList(), errorsOf(request))
    }

    @Test
    fun `coordinates on the limits are valid`() {
        listOf(
            Coordinate.MIN_LONGITUDE to Coordinate.MIN_LATITUDE,
            Coordinate.MAX_LONGITUDE to Coordinate.MAX_LATITUDE,
        ).forEach { (x, y) ->
            assertEquals(emptyList(), errorsOf(validRequest.copy(x = x, y = y)), "x=$x y=$y")
        }
    }

    @Test
    fun `coordinates outside the limits or not finite are rejected`() {
        val notFinite = listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)
        val invalidX = notFinite + listOf(Coordinate.MIN_LONGITUDE - 0.1, Coordinate.MAX_LONGITUDE + 0.1)
        val invalidY = notFinite + listOf(Coordinate.MIN_LATITUDE - 0.1, Coordinate.MAX_LATITUDE + 0.1)
        val requests = invalidX.map { validRequest.copy(x = it) } + invalidY.map { validRequest.copy(y = it) }

        requests.forEach { request ->
            assertEquals(
                listOf(IncidentValidationError.INVALID_COORDINATES),
                errorsOf(request),
                "x=${request.x} y=${request.y}",
            )
        }
    }

    @Test
    fun `photos are optional up to the maximum`() {
        assertEquals(emptyList(), errorsOf(validRequest, photoCount = 0))
        assertEquals(emptyList(), errorsOf(validRequest, photoCount = IncidentValidation.MAX_PHOTOS))
        assertEquals(
            listOf(IncidentValidationError.TOO_MANY_PHOTOS),
            errorsOf(validRequest, photoCount = IncidentValidation.MAX_PHOTOS + 1),
        )
    }

    @Test
    fun `all errors are returned together and in order`() {
        val request = CreateIncidentRequest(title = "", x = Double.NaN, y = 0.0, categoryIds = emptyList())

        assertEquals(
            listOf(
                IncidentValidationError.INVALID_TITLE,
                IncidentValidationError.MISSING_CATEGORY,
                IncidentValidationError.INVALID_COORDINATES,
                IncidentValidationError.TOO_MANY_PHOTOS,
            ),
            errorsOf(request, photoCount = IncidentValidation.MAX_PHOTOS + 1),
        )
    }

    @Test
    fun `json contract accepts a request without description and returns the id`() {
        val request = Json.decodeFromString<CreateIncidentRequest>(
            """{"title":"Buraco na estrada","x":-8.4437,"y":40.5744,"categoryIds":[1,2]}""",
        )

        assertEquals(
            CreateIncidentRequest(
                title = "Buraco na estrada",
                description = "",
                x = -8.4437,
                y = 40.5744,
                categoryIds = listOf(1, 2),
            ),
            request,
        )
        assertEquals("""{"id":42}""", Json.encodeToString(CreateIncidentResponse(42)))
    }

    @Test
    fun `an edit only checks the fields that change`() {
        val cases = mapOf(
            UpdateIncidentRequest() to emptyList(),
            UpdateIncidentRequest(title = "Buraco", x = -8.4, y = 40.5, categoryIds = listOf(1)) to emptyList(),
            UpdateIncidentRequest(title = "abc") to listOf(IncidentValidationError.INVALID_TITLE),
            UpdateIncidentRequest(categoryIds = emptyList()) to listOf(IncidentValidationError.MISSING_CATEGORY),
            UpdateIncidentRequest(x = -8.4) to listOf(IncidentValidationError.INVALID_COORDINATES),
            UpdateIncidentRequest(y = 40.5) to listOf(IncidentValidationError.INVALID_COORDINATES),
            UpdateIncidentRequest(x = Double.NaN, y = 40.5) to listOf(IncidentValidationError.INVALID_COORDINATES),
        )

        for ((request, expected) in cases) assertEquals(expected, IncidentValidation.validate(request), "$request")
    }
}
