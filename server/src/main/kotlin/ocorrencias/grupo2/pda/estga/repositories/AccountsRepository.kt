package ocorrencias.grupo2.pda.estga.repositories

import ocorrencias.grupo2.pda.estga.bd.SessaoBd

data class AccountAuthData(
    val accountId: Int,
    val role: String,
    val entityId: Int?,
    val isBlocked: Boolean,
    val isDeleted: Boolean
)

class AccountsRepository(
    private val database: SessaoBd
) {

    suspend fun findAuthData(accountId: Int): AccountAuthData? {

        val sql = """
            SELECT
                u.id,
                r.role AS role_name,
                u.entity_id,
                u.is_blocked,
                u.is_deleted
            FROM users u
            INNER JOIN roles r
                ON r.id = u.role_id
            WHERE u.id = ?
        """.trimIndent()

        return database.executarSelect(sql, accountId) { result ->

            AccountAuthData(
                accountId = result.getInt("id"),
                role = result.getString("role_name"),
                entityId = result.getObject(
                    "entity_id",
                    Int::class.javaObjectType
                ),
                isBlocked = result.getBoolean("is_blocked"),
                isDeleted = result.getBoolean("is_deleted")
            )

        }.singleOrNull()
    }
}