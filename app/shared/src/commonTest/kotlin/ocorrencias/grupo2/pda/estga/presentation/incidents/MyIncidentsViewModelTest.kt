package ocorrencias.grupo2.pda.estga.presentation.incidents

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.api.StateDto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class MyIncidentsViewModelTest {

    private data class PageRequest(
        val page: Int,
        val pageSize: Int,
    )

    private fun sampleDto(
        id: Int,
        title: String = "Ocorrência #$id",
    ) = IncidentSummaryDto(
        id = id,
        title = title,
        category = "🕳️ Buraco na via pública",
        state = StateDto(1, "REPORTADA", "#E08A00", "#FEF3C7"),
        freguesiaName = "Glória e Vera Cruz",
        concelhoName = "Aveiro",
        distanceMeters = 0,
        validationsCount = 1,
        interactionsCount = 2,
        dateIso8601 = "2026-12-16T12:00:00.000000Z",
        isHidden = false,
        photos = emptyList(),
        x = -8.6594,
        y = 40.6332,
    )

    @Test
    fun `initial load populates first page with hasMore`() = runTest {
        val calls = mutableListOf<PageRequest>()
        val vm = MyIncidentsViewModel(
            listMyIncidents = { page, pageSize ->
                calls += PageRequest(page, pageSize)
                AppResult.Success(
                    Page(
                        items = listOf(sampleDto(1), sampleDto(2)),
                        total = 4,
                        page = page,
                        pageSize = pageSize,
                        hasMore = true,
                    ),
                )
            },
            pageSize = 2,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            val state = vm.uiState.value
            assertFalse(state.isLoading)
            assertFalse(state.isLoadingMore)
            assertTrue(state.hasMore)
            assertNull(state.errorMessage)
            assertEquals(listOf(1, 2), state.incidents.map { it.id })
            assertEquals(listOf(PageRequest(1, 2)), calls)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `loadMore appends page 2, deduplicates overlapping IDs, and stops when hasMore is false`() = runTest {
        val calls = mutableListOf<PageRequest>()
        val vm = MyIncidentsViewModel(
            listMyIncidents = { page, pageSize ->
                calls += PageRequest(page, pageSize)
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
            assertNull(vm.uiState.value.errorMessage)
            assertEquals(listOf(PageRequest(1, 2), PageRequest(2, 2)), calls)

            vm.loadMore()
            runCurrent()
            assertEquals(2, calls.size)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `empty list settles without error and hasMore false`() = runTest {
        val vm = MyIncidentsViewModel(
            listMyIncidents = { page, pageSize ->
                AppResult.Success(Page(emptyList(), 0, page, pageSize, hasMore = false))
            },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            val state = vm.uiState.value
            assertTrue(state.incidents.isEmpty())
            assertFalse(state.isLoading)
            assertFalse(state.hasMore)
            assertNull(state.errorMessage)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `network, rejected, and server errors surface errorMessage and recover on reload`() = runTest {
        var nextResult: AppResult<Page<IncidentSummaryDto>> = AppResult.NoConnection()
        val vm = MyIncidentsViewModel(
            listMyIncidents = { _, _ -> nextResult },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals(MyIncidentsViewModel.NO_CONNECTION_MESSAGE, vm.uiState.value.errorMessage)
            assertFalse(vm.uiState.value.isLoading)

            nextResult = AppResult.Rejected("Sessão expirada.", statusCode = 401)
            vm.reload()
            runCurrent()
            assertEquals("Sessão expirada.", vm.uiState.value.errorMessage)
            assertFalse(vm.uiState.value.isLoading)

            nextResult = AppResult.ServerFailure("Erro interno do servidor.", statusCode = 500)
            vm.reload()
            runCurrent()
            assertEquals("Erro interno do servidor.", vm.uiState.value.errorMessage)
            assertFalse(vm.uiState.value.isLoading)

            nextResult = AppResult.Success(Page(listOf(sampleDto(7)), 1, 1, 20, hasMore = false))
            vm.reload()
            runCurrent()
            assertNull(vm.uiState.value.errorMessage)
            assertFalse(vm.uiState.value.isLoading)
            assertEquals(listOf(7), vm.uiState.value.incidents.map { it.id })
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `error on loadMore keeps page 1 items and surfaces errorMessage`() = runTest {
        var failSecondPage = true
        val vm = MyIncidentsViewModel(
            listMyIncidents = { page, pageSize ->
                when (page) {
                    1 -> AppResult.Success(Page(listOf(sampleDto(1), sampleDto(2)), 4, 1, pageSize, hasMore = true))
                    2 -> if (failSecondPage) {
                        AppResult.NoConnection()
                    } else {
                        AppResult.Success(Page(listOf(sampleDto(3)), 3, 2, pageSize, hasMore = false))
                    }
                    else -> error("Unexpected page $page")
                }
            },
            pageSize = 2,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals(listOf(1, 2), vm.uiState.value.incidents.map { it.id })

            vm.loadMore()
            runCurrent()

            val afterError = vm.uiState.value
            assertEquals(listOf(1, 2), afterError.incidents.map { it.id })
            assertEquals(MyIncidentsViewModel.NO_CONNECTION_MESSAGE, afterError.errorMessage)
            assertFalse(afterError.isLoadingMore)
            assertTrue(afterError.hasMore)

            failSecondPage = false
            vm.loadMore()
            runCurrent()

            val recovered = vm.uiState.value
            assertEquals(listOf(1, 2, 3), recovered.incidents.map { it.id })
            assertNull(recovered.errorMessage)
            assertFalse(recovered.hasMore)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `stale in-flight loadMore is discarded when reload runs before it finishes`() = runTest {
        val page2Gate = CompletableDeferred<Unit>()
        var page1Version = 1
        val vm = MyIncidentsViewModel(
            listMyIncidents = { page, pageSize ->
                when (page) {
                    1 -> {
                        val version = page1Version
                        AppResult.Success(
                            Page(
                                items = listOf(sampleDto(version * 10 + 1, "P1-v$version")),
                                total = 2,
                                page = 1,
                                pageSize = pageSize,
                                hasMore = version == 1,
                            ),
                        )
                    }

                    2 -> {
                        page2Gate.await()
                        AppResult.Success(
                            Page(
                                items = listOf(sampleDto(999, "Stale")),
                                total = 2,
                                page = 2,
                                pageSize = pageSize,
                                hasMore = false,
                            ),
                        )
                    }

                    else -> error("Unexpected page $page")
                }
            },
            pageSize = 1,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals(listOf(11), vm.uiState.value.incidents.map { it.id })

            vm.loadMore()
            runCurrent()
            assertTrue(vm.uiState.value.isLoadingMore)

            page1Version = 2
            vm.reload()
            runCurrent()
            assertEquals(listOf(21), vm.uiState.value.incidents.map { it.id })
            assertFalse(vm.uiState.value.isLoadingMore)

            page2Gate.complete(Unit)
            runCurrent()
            assertEquals(listOf(21), vm.uiState.value.incidents.map { it.id })
            assertFalse(vm.uiState.value.hasMore)
        } finally {
            vm.limpar()
        }
    }
}
