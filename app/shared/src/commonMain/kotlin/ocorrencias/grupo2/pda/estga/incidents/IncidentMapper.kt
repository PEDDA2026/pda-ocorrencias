package ocorrencias.grupo2.pda.estga.incidents

import ocorrencias.grupo2.pda.estga.api.IncidentDetailDto
import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.geo.Coordinate
import ocorrencias.grupo2.pda.estga.geo.distanceMeters
import ocorrencias.grupo2.pda.estga.places.Concelho
import ocorrencias.grupo2.pda.estga.places.Distrito
import ocorrencias.grupo2.pda.estga.places.Freguesia
import ocorrencias.grupo2.pda.estga.users.Role
import ocorrencias.grupo2.pda.estga.users.User
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Instant

object IncidentMapper {

    fun computeDistanceMeters(
        incidentLat: Double,
        incidentLon: Double,
        userLocation: Coordinate?,
        fallbackDistanceMeters: Int? = null,
    ): Int? {
        if (
            userLocation != null &&
            incidentLat.isFinite() &&
            incidentLon.isFinite() &&
            incidentLat in Coordinate.MIN_LATITUDE..Coordinate.MAX_LATITUDE &&
            incidentLon in Coordinate.MIN_LONGITUDE..Coordinate.MAX_LONGITUDE &&
            (incidentLat != 0.0 || incidentLon != 0.0)
        ) {
            return distanceMeters(
                userLocation,
                Coordinate(lat = incidentLat, lon = incidentLon),
            ).roundToInt()
        }
        return fallbackDistanceMeters?.takeIf { it > 0 }
    }

    fun toFeedItem(
        dto: IncidentSummaryDto,
        userLocation: Coordinate? = null,
    ): IncidentFeedItem {
        val now = Clock.System.now()
        val incidentTime = Instant.parse(dto.dateIso8601)
        val minutesAgo = (now - incidentTime).inWholeMinutes.toInt().coerceAtLeast(0)

        return IncidentFeedItem(
            id = dto.id,
            title = dto.title,
            category = dto.category,
            state = IncidentStateUi.fromDto(dto.state),
            freguesiaName = dto.freguesiaName,
            concelhoName = dto.concelhoName,
            distanceMeters = computeDistanceMeters(
                incidentLat = dto.y,
                incidentLon = dto.x,
                userLocation = userLocation,
                fallbackDistanceMeters = dto.distanceMeters,
            ),
            validationsCount = dto.validationsCount,
            likesCount = dto.interactionsCount,
            minutesAgo = minutesAgo,
            x = dto.x,
            y = dto.y,
        )
    }

    fun toDomain(dto: IncidentDetailDto): Incident {
        val freguesia = dto.freguesia?.let { fDto ->
            Freguesia(
                id = fDto.id.toCharArray(),
                name = fDto.name,
                concelho = Concelho(
                    id = fDto.concelhoId.toCharArray(),
                    name = fDto.concelhoName,
                    distrito = Distrito(
                        id = fDto.distritoId.toCharArray(),
                        name = fDto.distritoName
                    )
                )
            )
        }

        val state = State(
            id = dto.state.id,
            state = dto.state.state,
            textColor = dto.state.textColor ?: "#000000",
            bgColor = dto.state.bgColor ?: "#FFFFFF"
        )

        val incident = Incident(
            id = dto.id,
            title = dto.title,
            description = dto.description,
            x = dto.x,
            y = dto.y,
            date = Instant.parse(dto.dateIso8601),
            isHidden = dto.isHidden,
            state = state,
            freguesia = freguesia
        )

        dto.photos.forEachIndexed { index, photoUrl ->
            incident.fotos.add(IncidentPhoto(id = index, photo = photoUrl, incident = incident))
        }

        dto.responses.forEach { respDto ->
            val user = User(
                id = respDto.userId,
                name = respDto.userName,
                email = "",
                password = "",
                role = Role(0, respDto.userRole)
            )
            val response = Response(
                id = respDto.id,
                description = respDto.description,
                date = Instant.parse(respDto.dateIso8601),
                user = user,
                incident = incident
            )
            respDto.photos.forEachIndexed { idx, pUrl ->
                response.photos.add(ResponsePhoto(id = idx, photo = pUrl, response = response))
            }
            incident.responses.add(response)
        }

        return incident
    }
}
