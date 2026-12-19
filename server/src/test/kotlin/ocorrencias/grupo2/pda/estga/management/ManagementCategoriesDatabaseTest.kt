package ocorrencias.grupo2.pda.estga.management

import io.ktor.http.HttpStatusCode
import org.postgresql.util.PSQLException
import ocorrencias.grupo2.pda.estga.api.CategoryDto
import ocorrencias.grupo2.pda.estga.bd.createCategory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ManagementCategoriesDatabaseTest {

    @Test
    fun `a created and then edited category shows in the public catalog`() = withManagementFixture { fx ->
        suspend fun inCatalog(id: Int) =
            fx.api.get("/categorias", userId = null).decode<List<CategoryDto>>().singleOrNull { it.id == id }

        val created = fx.api
            .post("/management/categories", """{"name":"${fx.categoryName("A")}","radiusMeters":100}""")
            .decode<CategoryDto>(HttpStatusCode.Created)
        assertEquals(created, inCatalog(created.id))

        val edited = fx.api
            .put("/management/categories/${created.id}", """{"name":"${fx.categoryName("B")}","radiusMeters":100000}""")
            .decode<CategoryDto>()
        assertEquals(CategoryDto(created.id, fx.categoryName("B"), 100_000), edited)
        assertEquals(edited, inCatalog(created.id))
    }

    @Test
    fun `editing a missing category gives 404`() = withManagementFixture { fx ->
        fx.api.put("/management/categories/${Int.MAX_VALUE}", """{"name":"A","radiusMeters":500}""")
            .assertError(HttpStatusCode.NotFound, "Categoria não encontrada.")
    }

    @Test
    fun `the database rejects an invalid name or radius`() = withManagementFixture { fx ->
        for ((name, radius) in listOf(" " to 500, "a".repeat(101) to 500, "A" to 99, "A" to 100_001)) {
            val error = assertFailsWith<PSQLException> { fx.bd.createCategory(name, radius) }
            assertEquals("PD400", error.sqlState)
        }
    }
}
