package ocorrencias.grupo2.pda.estga

import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopped
import io.ktor.server.application.install
import io.ktor.server.application.log
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import ocorrencias.grupo2.pda.estga.api.FalseReportThreshold
import ocorrencias.grupo2.pda.estga.auth.AccountService
import ocorrencias.grupo2.pda.estga.auth.AuthService
import ocorrencias.grupo2.pda.estga.auth.JwtService
import ocorrencias.grupo2.pda.estga.auth.configureAuthentication
import ocorrencias.grupo2.pda.estga.bd.BaseDados
import ocorrencias.grupo2.pda.estga.bd.DbConfig
import ocorrencias.grupo2.pda.estga.bd.Migracoes
import ocorrencias.grupo2.pda.estga.bd.findLoginAccount
import ocorrencias.grupo2.pda.estga.bd.ping
import ocorrencias.grupo2.pda.estga.bd.registerUser
import ocorrencias.grupo2.pda.estga.comum.Configuracao
import ocorrencias.grupo2.pda.estga.comum.PasswordHasher
import ocorrencias.grupo2.pda.estga.comum.instalarErros
import ocorrencias.grupo2.pda.estga.comum.configureRequestLimits
import ocorrencias.grupo2.pda.estga.geo.LocalizadorFreguesias
import ocorrencias.grupo2.pda.estga.photos.PhotosStorage
import ocorrencias.grupo2.pda.estga.push.FirebasePushClient
import ocorrencias.grupo2.pda.estga.push.PushEvent
import ocorrencias.grupo2.pda.estga.push.PushQueue
import ocorrencias.grupo2.pda.estga.push.PushSender
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthLookup
import ocorrencias.grupo2.pda.estga.repositories.AccountProfileRepository
import ocorrencias.grupo2.pda.estga.repositories.AccountsRepository
import ocorrencias.grupo2.pda.estga.repositories.AlertsRepository
import ocorrencias.grupo2.pda.estga.repositories.CatalogRepository
import ocorrencias.grupo2.pda.estga.repositories.CitizenRegistrar
import ocorrencias.grupo2.pda.estga.repositories.DatabaseAccountProfileRepository
import ocorrencias.grupo2.pda.estga.repositories.DatabaseAlertsRepository
import ocorrencias.grupo2.pda.estga.repositories.DatabaseCatalogRepository
import ocorrencias.grupo2.pda.estga.repositories.DatabaseDeviceRepository
import ocorrencias.grupo2.pda.estga.repositories.DatabaseEntityTechniciansRepository
import ocorrencias.grupo2.pda.estga.repositories.DatabaseIncidentCreator
import ocorrencias.grupo2.pda.estga.repositories.DatabaseIncidentEditor
import ocorrencias.grupo2.pda.estga.repositories.DatabaseIncidentListings
import ocorrencias.grupo2.pda.estga.repositories.DatabaseIncidentModeration
import ocorrencias.grupo2.pda.estga.repositories.DatabaseIncidentTransitions
import ocorrencias.grupo2.pda.estga.repositories.DatabaseIncidentVotes
import ocorrencias.grupo2.pda.estga.repositories.DatabaseIncidentsRepository
import ocorrencias.grupo2.pda.estga.repositories.DatabaseManagementCategories
import ocorrencias.grupo2.pda.estga.repositories.DatabaseManagementEntities
import ocorrencias.grupo2.pda.estga.repositories.DatabaseManagementUsers
import ocorrencias.grupo2.pda.estga.repositories.DatabasePhotoVisibilityLookup
import ocorrencias.grupo2.pda.estga.repositories.DatabasePlatformManagers
import ocorrencias.grupo2.pda.estga.repositories.DatabaseEntityManagers
import ocorrencias.grupo2.pda.estga.repositories.DatabaseResponseCreator
import ocorrencias.grupo2.pda.estga.repositories.DeviceRepository
import ocorrencias.grupo2.pda.estga.repositories.EntityManagers
import ocorrencias.grupo2.pda.estga.repositories.EntityTechniciansRepository
import ocorrencias.grupo2.pda.estga.repositories.EntityTechniciansService
import ocorrencias.grupo2.pda.estga.repositories.IncidentCreator
import ocorrencias.grupo2.pda.estga.repositories.IncidentEditor
import ocorrencias.grupo2.pda.estga.repositories.IncidentListings
import ocorrencias.grupo2.pda.estga.repositories.IncidentModeration
import ocorrencias.grupo2.pda.estga.repositories.IncidentTransitions
import ocorrencias.grupo2.pda.estga.repositories.IncidentVotes
import ocorrencias.grupo2.pda.estga.repositories.IncidentsRepository
import ocorrencias.grupo2.pda.estga.repositories.LoginAccountLookup
import ocorrencias.grupo2.pda.estga.repositories.ManagementCategories
import ocorrencias.grupo2.pda.estga.repositories.ManagementEntities
import ocorrencias.grupo2.pda.estga.repositories.ManagementUsers
import ocorrencias.grupo2.pda.estga.repositories.PhotoVisibilityLookup
import ocorrencias.grupo2.pda.estga.repositories.PlatformManagers
import ocorrencias.grupo2.pda.estga.repositories.ResponseCreator
import ocorrencias.grupo2.pda.estga.routes.OrigemTiles
import ocorrencias.grupo2.pda.estga.routes.configureRoutes
import org.slf4j.LoggerFactory
import kotlin.system.exitProcess

