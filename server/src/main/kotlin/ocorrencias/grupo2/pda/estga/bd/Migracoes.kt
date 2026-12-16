package ocorrencias.grupo2.pda.estga.bd

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.flywaydb.core.Flyway
import org.slf4j.LoggerFactory

object Migracoes {
    private val logger = LoggerFactory.getLogger(Migracoes::class.java)
    const val LOCALIZACAO_PADRAO = "classpath:bd/migration"

    /**
     * Valida o histórico e aplica automaticamente as migrações pendentes (`V<n>__*.sql`)
     * e migrações repetíveis alteradas (`R__*.sql`) no schema ativo da ligação [bd].
     *
     * Devolve a versão numérica atual do esquema após a migração.
     */
    suspend fun migrar(
        bd: BaseDados,
        localizacao: String = LOCALIZACAO_PADRAO,
    ): Int = withContext(Dispatchers.IO) {
        val flyway = configurar(bd, localizacao)
        val resultado = flyway.migrate()
        val versaoAtual = versaoAtual(flyway)

        logger.info(
            "Migrações aplicadas com sucesso (schema='{}', aplicadas={}, versão={}).",
            bd.schema,
            resultado.migrationsExecuted,
            versaoAtual,
        )
        versaoAtual
    }

    /**
     * Apenas valida (sem alterar a BD) se o schema ativo está alinhado com as migrações
     * existentes e se nenhum ficheiro já applied foi adulterado.
     */
    suspend fun verificar(
        bd: BaseDados,
        localizacao: String = LOCALIZACAO_PADRAO,
    ): Int = withContext(Dispatchers.IO) {
        val flyway = configurar(bd, localizacao)
        flyway.validate()
        val versaoAtual = versaoAtual(flyway)

        logger.info("Esquema verificado com sucesso (schema='{}', versão={}).", bd.schema, versaoAtual)
        versaoAtual
    }

    /**
     * Repara a tabela de histórico de migrações (`flyway_schema_history`),
     * alinhando checksums e removendo registos de migrações em falta.
     */
    suspend fun reparar(
        bd: BaseDados,
        localizacao: String = LOCALIZACAO_PADRAO,
    ) = withContext(Dispatchers.IO) {
        val flyway = configurar(bd, localizacao)
        flyway.repair()
        logger.info("Tabela de histórico de migrações reparada com sucesso (schema='{}').", bd.schema)
    }

    private fun configurar(bd: BaseDados, localizacao: String): Flyway =
        Flyway.configure()
            .dataSource(bd.dataSource)
            .schemas(bd.schema)
            .defaultSchema(bd.schema)
            .createSchemas(true)
            .baselineOnMigrate(true)
            .baselineVersion("0")
            .ignoreMigrationPatterns("*:missing", "*:future")
            .locations(localizacao)
            .load()

    private fun versaoAtual(flyway: Flyway): Int =
        flyway.info().current()?.version?.version?.toIntOrNull() ?: 0
}
