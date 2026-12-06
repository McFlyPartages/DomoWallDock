package app.walldock

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/** Bouton « Music Assistant » du dock et adresse de son interface. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MusicAssistantTest {

    private lateinit var prefs: Prefs

    @Before fun setUp() {
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("walldock", Context.MODE_PRIVATE).edit().clear().commit()
        prefs = Prefs(app)
        prefs.pin = "1234"
    }

    @Test fun adresse() {
        assertEquals("", prefs.musicAssistantAddress)
        prefs.ha.ip = "192.168.1.10"
        assertEquals("http://192.168.1.10:8095", prefs.musicAssistantAddress)
        prefs.sendspinServerHost = "192.168.1.30"
        assertEquals("http://192.168.1.30:8095", prefs.musicAssistantAddress)
        prefs.musicAssistantUrl = " music.example.com "
        assertEquals("http://music.example.com", prefs.musicAssistantAddress)
        prefs.musicAssistantUrl = "https://music.example.com"
        assertEquals("https://music.example.com", prefs.musicAssistantAddress)
    }

    @Test fun boutonSeulementSiActive() {
        prefs.ha.ip = "192.168.1.10"
        assertFalse("Music Assistant" in dockLabels())
        prefs.sendspinEnabled = true
        assertTrue("Music Assistant" in dockLabels())
    }

    private fun dockLabels(): List<String> {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        ShadowLooper.idleMainLooper()
        // Vues masquées ignorées (le bandeau de l'écran Music Assistant porte le même nom)
        fun texts(view: View): List<String> = if (view.visibility != View.VISIBLE && view !is android.widget.HorizontalScrollView) emptyList() else when (view) {
            is TextView -> listOf(view.text.toString())
            is ViewGroup -> (0 until view.childCount).flatMap { texts(view.getChildAt(it)) }
            else -> emptyList()
        }
        return texts(activity.findViewById(android.R.id.content))
    }
}
