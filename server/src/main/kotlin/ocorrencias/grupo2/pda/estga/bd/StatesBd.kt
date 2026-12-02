package ocorrencias.grupo2.pda.estga.bd

import ocorrencias.grupo2.pda.estga.api.StateDto

suspend fun SessaoBd.listStates(): List<StateDto> =
    chamarFuncao("fn_states_list") { rs ->
        StateDto(
            id = rs.getInt("id"),
            state = rs.getString("state"),
            textColor = rs.getString("text_color")?.trim(),
            bgColor = rs.getString("bg_color")?.trim(),
        )
    }
