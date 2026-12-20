package app.walldock

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Réglages modifiables depuis une page web (voir [WebSettingsServer]) : la même liste que l'écran
 * Réglages de la tablette, avec les mêmes règles de validation et les mêmes réactions après
 * l'enregistrement (MQTT, Jarvis, dock, écran…).
 *
 * Le schéma ([schema]) décrit les onglets, sections et champs ; [snapshot] donne les valeurs
 * actuelles ; [apply] vérifie puis enregistre seulement les champs envoyés.
 */
object WebSettings {

    enum class Kind { BOOL, INT, TEXT, SECRET, CHOICE, TIME, LINES, MULTI, TEST }

    class Field(
        val id: String,
        val kind: Kind,
        val label: String,
        val read: (Prefs) -> Any?,
        val write: (Prefs, Any?) -> Unit,
        val help: String? = null,
        val min: Int? = null,
        val max: Int? = null,
        val hint: String? = null,
        /** Champ affiché seulement si le champ [showIfId] vaut [showIfValue] (ou une des valeurs). */
        val showIfId: String? = null,
        val showIfValue: List<Any> = emptyList(),
        val choices: () -> List<Pair<String, String>> = { emptyList() },
    )

    class Section(val title: String?, val help: String?, val fields: List<Field>, val custom: String? = null)
    class Tab(val id: String, val title: String, val sections: List<Section>)

    /** Identifiants des champs pris en charge par la page web (hors réveils, traités à part). */
    const val ALARMS = "alarms"
    /** Créneaux de l'écran de veille photos : liste complète sous cette clé, comme les réveils. */
    const val PHOTO_SLOTS = "photo_slots"
    /** Boutons « Vérifier » et « Installer » de la section Mises à jour (voir /api/update). */
    const val UPDATE = "update"

    // ------------------------------------------------------------------ schéma

    private fun bool(id: String, label: Int, help: Int? = null, show: Pair<String, List<Any>>? = null,
                     read: (Prefs) -> Boolean, write: (Prefs, Boolean) -> Unit) =
        Field(id, Kind.BOOL, tr(label), read, { p, v -> write(p, v as Boolean) }, help?.let { tr(it) },
            showIfId = show?.first, showIfValue = show?.second ?: emptyList())

    private fun int(id: String, label: Int, min: Int, max: Int, help: Int? = null, show: Pair<String, List<Any>>? = null,
                    labelText: String? = null, read: (Prefs) -> Int, write: (Prefs, Int) -> Unit) =
        Field(id, Kind.INT, labelText ?: tr(label), read, { p, v -> write(p, v as Int) }, help?.let { tr(it) }, min, max,
            showIfId = show?.first, showIfValue = show?.second ?: emptyList())

    private fun text(id: String, label: String, hint: String? = null, help: Int? = null, secret: Boolean = false,
                     show: Pair<String, List<Any>>? = null, read: (Prefs) -> String, write: (Prefs, String) -> Unit) =
        Field(id, if (secret) Kind.SECRET else Kind.TEXT, label, read, { p, v -> write(p, v as String) }, help?.let { tr(it) },
            hint = hint, showIfId = show?.first, showIfValue = show?.second ?: emptyList())

    private fun choice(id: String, label: String, choices: List<Pair<String, String>>, show: Pair<String, List<Any>>? = null,
                       read: (Prefs) -> String, write: (Prefs, String) -> Unit) =
        Field(id, Kind.CHOICE, label, read, { p, v -> write(p, v as String) }, choices = { choices },
            showIfId = show?.first, showIfValue = show?.second ?: emptyList())

    private fun time(id: String, label: String, show: Pair<String, List<Any>>? = null, read: (Prefs) -> String, write: (Prefs, String) -> Unit) =
        Field(id, Kind.TIME, label, read, { p, v -> write(p, v as String) }, showIfId = show?.first, showIfValue = show?.second ?: emptyList())

    /** Bouton « Tester » : rien à lire ni à écrire, [kind] dit quel test lancer (voir [WebTests]). */
    private fun test(kind: String, label: Int, show: Pair<String, List<Any>>? = null) =
        Field("test_$kind", Kind.TEST, tr(label), { null }, { _, _ -> }, hint = kind,
            showIfId = show?.first, showIfValue = show?.second ?: emptyList())

