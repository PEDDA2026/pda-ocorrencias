package ocorrencias.grupo2.pda.estga.users

import kotlinx.serialization.Serializable
import ocorrencias.grupo2.pda.estga.associativeClasses.AreaExpertise
import ocorrencias.grupo2.pda.estga.associativeClasses.AreaOperation
@Serializable
class Entity(
    val id: Int,
    var name: String,
    var isBlocked: Boolean = false,
    val users: MutableList<User> = mutableListOf(),
    // Ligações N:M representadas pelas respetivas classes associativas
    val areaExpertises: MutableList<AreaExpertise> = mutableListOf(),
    val areaOperations: MutableList<AreaOperation> = mutableListOf()
)