package app.walldock

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Réglages à distance : petit serveur HTTP qui sert une page web (assets/web/index.html) et
 * son API JSON, pour modifier depuis un ordinateur ou un téléphone les mêmes réglages que dans
 * l'appli.
 *
 * - `GET /` : la page (sans donnée) ;
 * - `GET /api/settings` : schéma et valeurs ; `POST /api/settings` : enregistre les champs envoyés.
 *
 * L'API demande le code d'accès en en-tête (`Authorization: Bearer …`) ; après 5 échecs depuis
 * une même adresse, elle se ferme 60 secondes. Désactivé par défaut ; réseau de confiance seulement
 * (HTTP sans chiffrement).
 */
class WebSettingsServer(
    private val context: Context,
    private val port: Int,
    private val token: () -> String,
) {

    private var socket: ServerSocket? = null
    private val pool = Executors.newCachedThreadPool { Thread(it, "walldock-web-http").apply { isDaemon = true } }
    private val clients = AtomicInteger(0)
    private val failures = ConcurrentHashMap<String, Pair<Int, Long>>()

    @Volatile
    var lastError: String? = null
        private set

    val isRunning: Boolean
        get() = socket?.isClosed == false

    /** Port réellement ouvert (utile quand [port] vaut 0 dans les tests). */
    val boundPort: Int
        get() = socket?.localPort ?: port

    @Synchronized
    fun start() {
        if (isRunning) return
        try {
            val server = ServerSocket()
            server.reuseAddress = true
            server.bind(InetSocketAddress(port))
            socket = server
            lastError = null
            Thread({ acceptLoop(server) }, "walldock-web-accept").apply { isDaemon = true }.start()
        } catch (e: Exception) {
            lastError = tr(R.string.port_in_use, port)
        }
    }

    @Synchronized
    fun stop() {
        try {
            socket?.close()
        } catch (e: Exception) {
            // déjà fermé
        }
        socket = null
    }

    private fun acceptLoop(server: ServerSocket) {
        while (!server.isClosed) {
            val client = try {
                server.accept()
            } catch (e: Exception) {
                break
            }
            if (clients.incrementAndGet() > MAX_CLIENTS) {
                clients.decrementAndGet()
                closeQuietly(client)
                continue
            }
            pool.execute {
                try {
                    handle(client)
                } catch (e: Exception) {
                    // client parti ou requête illisible
                } finally {
                    clients.decrementAndGet()
                    closeQuietly(client)
                }
            }
        }
    }

    private class Request(val method: String, val path: String, val headers: Map<String, String>, val body: ByteArray)

    private fun handle(client: Socket) {
        client.soTimeout = 10_000
        val out = BufferedOutputStream(client.getOutputStream(), 16 * 1024)
        val request = try {
            readRequest(client.getInputStream())
        } catch (e: TooLarge) {
            reply(out, 413, "text/plain", "413 Payload Too Large\n".toByteArray())
            return
        } ?: return
        val path = request.path.substringBefore('?')
        when {
            path == "/" || path == "/index.html" -> {
                if (request.method != "GET" && request.method != "HEAD") return reply(out, 405, "text/plain", "405\n".toByteArray())
                val page = context.assets.open("web/index.html").use { it.readBytes() }
                reply(out, 200, "text/html; charset=utf-8", page, head = request.method == "HEAD")
            }
            path == "/api/settings" -> api(out, client, request)
            path == "/api/test" -> test(out, client, request)
            path == "/api/update" -> update(out, client, request)
            else -> reply(out, 404, "text/plain", "404 Not Found\n".toByteArray())
        }
    }

    /** Vérifie le code d'accès (et le blocage après échecs) ; répond et renvoie faux sinon. */
    private fun authorized(out: OutputStream, client: Socket, request: Request): Boolean {
        val ip = client.inetAddress?.hostAddress ?: "?"
        if (blocked(ip)) {
            reply(out, 429, "application/json", error("too many attempts"), extra = "Retry-After: $LOCK_SECONDS\r\n")
            return false
        }
        val given = (request.headers["authorization"] ?: "").removePrefix("Bearer ").trim()
        val expected = token()
        if (expected.isEmpty() || !sameToken(given, expected)) {
            registerFailure(ip)
            reply(out, 401, "application/json", error("unauthorized"))
            return false
        }
        failures.remove(ip)
        return true
    }

    /**
     * GET /api/update : état de la mise à jour (texte, occupé, version installée).
     * POST /api/update {"action": "check" | "install"} : vérifie, ou vérifie puis installe s'il y a une nouvelle version.
     * Android demande toujours de confirmer l'installation sur l'écran de la tablette.
     */
    private fun update(out: OutputStream, client: Socket, request: Request) {
        if (!authorized(out, client, request)) return
        when (request.method) {
            "GET" -> {}
            "POST" -> {
                val action = try {
                    JSONObject(String(request.body, Charsets.UTF_8)).optString("action")
                } catch (e: Exception) {
                    return reply(out, 400, "application/json", error("invalid json"))
                }
                if (action != "check" && action != "install") return reply(out, 400, "application/json", error("unknown action"))
                Updater.check(context, install = action == "install")
            }
            else -> return reply(out, 405, "application/json", error("method not allowed"))
        }
        val body = JSONObject().put("ok", true).put("status", Updater.status).put("busy", Updater.isBusy).put("phase", Updater.phase).put("version", BuildConfig.VERSION_NAME)
        reply(out, 200, "application/json", body.toString().toByteArray())
    }

    /** POST /api/test {"kind": "ha|gladys|mqtt|immich|music"} : teste les réglages enregistrés. */
    private fun test(out: OutputStream, client: Socket, request: Request) {
        if (!authorized(out, client, request)) return
        if (request.method != "POST") return reply(out, 405, "application/json", error("method not allowed"))
        val kind = try {
            JSONObject(String(request.body, Charsets.UTF_8)).optString("kind")
        } catch (e: Exception) {
            return reply(out, 400, "application/json", error("invalid json"))
        }
        if (kind !in WebTests.KINDS) return reply(out, 400, "application/json", error("unknown test"))
        val result = WebTests.run(context, kind)
        reply(out, 200, "application/json", JSONObject().put("ok", result.ok).put("message", result.message).toString().toByteArray())
    }

    private fun api(out: OutputStream, client: Socket, request: Request) {
        if (!authorized(out, client, request)) return
        when (request.method) {
            "GET" -> reply(out, 200, "application/json", WebSettings.snapshot(context).toString().toByteArray())
            "POST" -> {
                val changes = try {
                    JSONObject(String(request.body, Charsets.UTF_8))
                } catch (e: Exception) {
                    return reply(out, 400, "application/json", error("invalid json"))
                }
                val result = try {
                    WebSettings.apply(context, changes)
                } catch (e: Exception) {
                    return reply(out, 500, "application/json", error("apply failed"))
                }
                val body = JSONObject().put("ok", result.ok)
                if (result.ok) {
                    body.put("changed", JSONArray(result.changed)).put("warnings", JSONArray(result.warnings))
                } else {
                    val errors = JSONObject()
                    result.errors.forEach { (id, message) -> errors.put(id, message) }
                    body.put("errors", errors)
                }
                reply(out, if (result.ok) 200 else 422, "application/json", body.toString().toByteArray())
            }
            else -> reply(out, 405, "application/json", error("method not allowed"))
        }
    }

    private fun error(message: String) = JSONObject().put("ok", false).put("error", message).toString().toByteArray()

    private fun blocked(ip: String): Boolean {
        val (count, since) = failures[ip] ?: return false
        if (System.currentTimeMillis() - since > LOCK_SECONDS * 1_000L) {
            failures.remove(ip)
            return false
        }
        return count >= MAX_FAILURES
    }

    private fun registerFailure(ip: String) {
        val now = System.currentTimeMillis()
        failures.compute(ip) { _, old ->
            if (old == null || now - old.second > LOCK_SECONDS * 1_000L) 1 to now else (old.first + 1) to old.second
        }
        // Table bornée : on oublie les plus anciennes
        if (failures.size > 500) failures.entries.removeAll { now - it.value.second > LOCK_SECONDS * 1_000L }
    }

    private class TooLarge : Exception()

    private fun readRequest(input: InputStream): Request? {
        val head = ByteArrayOutputStream()
        // Lecture octet par octet jusqu'à la ligne vide (le flux n'est pas tamponné : le corps suit)
        var last = 0
        while (true) {
            val c = input.read()
            if (c < 0) return null
            head.write(c)
            if (head.size() > MAX_HEADER_BYTES) throw TooLarge()
            last = (last shl 8 or c) and 0xFFFFFFFF.toInt()
            if (last == 0x0D0A0D0A) break
        }
        val lines = head.toString("ISO-8859-1").split("\r\n")
        val parts = lines.firstOrNull()?.split(' ') ?: return null
        if (parts.size < 2) return null
        val headers = HashMap<String, String>()
        for (line in lines.drop(1)) {
            val colon = line.indexOf(':')
            if (colon > 0) headers[line.substring(0, colon).trim().lowercase()] = line.substring(colon + 1).trim()
        }
        val length = headers["content-length"]?.toIntOrNull() ?: 0
        if (length < 0 || length > MAX_BODY_BYTES) throw TooLarge()
        val body = ByteArray(length)
        var read = 0
        while (read < length) {
            val n = input.read(body, read, length - read)
            if (n < 0) return null
            read += n
        }
        return Request(parts[0], parts[1], headers, body)
    }

    private fun reply(out: OutputStream, code: Int, type: String, body: ByteArray, head: Boolean = false, extra: String = "") {
        val text = when (code) {
            200 -> "OK"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            404 -> "Not Found"
            405 -> "Method Not Allowed"
            413 -> "Payload Too Large"
            422 -> "Unprocessable Entity"
            429 -> "Too Many Requests"
            else -> "Error"
        }
        out.write(
            ("HTTP/1.1 $code $text\r\nContent-Type: $type\r\nContent-Length: ${body.size}\r\n" +
                "Cache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\nX-Frame-Options: DENY\r\n" +
                "Referrer-Policy: no-referrer\r\n" +
                "Content-Security-Policy: default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; " +
                "connect-src 'self'; img-src 'self' data:; base-uri 'none'; form-action 'none'\r\n" +
                extra + "Connection: close\r\n\r\n").toByteArray()
        )
        if (!head) out.write(body)
        out.flush()
    }

    private fun sameToken(given: String, expected: String): Boolean =
        MessageDigest.isEqual(given.toByteArray(), expected.toByteArray())

    private fun closeQuietly(socket: Socket) {
        try {
            socket.close()
        } catch (e: Exception) {
            // déjà fermé
        }
    }

    companion object {
        const val DEFAULT_PORT = 8090
        private const val MAX_CLIENTS = 8
        private const val MAX_HEADER_BYTES = 16 * 1024
        private const val MAX_BODY_BYTES = 256 * 1024
        private const val MAX_FAILURES = 5
        private const val LOCK_SECONDS = 60

        const val MIN_TOKEN = 6

        /** Code choisi par l'utilisateur : 6 à 64 caractères, sans espace. */
        fun isValidToken(code: String) = code.length in MIN_TOKEN..64 && code.none { it.isWhitespace() }

        /** Code d'accès : 12 caractères tirés au hasard, sans ceux qui se confondent (0/O, 1/l/I). */
        fun newToken(): String {
            val alphabet = "abcdefghijkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789"
            val random = java.security.SecureRandom()
            return (1..12).map { alphabet[random.nextInt(alphabet.length)] }.joinToString("")
        }
    }
}
