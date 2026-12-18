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

    /** Adresse de connexion Home Assistant (OAuth) que Music Assistant fait suivre au navigateur. */
    fun authorizationUrl(origin: String, returnUrl: String): String {
        val query = "provider_id=homeassistant&return_url=" + java.net.URLEncoder.encode(returnUrl, "UTF-8")
        val connection = URL("$origin/auth/authorize?$query").openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val url = try { JSONObject(text).optString("authorization_url") } catch (e: Exception) { "" }
            if (url.isEmpty()) throw IllegalStateException("HTTP $code")
            return url
        } finally {
            connection.disconnect()
        }
    }

    /** Paramètres de la demande d'autorisation (client_id, redirect_uri, state…). */
    fun authorizationParams(authorizationUrl: String): Map<String, String> {
        val uri = android.net.Uri.parse(authorizationUrl)
        return uri.queryParameterNames.associateWith { uri.getQueryParameter(it).orEmpty() }
    }

    /** Adresse où renvoyer la page une fois connecté à Home Assistant : le code et l'état, comme le fait HA. */
    fun callbackUrl(redirectUri: String, code: String, state: String): String =
        redirectUri + (if (redirectUri.contains('?')) "&" else "?") +
            "code=" + java.net.URLEncoder.encode(code, "UTF-8") + "&state=" + java.net.URLEncoder.encode(state, "UTF-8")

    /**
     * « Connexion avec Home Assistant » : adresse de retour de Music Assistant avec le code d'autorisation
     * (hors fil principal). Home Assistant du réglage de la tablette d'abord, puis l'adresse que Music Assistant connaît.
     */
    fun homeAssistantCallback(origin: String, returnUrl: String, haBase: String, user: String, password: String, login: AutoLogin): String {
        val authorization = authorizationUrl(origin, returnUrl)
        val params = authorizationParams(authorization)
        val clientId = params["client_id"].orEmpty()
        val redirect = params["redirect_uri"].orEmpty()
        if (clientId.isEmpty() || redirect.isEmpty()) throw IllegalStateException(tr(R.string.autologin_failed))
        val given = android.net.Uri.parse(authorization)
        val bases = listOf(haBase.trim().trimEnd('/'), "${given.scheme}://${given.encodedAuthority}")
            .filter { it.startsWith("http") }.distinct()
        var failure: Exception = IllegalStateException(tr(R.string.autologin_failed))
        for (base in bases) {
            try {
                val code = login.authorizationCode(base, user, password, clientId, redirect, params["code_challenge"])
                return callbackUrl(redirect, code, params["state"].orEmpty())
            } catch (e: java.io.IOException) {
                failure = e // injoignable : on essaie l'autre adresse (un refus d'identifiants, lui, s'arrête là)
            }
        }
        throw failure
    }

    /** Bouton « Tester » : null si la connexion marcherait, sinon le problème. Hors fil principal, réglages enregistrés. */
    fun test(prefs: Prefs, login: AutoLogin): String? {
        val address = prefs.musicAssistantAddress
        if (address.isBlank()) return tr(R.string.music_assistant_no_address)
        val user = prefs.musicLoginUser
        val password = prefs.musicLoginPassword
        if (user.isBlank() || password.isEmpty()) return tr(R.string.music_login_missing)
        val page = android.net.Uri.parse(address)
        val origin = "${page.scheme}://${page.encodedAuthority}"
        return try {
            if (prefs.musicUseHaLogin) homeAssistantCallback(origin, address, prefs.haBase, user, password, login)
            else login(origin, user, password)
            null
        } catch (e: Exception) {
            e.message ?: e.javaClass.simpleName
        }
    }

    /** Script qui indique si la page doit se connecter : pas de jeton, ou jeton expiré. */
    const val NEEDS_LOGIN_JS = "(function(){try{var t=localStorage.getItem('$TOKEN_KEY');if(!t)return true;" +
        "var p=JSON.parse(atob(t.split('.')[1].replace(/-/g,'+').replace(/_/g,'/')));" +
        "return !!(p.exp&&p.exp*1000<Date.now());}catch(e){return false}})()"

    fun storeTokenJs(token: String): String =
        "(function(){localStorage.setItem('$TOKEN_KEY'," + JSONObject.quote(token) + ");location.reload();})();"
}
