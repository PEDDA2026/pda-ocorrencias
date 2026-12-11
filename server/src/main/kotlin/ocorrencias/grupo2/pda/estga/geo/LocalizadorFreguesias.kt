package ocorrencias.grupo2.pda.estga.geo

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import ocorrencias.grupo2.pda.estga.api.FreguesiaDto
import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.Geometry
import org.locationtech.jts.geom.GeometryFactory
import org.locationtech.jts.geom.LinearRing
import org.locationtech.jts.geom.Polygon
import org.locationtech.jts.geom.impl.PackedCoordinateSequence
import org.locationtech.jts.geom.impl.PackedCoordinateSequenceFactory
import org.locationtech.jts.index.strtree.STRtree
import java.io.File

/*
 * Em que freguesia fica um ponto (GET /geo/freguesia).
 *
 * Os polígonos das 3259 freguesias (CAOP2025 da DGT) vêm de mapa/dados/freguesias.geojsonl,
 * gerado por './pda limites' (mapa/limites/converter.sh): GeoJSON com UMA Feature POR LINHA,
 * em lat/lon (EPSG:4326). São lidos UMA vez, no arranque, para memória:
 *
 *   freguesias.geojsonl ──(linha a linha)──▶ polígonos JTS ──▶ índice STRtree (por retângulo envolvente)
 *
 * Cada pedido é só uma conta em memória (sem BD, sem rede):
 *   1. o índice devolve as poucas freguesias cujo retângulo contém o ponto;
 *   2. dessas, fica a que tem o ponto DENTRO do polígono (`covers`: a fronteira conta como dentro).
 *
 * Atenção à ordem: o GeoJSON e a JTS usam (x, y) = (longitude, latitude).
 *
 * As coordenadas ficam em PackedCoordinateSequence (arrays de double), que gasta muito menos
 * memória do que um objeto Coordinate por vértice (são ~4 milhões de vértices).
 */
class LocalizadorFreguesias private constructor(
    private val indice: STRtree,
    /** Número de freguesias carregadas (3259 com a CAOP2025). */
    val total: Int,
) {
    private class Entrada(val geometria: Geometry, val freguesia: FreguesiaDto)

    /** A freguesia que contém o ponto, ou `null` se o ponto não cai em nenhuma (mar, Espanha, ...). */
    fun procurar(lat: Double, lon: Double): FreguesiaDto? {
        val ponto = FABRICA.createPoint(Coordinate(lon, lat))
        return indice.query(ponto.envelopeInternal)
            .asSequence()
            .map { it as Entrada }
            .firstOrNull { it.geometria.covers(ponto) }
            ?.freguesia
    }

    companion object {
        private val FABRICA = GeometryFactory(PackedCoordinateSequenceFactory.DOUBLE_FACTORY)
        private val JSON = Json { ignoreUnknownKeys = true }

        /**
         * Lê o ficheiro (uma Feature GeoJSON por linha). Lança [IllegalArgumentException] com uma
         * mensagem clara se o ficheiro não existir, estiver vazio ou tiver uma linha inválida.
         */
        fun carregar(ficheiro: File): LocalizadorFreguesias {
            require(ficheiro.isFile) { "o ficheiro '${ficheiro.path}' não existe" }
            val indice = STRtree()
            var total = 0
            ficheiro.bufferedReader(Charsets.UTF_8).useLines { linhas ->
                linhas.forEachIndexed { i, linha ->
                    if (linha.isBlank()) return@forEachIndexed
                    val entrada = try {
                        lerFeature(JSON.parseToJsonElement(linha).jsonObject)
                    } catch (erro: Exception) {
                        throw IllegalArgumentException("linha ${i + 1} de '${ficheiro.path}' inválida: ${erro.message}", erro)
                    }
                    indice.insert(entrada.geometria.envelopeInternal, entrada)
                    total++
                }
            }
            require(total > 0) { "o ficheiro '${ficheiro.path}' não tem freguesias" }
            indice.build()
            return LocalizadorFreguesias(indice, total)
        }

        private fun lerFeature(feature: JsonObject): Entrada {
            val p = feature.getValue("properties").jsonObject
            fun texto(campo: String) = p.getValue(campo).jsonPrimitive.content
            val freguesia = FreguesiaDto(
                id = texto("id"),
                name = texto("name"),
                officialName = texto("official_name"),
                concelhoId = texto("concelho_id"),
                concelhoName = texto("concelho_name"),
                distritoId = texto("distrito_id"),
                distritoName = texto("distrito_name"),
            )
            return Entrada(lerGeometria(feature.getValue("geometry").jsonObject), freguesia)
        }

        private fun lerGeometria(g: JsonObject): Geometry {
            val coords = g.getValue("coordinates").jsonArray
            return when (val tipo = g.getValue("type").jsonPrimitive.content) {
                "Polygon" -> poligono(coords)
                "MultiPolygon" -> FABRICA.createMultiPolygon(coords.map { poligono(it.jsonArray) }.toTypedArray())
                else -> throw IllegalArgumentException("geometria '$tipo' não suportada (só Polygon/MultiPolygon)")
            }
        }

        /** Anel 0 = contorno; os seguintes são buracos (ex.: uma freguesia dentro de outra). */
        private fun poligono(aneis: JsonArray): Polygon {
            val todos = aneis.map { anel(it.jsonArray) }
            return FABRICA.createPolygon(todos.first(), todos.drop(1).toTypedArray())
        }

        private fun anel(pontos: JsonArray): LinearRing {
            val xy = DoubleArray(pontos.size * 2)
            pontos.forEachIndexed { i, ponto ->
                val par = ponto.jsonArray
                xy[2 * i] = par[0].jsonPrimitive.double      // longitude
                xy[2 * i + 1] = par[1].jsonPrimitive.double  // latitude
            }
            return FABRICA.createLinearRing(PackedCoordinateSequence.Double(xy, 2, 0))
        }
    }
}
