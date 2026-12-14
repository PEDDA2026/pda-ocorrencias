package ocorrencias.grupo2.pda.estga.repositories

import ocorrencias.grupo2.pda.estga.bd.SessaoBd
import ocorrencias.grupo2.pda.estga.bd.deleteDevice
import ocorrencias.grupo2.pda.estga.bd.deleteInvalidDevice
import ocorrencias.grupo2.pda.estga.bd.devicesByUsers
import ocorrencias.grupo2.pda.estga.bd.saveDevice

/** Telemóveis registados para receber push. */
interface DeviceRepository {
    suspend fun save(installationId: String, userId: Int)
    suspend fun delete(installationId: String, userId: Int)
    suspend fun deleteInvalid(installationId: String)
    suspend fun findByUsers(userIds: Collection<Int>): List<String>
}

class DatabaseDeviceRepository(private val bd: SessaoBd) : DeviceRepository {
    override suspend fun save(installationId: String, userId: Int) = bd.saveDevice(installationId, userId)
    override suspend fun delete(installationId: String, userId: Int) = bd.deleteDevice(installationId, userId)
    override suspend fun deleteInvalid(installationId: String) = bd.deleteInvalidDevice(installationId)
    override suspend fun findByUsers(userIds: Collection<Int>) = bd.devicesByUsers(userIds)
}
