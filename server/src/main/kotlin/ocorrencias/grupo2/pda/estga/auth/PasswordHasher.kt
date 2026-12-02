package ocorrencias.grupo2.pda.estga.auth

import org.mindrot.jbcrypt.BCrypt

object PasswordHasher {
    private const val BCRYPT_COST = 12

    fun hash(plainPassword: String): String =
        BCrypt.hashpw(plainPassword, BCrypt.gensalt(BCRYPT_COST))

    fun verify(plainPassword: String, passwordHash: String): Boolean =
        runCatching { BCrypt.checkpw(plainPassword, passwordHash) }.getOrDefault(false)
}