package ocorrencias.grupo2.pda.estga.bd

import ocorrencias.grupo2.pda.estga.api.CategoryDto
import ocorrencias.grupo2.pda.estga.api.GeoItemDto

suspend fun SessaoBd.listCategories(): List<CategoryDto> =
    chamarFuncao("fn_categories") { rs ->
        CategoryDto(
            id = rs.getInt("id"),
            name = rs.getString("name"),
            radiusMeters = rs.getInt("radius"),
        )
    }

suspend fun SessaoBd.listDistritos(): List<GeoItemDto> =
    chamarFuncao("fn_distritos") { rs ->
        GeoItemDto(
            id = rs.getString("id").trim(),
            name = rs.getString("name"),
        )
    }

suspend fun SessaoBd.listConcelhos(distritoId: String): List<GeoItemDto> =
    chamarFuncao("fn_concelhos", distritoId) { rs ->
        GeoItemDto(
            id = rs.getString("id").trim(),
            name = rs.getString("name"),
        )
    }

suspend fun SessaoBd.listFreguesias(concelhoId: String): List<GeoItemDto> =
    chamarFuncao("fn_freguesias", concelhoId) { rs ->
        GeoItemDto(
            id = rs.getString("id").trim(),
            name = rs.getString("name"),
        )
    }
