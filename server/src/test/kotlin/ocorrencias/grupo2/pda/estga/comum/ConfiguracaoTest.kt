package ocorrencias.grupo2.pda.estga.comum

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ConfiguracaoTest {

    private fun ler(limite: String?): Configuracao {
        val raiz = createTempDirectory("configuracao").toFile()
        return try {
            File(raiz, ".env").writeText(
                """
                PDA_DB_URL=jdbc:postgresql://localhost:5432/x
                PDA_DB_UTILIZADOR=x
                PDA_DB_PASSWORD=x
                PDA_DB_SCHEMA=teste
                """.trimIndent(),
            )
            val ambiente = mapOf("PDA_JWT_SEGREDO" to "x", "PDA_LIMITE_INVALIDACOES" to limite)
            Configuracao.lerDoAmbiente(raiz, ambiente::get)
        } finally {
            raiz.deleteRecursively()
        }
    }

    @Test
    fun `invalidations threshold is optional and has to be a positive number`() {
        assertEquals(3, ler(null).limiteInvalidacoes)
        assertEquals(5, ler("5").limiteInvalidacoes)
        for (texto in listOf("0", "-1", "abc")) {
            assertFailsWith<IllegalArgumentException>(texto) { ler(texto) }
        }
    }
}
