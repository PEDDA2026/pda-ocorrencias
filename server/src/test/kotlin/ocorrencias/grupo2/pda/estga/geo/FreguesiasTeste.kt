package ocorrencias.grupo2.pda.estga.geo

import java.io.File

/**
 * Ficheiro de freguesias pequeno para os testes, no mesmo formato do mapa/dados/freguesias.geojsonl
 * (uma Feature por linha, coordenadas [lon, lat]):
 *
 *   lat
 *    1 ┌───────────┐      ┌───┐
 *      │  A  ┌───┐ │      │ B │      A = quadrado lon 0..1, lat 0..1, com um BURACO lon/lat 0.4..0.6
 *      │     │ B │ │      │   │      B = MultiPolygon: o buraco de A + o quadrado lon 2..3, lat 0..1
 *    0 └─────┴───┴─┘      └───┘
 *      0           1      2   3  lon
 */
internal object FreguesiasTeste {
    private fun props(id: String, nome: String) =
        """{"id":"$id","name":"$nome","official_name":"União das freguesias de $nome","concelho_id":"${id.take(4)}",""" +
            """"concelho_name":"Concelho $nome","distrito_id":"${id.take(2)}","distrito_name":"Distrito $nome"}"""

    val A = """{"type":"Feature","properties":${props("010101", "A")},"geometry":{"type":"Polygon","coordinates":""" +
        """[[[0,0],[1,0],[1,1],[0,1],[0,0]],[[0.4,0.4],[0.6,0.4],[0.6,0.6],[0.4,0.6],[0.4,0.4]]]}}"""

    val B = """{"type":"Feature","properties":${props("020202", "B")},"geometry":{"type":"MultiPolygon","coordinates":""" +
        """[[[[0.4,0.4],[0.6,0.4],[0.6,0.6],[0.4,0.6],[0.4,0.4]]],[[[2,0],[3,0],[3,1],[2,1],[2,0]]]]}}"""

    fun ficheiro(vararg linhas: String): File =
        File.createTempFile("freguesias", ".geojsonl").apply {
            deleteOnExit()
            writeText(linhas.joinToString("\n", postfix = "\n"))
        }

    fun localizador(): LocalizadorFreguesias = LocalizadorFreguesias.carregar(ficheiro(A, B))
}
