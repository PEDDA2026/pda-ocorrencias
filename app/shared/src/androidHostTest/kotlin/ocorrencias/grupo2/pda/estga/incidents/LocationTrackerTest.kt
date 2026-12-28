package ocorrencias.grupo2.pda.estga.incidents

import android.location.LocationManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import ocorrencias.grupo2.pda.estga.geo.Coordinate
import ocorrencias.grupo2.pda.estga.geo.LocationResult
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class LocationTrackerTest {

    private class FakeBackend(
        var anyPermission: Boolean = true,
        var precisePermission: Boolean = true,
        var locationEnabled: Boolean = true,
        var providers: Set<String> = setOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER),
        var cachedFixes: Map<String, LocationFix?> = emptyMap(),
        var liveFixes: Map<String, LocationFix?> = emptyMap(),
    ) : LocationBackend {
        val requestedProviders = mutableListOf<String>()

        override fun hasAnyPermission(): Boolean = anyPermission
        override fun hasPrecisePermission(): Boolean = precisePermission
        override fun isLocationEnabled(): Boolean = locationEnabled
        override fun enabledProviders(): Set<String> = providers
        override fun lastKnownCandidateProviders(): List<String> = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
        )
        override fun lastKnownFix(provider: String): LocationFix? = cachedFixes[provider]
        override suspend fun requestSingleFix(provider: String, timeoutMs: Long): LocationFix? {
            requestedProviders += provider
            return liveFixes[provider]
        }
    }

    private fun TestScope.tracker(backend: FakeBackend, now: Long = 1_000_000L) = LocationTracker(
        backend = backend,
        nowMillis = { now },
        dispatcher = UnconfinedTestDispatcher(testScheduler),
    )

    @Test
    fun `currentLocation falls back to network provider when GPS returns no fix`() = runTest {
        val networkFix = LocationFix(latitude = 40.6305, longitude = -8.6575, accuracyMeters = 25f, timeMillis = 1_000_000L)
        val backend = FakeBackend(
            liveFixes = mapOf(
                LocationManager.GPS_PROVIDER to null,
                LocationManager.NETWORK_PROVIDER to networkFix,
            ),
        )

        val result = tracker(backend).currentLocation(requirePrecise = true)

        assertEquals(
            LocationResult.Success(Coordinate(lat = 40.6305, lon = -8.6575), accuracyMeters = 25f),
            result,
        )
        assertEquals(
            listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER),
            backend.requestedProviders,
        )
    }

    @Test
    fun `currentLocation returns distinct failures for permission, precise requirement, disabled, and no signal`() = runTest {
        val noPerm = FakeBackend(anyPermission = false, precisePermission = false)
        assertEquals(LocationResult.PermissionDenied, tracker(noPerm).currentLocation(requirePrecise = true))

        val approximateOnly = FakeBackend(anyPermission = true, precisePermission = false)
        assertEquals(LocationResult.PrecisePermissionRequired, tracker(approximateOnly).currentLocation(requirePrecise = true))

        val disabled = FakeBackend(locationEnabled = false)
        assertEquals(LocationResult.LocationDisabled, tracker(disabled).currentLocation(requirePrecise = true))

        val noSignal = FakeBackend(liveFixes = emptyMap())
        assertEquals(LocationResult.NoSignal, tracker(noSignal).currentLocation(requirePrecise = true))
    }

    @Test
    fun `lastKnownLocation returns fresh cached fix without requesting live providers`() = runTest {
        val now = 1_000_000L
        val freshFix = LocationFix(latitude = 40.5744, longitude = -8.4437, accuracyMeters = 15f, timeMillis = now - 60_000L)
        val backend = FakeBackend(
            cachedFixes = mapOf(LocationManager.GPS_PROVIDER to freshFix),
        )

        val result = tracker(backend, now = now).lastKnownLocation()

        assertEquals(
            LocationResult.Success(Coordinate(lat = 40.5744, lon = -8.4437), accuracyMeters = 15f),
            result,
        )
        assertEquals(emptyList(), backend.requestedProviders)
    }

    @Test
    fun `lastKnownLocation falls back to NETWORK_PROVIDER without GPS when cache is empty`() = runTest {
        val now = 1_000_000L
        val networkFix = LocationFix(latitude = 40.6305, longitude = -8.6575, accuracyMeters = 40f, timeMillis = now)
        val backend = FakeBackend(
            cachedFixes = emptyMap(),
            liveFixes = mapOf(LocationManager.NETWORK_PROVIDER to networkFix),
        )

        val result = tracker(backend, now = now).lastKnownLocation()

        assertEquals(
            LocationResult.Success(Coordinate(lat = 40.6305, lon = -8.6575), accuracyMeters = 40f),
            result,
        )
        assertEquals(listOf(LocationManager.NETWORK_PROVIDER), backend.requestedProviders)
    }

    @Test
    fun `lastKnownLocation ignores stale cached fix older than maxAge and queries NETWORK_PROVIDER only`() = runTest {
        val now = 10_000_000L
        val staleFix = LocationFix(
            latitude = 38.7223,
            longitude = -9.1393,
            accuracyMeters = 10f,
            timeMillis = now - LocationTracker.LAST_KNOWN_MAX_AGE_MS - 1_000L,
        )
        val freshNetworkFix = LocationFix(
            latitude = 40.6305,
            longitude = -8.6575,
            accuracyMeters = 50f,
            timeMillis = now,
        )
        val backend = FakeBackend(
            cachedFixes = mapOf(LocationManager.GPS_PROVIDER to staleFix),
            liveFixes = mapOf(LocationManager.NETWORK_PROVIDER to freshNetworkFix),
        )

        val result = tracker(backend, now = now).lastKnownLocation()

        assertEquals(
            LocationResult.Success(Coordinate(lat = 40.6305, lon = -8.6575), accuracyMeters = 50f),
            result,
        )
        assertEquals(listOf(LocationManager.NETWORK_PROVIDER), backend.requestedProviders)
    }

    @Test
    fun `lastKnownLocation returns NoSignal when cache is empty and network provider gives no fix`() = runTest {
        val backend = FakeBackend(
            cachedFixes = emptyMap(),
            liveFixes = mapOf(LocationManager.NETWORK_PROVIDER to null),
        )

        assertEquals(LocationResult.NoSignal, tracker(backend).lastKnownLocation())
        assertEquals(listOf(LocationManager.NETWORK_PROVIDER), backend.requestedProviders)
    }
}
