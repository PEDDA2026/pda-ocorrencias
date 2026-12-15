package ocorrencias.grupo2.pda.estga.repositories

import ocorrencias.grupo2.pda.estga.api.CategoryDto
import ocorrencias.grupo2.pda.estga.api.GeoItemDto
import ocorrencias.grupo2.pda.estga.bd.SessaoBd
import ocorrencias.grupo2.pda.estga.bd.listCategories
import ocorrencias.grupo2.pda.estga.bd.listConcelhos
import ocorrencias.grupo2.pda.estga.bd.listDistritos
import ocorrencias.grupo2.pda.estga.bd.listFreguesias

/** Catálogo público de categorias e listas geográficas em cascata. */
interface CatalogRepository {
    suspend fun listCategories(): List<CategoryDto>
    suspend fun listDistritos(): List<GeoItemDto>
    suspend fun listConcelhos(distritoId: String): List<GeoItemDto>
    suspend fun listFreguesias(concelhoId: String): List<GeoItemDto>
}

class DatabaseCatalogRepository(
    private val bd: SessaoBd,
) : CatalogRepository {
    override suspend fun listCategories(): List<CategoryDto> = bd.listCategories()
    override suspend fun listDistritos(): List<GeoItemDto> = bd.listDistritos()
    override suspend fun listConcelhos(distritoId: String): List<GeoItemDto> = bd.listConcelhos(distritoId)
    override suspend fun listFreguesias(concelhoId: String): List<GeoItemDto> = bd.listFreguesias(concelhoId)
}
