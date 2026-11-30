package ocorrencias.grupo2.pda.estga.places

import pt.ocorrencias.model.AreaOperation
import pt.ocorrencias.model.Incident
import pt.ocorrencias.model.NotificationPlace

class Freguesia(
    val id: Int,
    var name: String,
    val concelho: Concelho,
    val incidents: MutableList<Incident> = mutableListOf(),
    // Ligações N:M representadas pelas respetivas classes associativas
    val notificationPlaces: MutableList<NotificationPlace> = mutableListOf(),
    val areaOperations: MutableList<AreaOperation> = mutableListOf()
)