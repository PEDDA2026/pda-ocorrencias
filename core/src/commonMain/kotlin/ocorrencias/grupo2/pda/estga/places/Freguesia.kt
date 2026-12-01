package ocorrencias.grupo2.pda.estga.places

import ocorrencias.grupo2.pda.estga.associativeClasses.AreaOperation
import ocorrencias.grupo2.pda.estga.associativeClasses.NotificationPlace
import ocorrencias.grupo2.pda.estga.incidents.Incident
import kotlinx.serialization.*
import kotlinx.serialization.json.*

@Serializable
class Freguesia(
    val id: CharArray,
    var name: String,
    val concelho: Concelho,
    val incidents: MutableList<Incident> = mutableListOf(),
    // Ligações N:M representadas pelas respetivas classes associativas
    val notificationPlaces: MutableList<NotificationPlace> = mutableListOf(),
    val areaOperations: MutableList<AreaOperation> = mutableListOf()
)