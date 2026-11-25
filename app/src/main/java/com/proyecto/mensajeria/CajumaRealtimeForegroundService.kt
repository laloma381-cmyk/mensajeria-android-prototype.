package com.proyecto.mensajeria

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.content.pm.PackageManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import org.json.JSONObject

/**
 * Mantiene la suscripción Realtime mientras CAJUMA está minimizada.
 * No depende de Firebase ni de google-services.json.
 */
class CajumaRealtimeForegroundService : Service() {
    private var listener: SupabaseRealtimeListener? = null

    override fun onCreate() {
        super.onCreate()
        createServiceChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val url = intent?.getStringExtra(EXTRA_URL).orEmpty()
        val key = intent?.getStringExtra(EXTRA_KEY).orEmpty()
        val token = intent?.getStringExtra(EXTRA_TOKEN).orEmpty()

        if (url.isBlank() || key.isBlank() || token.isBlank()) {
            Log.w(TAG, "Faltan credenciales de sesión; se detiene el servicio.")
            stopSelf(startId)
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, buildOngoingNotification())
        listener?.stop()
        listener = SupabaseRealtimeListener(url, key, token).also { realtime ->
            realtime.start(
                onNewMessage = { record -> handleMessage(record) },
                onIncomingCall = { record -> handleIncomingCall(record) }
            )
        }
        return START_REDELIVER_INTENT
    }

    private fun handleMessage(record: JSONObject) {
        val sender = record.optString("sender_id")
        val conversationId = record.optString("conversation_id")
        val messageId = record.optString("id")
        if (sender.isBlank() || conversationId.isBlank() || messageId.isBlank()) return
        val messageType = record.optString("message_type", "text")
        val urgentSos = messageType == "sos"
        if (!urgentSos && getSharedPreferences("cajuma_preferences", MODE_PRIVATE)
                .getBoolean("mute_chat_$conversationId", false)) return

        val text = record.optString("body").ifBlank { "Has recibido un mensaje nuevo." }
        FamiLinkNotifications.show(this, text, conversationId, messageId, messageType)
    }

    private fun handleIncomingCall(record: JSONObject) {
        val table = record.optString("_realtime_table")
        val session = CajumaSessionStore(applicationContext).read() ?: return
        val callId = if (table == "call_participants") record.optString("call_id") else record.optString("id")
        if (callId.isBlank()) return

        val status = if (table == "call_participants") record.optString("participant_status")
            else record.optString("call_status")
        if (status != "ringing") return
        if (table == "calls" && record.optString("created_by") == session.id) return
        if (table == "call_participants" && record.optString("user_id") != session.id) return

        val callerName = record.optString("caller_name")
            .ifBlank { record.optString("display_name").ifBlank { "Llamada entrante" } }
        val audioOnly = record.optBoolean("audio_only", true)
        showIncomingCallNotification(callId, callerName, audioOnly)
    }

    private fun showIncomingCallNotification(callId: String, callerName: String, audioOnly: Boolean) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val intent = Intent(this, IncomingCallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(IncomingCallActivity.EXTRA_CALL_ID, callId)
            putExtra(IncomingCallActivity.EXTRA_ROOM_ID, callId)
            putExtra(IncomingCallActivity.EXTRA_CALLER_NAME, callerName)
            putExtra(IncomingCallActivity.EXTRA_AUDIO_ONLY, audioOnly)
        }
        val pending = PendingIntent.getActivity(
            this, callId.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, INCOMING_CALL_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.sym_call_incoming)
            .setContentTitle(callerName)
            .setContentText(if (audioOnly) "Llamada de audio entrante" else "Videollamada entrante")
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(pending, true)
            .setContentIntent(pending)
            .build()
        NotificationManagerCompat.from(this).notify(callId.hashCode(), notification)
    }

    private fun createServiceChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Servicio de conexión CAJUMA", NotificationManager.IMPORTANCE_LOW)
                    .apply { description = "Mantiene activa la recepción de mensajes mientras CAJUMA está minimizada." }
            )
        }
    }

    private fun buildOngoingNotification(): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.sym_action_chat)
            .setContentTitle("CAJUMA está conectada")
            .setContentText("Preparada para recibir mensajes familiares")
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()

    override fun onDestroy() {
        listener?.stop()
        listener = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val EXTRA_URL = "cajuma.realtime.url"
        const val EXTRA_KEY = "cajuma.realtime.key"
        const val EXTRA_TOKEN = "cajuma.realtime.token"
        private const val TAG = "CAJUMA_FGS"
        private const val CHANNEL_ID = "cajuma_connection"\n        private const val INCOMING_CALL_CHANNEL_ID = "cajuma_incoming_calls"
        private const val NOTIFICATION_ID = 7310
    }
}
