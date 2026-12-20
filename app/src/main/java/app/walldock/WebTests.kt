package app.walldock

import android.content.Context
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Boutons « Tester » de la page web de réglages : mêmes vérifications que l'écran des réglages,
 * sur les réglages enregistrés. Bloquant (jusqu'à 30 s) : à appeler hors du fil principal.
 */
object WebTests {

    val KINDS = listOf("ha", "gladys", "mqtt", "immich", "music")

    class Result(val ok: Boolean, val message: String)

    /** (libellé, adresse) comme l'écran des réglages : locale puis externe selon l'accès choisi. */
    fun addresses(server: Prefs.Server): List<Pair<String, String>> {
        val list = ArrayList<Pair<String, String>>()
        if (server.access != Prefs.ACCESS_EXTERNAL && server.ip.isNotBlank()) {
            val implicit = (server.scheme == "http" && server.port == 80) || (server.scheme == "https" && server.port == 443)
            list.add(tr(R.string.server_access_local) to "${server.scheme}://${server.ip}" + if (implicit) "" else ":${server.port}")
        }
        if (server.access != Prefs.ACCESS_LOCAL && server.external.isNotBlank()) list.add(tr(R.string.server_access_external) to server.external)
        return list
    }

    fun run(context: Context, kind: String): Result {
        val prefs = Prefs(context)
        return try {
            when (kind) {
                "ha", "gladys" -> login(prefs, kind == "gladys")
                "mqtt" -> mqtt(prefs)
                "immich" -> immich(prefs)
                "music" -> {
                    val problem = MusicAssistantLogin.test(prefs, AutoLogin(prefs) {})
                    if (problem == null) Result(true, tr(if (prefs.musicUseHaLogin) R.string.music_test_ok_ha else R.string.music_test_ok_builtin))
                    else Result(false, tr(R.string.test_failed, problem))
                }
                else -> Result(false, "?")
            }
        } catch (e: Exception) {
            Result(false, tr(R.string.test_failed, e.message ?: e.javaClass.simpleName))
        }
    }

    /** Attend le résultat d'un test asynchrone (rappelé sur le fil principal). */
    private fun await(start: ((Boolean, String) -> Unit) -> Unit): Result {
        val latch = CountDownLatch(1)
        val answer = AtomicReference<Result>()
        start { ok, message -> answer.set(Result(ok, message)); latch.countDown() }
        if (!latch.await(30, TimeUnit.SECONDS)) return Result(false, tr(R.string.test_failed, tr(R.string.test_timeout)))
        return answer.get()
    }

    private fun login(prefs: Prefs, gladys: Boolean): Result {
        val server = if (gladys) prefs.gladys else prefs.ha
        val user = if (gladys) prefs.gladysUser else prefs.haUser
        val password = if (gladys) prefs.gladysPassword else prefs.haPassword
        val addresses = addresses(server)
        if (user.isBlank() || password.isEmpty() || addresses.isEmpty()) return Result(false, tr(R.string.autologin_test_missing))
        val tester = AutoLogin(prefs) {}
        var all = true
        val lines = ArrayList<String>()
        for ((name, address) in addresses) {
            val result = await { done -> tester.test(gladys, address, user, password) { problem -> done(problem == null, problem ?: "") } }
            all = all && result.ok
            lines.add("$name — $address\n" + if (result.ok) tr(R.string.autologin_test_ok) else tr(R.string.autologin_error, result.message))
        }
        return Result(all, lines.joinToString("\n\n"))
    }

    private fun mqtt(prefs: Prefs): Result {
        if (prefs.mqttHost.isBlank()) return Result(false, tr(R.string.error_mqtt_host))
        return await { done -> ConnectionTests.mqtt(prefs.mqttHost.trim(), prefs.mqttPort, prefs.mqttUser.trim(), prefs.mqttPassword, done) }
    }

    private fun immich(prefs: Prefs): Result {
        if (!prefs.immichEnabled) return Result(false, tr(R.string.photos_immich_off))
        if (prefs.immichUrl.isBlank() || prefs.immichKey.isBlank() || prefs.immichAlbum.isBlank()) return Result(false, tr(R.string.test_immich_missing))
        return await { done -> ConnectionTests.immich(prefs.immichUrl, prefs.immichKey, prefs.immichAlbum, done) }
    }
}