    private fun serverFields(key: String, name: String, server: (Prefs) -> Prefs.Server): List<Field> = listOf(
        choice("${key}_access", tr(R.string.server_access),
            listOf(Prefs.ACCESS_LOCAL to tr(R.string.server_access_local), Prefs.ACCESS_EXTERNAL to tr(R.string.server_access_external),
                Prefs.ACCESS_BOTH to tr(R.string.server_access_both)),
            read = { server(it).access }, write = { p, v -> server(p).access = v }),
        choice("${key}_scheme", "$name — " + tr(R.string.server_local), listOf("http" to tr(R.string.server_http), "https" to tr(R.string.server_https)),
            show = "${key}_access" to listOf(Prefs.ACCESS_LOCAL, Prefs.ACCESS_BOTH),
            read = { server(it).scheme }, write = { p, v -> server(p).scheme = v }),
        text("${key}_ip", tr(R.string.server_local) + " — IP", hint = "192.168.1.10",
            show = "${key}_access" to listOf(Prefs.ACCESS_LOCAL, Prefs.ACCESS_BOTH),
            read = { server(it).ip }, write = { p, v -> server(p).ip = v }),
        int("${key}_port", 0, 1, 65_535, labelText = tr(R.string.field_port),
            show = "${key}_access" to listOf(Prefs.ACCESS_LOCAL, Prefs.ACCESS_BOTH),
            read = { server(it).port }, write = { p, v -> server(p).port = v }),
        text("${key}_external", tr(R.string.server_external), hint = "https://",
            show = "${key}_access" to listOf(Prefs.ACCESS_EXTERNAL, Prefs.ACCESS_BOTH),
            read = { server(it).external }, write = { p, v -> server(p).external = v }),
    )

    @Suppress("UNCHECKED_CAST")
    private fun strings(value: Any?): List<String> = value as List<String>

    private fun installedApps(): List<Pair<String, String>> =
        Apps.listLaunchable(WallDockApp.context).map { it.packageName to it.label }

    private fun languageName(tag: String) = when (tag) {
        "fr" -> "Français"
        "en" -> "English"
        "de" -> "Deutsch"
        "es" -> "Español"
        else -> tr(R.string.language_system)
    }

    /** Dernier chemin de tableau de bord Gladys sans « /dashboard/ » seul (préremplissage vide). */
    private fun cleanDashboard(path: String): String {
        val trimmed = path.trim()
        val prefix = SettingsActivity.GLADYS_DASHBOARD_PREFIX
        return if (trimmed == prefix || trimmed == prefix.trimEnd('/')) "" else trimmed
    }

