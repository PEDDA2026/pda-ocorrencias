package ocorrencias.grupo2.pda.estga.components

import android.Manifest
import ocorrencias.grupo2.pda.estga.geo.LocationResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LocationPermissionsTest {

    private class InMemoryHistory(
        override var deniedAny: Boolean = false,
        override var deniedPrecise: Boolean = false,
    ) : LocationPermissionHistory

    @Test
    fun `precise permission satisfies both precise and approximate actions`() {
        assertEquals(
            LocationPermissionOutcome.Granted,
            resolveLocationPermissionOutcome(
                hasPrecise = true,
                hasApproximate = true,
                requirePrecise = true,
                hadRationaleBefore = false,
                shouldShowPreciseRationale = false,
                shouldShowApproximateRationale = false,
            ),
        )
        assertEquals(
            LocationPermissionOutcome.Granted,
            resolveLocationPermissionOutcome(
                hasPrecise = true,
                hasApproximate = true,
                requirePrecise = false,
                hadRationaleBefore = false,
                shouldShowPreciseRationale = false,
                shouldShowApproximateRationale = false,
            ),
        )
    }

    @Test
    fun `approximate only allows near-me and map but blocks report and validate`() {
        assertEquals(
            LocationPermissionOutcome.Granted,
            resolveLocationPermissionOutcome(
                hasPrecise = false,
                hasApproximate = true,
                requirePrecise = false,
                hadRationaleBefore = false,
                shouldShowPreciseRationale = true,
                shouldShowApproximateRationale = false,
            ),
        )

        // First time selecting approximate: not permanent even if rationaleAfter is false.
        assertEquals(
            LocationPermissionOutcome.PreciseRequired(permanentlyDenied = false),
            resolveLocationPermissionOutcome(
                hasPrecise = false,
                hasApproximate = true,
                requirePrecise = true,
                hadRationaleBefore = false,
                shouldShowPreciseRationale = false,
                shouldShowApproximateRationale = false,
                wasPreviouslyDeniedPrecise = false,
            ),
        )

        // After a previous denial or rationaleBefore=true -> rationaleAfter=false: permanent.
        assertEquals(
            LocationPermissionOutcome.PreciseRequired(permanentlyDenied = true),
            resolveLocationPermissionOutcome(
                hasPrecise = false,
                hasApproximate = true,
                requirePrecise = true,
                hadRationaleBefore = true,
                shouldShowPreciseRationale = false,
                shouldShowApproximateRationale = false,
            ),
        )
    }

    @Test
    fun `first-time dialog dismissal does not falsely report permanent denial (P5)`() {
        val history = InMemoryHistory()
        var settingsDialog: String? = null
        var deniedMessage: String? = null
        val coordinator = LocationPermissionCoordinator(
            saveAction = { it },
            restoreAction = { it },
            hasAnyPermission = { false },
            hasPrecisePermission = { false },
            shouldShowRationale = { false },
            history = history,
            launchSystemRequest = {},
            onActionGranted = {},
            onDeniedMessage = { deniedMessage = it },
            onShowSettingsDialog = { settingsDialog = it },
        )

        coordinator.run(action = "report", requirePrecise = true)
        coordinator.onPermissionResult(emptyMap())

        assertEquals(LocationResult.PERMISSION_DENIED_MESSAGE, deniedMessage)
        assertNull(settingsDialog)
        assertFalse(history.deniedAny)
        assertFalse(history.deniedPrecise)
    }

    @Test
    fun `denying twice transitions from rationale to permanent denial with settings dialog`() {
        val history = InMemoryHistory()
        var rationale = false
        var settingsDialog: String? = null
        var launchCount = 0
        val coordinator = LocationPermissionCoordinator(
            saveAction = { it },
            restoreAction = { it },
            hasAnyPermission = { false },
            hasPrecisePermission = { false },
            shouldShowRationale = { rationale },
            history = history,
            launchSystemRequest = { launchCount++ },
            onActionGranted = {},
            onDeniedMessage = {},
            onShowSettingsDialog = { settingsDialog = it },
        )

        // 1st attempt: user taps Deny -> Android sets rationale=true
        coordinator.run(action = "report", requirePrecise = true)
        assertEquals(1, launchCount)
        rationale = true
        coordinator.onPermissionResult(emptyMap())
        assertNull(settingsDialog)
        assertTrue(history.deniedAny)
        assertTrue(history.deniedPrecise)

        // 2nd attempt: rationale dialog shown -> user confirms -> user picks Don't ask again (rationale=false)
        coordinator.run(action = "report", requirePrecise = true)
        assertEquals(1, launchCount)
        assertTrue(coordinator.pending?.awaitingRationaleConfirmation == true)
        coordinator.confirmRationale()
        assertEquals(2, launchCount)
        rationale = false
        coordinator.onPermissionResult(emptyMap())
        assertNotNull(settingsDialog)
    }

    @Test
    fun `pending action survives activity rotation while system dialog or rationale is open (P2)`() {
        var savedState: ArrayList<String>? = null
        val history = InMemoryHistory()
        var grantedAction: FeedLocationAction? = null
        var launches = 0

        val beforeRotation = LocationPermissionCoordinator(
            saveAction = FeedLocationAction::encode,
            restoreAction = FeedLocationAction::decode,
            hasAnyPermission = { false },
            hasPrecisePermission = { false },
            shouldShowRationale = { false },
            history = history,
            launchSystemRequest = { launches++ },
            onActionGranted = { grantedAction = it },
            onDeniedMessage = {},
            onShowSettingsDialog = {},
            onPendingChanged = { savedState = it?.toStringList() },
        )

        beforeRotation.run(action = FeedLocationAction.SelectRadius(5_000), requirePrecise = false)
        assertEquals(1, launches)
        assertNotNull(savedState)

        // Simulate Activity recreation after rotation: new coordinator initialized from savedState.
        var hasPermissionAfterGrant = true
        val afterRotation = LocationPermissionCoordinator(
            saveAction = FeedLocationAction::encode,
            restoreAction = FeedLocationAction::decode,
            hasAnyPermission = { hasPermissionAfterGrant },
            hasPrecisePermission = { hasPermissionAfterGrant },
            shouldShowRationale = { false },
            history = history,
            launchSystemRequest = { launches++ },
            onActionGranted = { grantedAction = it },
            onDeniedMessage = {},
            onShowSettingsDialog = {},
            initialPending = SavedPendingLocationRequest.fromStringList(savedState),
            onPendingChanged = { savedState = it?.toStringList() },
        )

        afterRotation.onPermissionResult(
            mapOf(
                Manifest.permission.ACCESS_FINE_LOCATION to true,
                Manifest.permission.ACCESS_COARSE_LOCATION to true,
            ),
        )

        assertEquals(FeedLocationAction.SelectRadius(5_000), grantedAction)
        assertNull(savedState)
    }

    @Test
    fun `pending action survives rotation while rationale dialog is open (P2)`() {
        var savedState: ArrayList<String>? = null
        val history = InMemoryHistory(deniedAny = true, deniedPrecise = true)
        var granted: String? = null
        var launches = 0

        val beforeRotation = LocationPermissionCoordinator(
            saveAction = { it },
            restoreAction = { it },
            hasAnyPermission = { false },
            hasPrecisePermission = { false },
            shouldShowRationale = { true },
            history = history,
            launchSystemRequest = { launches++ },
            onActionGranted = { granted = it },
            onDeniedMessage = {},
            onShowSettingsDialog = {},
            onPendingChanged = { savedState = it?.toStringList() },
        )

        beforeRotation.run(action = "report", requirePrecise = true)
        assertEquals(0, launches)
        assertTrue(beforeRotation.pending?.awaitingRationaleConfirmation == true)

        // Rotate while rationale dialog is visible.
        var grantedNow = false
        val afterRotation = LocationPermissionCoordinator(
            saveAction = { it },
            restoreAction = { it },
            hasAnyPermission = { grantedNow },
            hasPrecisePermission = { grantedNow },
            shouldShowRationale = { true },
            history = history,
            launchSystemRequest = { launches++ },
            onActionGranted = { granted = it },
            onDeniedMessage = {},
            onShowSettingsDialog = {},
            initialPending = SavedPendingLocationRequest.fromStringList(savedState),
            onPendingChanged = { savedState = it?.toStringList() },
        )

        assertTrue(afterRotation.pending?.awaitingRationaleConfirmation == true)
        afterRotation.confirmRationale()
        assertEquals(1, launches)
        grantedNow = true
        afterRotation.onPermissionResult(
            mapOf(
                Manifest.permission.ACCESS_FINE_LOCATION to true,
                Manifest.permission.ACCESS_COARSE_LOCATION to true,
            ),
        )
        assertEquals("report", granted)
    }

    @Test
    fun `fast double tap ignores second request and keeps pending action intact (P3)`() {
        val history = InMemoryHistory()
        var grantedNow = false
        var launches = 0
        var settingsDialog: String? = null
        var deniedMessage: String? = null
        val executed = mutableListOf<String>()

        val coordinator = LocationPermissionCoordinator(
            saveAction = { it },
            restoreAction = { it },
            hasAnyPermission = { grantedNow },
            hasPrecisePermission = { grantedNow },
            shouldShowRationale = { false },
            history = history,
            launchSystemRequest = { launches++ },
            onActionGranted = { executed += it },
            onDeniedMessage = { deniedMessage = it },
            onShowSettingsDialog = { settingsDialog = it },
        )

        // Two rapid taps before the system dialog returns.
        coordinator.run(action = "report", requirePrecise = true)
        coordinator.run(action = "report", requirePrecise = true)

        assertEquals(1, launches)
        assertNull(settingsDialog)
        assertNull(deniedMessage)
        assertNotNull(coordinator.pending)

        // User accepts on the single system dialog -> action continues normally.
        grantedNow = true
        coordinator.onPermissionResult(
            mapOf(
                Manifest.permission.ACCESS_FINE_LOCATION to true,
                Manifest.permission.ACCESS_COARSE_LOCATION to true,
            ),
        )

        assertEquals(listOf("report"), executed)
        assertNull(settingsDialog)
        assertNull(deniedMessage)
    }

    @Test
    fun `approximate permission executes near-me immediately but requests upgrade for precise action`() {
        val history = InMemoryHistory()
        var launches = 0
        val executed = mutableListOf<String>()

        val coordinator = LocationPermissionCoordinator(
            saveAction = { it },
            restoreAction = { it },
            hasAnyPermission = { true },
            hasPrecisePermission = { false },
            shouldShowRationale = { false },
            history = history,
            launchSystemRequest = { launches++ },
            onActionGranted = { executed += it },
            onDeniedMessage = {},
            onShowSettingsDialog = {},
        )

        coordinator.run(action = "near_me", requirePrecise = false)
        assertEquals(listOf("near_me"), executed)
        assertEquals(0, launches)

        coordinator.run(action = "report", requirePrecise = true)
        assertEquals(listOf("near_me"), executed)
        assertEquals(1, launches)
    }
}
