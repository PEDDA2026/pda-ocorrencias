package ocorrencias.grupo2.pda.estga.api

import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType

/**
 * Entidade (GESTOR_ENTIDADE): transições de estado de ocorrências, gestão de técnicos
 * e criação/listagem de gestores da própria entidade.
 */
class EntityApi(
    private val client: ApiClient = ApiClient.default,
) {
    // --- Transições de estado e atribuição de técnicos (PEDDA-86) ---

    suspend fun transitionIncident(
        incidentId: Int,
        request: TransitionIncidentRequest,
    ): AppResult<Unit> =
        client.request("Erro ao atualizar o estado da ocorrência.") {
            post("incidents/$incidentId/transitions") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }

    suspend fun unassignTechnician(
        incidentId: Int,
        technicianId: Int,
    ): AppResult<Unit> =
        client.request("Erro ao remover o técnico da ocorrência.") {
            delete("incidents/$incidentId/technicians/$technicianId")
        }

    // --- Técnicos da entidade (PEDDA-60) ---

    suspend fun listTechnicians(
        q: String? = null,
        filter: TechnicianAvailabilityFilter = TechnicianAvailabilityFilter.ALL,
        page: Int = 1,
        pageSize: Int = DEFAULT_PAGE_SIZE,
    ): AppResult<EntityTechniciansPageDto> =
        client.request("Erro ao carregar os técnicos da entidade.") {
            get("entity/technicians") {
                q?.takeIf { it.isNotBlank() }?.let { parameter("q", it.trim()) }
                if (filter != TechnicianAvailabilityFilter.ALL) {
                    parameter("filter", filter.name)
                }
                parameter("page", page.coerceAtLeast(1))
                parameter("pageSize", pageSize.coerceIn(1, MAX_PAGE_SIZE))
            }
        }

    suspend fun getTechnicianDetail(technicianId: Int): AppResult<EntityTechnicianDetailDto> =
        client.request("Erro ao carregar os detalhes do técnico.") {
            get("entity/technicians/$technicianId")
        }

    suspend fun createTechnician(request: CreateTechnicianRequest): AppResult<EntityMemberDto> =
        client.request("Erro ao criar a conta de técnico.") {
            post("entity/technicians") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }

    suspend fun updateTechnician(
        technicianId: Int,
        request: UpdateTechnicianRequest,
    ): AppResult<EntityMemberDto> =
        client.request("Erro ao atualizar a conta de técnico.") {
            patch("entity/technicians/$technicianId") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }

    // --- Gestores da entidade ---

    suspend fun listManagers(
        q: String? = null,
        page: Int = 1,
        pageSize: Int = DEFAULT_PAGE_SIZE,
    ): AppResult<Page<EntityTeamMemberDto>> =
        client.request("Erro ao carregar os gestores da entidade.") {
            get("entity/managers") {
                q?.takeIf { it.isNotBlank() }?.let { parameter("q", it.trim()) }
                parameter("page", page.coerceAtLeast(1))
                parameter("pageSize", pageSize.coerceIn(1, MAX_PAGE_SIZE))
            }
        }

    suspend fun createManager(request: CreateAccountRequest): AppResult<EntityMemberDto> =
        client.request("Erro ao criar o gestor da entidade.") {
            post("entity/managers") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }

    private companion object {
        const val DEFAULT_PAGE_SIZE = 50
        const val MAX_PAGE_SIZE = 50
    }
}
