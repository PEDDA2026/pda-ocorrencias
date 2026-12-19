package ocorrencias.grupo2.pda.estga.management

import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import ocorrencias.grupo2.pda.estga.api.CategoryDto
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.repositories.ManagementCategories
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ManagementCategoriesRoutesTest {
    private val saved = mutableListOf<CategoryDto>()

    private val fake = object : ManagementCategories {
        override suspend fun create(name: String, radiusMeters: Int) = edit(9, name, radiusMeters)
        override suspend fun edit(categoryId: Int, name: String, radiusMeters: Int) =
            CategoryDto(categoryId, name, radiusMeters).also(saved::add)
    }

    private fun test(block: suspend ManagementClient.() -> Unit) = managementRoutesTest(
        configure = { jwt, accounts ->
            module(jwtService = jwt, accountsRepository = accounts, managementCategories = fake)
        },
        block = block,
    )

    @Test
    fun `only platform managers are accepted`() = test {
        assertOnlyPlatformManagers(
            HttpMethod.Post to "/management/categories",
            HttpMethod.Put to "/management/categories/1",
        )
        assertTrue(saved.isEmpty())
    }

    @Test
    fun `creating and editing trim the name and answer with the category`() = test {
        val created = post("/management/categories", """{"name":"  Semáforo ","radiusMeters":100}""")
        assertEquals(CategoryDto(9, "Semáforo", 100), created.decode<CategoryDto>(HttpStatusCode.Created))

        val edited = put("/management/categories/7", """{"name":"Semáforo","radiusMeters":100000}""")
        assertEquals(CategoryDto(7, "Semáforo", 100_000), edited.decode<CategoryDto>())
    }

    @Test
    fun `invalid requests are rejected with 400`() = test {
        val radiusMessage = "O raio tem de estar entre 100 e 100000 metros."
        val cases = mapOf(
            """{"name":" ","radiusMeters":500}""" to "O nome é obrigatório.",
            """{"name":"${"a".repeat(101)}","radiusMeters":500}""" to "O nome não pode exceder 100 caracteres.",
            """{"name":"A\u0000B","radiusMeters":500}""" to "O texto não pode conter o carácter nulo.",
            """{"name":"A","radiusMeters":99}""" to radiusMessage,
            """{"name":"A","radiusMeters":100001}""" to radiusMessage,
            """{"name":"A"}""" to "Corpo do pedido inválido.",
        )
        for ((body, message) in cases) {
            post("/management/categories", body).assertError(HttpStatusCode.BadRequest, message, body)
            put("/management/categories/7", body).assertError(HttpStatusCode.BadRequest, message, body)
        }
        for (id in listOf("abc", "0", "-1")) {
            put("/management/categories/$id", """{"name":"A","radiusMeters":500}""")
                .assertError(HttpStatusCode.BadRequest, "ID de categoria inválido.")
        }
        assertTrue(saved.isEmpty())
    }
}
