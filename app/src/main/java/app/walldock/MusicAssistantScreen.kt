package app.walldock

import android.app.Activity
import android.graphics.Color
import android.net.Uri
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

/**
 * Interface de Music Assistant en plein écran, dans sa propre page : le tableau de bord reste
 * en place derrière, et la page est gardée en mémoire pour rouvrir aussitôt.
 */
class MusicAssistantScreen(private val activity: Activity, container: FrameLayout, private val prefs: Prefs) {

    private val root = LinearLayout(activity)
    private var web: WebView? = null
    private var loaded = ""
    private var failed = false
    /** Adresse ouverte et erreur éventuelle, affichées sous le bandeau (un message bref passerait inaperçu). */
    private val status = TextView(activity)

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

    private fun text(value: String, color: Int): TextView {
        val view = TextView(activity)
        view.text = value
        view.textSize = 18f
        view.setTextColor(color)
        view.setPadding(activity.dp(18), activity.dp(8), activity.dp(18), activity.dp(8))
        return view
    }
}
