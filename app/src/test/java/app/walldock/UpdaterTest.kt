package app.walldock

import android.content.Context
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Choix de la release GitHub à installer, et case de mise à jour automatique. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UpdaterTest {

    private fun rel(tag: String, apk: Boolean = true, draft: Boolean = false) =
        """{"tag_name":"$tag","draft":$draft,"prerelease":true,"assets":[""" +
            (if (apk) """{"name":"DomoWallDock-$tag.apk","browser_download_url":"https://x/$tag.apk"}""" else "") + "]}"

    private val releases = JSONArray(
        "[" + listOf(
            rel("v0.27.0"), rel("v0.28.0-android7"), rel("v0.28.0"), rel("v0.29.0-beta1"),
            rel("v0.30.0", apk = false), rel("v0.31.0", draft = true), rel("v0.10.0"),
        ).joinToString(",") + "]"
    )

    @Test fun mainChannelTakesNewestNonBetaWithApk() {
        val r = Updater.pickRelease(releases, "")!!
        assertEquals("0.28.0", r.version)
        assertEquals("https://x/v0.28.0.apk", r.apkUrl)
    }

    @Test fun android7ChannelOnlySeesItsOwnReleases() {
        assertEquals("0.28.0", Updater.pickRelease(releases, "android7")!!.version)
        assertEquals("https://x/v0.28.0-android7.apk", Updater.pickRelease(releases, "android7")!!.apkUrl)
    }

    @Test fun noMatchGivesNull() {
        assertNull(Updater.pickRelease(JSONArray("[" + rel("v1.0.0") + "]"), "android7"))
    }

    @Test fun versionsCompareNumerically() {
        assert(Updater.compareVersions("0.10.0", "0.9.3") > 0)
    }

    @Test fun betasAreTakenOnlyWhenAllowed() {
        assertEquals("0.29.0-beta1", Updater.pickRelease(releases, "", beta = true)!!.version)
        val android7 = JSONArray("[" + rel("v0.28.0-android7") + "," + rel("v0.29.0-beta2-android7") + "]")
        assertEquals("0.29.0-beta2", Updater.pickRelease(android7, "android7", beta = true)!!.version)
        assertEquals("0.28.0", Updater.pickRelease(android7, "android7")!!.version)
        assertNull(Updater.pickRelease(android7, "", beta = true))
    }

    @Test fun betaComesBeforeFinalVersion() {
        assert(Updater.compareVersions("0.29.1", "0.29.1-beta2") > 0)
        assert(Updater.compareVersions("0.29.1-beta10", "0.29.1-beta2") > 0)
        assert(Updater.compareVersions("0.29.1-beta1", "0.29.0") > 0)
        assert(Updater.compareVersions("0.29.1-beta1", "0.29.1-beta1-android7") == 0)
        assert(Updater.compareVersions("0.29.1-android7", "0.29.1") == 0)
    }

    @Test fun betasAreOffByDefault() {
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("walldock", Context.MODE_PRIVATE).edit().clear().commit()
        assertFalse(Prefs(app).allowBeta)
    }

    @Test fun autoUpdateIsOffByDefault() {
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("walldock", Context.MODE_PRIVATE).edit().clear().commit()
        assertFalse(Prefs(app).autoUpdate)
    }
}
