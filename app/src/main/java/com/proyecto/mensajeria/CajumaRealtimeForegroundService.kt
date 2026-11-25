package com.proyecto.mensajeria

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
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
            realtime.start { record -> handleMessage(record) }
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
        private const val CHANNEL_ID = "cajuma_connection"
        private const val NOTIFICATION_ID = 7310
    }
}
