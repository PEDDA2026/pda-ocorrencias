package ocorrencias.grupo2.pda.estga.associativeClasses

import kotlinx.serialization.Serializable
import ocorrencias.grupo2.pda.estga.incidents.Incident
import ocorrencias.grupo2.pda.estga.users.User

// AssignedTechnician.kt  (User <-> Incident: técnico atribuído)
//técnico atríbuido há ocorrência
@Serializable
class AssignedTechnician(
    val id: Int,
    val incident: Incident,
    val technician: User
) {
    fun remove() {
        incident.assignedTechnicians.remove(this)
        technician.assignedIncidents.remove(this)
    }
}