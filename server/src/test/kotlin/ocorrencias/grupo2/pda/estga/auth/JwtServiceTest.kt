package ocorrencias.grupo2.pda.estga.auth

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.auth0.jwt.exceptions.JWTVerificationException
import com.auth0.jwt.exceptions.TokenExpiredException
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class JwtServiceTest {

    private val secret = "test-secret-for-jwt-signing"
    private val issuer = "incidents-api"
    private val audience = "incidents-app"

    private val jwtService = JwtService(
        secret = secret,
        issuer = issuer,
        audience = audience
    )

    @Test
    fun generatesValidToken() {
        val token = jwtService.generateToken(1)

        val decoded = jwtService.verifier.verify(token)

        assertEquals("1", decoded.subject)
        assertEquals(issuer, decoded.issuer)
        assertTrue(audience in decoded.audience)
        assertNotNull(decoded.issuedAt)
        assertNotNull(decoded.expiresAt)
    }

    @Test
    fun tokenHasOneHourValidity() {
        val token = jwtService.generateToken(1)
        val decoded = jwtService.verifier.verify(token)

        val validityMillis =
            decoded.expiresAt.time - decoded.issuedAt.time

        assertEquals(3_600_000L, validityMillis)
    }

    @Test
    fun rejectsMalformedToken() {
        assertFailsWith<JWTVerificationException> {
            jwtService.verifier.verify("invalid-token")
        }
    }

    @Test
    fun rejectsTokenSignedWithDifferentSecret() {
        val differentJwtService = JwtService(
            secret = "different-test-secret",
            issuer = issuer,
            audience = audience
        )

        val token = differentJwtService.generateToken(1)

        assertFailsWith<JWTVerificationException> {
            jwtService.verifier.verify(token)
        }
    }

    @Test
    fun rejectsTokenWithIncorrectIssuer() {
        val differentJwtService = JwtService(
            secret = secret,
            issuer = "incorrect-issuer",
            audience = audience
        )

        val token = differentJwtService.generateToken(1)

        assertFailsWith<JWTVerificationException> {
            jwtService.verifier.verify(token)
        }
    }

    @Test
    fun rejectsTokenWithIncorrectAudience() {
        val differentJwtService = JwtService(
            secret = secret,
            issuer = issuer,
            audience = "incorrect-audience"
        )

        val token = differentJwtService.generateToken(1)

        assertFailsWith<JWTVerificationException> {
            jwtService.verifier.verify(token)
        }
    }

    @Test
    fun rejectsExpiredToken() {
        val now = System.currentTimeMillis()

        val token = JWT.create()
            .withIssuer(issuer)
            .withAudience(audience)
            .withSubject("1")
            .withIssuedAt(Date(now - 7_200_000L))
            .withExpiresAt(Date(now - 3_600_000L))
            .sign(Algorithm.HMAC256(secret))

        assertFailsWith<TokenExpiredException> {
            jwtService.verifier.verify(token)
        }
    }

    @Test
    fun rejectsTokenWithoutExpiration() {
        val token = JWT.create()
            .withIssuer(issuer)
            .withAudience(audience)
            .withSubject("1")
            .withIssuedAt(Date())
            .sign(Algorithm.HMAC256(secret))

        assertFailsWith<JWTVerificationException> {
            jwtService.verifier.verify(token)
        }
    }
}