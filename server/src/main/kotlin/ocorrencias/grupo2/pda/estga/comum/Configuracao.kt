package ocorrencias.grupo2.pda.estga.comum

import ocorrencias.grupo2.pda.estga.bd.DbConfig
import java.io.File

data class Configuracao(
    val porta: Int,
    val bd: DbConfig,
    val jwtSegredo: String,
    val fotosDir: String?,
    /**
     * Endereço interno do servidor de tiles (contentor tileserver-gl, PEDDA-57), sem a parte
     * `/{z}/{x}/{y}.png` — ex.: `http://127.0.0.1:8081/styles/basic-preview`.
     * Opcional: sem ele o servidor arranca na mesma e `GET /tiles/...` responde 503.
     */
    val tilesInternoUrl: String? = null,
) {
    companion object {
        private const val PORTA_OMISSAO = 8080

        fun lerDoAmbiente(
            rootDir: File = File("."),
            env: (String) -> String? = System::getenv,
        ): Configuracao {
            val envFile = File(rootDir, ".env")
            val fileVars = if (envFile.isFile) DbConfig.parseEnvFile(envFile) else emptyMap()

            fun ler(nome: String): String? {
                return env(nome)?.trim()?.takeIf { it.isNotEmpty() }
                    ?: fileVars[nome]?.trim()?.takeIf { it.isNotEmpty() }
            }

            val bd = DbConfig.load(rootDir)

            val portaTexto = ler("PDA_PORTA")
            val porta = if (portaTexto == null) {
                PORTA_OMISSAO
            } else {
                portaTexto.toIntOrNull()?.takeIf { it in 1..65535 }
                    ?: throw IllegalArgumentException("PDA_PORTA inválida ('$portaTexto'). Use um número entre 1 e 65535.")
            }

            val jwtSegredo = ler("PDA_JWT_SEGREDO")
                ?: throw IllegalStateException("Variável em falta: PDA_JWT_SEGREDO. Defina-a no ficheiro .env ou nas variáveis de ambiente.")

            val fotosDir = ler("PDA_FOTOS_DIR")

            val tilesInternoUrl = ler("PDA_TILES_INTERNO_URL")?.trimEnd('/')
            if (tilesInternoUrl != null &&
                !(tilesInternoUrl.startsWith("http://") || tilesInternoUrl.startsWith("https://"))
            ) {
                throw IllegalArgumentException(
                    "PDA_TILES_INTERNO_URL inválida ('$tilesInternoUrl'). Use um URL http(s)://, " +
                        "ex.: http://127.0.0.1:8081/styles/basic-preview",
                )
            }

            return Configuracao(
                porta = porta,
                bd = bd,
                jwtSegredo = jwtSegredo,
                fotosDir = fotosDir,
                tilesInternoUrl = tilesInternoUrl,
            )
        }
    }
}
