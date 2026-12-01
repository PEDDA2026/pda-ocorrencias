package ocorrencias.grupo2.pda.estga.incidents

import kotlinx.serialization.Serializable
import ocorrencias.grupo2.pda.estga.associativeClasses.AreaExpertise
import ocorrencias.grupo2.pda.estga.associativeClasses.IncidentCategory
@Serializable
class Category(
    val id: Int,
    val category: String,
    val validationRadius: Double,
    // Ligações N:M representadas pelas respetivas classes associativas
    val incidentCategories: MutableList<IncidentCategory> = mutableListOf(),
    val areaExpertises: MutableList<AreaExpertise> = mutableListOf()
)