    fun schema(): List<Tab> {
        val connection = Tab("connection", tr(R.string.settings_section_connection), listOf(
            Section(null, tr(R.string.settings_platform_help), listOf(
                choice("platform", tr(R.string.settings_platform),
                    listOf(Prefs.PLATFORM_HA to tr(R.string.platform_ha), Prefs.PLATFORM_GLADYS to tr(R.string.platform_gladys)),
                    read = { it.platform }, write = { p, v -> p.platform = v }),
                choice("language", tr(R.string.field_language), Language.CHOICES.map { it to languageName(it) },
                    read = { it.language }, write = { p, v -> p.language = v }),
            )),
            Section(tr(R.string.platform_ha), null, serverFields("ha", tr(R.string.platform_ha)) { it.ha } + listOf(
                text("ha_user", tr(R.string.settings_ha_user), hint = "tablette", read = { it.haUser }, write = { p, v -> p.haUser = v }),
                text("ha_password", tr(R.string.settings_password), secret = true, read = { it.haPassword }, write = { p, v -> p.haPassword = v }),
                test("ha", R.string.settings_test_login),
                text("ha_dashboard", tr(R.string.settings_dashboard_default), hint = tr(R.string.settings_ha_dashboard_hint),
                    read = { it.haDashboard }, write = { p, v -> p.haDashboard = v }),
            )),
            Section(tr(R.string.platform_gladys), tr(R.string.settings_autologin_help), serverFields("gladys", tr(R.string.platform_gladys)) { it.gladys } + listOf(
                text("gladys_user", tr(R.string.settings_gladys_user), hint = "tablette@maison.fr", read = { it.gladysUser }, write = { p, v -> p.gladysUser = v }),
                text("gladys_password", tr(R.string.settings_password), secret = true, read = { it.gladysPassword }, write = { p, v -> p.gladysPassword = v }),
                test("gladys", R.string.settings_test_login),
                text("gladys_dashboard", tr(R.string.settings_dashboard_default), hint = tr(R.string.settings_gladys_dashboard_hint),
                    read = { withoutFullscreen(it.gladysDashboard) },
                    write = { p, v ->
                        // La case « Plein écran » est gardée telle qu'elle est (voir gladys_fullscreen)
                        val keep = hasFullscreen(p.gladysDashboard)
                        val path = cleanDashboard(v)
                        p.gladysDashboard = if (keep && path.isNotEmpty()) withFullscreen(path) else path
                    }),
                bool("gladys_locked", R.string.settings_gladys_lock, R.string.settings_gladys_lock_help,
                    read = { it.gladysDashboardLocked }, write = { p, v -> p.gladysDashboardLocked = v }),
                bool("gladys_fullscreen", R.string.settings_gladys_fullscreen,
                    read = { hasFullscreen(it.gladysDashboard) },
                    write = { p, v ->
                        val path = withoutFullscreen(p.gladysDashboard)
                        p.gladysDashboard = if (v && path.isNotBlank()) withFullscreen(path) else path
                    }),
                Field("gladys_allowed", Kind.LINES, tr(R.string.settings_gladys_allowed),
                    { it.gladysAllowedDashboards }, { p, v -> p.gladysAllowedDashboards = strings(v) },
                    hint = SettingsActivity.GLADYS_DASHBOARD_PREFIX, showIfId = "gladys_locked", showIfValue = listOf(true)),
            )),
        ))

        val general = Tab("general", tr(R.string.settings_tab_general), listOf(
            Section(null, null, listOf(
                text("pin", tr(R.string.settings_pin), secret = true, read = { it.pin }, write = { p, v -> p.pin = v }),
                int("return_seconds", R.string.settings_return_delay, 10, 86_400, read = { it.returnSeconds }, write = { p, v -> p.returnSeconds = v }),
                int("zoom", R.string.settings_zoom, 50, 200, read = { it.zoom }, write = { p, v -> p.zoom = v }),
                choice("handle_position", tr(R.string.settings_handle), listOf(
                    Prefs.HANDLE_BOTTOM_RIGHT to tr(R.string.handle_bottom_right), Prefs.HANDLE_BOTTOM_LEFT to tr(R.string.handle_bottom_left),
                    Prefs.HANDLE_RIGHT_MIDDLE to tr(R.string.handle_right_middle), Prefs.HANDLE_HIDDEN to tr(R.string.handle_hidden)),
                    read = { it.handlePosition }, write = { p, v -> p.handlePosition = v }),
                text("allowed_urls", tr(R.string.settings_allowed_urls), hint = tr(R.string.settings_allowed_urls_hint),
                    read = { it.allowedUrls }, write = { p, v -> p.allowedUrls = v }),
                bool("system_brightness", R.string.settings_system_brightness, R.string.settings_system_brightness_help,
                    read = { it.systemBrightness }, write = { p, v -> p.systemBrightness = v }),
                bool("start_on_boot", R.string.settings_start_on_boot, read = { it.startOnBoot }, write = { p, v -> p.startOnBoot = v }),
                bool("keep_screen_on", R.string.settings_keep_screen_on, R.string.settings_keep_screen_on_help,
                    read = { it.keepScreenOn }, write = { p, v -> p.keepScreenOn = v }),
                bool("standby_stay_awake", R.string.settings_standby_awake, R.string.settings_standby_awake_help,
                    show = "keep_screen_on" to listOf(true),
                    read = { it.standbyStayAwake }, write = { p, v -> p.standbyStayAwake = v }),
                bool("standby_zero_brightness", R.string.settings_standby_zero, R.string.settings_standby_zero_help,
                    show = "standby_stay_awake" to listOf(true),
                    read = { it.standbyZeroBrightness }, write = { p, v -> p.standbyZeroBrightness = v }),
            )),
            Section(tr(R.string.settings_screensaver), null, listOf(
                bool("screensaver_enabled", R.string.settings_screensaver_check, read = { it.screensaverEnabled }, write = { p, v -> p.screensaverEnabled = v }),
                int("screensaver_seconds", R.string.settings_screensaver_delay, 10, 86_400, show = "screensaver_enabled" to listOf(true),
                    read = { it.screensaverSeconds }, write = { p, v -> p.screensaverSeconds = v }),
            )),
            Section(tr(R.string.settings_schedule_title), null, listOf(
                bool("schedule_enabled", R.string.settings_schedule, read = { it.scheduleEnabled }, write = { p, v -> p.scheduleEnabled = v }),
                time("schedule_sleep", tr(R.string.settings_schedule_off), show = "schedule_enabled" to listOf(true),
                    read = { it.sleepTime }, write = { p, v -> p.sleepTime = v }),
                time("schedule_wake", tr(R.string.settings_schedule_on), show = "schedule_enabled" to listOf(true),
                    read = { it.wakeTime }, write = { p, v -> p.wakeTime = v }),
            )),
            Section(tr(R.string.settings_motion_title), tr(R.string.settings_motion_help), listOf(
                bool("motion_enabled", R.string.settings_motion, read = { it.motionEnabled }, write = { p, v -> p.motionEnabled = v }),
                int("motion_off_seconds", R.string.settings_motion_off, 0, 43_200, show = "motion_enabled" to listOf(true),
                    read = { it.motionOffSeconds }, write = { p, v -> p.motionOffSeconds = v }),
            )),
            Section(tr(R.string.settings_updates), null, listOf(
                bool("auto_update", R.string.settings_auto_update, read = { it.autoUpdate }, write = { p, v -> p.autoUpdate = v }),
                bool("allow_beta", R.string.settings_allow_beta, R.string.settings_allow_beta_help,
                    read = { it.allowBeta }, write = { p, v -> p.allowBeta = v }),
            ), custom = UPDATE),
        ))

        val services = Tab("services", tr(R.string.settings_tab_services), listOf(
            Section(tr(R.string.alarm_section), tr(R.string.alarm_help), emptyList(), custom = ALARMS),
            Section(tr(R.string.calendar_title), null, listOf(
                bool("calendar_in_dock", R.string.calendar_in_dock, read = { it.calendarInDock }, write = { p, v -> p.calendarInDock = v }),
            )),
            Section(tr(R.string.settings_charge_title), tr(R.string.settings_charge_help), listOf(
                bool("charge_enabled", R.string.settings_charge_enable, read = { it.chargeEnabled }, write = { p, v -> p.chargeEnabled = v }),
                int("charge_low", R.string.settings_charge_low, 5, 95, show = "charge_enabled" to listOf(true),
                    read = { it.chargeLow }, write = { p, v -> p.chargeLow = v }),
                int("charge_high", R.string.settings_charge_high, 10, 100, show = "charge_enabled" to listOf(true),
                    read = { it.chargeHigh }, write = { p, v -> p.chargeHigh = v }),
            )),
            Section(tr(R.string.settings_mqtt_title), tr(R.string.settings_mqtt_help), listOf(
                bool("mqtt_enabled", R.string.settings_mqtt_enable, read = { it.mqttEnabled }, write = { p, v -> p.mqttEnabled = v }),
                text("mqtt_host", tr(R.string.settings_mqtt_host), show = "mqtt_enabled" to listOf(true), read = { it.mqttHost }, write = { p, v -> p.mqttHost = v }),
                int("mqtt_port", 0, 1, 65_535, labelText = tr(R.string.field_port), show = "mqtt_enabled" to listOf(true),
                    read = { it.mqttPort }, write = { p, v -> p.mqttPort = v }),
                text("mqtt_user", tr(R.string.settings_mqtt_user), show = "mqtt_enabled" to listOf(true), read = { it.mqttUser }, write = { p, v -> p.mqttUser = v }),
                text("mqtt_password", tr(R.string.settings_mqtt_password), secret = true, show = "mqtt_enabled" to listOf(true),
                    read = { it.mqttPassword }, write = { p, v -> p.mqttPassword = v }),
                test("mqtt", R.string.test_mqtt, show = "mqtt_enabled" to listOf(true)),
            )),
            Section(tr(R.string.settings_photos_title), tr(R.string.photos_help), listOf(
                bool("immich_enabled", R.string.photos_immich_enable, read = { it.immichEnabled }, write = { p, v -> p.immichEnabled = v }),
                text("immich_url", tr(R.string.photos_immich_url), show = "immich_enabled" to listOf(true), read = { it.immichUrl }, write = { p, v -> p.immichUrl = v }),
                text("immich_key", tr(R.string.photos_immich_key), secret = true, show = "immich_enabled" to listOf(true), read = { it.immichKey }, write = { p, v -> p.immichKey = v }),
                text("immich_album", tr(R.string.photos_immich_album), show = "immich_enabled" to listOf(true), read = { it.immichAlbum }, write = { p, v -> p.immichAlbum = v }),
                test("immich", R.string.test_immich, show = "immich_enabled" to listOf(true)),
                int("photo_seconds", R.string.photos_seconds, 3, 600, read = { it.photoSeconds }, write = { p, v -> p.photoSeconds = v }),
                text("screensaver_url", tr(R.string.settings_saver_url), hint = tr(R.string.settings_saver_url_hint),
                    read = { it.screensaverUrl }, write = { p, v -> p.screensaverUrl = v }),
            )),
            Section(tr(R.string.photos_schedule_title), tr(R.string.photos_schedule_help), listOf(
                bool("photo_schedule", R.string.photos_schedule, read = { it.photoScheduleEnabled }, write = { p, v -> p.photoScheduleEnabled = v }),
                bool("photo_screen_off", R.string.photos_screen_off, R.string.photos_screen_off_help, show = "photo_schedule" to listOf(true),
                    read = { it.photoScreenOffOutside }, write = { p, v -> p.photoScreenOffOutside = v }),
            ), custom = PHOTO_SLOTS),
        ))

        val servicesHa = Tab("services_ha", tr(R.string.settings_tab_services_ha), listOf(
            Section(null, tr(R.string.settings_services_ha_help), emptyList()),
            Section(tr(R.string.settings_sendspin_title), tr(R.string.settings_sendspin_help), listOf(
                bool("sendspin_enabled", R.string.settings_sendspin, read = { it.sendspinEnabled }, write = { p, v -> p.sendspinEnabled = v }),
                text("music_assistant_url", tr(R.string.settings_music_assistant_url), hint = tr(R.string.settings_music_assistant_url_hint),
                    read = { it.musicAssistantUrl }, write = { p, v -> p.musicAssistantUrl = v }),
                bool("music_use_ha_login", R.string.settings_music_same_login, R.string.settings_music_login_help,
                    read = { it.musicUseHaLogin }, write = { p, v -> p.musicUseHaLogin = v }),
                text("music_user", tr(R.string.settings_music_user), show = "music_use_ha_login" to listOf(false),
                    read = { it.musicUser }, write = { p, v -> p.musicUser = v }),
                text("music_password", tr(R.string.settings_music_password), secret = true, show = "music_use_ha_login" to listOf(false),
                    read = { it.musicPassword }, write = { p, v -> p.musicPassword = v }),
                test("music", R.string.test_music_assistant),
            )),
            Section(tr(R.string.settings_ble_title), tr(R.string.settings_ble_help), listOf(
                bool("ble_proxy_enabled", R.string.settings_ble_enable, read = { it.bleProxyEnabled }, write = { p, v -> p.bleProxyEnabled = v }),
            )),
            Section("Jarvis", null, listOf(
                bool("jarvis_wake_word", R.string.settings_jarvis_listen, read = { it.jarvisWakeWord }, write = { p, v -> p.jarvisWakeWord = v }),
                bool("jarvis_on_device", R.string.settings_jarvis_on_device, read = { it.jarvisOnDevice }, write = { p, v -> p.jarvisOnDevice = v }),
                choice("jarvis_sensitivity", tr(R.string.settings_sensitivity), Jarvis.SENSITIVITY_ORDER.map { index ->
                    index.toString() to tr(when (index) {
                        0 -> R.string.sensitivity_normal
                        1 -> R.string.sensitivity_high
                        2 -> R.string.sensitivity_very_high
                        else -> R.string.sensitivity_low
                    })
                }, read = { it.jarvisSensitivity.toString() }, write = { p, v -> p.jarvisSensitivity = v.toInt() }),
                bool("listen_screen_off", R.string.settings_listen_screen_off, read = { it.listenScreenOff }, write = { p, v -> p.listenScreenOff = v }),
            )),
        ))

        val dock = Tab("dock", tr(R.string.settings_tab_dock), listOf(
            Section(null, tr(R.string.settings_dock_help), listOf(
                Field("dock_apps", Kind.MULTI, "Dock", { it.dockApps }, { p, v -> p.dockApps = strings(v) },
                    choices = ::installedApps),
                Field("video_apps", Kind.MULTI, tr(R.string.dock_video), { it.videoApps.toList() },
                    { p, v -> p.videoApps = strings(v).toSet() }, choices = ::installedApps),
            )),
        ))

        return listOf(connection, general, services, servicesHa, dock)
    }

