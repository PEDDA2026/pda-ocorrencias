package ocorrencias.grupo2.pda.estga.auth

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import java.util.Date

class JwtService(
    secret: String,
    private val issuer: String,
    private val audience: String
) {

    private val algorithm = Algorithm.HMAC256(secret)

    private val validadeToken = 60 * 60 * 1000L

    val verifier = JWT
        .require(algorithm)
        .withIssuer(issuer)
        .withAudience(audience)
        .withClaimPresence("exp")
        .build()

    fun generateToken(userId: Int): String {

        return JWT.create()
            .withIssuer(issuer)
            .withAudience(audience)
            .withSubject(userId.toString())
            .withIssuedAt(Date())
            .withExpiresAt(
                Date(System.currentTimeMillis() + validadeToken)
            )
            .sign(algorithm)
    }
}