@Serializable
data class SaudeResposta(
    val estado: String,
    val versaoEsquema: Int,
)

fun main(args: Array<String>) {
    when (val comando = args.firstOrNull()) {
        "hash-password" -> {
            val password = args.getOrNull(1)

            if (password.isNullOrEmpty()) {
                System.err.println("Uso: hash-password <password>")
                exitProcess(1)
            }

            println(PasswordHasher.hash(password))
            return
        }

        "migrate" -> {
            val configBd = DbConfig.load()

            BaseDados.ligar(configBd, maximoLigacoes = 2).use { bd ->
                val versao = runBlocking {
                    Migracoes.migrar(bd)
                }

                println(
                    "Migrações Flyway aplicadas com sucesso " +
                            "(schema='${configBd.schema}', versão=$versao)."
                )
            }

            return
        }

        "repair" -> {
            val configBd = DbConfig.load()

            BaseDados.ligar(configBd, maximoLigacoes = 2).use { bd ->
                runBlocking {
                    Migracoes.reparar(bd)
                }

                println(
                    "Histórico de migrações Flyway reparado com sucesso " +
                            "(schema='${configBd.schema}')."
                )
            }

            return
        }

        "push-teste" -> enviarPushTeste(args.drop(1))

        null -> iniciarServidor()

        else -> {
            System.err.println(
                "Comando desconhecido: '$comando'. " +
                        "Comandos suportados: hash-password, migrate, repair, push-teste"
            )
            exitProcess(1)
        }
    }
}

/**
 * Envia um push de verdade aos telemóveis registados de uma conta, para testar o caminho todo:
 * `./gradlew :server:run --args="push-teste <id da conta> <id da ocorrência> <texto>"`
 */
private fun enviarPushTeste(args: List<String>) {
    val userId = args.getOrNull(0)?.toIntOrNull()
    val incidentId = args.getOrNull(1)?.toIntOrNull()
    val text = args.drop(2).joinToString(" ")

    if (userId == null || incidentId == null || text.isBlank()) {
        System.err.println("Uso: push-teste <id da conta> <id da ocorrência> <texto>")
        exitProcess(1)
    }

    val config = Configuracao.lerDoAmbiente()
    val client = FirebasePushClient.fromKeyFile(config.firebaseChave) ?: exitProcess(1)

    BaseDados.ligar(config, maximoLigacoes = 2).use { bd ->
        val sentCount = runBlocking {
            PushSender(DatabaseDeviceRepository(bd), client).send(listOf(userId), incidentId, text)
        }
        println("Push aceite pelo Firebase para $sentCount telemóvel(eis) da conta $userId.")
    }
}

