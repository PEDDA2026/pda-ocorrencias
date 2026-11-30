package ocorrencias.grupo2.pda.estga.incidents

import pt.ocorrencias.model.AreaExpertise
import pt.ocorrencias.model.IncidentCategory

class Category(
    val id: Int,
    val category: String,
    val validationRadius: Double,
    // Ligações N:M representadas pelas respetivas classes associativas
    val incidentCategories: MutableList<IncidentCategory> = mutableListOf(),
    val areaExpertises: MutableList<AreaExpertise> = mutableListOf()
)
