package ocorrencias.grupo2.pda.estga.associativeClasses

import kotlinx.serialization.Serializable
import ocorrencias.grupo2.pda.estga.incidents.Category
import ocorrencias.grupo2.pda.estga.incidents.Incident

// IncidentCategory.kt  (Incident <-> Category)
//categorias que o utilizador associou há ocorrência que reportou
@Serializable
class IncidentCategory(
    val id: Int,
    val incident: Incident,
    val category: Category
) {
    fun removeIncidentCategory() {
        incident.incidentCategories.remove(this)
        category.incidentCategories.remove(this)
    }
}