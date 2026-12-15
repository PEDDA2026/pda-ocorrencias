package ocorrencias.grupo2.pda.estga.bd

import ocorrencias.grupo2.pda.estga.api.AuthUserResponse

internal class LoginAccount(
    val id: Int,
    val name: String,
    val email: String,
    val passwordHash: String,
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