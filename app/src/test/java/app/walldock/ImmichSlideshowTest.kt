package app.walldock

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.widget.FrameLayout
import android.widget.ImageView
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.ByteArrayOutputStream
import java.net.ServerSocket
import kotlin.concurrent.thread

/** Diaporama Immich contre un faux serveur (API d'Immich 3) : ce qui s'affiche, ce qui est signalé. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class ImmichSlideshowTest {

    private val albumId = "bf54afef-04bf-4645-ae8a-89611949fef7"
    private lateinit var server: ServerSocket
    private lateinit var prefs: Prefs
    private var albumWithAssets = true
    private val requests = java.util.Collections.synchronizedList(ArrayList<String>())

    private fun jpeg(): ByteArray {
        val bitmap = Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.RED)
        return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
    }

    @Before fun setUp() {
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("walldock", Context.MODE_PRIVATE).edit().clear().commit()
        prefs = Prefs(app)
        server = ServerSocket(0, 50, java.net.InetAddress.getByName("127.0.0.1"))
        thread(isDaemon = true) {
            while (!server.isClosed) {
                val socket = try { server.accept() } catch (e: Exception) { break }
                thread(isDaemon = true) { socket.use { handle(it) } }
            }
        }
        prefs.immichUrl = "http://127.0.0.1:${server.localPort}"
        prefs.immichKey = "cle"
        // Lien complet de l'album, comme copié dans le navigateur
        prefs.immichAlbum = "http://192.168.40.6:2283/albums/$albumId"
        prefs.photoSeconds = 3
    }

    @After fun tearDown() = server.close()

    private fun handle(socket: java.net.Socket) {
        val reader = socket.getInputStream().bufferedReader()
        val request = reader.readLine() ?: return
        val headers = HashMap<String, String>()
        while (true) {
            val line = reader.readLine() ?: break
            if (line.isEmpty()) break
            headers[line.substringBefore(':').lowercase()] = line.substringAfter(':').trim()
        }
        headers["content-length"]?.toIntOrNull()?.let { n -> val buf = CharArray(n); var read = 0; while (read < n) { val r = reader.read(buf, read, n - read); if (r < 0) break; read += r } }
        val (method, uri) = request.split(' ').let { it[0] to it[1] }
        requests.add("$method $uri")
        val path = uri.substringBefore('?')
        fun send(code: Int, type: String, body: ByteArray) {
            val head = "HTTP/1.1 $code X\r\nContent-Type: $type\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
            socket.getOutputStream().apply { write(head.toByteArray()); write(body); flush() }
        }
        when {
            headers["x-api-key"] != "cle" -> send(401, "application/json", """{"message":"Invalid API key"}""".toByteArray())
            path == "/api/albums/$albumId" ->
                send(200, "application/json", (if (albumWithAssets)
                    """{"id":"$albumId","albumName":"Test","assetCount":2,"assets":[{"id":"a1","type":"IMAGE"},{"id":"v1","type":"VIDEO"},{"id":"a2","type":"IMAGE"}]}"""
                else """{"id":"$albumId","albumName":"Test","assetCount":2}""").toByteArray())
            path == "/api/search/metadata" ->
                send(200, "application/json", """{"albums":{"total":0,"count":0,"items":[],"facets":[]},"assets":{"total":2,"count":2,"items":[{"id":"a1","type":"IMAGE"},{"id":"a2","type":"IMAGE"}],"facets":[],"nextPage":null}}""".toByteArray())
            path.startsWith("/api/assets/") && path.endsWith("/thumbnail") -> send(200, "image/jpeg", jpeg())
            else -> send(404, "application/json", "{}".toByteArray())
        }
    }

    private fun runSlideshow(): Pair<FrameLayout, PhotoSlideshow> {
        val container = FrameLayout(RuntimeEnvironment.getApplication())
        container.layout(0, 0, 800, 600)
        val slideshow = PhotoSlideshow(RuntimeEnvironment.getApplication(), container)
        slideshow.start()
        val end = System.currentTimeMillis() + 8_000
        while (System.currentTimeMillis() < end) {
            Thread.sleep(100)
            ShadowLooper.idleMainLooper()
            if (shownImage(container) != null) break
        }
        return container to slideshow
    }

    private fun shownImage(container: FrameLayout): Any? {
        val layer = container.getChildAt(0) as? FrameLayout ?: return null
        return (0 until layer.childCount).map { layer.getChildAt(it) }.filterIsInstance<ImageView>().firstNotNullOfOrNull { it.drawable }
    }

    @Test fun albumWithAssetsShowsAPhoto() {
        albumWithAssets = true
        val (container, slideshow) = runSlideshow()
        assertNotNull("aucune image affichée ; requêtes : $requests", shownImage(container))
        assertEquals(true, requests.none { it.contains("/v1/") })
        slideshow.stop()
    }

    @Test fun albumWithoutAssetsUsesSearch() {
        albumWithAssets = false
        val (container, slideshow) = runSlideshow()
        assertNotNull("aucune image affichée ; requêtes : $requests", shownImage(container))
        slideshow.stop()
    }

    @Test fun theSlideshowKeepsGoingPastFifteenPhotos() {
        albumWithAssets = true
        val (container, slideshow) = runSlideshow()
        assertNotNull(shownImage(container))
        // 60 photos de suite (3 s chacune) : le diaporama ne doit ni s'arrêter ni vider l'écran
        repeat(60) {
            ShadowLooper.idleMainLooper(4, java.util.concurrent.TimeUnit.SECONDS)
            Thread.sleep(40)
            ShadowLooper.idleMainLooper()
        }
        val thumbnails = requests.count { it.contains("/thumbnail") }
        assertEquals(true, slideshow.isRunning)
        assertNotNull("écran vide après $thumbnails photos", shownImage(container))
        assertEquals("photos chargées : $thumbnails", true, thumbnails >= 40)
        slideshow.stop()
    }
}
