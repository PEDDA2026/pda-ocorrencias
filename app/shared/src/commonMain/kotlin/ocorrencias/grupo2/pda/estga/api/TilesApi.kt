package ocorrencias.grupo2.pda.estga.api

import io.ktor.client.request.get

/**
 * Tiles do mapa (PEDDA-57): imagens PNG de 256 px (ou 512 px em alta densidade) pedidas à API
 * em `GET /tiles/{z}/{x}/{y}.png` / `GET /tiles/{z}/{x}/{y}@2x.png`.
 *
 * Usa o mesmo [ApiClient] (e portanto o mesmo endereço do servidor) que as outras APIs:
 * as apps **não têm endereço próprio para o mapa** — é o servidor que vai buscar os tiles ao
 * contentor de tiles, que não está acessível de fora. A rota é pública (não precisa de sessão).
 *
 * Quem desenha o mapa é a PEDDA-44; esta classe só traz os bytes.
 */
class TilesApi(
    private val client: ApiClient = ApiClient.default,
) {
    /**
     * Devolve o resultado [AppResult] do pedido do tile [z]/[x]/[y].
     */
    suspend fun getTileResult(z: Int, x: Int, y: Int, highDensity: Boolean = false): AppResult<ByteArray> {
        val suffix = if (highDensity) "@2x" else ""
        return client.request<ByteArray>("Erro ao carregar o mapa") {
            get("tiles/$z/$x/$y$suffix.png")
        }
    }

    /**
     * Devolve os bytes PNG do tile [z]/[x]/[y], ou `null` em **qualquer** erro (sem ligação,
     * servidor sem mapa configurado (503), tile inexistente (404), pedido inválido (400), ...).
     * Com `null` o mapa mostra esse tile vazio — um tile em falta não é um erro para o utilizador.
     *
     * @param z zoom, 0 a 18
     * @param x coluna, 0 a 2^z − 1
     * @param y linha, 0 a 2^z − 1
     * @param highDensity `true` → versão `@2x` (512 px) para ecrãs de alta densidade
     */
    suspend fun getTile(z: Int, x: Int, y: Int, highDensity: Boolean = false): ByteArray? {
        return (getTileResult(z, x, y, highDensity) as? AppResult.Success)?.data
    }
}
