package com.proyecto.mensajeria

import android.content.Context
import android.net.Uri
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import java.util.UUID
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
data class CajumaConversation(val id: String, val title: String, val isGroup: Boolean, val lastMessage: String = "", val lastMessageAt: String = "", val avatarUrl: String = "", val subtitle: String = "", val unreadCount: Int = 0)
data class CajumaMessage(val id: String, val senderId: String, val body: String, val createdAt: String, val imageUrl: String = "", val senderName: String = "", val mediaPath: String = "", val replyToId: String = "", val messageType: String = "text", val isRead: Boolean = false)
data class CajumaStory(val id: String, val userId: String, val ownerName: String, val type: String, val body: String, val backgroundIndex: Int, val imageUrl: String, val createdAt: String)
data class CajumaMedia(val id: String, val path: String, val url: String, val fileName: String, val createdAt: String, val ownerName: String = "")
data class CajumaProfile(
    val id: String, val username: String, val displayName: String, val avatarUrl: String,
    val email: String = "", val phone: String = "", val isAdmin: Boolean = false, val hasDisplayName: Boolean = true
)
data class CajumaDirectoryMatch(val profile: CajumaProfile, val matchedIdentifier: String)
data class CajumaAdminUser(
    val id: String, val email: String, val username: String, val displayName: String,
    val avatarUrl: String, val phone: String, val createdAt: String,
    val lastSignInAt: String, val isSuspended: Boolean, val isVip: Boolean = false
)
data class CajumaModerationItem(val id: String, val kind: String, val title: String, val detail: String, val createdAt: String)
data class CajumaGlobalAnnouncement(val id: String, val title: String, val message: String, val createdAt: String, val isActive: Boolean)
data class CajumaAdminReport(
    val id: String, val reporterName: String, val reportedName: String,
    val reason: String, val status: String, val createdAt: String, val adminNote: String
)
data class CajumaAdminOverview(
    val reports: List<CajumaAdminReport>, val totalUsers: Int, val activeUsers: Int,
    val suspendedUsers: Int, val totalMessages: Int, val openReports: Int
)
data class CajumaContactRequest(val id: String, val requesterId: String, val username: String, val displayName: String, val avatarUrl: String, val createdAt: String)

fun normalizeCajumaPhone(raw: String): String {
    val trimmed = raw.trim()
    val digits = trimmed.filter { it.isDigit() }
    if (digits.length !in 7..15) throw IOException("Introduce un número de teléfono válido con prefijo internacional.")
    return when {
        trimmed.startsWith("00") -> "+${digits.drop(2)}"
        trimmed.startsWith("+") -> "+$digits"
        digits.length == 9 -> "+34$digits"
        digits.length == 11 && digits.startsWith("34") -> "+$digits"
        else -> "+$digits"
    }
}

class SupabaseApi(context: Context, private val projectUrl: String, private val anonKey: String) {
    private val appContext = context.applicationContext
    private val sessionStore = CajumaSessionStore(appContext)
    private val http = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    var user: CajumaUser? = null
        private set

    fun setRememberSession(enabled: Boolean) = sessionStore.setRememberSession(enabled)

    /** Reads the encrypted Android Keystore session synchronously before Compose draws its first frame. */
    fun restoreCachedSession(): CajumaUser? {
        val cached = sessionStore.read()
        if (cached != null) user = cached
        return cached
    }

    private fun tokenExpiresSoon(token: String): Boolean = try {
        val parts = token.split(".")
        if (parts.size != 3) true else {
            val payload = String(android.util.Base64.decode(parts[1], android.util.Base64.URL_SAFE or android.util.Base64.NO_PADDING or android.util.Base64.NO_WRAP), Charsets.UTF_8)
            val exp = JSONObject(payload).optLong("exp", 0L)
            exp == 0L || exp <= (System.currentTimeMillis() / 1000L) + 60L
        }
    } catch (_: Exception) { true }

