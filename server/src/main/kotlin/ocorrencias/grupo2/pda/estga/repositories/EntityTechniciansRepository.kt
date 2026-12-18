package ocorrencias.grupo2.pda.estga.repositories

import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ocorrencias.grupo2.pda.estga.api.CreateTechnicianRequest
import ocorrencias.grupo2.pda.estga.api.EntityMemberDto
import ocorrencias.grupo2.pda.estga.api.EntityTechnicianDetailDto
import ocorrencias.grupo2.pda.estga.api.EntityTechniciansPageDto
import ocorrencias.grupo2.pda.estga.api.TechnicianAvailabilityFilter
import ocorrencias.grupo2.pda.estga.api.UpdateTechnicianRequest
import ocorrencias.grupo2.pda.estga.bd.SessaoBd
import ocorrencias.grupo2.pda.estga.bd.createMember
import ocorrencias.grupo2.pda.estga.bd.editMember
import ocorrencias.grupo2.pda.estga.bd.entityTechnicians
import ocorrencias.grupo2.pda.estga.bd.getTechnicianDetail
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.comum.PasswordHasher
import ocorrencias.grupo2.pda.estga.incidents.IncidentFilter
import ocorrencias.grupo2.pda.estga.users.UserRoles

private val MEMBER_EMAIL_REGEX =
    Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

private const val MEMBER_MIN_PASSWORD_LENGTH = 8
private const val MEMBER_MAX_PASSWORD_BYTES = 72
private const val MEMBER_MAX_NAME_LENGTH = 100
private const val MEMBER_MAX_EMAIL_LENGTH = 254

interface EntityTechniciansRepository {
    suspend fun listTechnicians(
        entityId: Int,
        text: String? = null,
        filter: TechnicianAvailabilityFilter = TechnicianAvailabilityFilter.ALL,
        page: Int = IncidentFilter.DEFAULT_PAGE,
        pageSize: Int = IncidentFilter.DEFAULT_PAGE_SIZE,
    ): EntityTechniciansPageDto

    suspend fun getTechnicianDetail(
        entityId: Int,
        technicianId: Int,
    ): EntityTechnicianDetailDto?

    suspend fun createTechnician(
        entityId: Int,
        name: String,
        email: String,
        passwordHash: String,
    ): EntityMemberDto

    suspend fun editTechnician(
        entityId: Int,
        technicianId: Int,
        name: String?,
        email: String?,
        passwordHash: String?,
    ): EntityMemberDto
}

class DatabaseEntityTechniciansRepository(
    private val bd: SessaoBd,
) : EntityTechniciansRepository {
    override suspend fun listTechnicians(
        entityId: Int,
        text: String?,
        filter: TechnicianAvailabilityFilter,
        page: Int,
        pageSize: Int,
    ): EntityTechniciansPageDto =
        bd.entityTechnicians(entityId, text, filter, page, pageSize)

    override suspend fun getTechnicianDetail(
        entityId: Int,
        technicianId: Int,
    ): EntityTechnicianDetailDto? =
        bd.getTechnicianDetail(entityId, technicianId)

    override suspend fun createTechnician(
        entityId: Int,
        name: String,
        email: String,
        passwordHash: String,
    ): EntityMemberDto =
        bd.createMember(entityId, UserRoles.TECHNICIAN, name, email, passwordHash)

    override suspend fun editTechnician(
        entityId: Int,
        technicianId: Int,
        name: String?,
        email: String?,
        passwordHash: String?,
    ): EntityMemberDto =
        bd.editMember(entityId, UserRoles.TECHNICIAN, technicianId, name, email, passwordHash)
}

class EntityTechniciansService(
    private val repository: EntityTechniciansRepository,
) {
    suspend fun listTechnicians(
        entityId: Int,
        text: String?,
        filter: TechnicianAvailabilityFilter,
        page: Int,
        pageSize: Int,
    ): EntityTechniciansPageDto =
        repository.listTechnicians(entityId, text, filter, page, pageSize)

    suspend fun getTechnicianDetail(
        entityId: Int,
        technicianId: Int,
    ): EntityTechnicianDetailDto =
        repository.getTechnicianDetail(entityId, technicianId)
            ?: throw ErroNegocio(HttpStatusCode.NotFound, "Técnico não encontrado nesta entidade.")

    suspend fun createTechnician(
        entityId: Int,
        request: CreateTechnicianRequest,
    ): EntityMemberDto {
        val name = validateName(request.name)
        val email = validateEmail(request.email)
        val passwordHash = validateAndHashPassword(request.password, request.confirmPassword)

        return repository.createTechnician(
            entityId = entityId,
            name = name,
            email = email,
            passwordHash = passwordHash,
        )
    }

    suspend fun editTechnician(
        entityId: Int,
        technicianId: Int,
        request: UpdateTechnicianRequest,
    ): EntityMemberDto {
        val hasName = request.name != null
        val hasEmail = request.email != null
        val hasPassword = request.password != null

        if (!hasName && !hasEmail && !hasPassword) {
            throw ErroNegocio(
                HttpStatusCode.BadRequest,
                "Indique pelo menos um campo para atualizar.",
            )
        }

        val name = request.name?.let(::validateName)
        val email = request.email?.let(::validateEmail)
        val passwordHash = request.password?.let { pwd ->
            val confirmation = request.confirmPassword ?: pwd
            validateAndHashPassword(pwd, confirmation)
        }

        return repository.editTechnician(
            entityId = entityId,
            technicianId = technicianId,
            name = name,
            email = email,
            passwordHash = passwordHash,
        )
    }

    private fun validateName(rawName: String): String {
        val normalized = rawName.trim()
        if (normalized.isEmpty()) {
            throw ErroNegocio(HttpStatusCode.BadRequest, "O nome é obrigatório.")
        }
        if (normalized.length > MEMBER_MAX_NAME_LENGTH) {
            throw ErroNegocio(
                HttpStatusCode.BadRequest,
                "O nome não pode exceder $MEMBER_MAX_NAME_LENGTH caracteres.",
            )
        }
        return normalized
    }

    private fun validateEmail(rawEmail: String): String {
        val normalized = rawEmail.trim().lowercase()
        if (
            normalized.isEmpty() ||
            normalized.length > MEMBER_MAX_EMAIL_LENGTH ||
            !MEMBER_EMAIL_REGEX.matches(normalized)
        ) {
            throw ErroNegocio(HttpStatusCode.BadRequest, "O endereço de email não é válido.")
        }
        return normalized
    }

    private suspend fun validateAndHashPassword(password: String, confirmPassword: String): String {
        if (password.length < MEMBER_MIN_PASSWORD_LENGTH) {
            throw ErroNegocio(
                HttpStatusCode.BadRequest,
                "A password deve ter pelo menos $MEMBER_MIN_PASSWORD_LENGTH caracteres.",
            )
        }
        if (password.encodeToByteArray().size > MEMBER_MAX_PASSWORD_BYTES) {
            throw ErroNegocio(
                HttpStatusCode.BadRequest,
                "A password não pode exceder $MEMBER_MAX_PASSWORD_BYTES bytes.",
            )
        }
        if (password != confirmPassword) {
            throw ErroNegocio(
                HttpStatusCode.BadRequest,
                "A confirmação da password não coincide.",
            )
        }
        return withContext(Dispatchers.Default) {
            PasswordHasher.hash(password)
        }
    }
}
