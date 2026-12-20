package app.walldock

import android.content.Context
import org.robolectric.RuntimeEnvironment
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.HttpURLConnection
import java.net.URL

/** Réglages à distance : règles de validation, enregistrement et serveur HTTP (sur un port libre). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WebSettingsTest {

    private lateinit var context: Context
    private lateinit var prefs: Prefs
    private var server: WebSettingsServer? = null

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("walldock", Context.MODE_PRIVATE).edit().clear().commit()
        prefs = Prefs(context)
        prefs.pin = "1234"
        // Plateforme affichée (Home Assistant) complète, comme sur une tablette déjà configurée
        prefs.ha.access = Prefs.ACCESS_LOCAL
        prefs.ha.ip = "192.168.80.2"
        prefs.ha.port = 8123
    }

    @After
    fun tearDown() {
        server?.stop()
    }

    private fun json(vararg pairs: Pair<String, Any?>) = JSONObject().also { o -> pairs.forEach { o.put(it.first, it.second) } }

    @Test
    fun `le schema couvre les onglets et les secrets ne sortent jamais`() {
        prefs.haPassword = "secret-ha"
        val snapshot = WebSettings.snapshot(context)
        assertEquals(5, snapshot.getJSONArray("tabs").length())
        assertFalse(snapshot.toString().contains("secret-ha"))
        assertFalse(snapshot.toString().contains("1234"))
        assertTrue(snapshot.getJSONObject("secrets").getBoolean("ha_password"))
        assertTrue(snapshot.getJSONObject("secrets").getBoolean("pin"))
        assertFalse(snapshot.getJSONObject("values").has("pin"))
        // chaque champ du schéma a une valeur ou est secret
        val values = snapshot.getJSONObject("values")
        val secrets = snapshot.getJSONObject("secrets")
        for (t in 0 until snapshot.getJSONArray("tabs").length()) {
            val sections = snapshot.getJSONArray("tabs").getJSONObject(t).getJSONArray("sections")
            for (s in 0 until sections.length()) {
                val fields = sections.getJSONObject(s).getJSONArray("fields")
                for (f in 0 until fields.length()) {
                    val id = fields.getJSONObject(f).getString("id")
                    // Un bouton de test n'a pas de valeur
                    if (fields.getJSONObject(f).getString("kind") == "test") continue
                    assertTrue("champ sans valeur : $id", values.has(id) || secrets.has(id))
                }
            }
        }
    }

    @Test
    fun `un changement valide est enregistre et normalise`() {
        val result = WebSettings.apply(context, json("return_seconds" to 200, "schedule_sleep" to "23h30", "zoom" to "120", "screensaver_enabled" to true))
        assertTrue(result.errors.toString(), result.ok)
        val fresh = Prefs(context)
        assertEquals(200, fresh.returnSeconds)
        assertEquals("23:30", fresh.sleepTime)
        assertEquals(120, fresh.zoom)
        assertTrue(fresh.screensaverEnabled)
    }

    @Test
    fun `un refus n'enregistre rien du tout`() {
        val result = WebSettings.apply(context, json("zoom" to 130, "mqtt_enabled" to true))
        assertFalse(result.ok)
        assertTrue(result.errors.containsKey("mqtt_host"))
        assertEquals(100, Prefs(context).zoom)
        assertFalse(Prefs(context).mqttEnabled)
    }

    @Test
    fun `hors limites, mauvais type et champ inconnu sont refuses`() {
        val result = WebSettings.apply(context, json("zoom" to 500, "return_seconds" to "abc", "schedule_sleep" to "25:00", "nope" to 1, "handle_position" to "ailleurs"))
        assertFalse(result.ok)
        assertEquals(setOf("zoom", "return_seconds", "schedule_sleep", "nope", "handle_position"), result.errors.keys)
    }

    @Test
    fun `la charge demande MQTT et des seuils d'au moins 10 points`() {
        assertTrue(WebSettings.apply(context, json("charge_enabled" to true)).errors.containsKey("charge_enabled"))
        val bad = WebSettings.apply(context, json("mqtt_enabled" to true, "mqtt_host" to "10.0.0.5", "charge_enabled" to true, "charge_low" to 50, "charge_high" to 55))
        assertTrue(bad.errors.containsKey("charge_high"))
        val ok = WebSettings.apply(context, json("mqtt_enabled" to true, "mqtt_host" to "10.0.0.5", "charge_enabled" to true, "charge_low" to 30, "charge_high" to 80))
        assertTrue(ok.errors.toString(), ok.ok)
        assertEquals("10.0.0.5", Prefs(context).mqttHost)
    }

    @Test
    fun `les adresses de serveur sont verifiees comme dans l'appli`() {
        val bad = WebSettings.apply(context, json("ha_ip" to "192.168.80", "ha_access" to "local"))
        assertTrue(bad.errors.containsKey("ha_ip"))
        val ext = WebSettings.apply(context, json("ha_access" to "external", "ha_external" to "http://ha.exemple.fr"))
        assertTrue(ext.errors.containsKey("ha_external"))
        val ok = WebSettings.apply(context, json("ha_access" to "local", "ha_ip" to "192.168.80.2", "ha_port" to 8123, "ha_scheme" to "http"))
        assertTrue(ok.errors.toString(), ok.ok)
        assertEquals("http://192.168.80.2:8123", Prefs(context).haUrl)
    }

    @Test
    fun `un secret absent de la requete reste, un secret vide est efface`() {
        prefs.mqttPassword = "motdepasse"
        assertTrue(WebSettings.apply(context, json("zoom" to 110)).ok)
        assertEquals("motdepasse", Prefs(context).mqttPassword)
        assertTrue(WebSettings.apply(context, json("mqtt_password" to "")).ok)
        assertEquals("", Prefs(context).mqttPassword)
        assertTrue(WebSettings.apply(context, json("pin" to "12")).errors.containsKey("pin"))
        assertEquals("1234", Prefs(context).pin)
    }

    @Test
    fun `chemin Gladys, plein ecran et verrouillage`() {
        prefs.platform = Prefs.PLATFORM_GLADYS
        prefs.gladys.ip = "192.168.80.11"
        prefs.gladys.port = 80
        val lock = WebSettings.apply(context, json("gladys_locked" to true))
        assertTrue(lock.errors.containsKey("gladys_dashboard"))
        val ok = WebSettings.apply(context, json("gladys_dashboard" to "/dashboard/salon", "gladys_fullscreen" to true, "gladys_locked" to true))
        assertTrue(ok.errors.toString(), ok.ok)
        assertEquals("/dashboard/salon?fullscreen=force", Prefs(context).gladysDashboard)
        // changer le chemin garde le plein écran
        assertTrue(WebSettings.apply(context, json("gladys_dashboard" to "/dashboard/cuisine")).ok)
        assertEquals("/dashboard/cuisine?fullscreen=force", Prefs(context).gladysDashboard)
        assertTrue(WebSettings.apply(context, json("gladys_fullscreen" to false)).ok)
        assertEquals("/dashboard/cuisine", Prefs(context).gladysDashboard)
        assertTrue(WebSettings.apply(context, json("gladys_allowed" to JSONArray(listOf("/dashboard/a", "", " /dashboard/b ")))).ok)
        assertEquals(listOf("/dashboard/a", "/dashboard/b"), Prefs(context).gladysAllowedDashboards)
    }

    @Test
    fun `les reveils se remplacent par la liste envoyee`() {
        val list = JSONArray().put(json("id" to "", "time" to "07:30", "days" to 31, "label" to "Semaine", "enabled" to true, "sunrise" to true))
            .put(json("id" to "", "time" to "06:00", "days" to 0, "label" to "", "enabled" to false, "sunrise" to false))
        assertTrue(WebSettings.apply(context, json("alarms" to list)).ok)
        val saved = Alarms.list(context)
        assertEquals(listOf("06:00", "07:30"), saved.map { it.time })
        assertEquals("Semaine", saved[1].label)
        assertTrue(saved[1].sunrise)
        val bad = WebSettings.apply(context, json("alarms" to JSONArray().put(json("time" to "99:99"))))
        assertFalse(bad.ok)
        assertEquals(2, Alarms.list(context).size)
    }

    @Test
    fun `la liste du dock ignore les applis inconnues`() {
        val result = WebSettings.apply(context, json("dock_apps" to JSONArray(listOf("com.inconnue.app"))))
        assertTrue(result.ok)
        assertEquals(emptyList<String>(), Prefs(context).dockApps)
    }

    // ------------------------------------------------------------------ serveur HTTP

    private fun start(): Int {
        val s = WebSettingsServer(context, 0) { "codeSecret99" }
        s.start()
        server = s
        return s.boundPort
    }

    /**
     * Le test tourne sur le fil principal de Robolectric : l'enregistrement du serveur y est posté.
     * La requête part donc d'un autre fil, pendant que celui-ci fait tourner la boucle principale.
     */
    private fun call(port: Int, method: String, path: String, token: String? = null, body: String? = null): Pair<Int, String> {
        val pool = java.util.concurrent.Executors.newSingleThreadExecutor()
        try {
            val future = pool.submit<Pair<Int, String>> { rawCall(port, method, path, token, body) }
            val deadline = System.currentTimeMillis() + 20_000
            while (!future.isDone && System.currentTimeMillis() < deadline) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                Thread.sleep(5)
            }
            return future.get(1, java.util.concurrent.TimeUnit.SECONDS)
        } finally {
            pool.shutdownNow()
        }
    }

    private fun rawCall(port: Int, method: String, path: String, token: String?, body: String?): Pair<Int, String> {
        val c = URL("http://127.0.0.1:$port$path").openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 5_000
        c.readTimeout = 10_000
        token?.let { c.setRequestProperty("Authorization", "Bearer $it") }
        if (body != null) {
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(body.toByteArray()) }
        }
        val code = c.responseCode
        val text = (if (code < 400) c.inputStream else c.errorStream)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
        return code to text
    }

    @Test
    fun `la page est servie sans code, l'API demande le code`() {
        val port = start()
        val page = call(port, "GET", "/")
        assertEquals(200, page.first)
        assertTrue(page.second.contains("DomoWallDock"))
        assertFalse(page.second.contains("codeSecret99"))
        assertEquals(401, call(port, "GET", "/api/settings").first)
        assertEquals(401, call(port, "GET", "/api/settings", "mauvais").first)
        assertEquals(404, call(port, "GET", "/autre").first)
        val ok = call(port, "GET", "/api/settings", "codeSecret99")
        assertEquals(200, ok.first)
        assertEquals(5, JSONObject(ok.second).getJSONArray("tabs").length())
    }

    @Test
    fun `enregistrement par POST, refus en 422`() {
        val port = start()
        val saved = call(port, "POST", "/api/settings", "codeSecret99", """{"zoom": 140}""")
        assertEquals(200, saved.first)
        assertEquals(140, Prefs(context).zoom)
        val refused = call(port, "POST", "/api/settings", "codeSecret99", """{"zoom": 9}""")
        assertEquals(422, refused.first)
        assertTrue(JSONObject(refused.second).getJSONObject("errors").has("zoom"))
        assertEquals(140, Prefs(context).zoom)
        assertEquals(400, call(port, "POST", "/api/settings", "codeSecret99", "pas du json").first)
        assertEquals(401, call(port, "POST", "/api/settings", null, """{"zoom": 90}""").first)
        assertEquals(140, Prefs(context).zoom)
    }

    @Test
    fun `apres 5 echecs l'API se ferme meme avec le bon code`() {
        val port = start()
        repeat(5) { assertEquals(401, call(port, "GET", "/api/settings", "faux$it").first) }
        assertEquals(429, call(port, "GET", "/api/settings", "codeSecret99").first)
        // la page reste accessible
        assertEquals(200, call(port, "GET", "/").first)
    }

    @Test
    fun `le code d'acces n'est jamais dans une sauvegarde`() {
        prefs.webToken = "unCodeTresSecret"
        val file = java.io.File.createTempFile("backup", ".json")
        assertTrue(SettingsBackup.write(context, android.net.Uri.fromFile(file)))
        assertFalse(file.readText().contains("unCodeTresSecret"))
        file.delete()
    }

    @Test
    fun `un code d'acces choisi doit faire 6 a 64 caracteres sans espace`() {
        assertTrue(WebSettingsServer.isValidToken("maison"))
        assertTrue(WebSettingsServer.isValidToken(WebSettingsServer.newToken()))
        assertFalse(WebSettingsServer.isValidToken("12345"))
        assertFalse(WebSettingsServer.isValidToken("mon code"))
        assertFalse(WebSettingsServer.isValidToken("x".repeat(65)))
    }

    @Test
    fun testButtonsAreInTheSchemaAndCannotBeWritten() {
        val port = start()
        val snapshot = JSONObject(call(port, "GET", "/api/settings", "codeSecret99").second)
        val kinds = ArrayList<String>()
        val tabs = snapshot.getJSONArray("tabs")
        for (t in 0 until tabs.length()) {
            val sections = tabs.getJSONObject(t).getJSONArray("sections")
            for (s in 0 until sections.length()) {
                val fields = sections.getJSONObject(s).getJSONArray("fields")
                for (k in 0 until fields.length()) fields.getJSONObject(k).let { if (it.getString("kind") == "test") kinds.add(it.getString("hint")) }
            }
        }
        assertEquals(listOf("ha", "gladys", "mqtt", "immich", "music").sorted(), kinds.sorted())
        // Un client ne peut pas « écrire » un bouton
        assertEquals(422, call(port, "POST", "/api/settings", "codeSecret99", """{"test_ha": true}""").first)
    }

    @Test
    fun testEndpointNeedsTheCodeAndAKnownKind() {
        val port = start()
        assertEquals(401, call(port, "POST", "/api/test", null, """{"kind":"mqtt"}""").first)
        assertEquals(400, call(port, "POST", "/api/test", "codeSecret99", """{"kind":"autre"}""").first)
        assertEquals(405, call(port, "GET", "/api/test", "codeSecret99").first)
    }

    @Test
    fun testsReportMissingSettings() {
        val port = start()
        for (kind in listOf("mqtt", "immich", "gladys", "music")) {
            val (code, body) = call(port, "POST", "/api/test", "codeSecret99", """{"kind":"$kind"}""")
            assertEquals(kind, 200, code)
            val json = JSONObject(body)
            assertFalse("$kind : $body", json.getBoolean("ok"))
            assertTrue(json.getString("message").isNotBlank())
        }
    }

    @Test
    fun addressesFollowTheChosenAccess() {
        prefs.ha.access = Prefs.ACCESS_BOTH
        prefs.ha.external = "https://ha.exemple.fr"
        assertEquals(listOf("http://192.168.80.2:8123", "https://ha.exemple.fr"), WebTests.addresses(prefs.ha).map { it.second })
        prefs.ha.access = Prefs.ACCESS_EXTERNAL
        assertEquals(listOf("https://ha.exemple.fr"), WebTests.addresses(prefs.ha).map { it.second })
    }

    @Test
    fun photoSlotsAreSavedAsAWholeList() {
        val port = start()
        val body = """{"photo_slots":[{"days":["1","2"],"from":"7:00","to":"9:30"},{"days":["7"],"from":"18:00","to":"23:00"}],"photo_schedule":true}"""
        assertEquals(200, call(port, "POST", "/api/settings", "codeSecret99", body).first)
        assertEquals(listOf(PhotoSchedule.Slot(listOf("1", "2"), "07:00", "09:30"), PhotoSchedule.Slot(listOf("7"), "18:00", "23:00")), prefs.photoSlots)
        assertTrue(prefs.photoScheduleEnabled)
        val snapshot = JSONObject(call(port, "GET", "/api/settings", "codeSecret99").second)
        assertEquals(2, snapshot.getJSONArray("photoSlots").length())
        assertEquals("18:00", snapshot.getJSONArray("photoSlots").getJSONObject(1).getString("from"))
    }

    @Test
    fun badPhotoSlotsAreRefusedAndNothingIsWritten() {
        val port = start()
        val before = prefs.photoSlots
        for (bad in listOf("""[{"days":[],"from":"07:00","to":"09:00"}]""", """[{"days":["9"],"from":"07:00","to":"09:00"}]""", """[{"days":["1"],"from":"7h","to":"zz"}]""")) {
            val (code, answer) = call(port, "POST", "/api/settings", "codeSecret99", """{"photo_slots":$bad,"photo_schedule":true}""")
            assertEquals(answer, 422, code)
        }
        assertEquals(before, prefs.photoSlots)
        assertFalse(prefs.photoScheduleEnabled)
    }

    @Test
    fun pageLinksToSocialNetworksAndDonations() {
        val port = start()
        val page = call(port, "GET", "/").second
        for (url in listOf("https://mcflypartages.fr", "https://mastodon.social/@McFlyPartages", "https://www.facebook.com/McFlyPartages",
            "https://x.com/McFlyPartages", "https://fr.tipeee.com/mcflypartages", "https://ko-fi.com/mcflypartages")) {
            assertTrue(url, page.contains("href=\"$url\""))
        }
        assertTrue(page.contains("noopener"))
        // Boutons de la barre : des icônes, avec leur nom en infobulle
        assertTrue(page.contains("Récupérer les réglages de la tablette"))
        assertTrue(page.contains("""<button class="icon" id="reload" """.trim()))
    }

    @Test
    fun updateEndpointNeedsTheCodeAndKnowsOnlyTwoActions() {
        val port = start()
        assertEquals(401, call(port, "GET", "/api/update").first)
        assertEquals(401, call(port, "POST", "/api/update", null, """{"action":"check"}""").first)
        assertEquals(400, call(port, "POST", "/api/update", "codeSecret99", """{"action":"format"}""").first)
        assertEquals(405, call(port, "PUT", "/api/update", "codeSecret99").first)
        val (code, body) = call(port, "GET", "/api/update", "codeSecret99")
        assertEquals(200, code)
        val json = JSONObject(body)
        assertTrue(json.getBoolean("ok"))
        assertEquals(BuildConfig.VERSION_NAME, json.getString("version"))
        assertTrue(json.getString("status").isNotBlank())
        assertTrue(json.getString("phase").isNotBlank())
    }

    @Test
    fun updateSectionIsInTheSchema() {
        val snapshot = JSONObject(call(start(), "GET", "/api/settings", "codeSecret99").second)
        val tabs = snapshot.getJSONArray("tabs")
        var found = false
        for (t in 0 until tabs.length()) {
            val sections = tabs.getJSONObject(t).getJSONArray("sections")
            for (s in 0 until sections.length()) if (sections.getJSONObject(s).optString("custom") == "update") found = true
        }
        assertTrue(found)
        assertTrue(snapshot.getJSONObject("labels").getString("updateInstall").isNotBlank())
    }
}
