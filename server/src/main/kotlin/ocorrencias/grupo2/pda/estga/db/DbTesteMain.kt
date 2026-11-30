package ocorrencias.grupo2.pda.estga.db

import java.io.File
import java.sql.Connection
import java.sql.SQLException
import kotlin.system.exitProcess

fun main() {
    println("PDA Ocorrências: Teste de Ligação à Base de Dados")

    val config = try {
        DbConfig.load()
    } catch (e: Exception) {
        System.err.println("[ERRO] Configuração inválida: ${e.message}")
        exitProcess(1)
    }

    println("URL: ${config.url}")
    println("Utilizador: ${config.user}")
    println("Schema configurado (PDA_DB_SCHEMA): ${config.schema}")
    println()

    val conn = try {
        config.openConnection()
    } catch (e: SQLException) {
        System.err.println("[ERRO] Não foi possível ligar ao PostgreSQL: ${e.message}")
        System.err.println("Dica: confirme se está na rede da UA ou com a VPN ligada e se as credenciais em .env estão corretas.")
        exitProcess(1)
    }

    var allOk = true

    conn.use { connection ->
        // 1. Versão do PostgreSQL
        val version = querySingleString(connection, "SELECT version()")
        println("PostgreSQL: $version")

        // 2. Extensões instaladas (nunca chama PostGIS_Version() diretamente)
        val installedExtensions = queryInstalledExtensions(connection)
        val availableExtensions = queryAvailableExtensions(connection, listOf("postgis", "unaccent"))

        printExtensionStatus("PostGIS", "postgis", installedExtensions, availableExtensions)
        printExtensionStatus("unaccent", "unaccent", installedExtensions, availableExtensions)

        if (installedExtensions.isEmpty()) {
            println("Extensões instaladas: (nenhuma)")
        } else {
            val formatted = installedExtensions.entries.joinToString(", ") { (name, ver) -> "$name ($ver)" }
            println("Extensões instaladas: $formatted")
        }
        println()

        // 3. Diagnóstico de permissões e schemas (útil para a decisão PEDDA-73)
        val dbName = querySingleString(connection, "SELECT current_database()")
        val currentUser = querySingleString(connection, "SELECT current_user")
        val canCreateSchema = canCreateSchemaOnDatabase(connection)
        val existingSchemas = queryUserSchemas(connection)
        val targetSchemaExists = existingSchemas.contains(config.schema)
        val geoSchemaExists = existingSchemas.contains("geo")

        println("Base de dados: $dbName (ligado como '$currentUser')")
        println("Permissão CREATE na BD (criar schemas dev/teste/demo): ${simNao(canCreateSchema)}")
        println("Schemas existentes: ${if (existingSchemas.isEmpty()) "(nenhum)" else existingSchemas.joinToString(", ")}")

        if (targetSchemaExists) {
            val canUseSchema = querySchemaPrivilege(connection, config.schema, "USAGE")
            val canCreateInSchema = querySchemaPrivilege(connection, config.schema, "CREATE")
            println("Schema '${config.schema}': existe | USAGE: ${simNao(canUseSchema)} | CREATE: ${simNao(canCreateInSchema)}")

            val searchPathSchemas = buildList {
                add(config.schema)
                if (geoSchemaExists && (config.schema != "geo")) add("geo")
                if (config.schema != "public") add("public")
            }
            val searchPathSql = searchPathSchemas.joinToString(", ") { "\"$it\"" }
            connection.createStatement().use { stmt ->
                stmt.execute("SET search_path TO $searchPathSql")
            }
            println("search_path ativo: ${searchPathSchemas.joinToString(", ")}")
        } else {
            println("Schema '${config.schema}': NÃO existe ainda na base de dados.")
            if (existingSchemas.contains("public")) {
                val canCreatePublic = querySchemaPrivilege(connection, "public", "CREATE")
                println("Schema 'public': CREATE: ${simNao(canCreatePublic)}")
            }
        }
        println()

        // 4. Testar SELECT fn_ping() (tenta instalar a partir de sql/000_ping.sql se ainda não existir)
        allOk = testFnPing(connection, targetSchemaExists, config.schema)
    }

    println()
    if (allOk) {
        println("Resultado: OK")
    } else {
        System.err.println("Resultado: FALHOU (ver detalhes acima)")
        exitProcess(1)
    }
}

