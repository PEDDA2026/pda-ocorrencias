package ocorrencias.grupo2.pda.estga.presentation.raiz

/** Destinos de entrada; os ecrãs concretos são fornecidos por cada plataforma. */
sealed interface DestinoApp {
    data object Login : DestinoApp
    data object Publico : DestinoApp
    data object Tecnico : DestinoApp
    data object SoDesktop : DestinoApp
}

sealed interface DestinoDesktop {
    data object Login : DestinoDesktop
    data object Entidade : DestinoDesktop
    data object Gestor : DestinoDesktop
}

internal object Papeis {
    const val CIDADAO = "CIDADAO"
    const val TECNICO = "TECNICO"
    const val GESTOR_ENTIDADE = "GESTOR_ENTIDADE"
    const val GESTOR_PLATAFORMA = "GESTOR_PLATAFORMA"
}