    private fun request(path: String, method: String = "GET", body: String? = null, token: String? = user?.accessToken, prefer: String? = null, allowRefresh: Boolean = true, followRedirects: Boolean = true): JSONObject? {
        if (projectUrl.isBlank() || anonKey.isBlank()) throw IOException("Falta configurar la clave pública de Supabase en GitHub.")
        var requestToken = token
        if (allowRefresh && requestToken != null && path != "/auth/v1/token?grant_type=refresh_token" &&
            requestToken == user?.accessToken && tokenExpiresSoon(requestToken)) {
            if (refreshSessionInternal()) requestToken = user?.accessToken ?: requestToken
        }
        val builder = Request.Builder().url(projectUrl.trimEnd('/') + path)
            .header("apikey", anonKey).header("Accept", "application/json")
        if (requestToken != null) builder.header("Authorization", "Bearer " + requestToken)
        if (prefer != null) builder.header("Prefer", prefer)
        when (method) {
            "POST" -> builder.post((body ?: "{}").toRequestBody(jsonType))
            "PUT" -> builder.put((body ?: "{}").toRequestBody(jsonType))
            "PATCH" -> builder.patch((body ?: "{}").toRequestBody(jsonType))
            "DELETE" -> builder.delete()
            else -> builder.get()
        }
        val requestClient = if (followRedirects) http else http.newBuilder().followRedirects(false).followSslRedirects(false).build()
        requestClient.newCall(builder.build()).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                if (allowRefresh && response.code == 401 && token != null && path != "/auth/v1/token?grant_type=refresh_token") {
                    if (refreshSessionInternal()) return request(path, method, body, user?.accessToken, prefer, allowRefresh = false)
                }
                val errorJson = runCatching { JSONObject(text) }.getOrNull()
                val message = errorJson?.optString("message").orEmpty().ifBlank { errorJson?.optString("msg").orEmpty() }
                val errorCode = errorJson?.optString("code").orEmpty()
                if (errorCode.contains("rate_limit", ignoreCase = true) ||
                    message.contains("email rate limit exceeded", ignoreCase = true)) {
                    throw IOException("Supabase ha limitado temporalmente el envío de correos. No es un error de contraseña. Espera antes de volver a solicitar confirmación o recuperación; para entrar, usa «Iniciar sesión» y no «¿Has olvidado tu contraseña?».")
                }
                val technical = buildString {
                    append("HTTP " + response.code + " en " + method + " " + path)
                    if (errorCode.isNotBlank()) append(" [").append(errorCode).append("]")
                    if (message.isNotBlank()) append(": ").append(message)
                    else if (text.isNotBlank()) append(": ").append(text.take(500))
                }
                throw IOException(technical)
            }
            return if (text.isBlank()) null else when (text.trimStart().firstOrNull()) {
                '[' -> JSONObject().put("data", JSONArray(text))
                '{' -> JSONObject(text)
                else -> JSONObject().put("data", when (text.trim()) {
                    "true" -> true
                    "false" -> false
                    "null" -> JSONObject.NULL
                    else -> text.trim()
                })
            }
        }
    }

    suspend fun signUp(email: String, password: String, displayName: String, username: String, phone: String = ""): String = withContext(Dispatchers.IO) {
        val normalizedPhone = phone.trim().takeIf { it.isNotBlank() }?.let(::normalizeCajumaPhone)
        val metadata = JSONObject().put("display_name", displayName.trim()).put("username", username.trim().removePrefix("@"))
        if (normalizedPhone != null) metadata.put("phone", normalizedPhone)
        val payload = JSONObject().put("email", email.trim().lowercase()).put("password", password)
            .put("data", metadata)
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
            val refreshRejected = Regex("HTTP (400|401|403)").containsMatchIn(message) ||
                message.contains("invalid refresh token", ignoreCase = true) ||
                message.contains("refresh token not found", ignoreCase = true)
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
            // If refresh was rejected, refreshSessionInternal() clears both user and storage.
            // For offline/server errors, keep the encrypted refresh token and allow the user
            // to remain signed in; API calls can retry when connectivity returns.
            val canRetryLater = user != null && saved.refreshToken.isNotBlank()
            if (canRetryLater) {
                user = user?.copy(id = saved.id, email = saved.email)
                sessionStore.save(user!!)
            } else {
                user = null
                sessionStore.clear()
            }
            canRetryLater
        }
    }

    /**
     * Starts Supabase Auth PKCE. The verifier is persisted before the browser opens,
     * because Android may recreate the activity while Google OAuth is in progress.
     */
    fun googleOAuthUrl(): String {
        val verifierBytes = ByteArray(32).also { java.security.SecureRandom().nextBytes(it) }
        val verifier = android.util.Base64.encodeToString(
            verifierBytes,
            android.util.Base64.URL_SAFE or android.util.Base64.NO_PADDING or android.util.Base64.NO_WRAP
        )
        val challenge = android.util.Base64.encodeToString(
            java.security.MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)),
            android.util.Base64.URL_SAFE or android.util.Base64.NO_PADDING or android.util.Base64.NO_WRAP
        )
        if (!contextPrefs().edit().putString("oauth_pkce_code_verifier", verifier).commit()) {
            throw IOException("No se pudo guardar la verificación segura de Google. Inténtalo de nuevo.")
        }
        val redirect = java.net.URLEncoder.encode("cajuma://auth-callback", "UTF-8")
        val encodedChallenge = java.net.URLEncoder.encode(challenge, "UTF-8")
        return projectUrl.trimEnd('/') +
            "/auth/v1/authorize?provider=google&redirect_to=" + redirect +
            "&code_challenge=" + encodedChallenge + "&code_challenge_method=s256"
    }

    private fun contextPrefs() =
        appContext.getSharedPreferences("cajuma_oauth", Context.MODE_PRIVATE)

    suspend fun exchangePkceCode(code: String) = withContext(Dispatchers.IO) {
        if (code.isBlank()) throw IOException("Supabase no ha devuelto el código PKCE.")
        val prefs = contextPrefs()
        val verifier = prefs.getString("oauth_pkce_code_verifier", null)
            ?: throw IOException("No se encuentra la verificación PKCE guardada. Inicia de nuevo el acceso con Google.")
        try {
            val codeHash = android.util.Base64.encodeToString(
                java.security.MessageDigest.getInstance("SHA-256").digest(code.toByteArray(Charsets.UTF_8)),
                android.util.Base64.NO_WRAP
            )
            if (prefs.getString("oauth_pkce_consumed_code", null) == codeHash) {
                throw IOException("Este código de Google ya se procesó. Inicia un nuevo acceso.")
            }
            if (!prefs.edit().remove("oauth_pkce_code_verifier").putString("oauth_pkce_consumed_code", codeHash).commit()) {
                throw IOException("No se pudo bloquear el código PKCE para evitar un segundo intercambio.")
            }
            val payload = JSONObject().put("auth_code", code).put("code_verifier", verifier)
            val result = request(
                "/auth/v1/token?grant_type=pkce",
                "POST",
                payload.toString(),
                token = null,
                allowRefresh = false
            )
            val authUser = result?.optJSONObject("user")
            val uid = authUser?.optString("id").orEmpty()
            val email = authUser?.optString("email").orEmpty()
            val access = result?.optString("access_token").orEmpty()
            val refresh = result?.optString("refresh_token").orEmpty()
            if (uid.isBlank() || access.isBlank() || refresh.isBlank()) {
                throw IOException("Supabase no devolvió una sesión completa tras Google.")
            }
            user = CajumaUser(uid, email, access, refresh)
            sessionStore.save(user!!)
        } finally {
            // A verifier is single-use. Do not accidentally reuse it on a later login.
            prefs.edit().remove("oauth_pkce_code_verifier").apply()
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
        val result = request("/auth/v1/token?grant_type=password", "POST", payload.toString(), token = null, followRedirects = false)
        val uid = result?.optJSONObject("user")?.optString("id").orEmpty()
        val access = result?.optString("access_token").orEmpty()
        if (uid.isBlank() || access.isBlank()) throw IOException("Supabase no ha devuelto una sesión válida.")
        user = CajumaUser(uid, email.trim(), access, result?.optString("refresh_token").orEmpty())
        sessionStore.save(user!!)
    }

    suspend fun loadMyProfile(): CajumaProfile? = withContext(Dispatchers.IO) {
        val current = user ?: return@withContext null
        val rows = request("/rest/v1/profiles?select=id,username,display_name,avatar_url,email,phone&id=eq.${current.id}&limit=1")?.optJSONArray("data") ?: JSONArray()
        if (rows.length() == 0) return@withContext null
        val row = rows.getJSONObject(0)
        val username = row.optString("username")
        val superAdmin = runCatching { isSuperAdmin() }.getOrDefault(false)
        CajumaProfile(
            row.optString("id", current.id),
            username,
            row.optString("display_name").ifBlank { username.ifBlank { current.email.substringBefore("@") } },
            signedAvatarUrl(row.optString("avatar_url")),
            row.optString("email").ifBlank { current.email },
            row.optString("phone").takeUnless { it == "null" }.orEmpty(),
            superAdmin,
            row.optString("display_name").isNotBlank()
        )
    }

    /**
     * Contactos autorizados para Modo Infantil: solo relaciones explícitamente aceptadas.
     * No incorpora participantes de chats históricos ni cuentas descubiertas por otros medios.
     */
    suspend fun loadApprovedFamilyMembers(): List<CajumaProfile> = withContext(Dispatchers.IO) {
        val current = user ?: return@withContext emptyList()
        val acceptedRows = request(
            "/rest/v1/contact_requests?select=requester_id,recipient_id&status=eq.accepted&or=(requester_id.eq.${current.id},recipient_id.eq.${current.id})"
        )?.optJSONArray("data") ?: JSONArray()
        val approvedIds = linkedSetOf<String>()
        for (i in 0 until acceptedRows.length()) {
            val row = acceptedRows.getJSONObject(i)
            val requester = row.optString("requester_id")
            val recipient = row.optString("recipient_id")
            if (requester == current.id && recipient.isNotBlank()) approvedIds.add(recipient)
            if (recipient == current.id && requester.isNotBlank()) approvedIds.add(requester)
        }
        approvedIds.remove(current.id)
        if (approvedIds.isEmpty()) return@withContext emptyList()
        val profiles = mutableListOf<JSONObject>()
        // Fetch in small ID batches so the preferred relative is never lost to a 200-row cap.
        approvedIds.toList().chunked(100).forEach { batch ->
            val ids = batch.joinToString(",")
            val rows = request(
                "/rest/v1/profiles?select=id,username,display_name,avatar_url&id=in.($ids)&order=display_name.asc&limit=200"
            )?.optJSONArray("data") ?: JSONArray()
            for (index in 0 until rows.length()) profiles.add(rows.getJSONObject(index))
        }
        profiles.mapNotNull { row ->
            val id = row.optString("id")
            val username = row.optString("username")
            if (id.isBlank() || username.isBlank()) null else CajumaProfile(
                id, username, row.optString("display_name").ifBlank { username },
                runCatching { signedAvatarUrl(row.optString("avatar_url")) }.getOrDefault("")
            )
        }
    }

    suspend fun isConversationAllowedForChild(conversationId: String): Boolean = withContext(Dispatchers.IO) {
        val current = user ?: return@withContext false
        if (conversationId.isBlank()) return@withContext false
        val acceptedRows = request(
            "/rest/v1/contact_requests?select=requester_id,recipient_id&status=eq.accepted&or=(requester_id.eq.${current.id},recipient_id.eq.${current.id})"
        )?.optJSONArray("data") ?: return@withContext false
        val approvedIds = linkedSetOf<String>()
        for (i in 0 until acceptedRows.length()) {
            val row = acceptedRows.getJSONObject(i)
            val requester = row.optString("requester_id")
            val recipient = row.optString("recipient_id")
            if (requester == current.id && recipient.isNotBlank()) approvedIds.add(recipient)
            if (recipient == current.id && requester.isNotBlank()) approvedIds.add(requester)
        }
        approvedIds.remove(current.id)
        if (approvedIds.isEmpty()) return@withContext false
        val members = request(
            "/rest/v1/conversation_members?select=user_id&conversation_id=eq.$conversationId"
        )?.optJSONArray("data") ?: return@withContext false
        val memberIds = (0 until members.length()).mapNotNull { members.optJSONObject(it)?.optString("user_id") }
            .filter { it.isNotBlank() }.toSet()
        current.id in memberIds && memberIds.size >= 2 && (memberIds - current.id).all { it in approvedIds }
    }

    suspend fun loadFamilyMembers(): List<CajumaProfile> = withContext(Dispatchers.IO) {
        val current = user ?: return@withContext emptyList()
        // Construye el círculo con relaciones aceptadas y miembros de conversaciones compartidas.
        // No se enumera la tabla profiles ni se muestran cuentas recién registradas sin vínculo.
        val acceptedRows = request(
            "/rest/v1/contact_requests?select=requester_id,recipient_id&status=eq.accepted&or=(requester_id.eq.${current.id},recipient_id.eq.${current.id})"
        )?.optJSONArray("data") ?: JSONArray()
        val ownMemberships = request(
            "/rest/v1/conversation_members?select=conversation_id&user_id=eq.${current.id}"
        )?.optJSONArray("data") ?: JSONArray()
        val conversationIds = (0 until ownMemberships.length()).mapNotNull {
            ownMemberships.optJSONObject(it)?.optString("conversation_id")?.takeIf { id -> id.isNotBlank() }
        }.distinct()
        val linkedIds = linkedSetOf<String>()
        for (i in 0 until acceptedRows.length()) {
            val row = acceptedRows.getJSONObject(i)
            val requester = row.optString("requester_id")
            val recipient = row.optString("recipient_id")
            if (requester == current.id && recipient.isNotBlank()) linkedIds.add(recipient)
            if (recipient == current.id && requester.isNotBlank()) linkedIds.add(requester)
        }
        if (conversationIds.isNotEmpty()) {
            val ids = conversationIds.joinToString(",")
            val peers = request(
                "/rest/v1/conversation_members?select=user_id&conversation_id=in.($ids)&user_id=neq.${current.id}"
            )?.optJSONArray("data") ?: JSONArray()
            for (i in 0 until peers.length()) {
                peers.optJSONObject(i)?.optString("user_id")?.takeIf { it.isNotBlank() }?.let(linkedIds::add)
            }
        }
        linkedIds.remove(current.id)
        if (linkedIds.isEmpty()) return@withContext emptyList()
        val ids = linkedIds.joinToString(",")
        val rows = request(
            "/rest/v1/profiles?select=id,username,display_name,avatar_url&id=in.($ids)&order=display_name.asc&limit=200"
        )?.optJSONArray("data") ?: JSONArray()
        (0 until rows.length()).mapNotNull { index ->
            val row = rows.getJSONObject(index)
            val id = row.optString("id")
            val username = row.optString("username")
            if (id.isBlank() || username.isBlank()) null else CajumaProfile(
                id, username, row.optString("display_name").ifBlank { username }, signedAvatarUrl(row.optString("avatar_url"))
            )
        }
    }

    suspend fun searchProfiles(searchText: String): List<CajumaProfile> = withContext(Dispatchers.IO) {
        val term = searchText.trim().removePrefix("@")
        if (term.length < 3) throw IOException("Escribe al menos 3 caracteres para buscar.")
        val rows = request("/rest/v1/rpc/search_profiles", "POST", JSONObject().put("search_text", term).toString())?.optJSONArray("data") ?: JSONArray()
        (0 until rows.length()).map { i ->
            val row = rows.getJSONObject(i)
            CajumaProfile(row.optString("id"), row.optString("username"),
                row.optString("display_name").ifBlank { row.optString("username") }, signedAvatarUrl(row.optString("avatar_url")))
        }
    }

    suspend fun sendContactRequestByIdentifier(identifier: String) = withContext(Dispatchers.IO) {
        val value = identifier.trim()
        if (value.isBlank()) throw IOException("Introduce un teléfono, correo o @usuario exacto.")
        request("/rest/v1/rpc/create_contact_request_by_identifier", "POST",
            JSONObject().put("p_identifier", value).toString())
    }

    suspend fun searchContacts(query: String): List<CajumaProfile> = withContext(Dispatchers.IO) {
        val value = query.trim()
        if (value.isBlank()) throw IOException("Escribe un teléfono, correo o @usuario.")
        val looksLikeEmail = value.contains("@") && !value.startsWith("@")
        val looksLikePhone = value.any { it.isDigit() } && value.all { it.isDigit() || it in "+ -()." }
        if (looksLikeEmail || looksLikePhone) {
            val rows = request("/rest/v1/rpc/find_user_by_phone_or_email", "POST",
                JSONObject().put("p_identifier", value).toString())?.optJSONArray("data") ?: JSONArray()
            (0 until rows.length()).map { i ->
                val row = rows.getJSONObject(i)
                CajumaProfile(row.optString("id"), row.optString("username"),
                    row.optString("display_name").ifBlank { row.optString("username") }, signedAvatarUrl(row.optString("avatar_url")))
            }
        } else searchProfiles(value)
    }

    /** Server-side HMAC matching; no reusable client hash or address-book copy is stored. */
    suspend fun findUsersByPhoneOrEmail(identifiers: List<String>): List<CajumaDirectoryMatch> = withContext(Dispatchers.IO) {
        val safeIdentifiers = identifiers.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (safeIdentifiers.isEmpty()) return@withContext emptyList()
        val found = mutableListOf<CajumaDirectoryMatch>()
        // Keep each request at 200 identifiers, below the RPC hard limit of 250.
        for (batch in safeIdentifiers.chunked(200)) {
            val rows = request("/rest/v1/rpc/match_cajuma_contacts_private", "POST",
                JSONObject().put("p_identifiers", JSONArray(batch)).toString())?.optJSONArray("data") ?: JSONArray()
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                val id = row.optString("id")
                val matchedIdentifier = row.optString("matched_identifier")
                if (id.isNotBlank() && matchedIdentifier.isNotBlank()) found.add(CajumaDirectoryMatch(
                    CajumaProfile(id, row.optString("username"),
                        row.optString("display_name").ifBlank { row.optString("username") }, signedAvatarUrl(row.optString("avatar_url"))),
                    matchedIdentifier
                ))
            }
        }
        found.distinctBy { it.profile.id }
    }

    suspend fun findUser(username: String): Pair<String, String> = withContext(Dispatchers.IO) {
        val result = searchProfiles(username).firstOrNull { it.username.equals(username.trim().removePrefix("@"), true) }
            ?: throw IOException("No existe ese usuario de FamiLink.")
        result.id to result.displayName
    }

    suspend fun sendContactRequest(username: String) = withContext(Dispatchers.IO) {
        val target = searchProfiles(username).firstOrNull { it.username.equals(username.trim().removePrefix("@"), true) }
            ?: throw IOException("No se ha encontrado ese nombre de usuario.")
        sendContactRequestToUser(target.id)
    }

    suspend fun sendContactRequestToUser(userId: String) = withContext(Dispatchers.IO) {
        val current = user ?: throw IOException("Inicia sesión de nuevo.")
        if (userId.isBlank() || userId == current.id) throw IOException("No puedes enviarte una solicitud a ti mismo.")
        request("/rest/v1/rpc/create_contact_request", "POST", JSONObject().put("p_recipient_id", userId).toString())
    }

    suspend fun loadIncomingContactRequests(): List<CajumaContactRequest> = withContext(Dispatchers.IO) {
        val rows = request("/rest/v1/rpc/list_incoming_contact_requests", "POST", "{}")?.optJSONArray("data") ?: JSONArray()
        (0 until rows.length()).map { i ->
            val row = rows.getJSONObject(i)
            CajumaContactRequest(row.optString("request_id"), row.optString("requester_id"), row.optString("username"), row.optString("display_name"), signedAvatarUrl(row.optString("avatar_url")), row.optString("created_at"))
        }
    }

    suspend fun respondToContactRequest(requestId: String, accept: Boolean) = withContext(Dispatchers.IO) {
        val result = request("/rest/v1/rpc/respond_contact_request", "POST", JSONObject().put("request_id", requestId).put("accept_request", accept).toString())
        val value = result?.optBoolean("data", false) ?: false
        if (!value) throw IOException("La solicitud ya no está pendiente o no te pertenece.")
    }

    suspend fun createDirectConversation(username: String): CajumaConversation = withContext(Dispatchers.IO) {
        if (user == null) throw IOException("Inicia sesión de nuevo.")
        val name = username.trim().removePrefix("@")
        if (name.isBlank()) throw IOException("Escribe el nombre de usuario.")
        val payload = JSONObject().put("p_username", name)
        val created = request("/rest/v1/rpc/cajuma_create_direct_conversation", "POST", payload.toString())
        val row = created?.optJSONArray("data")?.optJSONObject(0)
            ?: throw IOException("Supabase no devolvió la conversación creada.")
        val encodedName = java.net.URLEncoder.encode(name, "UTF-8")
        val profile = request("/rest/v1/profiles?select=username,display_name,avatar_url&username=eq.$encodedName&limit=1")
            ?.optJSONArray("data")?.optJSONObject(0)
        val visibleName = profile?.optString("display_name").orEmpty()
            .ifBlank { row.optString("title").ifBlank { name } }
        val handle = profile?.optString("username").orEmpty().ifBlank { name }
        CajumaConversation(
            row.getString("id"), visibleName, row.optBoolean("is_group"),
            avatarUrl = signedAvatarUrl(profile?.optString("avatar_url").orEmpty()), subtitle = "@$handle"
        )
    }

    suspend fun loadConversations(): List<CajumaConversation> = withContext(Dispatchers.IO) {
        val current = user ?: return@withContext emptyList()
        val memberships = request("/rest/v1/conversation_members?select=conversation_id&user_id=eq.${current.id}")?.optJSONArray("data") ?: JSONArray()
        if (memberships.length() == 0) return@withContext emptyList()
        val ids = (0 until memberships.length()).map { memberships.getJSONObject(it).getString("conversation_id") }
        val inList = ids.joinToString(",")
        val rows = request("/rest/v1/conversations?select=id,title,is_group,updated_at&id=in.($inList)&order=updated_at.desc")?.optJSONArray("data") ?: JSONArray()
        (0 until rows.length()).mapNotNull { i ->
            val row = rows.getJSONObject(i)
            val id = row.getString("id")
            val latestRows = request("/rest/v1/messages?select=body,created_at&conversation_id=eq.$id&deleted_at=is.null&order=created_at.desc&limit=1")?.optJSONArray("data") ?: JSONArray()
            val latest = latestRows.optJSONObject(0)
            val ownMember = request("/rest/v1/conversation_members?select=last_read_at&conversation_id=eq.$id&user_id=eq.${current.id}&limit=1")
                ?.optJSONArray("data")?.optJSONObject(0)
            val lastReadAt = ownMember?.optString("last_read_at").orEmpty().takeUnless { it == "null" }.orEmpty()
            val unreadQuery = buildString {
                append("/rest/v1/messages?select=id&conversation_id=eq.$id&sender_id=neq.${current.id}&deleted_at=is.null")
                if (lastReadAt.isNotBlank()) append("&created_at=gt.${java.net.URLEncoder.encode(lastReadAt, "UTF-8")}")
                append("&limit=1000")
            }
            val unreadCount = request(unreadQuery)?.optJSONArray("data")?.length() ?: 0
            val isGroup = row.optBoolean("is_group")
            var title = row.optString("title").ifBlank { "Grupo familiar" }
            var subtitle = if (isGroup) "Grupo familiar" else ""
            var avatarUrl = ""
            if (!isGroup) {
                val peerRows = request("/rest/v1/conversation_members?select=user_id&conversation_id=eq.$id&user_id=neq.${current.id}&limit=1")?.optJSONArray("data")
                val peerId = peerRows?.optJSONObject(0)?.optString("user_id").orEmpty()
                // A direct conversation without another participant is a self-chat: keep it out of the list.
                if (peerId.isBlank()) return@mapNotNull null
                val profile = request("/rest/v1/profiles?select=username,display_name,avatar_url&id=eq.$peerId&limit=1")
                    ?.optJSONArray("data")?.optJSONObject(0)
                val username = profile?.optString("username").orEmpty()
                title = profile?.optString("display_name").orEmpty().ifBlank {
                    username.ifBlank { row.optString("title").ifBlank { "Contacto" } }
                }
                subtitle = username.takeIf { it.isNotBlank() }?.let { "@$it" }.orEmpty()
                avatarUrl = signedAvatarUrl(profile?.optString("avatar_url").orEmpty())
            }
            CajumaConversation(
                id, title, isGroup, latest?.optString("body").orEmpty(),
                latest?.optString("created_at").orEmpty(), avatarUrl, subtitle, unreadCount
            )
        }
    }

    suspend fun loadMessages(conversationId: String): List<CajumaMessage> = withContext(Dispatchers.IO) {
        val rows = request("/rest/v1/messages?select=id,sender_id,body,created_at,media_path,reply_to_id,message_type&conversation_id=eq.$conversationId&deleted_at=is.null&order=created_at.asc&limit=200")?.optJSONArray("data") ?: JSONArray()
        if (rows.length() == 0) return@withContext emptyList()
        val senderIds = (0 until rows.length()).mapNotNull {
            rows.optJSONObject(it)?.optString("sender_id")?.takeIf { id -> id.isNotBlank() }
        }.distinct()
        val senderNames = runCatching {
            if (senderIds.isEmpty()) emptyMap() else {
                val ids = senderIds.joinToString(",")
                val profiles = request("/rest/v1/profiles?select=id,username,display_name&id=in.($ids)")?.optJSONArray("data") ?: JSONArray()
                (0 until profiles.length()).associate {
                    val profile = profiles.getJSONObject(it)
                    val id = profile.optString("id")
                    id to profile.optString("display_name").ifBlank {
                        profile.optString("username").ifBlank { "Familiar" }
                    }
                }
            }
        }.getOrDefault(emptyMap())
        val currentUser = user?.id.orEmpty()
        val peerReadAt = if (currentUser.isBlank()) "" else runCatching {
            val peerRows = request("/rest/v1/conversation_members?select=last_read_at&conversation_id=eq.$conversationId&user_id=neq.$currentUser&last_read_at=not.is.null&order=last_read_at.desc&limit=1")?.optJSONArray("data") ?: JSONArray()
            peerRows.optJSONObject(0)?.optString("last_read_at").orEmpty()
        }.getOrDefault("")
        (0 until rows.length()).map { i ->
            val row = rows.getJSONObject(i)
            val senderId = row.optString("sender_id")
            val createdAt = row.optString("created_at")
            val mediaPath = row.opt("media_path")?.toString()?.trim()
                ?.takeUnless { it.isBlank() || it.equals("null", ignoreCase = true) }.orEmpty()
            val mediaUrl = mediaPath.takeIf { it.isNotBlank() }
                ?.let { path -> runCatching { signedMediaUrl(path) }.getOrDefault("") }.orEmpty()
            CajumaMessage(
                row.getString("id"), senderId, row.optString("body"), createdAt,
                imageUrl = mediaUrl, senderName = senderNames[senderId].orEmpty(), mediaPath = mediaPath,
                replyToId = row.optString("reply_to_id"), messageType = row.optString("message_type", "text"),
                isRead = senderId == currentUser && peerReadAt.isNotBlank() && peerReadAt >= createdAt
            )
        }
    }

    // Resolve optional files only after PostgreSQL messages have been rendered.
    // A missing Storage object (404/400 NoSuchKey) must not hide text messages.
    suspend fun resolveMessageMedia(messages: List<CajumaMessage>): List<CajumaMessage> = withContext(Dispatchers.IO) {
        messages.map { message ->
            if (message.mediaPath.isBlank()) message
            else message.copy(imageUrl = runCatching { signedMediaUrl(message.mediaPath) }.getOrDefault(""))
        }
    }

    suspend fun removeConversationForCurrentUser(conversationId: String) = withContext(Dispatchers.IO) {
        val current = user ?: throw IOException("Inicia sesión de nuevo.")
        val result = request(
            "/rest/v1/conversation_members?conversation_id=eq.$conversationId&user_id=eq.${current.id}",
            "DELETE",
            prefer = "return=representation"
        )
        val removed = result?.optJSONArray("data")?.length() ?: 0
        if (removed == 0) throw IOException("Supabase no ha eliminado la conversación. Comprueba los permisos de tu cuenta.")
    }

    suspend fun markConversationRead(conversationId: String) = withContext(Dispatchers.IO) {
        val current = user ?: return@withContext
        request("/rest/v1/conversation_members?conversation_id=eq.$conversationId&user_id=eq.${current.id}", "PATCH",
            JSONObject().put("last_read_at", java.time.Instant.now().toString()).toString(), prefer = "return=minimal")
    }

    suspend fun sendMessage(
        conversationId: String, body: String, replyToId: String? = null, messageType: String = "text"
    ): CajumaMessage = withContext(Dispatchers.IO) {
        val current = user ?: throw IOException("Inicia sesión de nuevo.")
        val normalizedBody = body.trim()
        if (messageType !in setOf("text", "sos")) throw IOException("Tipo de mensaje no válido.")
        val payload = JSONObject().put("conversation_id", conversationId).put("sender_id", current.id)
            .put("body", normalizedBody).put("content", normalizedBody).put("message_type", messageType)
        if (!replyToId.isNullOrBlank()) payload.put("reply_to_id", replyToId)
        val result = request("/rest/v1/messages", "POST", payload.toString(), prefer = "return=representation")
        val row = result?.optJSONArray("data")?.optJSONObject(0)
            ?: throw IOException("El mensaje se envió, pero el servidor no devolvió su confirmación.")
        CajumaMessage(row.optString("id"), current.id, row.optString("body"),
            row.optString("created_at"), senderName = "Tú", replyToId = row.optString("reply_to_id"),
            messageType = messageType)
    }


    suspend fun sendVoiceNote(context: Context, conversationId: String, uri: Uri): CajumaMessage = withContext(Dispatchers.IO) {
        val current = user ?: throw IOException("Inicia sesión de nuevo.")
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                if (total > 12 * 1024 * 1024) throw IOException("La nota de voz supera 12 MB.")
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        } ?: throw IOException("No se pudo leer la grabación.")
        if (bytes.isEmpty()) throw IOException("La grabación está vacía.")
        val path = "$conversationId/${UUID.randomUUID()}.m4a"
        val encoded = path.split("/").joinToString("/") { java.net.URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
        val upload = Request.Builder().url(projectUrl.trimEnd('/') + "/storage/v1/object/cajuma-media/" + encoded)
            .header("apikey", anonKey).header("Authorization", "Bearer ${current.accessToken}")
            .header("Content-Type", "audio/mp4").header("x-upsert", "false")
            .post(bytes.toRequestBody("audio/mp4".toMediaType())).build()
        http.newCall(upload).execute().use { response ->
            if (!response.isSuccessful) throw IOException("No se pudo subir la nota de voz (servidor ${response.code}).")
        }
        val voiceMetadata = JSONObject().put("conversation_id", conversationId).put("uploaded_by", current.id)
            .put("storage_path", path).put("media_type", "audio").put("file_name", "nota-de-voz.m4a")
            .put("mime_type", "audio/mp4").put("size_bytes", bytes.size)
        request("/rest/v1/conversation_media", "POST", voiceMetadata.toString(), prefer = "return=minimal")
        val payload = JSONObject().put("conversation_id", conversationId).put("sender_id", current.id)
            .put("body", "Nota de voz").put("content", "Nota de voz")
            .put("message_type", "audio").put("media_path", path)
        val result = request("/rest/v1/messages", "POST", payload.toString(), prefer = "return=representation")
        val row = result?.optJSONArray("data")?.optJSONObject(0)
            ?: throw IOException("La nota se subió, pero no se confirmó el mensaje.")
        CajumaMessage(row.optString("id"), current.id, "Nota de voz", row.optString("created_at"),
            imageUrl = signedMediaUrl(path), senderName = "Tú", mediaPath = path, messageType = "audio")
    }

    suspend fun uploadConversationImage(context: Context, conversationId: String, uri: Uri, caption: String = "") = withContext(Dispatchers.IO) {
        val current = user ?: throw IOException("Inicia sesión de nuevo.")
        val resolver = context.contentResolver
        val mime = resolver.getType(uri)?.lowercase() ?: "image/jpeg"
        if (mime !in setOf("image/jpeg", "image/png", "image/webp")) throw IOException("Selecciona una foto JPG, PNG o WEBP.")
        val bytes = resolver.openInputStream(uri)?.use { input ->
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                if (total > 15 * 1024 * 1024) throw IOException("La foto supera el límite de 15 MB.")
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        } ?: throw IOException("No se pudo leer la foto seleccionada.")
        if (bytes.isEmpty()) throw IOException("La foto está vacía.")
        val extension = when (mime) { "image/png" -> "png"; "image/webp" -> "webp"; else -> "jpg" }
        val fileName = "photo-${System.currentTimeMillis()}.$extension"
        val path = "$conversationId/${UUID.randomUUID()}-$fileName"
        val encodedPath = path.split("/").joinToString("/") { java.net.URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
        val upload = Request.Builder().url(projectUrl.trimEnd('/') + "/storage/v1/object/cajuma-media/" + encodedPath)
            .header("apikey", anonKey).header("Authorization", "Bearer ${current.accessToken}")
            .header("Content-Type", mime).header("x-upsert", "false")
            .post(bytes.toRequestBody(mime.toMediaType())).build()
        http.newCall(upload).execute().use { response ->
            if (!response.isSuccessful) throw IOException("No se pudo subir la foto (servidor ${response.code}).")
        }
        val metadata = JSONObject().put("conversation_id", conversationId).put("uploaded_by", current.id)
            .put("storage_path", path).put("media_type", "image").put("file_name", fileName)
            .put("mime_type", mime).put("size_bytes", bytes.size)
        request("/rest/v1/conversation_media", "POST", metadata.toString(), prefer = "return=minimal")
        val messageBody = caption.trim().ifBlank { " " }
        request("/rest/v1/messages", "POST", JSONObject().put("conversation_id", conversationId)
            .put("sender_id", current.id).put("body", messageBody).put("content", messageBody)
            .put("media_path", path).toString(), prefer = "return=minimal")
    }

    suspend fun uploadConversationFile(context: Context, conversationId: String, uri: Uri): CajumaMessage = withContext(Dispatchers.IO) {
        val current = user ?: throw IOException("Inicia sesión de nuevo.")
        val resolver = context.contentResolver
        val mime = resolver.getType(uri)?.lowercase()?.substringBefore(';') ?: "application/octet-stream"
        val allowed = mime.startsWith("image/") || mime in setOf(
            "application/pdf", "text/plain", "application/zip", "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.ms-excel", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/vnd.ms-powerpoint", "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "application/octet-stream"
        )
        if (!allowed) throw IOException("Tipo de archivo no permitido.")
        val bytes = resolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                if (total > 25 * 1024 * 1024) throw IOException("El archivo supera el límite de 25 MB.")
                out.write(buffer, 0, count)
            }
            out.toByteArray()
        } ?: throw IOException("No se pudo leer el archivo.")
        if (bytes.isEmpty()) throw IOException("El archivo está vacío.")
        val rawName = (uri.lastPathSegment ?: "archivo").substringAfterLast('/').take(120)
        val safeName = rawName.replace(Regex("[^A-Za-z0-9._ -]"), "_").ifBlank { "archivo" }
        val path = conversationId + "/" + UUID.randomUUID() + "-" + safeName
        val encoded = path.split("/").joinToString("/") { java.net.URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
        val upload = Request.Builder().url(projectUrl.trimEnd('/') + "/storage/v1/object/cajuma-media/" + encoded)
            .header("apikey", anonKey).header("Authorization", "Bearer " + current.accessToken)
            .header("Content-Type", mime).header("x-upsert", "false")
            .post(bytes.toRequestBody(mime.toMediaType())).build()
        http.newCall(upload).execute().use { response ->
            if (!response.isSuccessful) throw IOException("No se pudo subir el archivo (servidor " + response.code + ").")
        }
        try {
            request("/rest/v1/conversation_media", "POST",
                JSONObject().put("conversation_id", conversationId).put("uploaded_by", current.id)
                    .put("storage_path", path).put("media_type", "file").put("file_name", safeName)
                    .put("mime_type", mime).put("size_bytes", bytes.size).toString(), prefer = "return=minimal")
            val body = JSONObject().put("conversation_id", conversationId).put("sender_id", current.id)
                .put("body", safeName).put("content", safeName).put("message_type", "file").put("media_path", path)
            val result = request("/rest/v1/messages", "POST", body.toString(), prefer = "return=representation")
            val row = result?.optJSONArray("data")?.optJSONObject(0)
                ?: throw IOException("El archivo se subió, pero no se confirmó el mensaje.")
            CajumaMessage(row.optString("id"), current.id, safeName, row.optString("created_at"),
                senderName = "Tú", mediaPath = path, messageType = "file")
        } catch (e: Exception) {
            runCatching { request("/storage/v1/object/cajuma-media/" + encoded, "DELETE") }
            throw e
        }
    }

    suspend fun createMediaDownloadUrl(path: String): String = withContext(Dispatchers.IO) { signedMediaUrl(path) }

    suspend fun clearConversationForEveryone(conversationId: String): Int = withContext(Dispatchers.IO) {
        val result = request("/rest/v1/rpc/cajuma_clear_conversation", "POST",
            JSONObject().put("p_conversation_id", conversationId).toString())
        result?.optInt("data", result.optInt("result", 0)) ?: 0
    }

    suspend fun loadChatPresence(conversationId: String): String = withContext(Dispatchers.IO) {
        val current = user ?: return@withContext "Desconectado"
        if (conversationId.isBlank()) return@withContext "Desconectado"
        val members = request(
            "/rest/v1/conversation_members?select=user_id&conversation_id=eq.$conversationId&user_id=neq.${current.id}"
        )?.optJSONArray("data") ?: JSONArray()
        val peerIds = (0 until members.length()).mapNotNull {
            members.optJSONObject(it)?.optString("user_id")?.takeIf(String::isNotBlank)
        }.distinct()
        if (peerIds.isEmpty()) return@withContext "Desconectado"
        val ids = peerIds.joinToString(",")
        val rows = request(
            "/rest/v1/cajuma_presence?select=user_id,status,expires_at,typing_conversation_id,typing_until&user_id=in.($ids)"
        )?.optJSONArray("data") ?: JSONArray()
        val now = java.time.Instant.now()
        var online = false
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            val expiry = runCatching { java.time.Instant.parse(row.optString("expires_at")) }.getOrNull()
            val typingUntil = runCatching { java.time.Instant.parse(row.optString("typing_until")) }.getOrNull()
            val isTypingHere = row.optString("typing_conversation_id") == conversationId &&
                typingUntil != null && typingUntil.isAfter(now)
            if (isTypingHere) return@withContext "Escribiendo…"
            if (row.optString("status") == "online" && expiry != null && expiry.isAfter(now)) online = true
        }
        if (online) "En línea" else "Desconectado"
    }

    suspend fun setTyping(conversationId: String, typing: Boolean) = withContext(Dispatchers.IO) {
        val current = user ?: throw IOException("Inicia sesión de nuevo.")
        if (conversationId.isBlank()) return@withContext
        if (typing) setPresence("online")
        val payload = if (typing) JSONObject()
            .put("typing_conversation_id", conversationId)
            .put("typing_until", java.time.Instant.now().plusSeconds(6).toString())
        else JSONObject()
            .put("typing_conversation_id", JSONObject.NULL)
            .put("typing_until", JSONObject.NULL)
        request("/rest/v1/cajuma_presence?user_id=eq.${current.id}", "PATCH", payload.toString(), prefer = "return=minimal")
    }

    suspend fun setPresence(status: String) = withContext(Dispatchers.IO) {
        if (status !in setOf("online", "away", "offline")) throw IOException("Estado de presencia no válido.")
        request("/rest/v1/rpc/cajuma_set_presence", "POST", JSONObject().put("p_status", status).toString())
    }

    suspend fun blockContact(userId: String) = withContext(Dispatchers.IO) {
        request("/rest/v1/rpc/cajuma_block_contact", "POST", JSONObject().put("p_user_id", userId).toString())
    }

    suspend fun unblockContact(userId: String) = withContext(Dispatchers.IO) {
        request("/rest/v1/rpc/cajuma_unblock_contact", "POST", JSONObject().put("p_user_id", userId).toString())
    }

    suspend fun loadBlockedContacts(): Set<String> = withContext(Dispatchers.IO) {
        val rows = request("/rest/v1/cajuma_contact_blocks?select=blocked_id")?.optJSONArray("data") ?: JSONArray()
        (0 until rows.length()).mapNotNull { rows.optJSONObject(it)?.optString("blocked_id")?.takeIf(String::isNotBlank) }.toSet()
    }

    private fun signedAvatarUrl(rawPath: String): String {
        if (rawPath.isBlank()) return ""
        val path = if (rawPath.contains("/cajuma-avatars/")) rawPath.substringAfter("/cajuma-avatars/").substringBefore("?") else rawPath
        if (path.startsWith("http://") || path.startsWith("https://")) return ""
        val encoded = path.split("/").joinToString("/") { java.net.URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
        val signed = request("/storage/v1/object/sign/cajuma-avatars/$encoded", "POST",
            JSONObject().put("expiresIn", 3600).toString())?.optString("signedURL").orEmpty()
        if (signed.isBlank()) return ""
        return projectUrl.trimEnd('/') + "/storage/v1" + if (signed.startsWith("/")) signed else "/$signed"
    }

    private fun signedMediaUrl(path: String): String {
        val safePath = path.trim()
        if (safePath.isBlank() || safePath.equals("null", ignoreCase = true)) {
            throw IOException("La ruta del archivo multimedia no es válida.")
        }
        val encoded = safePath.split("/").joinToString("/") { java.net.URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
        val signed = request("/storage/v1/object/sign/cajuma-media/$encoded", "POST",
            JSONObject().put("expiresIn", 3600).toString())?.optString("signedURL").orEmpty()
        if (signed.isBlank()) throw IOException("No se pudo generar el enlace de la foto.")
        return projectUrl.trimEnd('/') + "/storage/v1" + if (signed.startsWith("/")) signed else "/$signed"
    }

    suspend fun deleteMessage(messageId: String) = withContext(Dispatchers.IO) {
        val current = user ?: throw IOException("Inicia sesión de nuevo.")
        val result = request("/rest/v1/messages?id=eq.$messageId&sender_id=eq." + current.id, "PATCH",
            JSONObject().put("deleted_at", java.time.Instant.now().toString()).toString(), prefer = "return=representation")
        if ((result?.optJSONArray("data")?.length() ?: 0) == 0) throw IOException("Solo puedes borrar tus propios mensajes.")
    }

    suspend fun createTextStory(body: String, backgroundIndex: Int) = withContext(Dispatchers.IO) {
        val current = user ?: throw IOException("Inicia sesión de nuevo.")
        if (body.isBlank()) throw IOException("Escribe un texto para tu estado.")
        request("/rest/v1/cajuma_stories", "POST", JSONObject().put("user_id", current.id)
            .put("story_type", "text").put("body", body.trim()).put("background_index", backgroundIndex).toString(), prefer = "return=minimal")
    }

    suspend fun uploadStoryImage(context: Context, uri: Uri) = withContext(Dispatchers.IO) {
        val current = user ?: throw IOException("Inicia sesión de nuevo.")
        val mime = context.contentResolver.getType(uri)?.lowercase() ?: "image/jpeg"
        if (mime !in setOf("image/jpeg", "image/png", "image/webp")) throw IOException("Selecciona una foto JPG, PNG o WEBP.")
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: throw IOException("No se pudo leer la foto.")
        if (bytes.isEmpty() || bytes.size > 15 * 1024 * 1024) throw IOException("La foto debe ocupar menos de 15 MB.")
        val ext = when (mime) { "image/png" -> "png"; "image/webp" -> "webp"; else -> "jpg" }
        val path = current.id + "/stories/" + UUID.randomUUID() + "." + ext
        val encoded = path.split("/").joinToString("/") { java.net.URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
        val req = Request.Builder().url(projectUrl.trimEnd('/') + "/storage/v1/object/cajuma-media/" + encoded)
            .header("apikey", anonKey).header("Authorization", "Bearer " + current.accessToken)
            .header("Content-Type", mime).header("x-upsert", "false").post(bytes.toRequestBody(mime.toMediaType())).build()
        http.newCall(req).execute().use { response ->
            if (!response.isSuccessful) throw IOException("No se pudo subir el estado (" + response.code + ").")
        }
        request("/rest/v1/cajuma_stories", "POST", JSONObject().put("user_id", current.id)
            .put("story_type", "image").put("media_path", path).toString(), prefer = "return=minimal")
    }

    suspend fun loadStories(): List<CajumaStory> = withContext(Dispatchers.IO) {
        val cutoff = java.net.URLEncoder.encode(java.time.Instant.now().minusSeconds(24L * 60L * 60L).toString(), "UTF-8")
        val rows = request("/rest/v1/cajuma_stories?select=id,user_id,story_type,body,background_index,media_path,created_at&created_at=gte.$cutoff&order=created_at.desc&limit=100")?.optJSONArray("data") ?: JSONArray()
        (0 until rows.length()).map { i ->
            val row = rows.getJSONObject(i)
            val uid = row.getString("user_id")
            val profile = request("/rest/v1/profiles?select=display_name,username&id=eq.$uid&limit=1")?.optJSONArray("data")?.optJSONObject(0)
            val path = row.opt("media_path")?.toString()?.trim()
                ?.takeUnless { it.isBlank() || it.equals("null", ignoreCase = true) }.orEmpty()
            val imageUrl = path.takeIf { it.isNotBlank() }
                ?.let { media -> runCatching { signedMediaUrl(media) }.getOrDefault("") }.orEmpty()
            CajumaStory(row.getString("id"), uid, profile?.optString("display_name").orEmpty().ifBlank { profile?.optString("username").orEmpty() },
                row.optString("story_type"), row.optString("body"), row.optInt("background_index"),
                imageUrl, row.optString("created_at"))
        }
    }

    suspend fun loadMemoryLikeStats(): Pair<Set<String>, Map<String, Int>> = withContext(Dispatchers.IO) {
        val current = user ?: return@withContext emptySet<String>() to emptyMap()
        val rows = request("/rest/v1/family_memory_likes?select=target_type,target_id,user_id")?.optJSONArray("data") ?: JSONArray()
        val mine = linkedSetOf<String>()
        val counts = linkedMapOf<String, Int>()
        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i)
            val key = row.optString("target_type") + ":" + row.optString("target_id")
            counts[key] = (counts[key] ?: 0) + 1
            if (row.optString("user_id") == current.id) mine.add(key)
        }
        mine to counts
    }

    suspend fun setMemoryLike(targetType: String, targetId: String, liked: Boolean) = withContext(Dispatchers.IO) {
        val current = user ?: throw IOException("Inicia sesión de nuevo.")
        if (targetType !in setOf("story", "media")) throw IOException("Tipo de recuerdo no válido.")
        if (liked) request("/rest/v1/family_memory_likes", "POST", JSONObject().put("target_type", targetType).put("target_id", targetId).put("user_id", current.id).toString(), prefer = "resolution=ignore-duplicates,return=minimal")
        else request("/rest/v1/family_memory_likes?target_type=eq.$targetType&target_id=eq.$targetId&user_id=eq.${current.id}", "DELETE", prefer = "return=minimal")
    }

    suspend fun loadConversationImages(conversationId: String): List<CajumaMedia> = withContext(Dispatchers.IO) {
        val rows = request("/rest/v1/conversation_media?select=id,storage_path,file_name,uploaded_by,created_at&conversation_id=eq.$conversationId&media_type=eq.image&order=created_at.desc&limit=200")?.optJSONArray("data") ?: JSONArray()
        (0 until rows.length()).mapNotNull { index ->
            val row = rows.getJSONObject(index)
            val path = row.getString("storage_path")
            val uploaderId = row.optString("uploaded_by")
            val uploader = if (uploaderId.isBlank()) null else request("/rest/v1/profiles?select=display_name,username&id=eq.$uploaderId&limit=1")
                ?.optJSONArray("data")?.optJSONObject(0)
            val uploaderName = uploader?.optString("display_name").orEmpty()
                .ifBlank { uploader?.optString("username").orEmpty() }.ifBlank { "Familiar" }
            val encodedPath = path.split("/").joinToString("/") { java.net.URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
            val signed = runCatching {
                request("/storage/v1/object/sign/cajuma-media/$encodedPath", "POST",
                    JSONObject().put("expiresIn", 3600).toString())?.optString("signedURL").orEmpty()
            }.getOrDefault("")
            if (signed.isBlank()) return@mapNotNull null
            val url = projectUrl.trimEnd('/') + "/storage/v1" + if (signed.startsWith("/")) signed else "/$signed"
            CajumaMedia(row.getString("id"), path, url, row.optString("file_name"), row.optString("created_at"), uploaderName)
        }
    }
    suspend fun loadAllConversationImages(): List<CajumaMedia> = withContext(Dispatchers.IO) {
        loadConversations().flatMap { chat -> loadConversationImages(chat.id) }
            .distinctBy { it.id }.sortedByDescending { it.createdAt }
    }


    suspend fun updateProfile(displayName: String, status: String, phone: String = "", avatarUrl: String? = null) = withContext(Dispatchers.IO) {
        val current = user ?: throw IOException("Inicia sesión de nuevo.")
        val name = displayName.trim()
        if (name.isBlank()) throw IOException("El nombre no puede estar vacío.")
        val normalizedPhone = phone.trim().takeIf { it.isNotBlank() }?.let(::normalizeCajumaPhone)
        val metadata = JSONObject().put("display_name", name).put("status", status.trim())
        metadata.put("phone", normalizedPhone ?: JSONObject.NULL)
        if (avatarUrl != null) metadata.put("avatar_url", avatarUrl)
        request("/auth/v1/user", "PUT", JSONObject().put("data", metadata).toString())
        val profile = JSONObject().put("display_name", name)
            .put("phone", normalizedPhone ?: JSONObject.NULL)
        if (avatarUrl != null) profile.put("avatar_url", avatarUrl)
        request("/rest/v1/profiles?id=eq.${current.id}", "PATCH", profile.toString(), prefer = "return=minimal")
    }

    suspend fun uploadProfileImage(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        val current = user ?: throw IOException("Inicia sesión de nuevo.")
        val resolver = context.contentResolver
        val original = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IOException("No se pudo leer la foto seleccionada.")
        if (original.isEmpty() || original.size > 25 * 1024 * 1024) throw IOException("La foto está vacía o supera los 25 MB.")
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(original, 0, original.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("El archivo seleccionado no es una imagen válida.")
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1600) sample *= 2
        val decoded = BitmapFactory.decodeByteArray(original, 0, original.size,
            BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 })
            ?: throw IOException("No se pudo procesar la imagen.")
        val longest = maxOf(decoded.width, decoded.height)
        val scaled = if (longest > 800) {
            val ratio = 800f / longest
            Bitmap.createScaledBitmap(decoded, (decoded.width * ratio).toInt().coerceAtLeast(1),
                (decoded.height * ratio).toInt().coerceAtLeast(1), true).also { if (it !== decoded) decoded.recycle() }
        } else decoded
        val output = ByteArrayOutputStream()
        if (!scaled.compress(Bitmap.CompressFormat.JPEG, 86, output)) throw IOException("No se pudo comprimir la foto.")
        scaled.recycle()
        val jpegBytes = output.toByteArray()
        val path = "${current.id}/avatar.jpg"
        val encoded = path.split("/").joinToString("/") { java.net.URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
        val req = Request.Builder().url(projectUrl.trimEnd('/') + "/storage/v1/object/cajuma-avatars/" + encoded)
            .header("apikey", anonKey).header("Authorization", "Bearer ${current.accessToken}")
            .header("Content-Type", "image/jpeg").header("x-upsert", "true")
            .post(jpegBytes.toRequestBody("image/jpeg".toMediaType())).build()
        http.newCall(req).execute().use { response ->
            if (!response.isSuccessful) throw IOException("No se pudo subir la foto de perfil (servidor ${response.code}).")
        }
        path
    }

    suspend fun savePreferences(values: JSONObject) = withContext(Dispatchers.IO) {
        if (user == null) throw IOException("Inicia sesión de nuevo.")
        request("/auth/v1/user", "PUT", JSONObject().put("data", JSONObject().put("cajuma_preferences", values)).toString())
    }


    suspend fun isSuperAdmin(): Boolean = withContext(Dispatchers.IO) {
        val result = request("/rest/v1/rpc/is_super_admin", "POST", "{}")
            ?: throw IOException("Supabase no pudo verificar el rol administrativo.")
        val value = result.opt("data") ?: result.opt("result")
        when (value) {
            is Boolean -> value
            is String -> value.equals("true", ignoreCase = true)
            else -> false
        }
    }

    suspend fun adminListUsers(): List<CajumaAdminUser> = withContext(Dispatchers.IO) {
        requireSuperAdmin()
        val rows = request("/rest/v1/rpc/admin_list_users", "POST", "{}")?.optJSONArray("data") ?: JSONArray()
        (0 until rows.length()).map { i ->
            val row = rows.getJSONObject(i)
            CajumaAdminUser(
                row.optString("user_id"), row.optString("email"), row.optString("username"),
                row.optString("display_name"), signedAvatarUrl(row.optString("avatar_url")), row.optString("phone"),
                row.optString("created_at"), row.optString("last_sign_in_at"), row.optBoolean("is_suspended"), row.optBoolean("is_vip")
            )
        }
    }

    suspend fun adminSetUserVip(userId: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        requireSuperAdmin()
        request("/rest/v1/rpc/admin_set_user_vip", "POST",
            JSONObject().put("p_user_id", userId).put("p_is_vip", enabled).toString())
    }

    suspend fun adminToggleUserStatus(userId: String, suspended: Boolean) = withContext(Dispatchers.IO) {
        requireSuperAdmin()
        request("/rest/v1/rpc/admin_toggle_user_status", "POST",
            JSONObject().put("p_user_id", userId).put("p_is_suspended", suspended).toString())
    }

    suspend fun adminSendPasswordReset(userId: String) = withContext(Dispatchers.IO) {
        requireSuperAdmin()
        val result = request("/rest/v1/rpc/admin_send_password_reset", "POST",
            JSONObject().put("p_user_id", userId).toString())
        val email = result?.optString("data").orEmpty().ifBlank { result?.optString("result").orEmpty() }.trim('\"')
        if (email.isBlank() || email == "null") throw IOException("No se pudo obtener el correo del usuario.")
        requestPasswordRecovery(email)
    }

    suspend fun deleteMyAccount() = withContext(Dispatchers.IO) {
        val current = user ?: throw IOException("Inicia sesión de nuevo.")
        request("/rest/v1/rpc/delete_my_account", "POST", "{}", token = current.accessToken)
        user = null
        sessionStore.clear()
    }

    suspend fun adminDeleteUser(userId: String) = withContext(Dispatchers.IO) {
        requireSuperAdmin()
        request("/rest/v1/rpc/admin_delete_user", "POST", JSONObject().put("p_user_id", userId).toString())
    }


    private suspend fun requireSuperAdmin() {
        if (!isSuperAdmin()) throw IOException("Acción reservada al superadministrador verificado por Supabase.")
    }

    suspend fun adminLoadModerationItems(): List<CajumaModerationItem> = withContext(Dispatchers.IO) {
        requireSuperAdmin()
        val items = mutableListOf<CajumaModerationItem>()
        val messages = request("/rest/v1/messages?select=id,body,created_at,sender_id&deleted_at=is.null&order=created_at.desc&limit=25")
            ?.optJSONArray("data") ?: JSONArray()
        for (i in 0 until messages.length()) {
            val row = messages.getJSONObject(i)
            items += CajumaModerationItem(row.optString("id"), "message", row.optString("body").ifBlank { "Mensaje multimedia" },
                "Emisor: ${row.optString("sender_id")}", row.optString("created_at"))
        }
        val stories = request("/rest/v1/cajuma_stories?select=id,body,created_at,user_id&order=created_at.desc&limit=25")
            ?.optJSONArray("data") ?: JSONArray()
        for (i in 0 until stories.length()) {
            val row = stories.getJSONObject(i)
            items += CajumaModerationItem(row.optString("id"), "story", row.optString("body").ifBlank { "Momento multimedia" },
                "Autor: ${row.optString("user_id")}", row.optString("created_at"))
        }
        val groups = request("/rest/v1/conversations?select=id,title,created_at,created_by&is_group=eq.true&order=created_at.desc&limit=25")
            ?.optJSONArray("data") ?: JSONArray()
        for (i in 0 until groups.length()) {
            val row = groups.getJSONObject(i)
            items += CajumaModerationItem(row.optString("id"), "group", row.optString("title").ifBlank { "Grupo sin título" },
                "Creado por: ${row.optString("created_by")}", row.optString("created_at"))
        }
        items.sortedByDescending { it.createdAt }
    }

    suspend fun adminModerateMessage(messageId: String) = withContext(Dispatchers.IO) {
        requireSuperAdmin()
        val id = java.net.URLEncoder.encode(messageId, "UTF-8")
        val removed = "[Mensaje eliminado por moderación]"
        request("/rest/v1/messages?id=eq.$id", "PATCH",
            JSONObject().put("body", removed).put("content", removed).put("deleted_at", java.time.Instant.now().toString()).toString(),
            prefer = "return=minimal")
    }

    suspend fun adminDeleteStory(storyId: String) = withContext(Dispatchers.IO) {
        requireSuperAdmin()
        val id = java.net.URLEncoder.encode(storyId, "UTF-8")
        request("/rest/v1/cajuma_stories?id=eq.$id", "DELETE", prefer = "return=minimal")
    }

    suspend fun adminDeleteGroup(groupId: String) = withContext(Dispatchers.IO) {
        requireSuperAdmin()
        val id = java.net.URLEncoder.encode(groupId, "UTF-8")
        request("/rest/v1/conversations?id=eq.$id&is_group=eq.true", "DELETE", prefer = "return=minimal")
    }

    suspend fun adminListAnnouncements(): List<CajumaGlobalAnnouncement> = withContext(Dispatchers.IO) {
        requireSuperAdmin()
        val rows = request("/rest/v1/cajuma_global_announcements?select=id,title,message,created_at,is_active&order=created_at.desc&limit=50")
            ?.optJSONArray("data") ?: JSONArray()
        (0 until rows.length()).map { i ->
            val row = rows.getJSONObject(i)
            CajumaGlobalAnnouncement(row.optString("id"), row.optString("title"), row.optString("message"),
                row.optString("created_at"), row.optBoolean("is_active"))
        }
    }

    suspend fun adminSendGlobalAnnouncement(title: String, message: String) = withContext(Dispatchers.IO) {
        requireSuperAdmin()
        val current = user ?: throw IOException("Inicia sesión de nuevo.")
        val cleanTitle = title.trim()
        val cleanMessage = message.trim()
        if (cleanTitle.isBlank() || cleanTitle.length > 120) throw IOException("El título debe tener entre 1 y 120 caracteres.")
        if (cleanMessage.isBlank() || cleanMessage.length > 2000) throw IOException("El aviso debe tener entre 1 y 2000 caracteres.")
        request("/rest/v1/cajuma_global_announcements", "POST",
            JSONObject().put("title", cleanTitle).put("message", cleanMessage).put("created_by", current.id).toString(),
            prefer = "return=minimal")
    }

    suspend fun adminSetAnnouncementActive(id: String, active: Boolean) = withContext(Dispatchers.IO) {
        requireSuperAdmin()
        val encoded = java.net.URLEncoder.encode(id, "UTF-8")
        request("/rest/v1/cajuma_global_announcements?id=eq.$encoded", "PATCH",
            JSONObject().put("is_active", active).toString(), prefer = "return=minimal")
    }

    suspend fun loadLatestGlobalAnnouncement(): CajumaGlobalAnnouncement? = withContext(Dispatchers.IO) {
        if (user == null) return@withContext null
        val rows = request("/rest/v1/cajuma_global_announcements?select=id,title,message,created_at,is_active&is_active=eq.true&order=created_at.desc&limit=1")
            ?.optJSONArray("data") ?: JSONArray()
        val row = rows.optJSONObject(0) ?: return@withContext null
        CajumaGlobalAnnouncement(row.optString("id"), row.optString("title"), row.optString("message"),
            row.optString("created_at"), row.optBoolean("is_active"))
    }

    suspend fun adminGetReports(): CajumaAdminOverview = withContext(Dispatchers.IO) {
        requireSuperAdmin()
        val result = request("/rest/v1/rpc/admin_get_reports", "POST", "{}")
            ?: throw IOException("Supabase no devolvió el resumen de administración.")
        val data = result.optJSONObject("data") ?: result
        val rows = data.optJSONArray("reports") ?: JSONArray()
        val reports = (0 until rows.length()).map { i ->
            val row = rows.getJSONObject(i)
            CajumaAdminReport(
                row.optString("id"), row.optString("reporter_name"), row.optString("reported_name"),
                row.optString("reason"), row.optString("status"), row.optString("created_at"),
                row.optString("admin_note")
            )
        }
        CajumaAdminOverview(
            reports, data.optInt("total_users"), data.optInt("active_users"),
            data.optInt("suspended_users"), data.optInt("total_messages"), data.optInt("open_reports")
        )
    }


    suspend fun askCajumaAssistant(
        message: String,
        history: List<CajumaAssistantMessage> = emptyList(),
        localContext: String? = null
    ): String = withContext(Dispatchers.IO) {
        val current = user ?: throw IOException("Inicia sesión para utilizar CAJUMA IA.")
        val cleanMessage = message.trim().take(4000)
        if (cleanMessage.isBlank()) throw IOException("Escribe una pregunta.")
        val turns = JSONArray()
        history.takeLast(10).forEach { turn ->
            val content = turn.text.trim().take(4000)
            if (content.isNotBlank()) {
                turns.put(JSONObject()
                    .put("role", if (turn.fromUser) "user" else "assistant")
                    .put("content", content))
            }
        }
        val payload = JSONObject()
            .put("message", cleanMessage)
            .put("history", turns)
        localContext?.trim()?.takeIf { it.isNotBlank() }?.let {
            payload.put("context", it.take(10000))
        }
        val result = request(
            "/functions/v1/cajuma-assistant",
            "POST",
            payload.toString(),
            token = current.accessToken
        )
        result?.optString("reply")?.takeIf { it.isNotBlank() }
            ?: throw IOException(result?.optString("error")?.ifBlank { null } ?: "CAJUMA IA no ha podido responder.")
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

    suspend fun recordLegalConsent(
        acceptedAt: String,
        termsVersion: String,
        privacyVersion: String,
        ageConfirmed: Boolean
    ) = withContext(Dispatchers.IO) {
        val current = user ?: throw IOException("Inicia sesión para sincronizar la aceptación legal.")
        if (!ageConfirmed) throw IOException("No se puede registrar el consentimiento sin confirmar la edad mínima.")
        val payload = JSONObject()
            .put("user_id", current.id)
            .put("terms_version", termsVersion)
            .put("privacy_version", privacyVersion)
            .put("age_confirmed", true)
            .put("accepted_at", acceptedAt)
            .put("app_version", BuildConfig.VERSION_NAME)
        request(
            "/rest/v1/cajuma_legal_consents",
            "POST",
            payload.toString(),
            token = current.accessToken,
            prefer = "resolution=merge-duplicates,return=minimal"
        )
    }


}
