package ocorrencias.grupo2.pda.estga.bd

import org.postgresql.util.PSQLException
import org.slf4j.LoggerFactory
import java.io.File

object Migracoes {
    private val logger = LoggerFactory.getLogger(Migracoes::class.java)
    private val FICHEIRO_MIGRACAO = Regex("^(\\d+)_.*\\.sql$", RegexOption.IGNORE_CASE)
    private const val SQLSTATE_TABELA_INEXISTENTE = "42P01"

    /**
     * Calcula automaticamente a versão esperada do esquema a partir do maior prefixo numérico
     * encontrado na pasta `sql/` (ex.: `000_ping.sql` -> 0, `001_tabelas.sql` -> 1).
     */
    fun versaoEsperadaDaPastaSql(pastaSql: File = resolverPastaSql()): Int {
        if (!pastaSql.isDirectory) return 0
        return pastaSql.listFiles()
            ?.mapNotNull { ficheiro ->
                if (!ficheiro.isFile) return@mapNotNull null
                FICHEIRO_MIGRACAO.matchEntire(ficheiro.name)?.groupValues?.get(1)?.toIntOrNull()
            }
            ?.maxOrNull()
            ?: 0
    }

    private fun resolverPastaSql(): File {
        val local = File("sql")
        if (local.isDirectory) return local
        val pai = File("../sql")
        return if (pai.isDirectory) pai else local
    }

    /**
     * Verifica no arranque se a BD está na versão esperada (`versao_esquema`, PEDDA-18).
     * Recusa arrancar (lança [IllegalStateException]) se `versao_esquema` não existir ou estiver desatualizada.
     */
    suspend fun verificar(
        bd: BaseDados,
        versaoEsperada: Int = versaoEsperadaDaPastaSql(),
    ): Int {
        val versaoAtual = lerVersaoEsquema(bd, versaoEsperada)

        if (versaoAtual == null || versaoAtual != versaoEsperada) {
            throw IllegalStateException(
                "Esquema da base de dados desatualizado no schema '${bd.schema}': " +
                    "versão atual ${versaoAtual ?: "nenhuma"}, versão esperada $versaoEsperada.",
            )
        }

        logger.info("Esquema verificado com sucesso (schema='{}', versão={}).", bd.schema, versaoAtual)
        return versaoAtual
    }

    private suspend fun lerVersaoEsquema(bd: BaseDados, versaoEsperada: Int): Int? {
        return try {
            bd.consultar("SELECT MAX(versao) FROM versao_esquema") { rs ->
                val valor = rs.getInt(1)
                if (rs.wasNull()) null else valor
            }.firstOrNull()
        } catch (e: PSQLException) {
            if (e.sqlState == SQLSTATE_TABELA_INEXISTENTE) {
                throw IllegalStateException(
                    "Tabela 'versao_esquema' não encontrada no schema '${bd.schema}' " +
                        "(versão esperada: $versaoEsperada). Aplique as migrações antes de arrancar o servidor.",
                    e,
                )
            }
            throw e
        }
    }
}