    private fun allFields(): Map<String, Field> =
        schema().flatMap { tab -> tab.sections.flatMap { it.fields } }.associateBy { it.id }

    // --------------------------------------------------------------- lecture

    /** Valeurs actuelles de tous les champs (les secrets n'y sont jamais). */
    fun values(prefs: Prefs): Map<String, Any?> =
        allFields().mapValues { (_, field) -> if (field.kind == Kind.SECRET) null else field.read(prefs) }

    /** Réponse complète : textes (dans la langue de l'appli), champs, valeurs, réveils. */
    fun snapshot(context: Context): JSONObject {
        val prefs = Prefs(context)
        val root = JSONObject()
        root.put("app", "DomoWallDock")
        root.put("version", BuildConfig.VERSION_NAME)
        root.put("title", tr(R.string.settings_title))
        val values = JSONObject()
        val secrets = JSONObject()
        val tabs = JSONArray()
        for (tab in schema()) {
            val sections = JSONArray()
            for (section in tab.sections) {
                val fields = JSONArray()
                for (field in section.fields) {
                    val f = JSONObject()
                        .put("id", field.id).put("kind", field.kind.name.lowercase()).put("label", field.label)
                    field.help?.let { f.put("help", it) }
                    field.hint?.let { f.put("hint", it) }
                    field.min?.let { f.put("min", it) }
                    field.max?.let { f.put("max", it) }
                    if (field.showIfId != null) f.put("showIf", JSONObject().put("id", field.showIfId).put("values", JSONArray(field.showIfValue)))
                    if (field.kind == Kind.CHOICE || field.kind == Kind.MULTI) {
                        val options = JSONArray()
                        field.choices().forEach { (value, label) -> options.put(JSONObject().put("value", value).put("label", label)) }
                        f.put("choices", options)
                    }
                    fields.put(f)
                    val current = field.read(prefs)
                    if (field.kind == Kind.SECRET) secrets.put(field.id, (current as? String).orEmpty().isNotEmpty())
                    else values.put(field.id, if (current is List<*>) JSONArray(current) else current)
                }
                val s = JSONObject().put("fields", fields)
                section.title?.let { s.put("title", it) }
                section.help?.let { s.put("help", it) }
                section.custom?.let { s.put("custom", it) }
                sections.put(s)
            }
            tabs.put(JSONObject().put("id", tab.id).put("title", tab.title).put("sections", sections))
        }
        root.put("tabs", tabs).put("values", values).put("secrets", secrets)
        root.put("dayNames", JSONArray(tr(R.string.alarm_day_names).split(",")))
        root.put("sunriseMinutes", Alarms.SUNRISE_MINUTES)
        root.put(ALARMS, JSONArray(Alarms.list(context).map { alarmJson(it) }))
        root.put("photoSlots", JSONArray(PhotoSchedule.slotsToJson(prefs.photoSlots)))
        root.put("labels", JSONObject()
            .put("alarmAdd", tr(R.string.alarm_add)).put("alarmEmpty", tr(R.string.alarm_empty))
            .put("slotAdd", tr(R.string.photos_slot_add)).put("slotMax", tr(R.string.photos_slot_max))
            .put("slotFrom", tr(R.string.photos_schedule_from).trim()).put("slotTo", tr(R.string.photos_schedule_to).trim())
            .put("slotRemove", tr(R.string.photos_slot_remove))
            .put("updateCheck", tr(R.string.update_web_check)).put("updateInstall", tr(R.string.update_web_install))
            .put("updateHelp", tr(R.string.update_web_help))
            .put("alarmName", tr(R.string.alarm_name_hint)).put("alarmSunrise", tr(R.string.alarm_sunrise, Alarms.SUNRISE_MINUTES)))
        return root
    }

