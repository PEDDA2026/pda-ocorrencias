package ocorrencias.grupo2.pda.estga.associativeClasses

import kotlinx.serialization.Serializable
import ocorrencias.grupo2.pda.estga.incidents.Incident
import ocorrencias.grupo2.pda.estga.users.User

// Invalid.kt  (Incident <-> User)
//um utilizador definiu que a ocorrência não existe
@Serializable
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
