package ocorrencias.grupo2.pda.estga.incidents

import kotlinx.serialization.Serializable
import ocorrencias.grupo2.pda.estga.associativeClasses.AssignedTechnician
import ocorrencias.grupo2.pda.estga.associativeClasses.IncidentCategory
import ocorrencias.grupo2.pda.estga.associativeClasses.Interaction
import ocorrencias.grupo2.pda.estga.associativeClasses.Invalid
import ocorrencias.grupo2.pda.estga.associativeClasses.Valid
import ocorrencias.grupo2.pda.estga.places.Freguesia
import java.util.Date
import kotlin.time.Instant

@Serializable
class Incident(
    val id: Int,
    var title: String,
    var description: String,
    var x: Double,
    var y: Double,
    val date: Instant, // Serializes automatically as an ISO-8601 string
    var isHidden: Boolean = false,
    var state: State,
    var freguesia: Freguesia? = null,
    val fotos: MutableList<IncidentPhoto> = mutableListOf(), // 0..6
    val responses: MutableList<Response> = mutableListOf(),
    // Ligações N:M representadas pelas respetivas classes associativas
    val incidentCategories: MutableList<IncidentCategory> = mutableListOf(),
    val interactions: MutableList<Interaction> = mutableListOf(),
    val validations: MutableList<Valid> = mutableListOf(),
    val invalidations: MutableList<Invalid> = mutableListOf(),
    val assignedTechnicians: MutableList<AssignedTechnician> = mutableListOf()
) {
    fun hidde(boo: Boolean) {
        this.isHidden = boo
    }

    fun changeState(state: State) {
        this.state = state
    }
}
