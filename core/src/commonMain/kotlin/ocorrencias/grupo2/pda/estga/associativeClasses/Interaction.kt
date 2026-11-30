package ocorrencias.grupo2.pda.estga.associativeClasses

import ocorrencias.grupo2.pda.estga.incidents.Incident
import ocorrencias.grupo2.pda.estga.users.User

// Interaction.kt  (Incident <-> User)
//"up vote" ou "like"
class Interaction(
    val id: Int,
    val incident: Incident,
    val user: User
) {
    fun remove() {
        incident.interactions.remove(this)
        user.interactions.remove(this)
    }
}