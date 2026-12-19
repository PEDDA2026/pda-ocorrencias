package ocorrencias.grupo2.pda.estga.repositories

import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.api.PlatformManagerDto
import ocorrencias.grupo2.pda.estga.bd.PageRequest
import ocorrencias.grupo2.pda.estga.bd.SessaoBd
import ocorrencias.grupo2.pda.estga.bd.createPlatformManager
import ocorrencias.grupo2.pda.estga.bd.platformManagers

interface PlatformManagers {
    suspend fun list(text: String?, request: PageRequest): Page<PlatformManagerDto>
    suspend fun create(name: String, email: String, passwordHash: String): PlatformManagerDto
}

class DatabasePlatformManagers(private val bd: SessaoBd) : PlatformManagers {
    override suspend fun list(text: String?, request: PageRequest) = bd.platformManagers(text, request)
    override suspend fun create(name: String, email: String, passwordHash: String) =
        bd.createPlatformManager(name, email, passwordHash)
}
