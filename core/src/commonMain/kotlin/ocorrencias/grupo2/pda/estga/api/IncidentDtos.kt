package ocorrencias.grupo2.pda.estga.api

import kotlinx.serialization.Serializable

@Serializable
data class IncidentSummaryDto(
    val id: Int,
    val title: String,
    val category: String, // String simplificada da primeira categoria para a listagem
    val state: StateDto,
    val freguesiaName: String,
    val concelhoName: String,
    val distanceMeters: Int,
    val validationsCount: Int,
    val interactionsCount: Int, // Número de upvotes/likes
    val dateIso8601: String, // Data formatada
    val isHidden: Boolean,
    val photos: List<String>, // Referências (IDs ou URLs) das fotos para a capa
    val x: Double = 0.0, // Longitude
    val y: Double = 0.0, // Latitude
)

@Serializable
data class IncidentDetailDto(
    val id: Int,
    val title: String,
    val description: String,
    val x: Double,
    val y: Double,
    val dateIso8601: String,
    val isHidden: Boolean,
    val state: StateDto,
    val reporterName: String,
    val reporterId: Int,
    val freguesia: FreguesiaDto?,
    val photos: List<String>, // Referências das fotos
    val categories: List<CategoryDto>,
    val validationsCount: Int,
    val invalidationsCount: Int,
    val interactionsCount: Int,
    val assignedTechnicians: List<AssignedTechnicianDto>,
    val responses: List<ResponseDto>,
    val userValidated: Boolean = false,
    val userInvalidated: Boolean = false,
    val userInteracted: Boolean = false,
    val forwardedEntities: List<String> = emptyList(),
)

@Serializable
data class AssignedTechnicianDto(
    val id: Int,
    val technicianId: Int,
    val technicianName: String,
    val entityName: String? = null,
    /** Whether the technician belongs to the entity of whoever asked for the incident. */
    val isOwnEntity: Boolean = false,
)

@Serializable
data class ResponseDto(
    val id: Int,
    val description: String,
    val dateIso8601: String,
    val userId: Int,
    val userName: String,
    val userRole: String,
    val photos: List<String>,
    val entityName: String? = null,
)

@Serializable
data class StateCountDto(
    val state: String,
    val total: Long,
)

@Serializable
data class EntityIncidentsPageDto(
    val page: Page<IncidentSummaryDto>,
    val counts: List<StateCountDto>,
)
