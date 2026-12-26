package ocorrencias.grupo2.pda.estga.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LocationPermissionsTest {

    @Test
    fun `precise permission satisfies both precise and approximate actions`() {
        assertEquals(
            LocationPermissionOutcome.Granted,
            resolveLocationPermissionOutcome(
                hasPrecise = true,
                hasApproximate = true,
                requirePrecise = true,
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
                shouldShowPreciseRationale = true,
                shouldShowApproximateRationale = false,
            ),
        )

        assertEquals(
            LocationPermissionOutcome.PreciseRequired(permanentlyDenied = false),
            resolveLocationPermissionOutcome(
                hasPrecise = false,
                hasApproximate = true,
                requirePrecise = true,
                shouldShowPreciseRationale = true,
                shouldShowApproximateRationale = false,
            ),
        )

        assertEquals(
            LocationPermissionOutcome.PreciseRequired(permanentlyDenied = true),
            resolveLocationPermissionOutcome(
                hasPrecise = false,
                hasApproximate = true,
                requirePrecise = true,
                shouldShowPreciseRationale = false,
                shouldShowApproximateRationale = false,
            ),
        )
    }

    @Test
    fun `denying all permissions distinguishes temporary vs permanent refusal`() {
        assertEquals(
            LocationPermissionOutcome.Denied(permanentlyDenied = false),
            resolveLocationPermissionOutcome(
                hasPrecise = false,
                hasApproximate = false,
                requirePrecise = false,
                shouldShowPreciseRationale = false,
                shouldShowApproximateRationale = true,
            ),
        )

        assertEquals(
            LocationPermissionOutcome.Denied(permanentlyDenied = true),
            resolveLocationPermissionOutcome(
                hasPrecise = false,
                hasApproximate = false,
                requirePrecise = false,
                shouldShowPreciseRationale = false,
                shouldShowApproximateRationale = false,
            ),
        )

        assertEquals(
            LocationPermissionOutcome.Denied(permanentlyDenied = true),
            resolveLocationPermissionOutcome(
                hasPrecise = false,
                hasApproximate = false,
                requirePrecise = true,
                shouldShowPreciseRationale = false,
                shouldShowApproximateRationale = true,
            ),
        )
    }

    @Test
    fun `requester runs immediately when required level is granted and asks otherwise`() {
        var executed = false
        var requested: PendingLocationRequest? = null
        val approximateOnlyRequester = LocationPermissionRequester(
            hasAnyPermission = { true },
            hasPrecisePermission = { false },
            requestFor = { requested = it },
        )

        approximateOnlyRequester.run(requirePrecise = false) { executed = true }
        assertTrue(executed)
        assertEquals(null, requested)

        executed = false
        approximateOnlyRequester.run(requirePrecise = true) { executed = true }
        assertFalse(executed)
        assertEquals(true, requested?.requirePrecise)
    }
}
