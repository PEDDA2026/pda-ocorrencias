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
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.auth.JwtService
import ocorrencias.grupo2.pda.estga.repositories.AccountsRepository
import org.flywaydb.core.api.exception.FlywayValidateException
import org.junit.Assume.assumeTrue
import org.postgresql.util.PSQLException
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class BaseDadosTest {

    @Test
    fun migracoesFlywayAplicaEsquemaInicialEVerificaNoSchemaTeste() = comBdTeste { bd, _ ->
        val versao = Migracoes.migrar(bd)
        assertTrue(versao >= 3, "Esperava versão >= 3 após aplicar migrações Flyway (V1..V3), obtido: $versao")

        // Segunda execução é idempotente e a validação passa
        assertEquals(versao, Migracoes.migrar(bd))
        assertEquals(versao, Migracoes.verificar(bd))

        // Confirmar que fn_ping() (R__fn_ping.sql) e as 20 tabelas do esquema existem no schema teste
        assertEquals("pong", bd.ping())

        val tabelasExistentes = bd.executarSelect(
            """
            SELECT table_name
            FROM information_schema.tables
            WHERE table_schema = current_schema()
            """.trimIndent(),
        ) { rs -> rs.getString("table_name") }.toSet()

        val tabelasEsperadas = setOf(
            "flyway_schema_history",
            "roles",
            "entity",
            "users",
            "state",
            "category",
            "distrito",
            "concelho",
            "freguesia",
            "incident",
            "incident_category",
            "area_expertise",
            "area_operation",
            "incident_foto",
            "valid",
            "invalid",
            "interaction",
            "response",
            "response_foto",
            "notification_place",
            "assignedtechnician",
        )
        val tabelasEsperadasAtualizadas = tabelasEsperadas + "device"
        val emFalta = tabelasEsperadasAtualizadas - tabelasExistentes
        assertTrue(emFalta.isEmpty(), "Tabelas em falta no schema teste após Flyway: $emFalta")

        val totalRoles = bd.executarSelect("SELECT COUNT(*) FROM roles") { rs -> rs.getInt(1) }.single()
        val totalEstados = bd.executarSelect("SELECT COUNT(*) FROM state") { rs -> rs.getInt(1) }.single()
        assertEquals(4, totalRoles)
        assertEquals(4, totalEstados)

        // Confirmar V2 (códigos DICOFRE em texto + colunas pai geradas)
        val tiposDicofre = bd.executarSelect(
            """
            SELECT table_name || '.' || column_name AS col, data_type, is_generated
            FROM information_schema.columns
            WHERE table_schema = current_schema()
              AND (
                  (table_name IN ('distrito', 'concelho', 'freguesia') AND column_name IN ('id', 'distrito_id', 'concelho_id'))
                  OR (table_name IN ('incident', 'area_operation') AND column_name = 'freguesia_id')
                  OR (table_name = 'notification_place' AND column_name = 'freguesia')
              )
            """.trimIndent(),
        ) { rs -> rs.getString("col") to (rs.getString("data_type") to rs.getString("is_generated")) }.toMap()

        assertEquals("character" to "NEVER", tiposDicofre["distrito.id"])
        assertEquals("character" to "NEVER", tiposDicofre["concelho.id"])
        assertEquals("character" to "ALWAYS", tiposDicofre["concelho.distrito_id"])
        assertEquals("character varying" to "NEVER", tiposDicofre["freguesia.id"])
        assertEquals("character" to "ALWAYS", tiposDicofre["freguesia.concelho_id"])
        assertEquals("character varying" to "NEVER", tiposDicofre["incident.freguesia_id"])
        assertEquals("character varying" to "NEVER", tiposDicofre["area_operation.freguesia_id"])
        assertEquals("character varying" to "NEVER", tiposDicofre["notification_place.freguesia"])

        // Confirmar V3 (dados OSM de Portugal)
        val totalDistritos = bd.executarSelect("SELECT COUNT(*) FROM distrito") { rs -> rs.getInt(1) }.single()
        val totalConcelhos = bd.executarSelect("SELECT COUNT(*) FROM concelho") { rs -> rs.getInt(1) }.single()
        val totalFreguesias = bd.executarSelect("SELECT COUNT(*) FROM freguesia") { rs -> rs.getInt(1) }.single()
        assertTrue(totalDistritos >= 29, "Esperava >= 29 distritos/ilhas, obtido: $totalDistritos")
        assertTrue(totalConcelhos >= 308, "Esperava >= 308 concelhos, obtido: $totalConcelhos")
        assertTrue(totalFreguesias >= 3258, "Esperava >= 3258 freguesias, obtido: $totalFreguesias")
    }

    @Test
    fun migracoesFlywayDetetaAlteracoesDeColunasEFicheiroAdulterado() {
        val configBase = carregarConfigTesteDisponivel()
        val schemaIsolado = "teste_flyway_validacao"
        val configIsolada = configBase.copy(schema = schemaIsolado)
        val dir = Files.createTempDirectory("pda-flyway-teste").toFile()
        val localizacao = "filesystem:${dir.absolutePath}"

        executarDdl(configBase, "DROP SCHEMA IF EXISTS $schemaIsolado CASCADE;")
        try {
            val v1 = dir.resolve("V1__inicial.sql")
            v1.writeText("CREATE TABLE tabela_demo (id INT PRIMARY KEY);")

            BaseDados.ligar(configIsolada, maximoLigacoes = 2).use { bd ->
                runBlocking {
                    // Aplica V1 e valida
                    assertEquals(1, Migracoes.migrar(bd, localizacao))
                    assertEquals(1, Migracoes.verificar(bd, localizacao))

                    // Adiciona V2 (ALTER TABLE): verificar() deve recusar enquanto não for migrada
                    dir.resolve("V2__add_coluna.sql")
                        .writeText("ALTER TABLE tabela_demo ADD COLUMN nome TEXT;")
                    assertFailsWith<FlywayValidateException> {
                        Migracoes.verificar(bd, localizacao)
                    }

                    // Aplicar V2 passa para versão 2 e cria a nova coluna
                    assertEquals(2, Migracoes.migrar(bd, localizacao))
                    val colunas = bd.executarSelect(
                        """
                        SELECT column_name
                        FROM information_schema.columns
                        WHERE table_schema = current_schema() AND table_name = 'tabela_demo'
                        """.trimIndent(),
                    ) { rs -> rs.getString("column_name") }.toSet()
                    assertEquals(setOf("id", "nome"), colunas)

                    // Adulterar V1 já aplicada faz falhar checksum tanto em verificar() como em migrar()
                    v1.writeText("CREATE TABLE tabela_demo (id INT PRIMARY KEY, extra TEXT);")
                    assertFailsWith<FlywayValidateException> {
                        Migracoes.verificar(bd, localizacao)
                    }
                    assertFailsWith<FlywayValidateException> {
                        Migracoes.migrar(bd, localizacao)
                    }
                }
            }
        } finally {
            runCatching { executarDdl(configBase, "DROP SCHEMA IF EXISTS $schemaIsolado CASCADE;") }
            dir.deleteRecursively()
        }
    }

    @Test
    fun pingPelaPoolHikariNoSchemaTeste() = comBdTeste { bd, _ ->
        Migracoes.migrar(bd)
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
                    chamarProcedure("sp_teste_inserir", "primeira_escrita")
                    chamarProcedure("sp_teste_falhar")
                }
            }
            assertEquals("PD409", erro.sqlState)

            val totalAposRollback = bd.executarSelect("SELECT COUNT(*) FROM teste_transacao") { rs ->
                rs.getInt(1)
            }.single()
            assertEquals(0, totalAposRollback)

            // Confirmar que quando ambas têm sucesso, fica gravado
            bd.transacao {
                chamarProcedure("sp_teste_inserir", "linha_ok_1")
                chamarProcedure("sp_teste_inserir", "linha_ok_2")
            }
            val totalAposCommit = bd.executarSelect("SELECT COUNT(*) FROM teste_transacao") { rs ->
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
            bd.chamarProcedure("sp_teste_inserir_injecao", "registo_normal")
            bd.chamarProcedure("sp_teste_inserir_injecao", payloadMalicioso)

            val encontrados = bd.executarSelect(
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
                    module(
                        versaoEsquema = 1,
                        bd = bd,
                        jwtService = JwtService(
                            secret = "test-secret-for-database-integration",
                            issuer = "incidents-api",
                            audience = "incidents-app"
                        ),
                        accountsRepository = AccountsRepository(bd)
                    )
                    routing {
                        get("/teste-procedure-erro") {
                            bd.chamarProcedure("sp_teste_erro_http")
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

    private fun carregarConfigTesteDisponivel(): DbConfig {
        val configBase = runCatching { DbConfig.load() }.getOrNull()
        assumeTrue("Ficheiro .env não encontrado — a ignorar testes de integração à BD.", configBase != null)

        val configTeste = configBase!!.copy(schema = "teste")
        val ligacaoDisponivel = runCatching {
            prepararSchemaTeste(configTeste)
            true
        }.getOrElse { false }
        assumeTrue("BD da UA inacessível (confirma rede UA/VPN) — a ignorar testes de integração.", ligacaoDisponivel)
        return configTeste
    }

    private fun comBdTeste(bloco: suspend (BaseDados, DbConfig) -> Unit) {
        val configTeste = carregarConfigTesteDisponivel()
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
    }

    private fun executarDdl(configTeste: DbConfig, sql: String) {
        configTeste.openConnection().use { conn ->
            conn.createStatement().use { stmt ->
                stmt.execute(sql)
            }
        }
    }
}