private fun testFnPing(connection: Connection, targetSchemaExists: Boolean, configuredSchema: String): Boolean {
    try {
        val pingResult = querySingleString(connection, "SELECT fn_ping()")
        println("fn_ping(): $pingResult (OK)")
        return true
    } catch (e: SQLException) {
        if (e.sqlState != "42883") {
            System.err.println("[ERRO] Falha ao chamar fn_ping(): ${e.message}")
            return false
        }
    }

    // 42883 = undefined_function -> tentar aplicar sql/000_ping.sql automaticamente
    val pingSqlFile = File("sql/000_ping.sql")
    if (!pingSqlFile.isFile) {
        System.err.println("[ERRO] fn_ping() não existe na BD e o ficheiro ${pingSqlFile.path} não foi encontrado.")
        return false
    }

    val sql = pingSqlFile.readText(Charsets.UTF_8)
    return try {
        connection.createStatement().use { stmt ->
            stmt.execute(sql)
        }
        val pingResult = querySingleString(connection, "SELECT fn_ping()")
        val schemaNote = if (targetSchemaExists) "schema '$configuredSchema'" else "schema ativo por omissão"
        println("fn_ping(): $pingResult (OK - criada automaticamente via sql/000_ping.sql em $schemaNote)")
        true
    } catch (e: SQLException) {
        System.err.println("[ERRO] fn_ping() não existe e não foi possível criá-la a partir de sql/000_ping.sql: ${e.message}")
        System.err.println("Dica: confirme com o gestor do servidor se tem permissão CREATE FUNCTION no schema '$configuredSchema'.")
        false
    }
}

private fun printExtensionStatus(
    label: String,
    extName: String,
    installed: Map<String, String>,
    available: Map<String, String?>?,
) {
    val installedVersion = installed[extName]
    if (installedVersion != null) {
        println("$label: instalado ($installedVersion)")
    } else {
        val availNote = when {
            available == null -> ""
            available.containsKey(extName) -> " (disponível no servidor: sim, versão ${available[extName] ?: "?"})"
            else -> " (disponível no servidor: não)"
        }
        println("$label: não instalado$availNote")
    }
}

private fun querySingleString(connection: Connection, sql: String): String {
    connection.createStatement().use { stmt ->
        stmt.executeQuery(sql).use { rs ->
            return if (rs.next()) rs.getString(1) ?: "" else ""
        }
    }
}

private fun canCreateSchemaOnDatabase(connection: Connection): Boolean {
    val sql = "SELECT has_database_privilege(current_user, current_database(), 'CREATE')"
    connection.createStatement().use { stmt ->
        stmt.executeQuery(sql).use { rs ->
            return rs.next() && rs.getBoolean(1)
        }
    }
}

private fun querySchemaPrivilege(connection: Connection, schema: String, privilege: String): Boolean {
    connection.prepareStatement("SELECT has_schema_privilege(current_user, ?, ?)").use { ps ->
        ps.setString(1, schema)
        ps.setString(2, privilege)
        ps.executeQuery().use { rs ->
            return rs.next() && rs.getBoolean(1)
        }
    }
}

private fun queryInstalledExtensions(connection: Connection): Map<String, String> {
    val result = linkedMapOf<String, String>()
    connection.createStatement().use { stmt ->
        stmt.executeQuery("SELECT extname, extversion FROM pg_extension ORDER BY extname").use { rs ->
            while (rs.next()) {
                result[rs.getString("extname")] = rs.getString("extversion") ?: ""
            }
        }
    }
    return result
}

private fun queryAvailableExtensions(connection: Connection, names: List<String>): Map<String, String?>? {
    return runCatching {
        val placeholders = names.joinToString(", ") { "?" }
        val result = linkedMapOf<String, String?>()
        connection.prepareStatement(
            "SELECT name, default_version FROM pg_available_extensions WHERE name IN ($placeholders)",
        ).use { ps ->
            names.forEachIndexed { idx, name -> ps.setString(idx + 1, name) }
            ps.executeQuery().use { rs ->
                while (rs.next()) {
                    result[rs.getString("name")] = rs.getString("default_version")
                }
            }
        }
        result
    }.getOrNull()
}

private fun queryUserSchemas(connection: Connection): List<String> {
    val result = mutableListOf<String>()
    val sql = """
        SELECT schema_name
        FROM information_schema.schemata
        WHERE schema_name NOT LIKE 'pg_%'
          AND schema_name <> 'information_schema'
        ORDER BY schema_name
    """.trimIndent()
    connection.createStatement().use { stmt ->
        stmt.executeQuery(sql).use { rs ->
            while (rs.next()) {
                result.add(rs.getString("schema_name"))
            }
        }
    }
    return result
}

private fun simNao(value: Boolean): String = if (value) "sim" else "não"
