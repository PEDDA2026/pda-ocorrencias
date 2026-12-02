package ocorrencias.grupo2.pda.estga

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.comum.ErroApi
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.comum.PasswordHasher
import org.postgresql.util.PSQLException
import org.postgresql.util.PSQLState
import org.postgresql.util.ServerErrorMessage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ApplicationTest {

    @Test
    fun testRoot() = testApplication {
        application {
            module()
        }
        val response = client.get("/")
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("Hello, Ktor!", response.bodyAsText())
    }

    @Test
    fun rotaSaudeDevolve200EVersaoDoEsquema() = testApplication {
        application {
            module(versaoEsquema = 3)
        }
        val response = client.get("/saude")
        assertEquals(HttpStatusCode.OK, response.status)
        val corpo = Json.decodeFromString<SaudeResposta>(response.bodyAsText())
        assertEquals(SaudeResposta(estado = "ok", versaoEsquema = 3), corpo)
    }

    @Test
    fun errosDeNegocioDevolvemCodigoHttpEJsonUniforme() = testApplication {
        val casos = listOf(
            400 to "Dados inválidos",
            403 to "Sem permissão",
            404 to "Ocorrência não encontrada",
            409 to "Registo duplicado",
        )

        application {
            module()
            routing {
                casos.forEach { (codigo, mensagem) ->
                    get("/erro/$codigo") {
                        throw ErroNegocio(codigo, mensagem)
                    }
                }
            }
        }

        casos.forEach { (codigo, mensagem) ->
            val response = client.get("/erro/$codigo")
            assertEquals(HttpStatusCode.fromValue(codigo), response.status)
            val erro = Json.decodeFromString<ErroApi>(response.bodyAsText())
            assertEquals(ErroApi(codigo = codigo, mensagem = mensagem), erro)
        }
    }

    @Test
    fun errosDeProcedureComSqlStatePdxxxSaoTraduzidosParaHttp() = testApplication {
        val casos = listOf(
            400 to "Parâmetro inválido na procedure",
            403 to "Utilizador bloqueado",
            404 to "Entidade inexistente",
            409 to "Já validou esta ocorrência",
        )

        application {
            module()
            routing {
                casos.forEach { (codigo, mensagem) ->
                    get("/proc-erro/$codigo") {
                        throw PSQLException(ServerErrorMessage("SERROR\u0000CPD$codigo\u0000M$mensagem\u0000"))
                    }
                }
                get("/erro-inesperado") {
                    throw RuntimeException("detalhe interno sensível")
                }
                get("/erro-sql-tecnico") {
                    throw PSQLException("syntax error near table secret", PSQLState.SYNTAX_ERROR)
                }
            }
        }

        casos.forEach { (codigo, mensagem) ->
            val response = client.get("/proc-erro/$codigo")
            assertEquals(HttpStatusCode.fromValue(codigo), response.status)
            val erro = Json.decodeFromString<ErroApi>(response.bodyAsText())
            assertEquals(ErroApi(codigo = codigo, mensagem = mensagem), erro)
        }

        val inesperado = client.get("/erro-inesperado")
        assertEquals(HttpStatusCode.InternalServerError, inesperado.status)
        assertEquals(
            ErroApi(codigo = 500, mensagem = "Erro interno do servidor."),
            Json.decodeFromString<ErroApi>(inesperado.bodyAsText()),
        )

        val sqlTecnico = client.get("/erro-sql-tecnico")
        assertEquals(HttpStatusCode.InternalServerError, sqlTecnico.status)
        assertEquals(
            ErroApi(codigo = 500, mensagem = "Erro interno do servidor."),
            Json.decodeFromString<ErroApi>(sqlTecnico.bodyAsText()),
        )
    }

    @Test
    fun passwordHasherGeraHashBcryptVerificavel() {
        val hash = PasswordHasher.hash("pda12345")
        assertTrue(hash.startsWith("\$2a\$12\$"))
        assertTrue(PasswordHasher.verify("pda12345", hash))
        assertFalse(PasswordHasher.verify("outra_password", hash))
    }
}
