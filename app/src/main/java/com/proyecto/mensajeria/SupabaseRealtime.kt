package com.proyecto.mensajeria

import android.content.Context
import android.content.Intent
import android.app.PendingIntent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class SupabaseRealtimeListener(
    private val projectUrl: String,
    private val anonKey: String,
    private val accessToken: String
) {
    private val client = OkHttpClient.Builder().pingInterval(20, TimeUnit.SECONDS).build()
    private var socket: WebSocket? = null
    private val scheduler = Executors.newSingleThreadScheduledExecutor()
    @Volatile private var ref = 1
    @Volatile private var stopped = false
    @Volatile private var messageCallback: ((JSONObject) -> Unit)? = null
    @Volatile private var incomingCallCallback: ((JSONObject) -> Unit)? = null
    @Volatile private var heartbeatTask: java.util.concurrent.ScheduledFuture<*>? = null

    fun start(onNewMessage: (JSONObject) -> Unit, onIncomingCall: (JSONObject) -> Unit = {}) {
        stopped = false
        messageCallback = onNewMessage
        incomingCallCallback = onIncomingCall
        connect()
    }

    private fun connect() {
        if (stopped) return
        val base = projectUrl.trimEnd('/').replaceFirst("https://", "wss://").replaceFirst("http://", "ws://")
        val url = base + "/realtime/v1/websocket?apikey=" + URLEncoder.encode(anonKey, "UTF-8") + "&vsn=1.0.0"
        val request = Request.Builder().url(url).build()
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val config = JSONObject()
                    .put("broadcast", JSONObject().put("ack", false).put("self", false))
                    .put("presence", JSONObject().put("key", ""))
                    .put("postgres_changes", org.json.JSONArray()
                        .put(JSONObject().put("event", "INSERT").put("schema", "public").put("table", "messages"))
                        .put(JSONObject().put("event", "*").put("schema", "public").put("table", "cajuma_presence"))
                        .put(JSONObject().put("event", "INSERT").put("schema", "public").put("table", "calls"))
                        .put(JSONObject().put("event", "UPDATE").put("schema", "public").put("table", "calls"))
                        .put(JSONObject().put("event", "INSERT").put("schema", "public").put("table", "call_participants"))
                        .put(JSONObject().put("event", "UPDATE").put("schema", "public").put("table", "call_participants"))
                    )
                val payload = JSONObject().put("config", config).put("access_token", accessToken)
                webSocket.send(JSONObject().put("topic", "realtime:public:messages")
                    .put("event", "phx_join").put("payload", payload).put("ref", (ref++).toString()).toString())
                heartbeatTask?.cancel(false)
                heartbeatTask = scheduler.scheduleAtFixedRate({
                    if (!stopped) runCatching {
                        webSocket.send(JSONObject().put("topic", "phoenix").put("event", "heartbeat")
                            .put("payload", JSONObject()).put("ref", (ref++).toString()).toString())
                    }
                }, 25, 25, TimeUnit.SECONDS)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching {
                    val event = JSONObject(text)
                    if (event.optString("event") == "postgres_changes") {
                        val payload = event.optJSONObject("payload") ?: return
                        val data = payload.optJSONObject("data") ?: return
                        val record = data.optJSONObject("record") ?: return
                        when (data.optString("table")) {
                            "calls" -> if (record.optString("call_status") == "ringing") incomingCallCallback?.invoke(record)
                            "call_participants" -> if (record.optString("participant_status") == "ringing") incomingCallCallback?.invoke(record)
                            else -> if (record.optString("id").isNotBlank() || record.optString("user_id").isNotBlank()) messageCallback?.invoke(record)
                        }
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                scheduleReconnect()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                scheduleReconnect()
            }
        })
    }

    private fun scheduleReconnect() {
        if (stopped) return
        runCatching {
            scheduler.schedule({ if (!stopped) connect() }, 5, TimeUnit.SECONDS)
        }
    }

    fun stop() {
        stopped = true
        heartbeatTask?.cancel(true)
        scheduler.shutdownNow()
        socket?.close(1000, "CAJUMA screen closed")
        socket = null
        messageCallback = null
        incomingCallCallback = null
    }
}

object FamiLinkNotifications {
    const val EXTRA_CONVERSATION_ID = "com.proyecto.mensajeria.EXTRA_CONVERSATION_ID"
    private const val CHANNEL_ID = "cajuma_messages"
    private const val SOS_CHANNEL_ID = "cajuma_sos"

    fun show(context: Context, message: String, conversationId: String, messageId: String, messageType: String = "text") {
        try {
            val safeContext = context.applicationContext
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(safeContext, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                Log.w("CAJUMA_NOTIF", "Permiso POST_NOTIFICATIONS no concedido; se omite el aviso")
                return
            }

            val manager = safeContext.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            if (Build.VERSION.SDK_INT >= 26) {
                val channel = android.app.NotificationChannel(
                    CHANNEL_ID, "Mensajes de CAJUMA", android.app.NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Avisos de mensajes nuevos de tu círculo familiar"
                    enableVibration(true)
                    setShowBadge(true)
                }
                manager.createNotificationChannel(channel)
                val sosChannel = android.app.NotificationChannel(
                    SOS_CHANNEL_ID, "Alertas SOS de CAJUMA", android.app.NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Avisos urgentes de ayuda familiar"
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 250, 120, 250, 120, 600)
                    setShowBadge(true)
                }
                manager.createNotificationChannel(sosChannel)
            }

            val openChat = Intent(safeContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_CONVERSATION_ID, conversationId)
            }
            val pendingIntent = PendingIntent.getActivity(
                safeContext, messageId.hashCode(), openChat,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val preview = message.ifBlank { "Has recibido un mensaje nuevo." }
            val urgentSos = messageType == "sos"
            val notification = NotificationCompat.Builder(safeContext, if (urgentSos) SOS_CHANNEL_ID else CHANNEL_ID)
                .setSmallIcon(android.R.drawable.sym_action_chat)
                .setContentTitle(if (urgentSos) "🚨 CAJUMA · AYUDA URGENTE" else "Nuevo mensaje en CAJUMA")
                .setContentText(preview)
                .setStyle(NotificationCompat.BigTextStyle().bigText(preview))
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setCategory(if (urgentSos) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_MESSAGE)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setVibrate(if (urgentSos) longArrayOf(0, 250, 120, 250, 120, 600) else longArrayOf(0, 250))
                .setPriority(if (urgentSos) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_HIGH)
                .build()

            NotificationManagerCompat.from(safeContext).notify(messageId.hashCode(), notification)
        } catch (t: Throwable) {
            Log.e("CAJUMA_NOTIF", "Error notif", t)
        }
    }
}
