package app.walldock

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Connexion automatique à Music Assistant (compte interne, fournisseur « builtin ») :
 * POST /auth/login renvoie un jeton que l'interface cherche dans localStorage « ma_access_token ».
 * La connexion « via Home Assistant » demande une page de connexion HA (OAuth) : non prise en charge.
 */
object MusicAssistantLogin {

    const val TOKEN_KEY = "ma_access_token"

    fun requestBody(user: String, password: String): String =
        JSONObject()
            .put("provider_id", "builtin")
            .put("credentials", JSONObject().put("username", user).put("password", password))
            .put("device_name", "DomoWallDock")
            .toString()

    /** Jeton de la réponse, ou une exception avec le message du serveur. */
    fun parseToken(json: String): String {
        val answer = JSONObject(json)
        val token = answer.optString("token")
        if (!answer.optBoolean("success") || token.isEmpty()) {
            throw IllegalStateException(answer.optString("error").ifEmpty { tr(R.string.autologin_failed) })
        }
        return token
    }

    /** À appeler hors du fil principal. */
    fun login(origin: String, user: String, password: String): String {
        val connection = URL("$origin/auth/login").openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.outputStream.use { it.write(requestBody(user, password).toByteArray()) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (text.isBlank()) throw IllegalStateException("HTTP $code")
            return parseToken(text)
        } finally {
            connection.disconnect()
        }
    }

    /** Script qui indique si la page doit se connecter : pas de jeton, ou jeton expiré. */
    const val NEEDS_LOGIN_JS = "(function(){try{var t=localStorage.getItem('$TOKEN_KEY');if(!t)return true;" +
        "var p=JSON.parse(atob(t.split('.')[1].replace(/-/g,'+').replace(/_/g,'/')));" +
        "return !!(p.exp&&p.exp*1000<Date.now());}catch(e){return false}})()"

    fun storeTokenJs(token: String): String =
        "(function(){localStorage.setItem('$TOKEN_KEY'," + JSONObject.quote(token) + ");location.reload();})();"
}
