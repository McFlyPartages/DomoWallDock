package app.walldock

import android.app.Activity
import android.graphics.Color
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.util.concurrent.Executors

/**
 * Interface de Music Assistant en plein écran, dans sa propre page : le tableau de bord reste
 * en place derrière, et la page est gardée en mémoire pour rouvrir aussitôt.
 */
class MusicAssistantScreen(
    private val activity: Activity, container: FrameLayout, private val prefs: Prefs, private val homeAssistantLogin: AutoLogin,
) {

    private val root = LinearLayout(activity)
    private var web: WebView? = null
    private var loaded = ""
    private var failed = false
    /** Adresse ouverte et erreur éventuelle, affichées sous le bandeau (un message bref passerait inaperçu). */
    private val status = TextView(activity)

    private val main = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()
    private var lastLogin = 0L

    val isOpen: Boolean get() = root.visibility == View.VISIBLE

    init {
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(Color.BLACK)
        root.visibility = View.GONE
        root.isClickable = true
        val bar = LinearLayout(activity)
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.setBackgroundColor(0xFF0A1634.toInt())
        val title = text("Music Assistant", 0xFFDBE9FF.toInt())
        bar.addView(title, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        bar.addView(text("✕", 0xFF3FD4FF.toInt()).also { it.setOnClickListener { close() } })
        root.addView(bar, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        status.textSize = 14f
        status.setTextColor(0xFFFFB347.toInt())
        status.setPadding(activity.dp(18), activity.dp(6), activity.dp(18), activity.dp(6))
        status.visibility = View.GONE
        root.addView(status, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        container.addView(root, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
    }

    fun open() {
        val address = prefs.musicAssistantAddress
        if (address.isBlank()) {
            activity.toast(tr(R.string.music_assistant_no_address))
            return
        }
        val view = web ?: createWeb().also { web = it }
        root.visibility = View.VISIBLE
        view.onResume()
        if (address != loaded || failed) {
            loaded = address
            failed = false
            status.visibility = View.GONE
            view.loadUrl(address)
        }
    }

    fun close() {
        root.visibility = View.GONE
    }

    fun back() {
        val view = web
        if (view != null && view.canGoBack()) view.goBack() else close()
    }

    fun reload() {
        failed = false
        status.visibility = View.GONE
        web?.reload()
    }

    fun destroy() {
        web?.destroy()
        web = null
    }

    private fun createWeb(): WebView {
        val view = WebView(activity)
        view.settings.javaScriptEnabled = true
        view.settings.domStorageEnabled = true
        view.settings.mediaPlaybackRequiresUserGesture = false
        CookieManager.getInstance().setAcceptThirdPartyCookies(view, true)
        view.webViewClient = object : WebViewClient() {
            // Mode kiosque : Music Assistant, les serveurs réglés (connexion par HA) et la liste blanche
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                if (!request.isForMainFrame) return false
                val url = request.url.toString()
                if (request.url.host == Uri.parse(loaded).host || prefs.isUrlAllowed(url)) return false
                activity.toast(tr(R.string.url_blocked, request.url.host ?: url))
                return true
            }

            override fun onPageFinished(view: WebView, url: String?) {
                if (!failed) status.visibility = View.GONE
                if (url != null && Uri.parse(url).host == Uri.parse(loaded).host) autoLogin(view)
            }

            override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: android.webkit.WebResourceResponse) {
                if (!request.isForMainFrame) return
                failed = true
                status.text = "$loaded\nHTTP ${response.statusCode}"
                status.visibility = View.VISIBLE
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (!request.isForMainFrame) return
                failed = true
                status.text = "$loaded\n" + tr(R.string.page_failed, error.description.toString())
                status.visibility = View.VISIBLE
            }
        }
        root.addView(view, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        return view
    }

    /** Connexion automatique avec les identifiants réglés, quand la page n'a pas (ou plus) de jeton. */
    private fun autoLogin(view: WebView) {
        val user = prefs.musicLoginUser
        val password = prefs.musicLoginPassword
        // Une tentative par minute au plus : identifiants refusés = pas de boucle (le serveur limite les essais)
        val now = SystemClock.elapsedRealtime()
        if (lastLogin != 0L && now - lastLogin < 60_000) return
        view.evaluateJavascript(MusicAssistantLogin.NEEDS_LOGIN_JS) { needed ->
            if (needed != "true") return@evaluateJavascript
            if (user.isBlank() || password.isEmpty()) {
                // Rien à saisir : on le dit, plutôt que de laisser la page de connexion sans explication
                status.text = tr(R.string.music_login_missing)
                status.visibility = View.VISIBLE
                return@evaluateJavascript
            }
            lastLogin = SystemClock.elapsedRealtime()
            val page = Uri.parse(loaded)
            val origin = "${page.scheme}://${page.encodedAuthority}"
            executor.execute {
                try {
                    if (prefs.musicUseHaLogin) {
                        // « Connexion avec Home Assistant » : login HA fait par l'appli, puis retour à Music Assistant avec le code
                        val target = homeAssistantTarget(origin, user, password)
                        main.post { web?.loadUrl(target) }
                    } else {
                        val token = MusicAssistantLogin.login(origin, user, password)
                        main.post { web?.evaluateJavascript(MusicAssistantLogin.storeTokenJs(token), null) }
                    }
                } catch (e: Exception) {
                    main.post {
                        status.text = tr(R.string.music_login_failed, e.message ?: e.javaClass.simpleName)
                        status.visibility = View.VISIBLE
                    }
                }
            }
        }
    }

    /** Adresse de retour de Music Assistant avec le code d'autorisation de Home Assistant (hors fil principal). */
    private fun homeAssistantTarget(origin: String, user: String, password: String): String {
        val authorization = MusicAssistantLogin.authorizationUrl(origin, loaded)
        val params = MusicAssistantLogin.authorizationParams(authorization)
        val clientId = params["client_id"].orEmpty()
        val redirect = params["redirect_uri"].orEmpty()
        if (clientId.isEmpty() || redirect.isEmpty()) throw IllegalStateException(tr(R.string.autologin_failed))
        // Home Assistant du réglage de la tablette d'abord, puis l'adresse que Music Assistant connaît
        val given = Uri.parse(authorization)
        val bases = listOf(prefs.haBase.trim().trimEnd('/'), "${given.scheme}://${given.encodedAuthority}")
            .filter { it.startsWith("http") }.distinct()
        var failure: Exception = IllegalStateException(tr(R.string.autologin_failed))
        for (base in bases) {
            try {
                val code = homeAssistantLogin.authorizationCode(base, user, password, clientId, redirect, params["code_challenge"])
                return MusicAssistantLogin.callbackUrl(redirect, code, params["state"].orEmpty())
            } catch (e: java.io.IOException) {
                failure = e // injoignable : on essaie l'autre adresse (un refus d'identifiants, lui, s'arrête là)
            }
        }
        throw failure
    }

    private fun text(value: String, color: Int): TextView {
        val view = TextView(activity)
        view.text = value
        view.textSize = 18f
        view.setTextColor(color)
        view.setPadding(activity.dp(18), activity.dp(8), activity.dp(18), activity.dp(8))
        return view
    }
}
