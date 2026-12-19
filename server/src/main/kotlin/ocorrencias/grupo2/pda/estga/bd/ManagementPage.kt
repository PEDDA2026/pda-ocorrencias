package ocorrencias.grupo2.pda.estga.bd

import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.incidents.IncidentFilter
import java.sql.ResultSet

/** A page asked by a client, kept within the limits of the listings. */
class PageRequest(page: Int, pageSize: Int) {
    val pageSize = pageSize.coerceIn(1, IncidentFilter.MAX_PAGE_SIZE)
    val page = page.coerceIn(1, Int.MAX_VALUE / IncidentFilter.MAX_PAGE_SIZE)
    val offset get() = (page - 1) * pageSize
}

/**
 * Calls a listing function whose last two parameters are the limit and the offset and whose rows
 * carry the `total` of the listing.
 */
internal suspend fun <T> SessaoBd.managementPage(
    function: String,
    vararg params: Any?,
    request: PageRequest,
    map: (ResultSet) -> T,
): Page<T> {
    val rows = chamarFuncao(function, *params, request.pageSize, request.offset) { rs ->
        rs.getLong("total") to map(rs)
    }
    val total = rows.firstOrNull()?.first ?: 0L

    return Page(
        items = rows.map { it.second },
        total = total,
        page = request.page,
        pageSize = request.pageSize,
        hasMore = request.offset.toLong() + rows.size < total,
    )
}
