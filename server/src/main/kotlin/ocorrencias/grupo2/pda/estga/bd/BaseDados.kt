package ocorrencias.grupo2.pda.estga.bd

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ocorrencias.grupo2.pda.estga.comum.Configuracao
import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.ResultSet

/**
 * Operações disponíveis sobre uma ligação ativa à base de dados
 * (usadas diretamente em [BaseDados] ou agrupadas dentro de [BaseDados.transacao]).
 */
interface SessaoBd {
    /** Executa um SELECT parametrizado (?) e mapeia cada linha devolvida. */
    suspend fun <T> executarSelect(sql: String, vararg params: Any?, mapear: (ResultSet) -> T): List<T>

    /** Chama uma PROCEDURE (CALL nome(?, ...)) sem valor de retorno. */
    suspend fun chamarProcedure(procedure: String, vararg params: Any?)

    /** Chama uma FUNCTION que devolve valor/linhas (SELECT * FROM nome(?, ...)). */
    suspend fun <T> chamarFuncao(funcao: String, vararg params: Any?, mapear: (ResultSet) -> T): List<T>
}

class BaseDados private constructor(
    internal val dataSource: HikariDataSource,
    val schema: String,
) : SessaoBd, AutoCloseable {

    override suspend fun <T> executarSelect(
        sql: String,
        vararg params: Any?,
        mapear: (ResultSet) -> T,
    ): List<T> = withContext(Dispatchers.IO) {
        dataSource.connection.use { conn ->
            executarConsulta(conn, sql, params, mapear)
        }
    }

    override suspend fun chamarProcedure(procedure: String, vararg params: Any?) = withContext(Dispatchers.IO) {
        val sql = montarCall(procedure, params.size)
        dataSource.connection.use { conn ->
            executarCall(conn, sql, params)
        }
    }

    override suspend fun <T> chamarFuncao(
        funcao: String,
        vararg params: Any?,
        mapear: (ResultSet) -> T,
    ): List<T> = withContext(Dispatchers.IO) {
        val sql = montarSelectFuncao(funcao, params.size)
        dataSource.connection.use { conn ->
            executarConsulta(conn, sql, params, mapear)
        }
    }

    /**
     * Executa várias operações na mesma ligação dentro de uma transação SQL.
     * Faz commit se o bloco terminar sem erros; caso contrário faz rollback automático.
     */
    suspend fun <T> transacao(bloco: suspend SessaoBd.() -> T): T = withContext(Dispatchers.IO) {
        dataSource.connection.use { conn ->
            val autoCommitAnterior = conn.autoCommit
            conn.autoCommit = false
            try {
                val sessao = SessaoTransacao(conn)
                val resultado = sessao.bloco()
                conn.commit()
                resultado
            } catch (erro: Throwable) {
                runCatching { conn.rollback() }
                throw erro
            } finally {
                runCatching { conn.autoCommit = autoCommitAnterior }
            }
        }
    }

    override fun close() {
        dataSource.close()
    }

    private class SessaoTransacao(private val conn: Connection) : SessaoBd {
        override suspend fun <T> executarSelect(
            sql: String,
            vararg params: Any?,
            mapear: (ResultSet) -> T,
        ): List<T> = executarConsulta(conn, sql, params, mapear)

        override suspend fun chamarProcedure(procedure: String, vararg params: Any?) {
            executarCall(conn, montarCall(procedure, params.size), params)
        }

        override suspend fun <T> chamarFuncao(
            funcao: String,
            vararg params: Any?,
            mapear: (ResultSet) -> T,
        ): List<T> = executarConsulta(conn, montarSelectFuncao(funcao, params.size), params, mapear)
    }

    companion object {
        private const val MAXIMO_LIGACOES_OMISSAO = 10
        private val IDENTIFICADOR_SQL = Regex("^[a-zA-Z_][a-zA-Z0-9_]*(\\.[a-zA-Z_][a-zA-Z0-9_]*)?$")

        fun ligar(config: Configuracao, maximoLigacoes: Int = MAXIMO_LIGACOES_OMISSAO): BaseDados =
            ligar(config.bd, maximoLigacoes)

        fun ligar(bd: DbConfig, maximoLigacoes: Int = MAXIMO_LIGACOES_OMISSAO): BaseDados {
            val hikariConfig = HikariConfig().apply {
                jdbcUrl = bd.url
                username = bd.user
                password = bd.password
                driverClassName = "org.postgresql.Driver"
                maximumPoolSize = maximoLigacoes
                poolName = "pda-hikari-pool"
                connectionTimeout = 10_000
                addDataSourceProperty("currentSchema", bd.schema)
            }
            return BaseDados(HikariDataSource(hikariConfig), bd.schema)
        }

        private fun validarIdentificador(nome: String): String {
            require(IDENTIFICADOR_SQL.matches(nome)) {
                "Nome de função/procedure inválido: '$nome'."
            }
            return nome
        }

        private fun placeholders(quantidade: Int): String =
            List(quantidade) { "?" }.joinToString(", ")

        private fun montarCall(procedure: String, quantidadeParams: Int): String {
            val nome = validarIdentificador(procedure)
            return "CALL $nome(${placeholders(quantidadeParams)})"
        }

        private fun montarSelectFuncao(funcao: String, quantidadeParams: Int): String {
            val nome = validarIdentificador(funcao)
            return "SELECT * FROM $nome(${placeholders(quantidadeParams)})"
        }

        private fun <T> executarConsulta(
            conn: Connection,
            sql: String,
            params: Array<out Any?>,
            mapear: (ResultSet) -> T,
        ): List<T> {
            conn.prepareStatement(sql).use { ps ->
                associarParametros(ps, params)
                ps.executeQuery().use { rs ->
                    val linhas = mutableListOf<T>()
                    while (rs.next()) {
                        linhas.add(mapear(rs))
                    }
                    return linhas
                }
            }
        }

        private fun executarCall(
            conn: Connection,
            sql: String,
            params: Array<out Any?>,
        ) {
            conn.prepareCall(sql).use { cs ->
                associarParametros(cs, params)
                cs.execute()
            }
        }

        private fun associarParametros(stmt: PreparedStatement, params: Array<out Any?>) {
            params.forEachIndexed { index, valor ->
                when (valor) {
                    is IntArray -> stmt.setArray(
                        index + 1,
                        stmt.connection.createArrayOf("integer", valor.toTypedArray()),
                    )
                    is Array<*> -> stmt.setArray(
                        index + 1,
                        stmt.connection.createArrayOf("text", valor),
                    )
                    else -> stmt.setObject(index + 1, valor)
                }
            }
        }
    }
}
