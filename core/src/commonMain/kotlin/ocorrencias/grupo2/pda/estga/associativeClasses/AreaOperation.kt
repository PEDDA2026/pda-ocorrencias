package ocorrencias.grupo2.pda.estga.associativeClasses

import kotlinx.serialization.Serializable
import ocorrencias.grupo2.pda.estga.places.Freguesia
import ocorrencias.grupo2.pda.estga.users.Entity

// AreaOperation.kt  (Entity <-> Freguesia: áreas de atuação)
//locais que a entidade pode ver ocorrências de
@Serializable
class AreaOperation(
    val id: Int,
    val freguesia: Freguesia,
    val entity: Entity
) {
    fun remove() {
        freguesia.areaOperations.remove(this)
        entity.areaOperations.remove(this)
    }
}