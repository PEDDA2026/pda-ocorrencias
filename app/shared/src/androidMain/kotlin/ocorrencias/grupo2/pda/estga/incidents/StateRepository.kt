package ocorrencias.grupo2.pda.estga.incidents

import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.StatesApi

interface StateRepository {
    suspend fun getStates(): List<IncidentStateUi>
}

class ApiStateRepository(
    private val statesApi: StatesApi = StatesApi(),
) : StateRepository {
    override suspend fun getStates(): List<IncidentStateUi> {
        return when (val result = statesApi.listStates()) {
            is AppResult.Success -> result.data.map { IncidentStateUi.fromDto(it) }
            is AppResult.Error -> emptyList()
        }
    }
}
