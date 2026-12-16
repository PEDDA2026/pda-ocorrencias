package ocorrencias.grupo2.pda.estga.rules

import ocorrencias.grupo2.pda.estga.api.StateDto
import ocorrencias.grupo2.pda.estga.incidents.IncidentStates
import ocorrencias.grupo2.pda.estga.incidents.State
import ocorrencias.grupo2.pda.estga.users.Role
import ocorrencias.grupo2.pda.estga.users.UserRoles
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StateMachineTest {

    @Test
    fun `entity manager can transition from any state to any other state`() {
        IncidentStates.ALL.forEach { from ->
            val expectedTargets = IncidentStates.ALL - from
            val allowed = StateMachine.allowedTransitions(from, UserRoles.ENTITY_MANAGER)

            assertEquals(expectedTargets, allowed.map { it.to }.toSet())
            expectedTargets.forEach { to ->
                val transition = StateMachine.findTransition(from, to, UserRoles.ENTITY_MANAGER)
                assertNotNull(transition, "Expected entity manager transition $from -> $to")
                val expectedRequirement = if (to == IncidentStates.ASSIGNED_TECHNICIAN) {
                    TransitionRequirement.SELECT_TECHNICIAN
                } else {
                    TransitionRequirement.NONE
                }
                assertEquals(expectedRequirement, transition.requirement)
                assertTrue(StateMachine.isValid(from, to, UserRoles.ENTITY_MANAGER))
            }
        }
    }

    @Test
    fun `technician can move forward from assigned technician to in analysis or closed`() {
        val allowed = StateMachine.allowedTransitions(
            state = IncidentStates.ASSIGNED_TECHNICIAN,
            role = UserRoles.TECHNICIAN,
        )

        assertEquals(
            listOf(IncidentStates.IN_ANALYSIS, IncidentStates.CLOSED),
            allowed.map { it.to },
        )
        assertTrue(allowed.all { it.requirement == TransitionRequirement.NONE })
        assertTrue(
            StateMachine.isValid(
                IncidentStates.ASSIGNED_TECHNICIAN,
                IncidentStates.IN_ANALYSIS,
                UserRoles.TECHNICIAN,
            )
        )
        assertTrue(
            StateMachine.isValid(
                IncidentStates.ASSIGNED_TECHNICIAN,
                IncidentStates.CLOSED,
                UserRoles.TECHNICIAN,
            )
        )
    }

    @Test
    fun `technician can move from in analysis to assigned technician or closed`() {
        val allowed = StateMachine.allowedTransitions(
            state = IncidentStates.IN_ANALYSIS,
            role = UserRoles.TECHNICIAN,
        )

        assertEquals(
            listOf(IncidentStates.ASSIGNED_TECHNICIAN, IncidentStates.CLOSED),
            allowed.map { it.to },
        )
        assertTrue(allowed.all { it.requirement == TransitionRequirement.NONE })
        assertTrue(
            StateMachine.isValid(
                IncidentStates.IN_ANALYSIS,
                IncidentStates.ASSIGNED_TECHNICIAN,
                UserRoles.TECHNICIAN,
            )
        )
        assertTrue(
            StateMachine.isValid(
                IncidentStates.IN_ANALYSIS,
                IncidentStates.CLOSED,
                UserRoles.TECHNICIAN,
            )
        )
    }

    @Test
    fun `technician can reopen closed incident back to in analysis only`() {
        val allowed = StateMachine.allowedTransitions(
            state = IncidentStates.CLOSED,
            role = UserRoles.TECHNICIAN,
        )

        assertEquals(listOf(IncidentStates.IN_ANALYSIS), allowed.map { it.to })
        assertEquals(TransitionRequirement.NONE, allowed.single().requirement)
        assertTrue(
            StateMachine.isValid(
                IncidentStates.CLOSED,
                IncidentStates.IN_ANALYSIS,
                UserRoles.TECHNICIAN,
            )
        )
    }

    @Test
    fun `technician cannot transition from or to reported or skip closed to assigned technician`() {
        // Technician cannot act on unassigned reported incidents.
        assertTrue(
            StateMachine.allowedTransitions(IncidentStates.REPORTED, UserRoles.TECHNICIAN).isEmpty()
        )
        IncidentStates.ALL.forEach { target ->
            assertFalse(StateMachine.isValid(IncidentStates.REPORTED, target, UserRoles.TECHNICIAN))
        }

        // Technician cannot undo assignment back to REPORTED from any state.
        IncidentStates.ALL.forEach { source ->
            assertFalse(StateMachine.isValid(source, IncidentStates.REPORTED, UserRoles.TECHNICIAN))
        }

        // From CLOSED, technician only goes back to IN_ANALYSIS, not directly to ASSIGNED_TECHNICIAN.
        assertFalse(
            StateMachine.isValid(
                IncidentStates.CLOSED,
                IncidentStates.ASSIGNED_TECHNICIAN,
                UserRoles.TECHNICIAN,
            )
        )
    }

    @Test
    fun `citizen and platform manager cannot perform any state transition`() {
        val restrictedRoles = listOf(UserRoles.CITIZEN, UserRoles.PLATFORM_MANAGER)

        restrictedRoles.forEach { role ->
            IncidentStates.ALL.forEach { from ->
                assertTrue(StateMachine.allowedTransitions(from, role).isEmpty())
                IncidentStates.ALL.forEach { to ->
                    assertFalse(StateMachine.isValid(from, to, role))
                }
            }
        }
    }

    @Test
    fun `self transitions and unknown states or roles are rejected`() {
        UserRoles.ALL.forEach { role ->
            IncidentStates.ALL.forEach { state ->
                assertFalse(StateMachine.isValid(state, state, role))
            }
        }

        assertTrue(StateMachine.allowedTransitions("DESCONHECIDO", UserRoles.ENTITY_MANAGER).isEmpty())
        assertTrue(StateMachine.allowedTransitions(IncidentStates.REPORTED, "DESCONHECIDO").isEmpty())
        assertNull(StateMachine.findTransition("", IncidentStates.CLOSED, UserRoles.ENTITY_MANAGER))
        assertFalse(StateMachine.isValid("TECNICO_ATRIBUIDO", IncidentStates.IN_ANALYSIS, UserRoles.TECHNICIAN))
    }

    @Test
    fun `lookup normalizes surrounding whitespace and letter case`() {
        assertTrue(
            StateMachine.isValid(
                from = "  reportada ",
                to = "técnico atribuído",
                role = " gestor_entidade ",
            )
        )
        assertEquals(
            listOf(IncidentStates.IN_ANALYSIS),
            StateMachine.allowedTransitions(" fechada ", "tecnico").map { it.to },
        )
    }

    @Test
    fun `domain model overloads match database state and role entities`() {
        val reported = State(1, IncidentStates.REPORTED, "#E08A00", "#FEF3C7")
        val assigned = State(2, IncidentStates.ASSIGNED_TECHNICIAN, "#6B3FD4", "#EDE9FE")
        val inAnalysisDto = StateDto(3, IncidentStates.IN_ANALYSIS, "#1976C9", "#DBEAFE")
        val closedDto = StateDto(4, IncidentStates.CLOSED, "#6B6B6B", "#E5E7EB")
        val entityManager = Role(2, UserRoles.ENTITY_MANAGER)
        val technician = Role(3, UserRoles.TECHNICIAN)

        assertTrue(StateMachine.isValid(reported, assigned, entityManager))
        assertEquals(
            setOf(
                IncidentStates.ASSIGNED_TECHNICIAN,
                IncidentStates.IN_ANALYSIS,
                IncidentStates.CLOSED,
            ),
            StateMachine.allowedTransitions(reported, entityManager).map { it.to }.toSet(),
        )
        assertTrue(StateMachine.isValid(inAnalysisDto, closedDto, technician))
        assertTrue(StateMachine.isValid(closedDto, inAnalysisDto, technician))
        assertEquals(
            listOf(IncidentStates.IN_ANALYSIS),
            StateMachine.allowedTransitions(closedDto, technician).map { it.to },
        )
    }

    @Test
    fun `editable and closed state constants match rules`() {
        assertEquals(setOf(IncidentStates.REPORTED), StateMachine.EDITABLE_STATES)
        assertEquals(setOf(IncidentStates.CLOSED), StateMachine.CLOSED_STATES)

        assertTrue(StateMachine.isEditable(IncidentStates.REPORTED))
        assertFalse(StateMachine.isEditable(IncidentStates.ASSIGNED_TECHNICIAN))
        assertFalse(StateMachine.isEditable(IncidentStates.IN_ANALYSIS))
        assertFalse(StateMachine.isEditable(IncidentStates.CLOSED))

        assertTrue(StateMachine.isClosed(IncidentStates.CLOSED))
        assertFalse(StateMachine.isClosed(IncidentStates.REPORTED))
        assertFalse(StateMachine.isClosed(IncidentStates.ASSIGNED_TECHNICIAN))
        assertFalse(StateMachine.isClosed(IncidentStates.IN_ANALYSIS))
    }
}
