package ocorrencias.grupo2.pda.estga.bd

suspend fun SessaoBd.photoVisible(reference: String, userId: Int?): Boolean =
    chamarFuncao("fn_photo_visible", reference, userId) { rs -> rs.getBoolean(1) }.single()
