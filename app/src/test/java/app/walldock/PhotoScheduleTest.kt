package app.walldock

import android.content.Context
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Créneaux de l'écran de veille photos et connexion automatique à Music Assistant. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PhotoScheduleTest {

    private lateinit var prefs: Prefs

    @Before fun setUp() {
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("walldock", Context.MODE_PRIVATE).edit().clear().commit()
        prefs = Prefs(app)
    }

    private fun min(h: Int, m: Int = 0) = h * 60 + m
    private val weekdays = listOf("1", "2", "3", "4", "5")

    @Test fun daytimeWindowOnChosenDays() {
        assertTrue(PhotoSchedule.isActive(weekdays, "08:00", "22:00", 3, min(12)))
        assertFalse(PhotoSchedule.isActive(weekdays, "08:00", "22:00", 3, min(7, 59)))
        assertFalse(PhotoSchedule.isActive(weekdays, "08:00", "22:00", 3, min(22)))
        assertFalse(PhotoSchedule.isActive(weekdays, "08:00", "22:00", 6, min(12)))
    }

    @Test fun windowCrossingMidnightBelongsToItsStartDay() {
        val days = listOf("5") // vendredi
        assertTrue(PhotoSchedule.isActive(days, "20:00", "02:00", 5, min(23)))
        assertTrue(PhotoSchedule.isActive(days, "20:00", "02:00", 6, min(1)))
        assertFalse(PhotoSchedule.isActive(days, "20:00", "02:00", 5, min(1)))
        assertFalse(PhotoSchedule.isActive(days, "20:00", "02:00", 6, min(23)))
        // dimanche (7) → lundi (1)
        assertTrue(PhotoSchedule.isActive(listOf("7"), "20:00", "02:00", 1, min(1)))
    }

    @Test fun timesAreParsedLeniently() {
        assertEquals(510, PhotoSchedule.minutes("8h30"))
        assertEquals(510, PhotoSchedule.minutes("08:30"))
        assertNull(PhotoSchedule.minutes("25:00"))
        assertNull(PhotoSchedule.minutes("abc"))
    }

    @Test fun disabledScheduleAlwaysAllows() {
        assertTrue(PhotoSchedule.allowedNow(prefs))
    }

    @Test fun enabledScheduleUsesCalendar() {
        prefs.photoScheduleEnabled = true
        prefs.photoSlots = listOf(PhotoSchedule.Slot(listOf("1"), "08:00", "22:00")) // lundi
        fun at(year: Int, month: Int, day: Int, h: Int) = java.util.Calendar.getInstance().apply { set(year, month, day, h, 0, 0) }
        assertTrue(PhotoSchedule.allowedNow(prefs, at(2026, java.util.Calendar.DECEMBER, 14, 10))) // lundi
        assertFalse(PhotoSchedule.allowedNow(prefs, at(2026, java.util.Calendar.DECEMBER, 15, 10))) // mardi
        assertFalse(PhotoSchedule.allowedNow(prefs, at(2026, java.util.Calendar.DECEMBER, 14, 23)))
    }

    @Test fun dayNamesCoverTheWeekStartingMonday() {
        val names = PhotoSchedule.dayNames(java.util.Locale.FRENCH)
        assertEquals(listOf("1", "2", "3", "4", "5", "6", "7"), names.map { it.first })
        assertTrue(names[0].second.startsWith("lun"))
        assertTrue(names[6].second.startsWith("dim"))
    }

    @Test fun severalSlotsAreAnyOf() {
        val slots = listOf(
            PhotoSchedule.Slot(listOf("1", "2", "3", "4", "5"), "07:00", "09:00"),   // semaine, matin
            PhotoSchedule.Slot(listOf("1", "2", "3", "4", "5"), "18:00", "22:00"),   // semaine, soir
            PhotoSchedule.Slot(listOf("6", "7"), "10:00", "23:00"),                  // week-end
        )
        assertTrue(PhotoSchedule.isActive(slots, 2, min(8)))
        assertFalse(PhotoSchedule.isActive(slots, 2, min(12)))
        assertTrue(PhotoSchedule.isActive(slots, 2, min(19)))
        assertFalse(PhotoSchedule.isActive(slots, 6, min(9)))
        assertTrue(PhotoSchedule.isActive(slots, 6, min(12)))
        assertTrue("liste vide : pas de limite", PhotoSchedule.isActive(emptyList(), 3, min(3)))
    }

    @Test fun slotsAreStoredAndReadBack() {
        prefs.photoSlots = listOf(PhotoSchedule.Slot(listOf("7", "1", "1"), "08:00", "12:00"), PhotoSchedule.Slot(listOf("3"), "20:00", "02:00"))
        // les jours sont triés, dédoublonnés : lus tels quels après un aller-retour
        assertEquals(listOf("1", "7"), PhotoSchedule.slotsFromJson(PhotoSchedule.slotsToJson(prefs.photoSlots)).first().days.sorted())
        assertEquals(2, prefs.photoSlots.size)
        assertEquals("20:00", prefs.photoSlots[1].from)
    }

    @Test fun unreadableSlotsAreDropped() {
        val json = """[{"days":[],"from":"08:00","to":"09:00"},{"days":["1"],"from":"25:00","to":"09:00"},{"days":["2","x"],"from":"8h30","to":"9:00"}]"""
        val slots = PhotoSchedule.slotsFromJson(json)
        assertEquals(1, slots.size)
        assertEquals(listOf("2"), slots[0].days)
        assertEquals(emptyList<PhotoSchedule.Slot>(), PhotoSchedule.slotsFromJson("pas du json"))
    }

    @Test fun theOldSingleSlotIsTakenOver() {
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("walldock", Context.MODE_PRIVATE).edit()
            .putString("photo_days", "1,2,3").putString("photo_from", "09:00").putString("photo_to", "17:30").commit()
        assertEquals(listOf(PhotoSchedule.Slot(listOf("1", "2", "3"), "09:00", "17:30")), Prefs(app).photoSlots)
        // une fois la nouvelle liste écrite, l'ancienne n'est plus lue
        Prefs(app).photoSlots = emptyList()
        assertEquals(emptyList<PhotoSchedule.Slot>(), Prefs(app).photoSlots)
    }

    @Test fun defaultWithoutAnySetting() {
        assertEquals(listOf(PhotoSchedule.DEFAULT_SLOT), prefs.photoSlots)
    }

    @Test fun musicLoginUsesHomeAssistantOrOwnCredentials() {
        prefs.haUser = "anthony"; prefs.haPassword = "ha-secret"
        prefs.musicUser = "ma-user"; prefs.musicPassword = "ma-secret"
        assertTrue(prefs.musicUseHaLogin)
        assertEquals("anthony", prefs.musicLoginUser)
        assertEquals("ha-secret", prefs.musicLoginPassword)
        prefs.musicUseHaLogin = false
        assertEquals("ma-user", prefs.musicLoginUser)
        assertEquals("ma-secret", prefs.musicLoginPassword)
    }

    @Test fun musicLoginRequestAndAnswer() {
        val body = JSONObject(MusicAssistantLogin.requestBody("a\"b", "p"))
        assertEquals("builtin", body.getString("provider_id"))
        assertEquals("a\"b", body.getJSONObject("credentials").getString("username"))
        assertEquals("p", body.getJSONObject("credentials").getString("password"))
        assertEquals("abc.def", MusicAssistantLogin.parseToken("""{"success": true, "token": "abc.def", "user": {}}"""))
        try {
            MusicAssistantLogin.parseToken("""{"success": false, "error": "Invalid username or password"}""")
            throw AssertionError("aurait dû échouer")
        } catch (e: IllegalStateException) {
            assertEquals("Invalid username or password", e.message)
        }
    }

    @Test fun homeAssistantAuthorizationRedirect() {
        val url = "https://ha.exemple.fr/auth/authorize?client_id=http%3A//192.168.80.2%3A8095" +
            "&redirect_uri=http%3A//192.168.80.2%3A8095/auth/callback%3Fprovider_id%3Dhomeassistant&state=w.abc-_&code_challenge=x"
        val params = MusicAssistantLogin.authorizationParams(url)
        assertEquals("http://192.168.80.2:8095", params["client_id"])
        assertEquals("http://192.168.80.2:8095/auth/callback?provider_id=homeassistant", params["redirect_uri"])
        assertEquals("w.abc-_", params["state"])
        assertEquals(
            "http://192.168.80.2:8095/auth/callback?provider_id=homeassistant&code=c%2Bd&state=w.abc-_",
            MusicAssistantLogin.callbackUrl(params["redirect_uri"]!!, "c+d", params["state"]!!)
        )
        assertEquals("http://x/cb?code=1&state=2", MusicAssistantLogin.callbackUrl("http://x/cb", "1", "2"))
    }

    @Test fun screenFollowsTheSlotsOnlyOnTransitions() {
        assertEquals(null, PhotoSchedule.screenChange(null, true))   // premier passage : on ne touche à rien
        assertEquals(null, PhotoSchedule.screenChange(null, false))
        assertEquals(null, PhotoSchedule.screenChange(true, true))
        assertEquals(null, PhotoSchedule.screenChange(false, false))
        assertEquals(true, PhotoSchedule.screenChange(false, true))  // début d'un créneau : écran allumé
        assertEquals(false, PhotoSchedule.screenChange(true, false)) // fin d'un créneau : écran éteint
    }

    @Test fun screenIsControlledOnlyWhenBothOptionsAreOn() {
        assertFalse(PhotoSchedule.controlsScreen(prefs))
        prefs.photoScreenOffOutside = true
        assertFalse("sans créneaux activés", PhotoSchedule.controlsScreen(prefs))
        prefs.photoScheduleEnabled = true
        assertTrue(PhotoSchedule.controlsScreen(prefs))
    }

    @Test fun immichCanBeSwitchedOffWithoutLosingItsSettings() {
        prefs.immichUrl = "http://192.168.40.6:2283"; prefs.immichKey = "cle"; prefs.immichAlbum = "bf54afef-04bf-4645-ae8a-89611949fef7"
        assertTrue("activé par défaut", prefs.immichEnabled)
        assertTrue(prefs.immichReady)
        prefs.immichEnabled = false
        assertFalse(prefs.immichReady)
        assertEquals("cle", prefs.immichKey)
        assertEquals("http://192.168.40.6:2283", prefs.immichUrl)
        prefs.immichEnabled = true
        assertTrue(prefs.immichReady)
        prefs.immichKey = ""
        assertFalse("clé manquante", prefs.immichReady)
    }
}
