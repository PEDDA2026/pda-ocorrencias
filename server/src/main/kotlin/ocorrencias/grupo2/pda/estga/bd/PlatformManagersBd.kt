package ocorrencias.grupo2.pda.estga.bd

import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.api.PlatformManagerDto
import java.sql.ResultSet

private fun ResultSet.toPlatformManager() = PlatformManagerDto(
    id = getInt("id"),
    name = getString("name"),
    email = getString("email"),
)

suspend fun SessaoBd.platformManagers(text: String?, request: PageRequest): Page<PlatformManagerDto> =
    managementPage("fn_platform_managers", text, request = request) { it.toPlatformManager() }

suspend fun SessaoBd.createPlatformManager(
    name: String,
    email: String,
    passwordHash: String,
): PlatformManagerDto =
    chamarFuncao("pr_create_platform_manager", name, email, passwordHash) { it.toPlatformManager() }.single()