private fun iniciarServidor() {
    val config = Configuracao.lerDoAmbiente()

    val photosStorage = PhotosStorage.fromConfig(config)

    val jwtService = JwtService(
        secret = config.jwtSegredo,
        issuer = "incidents-api",
        audience = "incidents-app",
    )

    val bd = BaseDados.ligar(config)

    val versaoEsquema = try {
        runBlocking {
            val versao = Migracoes.migrar(bd)
            bd.ping()
            versao
        }
    } catch (erro: Throwable) {
        bd.close()
        throw erro
    }

    val accountsRepository = AccountsRepository(bd)

    // Mapa (PEDDA-57): só há origem de tiles se
    // PDA_TILES_INTERNO_URL estiver definida.
    val tiles = config.tilesInternoUrl?.let {
        OrigemTiles(it)
    }

    // Freguesia de um ponto (GET /geo/freguesia):
    // polígonos lidos uma vez para memória.
    val freguesias = carregarFreguesias(config)

    // Notificações push (PEDDA-54): uma corrotina ouve os avisos e envia-os pelo Firebase.
    // As rotas recebem-na por publishPush; publicam avisos as ocorrências novas (PEDDA-20), as respostas (PEDDA-88), as mudanças de estado (PEDDA-86) e as remoções (PEDDA-80).
    val pushQueue = PushQueue(
        PushSender(
            devices = DatabaseDeviceRepository(bd),
            client = FirebasePushClient.fromKeyFile(config.firebaseChave),
        )
    )

    embeddedServer(
        Netty,
        port = config.porta,
        host = "0.0.0.0",
    ) {
        monitor.subscribe(ApplicationStopped) {
            // Antes da BD: os avisos que faltam ainda precisam dela
            runBlocking { pushQueue.close() }
            bd.close()
        }

        module(
            versaoEsquema = versaoEsquema,
            bd = bd,
            tiles = tiles,
            freguesias = freguesias,
            photosStorage = photosStorage,
            jwtService = jwtService,
            accountsRepository = accountsRepository,
            publishPush = pushQueue::publish,
            falseReportThreshold = config.falsoReporteLimite,
        )
    }.start(wait = true)
}

/**
 * Lê os polígonos das freguesias de `PDA_FREGUESIAS_FICHEIRO`.
 * Não é fatal: se faltar ou estiver estragado, o servidor
 * arranca na mesma e `GET /geo/freguesia` e `POST /incidents` respondem 503.
 */
private fun carregarFreguesias(
    config: Configuracao,
): LocalizadorFreguesias? {
    val log = LoggerFactory.getLogger("Freguesias")
    val ficheiro = config.freguesiasFicheiro ?: return null

    return try {
        val inicio = System.nanoTime()

        LocalizadorFreguesias.carregar(ficheiro).also {
            log.info(
                "Freguesias carregadas: ${it.total} de " +
                        "'${ficheiro.path}' em " +
                        "${(System.nanoTime() - inicio) / 1_000_000} ms."
            )
        }
    } catch (erro: Exception) {
        log.warn(
            "Sem freguesias (${erro.message}): " +
                    "GET /geo/freguesia e POST /incidents vão responder 503. " +
                    "Gere-as com './pda limites'."
        )

        null
    }
}

/**
 * Configures application plugins, authentication and routes.
 *
 * Optional parameters allow tests to initialize only the
 * functionality they require.
 *
 * - [bd] null: database-dependent routes are disabled.
 * - [tiles] null: map tile requests return 503.
 * - [freguesias] null: geographical location and incident creation requests return 503.
 * - [jwtService] and [accountsRepository] must be provided together.
 * - [devices] null: push device routes are disabled.
 * - Authentication is required when database routes are enabled.
 */
