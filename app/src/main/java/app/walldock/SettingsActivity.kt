package app.walldock

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.os.Build
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import java.net.Inet4Address

/** Réglages : adresse HA, code, délai, autorisations et choix des applis du dock. */
class SettingsActivity : Activity() {

    override fun attachBaseContext(base: android.content.Context) = super.attachBaseContext(Language.wrap(base))

    private lateinit var prefs: Prefs
    private lateinit var platformGroup: RadioGroup
    /** Langue choisie dans la barre du haut (appliquée à l'enregistrement). */
    private var chosenLanguage = ""
    private lateinit var languageButton: TextView
    private lateinit var haForm: ServerForm
    private lateinit var haUserField: EditText
    private lateinit var haPasswordField: EditText
    private lateinit var haDashboardField: EditText
    private lateinit var gladysForm: ServerForm
    private lateinit var gladysUserField: EditText
    private lateinit var gladysPasswordField: EditText
    private lateinit var gladysDashboardField: EditText
    private lateinit var gladysLockCheck: CheckBox
    private lateinit var gladysAllowedBox: LinearLayout
    private lateinit var gladysFullscreenCheck: CheckBox
    private lateinit var haPanel: LinearLayout
    private lateinit var gladysPanel: LinearLayout
    private lateinit var bleCheck: CheckBox
    private lateinit var bleStatusText: TextView
    private lateinit var pinField: EditText
    private lateinit var delayField: EditText
    private lateinit var statusText: TextView
    private lateinit var handleGroup: RadioGroup
    private lateinit var sensitivityGroup: RadioGroup
    private lateinit var haStatusText: TextView
    private lateinit var saverCheck: CheckBox
    private lateinit var saverField: EditText
    private lateinit var saverUrlField: EditText
    private lateinit var immichCheck: CheckBox
    private lateinit var immichPanel: LinearLayout
    private lateinit var immichUrlField: EditText
    private lateinit var immichKeyField: EditText
    private lateinit var immichAlbumField: EditText
    private lateinit var photoSecondsField: EditText
    private lateinit var photoFolderText: TextView
    private lateinit var zoomField: EditText
    private lateinit var systemBrightnessCheck: CheckBox
    private lateinit var bootCheck: CheckBox
    private lateinit var keepOnCheck: CheckBox
    private lateinit var standbyAwakeCheck: CheckBox
    private lateinit var standbyZeroCheck: CheckBox
    private lateinit var listenOffCheck: CheckBox
    private lateinit var sendspinCheck: CheckBox
    private lateinit var musicUrlField: EditText
    private lateinit var musicSameCheck: CheckBox
    private lateinit var musicLoginPanel: LinearLayout
    private lateinit var musicUserField: EditText
    private lateinit var musicPasswordField: EditText
    private lateinit var photoScheduleCheck: CheckBox
    private lateinit var photoSchedulePanel: LinearLayout
    private lateinit var photoSlotsBox: LinearLayout
    private lateinit var photoOffCheck: CheckBox
    private class SlotRow(val view: View, val days: Map<String, CheckBox>, val from: TextView, val to: TextView)
    private val photoSlotRows = ArrayList<SlotRow>()
    private lateinit var calendarCheck: CheckBox
    private lateinit var scheduleCheck: CheckBox
    private lateinit var sleepField: TextView
    private lateinit var wakeField: TextView
    private lateinit var allowedField: EditText
    private lateinit var updateCheck: CheckBox
    private lateinit var betaCheck: CheckBox
    private lateinit var jarvisCheck: CheckBox
    private lateinit var onDeviceCheck: CheckBox
    private lateinit var motionCheck: CheckBox
    private lateinit var motionOffField: EditText
    private lateinit var mqttCheck: CheckBox
    private lateinit var mqttHostField: EditText
    private lateinit var mqttPortField: EditText
    private lateinit var mqttUserField: EditText
    private lateinit var mqttPasswordField: EditText
    private lateinit var mqttStatusText: TextView
    private lateinit var chargeCheck: CheckBox
    private lateinit var chargeLowField: EditText
    private lateinit var chargeHighField: EditText
    private lateinit var webCheck: CheckBox
    private lateinit var webPortField: EditText
    private lateinit var webCodeField: EditText
    private lateinit var webAddressText: TextView
    private lateinit var jarvisText: TextView
    private lateinit var updateText: TextView
    private val updateListener: (String) -> Unit = { updateText.text = updateLine(it) }

