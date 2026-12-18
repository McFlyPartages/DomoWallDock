package app.walldock

import org.junit.Before
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StandbyScreenTest {
    private lateinit var prefs: Prefs

    @Before
    fun setUp() {
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("walldock", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        prefs = Prefs(app)
    }

    @Test
    fun standbyKeepsAndroidAwakeByDefault() {
        assertTrue(prefs.holdsScreen(screenOn = true))
        assertTrue(prefs.holdsScreen(screenOn = false))
    }

    @Test
    fun androidMaySleepInStandbyWhenUnchecked() {
        prefs.standbyStayAwake = false
        assertTrue(prefs.holdsScreen(screenOn = true))
        assertFalse(prefs.holdsScreen(screenOn = false))
    }

    @Test
    fun neverHeldWhenKeepScreenOnIsOff() {
        prefs.keepScreenOn = false
        assertFalse(prefs.holdsScreen(screenOn = true))
        assertFalse(prefs.holdsScreen(screenOn = false))
    }

    @Test
    fun standbyBrightnessIsZeroOnlyOnRequest() {
        assertEquals(0.01f, prefs.standbyBrightness, 0f)
        prefs.standbyZeroBrightness = true
        assertEquals(0f, prefs.standbyBrightness, 0f)
    }
}