fun Application.module(
    versaoEsquema: Int = 0,
    bd: BaseDados? = null,
    tiles: OrigemTiles? = null,
    freguesias: LocalizadorFreguesias? = null,
    photosStorage: PhotosStorage = PhotosStorage(),
    jwtService: JwtService? = null,
    accountsRepository: AccountAuthLookup? = null,
    photoVisibilityLookup: PhotoVisibilityLookup? = bd?.let(::DatabasePhotoVisibilityLookup),
    devices: DeviceRepository? = bd?.let(::DatabaseDeviceRepository),
    accountProfileRepository: AccountProfileRepository? = bd?.let(::DatabaseAccountProfileRepository),
    alerts: AlertsRepository? = bd?.let(::DatabaseAlertsRepository),
    catalog: CatalogRepository? = bd?.let(::DatabaseCatalogRepository),
    incidents: IncidentsRepository? = bd?.let(::DatabaseIncidentsRepository),
    incidentListings: IncidentListings? = bd?.let(::DatabaseIncidentListings),
    incidentCreator: IncidentCreator? = bd?.let(::DatabaseIncidentCreator),
    incidentEditor: IncidentEditor? = bd?.let(::DatabaseIncidentEditor),
    responseCreator: ResponseCreator? = bd?.let(::DatabaseResponseCreator),
    incidentVotes: IncidentVotes? = bd?.let(::DatabaseIncidentVotes),
    incidentTransitions: IncidentTransitions? = bd?.let(::DatabaseIncidentTransitions),
    publishPush: (PushEvent) -> Unit = {},
    entityTechnicians: EntityTechniciansRepository? = bd?.let(::DatabaseEntityTechniciansRepository),
    entityManagers: EntityManagers? = bd?.let(::DatabaseEntityManagers),
    managementCategories: ManagementCategories? = bd?.let(::DatabaseManagementCategories),
    platformManagers: PlatformManagers? = bd?.let(::DatabasePlatformManagers),
    managementUsers: ManagementUsers? = bd?.let(::DatabaseManagementUsers),
    falseReportThreshold: FalseReportThreshold = FalseReportThreshold.DEFAULT,
    incidentModeration: IncidentModeration? = bd?.let { DatabaseIncidentModeration(it, falseReportThreshold) },
    managementEntities: ManagementEntities? = bd?.let(::DatabaseManagementEntities),
) {
    install(CallLogging)

    install(ContentNegotiation) {
        json()
    }

    instalarErros()

    configureRequestLimits()

    require(
        (jwtService == null) == (accountsRepository == null)
    ) {
        "JWT service and accounts repository must be provided together."
    }

    require(
        bd == null || jwtService != null
    ) {
        "Authentication must be configured when database routes are enabled."
    }

    if (jwtService != null && accountsRepository != null) {
        configureAuthentication(
            jwtService = jwtService,
            accountsRepository = accountsRepository,
        )
    }

    if (tiles == null) {
        log.info(
            "PDA_TILES_INTERNO_URL não definida: " +
                    "GET /tiles/... vai responder 503 (mapa indisponível)."
        )
    }

    if (freguesias == null) {
        log.info(
            "Sem freguesias carregadas: GET /geo/freguesia e POST /incidents " +
                    "vão responder 503 (ver PDA_FREGUESIAS_FICHEIRO)."
        )
    }

    val authService =
        if (
            bd != null &&
            jwtService != null &&
            accountsRepository != null
        ) {
            AuthService(
                loginAccountLookup = LoginAccountLookup { email ->
                    bd.findLoginAccount(email)
                },
                accountsRepository = accountsRepository,
                jwtService = jwtService,
                citizenRegistrar = CitizenRegistrar { name, email, passwordHash ->
                    bd.registerUser(
                        name = name,
                        email = email,
                        passwordHash = passwordHash,
                    )
                },
            )
        } else {
            null
        }

    val accountService =
        if (jwtService != null && accountProfileRepository != null) {
            AccountService(accountProfileRepository)
        } else {
            null
        }

    val entityTechniciansService =
        if (jwtService != null && entityTechnicians != null) {
            EntityTechniciansService(entityTechnicians)
        } else {
            null
        }

    configureRoutes(
        bd = bd,
        versaoEsquema = versaoEsquema,
        authService = authService,
        tiles = tiles,
        freguesias = freguesias,
        photosStorage = photosStorage,
        photoVisibilityLookup = photoVisibilityLookup,
        authenticationEnabled = jwtService != null,
        devices = devices,
        accountService = accountService,
        alerts = if (jwtService != null) alerts else null,
        catalog = catalog,
        incidents = incidents,
        incidentListings = if (jwtService != null) incidentListings else null,
        incidentCreator = if (jwtService != null) incidentCreator else null,
        incidentEditor = if (jwtService != null) incidentEditor else null,
        responseCreator = if (jwtService != null) responseCreator else null,
        incidentVotes = if (jwtService != null) incidentVotes else null,
        incidentTransitions = if (jwtService != null) incidentTransitions else null,
        publishPush = publishPush,
        entityTechniciansService = entityTechniciansService,
        entityManagers = if (jwtService != null) entityManagers else null,
        managementCategories = if (jwtService != null) managementCategories else null,
        platformManagers = if (jwtService != null) platformManagers else null,
        managementUsers = if (jwtService != null) managementUsers else null,
        incidentModeration = if (jwtService != null) incidentModeration else null,
        managementEntities = if (jwtService != null) managementEntities else null,
    )
}