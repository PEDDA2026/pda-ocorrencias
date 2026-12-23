package ocorrencias.grupo2.pda.estga.api

import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.delete
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import ocorrencias.grupo2.pda.estga.components.LocalPhoto
import ocorrencias.grupo2.pda.estga.incidents.IncidentFilter
import ocorrencias.grupo2.pda.estga.incidents.IncidentSortOrder
import ocorrencias.grupo2.pda.estga.rules.IncidentValidation
import ocorrencias.grupo2.pda.estga.rules.IncidentValidationError

/**
 * Ocorrências e respetivo catálogo de categorias.
 */
class IncidentsApi(
    private val client: ApiClient = ApiClient.default,
) {
    suspend fun getIncidents(
        filter: IncidentFilter = IncidentFilter(),
        page: Int = IncidentFilter.DEFAULT_PAGE,
        pageSize: Int = IncidentFilter.DEFAULT_PAGE_SIZE,
    ): AppResult<Page<IncidentSummaryDto>> =
        client.request("Erro ao carregar a lista de ocorrências") {
            get("incidents") {
                applyFilter(filter)
                applyPagination(page, pageSize)
            }
        }

    suspend fun getMyIncidents(
        lat: Double? = null,
        lon: Double? = null,
        page: Int = IncidentFilter.DEFAULT_PAGE,
        pageSize: Int = IncidentFilter.DEFAULT_PAGE_SIZE,
    ): AppResult<Page<IncidentSummaryDto>> =
        client.request("Erro ao carregar as minhas ocorrências") {
            get("accounts/me/incidents") {
                if (lat != null && lon != null) {
                    parameter("lat", lat)
                    parameter("lon", lon)
                }
                applyPagination(page, pageSize)
            }
        }

    suspend fun getEntityIncidents(
        filter: IncidentFilter = IncidentFilter(),
        page: Int = IncidentFilter.DEFAULT_PAGE,
        pageSize: Int = IncidentFilter.DEFAULT_PAGE_SIZE,
    ): AppResult<EntityIncidentsPageDto> =
        client.request("Erro ao carregar as ocorrências da entidade") {
            get("entity/incidents") {
                applyFilter(filter)
                applyPagination(page, pageSize)
            }
        }

    suspend fun getTechnicianTasks(
        filter: IncidentFilter = IncidentFilter(),
        page: Int = IncidentFilter.DEFAULT_PAGE,
        pageSize: Int = IncidentFilter.DEFAULT_PAGE_SIZE,
    ): AppResult<Page<IncidentSummaryDto>> =
        client.request("Erro ao carregar as tarefas") {
            get("technician/assigned-incidents") {
                applyFilter(filter)
                applyPagination(page, pageSize)
            }
        }

    suspend fun getIncident(id: Int): AppResult<IncidentDetailDto> =
        client.request("Erro ao carregar o detalhe da ocorrência") {
            get("incidents/$id")
        }

    /**
     * Cria uma ocorrência com até [IncidentValidation.MAX_PHOTOS] fotografias.
     *
     * O pedido é feito uma só vez. Com [AppResult.NoConnection] ou [AppResult.ServerFailure] a ocorrência
     * pode ter sido criada na mesma: só se pode repetir com o mesmo [CreateIncidentRequest.clientId],
     * que faz o servidor devolver a ocorrência já criada.
     */
    suspend fun createIncident(
        request: CreateIncidentRequest,
        photos: List<LocalPhoto> = emptyList(),
    ): AppResult<CreateIncidentResponse> =
        postWithPhotos("incidents", request, photos, "Erro ao criar a ocorrência")

    /** Edita uma ocorrência do próprio, enquanto está REPORTADA. Só mudam os campos não nulos de [request]. */
    suspend fun updateIncident(id: Int, request: UpdateIncidentRequest): AppResult<Unit> =
        client.request("Erro ao editar a ocorrência") {
            patch("incidents/$id") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }

    /** Responde à ocorrência [incidentId]. As fotografias e a repetição seguem as regras de [createIncident]. */
    suspend fun createResponse(
        incidentId: Int,
        request: CreateResponseRequest,
        photos: List<LocalPhoto> = emptyList(),
    ): AppResult<CreateResponseResponse> =
        postWithPhotos("incidents/$incidentId/responses", request, photos, "Erro ao enviar a resposta")

    /** Confirma a existência da ocorrência a partir da posição atual do cidadão. */
    suspend fun validateIncident(
        id: Int,
        position: ValidateIncidentRequest,
    ): AppResult<ValidationsCountDto> =
        client.request("Erro ao validar a ocorrência") {
            post("incidents/$id/validations") {
                contentType(ContentType.Application.Json)
                setBody(position)
            }
        }

    /** Invalida a ocorrência (não existe / já não se verifica) a partir da posição atual do cidadão. */
    suspend fun invalidateIncident(
        id: Int,
        position: ValidateIncidentRequest,
    ): AppResult<InvalidationsCountDto> =
        client.request("Erro ao invalidar a ocorrência") {
            post("incidents/$id/invalidations") {
                contentType(ContentType.Application.Json)
                setBody(position)
            }
        }

    /** Marca ou desmarca a ocorrência como relevante (idempotente). */
    suspend fun setInteraction(
        id: Int,
        isRelevant: Boolean,
    ): AppResult<InteractionsCountDto> =
        client.request("Erro ao atualizar a relevância da ocorrência") {
            if (isRelevant) {
                put("incidents/$id/interaction")
            } else {
                delete("incidents/$id/interaction")
            }
        }

    /**
     * Transita o estado de uma ocorrência (PEDDA-86).
     * Partilhada entre entidade e técnico para não duplicar o pedido.
     */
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

    suspend fun listCategories(): AppResult<List<CategoryDto>> =
        client.request("Erro ao carregar categorias.") {
            get("categorias")
        }

    private suspend inline fun <reified B, reified T> postWithPhotos(
        path: String,
        data: B,
        photos: List<LocalPhoto>,
        fallbackMessage: String,
    ): AppResult<T> {
        if (photos.size > IncidentValidation.MAX_PHOTOS) {
            return AppResult.Rejected(
                message = IncidentValidationError.TOO_MANY_PHOTOS.message,
                statusCode = HttpStatusCode.BadRequest.value,
            )
        }

        val parts = formData {
            append("dados", ApiClient.json.encodeToString(data))
            photos.forEachIndexed { index, photo ->
                append(
                    "foto$index",
                    photo.bytes,
                    Headers.build {
                        append(HttpHeaders.ContentType, photo.mimeType)
                        append(HttpHeaders.ContentDisposition, "filename=\"foto$index\"")
                    },
                )
            }
        }
        return client.request(fallbackMessage) {
            post(path) {
                timeout {
                    requestTimeoutMillis = UPLOAD_TIMEOUT_MS
                    // Também limita a espera pela resposta enquanto a rede ainda escoa as fotografias.
                    socketTimeoutMillis = UPLOAD_TIMEOUT_MS
                }
                setBody(MultiPartFormDataContent(parts))
            }
        }
    }

    private fun HttpRequestBuilder.applyFilter(filter: IncidentFilter) {
        filter.text?.takeIf { it.isNotBlank() }?.let { parameter("q", it) }
        filter.categoryId?.let { parameter("categoryId", it) }
        filter.stateId?.let { parameter("stateId", it) }
        filter.freguesiaId?.takeIf { it.isNotBlank() }?.let { parameter("freguesiaId", it) }
        if (filter.lat != null && filter.lon != null) {
            parameter("lat", filter.lat)
            parameter("lon", filter.lon)
        }
        filter.radiusMeters?.let { parameter("radiusMeters", it) }
        filter.withoutTechnician?.let { parameter("withoutTechnician", it) }
        if (!filter.includeClosed) {
            parameter("includeClosed", false)
        }
        if (filter.order != IncidentSortOrder.RECENT) {
            parameter("order", filter.order.name)
        }
    }

    private fun HttpRequestBuilder.applyPagination(page: Int, pageSize: Int) {
        parameter("page", page.coerceAtLeast(1))
        parameter("pageSize", pageSize.coerceIn(1, IncidentFilter.MAX_PAGE_SIZE))
    }

    private companion object {
        // Seis fotografias numa ligação móvel lenta não cabem nos 15 s dos outros pedidos.
        const val UPLOAD_TIMEOUT_MS = 120_000L
    }
}
