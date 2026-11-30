package ocorrencias.grupo2.pda.estga.associativeClasses

import ocorrencias.grupo2.pda.estga.incidents.Incident
import ocorrencias.grupo2.pda.estga.users.User

class Valid(
    val id: Int,
    val incident: Incident,
    val user: User
) {
    fun remove() {
        incident.validations.remove(this)
        user.validations.remove(this)
    }
}