    private fun alarmJson(a: Alarms.Alarm) = JSONObject()
        .put("id", a.id).put("time", a.time).put("days", a.days).put("label", a.label)
        .put("enabled", a.enabled).put("sunrise", a.sunrise)

    // ------------------------------------------------------------ vérification

    class Result(val ok: Boolean, val errors: Map<String, String>, val warnings: List<String>, val changed: List<String>)

    private fun toInt(raw: Any?): Int? = when (raw) {
        is Int -> raw
        is Long -> raw.toInt()
        is Double -> if (raw == Math.floor(raw)) raw.toInt() else null
        is String -> raw.trim().toIntOrNull()
        else -> null
    }

    private fun normalizeTime(raw: String): String? {
        val match = Regex("^(\\d{1,2})[:hH](\\d{0,2})$").matchEntire(raw.trim()) ?: return null
        val hour = match.groupValues[1].toInt()
        val minute = match.groupValues[2].ifEmpty { "0" }.toInt()
        return if (hour in 0..23 && minute in 0..59) "%02d:%02d".format(hour, minute) else null
    }

    private fun normalizeExternal(raw: String): String {
        val text = raw.trim().trimEnd('/')
        return if (text == "https:" || text == "https:/" || text.isEmpty()) "" else text
    }

    /** Valeur envoyée → valeur du bon type ; lève [IllegalArgumentException] avec le message à afficher. */
    private fun coerce(field: Field, raw: Any?): Any {
        fun bad(): Nothing = throw IllegalArgumentException(tr(R.string.web_err_value))
        return when (field.kind) {
            Kind.BOOL -> when (raw) {
                is Boolean -> raw
                "true" -> true
                "false" -> false
                else -> bad()
            }
            Kind.INT -> {
                val n = toInt(raw) ?: bad()
                val min = field.min
                val max = field.max
                if ((min != null && n < min) || (max != null && n > max)) throw IllegalArgumentException(tr(R.string.web_err_range, min ?: 0, max ?: Int.MAX_VALUE))
                n
            }
            Kind.TEXT, Kind.SECRET -> {
                if (raw !is String) bad()
                if (raw.length > MAX_TEXT) bad()
                when {
                    field.id.endsWith("_external") -> normalizeExternal(raw)
                    // Les mots de passe sont gardés tels quels (espaces compris) ; le reste est rogné
                    field.id.endsWith("_password") -> raw
                    else -> raw.trim()
                }
            }
            Kind.CHOICE -> {
                val value = (raw as? String) ?: bad()
                if (field.choices().none { it.first == value }) bad()
                value
            }
            Kind.TIME -> normalizeTime((raw as? String) ?: bad()) ?: throw IllegalArgumentException(tr(R.string.web_err_time))
            Kind.LINES -> {
                val array = raw as? JSONArray ?: bad()
                (0 until array.length()).map { array.optString(it).trim() }.filter { it.isNotEmpty() }.also { if (it.size > 50) bad() }
            }
            Kind.TEST -> bad()
            Kind.MULTI -> {
                val array = raw as? JSONArray ?: bad()
                val known = field.choices().map { it.first }.toSet()
                (0 until array.length()).map { array.optString(it) }.filter { it.isNotEmpty() && (it in known) }.distinct()
            }
        }
    }

