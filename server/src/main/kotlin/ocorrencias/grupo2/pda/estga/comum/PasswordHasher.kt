package ocorrencias.grupo2.pda.estga.comum

import at.favre.lib.crypto.bcrypt.BCrypt

object PasswordHasher {
    private const val CUSTO_BCRYPT = 12

    fun hash(password: String): String {
        require(password.isNotEmpty()) { "A password não pode estar vazia." }
        return BCrypt.withDefaults().hashToString(CUSTO_BCRYPT, password.toCharArray())
    }

    fun verify(password: String, hash: String): Boolean =
        BCrypt.verifyer().verify(password.toCharArray(), hash).verified
}
