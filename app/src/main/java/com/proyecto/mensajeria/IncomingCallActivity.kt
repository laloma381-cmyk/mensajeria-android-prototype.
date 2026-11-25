package com.proyecto.mensajeria

import android.app.Activity
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.jitsi.meet.sdk.JitsiMeetActivity
import org.jitsi.meet.sdk.JitsiMeetConferenceOptions
import org.jitsi.meet.sdk.JitsiMeetUserInfo
import java.net.URL
import java.util.concurrent.TimeUnit

/**
 * Full-screen incoming call UI. The service/Realtime layer must launch this activity
 * with the call metadata extras defined below. No lobby is shown before Jitsi.
 */
class IncomingCallActivity : Activity() {
    private var callRealtime: SupabaseRealtimeListener? = null
    private var ringtone: Ringtone? = null
    private var timer: CountDownTimer? = null
    private var vibrator: Vibrator? = null
    private var finished = false
    private val http by lazy {
        OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(10, TimeUnit.SECONDS).build()
    }

    private val callId get() = intent.getStringExtra(EXTRA_CALL_ID).orEmpty()
    private val roomId get() = intent.getStringExtra(EXTRA_ROOM_ID).orEmpty().ifBlank { callId }
    private val callerName get() = intent.getStringExtra(EXTRA_CALLER_NAME).orEmpty().ifBlank { "Llamada de CAJUMA" }
    private val callerAvatar get() = intent.getStringExtra(EXTRA_CALLER_AVATAR).orEmpty()
    private val audioOnly get() = intent.getBooleanExtra(EXTRA_AUDIO_ONLY, true)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = false
        window.statusBarColor = Color.rgb(18, 35, 48)
        window.navigationBarColor = Color.rgb(18, 35, 48)
        render()
        subscribeToRemoteCallChanges()
        startAlerting()
        timer = object : CountDownTimer(CALL_TIMEOUT_MS, 1000L) {
            override fun onTick(millisUntilFinished: Long) = Unit
            override fun onFinish() {
                if (finished) return
                stopAlerting()
                updateCallStatus("missed")
                finish()
            }
        }.start()
    }

    private fun subscribeToRemoteCallChanges() {
        if (callId.isBlank()) return
        val session = CajumaSessionStore(applicationContext).read() ?: return
        val url = BuildConfig.SUPABASE_URL
        val key = BuildConfig.SUPABASE_ANON_KEY
        if (url.isBlank() || key.isBlank() || session.accessToken.isBlank()) return

        callRealtime = SupabaseRealtimeListener(url, key, session.accessToken).also { realtime ->
            realtime.start(
                onNewMessage = {},
                onIncomingCall = { record ->
                    val table = record.optString("_realtime_table")
                    val matches = if (table == "call_participants") {
                        record.optString("call_id") == callId
                    } else {
                        record.optString("id") == callId
                    }
                    if (!matches) return@start
                    val status = if (table == "call_participants") record.optString("participant_status")
                        else record.optString("call_status")
                    if (status in setOf("ended", "rejected", "cancelled", "missed")) {
                        runOnUiThread {
                            if (!finished) {
                                finished = true
                                stopAlerting()
                                finish()
                            }
                        }
                    }
                }
            )
        }
    }

    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(32), dp(28), dp(32))
            setBackgroundColor(Color.rgb(18, 35, 48))
        }
        val avatar = ImageView(this).apply {
            setImageResource(android.R.drawable.sym_def_app_icon)
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setColor(Color.rgb(48, 91, 105))
            }
            clipToOutline = true
        }
        root.addView(avatar, LinearLayout.LayoutParams(dp(116), dp(116)).apply { bottomMargin = dp(24) })
        root.addView(TextView(this).apply {
            text = callerName
            textSize = 27f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        })
        root.addView(TextView(this).apply {
            text = if (audioOnly) "Llamada de audio entrante" else "Videollamada entrante"
            textSize = 16f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, dp(54))
        })
        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val reject = Button(this).apply {
            text = "Rechazar"
            setTextColor(Color.WHITE)
            setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(190, 48, 58)))
            setOnClickListener { rejectLocally() }
        }
        val accept = Button(this).apply {
            text = "Aceptar"
            setTextColor(Color.WHITE)
            setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(35, 155, 91)))
            setOnClickListener { acceptCall() }
        }
        buttons.addView(reject, LinearLayout.LayoutParams(0, dp(58), 1f).apply { marginEnd = dp(10) })
        buttons.addView(accept, LinearLayout.LayoutParams(0, dp(58), 1f).apply { marginStart = dp(10) })
        root.addView(buttons, LinearLayout.LayoutParams(-1, -2))
        setContentView(root)
    }

    private fun startAlerting() {
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ringtone = RingtoneManager.getRingtone(this, uri)?.apply {
                if (Build.VERSION.SDK_INT >= 21) {
                    audioAttributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                }
                isLooping = true
                play()
            }
        }
        vibrator = if (Build.VERSION.SDK_INT >= 31) {
            getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        val pattern = longArrayOf(0, 700, 500, 700, 900)
        runCatching {
            if (Build.VERSION.SDK_INT >= 26) vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
            else @Suppress("DEPRECATION") vibrator?.vibrate(pattern, 0)
        }
    }

    private fun stopAlerting() {
        timer?.cancel()
        timer = null
        runCatching { ringtone?.stop() }
        ringtone = null
        runCatching { vibrator?.cancel() }
        vibrator = null
    }

    private fun acceptCall() {
        if (finished) return
        finished = true
        stopAlerting()
        updateCallStatus("accepted")
        val userInfo = JitsiMeetUserInfo().apply {
            setDisplayName(getSharedPreferences("cajuma_preferences", MODE_PRIVATE)
                .getString("display_name", "Usuario CAJUMA") ?: "Usuario CAJUMA")
        }
        val options = JitsiMeetConferenceOptions.Builder()
            .setServerURL(URL("https://meet.jit.si"))
            .setRoom("cajuma-" + roomId.replace("-", ""))
            .setUserInfo(userInfo)
            .setAudioOnly(audioOnly)
            .setAudioMuted(false)
            .setVideoMuted(audioOnly)
            .setFeatureFlag("welcomepage.enabled", false)
            .setFeatureFlag("prejoinpage.enabled", false)
            .setConfigOverride("requireDisplayName", false)
            .build()
        runCatching { JitsiMeetActivity.launch(this, options) }
            .onFailure { finish() }
        finish()
    }

    private fun rejectLocally() {
        if (finished) return
        finished = true
        stopAlerting()
        updateCallStatus("rejected")
        finish()
    }

    private fun updateCallStatus(status: String) {
        if (callId.isBlank()) return
        Thread {
            runCatching {
                val session = CajumaSessionStore(applicationContext).read() ?: return@runCatching
                val baseUrl = BuildConfig.SUPABASE_URL
                val anonKey = BuildConfig.SUPABASE_ANON_KEY
                if (baseUrl.isBlank() || anonKey.isBlank() || session.accessToken.isBlank()) return@runCatching
                val body = JSONObject().put("call_status", status).toString()
                    .toRequestBody("application/json; charset=utf-8".toMediaType())
                val request = Request.Builder()
                    .url(baseUrl.trimEnd('/') + "/rest/v1/calls?id=eq." + callId)
                    .header("apikey", anonKey)
                    .header("Authorization", "Bearer " + session.accessToken)
                    .header("Prefer", "return=minimal")
                    .patch(body)
                    .build()
                http.newCall(request).execute().close()
            }
        }.start()
    }

    override fun onDestroy() {
        callRealtime?.stop()
        callRealtime = null
        stopAlerting()
        super.onDestroy()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_CALL_ID = "cajuma.call.id"
        const val EXTRA_ROOM_ID = "cajuma.call.room_id"
        const val EXTRA_CALLER_NAME = "cajuma.call.caller_name"
        const val EXTRA_CALLER_AVATAR = "cajuma.call.caller_avatar"
        const val EXTRA_AUDIO_ONLY = "cajuma.call.audio_only"
        private const val CALL_TIMEOUT_MS = 40_000L
    }
}
