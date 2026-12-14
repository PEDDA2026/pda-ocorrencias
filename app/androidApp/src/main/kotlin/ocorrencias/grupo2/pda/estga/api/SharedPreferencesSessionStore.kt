package ocorrencias.grupo2.pda.estga.api

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** A gravação e a limpeza aguardam pela escrita no disco. */
class SharedPreferencesSessionStore(context: Context) : SessionStore {
    private val preferences =
        context.applicationContext.getSharedPreferences("pda_session", Context.MODE_PRIVATE)

    private val currentSession = MutableStateFlow(loadSession())
    override val session = currentSession.asStateFlow()

    override fun read(): Session? = currentSession.value

    @Synchronized
    override fun save(session: Session) {
        require(session.token.isNotBlank()) { "O token da sessão não pode estar vazio." }
        val userJson = Json.encodeToString(AuthUserResponse.serializer(), session.user)
        val saved = preferences.edit()
            .putString("token", session.token)
            .putString("user", userJson)
            .commit()
        check(saved) { "Não foi possível guardar a sessão." }
        currentSession.value = session
    }

    @Synchronized
    override fun clear() {
        val cleared = preferences.edit().clear().commit()
        currentSession.value = null
        check(cleared) { "Não foi possível apagar a sessão do disco." }
    }

    @Synchronized
    override fun clearIfTokenMatches(token: String) {
        if (read()?.token == token) clear()
    }

    private fun loadSession(): Session? {
        val saved = preferences.all
        val token = (saved["token"] as? String)?.takeIf(String::isNotBlank) ?: return null
        val userJson = saved["user"] as? String ?: return null

        return try {
            val user = Json.decodeFromString(AuthUserResponse.serializer(), userJson)
            Session(token, user)
        } catch (_: SerializationException) {
            null
        }
    }
}