    /** Règles qui portent sur plusieurs champs, identiques à celles de l'écran Réglages. */
    internal fun crossChecks(v: Map<String, Any?>): Map<String, String> {
        val errors = LinkedHashMap<String, String>()
        val platform = v["platform"] as? String ?: Prefs.PLATFORM_HA
        for (key in listOf("ha", "gladys")) {
            val access = v["${key}_access"] as? String ?: Prefs.ACCESS_LOCAL
            val ip = (v["${key}_ip"] as? String).orEmpty()
            val external = (v["${key}_external"] as? String).orEmpty()
            val active = (platform == Prefs.PLATFORM_GLADYS) == (key == "gladys")
            // La plateforme affichée doit être complète ; l'autre seulement si quelque chose est saisi
            if (!active && ip.isEmpty() && external.isEmpty()) continue
            if (access != Prefs.ACCESS_EXTERNAL) {
                val parts = ip.split('.').map { it.toIntOrNull() }
                if (parts.size != 4 || parts.any { it == null || it < 0 || it > 255 }) errors["${key}_ip"] = tr(R.string.server_error_ip)
            }
            if (access != Prefs.ACCESS_LOCAL) {
                if (!external.startsWith("https://") || android.net.Uri.parse(external).host.isNullOrBlank()) {
                    errors["${key}_external"] = tr(R.string.server_error_external)
                }
            }
        }
        if (v["mqtt_enabled"] == true && (v["mqtt_host"] as? String).orEmpty().isEmpty()) errors["mqtt_host"] = tr(R.string.error_mqtt_host)
        if (v["charge_enabled"] == true) {
            if (v["mqtt_enabled"] != true) errors["charge_enabled"] = tr(R.string.error_charge_mqtt)
            val low = v["charge_low"] as? Int ?: 30
            val high = v["charge_high"] as? Int ?: 80
            if (high - low < 10) errors["charge_high"] = tr(R.string.error_charge_levels)
        }
        if (v["gladys_locked"] == true && (v["gladys_dashboard"] as? String).orEmpty().let { cleanDashboard(it) }.isEmpty()) {
            errors["gladys_dashboard"] = tr(R.string.error_gladys_lock)
        }
        return errors
    }

