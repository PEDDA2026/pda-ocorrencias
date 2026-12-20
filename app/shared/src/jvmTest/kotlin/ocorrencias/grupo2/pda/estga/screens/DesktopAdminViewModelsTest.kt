package ocorrencias.grupo2.pda.estga.screens

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import ocorrencias.grupo2.pda.estga.admin.AdminCategoriesRightPanelState
import ocorrencias.grupo2.pda.estga.admin.AdminEntitiesRightPanelState
import ocorrencias.grupo2.pda.estga.admin.AdminTeamRightPanelState
import ocorrencias.grupo2.pda.estga.admin.AdminUsersRightPanelState
import ocorrencias.grupo2.pda.estga.admin.DesktopAdminCategoriesViewModel
import ocorrencias.grupo2.pda.estga.admin.DesktopAdminEntitiesViewModel
import ocorrencias.grupo2.pda.estga.admin.DesktopAdminPlatformManagersViewModel
import ocorrencias.grupo2.pda.estga.admin.DesktopAdminTeamViewModel
import ocorrencias.grupo2.pda.estga.admin.DesktopAdminUsersViewModel
import ocorrencias.grupo2.pda.estga.api.AlertAreaRequest
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.AuthUserResponse
import ocorrencias.grupo2.pda.estga.api.CategoryDto
import ocorrencias.grupo2.pda.estga.api.CreateAccountRequest
import ocorrencias.grupo2.pda.estga.api.CreateTeamMemberRequest
import ocorrencias.grupo2.pda.estga.api.EntityAreaDto
import ocorrencias.grupo2.pda.estga.api.EntityAreaRequest
import ocorrencias.grupo2.pda.estga.api.EntityMemberDto
import ocorrencias.grupo2.pda.estga.api.EntityTeamMemberDto
import ocorrencias.grupo2.pda.estga.api.GeoItemDto
import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.api.ManagedEntityDto
import ocorrencias.grupo2.pda.estga.api.ManagedEntitySummaryDto
import ocorrencias.grupo2.pda.estga.api.ManagedUserDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.api.PlatformManagerDto
import ocorrencias.grupo2.pda.estga.api.SaveCategoryRequest
import ocorrencias.grupo2.pda.estga.api.SaveEntityRequest
import ocorrencias.grupo2.pda.estga.api.StateDto
import ocorrencias.grupo2.pda.estga.api.UpdateCitizenRequest
import ocorrencias.grupo2.pda.estga.api.UpdateTeamMemberRequest
import ocorrencias.grupo2.pda.estga.users.UserRoles
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DesktopAdminViewModelsTest {

    private fun <T> pageOf(items: List<T>) = Page(
        items = items,
        total = items.size.toLong(),
        page = 1,
        pageSize = 50,
        hasMore = false,
    )

    @Test
    fun `users view model lists creates edits blocks and loads user incidents`() = runTest {
        val citizen = ManagedUserDto(
            id = 2,
            name = "Ana Cidadã",
            email = "ana@pda.pt",
            role = UserRoles.CITIZEN,
            isBlocked = false,
            incidentsCount = 1,
            removedIncidentsCount = 0,
        )
        val platformManager = ManagedUserDto(
            id = 1,
            name = "Gestor",
            email = "gestor@pda.pt",
            role = UserRoles.PLATFORM_MANAGER,
            isBlocked = false,
            incidentsCount = 0,
            removedIncidentsCount = 0,
        )
        val createdRequests = mutableListOf<CreateAccountRequest>()
        val updatedRequests = mutableListOf<Pair<Int, UpdateCitizenRequest>>()
        val blockedCalls = mutableListOf<Pair<Int, Boolean>>()

        val vm = DesktopAdminUsersViewModel(
            listUsers = { AppResult.Success(pageOf(listOf(citizen, platformManager))) },
            listUserIncidents = {
                AppResult.Success(
                    pageOf(
                        listOf(
                            IncidentSummaryDto(
                                id = 50,
                                title = "Passeio partido",
                                category = "Via pública",
                                state = StateDto(1, "REPORTADA", "#E08A00", "#FEF3C7"),
                                freguesiaName = "Glória",
                                concelhoName = "Aveiro",
                                distanceMeters = 0,
                                validationsCount = 1,
                                interactionsCount = 0,
                                dateIso8601 = "2026-04-01T10:00:00Z",
                                isHidden = false,
                                photos = emptyList(),
                            ),
                        ),
                    ),
                )
            },
            createCitizen = { req ->
                createdRequests += req
                AppResult.Success(AuthUserResponse(3, req.name, req.email, UserRoles.CITIZEN))
            },
            updateCitizen = { id, req ->
                updatedRequests += id to req
                AppResult.Success(AuthUserResponse(id, req.name, req.email, UserRoles.CITIZEN))
            },
            setUserBlocked = { id, blocked ->
                blockedCalls += id to blocked
                AppResult.Success(Unit)
            },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals(2, vm.uiState.value.users.size)

            // Validation rejects mismatched passwords
            vm.onFormNameChanged("Bruno")
            vm.onFormEmailChanged("bruno@pda.pt")
            vm.onFormPasswordChanged("secret123")
            vm.onFormConfirmPasswordChanged("other123")
            vm.submitCreateCitizen()
            assertEquals("As passwords não coincidem.", vm.uiState.value.errorMessage)
            assertTrue(createdRequests.isEmpty())

            // Valid create
            vm.onFormConfirmPasswordChanged("secret123")
            vm.submitCreateCitizen()
            runCurrent()
            assertEquals(1, createdRequests.size)
            assertEquals("Conta de cidadão criada com sucesso.", vm.uiState.value.actionMessage)

            // Edit citizen without changing password
            vm.onUserSelected(citizen)
            vm.onFormNameChanged("Ana Silva")
            vm.submitEditCitizen()
            runCurrent()
            assertEquals(1, updatedRequests.size)
            assertEquals(2, updatedRequests.first().first)
            assertNull(updatedRequests.first().second.password)

            // Block citizen, but platform manager block is ignored
            vm.onToggleBlockUser(platformManager)
            vm.onToggleBlockUser(citizen)
            runCurrent()
            assertEquals(listOf(2 to true), blockedCalls)

            // Show user's incidents
            vm.onShowUserIncidents(citizen)
            runCurrent()
            val panel = assertIs<AdminUsersRightPanelState.Incidents>(vm.uiState.value.rightPanelState)
            assertEquals(1, panel.incidents.size)
            assertEquals(50, panel.incidents.first().id)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `categories view model validates radius and creates or updates category`() = runTest {
        val initial = listOf(CategoryDto(1, "Buraco", 500))
        val created = mutableListOf<SaveCategoryRequest>()
        val updated = mutableListOf<Pair<Int, SaveCategoryRequest>>()

        val vm = DesktopAdminCategoriesViewModel(
            listCategories = { AppResult.Success(initial) },
            createCategory = { req ->
                created += req
                AppResult.Success(CategoryDto(2, req.name, req.radiusMeters))
            },
            updateCategory = { id, req ->
                updated += id to req
                AppResult.Success(CategoryDto(id, req.name, req.radiusMeters))
            },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals(1, vm.uiState.value.categories.size)

            vm.onFormNameChanged("Iluminação")
            vm.onFormRadiusMetersChanged("50")
            vm.saveCategory()
            assertNotNull(vm.uiState.value.errorMessage)
            assertTrue(created.isEmpty())

            vm.onFormRadiusMetersChanged("1500")
            vm.saveCategory()
            runCurrent()
            assertEquals(listOf(SaveCategoryRequest("Iluminação", 1500)), created)

            vm.onCategorySelected(initial.first())
            assertIs<AdminCategoriesRightPanelState.Edit>(vm.uiState.value.rightPanelState)
            vm.onFormNameChanged("Buraco na Via")
            vm.onFormRadiusMetersChanged("800")
            vm.saveCategory()
            runCurrent()
            assertEquals(listOf(1 to SaveCategoryRequest("Buraco na Via", 800)), updated)
            assertEquals("1.5 km", DesktopAdminCategoriesViewModel.formatRadius(1500))
            assertEquals("500 m", DesktopAdminCategoriesViewModel.formatRadius(500))
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `entities view model loads cascades geo creates edits and blocks entity`() = runTest {
        val summary = ManagedEntitySummaryDto(10, "CM Aveiro", isBlocked = false)
        val detail = ManagedEntityDto(
            id = 10,
            name = "CM Aveiro",
            isBlocked = false,
            categories = listOf(CategoryDto(1, "Buraco", 500)),
            areas = listOf(
                EntityAreaDto("010515", "Glória e Vera Cruz", "0105", "Aveiro", "01", "Aveiro"),
            ),
        )
        val savedRequests = mutableListOf<SaveEntityRequest>()
        val updatedRequests = mutableListOf<Pair<Int, SaveEntityRequest>>()
        val blockedCalls = mutableListOf<Pair<Int, Boolean>>()

        val vm = DesktopAdminEntitiesViewModel(
            listEntities = { AppResult.Success(pageOf(listOf(summary))) },
            getEntity = { AppResult.Success(detail) },
            createEntity = { req ->
                savedRequests += req
                AppResult.Success(detail.copy(id = 11, name = req.name))
            },
            updateEntity = { id, req ->
                updatedRequests += id to req
                AppResult.Success(detail.copy(name = req.name))
            },
            setEntityBlocked = { id, blocked ->
                blockedCalls += id to blocked
                AppResult.Success(Unit)
            },
            listCategories = { AppResult.Success(listOf(CategoryDto(1, "Buraco", 500), CategoryDto(2, "Lixo", 300))) },
            listDistritos = { AppResult.Success(listOf(GeoItemDto("01", "Aveiro"))) },
            listConcelhos = { AppResult.Success(listOf(GeoItemDto("0105", "Aveiro"))) },
            listFreguesias = { AppResult.Success(listOf(GeoItemDto("010515", "Glória e Vera Cruz"))) },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals(1, vm.uiState.value.entities.size)
            assertEquals(2, vm.uiState.value.availableCategories.size)
            assertEquals(1, vm.uiState.value.distritos.size)

            // Cascade geo selection & add concelho area
            vm.selectDistrito(GeoItemDto("01", "Aveiro"))
            runCurrent()
            assertEquals(1, vm.uiState.value.concelhos.size)

            vm.selectConcelho(GeoItemDto("0105", "Aveiro"))
            runCurrent()
            assertEquals(1, vm.uiState.value.freguesias.size)

            vm.addSelectedArea()
            vm.onFormNameChanged("Águas de Aveiro")
            vm.toggleCategory(2)
            vm.saveEntity()
            runCurrent()

            assertEquals(1, savedRequests.size)
            assertEquals(listOf(2), savedRequests.first().categoryIds)
            assertEquals(
                listOf(EntityAreaRequest(AlertAreaRequest.TYPE_CONCELHO, "0105")),
                savedRequests.first().areas,
            )

            // Select existing entity & update
            vm.onEntitySelected(summary)
            runCurrent()
            assertIs<AdminEntitiesRightPanelState.Edit>(vm.uiState.value.rightPanelState)
            assertEquals("CM Aveiro", vm.uiState.value.formName)
            vm.onFormNameChanged("Câmara Municipal de Aveiro")
            vm.saveEntity()
            runCurrent()
            assertEquals(1, updatedRequests.size)
            assertEquals(10, updatedRequests.first().first)

            // Toggle block
            vm.onToggleBlockEntity(summary)
            runCurrent()
            assertEquals(listOf(10 to true), blockedCalls)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `team view model switches role tabs creates edits and blocks members`() = runTest {
        val manager = EntityTeamMemberDto(20, "Gestor Entidade", "ent@pda.pt", UserRoles.ENTITY_MANAGER, false)
        val tech = EntityTeamMemberDto(21, "Técnico Campo", "tec@pda.pt", UserRoles.TECHNICIAN, false)
        val queriedRoles = mutableListOf<String?>()
        val created = mutableListOf<CreateTeamMemberRequest>()
        val updated = mutableListOf<Pair<Int, UpdateTeamMemberRequest>>()
        val blocked = mutableListOf<Pair<Int, Boolean>>()

        val vm = DesktopAdminTeamViewModel(
            entityId = 10,
            entityName = "CM Aveiro",
            listTeam = { _, role, _ ->
                queriedRoles += role
                val items = if (role == UserRoles.TECHNICIAN) listOf(tech) else listOf(manager)
                AppResult.Success(pageOf(items))
            },
            createMember = { entityId, req ->
                created += req
                AppResult.Success(EntityMemberDto(22, req.name, req.email, req.role, entityId))
            },
            updateMember = { entityId, memberId, req ->
                updated += memberId to req
                AppResult.Success(EntityMemberDto(memberId, req.name ?: "", req.email ?: "", req.role, entityId))
            },
            setUserBlocked = { id, isBlocked ->
                blocked += id to isBlocked
                AppResult.Success(Unit)
            },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals(listOf<String?>(UserRoles.ENTITY_MANAGER), queriedRoles)
            assertEquals(listOf(manager), vm.uiState.value.members)

            vm.onTabSelected(1)
            runCurrent()
            assertEquals(UserRoles.TECHNICIAN, queriedRoles.last())
            assertEquals(listOf(tech), vm.uiState.value.members)

            // Create technician
            vm.onFormNameChanged("Novo Técnico")
            vm.onFormEmailChanged("novo@pda.pt")
            vm.onFormPasswordChanged("pda12345")
            vm.onFormConfirmPasswordChanged("pda12345")
            vm.saveMember()
            runCurrent()
            assertEquals(1, created.size)
            assertEquals(UserRoles.TECHNICIAN, created.first().role)

            // Edit technician
            vm.onMemberSelected(tech)
            assertIs<AdminTeamRightPanelState.Edit>(vm.uiState.value.rightPanelState)
            vm.onFormNameChanged("Técnico Atualizado")
            vm.saveMember()
            runCurrent()
            assertEquals(1, updated.size)
            assertEquals(21, updated.first().first)
            assertNull(updated.first().second.password)

            // Block technician
            vm.onToggleBlockMember(tech)
            runCurrent()
            assertEquals(listOf(21 to true), blocked)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `platform managers view model lists and creates platform managers`() = runTest {
        val existing = listOf(PlatformManagerDto(1, "Gestor Principal", "gestor@pda.pt"))
        val created = mutableListOf<CreateAccountRequest>()

        val vm = DesktopAdminPlatformManagersViewModel(
            listPlatformManagers = { AppResult.Success(pageOf(existing)) },
            createPlatformManager = { req ->
                created += req
                AppResult.Success(PlatformManagerDto(2, req.name, req.email))
            },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals(existing, vm.uiState.value.managers)

            vm.onFormNameChanged("Novo Gestor")
            vm.onFormEmailChanged("gestor2@pda.pt")
            vm.onFormPasswordChanged("pda12345")
            vm.onFormConfirmPasswordChanged("pda12345")
            vm.createManager()
            runCurrent()

            assertEquals(1, created.size)
            assertEquals("Gestor da plataforma criado com sucesso.", vm.uiState.value.actionMessage)
            assertEquals("", vm.uiState.value.formName)
        } finally {
            vm.limpar()
        }
    }
}
