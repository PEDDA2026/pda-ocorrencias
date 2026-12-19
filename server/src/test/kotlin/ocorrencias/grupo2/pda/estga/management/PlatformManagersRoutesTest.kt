package ocorrencias.grupo2.pda.estga.management

import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.api.PlatformManagerDto
import ocorrencias.grupo2.pda.estga.bd.PageRequest
import ocorrencias.grupo2.pda.estga.comum.PasswordHasher
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.repositories.PlatformManagers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlatformManagersRoutesTest {
    private val hashes = mutableListOf<String>()
    private val lists = mutableListOf<Triple<String?, Int, Int>>()

    private val fake = object : PlatformManagers {
        override suspend fun list(text: String?, request: PageRequest): Page<PlatformManagerDto> {
            lists += Triple(text, request.page, request.pageSize)
            return Page(listOf(PlatformManagerDto(4, "Rui", "rui@pda.pt")), 1, request.page, request.pageSize, false)
        }

        override suspend fun create(name: String, email: String, passwordHash: String): PlatformManagerDto {
            hashes += passwordHash
            return PlatformManagerDto(5, name, email)
        }
    }

    private fun test(block: suspend ManagementClient.() -> Unit) = managementRoutesTest(
        configure = { jwt, accounts ->
            module(jwtService = jwt, accountsRepository = accounts, platformManagers = fake)
        },
        block = block,
    )

    @Test
    fun `only platform managers are accepted`() = test {
        assertOnlyPlatformManagers(
            HttpMethod.Get to "/management/platform-managers",
            HttpMethod.Post to "/management/platform-managers",
        )
        assertTrue(hashes.isEmpty() && lists.isEmpty())
    }

    @Test
    fun `search and page are passed on within the limits`() = test {
        get("/management/platform-managers?q=%20rui%20&page=2&pageSize=10").decode<Page<PlatformManagerDto>>()
        get("/management/platform-managers?q=%20&page=0&pageSize=999").decode<Page<PlatformManagerDto>>()
        get("/management/platform-managers?q=%00").assertError(HttpStatusCode.BadRequest)
        assertEquals(listOf(Triple("rui", 2, 10), Triple(null, 1, 50)), lists.toList())
    }

    @Test
    fun `creating normalizes the account and never returns the password`() = test {
        val response = post(
            "/management/platform-managers",
            """{"name":" Ana ","email":" ANA@pda.pt ","password":"$TEST_PASSWORD","confirmPassword":"$TEST_PASSWORD"}""",
        )
        assertEquals(PlatformManagerDto(5, "Ana", "ana@pda.pt"), response.decode<PlatformManagerDto>(HttpStatusCode.Created))
        assertTrue(PasswordHasher.verify(TEST_PASSWORD, hashes.single()))
        assertFalse("password" in response.bodyAsText())
    }

    @Test
    fun `invalid accounts are rejected with 400`() = test {
        val long = "é".repeat(37)
        val cases = mapOf(
            """{"name":" ","email":"a@pda.pt","password":"12345678","confirmPassword":"12345678"}""" to
                "O nome é obrigatório.",
            """{"name":"A","email":"a@pda","password":"12345678","confirmPassword":"12345678"}""" to
                "O endereço de email não é válido.",
            """{"name":"A","email":"a@pda.pt","password":"1234567","confirmPassword":"1234567"}""" to
                "A password deve ter pelo menos 8 caracteres.",
            """{"name":"A","email":"a@pda.pt","password":"$long","confirmPassword":"$long"}""" to
                "A password não pode exceder 72 bytes.",
            """{"name":"A","email":"a@pda.pt","password":"12345678","confirmPassword":"87654321"}""" to
                "A confirmação da password não coincide.",
            """{"name":"A","email":"a@pda.pt","password":"12345678"}""" to "Corpo do pedido inválido.",
        )
        for ((body, message) in cases) {
            post("/management/platform-managers", body).assertError(HttpStatusCode.BadRequest, message, body)
        }
        assertTrue(hashes.isEmpty())
    }
}
