package com.proyecto.mensajeria

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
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
    private val heartbeat = Executors.newSingleThreadScheduledExecutor()
    @Volatile private var ref = 1

    fun start(onNewMessage: (JSONObject) -> Unit) {
        val base = projectUrl.trimEnd('/').replaceFirst("https://", "wss://").replaceFirst("http://", "ws://")
        val url = base + "/realtime/v1/websocket?apikey=" + URLEncoder.encode(anonKey, "UTF-8") + "&vsn=1.0.0"
        val request = Request.Builder().url(url).build()
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val config = JSONObject()
                    .put("broadcast", JSONObject().put("ack", false).put("self", false))
                    .put("presence", JSONObject().put("key", ""))
                    .put("postgres_changes", org.json.JSONArray().put(
                        JSONObject().put("event", "INSERT").put("schema", "public").put("table", "messages")
                    ))
                val payload = JSONObject().put("config", config).put("access_token", accessToken)
                webSocket.send(JSONObject().put("topic", "realtime:public:messages")
                    .put("event", "phx_join").put("payload", payload).put("ref", (ref++).toString()).toString())
                heartbeat.scheduleAtFixedRate({
                    runCatching {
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
                        if (record.optString("id").isNotBlank()) onNewMessage(record)
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                // Realtime is best-effort; normal REST messaging remains available.
            }
        })
    }

    fun stop() {
        heartbeat.shutdownNow()
        socket?.close(1000, "FamiLink screen closed")
        socket = null
    }
}

object FamiLinkNotifications {
    private const val CHANNEL_ID = "familink_messages"

    fun show(context: Context, message: String, notificationId: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = android.app.NotificationChannel(CHANNEL_ID, "Mensajes de FamiLink", android.app.NotificationManager.IMPORTANCE_DEFAULT)
            manager.createNotificationChannel(channel)
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.sym_action_chat)
            .setContentTitle("Nuevo mensaje en FamiLink")
            .setContentText(message.ifBlank { "Has recibido un mensaje nuevo." })
            .setStyle(NotificationCompat.BigTextStyle().bigText(message.ifBlank { "Has recibido un mensaje nuevo." }))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        NotificationManagerCompat.from(context).notify(notificationId.hashCode(), notification)
    }
}