    private val dockSelection = mutableListOf<String>()
    private val videoSelection = mutableSetOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        dockSelection.addAll(prefs.dockApps)
        // Android 13+ (obligatoire à partir d'Android 16) : retour géré par un rappel
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT) {
                quit()
            }
        }
        videoSelection.addAll(prefs.videoApps)

        chosenLanguage = prefs.language
        // Une page par onglet : Connexions, Généraux, Services, Services HA, Applis Dock
        val pages = List(TAB_NAMES.size) { page() }

        // ===== 1. Connexion =====
        var column = pages[TAB_CONNECTION]
        // Plateforme lancée : Home Assistant ou Gladys Assistant
        column.addView(heading(tr(R.string.settings_platform), 18f))
        platformGroup = RadioGroup(this)
        platformGroup.orientation = RadioGroup.HORIZONTAL
        for ((value, text) in listOf(Prefs.PLATFORM_HA to tr(R.string.platform_ha), Prefs.PLATFORM_GLADYS to tr(R.string.platform_gladys))) {
            val choice = RadioButton(this)
            choice.id = View.generateViewId()
            choice.text = text
            choice.tag = value
            choice.textSize = 16f
            choice.setTextColor(Color.WHITE)
            val spacing = RadioGroup.LayoutParams(WRAP_CONTENT, WRAP_CONTENT)
            spacing.marginEnd = dp(24)
            platformGroup.addView(choice, spacing)
            if (value == prefs.platform) platformGroup.check(choice.id)
        }
        platformGroup.setOnCheckedChangeListener { _, _ -> onPlatformChanged() }
        column.addView(platformGroup)
        column.addView(label(tr(R.string.settings_platform_help)))

        // Deux colonnes sur un écran large (tablette en paysage), sinon l'une sous l'autre
        val wide = resources.configuration.screenWidthDp >= 720
        val platforms = LinearLayout(this)
        platforms.orientation = if (wide) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        haPanel = panel()
        haPanel.addView(heading(tr(R.string.platform_ha), 18f))
        haForm = ServerForm(this, prefs.ha, ::label, ::field)
        haForm.build(haPanel)
        haPanel.addView(label(tr(R.string.settings_ha_user)))
        haUserField = field(prefs.haUser, "tablette", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
        haPanel.addView(haUserField)
        haPanel.addView(label(tr(R.string.settings_password)))
        haPasswordField = field(prefs.haPassword, "••••••", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        haPanel.addView(secret(haPasswordField))
        haPanel.addView(label(tr(R.string.settings_dashboard_default)))
        haDashboardField = field(prefs.haDashboard, tr(R.string.settings_ha_dashboard_hint), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        haPanel.addView(haDashboardField)
        haPanel.addView(testButton(false))
        // Intégration ESPHome (Jarvis, capteurs, proxy Bluetooth…) : état et chiffrement
        haStatusText = label("")
        haPanel.addView(haStatusText)
        haPanel.addView(button(tr(R.string.encryption_reset)) {
            AlertDialog.Builder(this)
                .setMessage(tr(R.string.encryption_reset_confirm))
                .setPositiveButton(tr(R.string.encryption_reset)) { _, _ ->
                    ApiService.instance?.resetEncryption()
                    updateHaStatus()
                }
                .setNegativeButton(tr(R.string.cancel), null)
                .show()
        })

        gladysPanel = panel()
        gladysPanel.addView(heading(tr(R.string.platform_gladys), 18f))
        gladysForm = ServerForm(this, prefs.gladys, ::label, ::field)
        gladysForm.build(gladysPanel)
        gladysPanel.addView(label(tr(R.string.settings_gladys_user)))
        gladysUserField = field(prefs.gladysUser, "tablette@maison.fr", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        gladysPanel.addView(gladysUserField)
        gladysPanel.addView(label(tr(R.string.settings_password)))
        gladysPasswordField = field(prefs.gladysPassword, "••••••", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        gladysPanel.addView(secret(gladysPasswordField))
        gladysPanel.addView(label(tr(R.string.settings_dashboard_default)))
        // Champ vide : prérempli avec « /dashboard/ », il ne reste qu'à ajouter le nom (effaçable)
        gladysDashboardField = field(prefs.gladysDashboard.ifBlank { GLADYS_DASHBOARD_PREFIX }, tr(R.string.settings_gladys_dashboard_hint), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        gladysPanel.addView(gladysDashboardField)
        // Cases « Verrouiller » et « Plein écran » juste sous le chemin
        val gladysDashboardRow = LinearLayout(this)
        gladysDashboardRow.orientation = LinearLayout.HORIZONTAL
        gladysDashboardRow.gravity = Gravity.CENTER_VERTICAL
        gladysLockCheck = CheckBox(this)
        gladysLockCheck.text = tr(R.string.settings_gladys_lock)
        gladysLockCheck.setTextColor(Color.WHITE)
        gladysLockCheck.isChecked = prefs.gladysDashboardLocked
        val lockSpacing = LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT)
        lockSpacing.marginEnd = dp(24)
        gladysDashboardRow.addView(gladysLockCheck, lockSpacing)
        gladysFullscreenCheck = fullscreenCheck(gladysDashboardField)
        gladysDashboardRow.addView(gladysFullscreenCheck)
        gladysPanel.addView(gladysDashboardRow)
        gladysPanel.addView(label(tr(R.string.settings_gladys_lock_help)))
        // Autres tableaux de bord autorisés : une ligne par chemin, « + » pour en ajouter
        val allowedHead = LinearLayout(this)
        allowedHead.orientation = LinearLayout.HORIZONTAL
        allowedHead.gravity = Gravity.CENTER_VERTICAL
        val allowedLabel = label(tr(R.string.settings_gladys_allowed))
        allowedHead.addView(allowedLabel, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        val addAllowed = TextView(this)
        addAllowed.text = "+"
        addAllowed.textSize = 28f
        addAllowed.setTextColor(Color.WHITE)
        addAllowed.gravity = Gravity.CENTER
        addAllowed.setPadding(dp(16), 0, dp(16), 0)
        addAllowed.contentDescription = tr(R.string.settings_gladys_allowed_add)
        gladysAllowedBox = LinearLayout(this)
        gladysAllowedBox.orientation = LinearLayout.VERTICAL
        addAllowed.setOnClickListener { addAllowedRow(GLADYS_DASHBOARD_PREFIX).requestFocus() }
        allowedHead.addView(addAllowed)
        gladysPanel.addView(allowedHead)
        gladysPanel.addView(gladysAllowedBox)
        prefs.gladysAllowedDashboards.forEach { addAllowedRow(it) }
        gladysPanel.addView(testButton(true))

        if (wide) {
            val left = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
            left.marginEnd = dp(8)
            val right = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
            right.marginStart = dp(8)
            platforms.addView(haPanel, left)
            platforms.addView(gladysPanel, right)
        } else {
            val spaced = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, WRAP_CONTENT)
            spaced.bottomMargin = dp(12)
            platforms.addView(haPanel, spaced)
            platforms.addView(gladysPanel, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, WRAP_CONTENT))
        }
        column.addView(platforms)
        column.addView(label(tr(R.string.settings_autologin_help)))
        highlightPlatform()

        // ===== 2. Réglages généraux =====
        column = pages[TAB_GENERAL]
        column.addView(label(tr(R.string.settings_pin)))
        pinField = field(prefs.pin, "1234", InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        column.addView(secret(pinField))

        column.addView(label(tr(R.string.settings_return_delay)))
        delayField = field(prefs.returnSeconds.toString(), "120", InputType.TYPE_CLASS_NUMBER)
        column.addView(delayField)
        column.addView(label(tr(R.string.settings_zoom)))
        zoomField = field(prefs.zoom.toString(), "100", InputType.TYPE_CLASS_NUMBER)
        column.addView(zoomField)

        column.addView(label(tr(R.string.settings_handle)))
        handleGroup = RadioGroup(this)
        val handleChoices = listOf(
            Prefs.HANDLE_BOTTOM_RIGHT to tr(R.string.handle_bottom_right),
            Prefs.HANDLE_BOTTOM_LEFT to tr(R.string.handle_bottom_left),
            Prefs.HANDLE_RIGHT_MIDDLE to tr(R.string.handle_right_middle),
            Prefs.HANDLE_HIDDEN to tr(R.string.handle_hidden)
        )
        for ((value, text) in handleChoices) {
            val choice = RadioButton(this)
            choice.id = View.generateViewId()
            choice.text = text
            choice.tag = value
            choice.setTextColor(Color.WHITE)
            handleGroup.addView(choice)
            if (value == prefs.handlePosition) handleGroup.check(choice.id)
        }
        column.addView(handleGroup)
        column.addView(label(tr(R.string.settings_allowed_urls)))
        allowedField = field(prefs.allowedUrls, tr(R.string.settings_allowed_urls_hint), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        column.addView(allowedField)
        systemBrightnessCheck = CheckBox(this)
        systemBrightnessCheck.text = tr(R.string.settings_system_brightness)
        systemBrightnessCheck.setTextColor(Color.WHITE)
        systemBrightnessCheck.isChecked = prefs.systemBrightness
        column.addView(systemBrightnessCheck)
        column.addView(label(tr(R.string.settings_system_brightness_help)))
        bootCheck = CheckBox(this)
        bootCheck.text = tr(R.string.settings_start_on_boot)
        bootCheck.setTextColor(Color.WHITE)
        bootCheck.isChecked = prefs.startOnBoot
        column.addView(bootCheck)
        keepOnCheck = CheckBox(this)
        keepOnCheck.text = tr(R.string.settings_keep_screen_on)
        keepOnCheck.setTextColor(Color.WHITE)
        keepOnCheck.isChecked = prefs.keepScreenOn
        column.addView(keepOnCheck)
        column.addView(label(tr(R.string.settings_keep_screen_on_help)))
        standbyAwakeCheck = CheckBox(this)
        standbyAwakeCheck.text = tr(R.string.settings_standby_awake)
        standbyAwakeCheck.setTextColor(Color.WHITE)
        standbyAwakeCheck.isChecked = prefs.standbyStayAwake
        column.addView(standbyAwakeCheck)
        column.addView(label(tr(R.string.settings_standby_awake_help)))
        standbyZeroCheck = CheckBox(this)
        standbyZeroCheck.text = tr(R.string.settings_standby_zero)
        standbyZeroCheck.setTextColor(Color.WHITE)
        standbyZeroCheck.isChecked = prefs.standbyZeroBrightness
        column.addView(standbyZeroCheck)
        column.addView(label(tr(R.string.settings_standby_zero_help)))

        // Écran de veille : activation et délai (son contenu est dans les services)
        column.addView(heading(tr(R.string.settings_screensaver), 18f))
        saverCheck = CheckBox(this)
        saverCheck.text = tr(R.string.settings_screensaver_check)
        saverCheck.setTextColor(Color.WHITE)
        saverCheck.isChecked = prefs.screensaverEnabled
        column.addView(saverCheck)
        column.addView(label(tr(R.string.settings_screensaver_delay)))
        saverField = field(prefs.screensaverSeconds.toString(), "300", InputType.TYPE_CLASS_NUMBER)
        column.addView(saverField)

        // Écran éteint chaque nuit
        column.addView(heading(tr(R.string.settings_schedule_title), 18f))
        scheduleCheck = CheckBox(this)
        scheduleCheck.text = tr(R.string.settings_schedule)
        scheduleCheck.setTextColor(Color.WHITE)
        scheduleCheck.isChecked = prefs.scheduleEnabled
        column.addView(scheduleCheck)
        val times = LinearLayout(this)
        times.orientation = LinearLayout.HORIZONTAL
        sleepField = timeButton(prefs.sleepTime)
        wakeField = timeButton(prefs.wakeTime)
        val offLabel = label(tr(R.string.settings_schedule_off))
        offLabel.setPadding(0, offLabel.paddingTop, dp(4), offLabel.paddingBottom)
        times.addView(offLabel)
        times.gravity = Gravity.CENTER_VERTICAL
        times.addView(sleepField, LinearLayout.LayoutParams(dp(96), WRAP_CONTENT))
        val onLabel = label(tr(R.string.settings_schedule_on))
        onLabel.setPadding(dp(24), onLabel.paddingTop, dp(4), onLabel.paddingBottom)
        times.addView(onLabel)
        times.addView(wakeField, LinearLayout.LayoutParams(dp(96), WRAP_CONTENT))
        column.addView(times)

        // Détection de mouvement (caméra frontale)
        column.addView(heading(tr(R.string.settings_motion_title), 18f))
        motionCheck = CheckBox(this)
        motionCheck.text = tr(R.string.settings_motion)
        motionCheck.setTextColor(Color.WHITE)
        motionCheck.isChecked = prefs.motionEnabled
        column.addView(motionCheck)
        column.addView(label(tr(R.string.settings_motion_help)))
        column.addView(label(tr(R.string.settings_motion_off)))
        motionOffField = field(prefs.motionOffSeconds.toString(), "0", InputType.TYPE_CLASS_NUMBER)
        column.addView(motionOffField)

        column.addView(heading(tr(R.string.settings_permissions), 18f))
        statusText = TextView(this)
        statusText.setTextColor(0xFFB0C4E0.toInt())
        statusText.textSize = 14f
        statusText.setLineSpacing(0f, 1.3f)
        column.addView(statusText)
        column.addView(button(tr(R.string.settings_set_home)) {
            open(Intent(Settings.ACTION_HOME_SETTINGS))
        })
        column.addView(button(tr(R.string.settings_allow_overlay)) {
            open(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        })
        // Version Google Play : pas de service d'accessibilité
        if (!BuildConfig.PLAY_STORE) column.addView(button(tr(R.string.settings_enable_activity)) {
            open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        column.addView(button(tr(R.string.settings_exit_kiosk)) {
            toast(tr(R.string.settings_choose_home))
            open(Intent(Settings.ACTION_HOME_SETTINGS))
        })

        column.addView(heading(tr(R.string.backup_title), 18f))
        column.addView(label(tr(R.string.backup_help)))
        column.addView(button(tr(R.string.backup_export)) { SettingsBackup.startExport(this) })
        column.addView(button(tr(R.string.backup_import)) { SettingsBackup.startImport(this) })

        column.addView(heading(tr(R.string.settings_updates), 18f))
        if (BuildConfig.PLAY_STORE) column.addView(label(tr(R.string.updates_play)))
        updateText = TextView(this)
        updateText.setTextColor(0xFFB0C4E0.toInt())
        updateText.textSize = 14f
        updateText.setLineSpacing(0f, 1.3f)
        column.addView(updateText)
        updateCheck = CheckBox(this)
        updateCheck.text = tr(R.string.settings_auto_update)
        updateCheck.setTextColor(Color.WHITE)
        updateCheck.isChecked = prefs.autoUpdate
        betaCheck = CheckBox(this)
        betaCheck.text = tr(R.string.settings_allow_beta)
        betaCheck.setTextColor(Color.WHITE)
        betaCheck.isChecked = prefs.allowBeta
        // Version Google Play : les mises à jour passent par le Play Store
        if (!BuildConfig.PLAY_STORE && BuildConfig.SELF_UPDATE) {
            column.addView(updateCheck)
            column.addView(label(tr(R.string.settings_auto_update_help)))
            column.addView(betaCheck)
            column.addView(label(tr(R.string.settings_allow_beta_help)))
            column.addView(button(tr(R.string.settings_allow_install)) {
                // Avant Android 8, « sources inconnues » est un réglage global de la page Sécurité
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    open(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
                } else {
                    open(Intent(Settings.ACTION_SECURITY_SETTINGS))
                }
            })
            column.addView(button(tr(R.string.settings_check_now)) { Updater.check(this, install = true, beta = betaCheck.isChecked) })
        }

        // Onglet « Applis Dock » : la liste complète, dépliée
        val dockPage = pages[TAB_DOCK]
        dockPage.addView(label(tr(R.string.settings_dock_help)))
        for (app in Apps.listLaunchable(this)) dockPage.addView(appRow(app))

        // ===== 3. Services (Home Assistant et Gladys) =====
        column = pages[TAB_SERVICES]
        // Réveils
        column.addView(heading(tr(R.string.alarm_section), 18f))
        column.addView(label(tr(R.string.alarm_help)))
        alarmList = LinearLayout(this)
        alarmList.orientation = LinearLayout.VERTICAL
        column.addView(alarmList)
        refreshAlarms()
        column.addView(button(tr(R.string.alarm_add)) { addAlarm() })
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            getSystemService(android.app.AlarmManager::class.java)?.canScheduleExactAlarms() == false
        ) {
            column.addView(button(tr(R.string.alarm_exact)) {
                open(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))
            })
        }

        // Calendrier
        column.addView(heading(tr(R.string.calendar_title), 18f))
        calendarCheck = CheckBox(this)
        calendarCheck.text = tr(R.string.calendar_in_dock)
        calendarCheck.setTextColor(Color.WHITE)
        calendarCheck.isChecked = prefs.calendarInDock
        column.addView(calendarCheck)

        column.addView(heading(tr(R.string.settings_charge_title), 18f))
        chargeCheck = CheckBox(this)
        chargeCheck.text = tr(R.string.settings_charge_enable)
        chargeCheck.setTextColor(Color.WHITE)
        chargeCheck.isChecked = prefs.chargeEnabled
        column.addView(chargeCheck)
        column.addView(label(tr(R.string.settings_charge_help)))
        column.addView(label(tr(R.string.settings_charge_low)))
        chargeLowField = field(prefs.chargeLow.toString(), "30", InputType.TYPE_CLASS_NUMBER)
        column.addView(chargeLowField)
        column.addView(label(tr(R.string.settings_charge_high)))
        chargeHighField = field(prefs.chargeHigh.toString(), "80", InputType.TYPE_CLASS_NUMBER)
        column.addView(chargeHighField)

        // MQTT (Gladys Assistant, ou tout broker) : capteurs, commandes et gestion de la charge
        column.addView(heading(tr(R.string.settings_mqtt_title), 18f))
        mqttStatusText = label("")
        column.addView(mqttStatusText)
        mqttCheck = CheckBox(this)
        mqttCheck.text = tr(R.string.settings_mqtt_enable)
        mqttCheck.setTextColor(Color.WHITE)
        mqttCheck.isChecked = prefs.mqttEnabled
        column.addView(mqttCheck)
        column.addView(label(tr(R.string.settings_mqtt_help)))
        mqttHostField = field(prefs.mqttHost, tr(R.string.settings_mqtt_host), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        column.addView(mqttHostField)
        mqttPortField = field(prefs.mqttPort.toString(), "1883", InputType.TYPE_CLASS_NUMBER)
        column.addView(mqttPortField)
        mqttUserField = field(prefs.mqttUser, tr(R.string.settings_mqtt_user), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
        column.addView(mqttUserField)
        mqttPasswordField = field(prefs.mqttPassword, tr(R.string.settings_mqtt_password), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        column.addView(secret(mqttPasswordField))
        column.addView(button(tr(R.string.test_mqtt)) {
            val host = mqttHostField.text.toString().trim()
            if (host.isEmpty()) {
                toast(tr(R.string.error_mqtt_host))
                return@button
            }
            toast(tr(R.string.autologin_test_running))
            ConnectionTests.mqtt(host, mqttPortField.text.toString().trim().toIntOrNull() ?: 1883,
                mqttUserField.text.toString().trim(), mqttPasswordField.text.toString()) { _, message ->
                showResult("MQTT", message)
            }
        })

        // Écran de veille photos
        column.addView(heading(tr(R.string.settings_photos_title), 18f))
        column.addView(label(tr(R.string.photos_help)))
        immichCheck = CheckBox(this)
        immichCheck.text = tr(R.string.photos_immich_enable)
        immichCheck.setTextColor(Color.WHITE)
        immichCheck.isChecked = prefs.immichEnabled
        column.addView(immichCheck)
        immichPanel = LinearLayout(this)
        immichPanel.orientation = LinearLayout.VERTICAL
        immichUrlField = field(prefs.immichUrl, tr(R.string.photos_immich_url), InputType.TYPE_TEXT_VARIATION_URI)
        immichPanel.addView(immichUrlField)
        immichKeyField = field(prefs.immichKey, tr(R.string.photos_immich_key), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        immichPanel.addView(secret(immichKeyField))
        immichAlbumField = field(prefs.immichAlbum, tr(R.string.photos_immich_album), InputType.TYPE_TEXT_VARIATION_URI)
        immichPanel.addView(immichAlbumField)
        immichPanel.addView(button(tr(R.string.test_immich)) {
            val url = immichUrlField.text.toString().trim()
            val key = immichKeyField.text.toString().trim()
            val album = immichAlbumField.text.toString().trim()
            if (url.isEmpty() || key.isEmpty() || album.isEmpty()) {
                toast(tr(R.string.test_immich_missing))
                return@button
            }
            toast(tr(R.string.autologin_test_running))
            ConnectionTests.immich(url, key, album) { _, message -> showResult("Immich", message) }
        })
        column.addView(immichPanel)
        immichPanel.visibility = if (immichCheck.isChecked) View.VISIBLE else View.GONE
        immichCheck.setOnCheckedChangeListener { _, checked -> immichPanel.visibility = if (checked) View.VISIBLE else View.GONE }
        photoFolderText = label(if (prefs.photoFolder.isBlank()) tr(R.string.photos_folder_none) else tr(R.string.photos_folder_set, Uri.parse(prefs.photoFolder).lastPathSegment ?: ""))
        column.addView(photoFolderText)
        column.addView(button(tr(R.string.photos_folder_choose)) {
            try {
                startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), REQUEST_PHOTO_FOLDER)
            } catch (e: Exception) {
                toast(tr(R.string.photos_folder_unavailable))
            }
        })
        column.addView(button(tr(R.string.photos_folder_clear)) {
            prefs.photoFolder = ""
            photoFolderText.text = tr(R.string.photos_folder_none)
        })
        column.addView(label(tr(R.string.photos_seconds)))
        photoSecondsField = field(prefs.photoSeconds.toString(), "15", InputType.TYPE_CLASS_NUMBER)
        column.addView(photoSecondsField)
        photoScheduleCheck = CheckBox(this)
        photoScheduleCheck.text = tr(R.string.photos_schedule)
        photoScheduleCheck.setTextColor(Color.WHITE)
        photoScheduleCheck.isChecked = prefs.photoScheduleEnabled
        column.addView(photoScheduleCheck)
        column.addView(label(tr(R.string.photos_schedule_help)))
        photoSchedulePanel = LinearLayout(this)
        photoSchedulePanel.orientation = LinearLayout.VERTICAL
        photoSlotsBox = LinearLayout(this)
        photoSlotsBox.orientation = LinearLayout.VERTICAL
        photoSchedulePanel.addView(photoSlotsBox)
        prefs.photoSlots.ifEmpty { listOf(PhotoSchedule.DEFAULT_SLOT) }.forEach { addPhotoSlot(it) }
        photoSchedulePanel.addView(button("+ " + tr(R.string.photos_slot_add)) {
            if (photoSlotRows.size >= PhotoSchedule.MAX_SLOTS) toast(tr(R.string.photos_slot_max)) else addPhotoSlot(PhotoSchedule.DEFAULT_SLOT)
        })
        photoOffCheck = CheckBox(this)
        photoOffCheck.text = tr(R.string.photos_screen_off)
        photoOffCheck.setTextColor(Color.WHITE)
        photoOffCheck.isChecked = prefs.photoScreenOffOutside
        photoSchedulePanel.addView(photoOffCheck)
        photoSchedulePanel.addView(label(tr(R.string.photos_screen_off_help)))
        column.addView(photoSchedulePanel)
        photoSchedulePanel.visibility = if (photoScheduleCheck.isChecked) View.VISIBLE else View.GONE
        photoScheduleCheck.setOnCheckedChangeListener { _, checked ->
            photoSchedulePanel.visibility = if (checked) View.VISIBLE else View.GONE
            if (checked && photoSlotRows.isEmpty()) addPhotoSlot(PhotoSchedule.DEFAULT_SLOT)
        }
        column.addView(label(tr(R.string.settings_saver_url)))
        saverUrlField = field(prefs.screensaverUrl, tr(R.string.settings_saver_url_hint), InputType.TYPE_TEXT_VARIATION_URI)
        column.addView(saverUrlField)

        // Réglages à distance : page web servie par la tablette (désactivée par défaut)
        column.addView(heading(tr(R.string.web_title), 18f))
        webCheck = CheckBox(this)
        webCheck.text = tr(R.string.web_enable)
        webCheck.setTextColor(Color.WHITE)
        webCheck.isChecked = prefs.webEnabled
        column.addView(webCheck)
        column.addView(label(tr(R.string.web_help)))
        column.addView(label(tr(R.string.field_port)))
        webPortField = field(prefs.webPort.toString(), WebSettingsServer.DEFAULT_PORT.toString(), InputType.TYPE_CLASS_NUMBER)
        column.addView(webPortField)
        column.addView(label(tr(R.string.web_code)))
        webCodeField = field(prefs.webToken, "", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
        column.addView(webCodeField)
        webAddressText = label("")
        webAddressText.setTextIsSelectable(true)
        column.addView(webAddressText)
        column.addView(button(tr(R.string.web_code_new)) {
            webCodeField.setText(WebSettingsServer.newToken())
        })
        refreshWebInfo()

        // ===== 4. Services HA (propres à Home Assistant) =====
        column = pages[TAB_SERVICES_HA]
        column.addView(label(tr(R.string.settings_services_ha_help)))
        column.addView(heading(tr(R.string.settings_sendspin_title), 18f))
        sendspinCheck = CheckBox(this)
        sendspinCheck.text = tr(R.string.settings_sendspin)
        sendspinCheck.setTextColor(Color.WHITE)
        sendspinCheck.isChecked = prefs.sendspinEnabled
        column.addView(sendspinCheck)
        column.addView(label(tr(R.string.settings_sendspin_help)))
        column.addView(label(tr(R.string.settings_music_assistant_url)))
        musicUrlField = field(prefs.musicAssistantUrl, tr(R.string.settings_music_assistant_url_hint), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        column.addView(musicUrlField)
        musicSameCheck = CheckBox(this)
        musicSameCheck.text = tr(R.string.settings_music_same_login)
        musicSameCheck.setTextColor(Color.WHITE)
        musicSameCheck.isChecked = prefs.musicUseHaLogin
        column.addView(musicSameCheck)
        column.addView(label(tr(R.string.settings_music_login_help)))
        musicLoginPanel = LinearLayout(this)
        musicLoginPanel.orientation = LinearLayout.VERTICAL
        musicLoginPanel.addView(label(tr(R.string.settings_music_user)))
        musicUserField = field(prefs.musicUser, "", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
        musicLoginPanel.addView(musicUserField)
        musicLoginPanel.addView(label(tr(R.string.settings_music_password)))
        musicPasswordField = field(prefs.musicPassword, "••••••", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        musicLoginPanel.addView(secret(musicPasswordField))
        column.addView(musicLoginPanel)
        musicLoginPanel.visibility = if (musicSameCheck.isChecked) View.GONE else View.VISIBLE
        musicSameCheck.setOnCheckedChangeListener { _, checked -> musicLoginPanel.visibility = if (checked) View.GONE else View.VISIBLE }
        column.addView(label(tr(when (AppState.sendspinStatus) {
            "waiting" -> R.string.sendspin_waiting
            "connected" -> R.string.sendspin_connected
            "playing" -> R.string.sendspin_playing
            "error" -> R.string.sendspin_error
            else -> R.string.sendspin_off
        })))

        // Proxy Bluetooth ESPHome : annonces BLE des appareils proches transmises à HA
        column.addView(heading(tr(R.string.settings_ble_title), 18f))
        bleStatusText = label("")
        column.addView(bleStatusText)
        bleCheck = CheckBox(this)
        bleCheck.text = tr(R.string.settings_ble_enable)
        bleCheck.setTextColor(Color.WHITE)
        bleCheck.isChecked = prefs.bleProxyEnabled
        column.addView(bleCheck)
        column.addView(label(tr(R.string.settings_ble_help)))
        column.addView(button(tr(R.string.settings_allow_ble)) { requestBlePermissions() })

        column.addView(heading("Jarvis", 18f))
        jarvisText = TextView(this)
        jarvisText.setTextColor(0xFFB0C4E0.toInt())
        jarvisText.textSize = 14f
        jarvisText.setLineSpacing(0f, 1.3f)
        column.addView(jarvisText)
        jarvisCheck = CheckBox(this)
        jarvisCheck.text = tr(R.string.settings_jarvis_listen)
        jarvisCheck.setTextColor(Color.WHITE)
        jarvisCheck.isChecked = prefs.jarvisWakeWord
        column.addView(jarvisCheck)
        onDeviceCheck = CheckBox(this)
        onDeviceCheck.text = tr(R.string.settings_jarvis_on_device)
        onDeviceCheck.setTextColor(Color.WHITE)
        onDeviceCheck.isChecked = prefs.jarvisOnDevice
        column.addView(onDeviceCheck)
        column.addView(label(tr(R.string.settings_sensitivity)))
        sensitivityGroup = RadioGroup(this)
        val levels = listOf(
            tr(R.string.sensitivity_normal), tr(R.string.sensitivity_high), tr(R.string.sensitivity_very_high),
            tr(R.string.sensitivity_low)
        )
        Jarvis.SENSITIVITY_ORDER.forEach { index ->
            val text = levels[index]
            val choice = RadioButton(this)
            choice.id = View.generateViewId()
            choice.text = text
            choice.tag = index
            choice.setTextColor(Color.WHITE)
            sensitivityGroup.addView(choice)
            if (index == prefs.jarvisSensitivity) sensitivityGroup.check(choice.id)
        }
        column.addView(sensitivityGroup)
        column.addView(label(tr(R.string.voice_help)))
        column.addView(button(tr(R.string.voice_learn)) { VoiceTraining(this).start() })
        column.addView(button(tr(R.string.voice_forget)) {
            VoiceVerifier.forget(this)
            ApiService.instance?.jarvis?.reloadVoiceSettings()
            updateJarvisStatus()
            toast(tr(R.string.voice_forgotten))
        })
        column.addView(button(tr(R.string.settings_allow_mic)) {
            if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                toast(tr(R.string.settings_mic_already))
            } else {
                requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), MainActivity.REQUEST_MIC)
            }
        })
        listenOffCheck = CheckBox(this)
        listenOffCheck.text = tr(R.string.settings_listen_screen_off)
        listenOffCheck.setTextColor(Color.WHITE)
        listenOffCheck.isChecked = prefs.listenScreenOff
        column.addView(listenOffCheck)
        column.addView(button(tr(R.string.settings_test_jarvis)) { ApiService.instance?.jarvis?.talk() })

        // Crédits en bas des réglages généraux ; les liens y sont aussi sur un écran étroit
        val wideBar = resources.configuration.screenWidthDp >= 600
        column = pages[TAB_GENERAL]
        val credits = label(tr(R.string.about_credits, BuildConfig.VERSION_NAME))
        credits.gravity = Gravity.CENTER
        credits.setPadding(0, dp(28), 0, dp(4))
        column.addView(credits, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, WRAP_CONTENT))
        if (!wideBar) {
            val links = linkIcons(dp(43))
            links.gravity = Gravity.CENTER
            column.addView(links, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, WRAP_CONTENT))
        }

        val content = android.widget.FrameLayout(this)
        val scrolls = pages.map { page ->
            val scroll = ScrollView(this)
            scroll.addView(page)
            content.addView(scroll, android.widget.FrameLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT))
            scroll
        }

        // Barre fixe, 1re ligne : titre, liens, langue, Enregistrer, Quitter
        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.VERTICAL
        bar.setPadding(dp(16), dp(8), dp(16), dp(8))
        bar.setBackgroundColor(0xFF0A1634.toInt())
        bar.elevation = dp(4).toFloat()
        val actions = LinearLayout(this)
        actions.orientation = LinearLayout.HORIZONTAL
        actions.gravity = Gravity.CENTER_VERTICAL
        val title = TextView(this)
        // Écran étroit : pas de titre, la place va aux liens et aux boutons
        title.text = if (resources.configuration.screenWidthDp >= 1000) tr(R.string.settings_title) else ""
        title.textSize = 18f
        title.setTextColor(0xFF3FD4FF.toInt())
        title.isSingleLine = true
        title.ellipsize = android.text.TextUtils.TruncateAt.END
        title.setPadding(dp(8), 0, dp(16), 0)
        actions.addView(title, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        if (wideBar) actions.addView(linkIcons(dp(34)))
        languageButton = tab(languageLabel()) { chooseLanguage() }
        actions.addView(languageButton)
        val saveButton = tab(tr(R.string.settings_save)) { save(close = false) }
        styleTab(saveButton, true)
        actions.addView(saveButton)
        val quitButton = tab(tr(R.string.settings_quit)) { quit() }
        (quitButton.layoutParams as LinearLayout.LayoutParams).marginEnd = 0
        actions.addView(quitButton)
        bar.addView(actions)

        // 2e ligne : les onglets
        val tabRow = LinearLayout(this)
        tabRow.orientation = LinearLayout.HORIZONTAL
        tabRow.setPadding(0, dp(8), 0, 0)
        tabs = TAB_NAMES.mapIndexed { i, text -> tab(tr(text)) { selectTab(i) }.also { tabRow.addView(it) } }
        tabPages = scrolls
        val tabScroll = android.widget.HorizontalScrollView(this)
        tabScroll.isHorizontalScrollBarEnabled = false
        tabScroll.addView(tabRow)
        bar.addView(tabScroll)
        selectTab(TAB_CONNECTION)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(0xFF050C1E.toInt())
        root.addView(bar, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, WRAP_CONTENT))
        root.addView(content, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
    }

    private var tabs: List<TextView> = emptyList()
    private var tabPages: List<View> = emptyList()

    /** Affiche la page de l'onglet [index] (public pour les aperçus Robolectric). */
    fun selectTab(index: Int) {
        tabPages.forEachIndexed { i, page -> page.visibility = if (i == index) View.VISIBLE else View.GONE }
        tabs.forEachIndexed { i, t -> styleTab(t, i == index) }
    }

    private fun languageName(tag: String) = when (tag) {
        "fr" -> "Français"
        "en" -> "English"
        "de" -> "Deutsch"
        "es" -> "Español"
        else -> tr(R.string.language_system)
    }

    private fun languageLabel() = "🌐 " + languageName(chosenLanguage) + " ▾"

    /** Choix de la langue de l'appli : appliqué (avec relance de l'appli) à l'enregistrement. */
    private fun chooseLanguage() {
        val choices = Language.CHOICES.toList()
        AlertDialog.Builder(this)
            .setTitle(tr(R.string.settings_language))
            .setSingleChoiceItems(choices.map { languageName(it) }.toTypedArray(), choices.indexOf(chosenLanguage)) { dialog, which ->
                chosenLanguage = choices[which]
                languageButton.text = languageLabel()
                dialog.dismiss()
            }
            .setNegativeButton(tr(R.string.cancel), null)
            .show()
    }

    /** Quitter sans enregistrer (comme la touche retour). */
    private fun quit() {
        if (!prefs.isConfigured) toast(tr(R.string.settings_save_first)) else finish()
    }

    /** Liens McFly (site, réseaux, soutien) en petites icônes rondes. */
    private fun linkIcons(size: Int): LinearLayout {
        val links = LinearLayout(this)
        links.orientation = LinearLayout.HORIZONTAL
        links.gravity = Gravity.CENTER_VERTICAL
        for ((icon, name, url) in listOf(
            Triple(R.drawable.ic_link_web, "mcflypartages.fr", "https://mcflypartages.fr"),
            Triple(R.drawable.ic_link_mastodon, "Mastodon @McFlyPartages@mastodon.social", "https://mastodon.social/@McFlyPartages"),
            Triple(R.drawable.ic_link_facebook, "Facebook McFlyPartages", "https://www.facebook.com/McFlyPartages"),
            Triple(R.drawable.ic_link_x, "X @McFlyPartages", "https://x.com/McFlyPartages"),
            Triple(R.drawable.ic_link_tipeee, "Tipeee McFlyPartages", "https://fr.tipeee.com/mcflypartages"),
            Triple(R.drawable.ic_link_kofi, "Ko-fi McFlyPartages", "https://ko-fi.com/mcflypartages")
        )) {
            val view = ImageView(this)
            view.setImageResource(icon)
            view.contentDescription = name
            val inner = size / 5
            view.setPadding(inner, inner, inner, inner)
            val round = android.graphics.drawable.GradientDrawable()
            round.shape = android.graphics.drawable.GradientDrawable.OVAL
            round.setColor(0xFF0C1C3E.toInt())
            view.background = round
            view.setOnClickListener { open(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            val params = LinearLayout.LayoutParams(size, size)
            params.setMargins(dp(4), dp(4), dp(4), dp(4))
            links.addView(view, params)
        }
        val spacing = View(this)
        links.addView(spacing, LinearLayout.LayoutParams(dp(12), 1))
        return links
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
        updateHaStatus()
        updateText.text = updateLine(Updater.status)
        updateJarvisStatus()
        Updater.addListener(updateListener)
        mqttStatusText.post(mqttStatusRefresh)
    }

    /** L'état MQTT change tout seul (connexion, erreur) : rafraîchi tant que l'écran est ouvert. */
    private val mqttStatusRefresh = object : Runnable {
        override fun run() {
            val service = ApiService.instance
            mqttStatusText.text = when (service?.mqttStatus) {
                "connected" -> tr(R.string.mqtt_connected, "${service.friendlyName} (${service.deviceName})")
                "connecting" -> tr(R.string.mqtt_connecting)
                "error" -> tr(R.string.mqtt_error, service.mqttError)
                else -> tr(R.string.mqtt_off)
            }
            bleStatusText.text = BleProxy.statusText(this@SettingsActivity)
            mqttStatusText.postDelayed(this, 2_000)
        }
    }

    override fun onPause() {
        mqttStatusText.removeCallbacks(mqttStatusRefresh)
        Updater.removeListener(updateListener)
        super.onPause()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == MainActivity.REQUEST_CAMERA) ApiService.instance?.applyMotionSettings()
        if (requestCode == REQUEST_BLE) ApiService.instance?.applyBleProxy()
        if (requestCode == MainActivity.REQUEST_MIC) {
            ApiService.instance?.onMicrophoneChanged()
            updateJarvisStatus()
        }
    }

    fun updateJarvisStatus() {
        val mic = checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val state = ApiService.instance?.jarvis?.state
        jarvisText.text = listOf(
            if (mic) tr(R.string.jarvis_mic_ok) else tr(R.string.jarvis_mic_missing),
            when (state) {
                Jarvis.State.WAITING -> tr(R.string.jarvis_status_waiting)
                Jarvis.State.OFF, null -> tr(R.string.jarvis_status_off)
                else -> tr(R.string.jarvis_status_busy)
            },
            if (ApiService.instance?.jarvis?.detectsOnDevice == true) {
                tr(R.string.jarvis_detect_tablet)
            } else {
                tr(R.string.jarvis_detect_ha)
            },
            (ApiService.instance?.jarvis?.learnedVoices ?: 0).let {
                if (it > 0) tr(R.string.voice_count, it) else tr(R.string.voice_none)
            }
        ).joinToString("\n")
    }

    private fun updateLine(status: String): String {
        val allowed = canInstallPackages()
        return tr(R.string.update_installed_version, BuildConfig.VERSION_NAME) + "\n" +
            (if (allowed) tr(R.string.update_install_allowed) else tr(R.string.update_install_denied)) +
            "\n$status"
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == REQUEST_PHOTO_FOLDER) {
            val tree = data?.data
            if (resultCode == RESULT_OK && tree != null) {
                try {
                    contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (e: Exception) {
                    // autorisation temporaire seulement
                }
                prefs.photoFolder = tree.toString()
                photoFolderText.text = tr(R.string.photos_folder_set, tree.lastPathSegment ?: "")
            }
            return
        }
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (resultCode != RESULT_OK || uri == null) return
        when (requestCode) {
            SettingsBackup.REQUEST_EXPORT ->
                toast(tr(if (SettingsBackup.write(this, uri)) R.string.backup_saved else R.string.backup_failed))
            SettingsBackup.REQUEST_IMPORT -> {
                if (SettingsBackup.read(this, uri)) {
                    toast(tr(R.string.backup_restored))
                    window.decorView.postDelayed({ SettingsBackup.restartApp(this) }, 1_500)
                } else {
                    toast(tr(R.string.backup_invalid))
                }
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (!prefs.isConfigured) {
            toast(tr(R.string.settings_save_first))
        } else {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }

    /** [close] : on quitte les réglages après l'enregistrement ; sinon on reste. */
    private fun save(close: Boolean) {
        val platform = (platformGroup.findViewById<RadioButton>(platformGroup.checkedRadioButtonId)?.tag as? String) ?: Prefs.PLATFORM_HA
        val gladysActive = platform == Prefs.PLATFORM_GLADYS
        // La plateforme affichée doit être complète ; l'autre seulement si quelque chose est saisi
        val haProblem = if (!gladysActive || !haForm.isEmpty()) haForm.validate() else null
        val gladysProblem = if (gladysActive || !gladysForm.isEmpty()) gladysForm.validate() else null
        val pin = pinField.text.toString().trim()
        val delay = delayField.text.toString().trim().toIntOrNull() ?: 0
        val saverSeconds = saverField.text.toString().trim().toIntOrNull() ?: 0
        val chargeLow = chargeLowField.text.toString().trim().toIntOrNull() ?: -1
        val chargeHigh = chargeHighField.text.toString().trim().toIntOrNull() ?: -1
        val mqttHost = mqttHostField.text.toString().trim()
        val webPort = webPortField.text.toString().trim().toIntOrNull() ?: -1
        when {
            webCheck.isChecked && webPort !in 1024..65535 -> toast(tr(R.string.error_web_port))
            !WebSettingsServer.isValidToken(webCodeField.text.toString().trim()) -> toast(tr(R.string.error_web_code))
            mqttCheck.isChecked && mqttHost.isEmpty() -> toast(tr(R.string.error_mqtt_host))
            chargeCheck.isChecked && !mqttCheck.isChecked -> toast(tr(R.string.error_charge_mqtt))
            chargeCheck.isChecked && (chargeLow < 5 || chargeHigh > 100 || chargeHigh - chargeLow < 10) ->
                toast(tr(R.string.error_charge_levels))
            saverCheck.isChecked && saverSeconds < 10 -> toast(tr(R.string.error_saver_delay))
            haProblem != null -> toast(tr(R.string.platform_ha) + " : " + haProblem)
            gladysProblem != null -> toast(tr(R.string.platform_gladys) + " : " + gladysProblem)
            gladysLockCheck.isChecked && gladysDashboardPath().isEmpty() -> toast(tr(R.string.error_gladys_lock))
            pin.length < 4 -> toast(tr(R.string.error_pin))
            delay < 10 -> toast(tr(R.string.error_delay))
            else -> {
                prefs.platform = platform
                AppState.platformOverride = null
                val language = chosenLanguage
                val languageChanged = language != prefs.language
                haForm.store()
                prefs.haUser = haUserField.text.toString().trim()
                prefs.haPassword = haPasswordField.text.toString()
                prefs.haDashboard = haDashboardField.text.toString().trim()
                gladysForm.store()
                prefs.gladysUser = gladysUserField.text.toString().trim()
                prefs.gladysPassword = gladysPasswordField.text.toString()
                prefs.gladysDashboard = gladysDashboardPath()
                prefs.gladysDashboardLocked = gladysLockCheck.isChecked
                prefs.gladysAllowedDashboards = gladysAllowedPaths()
                val bleChanged = prefs.bleProxyEnabled != bleCheck.isChecked
                prefs.bleProxyEnabled = bleCheck.isChecked
                if (bleCheck.isChecked && !BleProxy.hasPermissions(this)) requestBlePermissions()
                if (bleChanged) ApiService.instance?.applyBleProxy(featuresChanged = true)
                prefs.pin = pin
                prefs.returnSeconds = delay
                prefs.screensaverEnabled = saverCheck.isChecked
                prefs.autoUpdate = updateCheck.isChecked
                prefs.allowBeta = betaCheck.isChecked
                prefs.screensaverUrl = saverUrlField.text.toString().trim()
                prefs.immichEnabled = immichCheck.isChecked
                prefs.immichUrl = immichUrlField.text.toString().trim()
                prefs.immichKey = immichKeyField.text.toString().trim()
                prefs.immichAlbum = immichAlbumField.text.toString().trim()
                photoSecondsField.text.toString().toIntOrNull()?.let { prefs.photoSeconds = it }
                zoomField.text.toString().toIntOrNull()?.let { prefs.zoom = it }
                prefs.startOnBoot = bootCheck.isChecked
                prefs.keepScreenOn = keepOnCheck.isChecked
                prefs.standbyStayAwake = standbyAwakeCheck.isChecked
                prefs.standbyZeroBrightness = standbyZeroCheck.isChecked
                prefs.listenScreenOff = listenOffCheck.isChecked
                prefs.sendspinEnabled = sendspinCheck.isChecked
                prefs.musicAssistantUrl = musicUrlField.text.toString()
                prefs.musicUseHaLogin = musicSameCheck.isChecked
                prefs.musicUser = musicUserField.text.toString()
                prefs.musicPassword = musicPasswordField.text.toString()
                prefs.photoScheduleEnabled = photoScheduleCheck.isChecked
                prefs.photoScreenOffOutside = photoOffCheck.isChecked
                prefs.photoSlots = photoSlotRows.mapNotNull { row ->
                    val days = row.days.filterValues { it.isChecked }.keys.toList()
                    val from = row.from.text.toString().trim()
                    val to = row.to.text.toString().trim()
                    if (days.isEmpty() || PhotoSchedule.minutes(from) == null || PhotoSchedule.minutes(to) == null) null
                    else PhotoSchedule.Slot(days, from, to)
                }
                ApiService.instance?.applySendspin()
                prefs.calendarInDock = calendarCheck.isChecked
                prefs.scheduleEnabled = scheduleCheck.isChecked
                sleepField.text.toString().trim().let { if (Regex("^\\d{1,2}[:hH]\\d{0,2}$").matches(it)) prefs.sleepTime = it }
                wakeField.text.toString().trim().let { if (Regex("^\\d{1,2}[:hH]\\d{0,2}$").matches(it)) prefs.wakeTime = it }
                prefs.allowedUrls = allowedField.text.toString().trim()
                prefs.systemBrightness = systemBrightnessCheck.isChecked
                if (systemBrightnessCheck.isChecked && !Settings.System.canWrite(this)) {
                    try {
                        startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName")))
                    } catch (e: Exception) {
                        // écran indisponible
                    }
                }
                AppState.controller?.applyScreen()
                val wakeChanged = prefs.jarvisWakeWord != jarvisCheck.isChecked
                prefs.jarvisWakeWord = jarvisCheck.isChecked
                val modeChanged = prefs.jarvisOnDevice != onDeviceCheck.isChecked
                if (modeChanged && onDeviceCheck.isChecked) WakeWordDetector.clearCrash(this)
                prefs.jarvisOnDevice = onDeviceCheck.isChecked
                prefs.motionEnabled = motionCheck.isChecked
                if (motionCheck.isChecked &&
                    checkSelfPermission(android.Manifest.permission.CAMERA) != android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    requestPermissions(arrayOf(android.Manifest.permission.CAMERA), MainActivity.REQUEST_CAMERA)
                }
                prefs.motionOffSeconds = motionOffField.text.toString().trim().toIntOrNull() ?: 0
                ApiService.instance?.applyMotionSettings()
                prefs.mqttEnabled = mqttCheck.isChecked
                prefs.mqttHost = mqttHost
                mqttPortField.text.toString().trim().toIntOrNull()?.let { prefs.mqttPort = it }
                prefs.mqttUser = mqttUserField.text.toString().trim()
                prefs.mqttPassword = mqttPasswordField.text.toString()
                prefs.chargeEnabled = chargeCheck.isChecked
                if (chargeCheck.isChecked) {
                    prefs.chargeLow = chargeLow
                    prefs.chargeHigh = chargeHigh
                }
                ApiService.instance?.applyMqtt()
                val webChanged = prefs.webEnabled != webCheck.isChecked || (webCheck.isChecked && prefs.webPort != webPort)
                prefs.webEnabled = webCheck.isChecked
                webCodeField.text.toString().trim().let { if (it != prefs.webToken) prefs.webToken = it }
                if (webPort in 1024..65535) prefs.webPort = webPort
                if (webChanged) {
                    ApiService.instance?.applyWebSettings()
                    ApiService.instance?.webServer?.lastError?.let { toast(it) }
                }
                refreshWebInfo()
                val level = sensitivityGroup.findViewById<RadioButton>(sensitivityGroup.checkedRadioButtonId)
                prefs.jarvisSensitivity = (level?.tag as? Int) ?: 0
                ApiService.instance?.jarvis?.reloadVoiceSettings()
                if (wakeChanged || modeChanged) ApiService.instance?.jarvis?.onSettingsChanged()
                if (saverSeconds >= 10) prefs.screensaverSeconds = saverSeconds
                prefs.dockApps = dockSelection.toList()
                prefs.videoApps = videoSelection.toSet()
                val checked = handleGroup.findViewById<RadioButton>(handleGroup.checkedRadioButtonId)
                prefs.handlePosition = (checked?.tag as? String) ?: Prefs.HANDLE_BOTTOM_RIGHT
                ApiService.instance?.onDockChanged()
                ApiService.instance?.reportSettings()
                toast(tr(R.string.settings_saved))
                if (languageChanged) {
                    // Nouvelle langue : on relance l'appli pour que tout (écrans, entités HA, MQTT) la prenne
                    prefs.language = language
                    toast(tr(R.string.language_restart))
                    window.decorView.postDelayed({ SettingsBackup.restartApp(this) }, 1_200)
                    return
                }
                if (close) finish()
            }
        }
    }

    private fun updateStatus() {
        val home = isDefaultHome()
        val overlay = Settings.canDrawOverlays(this)
        val activity = AppState.accessibilityActive
        statusText.text = listOf(
            (if (home) "✅ " else "⚠️ ") + tr(R.string.status_home) + (if (home) "" else "\n   " + tr(R.string.status_home_warning)),
            (if (overlay) tr(R.string.status_overlay_ok) else tr(R.string.status_overlay_missing)),
            if (BuildConfig.PLAY_STORE) null
            else if (activity) tr(R.string.status_activity_ok) else tr(R.string.status_activity_missing)
        ).filterNotNull().joinToString("\n")
    }

    private fun updateHaStatus() {
        val service = ApiService.instance
        val error = AppState.apiError
        val ip = localIpAddress() ?: tr(R.string.unknown_address)
        haStatusText.text = when {
            error != null -> "⚠️ $error"
            service == null -> tr(R.string.ha_service_stopped)
            service.connectedClients() > 0 -> tr(R.string.ha_connected, service.friendlyName, service.deviceName)
            else -> tr(R.string.ha_waiting, service.friendlyName, ip)
        } + if (service != null && error == null) {
            "\n" + tr(if (service.isEncrypted) R.string.encryption_on else R.string.encryption_off)
        } else {
            ""
        }
    }

    /** Code d'accès et adresse de la page web de réglages. */
    private fun refreshWebInfo() {
        val ip = localIpAddress() ?: "<ip>"
        val port = webPortField.text.toString().trim().toIntOrNull() ?: prefs.webPort
        webAddressText.text = tr(R.string.web_address, "http://$ip:$port")
    }

    private fun localIpAddress(): String? {
        val connectivity = getSystemService(ConnectivityManager::class.java) ?: return null
        val properties = connectivity.getLinkProperties(connectivity.activeNetwork) ?: return null
        return properties.linkAddresses
            .map { it.address }
            .firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
            ?.hostAddress
    }

    private fun isDefaultHome(): Boolean {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        @Suppress("DEPRECATION")
        val resolved = packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        return resolved?.activityInfo?.packageName == packageName
    }

    private fun open(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: Exception) {
            toast(tr(R.string.setting_missing))
        }
    }

    private fun appRow(app: LaunchableApp): View {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(0, dp(6), 0, dp(6))

        val icon = ImageView(this)
        icon.setImageDrawable(app.icon)
        row.addView(icon, LinearLayout.LayoutParams(dp(36), dp(36)))

        val name = TextView(this)
        name.text = app.label
        name.setTextColor(Color.WHITE)
        name.textSize = 15f
        name.setPadding(dp(12), 0, 0, 0)
        row.addView(name, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))

        val inDock = CheckBox(this)
        inDock.text = "Dock"
        inDock.setTextColor(Color.WHITE)
        inDock.isChecked = app.packageName in dockSelection
        inDock.setOnCheckedChangeListener { _, checked ->
            if (checked) {
                if (app.packageName !in dockSelection) dockSelection.add(app.packageName)
            } else {
                dockSelection.remove(app.packageName)
            }
        }
        row.addView(inDock)

        val video = CheckBox(this)
        video.text = tr(R.string.dock_video)
        video.setTextColor(Color.WHITE)
        video.isChecked = app.packageName in videoSelection
        video.setOnCheckedChangeListener { _, checked ->
            if (checked) videoSelection.add(app.packageName) else videoSelection.remove(app.packageName)
        }
        row.addView(video)
        return row
    }

    /** Heure « HH:mm » : un champ comme les autres ; un appui ouvre les roues heures / minutes. */
    private fun timeButton(value: String): TextView {
        val view = field(normalizeTime(value), "00:00", InputType.TYPE_NULL)
        view.isFocusable = false
        view.isCursorVisible = false
        view.gravity = Gravity.CENTER
        view.setOnClickListener {
            val (h, m) = normalizeTime(view.text.toString()).split(":").map { it.toInt() }
            // Thème Holo : roues des heures et des minutes, sur toutes les versions d'Android
            android.app.TimePickerDialog(this, android.R.style.Theme_Holo_Dialog, { _, hour, minute ->
                view.setText("%02d:%02d".format(hour, minute))
            }, h, m, true).show()
        }
        return view
    }

    /** « 7h », « 7:5 », « 07:05 » → « 07:05 ». */
    private fun normalizeTime(value: String): String {
        val parts = value.trim().split(':', 'h', 'H')
        val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 0
        val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        return "%02d:%02d".format(h, m)
    }

    /** Cadre arrondi d'une plateforme ; celui de la plateforme choisie est souligné en bleu. */
    private fun panel(): LinearLayout {
        val view = LinearLayout(this)
        view.orientation = LinearLayout.VERTICAL
        view.setPadding(dp(16), dp(4), dp(16), dp(16))
        return view
    }

    /** Une ligne de créneau : jours de la semaine, heures de début et de fin, bouton pour la retirer. */
    private fun addPhotoSlot(slot: PhotoSchedule.Slot) {
        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.setPadding(0, dp(8), 0, dp(8))
        val days = LinkedHashMap<String, CheckBox>()
        val daysRow = LinearLayout(this)
        daysRow.orientation = LinearLayout.HORIZONTAL
        for ((iso, name) in PhotoSchedule.dayNames(resources.configuration.locales[0])) {
            val box = CheckBox(this)
            box.text = name
            box.setTextColor(Color.WHITE)
            box.isChecked = iso in slot.days
            days[iso] = box
            daysRow.addView(box, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        }
        card.addView(daysRow)
        val hours = LinearLayout(this)
        hours.orientation = LinearLayout.HORIZONTAL
        hours.gravity = Gravity.CENTER_VERTICAL
        val from = timeButton(slot.from)
        val to = timeButton(slot.to)
        val fromLabel = label(tr(R.string.photos_schedule_from))
        fromLabel.setPadding(0, fromLabel.paddingTop, dp(4), fromLabel.paddingBottom)
        hours.addView(fromLabel)
        hours.addView(from, LinearLayout.LayoutParams(dp(96), WRAP_CONTENT))
        val toLabel = label(tr(R.string.photos_schedule_to))
        toLabel.setPadding(dp(24), toLabel.paddingTop, dp(4), toLabel.paddingBottom)
        hours.addView(toLabel)
        hours.addView(to, LinearLayout.LayoutParams(dp(96), WRAP_CONTENT))
        val row = SlotRow(card, days, from, to)
        val remove = TextView(this)
        remove.text = "✕"
        remove.textSize = 20f
        remove.setTextColor(0xFF3FD4FF.toInt())
        remove.setPadding(dp(24), dp(8), dp(8), dp(8))
        remove.contentDescription = tr(R.string.photos_slot_remove)
        remove.setOnClickListener {
            photoSlotsBox.removeView(card)
            photoSlotRows.remove(row)
        }
        hours.addView(remove)
        card.addView(hours)
        photoSlotsBox.addView(card)
        photoSlotRows.add(row)
    }

    private val loginTester by lazy { AutoLogin(prefs) {} }

    /** Vérifie adresse, compte et mot de passe saisis (même s'ils ne sont pas encore enregistrés). */
    private fun testButton(gladys: Boolean): Button = button(tr(R.string.settings_test_login)) {
        val addresses = (if (gladys) gladysForm else haForm).addresses()
        val user = (if (gladys) gladysUserField else haUserField).text.toString().trim()
        val password = (if (gladys) gladysPasswordField else haPasswordField).text.toString()
        if (user.isEmpty() || password.isEmpty() || addresses.isEmpty()) {
            toast(tr(R.string.autologin_test_missing))
            return@button
        }
        toast(tr(R.string.autologin_test_running))
        // Adresse locale puis externe (accès « les deux ») : un résultat par adresse
        val lines = ArrayList<String>()
        fun next(i: Int) {
            if (i >= addresses.size) {
                showResult(tr(if (gladys) R.string.platform_gladys else R.string.platform_ha), lines.joinToString("\n\n"))
                return
            }
            val (name, address) = addresses[i]
            loginTester.test(gladys, address, user, password) { problem ->
                lines.add("$name — $address\n" + if (problem == null) tr(R.string.autologin_test_ok) else tr(R.string.autologin_error, problem))
                next(i + 1)
            }
        }
        next(0)
    }

    private fun showResult(title: String, message: String) {
        if (isFinishing) return
        AlertDialog.Builder(this).setTitle(title).setMessage(message).setPositiveButton("OK", null).show()
    }

    /**
     * Case « Plein écran » liée au chemin saisi : cochée, elle ajoute le paramètre plein écran
     * de Gladys ; décochée, elle le retire. Elle suit aussi ce qui est tapé dans le champ.
     */
    private fun fullscreenCheck(field: EditText): CheckBox {
        val check = CheckBox(this)
        check.text = tr(R.string.settings_gladys_fullscreen)
        check.setTextColor(Color.WHITE)
        check.isChecked = hasFullscreen(field.text.toString())
        var syncing = false
        check.setOnCheckedChangeListener { _, on ->
            if (syncing) return@setOnCheckedChangeListener
            val current = field.text.toString().trim()
            syncing = true
            if (on && current.isEmpty()) {
                toast(tr(R.string.fullscreen_empty))
                check.isChecked = false
            } else if (on != hasFullscreen(current)) {
                field.setText(if (on) withFullscreen(current) else withoutFullscreen(current))
                field.setSelection(field.text.length)
            }
            syncing = false
        }
        field.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                if (syncing) return
                syncing = true
                check.isChecked = hasFullscreen(s?.toString() ?: "")
                syncing = false
            }
        })
        return check
    }

    /** Ajoute une ligne (champ + croix pour la retirer) à la liste des tableaux de bord autorisés. */
    private fun addAllowedRow(value: String): EditText {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        val input = field(value, tr(R.string.settings_gladys_dashboard_hint), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        row.addView(input, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        val remove = TextView(this)
        remove.text = "✕"
        remove.textSize = 20f
        remove.setTextColor(Color.WHITE)
        remove.alpha = 0.6f
        remove.setPadding(dp(16), dp(6), dp(16), dp(6))
        remove.contentDescription = tr(R.string.settings_gladys_allowed_remove)
        remove.setOnClickListener { gladysAllowedBox.removeView(row) }
        row.addView(remove)
        gladysAllowedBox.addView(row)
        return input
    }

    /** Chemins saisis dans la liste ; lignes vides ou « /dashboard/ » seul ignorées. */
    private fun gladysAllowedPaths(): List<String> =
        (0 until gladysAllowedBox.childCount).mapNotNull { i ->
            ((gladysAllowedBox.getChildAt(i) as LinearLayout).getChildAt(0) as EditText).text.toString().trim()
                .takeIf { it.isNotEmpty() && it.trimEnd('/') != GLADYS_DASHBOARD_PREFIX.trimEnd('/') }
        }.distinct()

    /** Chemin du tableau de bord Gladys ; « /dashboard/ » seul (préremplissage non complété) compte pour vide. */
    private fun gladysDashboardPath(): String {
        val path = gladysDashboardField.text.toString().trim()
        return if (path.trimEnd('/') == GLADYS_DASHBOARD_PREFIX.trimEnd('/')) "" else path
    }

    /** Champ secret avec un œil pour afficher ou masquer ce qui est saisi. */
    private fun secret(field: EditText): View {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.addView(field, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        val eye = TextView(this)
        eye.text = "👁"
        eye.textSize = 20f
        eye.setPadding(dp(12), dp(6), dp(8), dp(6))
        eye.alpha = 0.4f
        eye.contentDescription = tr(R.string.settings_show_password)
        var shown = false
        // Code administrateur : on reste sur le pavé numérique
        val numeric = field.inputType and InputType.TYPE_MASK_CLASS == InputType.TYPE_CLASS_NUMBER
        eye.setOnClickListener {
            shown = !shown
            val cursor = field.selectionEnd
            field.inputType = when {
                numeric && shown -> InputType.TYPE_CLASS_NUMBER
                numeric -> InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
                shown -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                else -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            }
            // Le type « mot de passe » impose une police à chasse fixe : on garde la même partout
            field.typeface = android.graphics.Typeface.DEFAULT
            field.setSelection(cursor.coerceIn(0, field.text.length))
            eye.alpha = if (shown) 1f else 0.4f
            eye.contentDescription = tr(if (shown) R.string.settings_hide_password else R.string.settings_show_password)
        }
        row.addView(eye)
        // Même police dès l'ouverture, avant le premier appui sur l'œil
        field.typeface = android.graphics.Typeface.DEFAULT
        return row
    }

    /** Cases décochées au passage à Gladys, pour les remettre si l'on revient à Home Assistant. */
    private var haOnlySnapshot: List<Boolean>? = null

    /** Fonctions décochées en passant à Gladys : Jarvis (écoute, écran éteint), proxy Bluetooth, Music Assistant. */
    private fun haOnlyChecks() = listOf(jarvisCheck, listenOffCheck, bleCheck, sendspinCheck)

    /**
     * Passage à Gladys : les fonctions liées à Home Assistant sont décochées (on peut les
     * recocher, par exemple si HA est aussi utilisé). Retour à HA : elles reprennent leur état d'avant.
     */
    private fun onPlatformChanged() {
        highlightPlatform()
        val gladys = (platformGroup.findViewById<RadioButton>(platformGroup.checkedRadioButtonId)?.tag as? String) == Prefs.PLATFORM_GLADYS
        val boxes = haOnlyChecks()
        if (gladys) {
            if (boxes.none { it.isChecked }) return
            haOnlySnapshot = boxes.map { it.isChecked }
            boxes.forEach { it.isChecked = false }
            toast(tr(R.string.gladys_ha_features_off))
        } else if (!gladys) {
            haOnlySnapshot?.let { saved -> boxes.forEachIndexed { i, box -> box.isChecked = saved[i] } }
            haOnlySnapshot = null
        }
    }

    private fun highlightPlatform() {
        val chosen = (platformGroup.findViewById<RadioButton>(platformGroup.checkedRadioButtonId)?.tag as? String) ?: Prefs.PLATFORM_HA
        for ((view, value) in listOf(haPanel to Prefs.PLATFORM_HA, gladysPanel to Prefs.PLATFORM_GLADYS)) {
            val selected = value == chosen
            val shape = android.graphics.drawable.GradientDrawable()
            shape.cornerRadius = dp(16).toFloat()
            shape.setColor(if (selected) 0xFF0C1C3E.toInt() else 0xFF08122A.toInt())
            shape.setStroke(dp(2), if (selected) 0xFF3FD4FF.toInt() else 0xFF1C2C4E.toInt())
            view.background = shape
        }
    }

    private fun requestBlePermissions() {
        val missing = BleProxy.requiredPermissions().filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) {
            ApiService.instance?.applyBleProxy()
        } else {
            requestPermissions(missing.toTypedArray(), REQUEST_BLE)
        }
    }

    /** Contenu d'un onglet. */
    private fun page(): LinearLayout {
        val view = LinearLayout(this)
        view.orientation = LinearLayout.VERTICAL
        view.setPadding(dp(24), dp(8), dp(24), dp(24))
        return view
    }

    private fun tab(s: String, action: () -> Unit): TextView {
        val view = TextView(this)
        view.text = s
        view.textSize = 15f
        view.setPadding(dp(16), dp(8), dp(16), dp(8))
        view.setOnClickListener { action() }
        val params = LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT)
        params.marginEnd = dp(8)
        view.layoutParams = params
        styleTab(view, false)
        return view
    }

    private fun styleTab(view: TextView, active: Boolean) {
        val shape = android.graphics.drawable.GradientDrawable()
        shape.cornerRadius = dp(18).toFloat()
        shape.setColor(if (active) 0xFF3FD4FF.toInt() else 0x00000000)
        shape.setStroke(dp(1), 0xFF3FD4FF.toInt())
        view.background = shape
        view.setTextColor(if (active) 0xFF050C1E.toInt() else 0xFF3FD4FF.toInt())
    }

    private fun heading(s: String, size: Float): TextView {
        val view = TextView(this)
        view.text = s
        view.textSize = size
        view.setTextColor(0xFF3FD4FF.toInt())
        view.setPadding(0, dp(20), 0, dp(8))
        view.tag = HEADING_TAG
        return view
    }

    private fun label(s: String): TextView {
        val view = TextView(this)
        view.text = s
        view.textSize = 14f
        view.setTextColor(0xFFB0C4E0.toInt())
        view.setPadding(0, dp(12), 0, dp(4))
        return view
    }

    private fun field(value: String, hintText: String, type: Int): EditText {
        val view = EditText(this)
        view.setText(value)
        view.hint = hintText
        // Une ligne AVANT le type : isSingleLine remplace le masquage des mots de passe
        view.isSingleLine = true
        view.inputType = type
        view.setTextColor(Color.WHITE)
        view.setHintTextColor(0xFF7F9BC4.toInt())
        return view
    }

    private fun button(s: String, action: () -> Unit): Button {
        val view = Button(this)
        view.text = s
        view.isAllCaps = false
        view.setOnClickListener { action() }
        return view
    }

    // ---- Réveils ----

    private lateinit var alarmList: LinearLayout

    private fun refreshAlarms() {
        alarmList.removeAllViews()
        val alarms = Alarms.list(this)
        if (alarms.isEmpty()) alarmList.addView(label(tr(R.string.alarm_empty)))
        for (alarm in alarms) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = android.view.Gravity.CENTER_VERTICAL
            val check = CheckBox(this)
            check.isChecked = alarm.enabled
            check.setTextColor(Color.WHITE)
            check.textSize = 18f
            check.text = buildString {
                append(alarm.time).append("  ·  ").append(Alarms.daysLabel(alarm.days))
                if (alarm.label.isNotBlank()) append("  ·  ").append(alarm.label)
                if (alarm.sunrise) append("  ☀")
            }
            check.setOnCheckedChangeListener { _, on ->
                val all = Alarms.list(this)
                all.firstOrNull { it.id == alarm.id }?.enabled = on
                Alarms.save(this, all)
                ApiService.instance?.reportNextAlarm()
            }
            row.addView(check, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            val delete = Button(this)
            delete.text = "✕"
            delete.setOnClickListener {
                Alarms.save(this, Alarms.list(this).filterNot { it.id == alarm.id })
                ApiService.instance?.reportNextAlarm()
                refreshAlarms()
            }
            row.addView(delete)
            alarmList.addView(row)
        }
    }

    private fun addAlarm() {
        android.app.TimePickerDialog(this, { _, hour, minute ->
            val names = tr(R.string.alarm_day_names_long).split(",").toTypedArray()
            val chosen = BooleanArray(7) { it < 5 }
            AlertDialog.Builder(this)
                .setTitle(tr(R.string.alarm_days_title, "%02d:%02d".format(hour, minute)))
                .setMultiChoiceItems(names, chosen) { _, which, on -> chosen[which] = on }
                .setPositiveButton(tr(R.string.alarm_next_step)) { _, _ ->
                    var days = 0
                    chosen.forEachIndexed { i, on -> if (on) days = days or (1 shl i) }
                    val nameField = EditText(this)
                    nameField.hint = tr(R.string.alarm_name_hint)
                    val sunrise = CheckBox(this)
                    sunrise.text = tr(R.string.alarm_sunrise, Alarms.SUNRISE_MINUTES)
                    val box = LinearLayout(this)
                    box.orientation = LinearLayout.VERTICAL
                    box.setPadding(dp(20), dp(8), dp(20), 0)
                    box.addView(nameField)
                    box.addView(sunrise)
                    AlertDialog.Builder(this)
                        .setTitle(tr(R.string.alarm_add))
                        .setView(box)
                        .setPositiveButton("OK") { _, _ ->
                            Alarms.add(this, hour, minute, days, nameField.text.toString().trim(), sunrise.isChecked)
                            ApiService.instance?.reportNextAlarm()
                            refreshAlarms()
                        }
                        .setNegativeButton(tr(R.string.cancel), null)
                        .show()
                }
                .setNegativeButton(tr(R.string.cancel), null)
                .show()
        }, 7, 0, true).show()
    }

    companion object {
        private const val REQUEST_PHOTO_FOLDER = 54 // 51 et 52 : sauvegarde (SettingsBackup)
        private const val REQUEST_BLE = 53
        /** Repère des titres de section (captures du tutoriel). */
        const val HEADING_TAG = "settings_heading"
        /** Début du chemin d'un tableau de bord Gladys, prérempli dans le champ. */
        const val GLADYS_DASHBOARD_PREFIX = "/dashboard/"
        const val TAB_CONNECTION = 0
        const val TAB_GENERAL = 1
        const val TAB_SERVICES = 2
        const val TAB_SERVICES_HA = 3
        const val TAB_DOCK = 4
        val TAB_NAMES = listOf(
            R.string.settings_section_connection, R.string.settings_tab_general,
            R.string.settings_tab_services, R.string.settings_tab_services_ha, R.string.settings_tab_dock
        )
    }
}

/**
 * Ajoute « fullscreen=force » (plein écran de Gladys, sans bouton pour en sortir) à [address] :
 * « ?fullscreen=force » s'il n'y a pas encore de paramètre, sinon « &fullscreen=force » ;
 * toujours avant une éventuelle ancre (#…).
 */
fun withFullscreen(address: String): String {
    val anchor = address.indexOf('#')
    val base = if (anchor >= 0) address.substring(0, anchor) else address
    val fragment = if (anchor >= 0) address.substring(anchor) else ""
    val separator = when {
        !base.contains('?') -> "?"
        base.endsWith("?") || base.endsWith("&") -> ""
        else -> "&"
    }
    return base + separator + "fullscreen=force" + fragment
}

/** Le chemin contient-il déjà un paramètre « fullscreen » ? */
fun hasFullscreen(address: String): Boolean =
    Regex("[?&]fullscreen(=|&|#|$)").containsMatchIn(address)

/** Retire le paramètre « fullscreen » de [address] (les autres paramètres et l'ancre restent). */
fun withoutFullscreen(address: String): String {
    val anchor = address.indexOf('#')
    val base = if (anchor >= 0) address.substring(0, anchor) else address
    val fragment = if (anchor >= 0) address.substring(anchor) else ""
    val question = base.indexOf('?')
    if (question < 0) return address
    val params = base.substring(question + 1).split('&')
        .filter { it.isNotEmpty() && it != "fullscreen" && !it.startsWith("fullscreen=") }
    return base.substring(0, question) + (if (params.isEmpty()) "" else "?" + params.joinToString("&")) + fragment
}
