package ocorrencias.grupo2.pda.estga.api

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** O que a app sabe depois do login. */
data class Session(
    val token: String,
    val user: AuthUserResponse,
)

internal fun AppResult<LoginResponse>.toSessionResult(): AppResult<Session> = when (this) {
    is AppResult.Success -> AppResult.Success(Session(data.token, data.user))
    is AppResult.Error -> this
}

/**
 * Onde a sessão fica guardada. As raízes da app observam [session] e voltam ao
 * login quando passa a `null` (ex.: o [ApiClient] limpa-a ao receber 401).
 */
interface SessionStore {
    val session: StateFlow<Session?>
    fun save(session: Session)
    fun read(): Session?
    fun clear()
    fun clearIfTokenMatches(token: String)
}

/**
 * Sessão só em memória: fechar a app = sair da conta.
 *
 * Se der tempo: implementação persistente (SharedPreferences no Android e
 * ficheiro no desktop, ou a biblioteca multiplatform-settings), que só tem de
 * implementar [SessionStore] — o resto do código não muda.
 */
class InMemorySessionStore : SessionStore {
    private val _session = MutableStateFlow<Session?>(null)
    override val session: StateFlow<Session?> = _session.asStateFlow()

    override fun save(session: Session) {
        _session.value = session
    }

    override fun read(): Session? = _session.value

    override fun clear() {
        _session.value = null
    }

    override fun clearIfTokenMatches(token: String) {
        _session.update { session -> session?.takeUnless { it.token == token } }
    }
}
