package ocorrencias.grupo2.pda.estga.associativeClasses


// NotificationPlace.kt  (User <-> Freguesia)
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