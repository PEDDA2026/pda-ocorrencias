package ocorrencias.grupo2.pda.estga.comum

import ocorrencias.grupo2.pda.estga.api.FalseReportThreshold
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ConfiguracaoTest {

    private fun ler(
        minVotos: String? = null,
        percentagemInvalidacoes: String? = null,
    ): Configuracao {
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
            val ambiente = mapOf(
                "PDA_JWT_SEGREDO" to "x",
                "PDA_MIN_VOTOS_FALSO_REPORTE" to minVotos,
                "PDA_PERCENTAGEM_INVALIDACOES_FALSO_REPORTE" to percentagemInvalidacoes,
            )
            Configuracao.lerDoAmbiente(raiz, ambiente::get)
        } finally {
            raiz.deleteRecursively()
        }
    }

    @Test
    fun `false report threshold uses defaults and accepts valid overrides`() {
        assertEquals(FalseReportThreshold(10, 20), ler().falsoReporteLimite)
        assertEquals(FalseReportThreshold(15, 35), ler(minVotos = "15", percentagemInvalidacoes = "35").falsoReporteLimite)
    }

    @Test
    fun `invalid false report threshold values are rejected`() {
        for (texto in listOf("0", "-1", "abc")) {
            assertFailsWith<IllegalArgumentException>("minVotos=$texto") { ler(minVotos = texto) }
        }
        for (texto in listOf("0", "-5", "101", "abc")) {
            assertFailsWith<IllegalArgumentException>("percentagem=$texto") { ler(percentagemInvalidacoes = texto) }
        }
    }
}
