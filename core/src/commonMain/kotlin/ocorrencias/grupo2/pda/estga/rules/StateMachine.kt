package ocorrencias.grupo2.pda.estga.rules

import ocorrencias.grupo2.pda.estga.api.StateDto
import ocorrencias.grupo2.pda.estga.incidents.IncidentStates
import ocorrencias.grupo2.pda.estga.incidents.State
import ocorrencias.grupo2.pda.estga.users.Role
import ocorrencias.grupo2.pda.estga.users.UserRoles

enum class TransitionRequirement {
    NONE,
    SELECT_TECHNICIAN,
}

data class Transition(
    val from: Set<String>,
    val to: String,
    val role: String,
    val requirement: TransitionRequirement = TransitionRequirement.NONE,
)

/**
 * Single source of truth for allowed incident state transitions, expressed as data.
 *
 * Uses the canonical `state.state` and `roles.role` values stored in PostgreSQL
 * ([IncidentStates] and [UserRoles]):
 * - Entity managers can transition an incident from any state to any other state
 *   (selecting a technician whenever moving to `TÉCNICO ATRIBUÍDO`).
 * - Assigned technicians can move between `TÉCNICO ATRIBUÍDO`, `EM ANÁLISE`, and `FECHADA`
 *   (forward to `EM ANÁLISE` / `FECHADA`, and reverse `FECHADA` -> `EM ANÁLISE` and
 *   `EM ANÁLISE` -> `TÉCNICO ATRIBUÍDO`), never to or from `REPORTADA`.
 * - Citizens and platform managers do not perform state transitions.
 */
object StateMachine {
    val EDITABLE_STATES: Set<String> = setOf(IncidentStates.REPORTED)
    val CLOSED_STATES: Set<String> = setOf(IncidentStates.CLOSED)

    val transitions: List<Transition> = listOf(
        // Entity manager: can transition to any other state.
        Transition(
            from = setOf(
                IncidentStates.ASSIGNED_TECHNICIAN,
                IncidentStates.IN_ANALYSIS,
                IncidentStates.CLOSED,
            ),
            to = IncidentStates.REPORTED,
            role = UserRoles.ENTITY_MANAGER,
            requirement = TransitionRequirement.NONE,
        ),
        Transition(
            from = setOf(
                IncidentStates.REPORTED,
                IncidentStates.IN_ANALYSIS,
                IncidentStates.CLOSED,
            ),
            to = IncidentStates.ASSIGNED_TECHNICIAN,
            role = UserRoles.ENTITY_MANAGER,
            requirement = TransitionRequirement.SELECT_TECHNICIAN,
        ),
        Transition(
            from = setOf(
                IncidentStates.REPORTED,
                IncidentStates.ASSIGNED_TECHNICIAN,
                IncidentStates.CLOSED,
            ),
            to = IncidentStates.IN_ANALYSIS,
            role = UserRoles.ENTITY_MANAGER,
            requirement = TransitionRequirement.NONE,
        ),
        Transition(
            from = setOf(
                IncidentStates.REPORTED,
                IncidentStates.ASSIGNED_TECHNICIAN,
                IncidentStates.IN_ANALYSIS,
            ),
            to = IncidentStates.CLOSED,
            role = UserRoles.ENTITY_MANAGER,
            requirement = TransitionRequirement.NONE,
        ),
        // Technician: operates only among ASSIGNED_TECHNICIAN, IN_ANALYSIS, and CLOSED.
        Transition(
            from = setOf(IncidentStates.IN_ANALYSIS),
            to = IncidentStates.ASSIGNED_TECHNICIAN,
            role = UserRoles.TECHNICIAN,
            requirement = TransitionRequirement.NONE,
        ),
        Transition(
            from = setOf(
                IncidentStates.ASSIGNED_TECHNICIAN,
                IncidentStates.CLOSED,
            ),
            to = IncidentStates.IN_ANALYSIS,
            role = UserRoles.TECHNICIAN,
            requirement = TransitionRequirement.NONE,
        ),
        Transition(
            from = setOf(
                IncidentStates.ASSIGNED_TECHNICIAN,
                IncidentStates.IN_ANALYSIS,
            ),
            to = IncidentStates.CLOSED,
            role = UserRoles.TECHNICIAN,
            requirement = TransitionRequirement.NONE,
        ),
    )

    fun allowedTransitions(state: String, role: String): List<Transition> {
        val normalizedState = IncidentStates.normalize(state)
        val normalizedRole = UserRoles.normalize(role)
        return transitions.filter { normalizedState in it.from && it.role == normalizedRole }
    }

    fun allowedTransitions(state: State, role: Role): List<Transition> =
        allowedTransitions(state.state, role.role)

    fun allowedTransitions(state: StateDto, role: Role): List<Transition> =
        allowedTransitions(state.state, role.role)

    fun findTransition(from: String, to: String, role: String): Transition? {
        val normalizedFrom = IncidentStates.normalize(from)
        val normalizedTo = IncidentStates.normalize(to)
        val normalizedRole = UserRoles.normalize(role)
        return transitions.firstOrNull {
            normalizedFrom in it.from && it.to == normalizedTo && it.role == normalizedRole
        }
    }

    fun isValid(from: String, to: String, role: String): Boolean =
        findTransition(from, to, role) != null

    fun isValid(from: State, to: State, role: Role): Boolean =
        isValid(from.state, to.state, role.role)

    fun isValid(from: StateDto, to: StateDto, role: Role): Boolean =
        isValid(from.state, to.state, role.role)

    fun isEditable(state: String): Boolean =
        IncidentStates.normalize(state) in EDITABLE_STATES

    fun isClosed(state: String): Boolean =
        IncidentStates.normalize(state) in CLOSED_STATES
}
