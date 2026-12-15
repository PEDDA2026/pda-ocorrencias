package ocorrencias.grupo2.pda.estga.bd

suspend fun SessaoBd.saveDevice(installationId: String, userId: Int) {
    chamarProcedure("pr_save_device", installationId, userId)
}

suspend fun SessaoBd.deleteDevice(installationId: String, userId: Int) {
    chamarProcedure("pr_delete_device", installationId, userId)
}

suspend fun SessaoBd.deleteInvalidDevice(installationId: String) {
    chamarProcedure("pr_delete_invalid_device", installationId)
}

/** Ids de instalação dos telemóveis destas contas (sem contas bloqueadas ou apagadas). */
suspend fun SessaoBd.devicesByUsers(userIds: Collection<Int>): List<String> =
    chamarFuncao("fn_devices_by_users", userIds.toIntArray()) { rs ->
        rs.getString("installation_id")
    }
