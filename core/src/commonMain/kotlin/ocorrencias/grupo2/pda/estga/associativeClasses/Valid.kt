package ocorrencias.grupo2.pda.estga.associativeClasses

import kotlinx.serialization.Serializable
import ocorrencias.grupo2.pda.estga.incidents.Incident
import ocorrencias.grupo2.pda.estga.users.User

// Invalid.kt  (Incident <-> User)
//um utilizador definiu que a ocorrência existe
@Serializable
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