package ocorrencias.grupo2.pda.estga.bd

/**
 * Funções de infraestrutura/base que invocam stored procedures e funções SQL.
 *
 * Convenção do projeto (PEDDA-70): cada área de negócio terá o seu próprio ficheiro
 * `bd/<Area>Bd.kt` com uma função Kotlin sobre [SessaoBd] por procedure/função da BD,
 * funcionando tanto em chamadas diretas (`bd.ping()`) como dentro de `bd.transacao { ... }`.
 */
suspend fun SessaoBd.ping(): String =
    chamarFuncao("fn_ping") { rs -> rs.getString(1) }.single()
