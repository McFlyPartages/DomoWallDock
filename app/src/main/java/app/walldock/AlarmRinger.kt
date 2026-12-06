package app.walldock

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/** Sonnerie des réveils : plein écran, avec « Arrêter » et « Répéter dans 10 min ». */
class AlarmRinger(private val context: Context, private val wakeUp: () -> Unit) {

    private val handler = Handler(Looper.getMainLooper())
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private var ringView: View? = null
    private var ringText: TextView? = null
    private var player: MediaPlayer? = null
    private val ringing = mutableListOf<String>()

    private val autoStop = Runnable { stopRinging() }
    /** Action « répéter ». */
    private var snoozeAction: (() -> Unit)? = null

    fun ring(name: String, snooze: () -> Unit) {
        if (ringView == null) snoozeAction = snooze
        wakeUp()
        ringing.add(name)
        if (ringView == null) showRingView()
        ringText?.text = ringing.joinToString("\n")
        if (player == null) startSound()
        handler.removeCallbacks(autoStop)
        handler.postDelayed(autoStop, 10 * 60_000L)
    }

    /** Arrête la sonnerie (toucher l'écran ou bouton HA). */
    fun stopRinging() {
        handler.removeCallbacks(autoStop)
        ringing.clear()
        player?.let {
            try {
                it.stop()
            } catch (e: Exception) {
                // déjà arrêté
            }
            it.release()
        }
        player = null
        ringView?.let { remove(it) }
        ringView = null
        ringText = null
    }

    fun release() {
        handler.removeCallbacksAndMessages(null)
        stopRinging()
    }

    // ---- Sonnerie de fin ----

    private fun showRingView() {
        if (!Settings.canDrawOverlays(context)) return
        val frame = FrameLayout(context)
        frame.setBackgroundColor(0xEB02060C.toInt())
        frame.setOnClickListener { stopRinging() }
        val column = LinearLayout(context)
        column.orientation = LinearLayout.VERTICAL
        column.gravity = Gravity.CENTER_HORIZONTAL
        val icon = TextView(context)
        icon.text = "⏰"
        icon.textSize = 72f
        icon.gravity = Gravity.CENTER
        column.addView(icon)
        val title = TextView(context)
        title.text = tr(R.string.alarm_title)
        title.textSize = 26f
        title.letterSpacing = 0.2f
        title.setTextColor(0xFFFFB347.toInt())
        title.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        title.gravity = Gravity.CENTER
        title.setPadding(0, context.dp(12), 0, context.dp(8))
        column.addView(title)
        val names = TextView(context)
        names.textSize = 22f
        names.setTextColor(Color.WHITE)
        names.gravity = Gravity.CENTER
        column.addView(names)
        val stop = Button(context)
        stop.text = tr(R.string.timer_stop)
        stop.isAllCaps = false
        stop.textSize = 20f
        stop.setOnClickListener { stopRinging() }
        val stopParams = LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT)
        stopParams.topMargin = context.dp(32)
        column.addView(stop, stopParams)
        val snooze = snoozeAction
        if (snooze != null) {
            val again = Button(context)
            again.text = tr(R.string.alarm_snooze)
            again.isAllCaps = false
            again.textSize = 20f
            again.setOnClickListener {
                stopRinging()
                snooze()
            }
            val againParams = LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT)
            againParams.topMargin = context.dp(16)
            column.addView(again, againParams)
        }
        frame.addView(column, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER))

        val params = WindowManager.LayoutParams(
            MATCH_PARENT, MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            PixelFormat.TRANSLUCENT
        )
        try {
            windowManager.addView(frame, params)
            ringView = frame
            ringText = names
        } catch (e: Exception) {
            // pas d'affichage possible : la sonnerie suffit
        }
    }

    private fun startSound() {
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: return
        val media = MediaPlayer()
        try {
            media.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            media.setDataSource(context, uri)
            media.isLooping = true
            media.setOnPreparedListener { it.start() }
            media.prepareAsync()
            player = media
        } catch (e: Exception) {
            media.release()
        }
    }

    private fun remove(view: View) {
        try {
            windowManager.removeView(view)
        } catch (e: Exception) {
            // déjà retirée
        }
    }
}
