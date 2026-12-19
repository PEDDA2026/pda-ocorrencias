package ocorrencias.grupo2.pda.estga.offline

import kotlinx.coroutines.runBlocking
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.CategoryDto
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class CategoryCacheTest {

    private val root = Files.createTempDirectory("pda-categorias-test").toFile()
    private val file = root.resolve("categorias.json")
    private val offline = AppResult.NoConnection()

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun `last categories are available without connection`() = runBlocking {
        val online = AppResult.Success(listOf(CategoryDto(1, "Inundação", 1000)))
        assertEquals(offline, CategoryCache(file) { offline }.load())

        assertEquals(online, CategoryCache(file) { online }.load())
        assertEquals(online, CategoryCache(file) { offline }.load())

        file.writeText("{")
        assertEquals(offline, CategoryCache(file) { offline }.load())
    }
}
