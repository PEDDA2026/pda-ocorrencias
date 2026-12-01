package ocorrencias.grupo2.pda.estga.users

import kotlinx.serialization.Serializable
import ocorrencias.grupo2.pda.estga.associativeClasses.AssignedTechnician
import ocorrencias.grupo2.pda.estga.associativeClasses.Interaction
import ocorrencias.grupo2.pda.estga.associativeClasses.Invalid
import ocorrencias.grupo2.pda.estga.associativeClasses.NotificationPlace
import ocorrencias.grupo2.pda.estga.associativeClasses.Valid
import ocorrencias.grupo2.pda.estga.incidents.Response

@Serializable
class User(
    var id: Int,
    var name: String,
    var email: String,
    var password: String,
    var isBlocked: Boolean = false,
    var isDeleted: Boolean = false,
    val role: Role,
    var entity: Entity? = null,
    val responses: MutableList<Response> = mutableListOf(),
    // Ligações N:M representadas pelas respetivas classes associativas
    val notificationPlaces: MutableList<NotificationPlace> = mutableListOf(),
    val interactions: MutableList<Interaction> = mutableListOf(),
    val validations: MutableList<Valid> = mutableListOf(),
    val invalidations: MutableList<Invalid> = mutableListOf(),
    val assignedIncidents: MutableList<AssignedTechnician> = mutableListOf()
) {
    fun auth(email: String, password: String) {
        // Lógica de autenticação
    }

    fun blockUser(id: Int) {
        if (this.id == id) this.isBlocked = true
    }

    fun deleteUser(id: Int) {
        if (this.id == id) this.isDeleted = true
    }

    fun logout() {
        // Lógica de término de sessão
    }
}