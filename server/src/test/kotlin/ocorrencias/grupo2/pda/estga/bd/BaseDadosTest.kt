package ocorrencias.grupo2.pda.estga.bd

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.comum.ErroApi
import ocorrencias.grupo2.pda.estga.db.DbConfig
import ocorrencias.grupo2.pda.estga.module
import org.junit.Assume.assumeTrue
import org.postgresql.util.PSQLException
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class BaseDadosTest {

    @Test
    fun versaoEsperadaDaPastaSqlDetetaMaiorPrefixoNumerico() {
        val dir = Files.createTempDirectory("pda-sql-versao").toFile()
        try {
            assertEquals(0, Migracoes.versaoEsperadaDaPastaSql(dir))

            dir.resolve("000_ping.sql").writeText("-- ping")
            assertEquals(0, Migracoes.versaoEsperadaDaPastaSql(dir))

            dir.resolve("001_tabelas.sql").writeText("-- tabelas")
            dir.resolve("002_procedures.sql").writeText("-- procedures")
            dir.resolve("notas.txt").writeText("ignorar")
            assertEquals(2, Migracoes.versaoEsperadaDaPastaSql(dir))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun pingPelaPoolHikariNoSchemaTeste() = comBdTeste { bd, _ ->
        val resposta = bd.ping()
        assertEquals("pong", resposta)
    }

    @Test
    fun transacaoComSegundaEscritaAFalharNaoDeixaNadaGravado() = comBdTeste { bd, configTeste ->
        executarDdl(
            configTeste,
            """
            DROP PROCEDURE IF EXISTS sp_teste_inserir(TEXT);
            DROP PROCEDURE IF EXISTS sp_teste_falhar();
            DROP TABLE IF EXISTS teste_transacao;
            CREATE TABLE teste_transacao (
                id SERIAL PRIMARY KEY,
                valor TEXT NOT NULL
            );
            CREATE PROCEDURE sp_teste_inserir(p_valor TEXT)
            LANGUAGE plpgsql AS $$
            BEGIN
                INSERT INTO teste_transacao(valor) VALUES (p_valor);
            END;
            $$;
            CREATE PROCEDURE sp_teste_falhar()
            LANGUAGE plpgsql AS $$
            BEGIN
                RAISE EXCEPTION 'Falha propositada na segunda escrita' USING ERRCODE = 'PD409';
            END;
            $$;
            """.trimIndent(),
        )

        try {
            val erro = assertFailsWith<PSQLException> {
                bd.transacao {
                    chamar("sp_teste_inserir", "primeira_escrita")
                    chamar("sp_teste_falhar")
                }
            }
            assertEquals("PD409", erro.sqlState)

            val totalAposRollback = bd.consultar("SELECT COUNT(*) FROM teste_transacao") { rs ->
                rs.getInt(1)
            }.single()
            assertEquals(0, totalAposRollback)

            // Confirmar que quando ambas têm sucesso, fica gravado
            bd.transacao {
                chamar("sp_teste_inserir", "linha_ok_1")
                chamar("sp_teste_inserir", "linha_ok_2")
            }
            val totalAposCommit = bd.consultar("SELECT COUNT(*) FROM teste_transacao") { rs ->
                rs.getInt(1)
            }.single()
            assertEquals(2, totalAposCommit)
        } finally {
            executarDdl(
                configTeste,
                """
                DROP PROCEDURE IF EXISTS sp_teste_inserir(TEXT);
                DROP PROCEDURE IF EXISTS sp_teste_falhar();
                DROP TABLE IF EXISTS teste_transacao;
                """.trimIndent(),
            )
        }
    }

    @Test
    fun textoComSqlInjectionETratadoComoTextoLiteral() = comBdTeste { bd, configTeste ->
        val payloadMalicioso = "' OR 1=1 --"

        executarDdl(
            configTeste,
            """
            DROP PROCEDURE IF EXISTS sp_teste_inserir_injecao(TEXT);
            DROP TABLE IF EXISTS teste_injecao;
            CREATE TABLE teste_injecao (
                id SERIAL PRIMARY KEY,
                texto TEXT NOT NULL
            );
            CREATE PROCEDURE sp_teste_inserir_injecao(p_texto TEXT)
            LANGUAGE plpgsql AS $$
            BEGIN
                INSERT INTO teste_injecao(texto) VALUES (p_texto);
            END;
            $$;
            """.trimIndent(),
        )

        try {
            bd.chamar("sp_teste_inserir_injecao", "registo_normal")
            bd.chamar("sp_teste_inserir_injecao", payloadMalicioso)

            val encontrados = bd.consultar(
                "SELECT texto FROM teste_injecao WHERE texto = ?",
                payloadMalicioso,
            ) { rs -> rs.getString("texto") }

            assertEquals(listOf(payloadMalicioso), encontrados)
        } finally {
            executarDdl(
                configTeste,
                """
                DROP PROCEDURE IF EXISTS sp_teste_inserir_injecao(TEXT);
                DROP TABLE IF EXISTS teste_injecao;
                """.trimIndent(),
            )
        }
    }

    @Test
    fun migracoesRecusaEsquemaDesatualizadoEPassaNaVersaoEsperada() = comBdTeste { bd, configTeste ->
        executarDdl(
            configTeste,
            """
            DROP TABLE IF EXISTS versao_esquema;
            CREATE TABLE versao_esquema (
                versao INT PRIMARY KEY
            );
            INSERT INTO versao_esquema(versao) VALUES (1);
            """.trimIndent(),
        )

        try {
            val erroDesatualizado = assertFailsWith<IllegalStateException> {
                Migracoes.verificar(bd, versaoEsperada = 2)
            }
            assertTrue(erroDesatualizado.message.orEmpty().contains("desatualizado"))

            val versaoVerificada = Migracoes.verificar(bd, versaoEsperada = 1)
            assertEquals(1, versaoVerificada)

            executarDdl(configTeste, "DROP TABLE IF EXISTS versao_esquema;")
            val erroSemTabela = assertFailsWith<IllegalStateException> {
                Migracoes.verificar(bd, versaoEsperada = 1)
            }
            assertTrue(erroSemTabela.message.orEmpty().contains("versao_esquema"))
        } finally {
            executarDdl(configTeste, "DROP TABLE IF EXISTS versao_esquema;")
        }
    }

    @Test
    fun erroDeProcedureRealNaBdChegaAoClienteComoJsonComCodigoCerto() = comBdTeste { bd, configTeste ->
        executarDdl(
            configTeste,
            """
            DROP PROCEDURE IF EXISTS sp_teste_erro_http();
            CREATE PROCEDURE sp_teste_erro_http()
            LANGUAGE plpgsql AS $$
            BEGIN
                RAISE EXCEPTION 'Conflito vindo da procedure' USING ERRCODE = 'PD409';
            END;
            $$;
            """.trimIndent(),
        )

        try {
            testApplication {
                application {
                    module(versaoEsquema = 0, bd = bd)
                    routing {
                        get("/teste-procedure-erro") {
                            bd.chamar("sp_teste_erro_http")
                        }
                    }
                }

                val resposta = client.get("/teste-procedure-erro")
                assertEquals(HttpStatusCode.Conflict, resposta.status)
                val erro = Json.decodeFromString<ErroApi>(resposta.bodyAsText())
                assertEquals(ErroApi(codigo = 409, mensagem = "Conflito vindo da procedure"), erro)
            }
        } finally {
            executarDdl(configTeste, "DROP PROCEDURE IF EXISTS sp_teste_erro_http();")
        }
    }

    private fun comBdTeste(bloco: suspend (BaseDados, DbConfig) -> Unit) {
        val configBase = runCatching { DbConfig.load() }.getOrNull()
        assumeTrue("Ficheiro .env não encontrado — a ignorar testes de integração à BD.", configBase != null)

        val configTeste = configBase!!.copy(schema = "teste")
        val ligacaoDisponivel = runCatching {
            prepararSchemaTeste(configTeste)
            true
        }.getOrElse { false }
        assumeTrue("BD da UA inacessível (confirma rede UA/VPN) — a ignorar testes de integração.", ligacaoDisponivel)

        BaseDados.ligar(configTeste, maximoLigacoes = 4).use { bd ->
            runBlocking {
                bloco(bd, configTeste)
            }
        }
    }

    private fun prepararSchemaTeste(configTeste: DbConfig) {
        configTeste.openConnection().use { conn ->
            conn.createStatement().use { stmt ->
                stmt.execute("CREATE SCHEMA IF NOT EXISTS teste")
            }
        }
        val ficheiroPing = File("sql/000_ping.sql")
        if (ficheiroPing.isFile) {
            executarDdl(configTeste, ficheiroPing.readText(Charsets.UTF_8))
        }
    }

    private fun executarDdl(configTeste: DbConfig, sql: String) {
        configTeste.openConnection().use { conn ->
            conn.createStatement().use { stmt ->
                stmt.execute(sql)
            }
        }
    }
}
