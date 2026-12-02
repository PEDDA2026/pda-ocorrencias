package ocorrencias.grupo2.pda.estga.bd

import ocorrencias.grupo2.pda.estga.api.AuthUserResponse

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