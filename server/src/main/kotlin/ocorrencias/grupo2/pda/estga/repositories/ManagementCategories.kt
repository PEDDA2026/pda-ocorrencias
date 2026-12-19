package ocorrencias.grupo2.pda.estga.repositories

import ocorrencias.grupo2.pda.estga.api.CategoryDto
import ocorrencias.grupo2.pda.estga.bd.SessaoBd
import ocorrencias.grupo2.pda.estga.bd.createCategory
import ocorrencias.grupo2.pda.estga.bd.editCategory

/** Creation and editing of categories by platform managers; the listing is [CatalogRepository.listCategories]. */
interface ManagementCategories {
    suspend fun create(name: String, radiusMeters: Int): CategoryDto
    suspend fun edit(categoryId: Int, name: String, radiusMeters: Int): CategoryDto
}

class DatabaseManagementCategories(private val bd: SessaoBd) : ManagementCategories {
    override suspend fun create(name: String, radiusMeters: Int) = bd.createCategory(name, radiusMeters)
    override suspend fun edit(categoryId: Int, name: String, radiusMeters: Int) =
        bd.editCategory(categoryId, name, radiusMeters)
}
