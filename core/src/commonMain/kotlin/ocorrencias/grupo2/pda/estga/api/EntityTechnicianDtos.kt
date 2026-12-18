package ocorrencias.grupo2.pda.estga.api

import kotlinx.serialization.Serializable

@Serializable
enum class TechnicianAvailabilityFilter {
    ALL,
    AVAILABLE,
    IN_FIELD,
}

@Serializable
data class EntityTechnicianSummaryDto(
    val id: Int,
    val name: String,
    val email: String,
    val inField: Boolean,
    val assignedCount: Int,
    val openCount: Int,
)

@Serializable
data class EntityTechniciansCountsDto(
    val total: Long,
    val available: Long,
    val inField: Long,
)

@Serializable
data class EntityTechniciansPageDto(
    val page: Page<EntityTechnicianSummaryDto>,
    val counts: EntityTechniciansCountsDto,
)

@Serializable
data class CreateTechnicianRequest(
    val name: String,
    val email: String,
    val password: String,
    val confirmPassword: String,
)

@Serializable
data class UpdateTechnicianRequest(
    val name: String? = null,
    val email: String? = null,
    val password: String? = null,
    val confirmPassword: String? = null,
)

@Serializable
data class EntityMemberDto(
    val id: Int,
    val name: String,
    val email: String,
    val role: String,
    val entityId: Int,
)

@Serializable
data class TechnicianAssignedIncidentDto(
    val id: Int,
    val title: String,
    val state: StateDto,
    val freguesiaName: String,
    val concelhoName: String,
    val dateIso8601: String,
)

@Serializable
data class TechnicianResponseDto(
    val id: Int,
    val incidentId: Int,
    val incidentTitle: String,
    val description: String,
    val dateIso8601: String,
    val photos: List<String>,
)

@Serializable
data class EntityTechnicianDetailDto(
    val id: Int,
    val name: String,
    val email: String,
    val inField: Boolean,
    val assignedCount: Int,
    val openCount: Int,
    val assignedIncidents: List<TechnicianAssignedIncidentDto>,
    val responses: List<TechnicianResponseDto>,
)
