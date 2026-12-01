package ocorrencias.grupo2.pda.estga.associativeClasses

import kotlinx.serialization.Serializable
import ocorrencias.grupo2.pda.estga.places.Freguesia
import ocorrencias.grupo2.pda.estga.users.User


// NotificationPlace.kt  (User <-> Freguesia)
//localidade que o utilizador definiu que queria receber notificações de ocorrências reportadas
@Serializable
class NotificationPlace(
    val id: Int,
    val user: User,
    val freguesia: Freguesia
) {
    fun remove() {
        user.notificationPlaces.remove(this)
        freguesia.notificationPlaces.remove(this)
    }
}