    // ------------------------------------------------------------ enregistrement

    /**
     * Vérifie puis enregistre les champs de [changes] (clé = identifiant du champ). Rien n'est
     * écrit si une valeur est refusée. Les réveils se remplacent par la liste complète sous la clé [ALARMS].
     */
    fun apply(context: Context, changes: JSONObject): Result {
        val prefs = Prefs(context)
        val fields = allFields()
        val errors = LinkedHashMap<String, String>()
        val coerced = LinkedHashMap<String, Any>()
        val keys = changes.keys().asSequence().toList()
        for (id in keys) {
            if (id == ALARMS || id == PHOTO_SLOTS) continue
            val field = fields[id]
            if (field == null) {
                errors[id] = tr(R.string.web_err_value)
                continue
            }
            try {
                coerced[id] = coerce(field, changes.get(id).let { if (it === JSONObject.NULL) "" else it })
            } catch (e: IllegalArgumentException) {
                errors[id] = e.message ?: tr(R.string.web_err_value)
            }
        }
        var slots: List<PhotoSchedule.Slot>? = null
        if (changes.has(PHOTO_SLOTS)) {
            try {
                slots = parseSlots(changes.getJSONArray(PHOTO_SLOTS))
            } catch (e: IllegalArgumentException) {
                errors[PHOTO_SLOTS] = e.message ?: tr(R.string.web_err_value)
            } catch (e: Exception) {
                errors[PHOTO_SLOTS] = tr(R.string.web_err_value)
            }
        }
        var alarms: List<Alarms.Alarm>? = null
        if (changes.has(ALARMS)) {
            try {
                alarms = parseAlarms(changes.getJSONArray(ALARMS))
            } catch (e: Exception) {
                errors[ALARMS] = tr(R.string.web_err_value)
            }
        }
        // Les règles croisées se vérifient sur l'état final (valeurs actuelles + changements)
        val merged = LinkedHashMap<String, Any?>(values(prefs))
        for (id in listOf("pin", "ha_password", "gladys_password", "mqtt_password", "immich_key", "music_password")) merged[id] = fields[id]?.read(prefs)
        merged.putAll(coerced)
        if (errors.isEmpty()) errors.putAll(crossChecks(merged))
        val finalPin = merged["pin"] as? String ?: ""
        if ("pin" in coerced && finalPin.length < 4) errors["pin"] = tr(R.string.error_pin)
        if (errors.isNotEmpty()) return Result(false, errors, emptyList(), emptyList())

        val before = values(prefs)
        val changed = ArrayList<String>()
        val warnings = ArrayList<String>()
        runOnMain {
            // Dans l'ordre du schéma : « gladys_dashboard » avant « gladys_fullscreen »
            for ((id, field) in fields) {
                val value = coerced[id] ?: continue
                if (field.kind != Kind.SECRET && before[id] == (if (value is List<*>) value else value)) {
                    // identique à l'existant (listes comprises) : rien à écrire
                    continue
                }
                field.write(prefs, value)
                changed.add(id)
            }
            if ("platform" in coerced) AppState.platformOverride = null
            if (slots != null && slots != prefs.photoSlots) {
                prefs.photoSlots = slots
                changed.add(PHOTO_SLOTS)
            }
            if (alarms != null) {
                Alarms.save(context, alarms.sortedBy { it.hour * 60 + it.minute })
                ApiService.instance?.reportNextAlarm()
                changed.add(ALARMS)
            }
            afterApply(context, prefs, changed.toSet(), before, warnings)
        }
        return Result(true, emptyMap(), warnings, changed)
    }

