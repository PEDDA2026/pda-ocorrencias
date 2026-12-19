package ocorrencias.grupo2.pda.estga.rules

import ocorrencias.grupo2.pda.estga.api.StateDto
import ocorrencias.grupo2.pda.estga.incidents.IncidentStates
import ocorrencias.grupo2.pda.estga.incidents.State
import ocorrencias.grupo2.pda.estga.users.Role
import ocorrencias.grupo2.pda.estga.users.UserRoles
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StateMachineTest {

    @Test
    fun `only the three forward transitions are allowed and each belongs to one role`() {
        val expected = mapOf(
            Triple(IncidentStates.REPORTED, IncidentStates.ASSIGNED_TECHNICIAN, UserRoles.ENTITY_MANAGER) to
                TransitionRequirement.SELECT_TECHNICIAN,
            Triple(IncidentStates.ASSIGNED_TECHNICIAN, IncidentStates.IN_ANALYSIS, UserRoles.TECHNICIAN) to
                TransitionRequirement.NONE,
            Triple(IncidentStates.IN_ANALYSIS, IncidentStates.CLOSED, UserRoles.ENTITY_MANAGER) to
                TransitionRequirement.NONE,
        )

        for (role in UserRoles.ALL) {
            for (from in IncidentStates.ALL) {
                val targets = expected.keys.filter { it.first == from && it.third == role }.map { it.second }
                assertEquals(targets, StateMachine.allowedTransitions(from, role).map { it.to }, "$from as $role")

                for (to in IncidentStates.ALL) {
                    val requirement = expected[Triple(from, to, role)]
                    assertEquals(requirement, StateMachine.findTransition(from, to, role)?.requirement, "$from -> $to as $role")
                    assertEquals(requirement != null, StateMachine.isValid(from, to, role), "$from -> $to as $role")
                }
            }
        }
    }

    @Test
    fun `unknown states or roles are rejected`() {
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
            StateMachine.allowedTransitions(" técnico atribuído ", "tecnico").map { it.to },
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
        assertTrue(StateMachine.isValid(inAnalysisDto, closedDto, entityManager))
        assertFalse(StateMachine.isValid(inAnalysisDto, closedDto, technician))
        assertEquals(
            listOf(IncidentStates.ASSIGNED_TECHNICIAN),
            StateMachine.allowedTransitions(reported, entityManager).map { it.to },
        )
        assertEquals(
            listOf(IncidentStates.CLOSED),
            StateMachine.allowedTransitions(inAnalysisDto, entityManager).map { it.to },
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
