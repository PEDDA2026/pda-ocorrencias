package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import ocorrencias.grupo2.pda.estga.SaudeResposta
import ocorrencias.grupo2.pda.estga.sayHello
import ocorrencias.grupo2.pda.estga.auth.AccountService
import ocorrencias.grupo2.pda.estga.auth.AuthService
import ocorrencias.grupo2.pda.estga.bd.BaseDados
import ocorrencias.grupo2.pda.estga.bd.ping
import ocorrencias.grupo2.pda.estga.geo.LocalizadorFreguesias
import ocorrencias.grupo2.pda.estga.photos.PhotosStorage
import ocorrencias.grupo2.pda.estga.push.PushEvent
import ocorrencias.grupo2.pda.estga.repositories.AlertsRepository
import ocorrencias.grupo2.pda.estga.repositories.CatalogRepository
import ocorrencias.grupo2.pda.estga.repositories.DeviceRepository
import ocorrencias.grupo2.pda.estga.repositories.EntityManagers
import ocorrencias.grupo2.pda.estga.repositories.EntityTechniciansService
import ocorrencias.grupo2.pda.estga.repositories.IncidentCreator
import ocorrencias.grupo2.pda.estga.repositories.IncidentEditor
import ocorrencias.grupo2.pda.estga.repositories.IncidentListings
import ocorrencias.grupo2.pda.estga.repositories.IncidentModeration
import ocorrencias.grupo2.pda.estga.repositories.IncidentTransitions
import ocorrencias.grupo2.pda.estga.repositories.IncidentVotes
import ocorrencias.grupo2.pda.estga.repositories.IncidentsRepository
import ocorrencias.grupo2.pda.estga.repositories.ManagementCategories
import ocorrencias.grupo2.pda.estga.repositories.ManagementEntities
import ocorrencias.grupo2.pda.estga.repositories.ManagementUsers
import ocorrencias.grupo2.pda.estga.repositories.PhotoVisibilityLookup
import ocorrencias.grupo2.pda.estga.repositories.PlatformManagers
import ocorrencias.grupo2.pda.estga.repositories.ResponseCreator

/**
 * Centralized registration of all application routes.
 */
fun Application.configureRoutes(
    bd: BaseDados? = null,
    versaoEsquema: Int = 0,
    authService: AuthService? = null,
    tiles: OrigemTiles? = null,
    freguesias: LocalizadorFreguesias? = null,
    photosStorage: PhotosStorage = PhotosStorage(),
    photoVisibilityLookup: PhotoVisibilityLookup? = null,
    authenticationEnabled: Boolean = false,
    devices: DeviceRepository? = null,
    accountService: AccountService? = null,
    alerts: AlertsRepository? = null,
    catalog: CatalogRepository? = null,
    incidents: IncidentsRepository? = null,
    incidentListings: IncidentListings? = null,
    incidentCreator: IncidentCreator? = null,
    incidentEditor: IncidentEditor? = null,
    responseCreator: ResponseCreator? = null,
    incidentVotes: IncidentVotes? = null,
    incidentTransitions: IncidentTransitions? = null,
    publishPush: (PushEvent) -> Unit = {},
    entityTechniciansService: EntityTechniciansService? = null,
    entityManagers: EntityManagers? = null,
    managementCategories: ManagementCategories? = null,
    platformManagers: PlatformManagers? = null,
    managementUsers: ManagementUsers? = null,
    incidentModeration: IncidentModeration? = null,
    managementEntities: ManagementEntities? = null,
) {
    require(bd == null || authService != null) {
        "Authentication service is required when database routes are enabled."
    }

    routing {
        // Public application endpoints
        get("/") {
            call.respondText(sayHello("Ktor"))
        }

        get("/saude") {
            bd?.ping()

            call.respond(
                HttpStatusCode.OK,
                SaudeResposta(
                    estado = "ok",
                    versaoEsquema = versaoEsquema,
                ),
            )
        }

        // Routes that do not depend on the database
        tilesRoutes(tiles)
        geoRoutes(freguesias, bd)
        photosRoutes(
            photosStorage = photosStorage,
            photoVisibilityLookup = photoVisibilityLookup,
            authenticationEnabled = authenticationEnabled,
        )

        // Database-dependent routes
        if (bd != null && authService != null) {
            authRoutes(authService)

            statesRoutes(bd)
        }

        // Public incidents feed and detail
        if (incidents != null) {
            incidentsRoutes(incidents, authenticationEnabled)
        }

        // Authenticated self-account routes (/contas/eu)
        if (accountService != null) {
            accountRoutes(accountService)
        }

        // Push notification devices (authenticated)
        if (devices != null) {
            deviceRoutes(devices)
        }

        // Alert areas and notifications (authenticated)
        if (alerts != null) {
            alertsRoutes(alerts)
        }

        // Personal incident listings (authenticated)
        if (incidentListings != null) {
            incidentListingsRoutes(incidentListings)
        }

        // Incident creation (authenticated)
        if (incidentCreator != null) {
            incidentCreationRoutes(incidentCreator, freguesias, photosStorage, publishPush)
        }

        // Incident editing (authenticated)
        if (incidentEditor != null) {
            incidentEditingRoutes(incidentEditor, freguesias)
        }

        // Incident responses (authenticated)
        if (responseCreator != null) {
            responsesRoutes(responseCreator, photosStorage, publishPush)
        }

        // Incident confirmations and relevance (authenticated)
        if (incidentVotes != null) {
            votesRoutes(incidentVotes)
        }

        // Incident state changes (authenticated)
        if (incidentTransitions != null) {
            transitionsRoutes(incidentTransitions, publishPush)
        }

        // Public catalog (categories and geo cascade lists)
        if (catalog != null) {
            catalogRoutes(catalog)
        }

        // Entity technician management (ENTITY_MANAGER only)
        if (entityTechniciansService != null) {
            entityTechniciansRoutes(entityTechniciansService)
        }

        // Entity manager accounts (ENTITY_MANAGER only)
        if (entityManagers != null) {
            entityManagersRoutes(entityManagers)
        }

        // Category management (PLATFORM_MANAGER only)
        if (managementCategories != null) {
            managementCategoriesRoutes(managementCategories)
        }

        // Platform manager accounts (PLATFORM_MANAGER only)
        if (platformManagers != null) {
            platformManagersRoutes(platformManagers)
        }

        // Account management (PLATFORM_MANAGER only)
        if (managementUsers != null) {
            managementUsersRoutes(managementUsers)
        }

        // Incident moderation (PLATFORM_MANAGER only)
        if (incidentModeration != null) {
            incidentModerationRoutes(incidentModeration, publishPush)
        }

        // Entity and team management (PLATFORM_MANAGER only)
        if (managementEntities != null) {
            managementEntitiesRoutes(managementEntities)
        }
    }
}