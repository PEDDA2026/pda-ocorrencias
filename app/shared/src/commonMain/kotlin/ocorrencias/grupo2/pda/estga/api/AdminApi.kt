package ocorrencias.grupo2.pda.estga.api

import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType

/**
 * Gestão da plataforma (GESTOR_PLATAFORMA): moderação de ocorrências, utilizadores,
 * categorias, entidades, equipas e gestores da plataforma.
 */
class AdminApi(
    private val client: ApiClient = ApiClient.default,
) {
    // --- Moderação de ocorrências (PEDDA-80) ---

    suspend fun listIncidents(
        q: String? = null,
        removed: Boolean? = null,
        flagged: Boolean = false,
        freguesiaId: String? = null,
        page: Int = 1,
        pageSize: Int = DEFAULT_PAGE_SIZE,
    ): AppResult<Page<ManagedIncidentDto>> =
        client.request("Erro ao carregar as ocorrências.") {
            get("management/incidents") {
                q?.takeIf { it.isNotBlank() }?.let { parameter("q", it.trim()) }
                removed?.let { parameter("removed", it) }
                if (flagged) parameter("flagged", true)
                freguesiaId?.takeIf { it.isNotBlank() }?.let { parameter("freguesiaId", it) }
                parameter("page", page.coerceAtLeast(1))
                parameter("pageSize", pageSize.coerceIn(1, MAX_PAGE_SIZE))
            }
        }

    suspend fun removeIncident(id: Int): AppResult<Unit> =
        client.request("Erro ao remover a ocorrência.") {
            post("management/incidents/$id/removal")
        }

    suspend fun restoreIncident(id: Int): AppResult<Unit> =
        client.request("Erro ao repor a ocorrência.") {
            delete("management/incidents/$id/removal")
        }

    // --- Utilizadores (PEDDA-81) ---

    suspend fun listUsers(
        q: String? = null,
        page: Int = 1,
        pageSize: Int = DEFAULT_PAGE_SIZE,
    ): AppResult<Page<ManagedUserDto>> =
        client.request("Erro ao carregar os utilizadores.") {
            get("management/users") {
                q?.takeIf { it.isNotBlank() }?.let { parameter("q", it.trim()) }
                parameter("page", page.coerceAtLeast(1))
                parameter("pageSize", pageSize.coerceIn(1, MAX_PAGE_SIZE))
            }
        }

    suspend fun listUserIncidents(
        userId: Int,
        page: Int = 1,
        pageSize: Int = DEFAULT_PAGE_SIZE,
    ): AppResult<Page<IncidentSummaryDto>> =
        client.request("Erro ao carregar as ocorrências do utilizador.") {
            get("management/users/$userId/incidents") {
                parameter("page", page.coerceAtLeast(1))
                parameter("pageSize", pageSize.coerceIn(1, MAX_PAGE_SIZE))
            }
        }

    suspend fun createCitizen(request: CreateAccountRequest): AppResult<AuthUserResponse> =
        client.request("Erro ao criar a conta de cidadão.") {
            post("management/users") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }

    suspend fun updateCitizen(id: Int, request: UpdateCitizenRequest): AppResult<AuthUserResponse> =
        client.request("Erro ao atualizar a conta do cidadão.") {
            put("management/users/$id") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }

    suspend fun setUserBlocked(id: Int, blocked: Boolean): AppResult<Unit> =
        client.request(if (blocked) "Erro ao bloquear a conta." else "Erro ao desbloquear a conta.") {
            put("management/users/$id/block") {
                contentType(ContentType.Application.Json)
                setBody(BlockRequest(blocked))
            }
        }

    // --- Categorias (PEDDA-82) ---

    suspend fun listCategories(): AppResult<List<CategoryDto>> =
        client.request("Erro ao carregar as categorias.") {
            get("categorias")
        }

    suspend fun createCategory(request: SaveCategoryRequest): AppResult<CategoryDto> =
        client.request("Erro ao criar a categoria.") {
            post("management/categories") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }

    suspend fun updateCategory(id: Int, request: SaveCategoryRequest): AppResult<CategoryDto> =
        client.request("Erro ao atualizar a categoria.") {
            put("management/categories/$id") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }

    // --- Entidades e Equipas (PEDDA-83) ---

    suspend fun listEntities(
        q: String? = null,
        page: Int = 1,
        pageSize: Int = DEFAULT_PAGE_SIZE,
    ): AppResult<Page<ManagedEntitySummaryDto>> =
        client.request("Erro ao carregar as entidades.") {
            get("management/entities") {
                q?.takeIf { it.isNotBlank() }?.let { parameter("q", it.trim()) }
                parameter("page", page.coerceAtLeast(1))
                parameter("pageSize", pageSize.coerceIn(1, MAX_PAGE_SIZE))
            }
        }

    suspend fun getEntity(id: Int): AppResult<ManagedEntityDto> =
        client.request("Erro ao carregar os detalhes da entidade.") {
            get("management/entities/$id")
        }

    suspend fun createEntity(request: SaveEntityRequest): AppResult<ManagedEntityDto> =
        client.request("Erro ao criar a entidade.") {
            post("management/entities") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }

    suspend fun updateEntity(id: Int, request: SaveEntityRequest): AppResult<ManagedEntityDto> =
        client.request("Erro ao atualizar a entidade.") {
            put("management/entities/$id") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }

    suspend fun setEntityBlocked(id: Int, blocked: Boolean): AppResult<Unit> =
        client.request(if (blocked) "Erro ao bloquear a entidade." else "Erro ao desbloquear a entidade.") {
            put("management/entities/$id/block") {
                contentType(ContentType.Application.Json)
                setBody(BlockRequest(blocked))
            }
        }

    suspend fun listEntityTeam(
        entityId: Int,
        role: String? = null,
        q: String? = null,
        page: Int = 1,
        pageSize: Int = DEFAULT_PAGE_SIZE,
    ): AppResult<Page<EntityTeamMemberDto>> =
        client.request("Erro ao carregar a equipa da entidade.") {
            get("management/entities/$entityId/team") {
                role?.takeIf { it.isNotBlank() }?.let { parameter("role", it) }
                q?.takeIf { it.isNotBlank() }?.let { parameter("q", it.trim()) }
                parameter("page", page.coerceAtLeast(1))
                parameter("pageSize", pageSize.coerceIn(1, MAX_PAGE_SIZE))
            }
        }

    suspend fun createEntityTeamMember(
        entityId: Int,
        request: CreateTeamMemberRequest,
    ): AppResult<EntityMemberDto> =
        client.request("Erro ao criar o membro da equipa.") {
            post("management/entities/$entityId/team") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }

    suspend fun updateEntityTeamMember(
        entityId: Int,
        memberId: Int,
        request: UpdateTeamMemberRequest,
    ): AppResult<EntityMemberDto> =
        client.request("Erro ao atualizar o membro da equipa.") {
            put("management/entities/$entityId/team/$memberId") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }

    // --- Gestores de Plataforma (PEDDA-84) ---

    suspend fun listPlatformManagers(
        q: String? = null,
        page: Int = 1,
        pageSize: Int = DEFAULT_PAGE_SIZE,
    ): AppResult<Page<PlatformManagerDto>> =
        client.request("Erro ao carregar os gestores da plataforma.") {
            get("management/platform-managers") {
                q?.takeIf { it.isNotBlank() }?.let { parameter("q", it.trim()) }
                parameter("page", page.coerceAtLeast(1))
                parameter("pageSize", pageSize.coerceIn(1, MAX_PAGE_SIZE))
            }
        }

    suspend fun createPlatformManager(request: CreateAccountRequest): AppResult<PlatformManagerDto> =
        client.request("Erro ao criar o gestor da plataforma.") {
            post("management/platform-managers") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }

    private companion object {
        const val DEFAULT_PAGE_SIZE = 50
        const val MAX_PAGE_SIZE = 50
    }
}
