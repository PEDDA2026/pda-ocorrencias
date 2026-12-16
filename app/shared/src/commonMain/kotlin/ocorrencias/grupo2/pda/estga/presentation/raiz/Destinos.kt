package ocorrencias.grupo2.pda.estga.presentation.raiz

import ocorrencias.grupo2.pda.estga.users.UserRoles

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
    const val CIDADAO = UserRoles.CITIZEN
    const val TECNICO = UserRoles.TECHNICIAN
    const val GESTOR_ENTIDADE = UserRoles.ENTITY_MANAGER
    const val GESTOR_PLATAFORMA = UserRoles.PLATFORM_MANAGER
}
