package ocorrencias.grupo2.pda.estga.users

/** Canonical platform access roles matching the `roles.role` column in PostgreSQL. */
object UserRoles {
    const val CITIZEN = "CIDADAO"
    const val TECHNICIAN = "TECNICO"
    const val ENTITY_MANAGER = "GESTOR_ENTIDADE"
    const val PLATFORM_MANAGER = "GESTOR_PLATAFORMA"

    val ALL: Set<String> = setOf(
        CITIZEN,
        TECHNICIAN,
        ENTITY_MANAGER,
        PLATFORM_MANAGER,
    )

    fun normalize(value: String): String = value.trim().uppercase()
}
