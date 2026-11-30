package ocorrencias.grupo2.pda.estga.incidents

import ocorrencias.grupo2.pda.estga.places.Freguesia
import pt.ocorrencias.model.AssignedTechnician
import pt.ocorrencias.model.IncidentCategory
import pt.ocorrencias.model.IncidentFoto
import pt.ocorrencias.model.Interaction
import pt.ocorrencias.model.Invalid
import pt.ocorrencias.model.Response
import pt.ocorrencias.model.Valid
import java.util.Date

class Incident(
    val id: Int,
    var title: String,
    var description: String,
    var x: Double,
    var y: Double,
    val date: Date = Date(),
    var isHidden: Boolean = false,
    var state: State,
    var freguesia: Freguesia? = null,
    val fotos: MutableList<IncidentFoto> = mutableListOf(), // 0..6
    val responses: MutableList<Response> = mutableListOf(),
    // Ligações N:M representadas pelas respetivas classes associativas
    val incidentCategories: MutableList<IncidentCategory> = mutableListOf(),
    val interactions: MutableList<Interaction> = mutableListOf(),
    val validations: MutableList<Valid> = mutableListOf(),
    val invalidations: MutableList<Invalid> = mutableListOf(),
    val assignedTechnicians: MutableList<AssignedTechnician> = mutableListOf()
) {
    fun removeIncident(incident: pt.ocorrencias.model.Incident) {
        incident.isHidden = true
    }

    fun changeState(incident: pt.ocorrencias.model.Incident) {
        // Lógica para alteração do estado da ocorrência
    }
}
