package ocorrencias.grupo2.pda.estga.bd

import ocorrencias.grupo2.pda.estga.api.ConcelhoDto
import ocorrencias.grupo2.pda.estga.api.DistritoDto
import ocorrencias.grupo2.pda.estga.api.FreguesiaSimpleDto

suspend fun SessaoBd.listDistritos(): List<DistritoDto> =
    chamarFuncao("fn_distritos_list") { rs ->
        DistritoDto(
            id = rs.getString("id").trim(),
            name = rs.getString("name"),
        )
    }

suspend fun SessaoBd.listConcelhos(distritoId: String? = null): List<ConcelhoDto> =
    chamarFuncao("fn_concelhos_list", distritoId) { rs ->
        ConcelhoDto(
            id = rs.getString("id").trim(),
            name = rs.getString("name"),
            distritoId = rs.getString("distrito_id").trim(),
        )
    }

suspend fun SessaoBd.listFreguesiasSimple(concelhoId: String? = null): List<FreguesiaSimpleDto> =
    chamarFuncao("fn_freguesias_list", concelhoId) { rs ->
        FreguesiaSimpleDto(
            id = rs.getString("id").trim(),
            name = rs.getString("name"),
            concelhoId = rs.getString("concelho_id").trim(),
        )
    }
