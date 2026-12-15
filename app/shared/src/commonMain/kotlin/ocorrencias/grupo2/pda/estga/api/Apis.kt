package ocorrencias.grupo2.pda.estga.api

/**
 * Todas as APIs, a partilhar o mesmo [ApiClient] (e portanto a mesma sessão).
 * As raízes da app (Android e desktop) criam uma instância e passam-na aos ViewModels.
 */
class Apis(val client: ApiClient = ApiClient.default) {
    val auth = AuthApi(client)
    val states = StatesApi(client)
    val incidents = IncidentsApi(client)
    val alerts = AlertsApi(client)
    val geo = GeoApi(client)
    val entity = EntityApi(client)
    val technician = TechnicianApi(client)
    val admin = AdminApi(client)
    val photos = PhotosApi(client)
    val tiles = TilesApi(client)
    val devices = DevicesApi(client)
}
