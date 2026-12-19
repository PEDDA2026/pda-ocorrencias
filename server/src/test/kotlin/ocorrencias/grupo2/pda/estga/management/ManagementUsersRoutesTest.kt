package ocorrencias.grupo2.pda.estga.management

import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import ocorrencias.grupo2.pda.estga.api.AuthUserResponse
import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.api.ManagedUserDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.bd.PageRequest
import ocorrencias.grupo2.pda.estga.comum.PasswordHasher
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.repositories.ManagementUsers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ManagementUsersRoutesTest {
    private val calls = mutableListOf<String>()
    private var lastHash: String? = null

    private val fake = object : ManagementUsers {
        override suspend fun list(text: String?, request: PageRequest): Page<ManagedUserDto> {
            calls += "list $text ${request.page} ${request.pageSize}"
            return Page(emptyList(), 0, request.page, request.pageSize, false)
        }

        override suspend fun incidents(userId: Int, request: PageRequest): Page<IncidentSummaryDto> {
            calls += "incidents $userId ${request.page} ${request.pageSize}"
            return Page(emptyList(), 0, request.page, request.pageSize, false)
        }

        override suspend fun createCitizen(name: String, email: String, passwordHash: String): AuthUserResponse {
            calls += "create $name $email"
            lastHash = passwordHash
            return AuthUserResponse(8, name, email, Roles.CITIZEN)
        }

        override suspend fun editCitizen(userId: Int, name: String, email: String, passwordHash: String?): AuthUserResponse {
            calls += "edit $userId $name $email"
            lastHash = passwordHash
            return AuthUserResponse(userId, name, email, Roles.CITIZEN)
        }

        override suspend fun setBlocked(userId: Int, isBlocked: Boolean) {
            calls += "block $userId $isBlocked"
        }
    }

    private fun test(block: suspend ManagementClient.() -> Unit) = managementRoutesTest(
        configure = { jwt, accounts ->
            module(jwtService = jwt, accountsRepository = accounts, managementUsers = fake)
        },
        block = block,
    )

    @Test
    fun `only platform managers are accepted`() = test {
        assertOnlyPlatformManagers(
            HttpMethod.Get to "/management/users",
            HttpMethod.Post to "/management/users",
            HttpMethod.Get to "/management/users/1/incidents",
            HttpMethod.Put to "/management/users/1",
            HttpMethod.Put to "/management/users/1/block",
        )
        assertTrue(calls.isEmpty())
    }

    @Test
    fun `each route passes its parameters on`() = test {
        assertEquals(HttpStatusCode.OK, get("/management/users?q=ana&page=2&pageSize=5").status)
        assertEquals(HttpStatusCode.OK, get("/management/users/7/incidents?page=3").status)
        assertEquals(HttpStatusCode.NoContent, put("/management/users/7/block", """{"blocked":true}""").status)
        assertEquals(HttpStatusCode.NoContent, put("/management/users/7/block", """{"blocked":false}""").status)
        assertEquals(
            listOf("list ana 2 5", "incidents 7 3 20", "block 7 true", "block 7 false"),
            calls.toList(),
        )
    }

    @Test
    fun `creating a citizen hashes the password and does not return it`() = test {
        val response = post(
            "/management/users",
            """{"name":"Ana","email":"Ana@pda.pt","password":"$TEST_PASSWORD","confirmPassword":"$TEST_PASSWORD"}""",
        )
        assertEquals(AuthUserResponse(8, "Ana", "ana@pda.pt", Roles.CITIZEN), response.decode(HttpStatusCode.Created))
        assertTrue(PasswordHasher.verify(TEST_PASSWORD, lastHash!!))
        assertFalse("password" in response.bodyAsText())
    }

    @Test
    fun `editing only touches the password when it is sent`() = test {
        val withoutPassword = put("/management/users/7", """{"name":"Ana","email":"ana@pda.pt"}""")
        assertEquals(HttpStatusCode.OK, withoutPassword.status)
        assertNull(lastHash)

        put(
            "/management/users/7",
            """{"name":"Ana","email":"ana@pda.pt","password":"$TEST_PASSWORD","confirmPassword":"$TEST_PASSWORD"}""",
        )
        assertTrue(PasswordHasher.verify(TEST_PASSWORD, lastHash!!))
    }

    @Test
    fun `invalid requests are rejected with 400`() = test {
        put("/management/users/7", """{"name":"Ana","email":"ana"}""")
            .assertError(HttpStatusCode.BadRequest, "O endereço de email não é válido.")
        put("/management/users/7", """{"name":"Ana","email":"a@pda.pt","password":"123"}""")
            .assertError(HttpStatusCode.BadRequest, "A password deve ter pelo menos 8 caracteres.")
        put("/management/users/7", """{"name":"Ana","email":"a@pda.pt","password":"12345678","confirmPassword":"x"}""")
            .assertError(HttpStatusCode.BadRequest, "A confirmação da password não coincide.")
        put("/management/users/7/block", "{}")
            .assertError(HttpStatusCode.BadRequest, "Corpo do pedido inválido.")
        for (path in listOf("/management/users/abc/incidents", "/management/users/0/incidents")) {
            get(path).assertError(HttpStatusCode.BadRequest, "ID de utilizador inválido.")
        }
        assertTrue(calls.isEmpty())
    }
}
