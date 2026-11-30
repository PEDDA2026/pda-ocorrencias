package ocorrencias.grupo2.pda.estga.associativeClasses

// AreaOperation.kt  (Entity <-> Freguesia: áreas de atuação)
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