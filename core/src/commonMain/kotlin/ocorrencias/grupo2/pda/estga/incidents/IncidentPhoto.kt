package ocorrencias.grupo2.pda.estga.incidents

import com.sun.jndi.toolkit.url.Uri
import kotlinx.serialization.Serializable

@Serializable
class IncidentPhoto(
    val id: Int,
    var photo: String,
    val incident: Incident
)
