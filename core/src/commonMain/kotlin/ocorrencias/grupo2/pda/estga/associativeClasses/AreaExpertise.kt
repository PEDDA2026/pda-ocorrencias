package ocorrencias.grupo2.pda.estga.associativeClasses

import ocorrencias.grupo2.pda.estga.incidents.Category
import ocorrencias.grupo2.pda.estga.users.Entity

// AreaExpertise.kt  (Entity <-> Category)
class AreaExpertise(
    val id: Int,
    val entity: Entity,
    val category: Category
) {
    fun remove() {
        entity.areaExpertises.remove(this)
        category.areaExpertises.remove(this)
    }
}