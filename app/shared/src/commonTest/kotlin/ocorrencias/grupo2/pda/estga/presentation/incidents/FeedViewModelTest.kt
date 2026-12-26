package ocorrencias.grupo2.pda.estga.presentation.incidents

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.CategoryDto
import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.api.StateDto
import ocorrencias.grupo2.pda.estga.geo.Coordinate
import ocorrencias.grupo2.pda.estga.geo.LocationResult
import ocorrencias.grupo2.pda.estga.geo.distanceMeters
import ocorrencias.grupo2.pda.estga.incidents.IncidentFilter
import ocorrencias.grupo2.pda.estga.incidents.IncidentSortOrder
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class FeedViewModelTest {

    private data class RequestCall(
        val filter: IncidentFilter,
        val page: Int,
        val pageSize: Int,
    )

    private fun sampleDto(
        id: Int,
        title: String = "Ocorrência #$id",
        distanceMeters: Int = 0,
        x: Double = -8.6594,
        y: Double = 40.6332,
    ) = IncidentSummaryDto(
        id = id,
        title = title,
        category = "🕳️ Buraco na via pública",
        state = StateDto(1, "REPORTADA", "#E08A00", "#FEF3C7"),
        freguesiaName = "Glória e Vera Cruz",
        concelhoName = "Aveiro",
        distanceMeters = distanceMeters,
        validationsCount = 1,
        interactionsCount = 2,
        dateIso8601 = "2026-12-16T12:00:00.000000Z",
        isHidden = false,
        photos = emptyList(),
        x = x,
        y = y,
    )

    @Test
    fun `initial load populates first page and clears error`() = runTest {
        val calls = mutableListOf<RequestCall>()
        val vm = FeedViewModel(
            listIncidents = { filter, page, pageSize ->
                calls += RequestCall(filter, page, pageSize)
                AppResult.Success(
                    Page(
                        items = listOf(sampleDto(1), sampleDto(2)),
                        total = 4,
                        page = page,
                        pageSize = pageSize,
                        hasMore = true,
                    )
                )
            },
            pageSize = 2,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            val state = vm.uiState.value
            assertFalse(state.isLoading)
            assertNull(state.errorMessage)
            assertTrue(state.hasMore)
            assertEquals(listOf(1, 2), state.incidents.map { it.id })
            assertEquals(listOf(RequestCall(IncidentFilter(), 1, 2)), calls)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `changing filter reloads from page 1`() = runTest {
        val calls = mutableListOf<RequestCall>()
        val vm = FeedViewModel(
            listIncidents = { filter, page, pageSize ->
                calls += RequestCall(filter, page, pageSize)
                val items = when {
                    filter.categoryId == 5 -> listOf(sampleDto(100))
                    page == 1 -> listOf(sampleDto(1), sampleDto(2))
                    else -> listOf(sampleDto(3), sampleDto(4))
                }
                AppResult.Success(
                    Page(
                        items = items,
                        total = if (filter.categoryId == 5) 1 else 4,
                        page = page,
                        pageSize = pageSize,
                        hasMore = filter.categoryId != 5 && page == 1,
                    )
                )
            },
            pageSize = 2,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            vm.loadMore()
            runCurrent()
            assertEquals(listOf(1, 2, 3, 4), vm.uiState.value.incidents.map { it.id })

            val filtered = IncidentFilter(categoryId = 5, includeClosed = false)
            vm.updateFilter(filtered)
            runCurrent()

            val state = vm.uiState.value
            assertEquals(filtered, state.filter)
            assertEquals(listOf(100), state.incidents.map { it.id })
            assertFalse(state.hasMore)
            assertEquals(1, calls.last().page)
            assertEquals(filtered, calls.last().filter)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `search debounces and only sends one request after user stops typing`() = runTest {
        val calls = mutableListOf<RequestCall>()
        val vm = FeedViewModel(
            listIncidents = { filter, page, pageSize ->
                calls += RequestCall(filter, page, pageSize)
                val items = if (filter.text == "buraco") listOf(sampleDto(10, "Buraco")) else listOf(sampleDto(1))
                AppResult.Success(Page(items, items.size.toLong(), page, pageSize, hasMore = false))
            },
            searchDebounceMs = 300L,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals(1, calls.size)

            vm.search("b")
            advanceTimeBy(100L)
            vm.search("bu")
            advanceTimeBy(100L)
            vm.search("buraco")
            advanceTimeBy(299L)
            runCurrent()

            // Ainda dentro da janela de debounce: nenhum novo pedido enviado.
            assertEquals(1, calls.size)
            assertEquals("buraco", vm.uiState.value.searchQuery)

            advanceTimeBy(1L)
            runCurrent()

            assertEquals(2, calls.size)
            assertEquals("buraco", calls.last().filter.text)
            assertEquals(1, calls.last().page)
            assertEquals(listOf(10), vm.uiState.value.incidents.map { it.id })
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `loadMore appends subsequent pages and stops when hasMore is false`() = runTest {
        val calls = mutableListOf<RequestCall>()
        val vm = FeedViewModel(
            listIncidents = { filter, page, pageSize ->
                calls += RequestCall(filter, page, pageSize)
                when (page) {
                    1 -> AppResult.Success(Page(listOf(sampleDto(1), sampleDto(2)), 3, 1, pageSize, hasMore = true))
                    2 -> AppResult.Success(Page(listOf(sampleDto(2), sampleDto(3)), 3, 2, pageSize, hasMore = false))
                    else -> error("Unexpected page $page")
                }
            },
            pageSize = 2,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals(listOf(1, 2), vm.uiState.value.incidents.map { it.id })
            assertTrue(vm.uiState.value.hasMore)

            vm.loadMore()
            runCurrent()

            assertEquals(listOf(1, 2, 3), vm.uiState.value.incidents.map { it.id })
            assertFalse(vm.uiState.value.hasMore)
            assertFalse(vm.uiState.value.isLoadingMore)
            assertEquals(2, calls.size)

            // Chamada extra quando hasMore = false não dispara novo pedido.
            vm.loadMore()
            runCurrent()
            assertEquals(2, calls.size)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `periodic refresh re-fetches all loaded pages and preserves pagination position`() = runTest {
        var revision = 1
        val calls = mutableListOf<RequestCall>()
        val vm = FeedViewModel(
            listIncidents = { filter, page, pageSize ->
                calls += RequestCall(filter, page, pageSize)
                val items = when (page) {
                    1 -> listOf(sampleDto(1, "P1-v$revision"), sampleDto(2, "P2-v$revision"))
                    2 -> listOf(sampleDto(3, "P3-v$revision"), sampleDto(4, "P4-v$revision"))
                    else -> emptyList()
                }
                AppResult.Success(
                    Page(
                        items = items,
                        total = 6,
                        page = page,
                        pageSize = pageSize,
                        hasMore = page < 3,
                    )
                )
            },
            pageSize = 2,
            refreshIntervalMs = 30_000L,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            vm.loadMore()
            runCurrent()
            assertEquals(listOf("P1-v1", "P2-v1", "P3-v1", "P4-v1"), vm.uiState.value.incidents.map { it.title })

            calls.clear()
            revision = 2
            advanceTimeBy(30_000L)
            runCurrent()

            assertEquals(listOf(1, 2), calls.map { it.page })
            assertEquals(listOf("P1-v2", "P2-v2", "P3-v2", "P4-v2"), vm.uiState.value.incidents.map { it.title })
            assertTrue(vm.uiState.value.hasMore)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `stale periodic refresh is discarded if filter changes mid-refresh`() = runTest {
        val refreshGate = CompletableDeferred<Unit>()
        var refreshStarted = false
        val vm = FeedViewModel(
            listIncidents = { filter, page, pageSize ->
                if (filter.categoryId == null && refreshStarted) {
                    refreshGate.await()
                    AppResult.Success(Page(listOf(sampleDto(999, "Antigo")), 1, page, pageSize, hasMore = false))
                } else if (filter.categoryId == 7) {
                    AppResult.Success(Page(listOf(sampleDto(70, "Filtrado")), 1, page, pageSize, hasMore = false))
                } else {
                    refreshStarted = true
                    AppResult.Success(Page(listOf(sampleDto(1, "Inicial")), 1, page, pageSize, hasMore = false))
                }
            },
            refreshIntervalMs = 30_000L,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals(listOf(1), vm.uiState.value.incidents.map { it.id })

            // Dispara refresh periódico que fica suspenso no refreshGate.
            advanceTimeBy(30_000L)
            runCurrent()

            // Utilizador altera filtro a meio do refresh.
            vm.updateFilter(IncidentFilter(categoryId = 7))
            runCurrent()
            assertEquals(listOf(70), vm.uiState.value.incidents.map { it.id })

            // Liberta a resposta antiga do refresh — deve ser ignorada.
            refreshGate.complete(Unit)
            runCurrent()
            assertEquals(listOf(70), vm.uiState.value.incidents.map { it.id })
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `nearMe without location shows error and does not apply filter`() = runTest {
        val calls = mutableListOf<RequestCall>()
        val vm = FeedViewModel(
            listIncidents = { filter, page, pageSize ->
                calls += RequestCall(filter, page, pageSize)
                AppResult.Success(Page(listOf(sampleDto(1)), 1, page, pageSize, hasMore = false))
            },
            lastKnownLocation = { LocationResult.NoSignal },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals(1, calls.size)

            vm.updateFilter(IncidentFilter(nearMe = true, radiusMeters = 1000))
            runCurrent()

            val state = vm.uiState.value
            assertEquals(LocationResult.NO_SIGNAL_MESSAGE, state.errorMessage)
            assertFalse(state.filter.nearMe)
            assertNull(state.filter.lat)
            assertNull(state.filter.lon)
            assertEquals(1, calls.size)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `nearMe with location attaches coordinates and distance ordering`() = runTest {
        val calls = mutableListOf<RequestCall>()
        val vm = FeedViewModel(
            listIncidents = { filter, page, pageSize ->
                calls += RequestCall(filter, page, pageSize)
                AppResult.Success(Page(listOf(sampleDto(1, distanceMeters = 350)), 1, page, pageSize, hasMore = false))
            },
            lastKnownLocation = { LocationResult.Success(Coordinate(lat = 40.6305, lon = -8.6575)) },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            vm.updateFilter(IncidentFilter(nearMe = true, radiusMeters = 1500))
            runCurrent()

            val applied = vm.uiState.value.filter
            assertTrue(applied.nearMe)
            assertEquals(40.6305, applied.lat)
            assertEquals(-8.6575, applied.lon)
            assertEquals(1500, applied.radiusMeters)
            assertEquals(IncidentSortOrder.DISTANCE, applied.order)
            assertEquals(applied, calls.last().filter)

            // Desativar nearMe limpa coordenadas e regressa a ordem RECENT.
            vm.updateFilter(applied.copy(nearMe = false, radiusMeters = null))
            runCurrent()
            val cleared = vm.uiState.value.filter
            assertFalse(cleared.nearMe)
            assertNull(cleared.lat)
            assertNull(cleared.lon)
            assertEquals(IncidentSortOrder.RECENT, cleared.order)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `network and server errors surface as error messages and recover on reload`() = runTest {
        var nextResult: AppResult<Page<IncidentSummaryDto>> = AppResult.NoConnection()
        val vm = FeedViewModel(
            listIncidents = { _, _, _ -> nextResult },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals(FeedViewModel.NO_CONNECTION_MESSAGE, vm.uiState.value.errorMessage)
            assertFalse(vm.uiState.value.isLoading)

            nextResult = AppResult.ServerFailure("Erro interno do servidor.")
            vm.reload()
            runCurrent()
            assertEquals("Erro interno do servidor.", vm.uiState.value.errorMessage)

            nextResult = AppResult.Success(Page(listOf(sampleDto(5)), 1, 1, 20, hasMore = false))
            vm.reload()
            runCurrent()
            assertNull(vm.uiState.value.errorMessage)
            assertEquals(listOf(5), vm.uiState.value.incidents.map { it.id })
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `toggleMode switches between LIST and MAP and pendingCount mirrors offline queue`() = runTest {
        val pending = MutableStateFlow(2)
        val vm = FeedViewModel(
            listIncidents = { _, page, pageSize ->
                AppResult.Success(Page(emptyList(), 0, page, pageSize, hasMore = false))
            },
            pendingCount = pending,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals(FeedMode.LIST, vm.uiState.value.mode)
            assertEquals(2, vm.uiState.value.pendingCount)

            vm.toggleMode()
            assertEquals(FeedMode.MAP, vm.uiState.value.mode)

            vm.toggleMode()
            assertEquals(FeedMode.LIST, vm.uiState.value.mode)

            pending.value = 0
            runCurrent()
            assertEquals(0, vm.uiState.value.pendingCount)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `initial load populates categories into FeedState`() = runTest {
        val expectedCategories = listOf(
            CategoryDto(id = 1, name = "🕳️ Buraco na via pública", radiusMeters = 500),
            CategoryDto(id = 2, name = "💡 Iluminação pública", radiusMeters = 300),
        )
        val vm = FeedViewModel(
            listIncidents = { _, page, pageSize ->
                AppResult.Success(Page(listOf(sampleDto(1)), 1, page, pageSize, hasMore = false))
            },
            listCategories = { AppResult.Success(expectedCategories) },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals(expectedCategories, vm.uiState.value.categories)
            assertEquals(listOf(1), vm.uiState.value.incidents.map { it.id })
            assertNull(vm.uiState.value.errorMessage)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `category fetch failure keeps empty categories without blocking incidents`() = runTest {
        val vm = FeedViewModel(
            listIncidents = { _, page, pageSize ->
                AppResult.Success(Page(listOf(sampleDto(1), sampleDto(2)), 2, page, pageSize, hasMore = false))
            },
            listCategories = { AppResult.NoConnection() },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals(emptyList(), vm.uiState.value.categories)
            assertEquals(listOf(1, 2), vm.uiState.value.incidents.map { it.id })
            assertNull(vm.uiState.value.errorMessage)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `selectCategory sets and clears categoryId filter`() = runTest {
        val calls = mutableListOf<RequestCall>()
        val vm = FeedViewModel(
            listIncidents = { filter, page, pageSize ->
                calls += RequestCall(filter, page, pageSize)
                AppResult.Success(Page(listOf(sampleDto(1)), 1, page, pageSize, hasMore = false))
            },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            vm.selectCategory(4)
            runCurrent()
            assertEquals(4, vm.uiState.value.filter.categoryId)
            assertEquals(4, calls.last().filter.categoryId)

            vm.selectCategory(null)
            runCurrent()
            assertNull(vm.uiState.value.filter.categoryId)
            assertNull(calls.last().filter.categoryId)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `selectRadiusMeters re-reads location when enabling filter, reuses coordinates on radius change, and clears keeping nearMe`() = runTest {
        val calls = mutableListOf<RequestCall>()
        var locationCalls = 0
        val vm = FeedViewModel(
            listIncidents = { filter, page, pageSize ->
                calls += RequestCall(filter, page, pageSize)
                AppResult.Success(Page(listOf(sampleDto(1)), 1, page, pageSize, hasMore = false))
            },
            lastKnownLocation = {
                locationCalls++
                LocationResult.Success(Coordinate(lat = 40.6305, lon = -8.6575))
            },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals(1, locationCalls)

            vm.selectRadiusMeters(5_000)
            runCurrent()

            val firstRadius = vm.uiState.value.filter
            assertTrue(firstRadius.nearMe)
            assertEquals(5_000, firstRadius.radiusMeters)
            assertEquals(40.6305, firstRadius.lat)
            assertEquals(-8.6575, firstRadius.lon)
            assertEquals(IncidentSortOrder.DISTANCE, firstRadius.order)
            assertEquals(2, locationCalls)

            vm.selectRadiusMeters(10_000)
            runCurrent()

            val updatedRadius = vm.uiState.value.filter
            assertTrue(updatedRadius.nearMe)
            assertEquals(10_000, updatedRadius.radiusMeters)
            assertEquals(40.6305, updatedRadius.lat)
            assertEquals(-8.6575, updatedRadius.lon)
            assertEquals(IncidentSortOrder.DISTANCE, updatedRadius.order)
            assertEquals(2, locationCalls)

            vm.selectRadiusMeters(null)
            runCurrent()

            val clearedRadius = vm.uiState.value.filter
            assertTrue(clearedRadius.nearMe)
            assertNull(clearedRadius.radiusMeters)
            assertEquals(40.6305, clearedRadius.lat)
            assertEquals(-8.6575, clearedRadius.lon)
            assertEquals(IncidentSortOrder.DISTANCE, clearedRadius.order)
            assertEquals(2, locationCalls)
            assertEquals(clearedRadius, calls.last().filter)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `selectRadiusMeters shows location unavailable error when location is null`() = runTest {
        val calls = mutableListOf<RequestCall>()
        val vm = FeedViewModel(
            listIncidents = { filter, page, pageSize ->
                calls += RequestCall(filter, page, pageSize)
                AppResult.Success(Page(listOf(sampleDto(1)), 1, page, pageSize, hasMore = false))
            },
            lastKnownLocation = { LocationResult.NoSignal },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals(1, calls.size)

            vm.selectRadiusMeters(5_000)
            runCurrent()

            val state = vm.uiState.value
            assertEquals(LocationResult.NO_SIGNAL_MESSAGE, state.errorMessage)
            assertFalse(state.filter.nearMe)
            assertNull(state.filter.radiusMeters)
            assertNull(state.filter.lat)
            assertNull(state.filter.lon)
            assertEquals(1, calls.size)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `toggleNearMe enables and disables location filtering clearing radius and coordinates`() = runTest {
        val vm = FeedViewModel(
            listIncidents = { _, page, pageSize ->
                AppResult.Success(Page(listOf(sampleDto(1)), 1, page, pageSize, hasMore = false))
            },
            lastKnownLocation = { LocationResult.Success(Coordinate(lat = 40.6305, lon = -8.6575)) },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            vm.toggleNearMe()
            runCurrent()
            assertTrue(vm.uiState.value.filter.nearMe)
            assertEquals(40.6305, vm.uiState.value.filter.lat)
            assertEquals(-8.6575, vm.uiState.value.filter.lon)
            assertEquals(IncidentSortOrder.DISTANCE, vm.uiState.value.filter.order)

            vm.selectRadiusMeters(25_000)
            runCurrent()
            assertEquals(25_000, vm.uiState.value.filter.radiusMeters)

            vm.toggleNearMe()
            runCurrent()
            val cleared = vm.uiState.value.filter
            assertFalse(cleared.nearMe)
            assertNull(cleared.lat)
            assertNull(cleared.lon)
            assertNull(cleared.radiusMeters)
            assertEquals(IncidentSortOrder.RECENT, cleared.order)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `toggleIncludeClosed switches includeClosed between false and true`() = runTest {
        val calls = mutableListOf<RequestCall>()
        val vm = FeedViewModel(
            listIncidents = { filter, page, pageSize ->
                calls += RequestCall(filter, page, pageSize)
                AppResult.Success(Page(listOf(sampleDto(1)), 1, page, pageSize, hasMore = false))
            },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertTrue(vm.uiState.value.filter.includeClosed)

            vm.toggleIncludeClosed()
            runCurrent()
            assertFalse(vm.uiState.value.filter.includeClosed)
            assertFalse(calls.last().filter.includeClosed)

            vm.toggleIncludeClosed()
            runCurrent()
            assertTrue(vm.uiState.value.filter.includeClosed)
            assertTrue(calls.last().filter.includeClosed)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `initial load with currentLocation computes Haversine distance even with nearMe false and dto distance 0`() = runTest {
        val userLocation = Coordinate(lat = 40.6305, lon = -8.6575)
        val expectedMeters = distanceMeters(userLocation, Coordinate(lat = 40.6332, lon = -8.6594)).roundToInt()
        val vm = FeedViewModel(
            listIncidents = { _, page, pageSize ->
                AppResult.Success(Page(listOf(sampleDto(1, distanceMeters = 0)), 1, page, pageSize, hasMore = false))
            },
            lastKnownLocation = { LocationResult.Success(userLocation) },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertFalse(vm.uiState.value.filter.nearMe)
            assertEquals(expectedMeters, vm.uiState.value.incidents.single().distanceMeters)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `initial load retroactively populates distanceMeters when currentLocation resolves after listIncidents`() = runTest {
        val userLocation = Coordinate(lat = 40.6305, lon = -8.6575)
        val expectedMeters = distanceMeters(userLocation, Coordinate(lat = 40.6332, lon = -8.6594)).roundToInt()
        val locationDeferred = CompletableDeferred<Coordinate?>()
        val calls = mutableListOf<RequestCall>()
        val vm = FeedViewModel(
            listIncidents = { filter, page, pageSize ->
                calls += RequestCall(filter, page, pageSize)
                AppResult.Success(Page(listOf(sampleDto(1, distanceMeters = 0)), 1, page, pageSize, hasMore = false))
            },
            lastKnownLocation = { locationDeferred.await()?.let { LocationResult.Success(it) } ?: LocationResult.NoSignal },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals(1, calls.size)
            assertNull(vm.uiState.value.incidents.single().distanceMeters)

            locationDeferred.complete(userLocation)
            runCurrent()

            assertEquals(1, calls.size)
            assertEquals(expectedMeters, vm.uiState.value.incidents.single().distanceMeters)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `initial load without currentLocation leaves distanceMeters null`() = runTest {
        val vm = FeedViewModel(
            listIncidents = { _, page, pageSize ->
                AppResult.Success(Page(listOf(sampleDto(1, distanceMeters = 0)), 1, page, pageSize, hasMore = false))
            },
            lastKnownLocation = { LocationResult.NoSignal },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertNull(vm.uiState.value.incidents.single().distanceMeters)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `disabling nearMe clears filter coordinates while keeping Haversine distanceMeters`() = runTest {
        val userLocation = Coordinate(lat = 40.6305, lon = -8.6575)
        val expectedMeters = distanceMeters(userLocation, Coordinate(lat = 40.6332, lon = -8.6594)).roundToInt()
        val vm = FeedViewModel(
            listIncidents = { _, page, pageSize ->
                AppResult.Success(Page(listOf(sampleDto(1, distanceMeters = 0)), 1, page, pageSize, hasMore = false))
            },
            lastKnownLocation = { LocationResult.Success(userLocation) },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            vm.toggleNearMe()
            runCurrent()
            assertTrue(vm.uiState.value.filter.nearMe)
            assertEquals(expectedMeters, vm.uiState.value.incidents.single().distanceMeters)

            vm.toggleNearMe()
            runCurrent()
            val state = vm.uiState.value
            assertFalse(state.filter.nearMe)
            assertNull(state.filter.lat)
            assertNull(state.filter.lon)
            assertEquals(expectedMeters, state.incidents.single().distanceMeters)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `updateUserLocation recalculates distanceMeters without calling listIncidents`() = runTest {
        val calls = mutableListOf<RequestCall>()
        val firstLocation = Coordinate(lat = 40.6305, lon = -8.6575)
        val secondLocation = Coordinate(lat = 40.6410, lon = -8.6536)
        val expectedFirst = distanceMeters(firstLocation, Coordinate(lat = 40.6332, lon = -8.6594)).roundToInt()
        val expectedSecond = distanceMeters(secondLocation, Coordinate(lat = 40.6332, lon = -8.6594)).roundToInt()
        val vm = FeedViewModel(
            listIncidents = { filter, page, pageSize ->
                calls += RequestCall(filter, page, pageSize)
                AppResult.Success(Page(listOf(sampleDto(1, distanceMeters = 0)), 1, page, pageSize, hasMore = false))
            },
            lastKnownLocation = { LocationResult.NoSignal },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals(1, calls.size)
            assertNull(vm.uiState.value.incidents.single().distanceMeters)

            vm.updateUserLocation(firstLocation)
            assertEquals(1, calls.size)
            assertEquals(expectedFirst, vm.uiState.value.incidents.single().distanceMeters)

            vm.updateUserLocation(secondLocation)
            assertEquals(1, calls.size)
            assertEquals(expectedSecond, vm.uiState.value.incidents.single().distanceMeters)
            assertNotEquals(expectedFirst, expectedSecond)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `loadMore applies cached userLocation to newly appended pages`() = runTest {
        val userLocation = Coordinate(lat = 40.6305, lon = -8.6575)
        val page1Dto = sampleDto(1, distanceMeters = 0, x = -8.6594, y = 40.6332)
        val page2Dto = sampleDto(2, distanceMeters = 0, x = -8.6500, y = 40.6400)
        val expected1 = distanceMeters(userLocation, Coordinate(lat = page1Dto.y, lon = page1Dto.x)).roundToInt()
        val expected2 = distanceMeters(userLocation, Coordinate(lat = page2Dto.y, lon = page2Dto.x)).roundToInt()
        val vm = FeedViewModel(
            listIncidents = { _, page, pageSize ->
                when (page) {
                    1 -> AppResult.Success(Page(listOf(page1Dto), 2, 1, pageSize, hasMore = true))
                    2 -> AppResult.Success(Page(listOf(page2Dto), 2, 2, pageSize, hasMore = false))
                    else -> error("Unexpected page $page")
                }
            },
            lastKnownLocation = { LocationResult.Success(userLocation) },
            pageSize = 1,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals(listOf(expected1), vm.uiState.value.incidents.map { it.distanceMeters })

            vm.loadMore()
            runCurrent()
            assertEquals(listOf(expected1, expected2), vm.uiState.value.incidents.map { it.distanceMeters })
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `refresh re-fetches all loaded pages keeping filter and position`() = runTest {
        var revision = 1
        val calls = mutableListOf<RequestCall>()
        val vm = FeedViewModel(
            listIncidents = { filter, page, pageSize ->
                calls += RequestCall(filter, page, pageSize)
                AppResult.Success(Page(listOf(sampleDto(page, "P$page-v$revision")), 3, page, pageSize, hasMore = page < 3))
            },
            pageSize = 1,
            refreshIntervalMs = 0L,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            val filter = IncidentFilter(categoryId = 3)
            vm.updateFilter(filter)
            runCurrent()
            vm.loadMore()
            runCurrent()

            calls.clear()
            revision = 2
            vm.refresh()
            runCurrent()

            assertEquals(listOf(RequestCall(filter, 1, 1), RequestCall(filter, 2, 1)), calls)
            assertEquals(listOf("P1-v2", "P2-v2"), vm.uiState.value.incidents.map { it.title })
            assertEquals(filter, vm.uiState.value.filter)
            assertTrue(vm.uiState.value.hasMore)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `refresh is not overwritten by a periodic refresh requested before it`() = runTest {
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        val vm = FeedViewModel(
            listIncidents = { _, page, pageSize ->
                val call = ++calls
                if (call == 2) gate.await()
                val title = when (call) {
                    1 -> "Inicial"
                    2 -> "Antigo"
                    else -> "Novo"
                }
                AppResult.Success(Page(listOf(sampleDto(1, title)), 1, page, pageSize, hasMore = false))
            },
            refreshIntervalMs = 30_000L,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            advanceTimeBy(30_000L)
            runCurrent()

            vm.refresh()
            runCurrent()
            assertEquals("Novo", vm.uiState.value.incidents.single().title)

            gate.complete(Unit)
            runCurrent()
            assertEquals("Novo", vm.uiState.value.incidents.single().title)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `refresh before any page is loaded requests the first page`() = runTest {
        var result: AppResult<Page<IncidentSummaryDto>> = AppResult.NoConnection()
        val vm = FeedViewModel(
            listIncidents = { _, _, _ -> result },
            refreshIntervalMs = 0L,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            result = AppResult.Success(Page(listOf(sampleDto(5)), 1, 1, 20, hasMore = false))
            vm.refresh()
            runCurrent()

            assertEquals(listOf(5), vm.uiState.value.incidents.map { it.id })
            assertNull(vm.uiState.value.errorMessage)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `refresh while the first page is loading discards the older result`() = runTest {
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        val vm = FeedViewModel(
            listIncidents = { _, page, pageSize ->
                val call = ++calls
                if (call == 1) gate.await()
                val title = if (call == 1) "Antigo" else "Novo"
                AppResult.Success(Page(listOf(sampleDto(1, title)), 1, page, pageSize, hasMore = false))
            },
            refreshIntervalMs = 0L,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            vm.refresh()
            runCurrent()
            gate.complete(Unit)
            runCurrent()

            assertEquals("Novo", vm.uiState.value.incidents.single().title)
            assertFalse(vm.uiState.value.isLoading)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `refresh during loadMore does not leave isLoadingMore stuck`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val vm = FeedViewModel(
            listIncidents = { _, page, pageSize ->
                if (page == 2) gate.await()
                AppResult.Success(Page(listOf(sampleDto(page)), 2, page, pageSize, hasMore = page < 2))
            },
            pageSize = 1,
            refreshIntervalMs = 0L,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            vm.loadMore()
            runCurrent()
            assertTrue(vm.uiState.value.isLoadingMore)

            vm.refresh()
            runCurrent()

            assertFalse(vm.uiState.value.isLoadingMore)
            assertEquals(listOf(1), vm.uiState.value.incidents.map { it.id })
            assertTrue(vm.uiState.value.hasMore)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `nearMe uses lastKnownLocation and exposes distinct error messages`() = runTest {
        val cases = listOf(
            LocationResult.PermissionDenied to LocationResult.PERMISSION_DENIED_MESSAGE,
            LocationResult.LocationDisabled to LocationResult.LOCATION_DISABLED_MESSAGE,
            LocationResult.NoSignal to LocationResult.NO_SIGNAL_MESSAGE,
        )

        for ((failure, expectedMessage) in cases) {
            val vm = FeedViewModel(
                listIncidents = { _, page, pageSize ->
                    AppResult.Success(Page(listOf(sampleDto(1)), 1, page, pageSize, hasMore = false))
                },
                lastKnownLocation = { failure },
                refreshIntervalMs = 0L,
                dispatcher = StandardTestDispatcher(testScheduler),
            )

            try {
                runCurrent()
                assertNull(vm.uiState.value.errorMessage)

                vm.toggleNearMe()
                runCurrent()

                assertFalse(vm.uiState.value.filter.nearMe)
                assertEquals(expectedMessage, vm.uiState.value.errorMessage)
            } finally {
                vm.limpar()
            }
        }
    }

    @Test
    fun `toggleNearMe re-reads lastKnownLocation when user moves and ignores stale cached fallback (P4)`() = runTest {
        val home = Coordinate(lat = 40.6305, lon = -8.6575)
        val newPlace = Coordinate(lat = 41.1579, lon = -8.6291)
        var currentNow = 1_000_000L
        var locationResult: LocationResult = LocationResult.Success(home)
        val calls = mutableListOf<RequestCall>()

        val vm = FeedViewModel(
            listIncidents = { filter, page, pageSize ->
                calls += RequestCall(filter, page, pageSize)
                AppResult.Success(Page(listOf(sampleDto(1)), 1, page, pageSize, hasMore = false))
            },
            lastKnownLocation = { locationResult },
            refreshIntervalMs = 0L,
            nowMillis = { currentNow },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()

            // Move to a new city hours later -> toggleNearMe must re-read and use newPlace, not home.
            currentNow += 60 * 60_000L
            locationResult = LocationResult.Success(newPlace)
            vm.toggleNearMe()
            runCurrent()

            assertTrue(vm.uiState.value.filter.nearMe)
            assertEquals(newPlace.lat, vm.uiState.value.filter.lat)
            assertEquals(newPlace.lon, vm.uiState.value.filter.lon)

            // Disable nearMe, move forward past fallback TTL, and simulate NoSignal -> must NOT reuse stale position.
            vm.toggleNearMe()
            runCurrent()
            currentNow += FeedViewModel.USER_LOCATION_FALLBACK_MAX_AGE_MS + 1_000L
            locationResult = LocationResult.NoSignal
            vm.toggleNearMe()
            runCurrent()

            assertFalse(vm.uiState.value.filter.nearMe)
            assertEquals(LocationResult.NO_SIGNAL_MESSAGE, vm.uiState.value.errorMessage)
        } finally {
            vm.limpar()
        }
    }
}
