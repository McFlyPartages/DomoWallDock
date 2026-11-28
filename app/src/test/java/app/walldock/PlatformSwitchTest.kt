package app.walldock

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Raccourci du dock : bascule entre Home Assistant et Gladys quand les deux sont configurés. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlatformSwitchTest {

    private lateinit var prefs: Prefs

    @Before fun setUp() {
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("walldock", Context.MODE_PRIVATE).edit().clear().commit()
        AppState.platformOverride = null
        prefs = Prefs(app)
        prefs.platform = Prefs.PLATFORM_HA
        prefs.ha.ip = "192.168.80.2"
        prefs.haDashboard = "/lovelace/0"
        prefs.gladys.ip = "192.168.80.11"
        prefs.gladysDashboard = "/dashboard/salon"
    }

    @Test fun bascule() {
        assertTrue(prefs.bothConfigured)
        assertEquals("http://192.168.80.2:8123/lovelace/0", prefs.dashboardUrl)
        prefs.switchPlatform()
        assertTrue(prefs.isGladys)
        assertEquals("http://192.168.80.11/dashboard/salon", prefs.dashboardUrl)
        // Le réglage enregistré (plateforme du lancement) ne change pas
        assertEquals(Prefs.PLATFORM_HA, prefs.platform)
        prefs.switchPlatform()
        assertFalse(prefs.isGladys)
    }

    @Test fun uneSeulePlateforme() {
        prefs.gladys.ip = ""
        assertFalse(prefs.bothConfigured)
    }

    @Test fun verrouillageSuitLaPlateformeAffichee() {
        prefs.gladysDashboardLocked = true
        assertFalse(prefs.pageLocked)
        prefs.switchPlatform()
        assertTrue(prefs.pageLocked)
    }
}
