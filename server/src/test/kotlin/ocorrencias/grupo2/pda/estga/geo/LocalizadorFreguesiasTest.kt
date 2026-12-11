package ocorrencias.grupo2.pda.estga.geo

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Testes do [LocalizadorFreguesias] com o ficheiro pequeno de [FreguesiasTeste] (ver o desenho lá). */
class LocalizadorFreguesiasTest {

    private val localizador = FreguesiasTeste.localizador()

    @Test
    fun carregaTodasAsLinhas() {
        assertEquals(2, localizador.total)
    }

    @Test
    fun pontoDentroDeUmPoligono() {
        val f = localizador.procurar(lat = 0.2, lon = 0.2)
        assertEquals("010101", f?.id)
        assertEquals("A", f?.name)
        assertEquals("União das freguesias de A", f?.officialName)
        assertEquals("0101", f?.concelhoId)
        assertEquals("01", f?.distritoId)
    }

    @Test
    fun pontoNoBuracoPertenceAOutraFreguesia() {
        // dentro do retângulo de A, mas no buraco → é de B
        assertEquals("020202", localizador.procurar(lat = 0.5, lon = 0.5)?.id)
    }

    @Test
    fun multiPolygonEncontraAParteSeparada() {
        assertEquals("020202", localizador.procurar(lat = 0.5, lon = 2.5)?.id)
    }

    @Test
    fun latitudeELongitudeNaoSaoTrocadas() {
        // (lat 2.5, lon 0.5) não existe; se a ordem estivesse trocada daria B
        assertNull(localizador.procurar(lat = 2.5, lon = 0.5))
    }

    @Test
    fun fronteiraContaComoDentro() {
        assertEquals("010101", localizador.procurar(lat = 0.5, lon = 0.0)?.id)
    }

    @Test
    fun pontoForaDeTudoDaNull() {
        assertNull(localizador.procurar(lat = 5.0, lon = 5.0))
        assertNull(localizador.procurar(lat = 0.5, lon = 1.5))  // entre A e B
    }

    @Test
    fun ficheiroInexistenteDaErroClaro() {
        val erro = assertFailsWith<IllegalArgumentException> { LocalizadorFreguesias.carregar(File("/nao/existe.geojsonl")) }
        assertTrue("não existe" in erro.message.orEmpty())
    }

    @Test
    fun ficheiroVazioDaErroClaro() {
        val erro = assertFailsWith<IllegalArgumentException> { LocalizadorFreguesias.carregar(FreguesiasTeste.ficheiro("")) }
        assertTrue("não tem freguesias" in erro.message.orEmpty())
    }

    @Test
    fun linhaInvalidaIndicaONumeroDaLinha() {
        val erro = assertFailsWith<IllegalArgumentException> {
            LocalizadorFreguesias.carregar(FreguesiasTeste.ficheiro(FreguesiasTeste.A, "{isto não é json"))
        }
        assertTrue("linha 2" in erro.message.orEmpty(), erro.message)
    }

    @Test
    fun geometriaNaoSuportadaDaErro() {
        val ponto = FreguesiasTeste.A.replace(Regex(""""geometry":.*}}$"""), """"geometry":{"type":"Point","coordinates":[0,0]}}""")
        assertFailsWith<IllegalArgumentException> { LocalizadorFreguesias.carregar(FreguesiasTeste.ficheiro(ponto)) }
    }
}
