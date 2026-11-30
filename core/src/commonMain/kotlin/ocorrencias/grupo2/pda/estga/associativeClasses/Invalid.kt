package ocorrencias.grupo2.pda.estga.associativeClasses

import ocorrencias.grupo2.pda.estga.incidents.Incident
import ocorrencias.grupo2.pda.estga.users.User

class Invalid(
    val id: Int,
    val incident: Incident,
    val user: User
) {
    fun remove() {
        incident.invalidations.remove(this)
        user.invalidations.remove(this)
    }
}
