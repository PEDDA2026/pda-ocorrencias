package ocorrencias.grupo2.pda.estga.bd

import ocorrencias.grupo2.pda.estga.api.CategoryDto
import java.sql.ResultSet

internal fun ResultSet.toCategory() = CategoryDto(
    id = getInt("id"),
    name = getString("name"),
    radiusMeters = getInt("radius"),
)

suspend fun SessaoBd.createCategory(name: String, radiusMeters: Int): CategoryDto =
    chamarFuncao("pr_create_category", name, radiusMeters) { it.toCategory() }.single()

suspend fun SessaoBd.editCategory(categoryId: Int, name: String, radiusMeters: Int): CategoryDto =
    chamarFuncao("pr_edit_category", categoryId, name, radiusMeters) { it.toCategory() }.single()
