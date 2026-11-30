package ocorrencias.grupo2.pda.estga.bd

import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.util.Properties

/**
 * Configuração de ligação à base de dados PostgreSQL, carregada a partir de
 * variáveis de ambiente ou do ficheiro local `.env`.
 */
data class DbConfig(
    val url: String,
    val user: String,
    val password: String,
    val schema: String,
) {
    /** Abre uma ligação JDBC ao PostgreSQL apontada ao [schema] configurado em `PDA_DB_SCHEMA` no env. */
    fun openConnection(): Connection {
        val props = Properties().apply {
            setProperty("user", user)
            setProperty("password", password)
            setProperty("currentSchema", schema)
            setProperty("connectTimeout", "10")
            setProperty("socketTimeout", "15")
        }
        return DriverManager.getConnection(url, props)
    }

    companion object {
        private val SCHEMA_REGEX = Regex("^[a-zA-Z_][a-zA-Z0-9_]*$")

        /**
         * Carrega a configuração: dá prioridade a variáveis de ambiente do sistema
         * e usa o ficheiro `.env` na raiz do projeto como fallback.
         */
        fun load(rootDir: File = File(".")): DbConfig {
            val envFile = File(rootDir, ".env")
            val fileVars = if (envFile.isFile) parseEnvFile(envFile) else emptyMap()

            fun getVar(name: String): String? {
                val fromSystem = System.getenv(name)?.trim()
                if (!fromSystem.isNullOrEmpty()) return fromSystem
                return fileVars[name]?.trim()?.takeIf { it.isNotEmpty() }
            }

            val missing = listOf(
                "PDA_DB_URL",
                "PDA_DB_UTILIZADOR",
                "PDA_DB_PASSWORD",
                "PDA_DB_SCHEMA",
            ).filter { getVar(it) == null }

            if (missing.isNotEmpty()) {
                val hint = if (!envFile.isFile) {
                    "Ficheiro .env não encontrado em ${envFile.canonicalPath}. Copie .env.exemplo para .env e preencha os valores."
                } else {
                    "Preencha as variáveis em falta no ficheiro .env (ou nas variáveis de ambiente)."
                }
                throw IllegalStateException("Variáveis em falta: ${missing.joinToString(", ")}. $hint")
            }

            val url = getVar("PDA_DB_URL")!!
            val user = getVar("PDA_DB_UTILIZADOR")!!
            val password = getVar("PDA_DB_PASSWORD")!!
            val schema = getVar("PDA_DB_SCHEMA")!!

            require(url.startsWith("jdbc:postgresql://")) {
                "PDA_DB_URL deve começar por 'jdbc:postgresql://' (valor atual: '$url')."
            }
            require(!url.contains("<host>") && !url.contains("<bd>")) {
                "PDA_DB_URL ainda contém placeholders do .env.exemplo. Substitua pelos dados reais do servidor."
            }
            require(SCHEMA_REGEX.matches(schema)) {
                "PDA_DB_SCHEMA inválido ('$schema'). Use apenas letras, números e '_' (sem começar por número)."
            }

            return DbConfig(
                url = url,
                user = user,
                password = password,
                schema = schema,
            )
        }

        internal fun parseEnvFile(file: File): Map<String, String> {
            val result = mutableMapOf<String, String>()
            file.readLines(Charsets.UTF_8).forEach { rawLine ->
                val line = rawLine.trim()
                if (line.isEmpty() || line.startsWith("#")) return@forEach

                val cleaned = if (line.startsWith("export ")) {
                    line.removePrefix("export ").trim()
                } else {
                    line
                }

                val eqIndex = cleaned.indexOf('=')
                if (eqIndex <= 0) return@forEach

                val key = cleaned.substring(0, eqIndex).trim()
                var value = cleaned.substring(eqIndex + 1).trim()
                if ((value.startsWith("\"") && value.endsWith("\"") && value.length >= 2) ||
                    (value.startsWith("'") && value.endsWith("'") && value.length >= 2)
                ) {
                    value = value.substring(1, value.length - 1)
                }
                result[key] = value
            }
            return result
        }
    }
}
