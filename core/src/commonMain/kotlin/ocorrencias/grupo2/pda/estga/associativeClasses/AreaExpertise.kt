package ocorrencias.grupo2.pda.estga.associativeClasses

import kotlinx.serialization.Serializable
import ocorrencias.grupo2.pda.estga.incidents.Category
import ocorrencias.grupo2.pda.estga.users.Entity

// AreaExpertise.kt  (Entity <-> Category)
//categorias que a entidade pode ver ocorrências de
@Serializable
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