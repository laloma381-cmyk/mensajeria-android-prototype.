package com.proyecto.mensajeria

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class CajumaUser(val id: String, val email: String, val accessToken: String, val refreshToken: String)
data class CajumaConversation(val id: String, val title: String, val isGroup: Boolean)
data class CajumaMessage(val id: String, val senderId: String, val body: String, val createdAt: String)

class SupabaseApi(context: Context, private val projectUrl: String, private val anonKey: String) {
    private val sessionStore = CajumaSessionStore(context.applicationContext)
    private val http = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    var user: CajumaUser? = null
        private set

    private fun request(path: String, method: String = "GET", body: String? = null, token: String? = user?.accessToken, prefer: String? = null, allowRefresh: Boolean = true): JSONObject? {
        if (projectUrl.isBlank() || anonKey.isBlank()) throw IOException("Falta configurar la clave pública de Supabase en GitHub.")
        val builder = Request.Builder().url(projectUrl.trimEnd('/') + path)
            .header("apikey", anonKey).header("Accept", "application/json")
        if (token != null) builder.header("Authorization", "Bearer $token")
        if (prefer != null) builder.header("Prefer", prefer)
        when (method) {
            "POST" -> builder.post((body ?: "{}").toRequestBody(jsonType))
            "PUT" -> builder.put((body ?: "{}").toRequestBody(jsonType))
            "PATCH" -> builder.patch((body ?: "{}").toRequestBody(jsonType))
            else -> builder.get()
        }
        http.newCall(builder.build()).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                if (allowRefresh && response.code == 401 && token != null && path != "/auth/v1/token?grant_type=refresh_token") {
                    if (refreshSessionInternal()) return request(path, method, body, user?.accessToken, prefer, allowRefresh = false)
                }
                val message = runCatching { JSONObject(text).optString("message").ifBlank { JSONObject(text).optString("msg") } }.getOrNull()
                throw IOException(message?.takeIf { it.isNotBlank() } ?: "Error de servidor (${response.code}).")
            }
            return if (text.isBlank()) null else if (text.trimStart().startsWith("[")) JSONObject().put("data", JSONArray(text)) else JSONObject(text)
        }
    }

    suspend fun signUp(email: String, password: String, displayName: String, username: String): String = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("email", email.trim()).put("password", password)
            .put("data", JSONObject().put("display_name", displayName.trim()).put("username", username.trim().removePrefix("@")))
        val redirect = java.net.URLEncoder.encode("cajuma://auth-callback", "UTF-8")
        val result = request("/auth/v1/signup?redirect_to=$redirect", "POST", payload.toString(), token = null)
        val session = result?.optJSONObject("session")
        val access = session?.optString("access_token").orEmpty()
        val uid = result?.optJSONObject("user")?.optString("id").orEmpty()
        if (access.isNotBlank() && uid.isNotBlank()) {
            user = CajumaUser(uid, email.trim(), access, session?.optString("refresh_token").orEmpty())
            sessionStore.save(user!!)
            "Cuenta creada. Ya puedes usar CAJUMA."
        } else "Cuenta creada. Revisa tu correo y confirma la dirección antes de iniciar sesión."
    }

    suspend fun restoreSession(accessToken: String, refreshToken: String) = withContext(Dispatchers.IO) {
        user = CajumaUser("", "", accessToken, refreshToken)
        try {
            val profile = request("/auth/v1/user", token = accessToken)
                ?: throw IOException("Supabase no devolvió los datos del usuario.")
            val uid = profile.optString("id")
            val email = profile.optString("email")
            if (uid.isBlank()) throw IOException("La sesión recibida no es válida.")
            user = CajumaUser(uid, email, user?.accessToken ?: accessToken, user?.refreshToken ?: refreshToken)
            sessionStore.save(user!!)
        } catch (e: Exception) {
            user = null
            sessionStore.clear()
            throw e
        }
    }

    private fun refreshSessionInternal(): Boolean {
        val current = user ?: return false
        if (current.refreshToken.isBlank()) return false
        return try {
            val payload = JSONObject().put("refresh_token", current.refreshToken)
            val result = request("/auth/v1/token?grant_type=refresh_token", "POST", payload.toString(), token = null)
            val uid = result?.optJSONObject("user")?.optString("id").orEmpty().ifBlank { current.id }
            val email = result?.optJSONObject("user")?.optString("email").orEmpty().ifBlank { current.email }
            val access = result?.optString("access_token").orEmpty()
            val refresh = result?.optString("refresh_token").orEmpty().ifBlank { current.refreshToken }
            if (access.isBlank()) return false
            user = CajumaUser(uid, email, access, refresh)
            sessionStore.save(user!!)
            true
        } catch (e: Exception) {
            val message = e.message.orEmpty()
            val refreshRejected = message.contains("Error de servidor (400)") ||
                message.contains("Error de servidor (401)") ||
                message.contains("Error de servidor (403)")
            if (refreshRejected) {
                user = null
                sessionStore.clear()
            }
            // Preserve the encrypted refresh token on connectivity/server failures.
            false
        }
    }

    suspend fun restoreSavedSession(): Boolean = withContext(Dispatchers.IO) {
        val saved = sessionStore.read() ?: return@withContext false
        user = saved
        try {
            val profile = request("/auth/v1/user", token = saved.accessToken)
                ?: throw IOException("Sesión no válida.")
            val uid = profile.optString("id")
            if (uid.isBlank()) throw IOException("Sesión no válida.")
            user = CajumaUser(uid, profile.optString("email"), user?.accessToken ?: saved.accessToken, user?.refreshToken ?: saved.refreshToken)
            sessionStore.save(user!!)
            true
        } catch (_: Exception) {
            // Keep the encrypted session on transient network failures. An invalid refresh
            // token is already cleared by refreshSessionInternal().
            user = null
            false
        }
    }

    suspend fun requestPasswordRecovery(email: String) = withContext(Dispatchers.IO) {
        if (email.isBlank()) throw IOException("Introduce tu correo electrónico.")
        val redirect = java.net.URLEncoder.encode("cajuma://auth-callback", "UTF-8")
        val payload = JSONObject().put("email", email.trim())
        request("/auth/v1/recover?redirect_to=$redirect", "POST", payload.toString(), token = null)
    }

    suspend fun updatePassword(newPassword: String) = withContext(Dispatchers.IO) {
        if (newPassword.length < 6) throw IOException("La contraseña debe tener al menos 6 caracteres.")
        val current = user ?: throw IOException("El enlace de recuperación no ha iniciado una sesión válida.")
        request("/auth/v1/user", "PUT", JSONObject().put("password", newPassword).toString(), token = current.accessToken)
    }

    suspend fun signIn(email: String, password: String) = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("email", email.trim()).put("password", password)
        val result = request("/auth/v1/token?grant_type=password", "POST", payload.toString(), token = null)
        val uid = result?.optJSONObject("user")?.optString("id").orEmpty()
        val access = result?.optString("access_token").orEmpty()
        if (uid.isBlank() || access.isBlank()) throw IOException("Supabase no ha devuelto una sesión válida.")
        user = CajumaUser(uid, email.trim(), access, result?.optString("refresh_token").orEmpty())
        sessionStore.save(user!!)
    }

    suspend fun findUser(username: String): Pair<String, String> = withContext(Dispatchers.IO) {
        val term = java.net.URLEncoder.encode(username.trim().removePrefix("@"), "UTF-8")
        val result = request("/rest/v1/profiles?select=id,display_name,username&username=ilike.$term&limit=1")
        val rows = result?.optJSONArray("data") ?: JSONArray()
        if (rows.length() == 0) throw IOException("No existe ese usuario de CAJUMA.")
        val row = rows.getJSONObject(0)
        row.optString("id") to row.optString("display_name").ifBlank { row.optString("username") }
    }

    suspend fun createDirectConversation(username: String): CajumaConversation = withContext(Dispatchers.IO) {
        val current = user ?: throw IOException("Inicia sesión de nuevo.")
        val (otherId, otherName) = findUser(username)
        if (otherId == current.id) throw IOException("No puedes abrir un chat contigo mismo.")
        val created = request("/rest/v1/conversations?select=id,title,is_group", "POST",
            JSONObject().put("title", otherName).put("is_group", false).put("created_by", current.id).toString(),
            prefer = "return=representation")
        val row = created?.optJSONArray("data")?.optJSONObject(0) ?: throw IOException("No se pudo crear la conversación.")
        val id = row.getString("id")
        val members = JSONArray()
            .put(JSONObject().put("conversation_id", id).put("user_id", current.id).put("member_role", "owner"))
            .put(JSONObject().put("conversation_id", id).put("user_id", otherId))
        request("/rest/v1/conversation_members", "POST", members.toString(), prefer = "return=minimal")
        CajumaConversation(id, otherName, false)
    }

    suspend fun createGroupConversation(title: String, usernames: List<String>): CajumaConversation = withContext(Dispatchers.IO) {
        val current = user ?: throw IOException("Inicia sesión de nuevo.")
        val cleanTitle = title.trim()
        if (cleanTitle.length < 2) throw IOException("Escribe un nombre para el grupo.")
        val cleanNames = usernames.map { it.trim().removePrefix("@") }.filter { it.isNotBlank() }.distinct()
        if (cleanNames.size < 2) throw IOException("Añade al menos dos usuarios, separados por comas.")
        val memberIds = linkedSetOf(current.id)
        for (name in cleanNames) {
            val (id, _) = findUser(name)
            if (id == current.id) throw IOException("No añadas tu propio usuario al grupo.")
            memberIds.add(id)
        }
        val created = request("/rest/v1/conversations?select=id,title,is_group", "POST",
            JSONObject().put("title", cleanTitle).put("is_group", true).put("created_by", current.id).toString(),
            prefer = "return=representation")
        val row = created?.optJSONArray("data")?.optJSONObject(0) ?: throw IOException("No se pudo crear el grupo.")
        val id = row.getString("id")
        val members = JSONArray()
        memberIds.forEachIndexed { index, memberId ->
            members.put(JSONObject().put("conversation_id", id).put("user_id", memberId)
                .put("member_role", if (index == 0) "owner" else "member"))
        }
        request("/rest/v1/conversation_members", "POST", members.toString(), prefer = "return=minimal")
        CajumaConversation(id, cleanTitle, true)
    }

    suspend fun loadConversations(): List<CajumaConversation> = withContext(Dispatchers.IO) {
        val current = user ?: return@withContext emptyList()
        val memberships = request("/rest/v1/conversation_members?select=conversation_id&user_id=eq.${current.id}")?.optJSONArray("data") ?: JSONArray()
        if (memberships.length() == 0) return@withContext emptyList()
        val ids = (0 until memberships.length()).map { memberships.getJSONObject(it).getString("conversation_id") }
        val inList = ids.joinToString(",")
        val rows = request("/rest/v1/conversations?select=id,title,is_group,updated_at&id=in.($inList)&order=updated_at.desc")?.optJSONArray("data") ?: JSONArray()
        (0 until rows.length()).map { i ->
            val row = rows.getJSONObject(i)
            CajumaConversation(row.getString("id"), row.optString("title").ifBlank { "Conversación" }, row.optBoolean("is_group"))
        }
    }

    suspend fun loadMessages(conversationId: String): List<CajumaMessage> = withContext(Dispatchers.IO) {
        val rows = request("/rest/v1/messages?select=id,sender_id,body,created_at&conversation_id=eq.$conversationId&deleted_at=is.null&order=created_at.asc&limit=200")?.optJSONArray("data") ?: JSONArray()
        (0 until rows.length()).map { i ->
            val row = rows.getJSONObject(i)
            CajumaMessage(row.getString("id"), row.getString("sender_id"), row.getString("body"), row.optString("created_at"))
        }
    }

    suspend fun sendMessage(conversationId: String, body: String) = withContext(Dispatchers.IO) {
        val current = user ?: throw IOException("Inicia sesión de nuevo.")
        val payload = JSONObject().put("conversation_id", conversationId).put("sender_id", current.id).put("body", body.trim())
        request("/rest/v1/messages", "POST", payload.toString(), prefer = "return=minimal")
    }

    suspend fun recordConsent() = withContext(Dispatchers.IO) {
        val current = user ?: throw IOException("Inicia sesión para registrar la aceptación.")
        val payload = JSONArray().put(JSONObject().put("user_id", current.id).put("terms_version", "1.0").put("privacy_version", "1.0").put("app_version", "0.6.0"))
        request("/rest/v1/user_consents", "POST", payload.toString(), prefer = "resolution=merge-duplicates,return=minimal")
    }

    suspend fun signOut() = withContext(Dispatchers.IO) {
        val current = user
        try {
            if (current != null) request("/auth/v1/logout", "POST", "{}", token = current.accessToken)
        } finally {
            user = null
            sessionStore.clear()
        }
    }
}