    private fun parseSlots(array: JSONArray): List<PhotoSchedule.Slot> {
        if (array.length() > PhotoSchedule.MAX_SLOTS) throw IllegalArgumentException(tr(R.string.photos_slot_max))
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            val daysArray = o.getJSONArray("days")
            val days = (0 until daysArray.length()).map { daysArray.get(it).toString() }.distinct().sorted()
            if (days.isEmpty() || days.any { it !in PhotoSchedule.ALL_DAYS }) throw IllegalArgumentException(tr(R.string.photos_slot_days))
            val from = normalizeTime(o.getString("from")) ?: throw IllegalArgumentException(tr(R.string.web_err_time))
            val to = normalizeTime(o.getString("to")) ?: throw IllegalArgumentException(tr(R.string.web_err_time))
            PhotoSchedule.Slot(days, from, to)
        }
    }

    private fun parseAlarms(array: JSONArray): List<Alarms.Alarm> {
        if (array.length() > 50) throw IllegalArgumentException("trop de réveils")
        val used = HashSet<String>()
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            val time = normalizeTime(o.getString("time")) ?: throw IllegalArgumentException("heure")
            val days = o.optInt("days", 0)
            if (days !in 0..127) throw IllegalArgumentException("jours")
            var id = o.optString("id").filter { it.isLetterOrDigit() || it == '-' }.take(16)
            if (id.isEmpty() || !used.add(id)) {
                id = java.util.UUID.randomUUID().toString().take(8)
                used.add(id)
            }
            Alarms.Alarm(id, time.substring(0, 2).toInt(), time.substring(3).toInt(), days,
                o.optString("label").trim().take(60), o.optBoolean("enabled", true), o.optBoolean("sunrise"))
        }
    }

    /** Mêmes réactions que l'enregistrement de l'écran Réglages, pour ce qui a changé. */
    private fun afterApply(context: Context, prefs: Prefs, changed: Set<String>, before: Map<String, Any?>, warnings: MutableList<String>) {
        val api = ApiService.instance
        if ("ble_proxy_enabled" in changed) {
            api?.applyBleProxy(featuresChanged = true)
            if (prefs.bleProxyEnabled && !BleProxy.hasPermissions(context)) warnings.add(tr(R.string.web_warn_ble))
        }
        if ("sendspin_enabled" in changed) api?.applySendspin()
        if (changed.any { it.startsWith("motion_") }) {
            api?.applyMotionSettings()
            if (prefs.motionEnabled &&
                context.checkSelfPermission(android.Manifest.permission.CAMERA) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) warnings.add(tr(R.string.web_warn_camera))
        }
        if (changed.any { it.startsWith("mqtt_") || it.startsWith("charge_") }) api?.applyMqtt()
        if (changed.any { it.startsWith("jarvis_") || it == "listen_screen_off" }) {
            api?.jarvis?.reloadVoiceSettings()
            if ("jarvis_wake_word" in changed || "jarvis_on_device" in changed) {
                if ("jarvis_on_device" in changed && prefs.jarvisOnDevice) WakeWordDetector.clearCrash(context)
                api?.jarvis?.onSettingsChanged()
            }
        }
        if ("dock_apps" in changed || "video_apps" in changed || "handle_position" in changed) api?.onDockChanged()
        if ("sendspin_enabled" in changed || "music_assistant_url" in changed) AppState.controller?.applySettings()
        if ("system_brightness" in changed && prefs.systemBrightness && !android.provider.Settings.System.canWrite(context)) {
            warnings.add(tr(R.string.web_warn_write))
        }
        if ("language" in changed) warnings.add(tr(R.string.web_warn_language))
        AppState.controller?.applyScreen()
        api?.reportSettings()
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
            return
        }
        val done = CountDownLatch(1)
        var failure: Throwable? = null
        Handler(Looper.getMainLooper()).post {
            try {
                block()
            } catch (t: Throwable) {
                failure = t
            } finally {
                done.countDown()
            }
        }
        if (!done.await(15, TimeUnit.SECONDS)) throw IllegalStateException("timeout")
        failure?.let { throw it }
    }

    private const val MAX_TEXT = 4_000
}
