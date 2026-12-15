package ocorrencias.grupo2.pda.estga.bd

import ocorrencias.grupo2.pda.estga.api.AuthUserResponse

internal class LoginAccount(
    val id: Int,
    val name: String,
    val email: String,
    val passwordHash: String?,
)

suspend fun SessaoBd.registerUser(
    name: String,
    email: String,
    passwordHash: String,
): AuthUserResponse =
    chamarFuncao("pr_register_user", name, email, passwordHash) { rs ->
        AuthUserResponse(
            id = rs.getInt("id"),
            name = rs.getString("name"),
            email = rs.getString("email"),
            role = rs.getString("role"),
        )
    }.single()

internal suspend fun SessaoBd.findLoginAccount(
    email: String,
): LoginAccount? =
    chamarFuncao("fn_login_account", email) { rs ->
        LoginAccount(
            id = rs.getInt("id"),
            name = rs.getString("name"),
            email = rs.getString("email"),
            passwordHash = rs.getString("password_hash"),
        )
    }.singleOrNull()

suspend fun SessaoBd.userProfile(
    userId: Int,
): AuthUserResponse? =
    chamarFuncao("fn_user_profile", userId) { rs ->
        AuthUserResponse(
            id = rs.getInt("id"),
            name = rs.getString("name"),
            email = rs.getString("email"),
            role = rs.getString("role"),
        )
    }.singleOrNull()

internal suspend fun SessaoBd.userPasswordHash(
    userId: Int,
): String? =
    chamarFuncao("fn_user_password_hash", userId) { rs ->
        rs.getString(1)
    }.singleOrNull()

suspend fun SessaoBd.updateProfile(
    userId: Int,
    name: String,
    email: String,
): AuthUserResponse =
    chamarFuncao("pr_update_profile", userId, name, email) { rs ->
        AuthUserResponse(
            id = rs.getInt("id"),
            name = rs.getString("name"),
            email = rs.getString("email"),
            role = rs.getString("role"),
        )
    }.single()

suspend fun SessaoBd.changePassword(
    userId: Int,
    passwordHash: String,
) {
    chamarProcedure("pr_change_password", userId, passwordHash)
}

suspend fun SessaoBd.deleteAccount(
    userId: Int,
) {
    chamarProcedure("pr_delete_account", userId)
}
