package com.proyecto.mensajeria

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Persists the Supabase session encrypted with an Android Keystore AES-GCM key.
 * The access and refresh tokens are never written as plaintext.
 */
class CajumaSessionStore(context: Context) {
    private val prefs = context.getSharedPreferences("cajuma_secure_session", Context.MODE_PRIVATE)
    private val alias = "cajuma_session_aes_key"
    private val rememberKey = "remember_session"

    fun setRememberSession(enabled: Boolean) {
        prefs.edit().putBoolean(rememberKey, enabled).apply()
        if (!enabled) prefs.edit().remove("saved_login_email").apply()
        if (!enabled) clear()
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    fun saveLoginEmail(email: String) {
        if (prefs.getBoolean(rememberKey, true)) prefs.edit().putString("saved_login_email", email.trim()).apply()
    }

    fun readLoginEmail(): String = prefs.getString("saved_login_email", "").orEmpty()

    fun save(user: CajumaUser) {
        if (!prefs.getBoolean(rememberKey, true)) { clear(); return }
        val plain = JSONObject()
            .put("id", user.id)
            .put("email", user.email)
            .put("access", user.accessToken)
            .put("refresh", user.refreshToken)
            .toString()
            .toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(plain)
        val packed = cipher.iv + encrypted
        prefs.edit().putString("session", Base64.encodeToString(packed, Base64.NO_WRAP)).apply()
    }

    fun read(): CajumaUser? {
        val packed = prefs.getString("session", null) ?: return null
        return try {
            val bytes = Base64.decode(packed, Base64.NO_WRAP)
            if (bytes.size <= 12) return null
            val iv = bytes.copyOfRange(0, 12)
            val encrypted = bytes.copyOfRange(12, bytes.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
            val json = JSONObject(String(cipher.doFinal(encrypted), Charsets.UTF_8))
            CajumaUser(
                json.optString("id"),
                json.optString("email"),
                json.optString("access"),
                json.optString("refresh")
            ).takeIf { it.refreshToken.isNotBlank() || it.accessToken.isNotBlank() }
        } catch (_: Exception) {
            clear()
            null
        }
    }

    fun clear() {
        prefs.edit().remove("session").apply()
    }
}
