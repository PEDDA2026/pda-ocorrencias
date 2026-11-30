package ocorrencias.grupo2.pda.estga.users

import pt.ocorrencias.model.AreaExpertise
import pt.ocorrencias.model.AreaOperation
import pt.ocorrencias.model.User

class Entity(
    val id: Int,
    var name: String,
    var isBlocked: Boolean = false,
    val users: MutableList<User> = mutableListOf(),
    // Ligações N:M representadas pelas respetivas classes associativas
    val areaExpertises: MutableList<AreaExpertise> = mutableListOf(),
    val areaOperations: MutableList<AreaOperation> = mutableListOf()
)