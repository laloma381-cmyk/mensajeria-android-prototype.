package com.proyecto.mensajeria

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.graphics.Color as AndroidColor
import java.io.FileOutputStream
import android.os.Bundle
import android.util.Log
import android.content.ClipData
import android.content.ClipboardManager
import android.app.Activity
import android.Manifest
import android.media.MediaRecorder
import android.media.MediaPlayer
import android.provider.ContactsContract
import android.content.pm.PackageManager
import java.io.File
import androidx.core.content.FileProvider
import java.net.URL
import org.jitsi.meet.sdk.JitsiMeetActivity
import org.jitsi.meet.sdk.JitsiMeetConferenceOptions
import org.jitsi.meet.sdk.JitsiMeetUserInfo
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.text.style.TextOverflow
import kotlin.math.abs
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.filled.Mic
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.ChatBubble
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.window.Dialog
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween



@Suppress("DEPRECATION")
private class CajumaVoiceRecorder(private val context: android.content.Context) {
    private val output = java.io.File(context.cacheDir, "cajuma_voice_${System.currentTimeMillis()}.m4a")
    private var recorder: MediaRecorder? = null
    fun start() {
        val mediaRecorder = if (android.os.Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else {
            MediaRecorder()
        }
        recorder = mediaRecorder
        mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC)
        mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        mediaRecorder.setAudioEncodingBitRate(96000)
        mediaRecorder.setAudioSamplingRate(44100)
        mediaRecorder.setOutputFile(output.absolutePath)
        mediaRecorder.prepare()
        mediaRecorder.start()
    }
    fun stop(): Uri? {
        val active = recorder ?: return null
        return try {
            active.stop()
            Uri.fromFile(output).takeIf { output.exists() && output.length() > 0L }
        } catch (_: Exception) { null }
        finally { runCatching { active.reset() }; active.release(); recorder = null }
    }
}

private fun cajumaLocalMessageTime(value: String): String {
    return runCatching {
        java.time.OffsetDateTime.parse(value)
            .atZoneSameInstant(java.time.ZoneId.systemDefault())
            .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
    }.getOrElse { value.substringAfter("T", "").take(5) }
}

private data class CajumaDeviceContact(val contactId: String, val name: String, val phones: List<String>, val emails: List<String>)
private data class CajumaMatchedDeviceContact(val contact: CajumaDeviceContact, val profile: CajumaProfile, val matchedIdentifier: String)
private data class MutableCajumaDeviceContact(var name: String = "Contacto", val phones: MutableSet<String> = linkedSetOf(), val emails: MutableSet<String> = linkedSetOf())

private fun isCajumaDialablePhone(raw: String): Boolean {
    val value = raw.trim()
    return value.isNotBlank() && !value.startsWith("*") && !value.startsWith("#") &&
        value.count { it.isDigit() } >= 6
}

private fun loadCajumaPhoneContacts(context: android.content.Context): List<CajumaDeviceContact> {
    val results = linkedMapOf<String, MutableCajumaDeviceContact>()
    runCatching {
        val phoneProjection = arrayOf(ContactsContract.CommonDataKinds.Phone.CONTACT_ID, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER)
        context.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, phoneProjection, null, null,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC")?.use { cursor ->
            val idIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
            val nameIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val valueIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (cursor.moveToNext()) {
                val id = cursor.getString(idIndex).orEmpty()
                val value = cursor.getString(valueIndex).orEmpty().trim()
                if (id.isBlank() || value.isBlank()) continue
                val entry = results.getOrPut(id) { MutableCajumaDeviceContact() }
                entry.name = cursor.getString(nameIndex).orEmpty().ifBlank { entry.name }
                entry.phones.add(value)
            }
        }
        val emailProjection = arrayOf(ContactsContract.CommonDataKinds.Email.CONTACT_ID, ContactsContract.CommonDataKinds.Email.DISPLAY_NAME, ContactsContract.CommonDataKinds.Email.ADDRESS)
        context.contentResolver.query(ContactsContract.CommonDataKinds.Email.CONTENT_URI, emailProjection, null, null,
            ContactsContract.CommonDataKinds.Email.DISPLAY_NAME + " ASC")?.use { cursor ->
            val idIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Email.CONTACT_ID)
            val nameIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Email.DISPLAY_NAME)
            val valueIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Email.ADDRESS)
            while (cursor.moveToNext()) {
                val id = cursor.getString(idIndex).orEmpty()
                val value = cursor.getString(valueIndex).orEmpty().trim()
                if (id.isBlank() || value.isBlank()) continue
                val entry = results.getOrPut(id) { MutableCajumaDeviceContact() }
                entry.name = cursor.getString(nameIndex).orEmpty().ifBlank { entry.name }
                entry.emails.add(value)
            }
        }
    }
    return results.map { (id, value) ->
        CajumaDeviceContact(id, value.name.ifBlank { "Contacto" }, value.phones.toList(), value.emails.toList())
    }.filter { it.phones.isNotEmpty() || it.emails.isNotEmpty() }
}

private val Bg = Color(0xFFFDFBF7)
private val Panel = Color(0xFFFFFFFF)
private val CardBg = Color(0xFFEAF1F2)
private val Mint = Color(0xFF145E6E)
private val Muted = Color(0xFF718187)
private val Txt = Color(0xFF172B32)

private fun cajumaAvatarColor(seed: String): Color {
    val palette = listOf(
        Color(0xFF145E6E), Color(0xFF6A4C93), Color(0xFFB45F75),
        Color(0xFF3D8068), Color(0xFFB06A35), Color(0xFF426A9B)
    )
    return palette[(seed.hashCode().ushr(1) % palette.size)]
}

private fun friendlyCajumaError(error: Throwable): String {
    val message = error.message.orEmpty().lowercase()
    return when {
        message.contains("nosuchkey") || message.contains("object not found") -> ""
        message.contains("network") || message.contains("connect") || message.contains("timeout") ->
            "No se ha podido conectar. Comprueba tu conexión a Internet. " + (error.message ?: "")
        message.contains("jwt") || message.contains("token") || message.contains("auth") || message.contains("credential") ->
            "Error de sesión: " + (error.message ?: "Inicia sesión de nuevo.")
        message.contains("row-level security") || message.contains("permission") || message.contains("policy") ->
            "Permisos de Supabase: " + (error.message ?: "acceso denegado")
        else -> error.message?.takeIf { it.isNotBlank() } ?: "No se ha podido completar la operación."
    }
}

private fun launchCajumaCall(context: Activity, roomId: String, displayName: String, audioOnly: Boolean) {
    val room = "cajuma-" + roomId.replace("-", "")
    val userInfo = JitsiMeetUserInfo().apply { setDisplayName(displayName.ifBlank { "Usuario CAJUMA" }) }
    val options = JitsiMeetConferenceOptions.Builder()
        .setServerURL(URL("https://meet.jit.si"))
        .setRoom(room)
        .setUserInfo(userInfo)
        .setAudioOnly(audioOnly)
        .setAudioMuted(false)
        .setVideoMuted(audioOnly)
        .setFeatureFlag("welcomepage.enabled", false)
        .setFeatureFlag("prejoinpage.enabled", false)
        .setConfigOverride("requireDisplayName", false)
        .build()
    JitsiMeetActivity.launch(context, options)
}

class MainActivity : ComponentActivity() {
    private var authCallback by mutableStateOf<Uri?>(null)
    private var pendingConversationId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val previousCrashHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                getSharedPreferences("cajuma_preferences", MODE_PRIVATE).edit()
                    .putString("last_crash_log", Log.getStackTraceString(throwable))
                    .commit()
            }
            if (previousCrashHandler != null) previousCrashHandler.uncaughtException(thread, throwable)
            else {
                android.os.Process.killProcess(android.os.Process.myPid())
                kotlin.system.exitProcess(10)
            }
        }
        authCallback = intent?.data
        pendingConversationId = intent?.getStringExtra(FamiLinkNotifications.EXTRA_CONVERSATION_ID)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.rgb(244, 247, 250), android.graphics.Color.rgb(244, 247, 250)),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.WHITE, android.graphics.Color.WHITE)
        )
        val savedTheme = getSharedPreferences("cajuma_preferences", MODE_PRIVATE)
            .getString("app_theme", "Modo Claro").orEmpty()
        val useDarkTheme = when (savedTheme) {
            "Modo Oscuro" -> true
            "Modo Claro" -> false
            else -> (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
        }
        setContent {
            val scheme = if (useDarkTheme) darkColorScheme(primary = Color(0xFF72C7D5), secondary = Color(0xFF4F8791))
                else lightColorScheme(primary = Mint, onPrimary = Color.White, background = Bg, surface = Panel, onSurface = Txt, secondary = Color(0xFF4F8791))
            MaterialTheme(colorScheme = scheme) {
                CajumaApp(authCallback, pendingConversationId) { pendingConversationId = null }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        authCallback = intent.data
        pendingConversationId = intent.getStringExtra(FamiLinkNotifications.EXTRA_CONVERSATION_ID)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun CajumaApp(authCallback: Uri?, notificationConversationId: String?, onNotificationConsumed: () -> Unit) {
    val context = LocalContext.current
    val cajumaPrefs = context.getSharedPreferences("cajuma_preferences", 0)
    val chatMessageFontSize = when (cajumaPrefs.getString("chat_font_size", "Mediano")) {
        "Pequeño" -> 13.sp
        "Grande" -> 18.sp
        else -> 14.5.sp
    }
    val isDarkTheme = cajumaPrefs.getString("app_theme", "Modo Claro") == "Modo Oscuro"
    val chatWallpaperColor = if (isDarkTheme) Color(0xFF101D2E) else when (cajumaPrefs.getString("chat_wallpaper", "Claro cálido")) {
        "Claro cálido" -> Color(0xFFEFEAE2)
        "Azul suave" -> Color(0xFFF4F7FA)
        "Verde menta" -> Color(0xFFE6F3EC)
        "Blanco puro" -> Color.White
        else -> Color(0xFFFAF8F5)
    }
    val api = remember { SupabaseApi(context, BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_ANON_KEY) }
    val scope = rememberCoroutineScope()
    var session by remember { mutableStateOf(api.restoreCachedSession()) }
    var currentProfile by remember { mutableStateOf<CajumaProfile?>(null) }
    // Administrative UI is available only after Supabase confirms the super_admin role.
    val ownerAdminAvailable = currentProfile?.isAdmin == true
    var acceptedTerms by remember {
        mutableStateOf(context.getSharedPreferences("cajuma_preferences", 0).getBoolean("terms_accepted_v2", false))
    }
    var termsChecked by remember { mutableStateOf(false) }
    var privacyChecked by remember { mutableStateOf(false) }
    var ageConfirmed by remember { mutableStateOf(false) }
    var legalDialog by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<CajumaConversation?>(null) }
    var chatPresenceLabel by remember { mutableStateOf("Desconectado") }
    var childChatAuthorized by remember { mutableStateOf(false) }
    var openingConversationId by remember { mutableStateOf<String?>(null) }
    var showContactProfile by remember { mutableStateOf(false) }
    var muteContactNotifications by remember { mutableStateOf(false) }
    var contactProfileTab by remember { mutableStateOf(0) }
    var showSettings by remember { mutableStateOf(false) }
    var showAdminPanel by remember { mutableStateOf(false) }
    var showParentVerification by remember { mutableStateOf(false) }
    var parentVerificationPassword by remember { mutableStateOf("") }
    var parentVerificationPurpose by remember { mutableStateOf("adult") }
    var pendingMemoryUri by remember { mutableStateOf<Uri?>(null) }
    var showMemoryDestination by remember { mutableStateOf(false) }
    val conversations = remember { mutableStateListOf<CajumaConversation>() }
    val messages = remember { mutableStateListOf<CajumaMessage>() }
    val sharedImages = remember { mutableStateListOf<CajumaMedia>() }
    val galleryImages = remember { mutableStateListOf<CajumaMedia>() }
    val stories = remember { mutableStateListOf<CajumaStory>() }
    val loginPrefs = remember { context.getSharedPreferences("cajuma_secure_session", 0) }
    var email by remember { mutableStateOf(loginPrefs.getString("saved_login_email", "").orEmpty()) }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var rememberSession by remember { mutableStateOf(context.getSharedPreferences("cajuma_secure_session", 0).getBoolean("remember_session", true)) }
    var recoveryMode by remember { mutableStateOf(false) }
    var newPassword by remember { mutableStateOf("") }
    var confirmNewPassword by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var registrationPhone by remember { mutableStateOf("") }
    var newUsername by remember { mutableStateOf("") }
    var messageDraft by remember { mutableStateOf("") }
    var replyToMessage by remember { mutableStateOf<CajumaMessage?>(null) }
    var reactionMessage by remember { mutableStateOf<CajumaMessage?>(null) }
    val messageReactions = remember { mutableStateMapOf<String, String>() }
    var voiceRecorder by remember { mutableStateOf<CajumaVoiceRecorder?>(null) }
    var pendingChildAudioChatId by remember { mutableStateOf<String?>(null) }
    var recordingConversationId by remember { mutableStateOf<String?>(null) }
    var isRecordingVoice by remember { mutableStateOf(false) }
    var pendingAudioFile by remember { mutableStateOf<File?>(null) }
    var pendingAudioPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var pendingAudioDurationMs by remember { mutableIntStateOf(0) }
    var pendingAudioPositionMs by remember { mutableIntStateOf(0) }
    var isPendingAudioPlaying by remember { mutableStateOf(false) }
    var pendingImageUri by remember { mutableStateOf<Uri?>(null) }
    var pendingImageConversationId by remember { mutableStateOf<String?>(null) }
    var pendingImageAccountId by remember { mutableStateOf<String?>(null) }
    var pendingImageFile by remember { mutableStateOf<File?>(null) }
    var pendingImageCaption by remember { mutableStateOf("") }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    val chatListState = rememberLazyListState()
    var messageToDelete by remember { mutableStateOf<CajumaMessage?>(null) }
    var confirmClearConversation by remember { mutableStateOf(false) }
    var messageToForward by remember { mutableStateOf<CajumaMessage?>(null) }
    var fullImageUrl by remember { mutableStateOf<String?>(null) }
    var registerMode by remember { mutableStateOf(false) }
    var showNewChat by remember { mutableStateOf(false) }
    var matchedPhoneContacts by remember { mutableStateOf<List<CajumaMatchedDeviceContact>>(emptyList()) }
    var unmatchedPhoneContacts by remember { mutableStateOf<List<CajumaDeviceContact>>(emptyList()) }
    var isSyncingContacts by remember { mutableStateOf(false) }
    var showPhoneContacts by remember { mutableStateOf(false) }
    var showContactsPermissionRationale by remember { mutableStateOf(false) }
    val familyMembers = remember { mutableStateListOf<CajumaProfile>() }
    val childAuthorizedMembers = remember { mutableStateListOf<CajumaProfile>() }
    val contactRequests = remember { mutableStateListOf<CajumaContactRequest>() }
    val searchResults = remember { mutableStateListOf<CajumaProfile>() }
    val initialCajumaMode = cajumaPrefs.getString("cajuma_mode", cajumaPrefs.getString("familink_mode", if (api.user != null) "infantil" else "")).orEmpty()
    var homeTab by remember { mutableStateOf(if (initialCajumaMode == "infantil") 5 else 0) }
    var cajumaMode by remember { mutableStateOf(initialCajumaMode) }
    var childRestMode by remember { mutableStateOf(cajumaPrefs.getBoolean("child_rest_mode", false)) }
    var manualRestOverrideActive by remember { mutableStateOf(cajumaPrefs.getBoolean("child_rest_manual_override_active", false)) }
    var manualRestOverrideEnabled by remember { mutableStateOf(cajumaPrefs.getBoolean("child_rest_manual_override_enabled", false)) }
    var childStars by remember { mutableIntStateOf(cajumaPrefs.getInt("cajuma_stars", 0).coerceAtLeast(0)) }
    var likedMemoryIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var memoryLikeCounts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var lastCrashLog by remember {
        mutableStateOf(cajumaPrefs.getString("last_crash_log", "").orEmpty())
    }

    if (lastCrashLog.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Error técnico detectado en CAJUMA") },
            text = {
                Text(
                    lastCrashLog,
                    modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    fontSize = 10.sp,
                    color = Color(0xFF263238)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Error CAJUMA", lastCrashLog))
                    notice = "Error copiado al portapapeles."
                }) { Text("Copiar error") }
            },
            dismissButton = {
                TextButton(onClick = {
                    cajumaPrefs.edit().remove("last_crash_log").apply()
                    lastCrashLog = ""
                }) { Text("Cerrar y limpiar") }
            },
            containerColor = Color.White
        )
    }


    fun runTask(task: suspend () -> Unit) {
        scope.launch {
            busy = true
            notice = ""
            try { task() } catch (e: Exception) { notice = friendlyCajumaError(e) }
            finally { busy = false }
        }
    }

    fun verifyAdultAndSwitchMode(password: String) {
        scope.launch {
            busy = true
            try {
                val accountEmail = session?.email.orEmpty().ifBlank { api.user?.email.orEmpty() }
                val expectedUserId = session?.id ?: api.user?.id
                    ?: throw IllegalStateException("No se ha podido identificar la cuenta adulta.")
                if (accountEmail.isBlank()) throw IllegalStateException("No se ha podido identificar la cuenta adulta.")
                api.signIn(accountEmail, password)
                val verifiedSession = api.user ?: throw IllegalStateException("No se pudo verificar la cuenta adulta.")
                if (verifiedSession.id != expectedUserId) throw IllegalStateException("La verificación no corresponde a la cuenta actual.")
                session = verifiedSession
                cajumaMode = "adulto"
                childChatAuthorized = true
                scope.launch {
                    runCatching { api.loadMyProfile() }
                        .onSuccess { if (session?.id == verifiedSession.id) currentProfile = it }
                }
                cajumaPrefs.edit().putString("cajuma_mode", "adulto").apply()
                showSettings = false
                showParentVerification = false
                parentVerificationPassword = ""
                notice = "Contraseña de adulto verificada. Modo Adulto activado."
            } catch (e: Exception) {
                notice = friendlyCajumaError(e)
            } finally { busy = false }
        }
    }

    fun openProtectedSettings() {
        if (cajumaMode == "infantil") {
            parentVerificationPurpose = "settings"
            parentVerificationPassword = ""
            showParentVerification = true
        } else showSettings = true
    }

    fun verifyParentForSettings(passwordValue: String) {
        scope.launch {
            busy = true
            try {
                val accountEmail = session?.email.orEmpty().ifBlank { api.user?.email.orEmpty() }
                val expectedUserId = session?.id ?: api.user?.id
                    ?: throw IllegalStateException("No se ha podido identificar la cuenta adulta.")
                if (accountEmail.isBlank()) throw IllegalStateException("No se ha podido identificar la cuenta adulta.")
                api.signIn(accountEmail, passwordValue)
                val verifiedSession = api.user ?: throw IllegalStateException("No se pudo verificar la cuenta adulta.")
                if (verifiedSession.id != expectedUserId) throw IllegalStateException("La verificación no corresponde a la cuenta actual.")
                session = verifiedSession
                when (parentVerificationPurpose) {
                    "settings" -> {
                        showSettings = true
                        notice = "Verificación parental correcta. Ajustes desbloqueados."
                    }
                    "child" -> {
                        cajumaMode = "infantil"
                        cajumaPrefs.edit().putString("cajuma_mode", "infantil").apply()
                        showSettings = false
                        notice = "Verificación parental correcta. Modo Infantil activado."
                    }
                    else -> throw IllegalStateException("Destino de verificación no válido.")
                }
                showParentVerification = false
                parentVerificationPassword = ""
                scope.launch {
                    runCatching { api.loadMyProfile() }
                        .onSuccess { if (session?.id == verifiedSession.id) currentProfile = it }
                }
            } catch (e: Exception) {
                notice = "No se han desbloqueado los ajustes: " + friendlyCajumaError(e)
            } finally { busy = false }
        }
    }

    suspend fun refreshPhoneContacts() {
        isSyncingContacts = true
        try {
            val loaded = withContext(Dispatchers.IO) {
                loadCajumaPhoneContacts(context).map { contact ->
                    contact.copy(phones = contact.phones.filter(::isCajumaDialablePhone))
                }.filter { it.phones.isNotEmpty() || it.emails.isNotEmpty() }
            }
            val identifiers = loaded.flatMap { contact ->
                contact.phones.mapNotNull { raw -> runCatching { normalizeCajumaPhone(raw) }.getOrNull() } +
                    contact.emails.map { it.trim().lowercase() }.filter { it.contains("@") }
            }.distinct()
            val matches = api.findUsersByPhoneOrEmail(identifiers)
            val byIdentifier = matches.associateBy { it.matchedIdentifier }
            val matched = mutableListOf<CajumaMatchedDeviceContact>()
            val unmatched = mutableListOf<CajumaDeviceContact>()
            loaded.forEach { contact ->
                val keys = contact.phones.mapNotNull { raw -> runCatching { normalizeCajumaPhone(raw) }.getOrNull() } +
                    contact.emails.map { it.trim().lowercase() }
                val match = keys.firstNotNullOfOrNull { byIdentifier[it] }
                if (match != null) {
                    if (matched.none { it.profile.id == match.profile.id }) matched.add(CajumaMatchedDeviceContact(contact, match.profile, match.matchedIdentifier))
                } else unmatched.add(contact)
            }
            matchedPhoneContacts = matched
            unmatchedPhoneContacts = unmatched
            notice = "Agenda sincronizada: ${matched.size} cuenta(s) en CAJUMA y ${unmatched.size} invitación(es) pendiente(s)."
        } finally { isSyncingContacts = false }
    }

    fun searchCajumaDirectory(query: String) {
        runTask {
            api.sendContactRequestByIdentifier(query)
            searchResults.clear()
            notice = "Si existe una cuenta con ese identificador, la solicitud se ha enviado. No se muestran datos del destinatario hasta que acepte."
        }
    }

    fun preferredAuthorizedAdult(): CajumaProfile? {
        val preferredId = cajumaPrefs.getString("cajuma_primary_family_contact", "").orEmpty()
        return if (preferredId.isBlank()) childAuthorizedMembers.firstOrNull()
        else childAuthorizedMembers.firstOrNull { it.id == preferredId }
    }

    fun inviteCajumaContact(contact: CajumaDeviceContact) {
        val configuredDownloadUrl = context.getString(R.string.cajuma_download_url).trim()
        val downloadLine = if (configuredDownloadUrl.isNotBlank()) "\nDescarga CAJUMA: $configuredDownloadUrl" else ""
        val shareText = "Hola ${contact.name}, te invito a unirte a CAJUMA, la aplicación de comunicación familiar. Podrás encontrarme por mi teléfono, correo o @usuario.$downloadLine"
        val invite = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Invitación a CAJUMA")
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        runCatching { context.startActivity(Intent.createChooser(invite, "Invitar a CAJUMA")) }
            .onFailure { notice = "No se pudo abrir el menú para compartir." }
    }

    val documentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val chatId = selected?.id
        val accountId = session?.id
        if (uri != null && chatId != null && accountId != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            runTask {
                if (session?.id != accountId || selected?.id != chatId) throw SecurityException("La cuenta o conversación cambió. Vuelve a seleccionar el archivo.")
                if (cajumaMode == "infantil" && (!childChatAuthorized || childRestMode || !api.isConversationAllowedForChild(chatId))) {
                    throw SecurityException("No puedes adjuntar archivos en este chat durante el Modo Infantil o el descanso.")
                }
                val uploaded = api.uploadConversationFile(context, chatId, uri)
                messages.add(uploaded)
                notice = "Archivo enviado correctamente."
            }
        }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val originChatId = pendingImageConversationId
        val originAccountId = pendingImageAccountId
        if (uri != null && originChatId != null && selected?.id == originChatId && session?.id == originAccountId) {
            if (cajumaMode == "infantil") {
                // Keep the original URI in a retryable preview until the upload is confirmed.
                pendingImageUri = uri
                pendingCameraFile = null
                pendingImageCaption = "Foto"
            } else {
                pendingImageFile?.let { runCatching { it.delete() } }
                pendingImageFile = null
                pendingImageUri = uri
                pendingImageCaption = ""
            }
        } else if (uri != null) {
            notice = "La foto se ha descartado porque cambió la conversación o la cuenta de origen."
        }
    }
    // Captura real con la cámara del dispositivo mediante FileProvider.
    var cameraPurpose by remember { mutableStateOf("story") }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val uri = pendingCameraUri
        if (saved && uri != null) {
            when (cameraPurpose) {
                "chat" -> {
                    if (selected?.id == pendingImageConversationId && session?.id == pendingImageAccountId && selected != null && cajumaMode == "infantil") {
                        // Use the same retryable preview for camera and gallery photos.
                        pendingImageUri = uri
                        pendingImageCaption = "Foto"
                    } else if (selected?.id == pendingImageConversationId && session?.id == pendingImageAccountId && selected != null) {
                        pendingImageUri = uri
                        pendingImageFile = pendingCameraFile
                        pendingImageCaption = ""
                    } else {
                        pendingCameraFile?.let { runCatching { it.delete() } }
                        pendingCameraFile = null
                        notice = "La foto se ha descartado porque cambió la conversación o la cuenta de origen."
                    }
                }
                else -> {
                    pendingCameraFile?.let { runCatching { it.delete() } }
                    pendingCameraFile = null
                    runTask {
                        api.uploadStoryImage(context, uri)
                        stories.clear(); stories.addAll(api.loadStories())
                        galleryImages.clear(); galleryImages.addAll(api.loadAllConversationImages())
                    }
                }
            }
        } else {
            pendingCameraFile?.let { runCatching { it.delete() } }
            pendingCameraFile = null
            if (!saved) notice = "No se ha guardado ninguna fotografía."
        }
    }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val uri = pendingCameraUri
        if (granted && uri != null) cameraLauncher.launch(uri)
        else if (!granted) notice = "Debes permitir el acceso a la cámara para hacer fotos."
    }
    fun launchCamera(purpose: String) {
        cameraPurpose = purpose
        if (purpose == "chat") {
            pendingImageConversationId = selected?.id
            pendingImageAccountId = session?.id
        }
        runCatching {
            val directory = File(context.cacheDir, "camera").apply { mkdirs() }
            val photo = File.createTempFile("cajuma_", ".jpg", directory)
            pendingCameraFile = photo
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photo)
        }.onSuccess { uri ->
            pendingCameraUri = uri
            cameraPermission.launch(Manifest.permission.CAMERA)
        }.onFailure { notice = "No se pudo preparar la cámara: ${it.message ?: "error"}" }
    }
    // Selector de imágenes guardadas; se mantiene separado de la captura con cámara.
    val memoryPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) runTask { api.uploadStoryImage(context, uri); stories.clear(); stories.addAll(api.loadStories()) }
    }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val audioPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val expectedChildChatId = pendingChildAudioChatId
        pendingChildAudioChatId = null
        if (expectedChildChatId != null &&
            (selected?.id != expectedChildChatId || cajumaMode != "infantil" || childRestMode)) {
            notice = "La grabación se ha cancelado porque ya no estás en el chat familiar."
        } else if (granted) runCatching {
            val recorder = CajumaVoiceRecorder(context)
            recorder.start()
            voiceRecorder = recorder
            recordingConversationId = expectedChildChatId ?: selected?.id
            isRecordingVoice = true
        }.onFailure { notice = "No se pudo iniciar la grabación: ${it.message ?: "error"}" }
        else notice = "Debes permitir el micrófono para grabar notas de voz."
    }
    val contactsPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) runTask { refreshPhoneContacts() }
        else notice = "No se ha concedido acceso a la agenda. CAJUMA seguirá funcionando; puedes permitirlo más tarde desde Ajustes."
    }

    if (showContactsPermissionRationale) {
        AlertDialog(
            onDismissRequest = { showContactsPermissionRationale = false },
            title = { Text("Permitir acceso a tus contactos") },
            text = { Text("CAJUMA leerá los nombres, teléfonos y correos de tu agenda solo cuando solicites sincronizarla. Los identificadores se comparan mediante una función privada del servidor; la agenda completa no se guarda en CAJUMA.") },
            confirmButton = {
                TextButton(onClick = {
                    showContactsPermissionRationale = false
                    contactsPermission.launch(Manifest.permission.READ_CONTACTS)
                }) { Text("Continuar") }
            },
            dismissButton = {
                TextButton(onClick = { showContactsPermissionRationale = false }) { Text("Ahora no") }
            },
            containerColor = Color.White
        )
    }

    LaunchedEffect(showNewChat) {
        if (!showNewChat) showPhoneContacts = false
    }
    LaunchedEffect(session?.id) {
        if (session != null && android.os.Build.VERSION.SDK_INT >= 33 &&
            androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    LaunchedEffect(session?.id, session?.accessToken) {
        val current = session
        if (current != null) {
            val serviceIntent = Intent(context, CajumaRealtimeForegroundService::class.java).apply {
                putExtra(CajumaRealtimeForegroundService.EXTRA_URL, BuildConfig.SUPABASE_URL)
                putExtra(CajumaRealtimeForegroundService.EXTRA_KEY, BuildConfig.SUPABASE_ANON_KEY)
                putExtra(CajumaRealtimeForegroundService.EXTRA_TOKEN, current.accessToken)
            }
            runCatching {
                if (android.os.Build.VERSION.SDK_INT >= 26) context.startForegroundService(serviceIntent)
                else context.startService(serviceIntent)
            }.onFailure { Log.e("CAJUMA_FGS", "No se pudo iniciar el servicio Realtime", it) }
        } else {
            runCatching { context.stopService(Intent(context, CajumaRealtimeForegroundService::class.java)) }
        }
    }
    LaunchedEffect(session?.id) {
        val current = session
        val prefs = context.getSharedPreferences("cajuma_preferences", 0)
        if (current != null && prefs.getBoolean("legal_consent_pending_sync", false)) {
            runCatching {
                api.recordLegalConsent(
                    acceptedAt = prefs.getString("legal_consent_accepted_at", null)
                        ?: java.time.Instant.now().toString(),
                    termsVersion = "1.0",
                    privacyVersion = "1.0",
                    ageConfirmed = prefs.getBoolean("minimum_age_confirmed_v1", false)
                )
                prefs.edit().putBoolean("legal_consent_pending_sync", false).apply()
            }.onFailure { Log.w("CAJUMA_LEGAL", "El consentimiento queda guardado localmente y se sincronizará cuando haya conexión.", it) }
        }
    }
    LaunchedEffect(session?.id) {
        if (session != null) {
            runCatching { api.setPresence("online") }
            try {
                while (session != null) {
                    kotlinx.coroutines.delay(60_000)
                    if (session != null) runCatching { api.setPresence("online") }
                }
            } finally { runCatching { api.setPresence("offline") } }
        }
    }
    LaunchedEffect(selected?.id, session?.id) {
        val chatId = selected?.id
        if (chatId == null || session == null) {
            chatPresenceLabel = "Desconectado"
            return@LaunchedEffect
        }
        while (true) {
            runCatching { api.loadChatPresence(chatId) }
                .onSuccess { label -> if (selected?.id == chatId) chatPresenceLabel = label }
            kotlinx.coroutines.delay(2_000)
        }
    }
    LaunchedEffect(messageDraft, selected?.id, session?.id) {
        val chatId = selected?.id ?: return@LaunchedEffect
        if (session == null) return@LaunchedEffect
        if (messageDraft.isBlank()) {
            runCatching { api.setTyping(chatId, false) }
        } else {
            kotlinx.coroutines.delay(450)
            runCatching { api.setTyping(chatId, true) }
            kotlinx.coroutines.delay(2_200)
            runCatching { api.setTyping(chatId, false) }
        }
    }
    val activeConversationId = selected?.id
    BackHandler(enabled = selected != null || showSettings || showAdminPanel || showNewChat) {
        when {
            showNewChat -> { showNewChat = false; newUsername = "" }
            showAdminPanel -> showAdminPanel = false
            showSettings -> showSettings = false
            selected != null -> {
                selected = null
                messages.clear()
                sharedImages.clear()
                pendingChildAudioChatId = null
                if (voiceRecorder != null) {
                    val discarded = runCatching { voiceRecorder?.stop() }.getOrNull()
                    discarded?.path?.let { runCatching { File(it).delete() } }
                    voiceRecorder = null
                    recordingConversationId = null
                    isRecordingVoice = false
                }
            }
        }
    }
    LaunchedEffect(activeConversationId) {
        muteContactNotifications = activeConversationId?.let { cajumaPrefs.getBoolean("mute_chat_$it", false) } ?: false
    }
    DisposableEffect(session?.id, activeConversationId) {
        val current = session
        if (current != null) {
            val realtime = SupabaseRealtimeListener(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_ANON_KEY, current.accessToken)
            realtime.start { record ->
                scope.launch {
                    withContext(Dispatchers.Main.immediate) {
                        if (record.optString("user_id").isNotBlank()) {
                            val chatId = activeConversationId
                            if (chatId != null) {
                                runCatching { api.loadChatPresence(chatId) }
                                    .onSuccess { label -> if (selected?.id == chatId) chatPresenceLabel = label }
                            }
                            return@withContext
                        }
                        val senderId = record.optString("sender_id")
                        val conversationId = record.optString("conversation_id")
                        val messageId = record.optString("id")
                        val messageType = record.optString("message_type", "text")
                        val urgentSos = messageType == "sos"
                        if (senderId.isNotBlank() && senderId != current.id && conversationId.isNotBlank()) {
                            if (urgentSos && messageId.isNotBlank()) {
                                FamiLinkNotifications.show(context, record.optString("body"), conversationId, messageId, messageType)
                            } else if (conversationId != activeConversationId && messageId.isNotBlank() &&
                                !cajumaPrefs.getBoolean("mute_chat_$conversationId", false)) {
                                FamiLinkNotifications.show(context, record.optString("body"), conversationId, messageId, messageType)
                            }
                            runCatching {
                                if (conversationId == activeConversationId) {
                                    val fresh = api.loadMessages(conversationId)
                                    if (selected?.id == conversationId && session?.id == current.id) {
                                        messages.clear()
                                        messages.addAll(fresh)
                                    }
                                }
                            }.onFailure { Log.e("CAJUMA_REALTIME", "No se pudo actualizar el chat", it) }
                            runCatching {
                                val refreshedConversations = api.loadConversations()
                                if (session?.id == current.id) {
                                    conversations.clear()
                                    conversations.addAll(refreshedConversations)
                                }
                            }.onFailure { Log.e("CAJUMA_REALTIME", "No se pudo actualizar la lista de chats", it) }
                        }
                    }
                }
            }
            onDispose { realtime.stop() }
        } else onDispose { }
    }



    LaunchedEffect(Unit) {
        if (authCallback == null) {
            // A cached encrypted session has already opened the chat UI synchronously.
            // Validate/refresh it here without returning to the login screen during startup.
            runCatching { api.restoreSavedSession() }
                .onSuccess { restored -> if (restored || api.user != null) session = api.user }
                .onFailure { notice = friendlyCajumaError(it) }
        }
    }

    LaunchedEffect(authCallback) {
        val callback = authCallback ?: return@LaunchedEffect
        val raw = listOf(callback.encodedQuery.orEmpty(), callback.encodedFragment.orEmpty()).filter { it.isNotBlank() }.joinToString("&")
        val params = raw.split("&").mapNotNull { part ->
            val pieces = part.split("=", limit = 2)
            if (pieces.size == 2) Uri.decode(pieces[0]) to Uri.decode(pieces[1]) else null
        }.toMap()
        val access = params["access_token"].orEmpty()
        val refresh = params["refresh_token"].orEmpty()
        val callbackType = params["type"].orEmpty()
        val error = params["error_description"] ?: params["error"]
        val code = params["code"].orEmpty()
        if (error != null) {
            notice = "Google no pudo completar el acceso: " + Uri.decode(error).take(180)
        } else if (code.isNotBlank()) {
            busy = true
            runCatching { api.exchangePkceCode(code) }
                .onSuccess {
                    session = api.user
                    notice = "Sesión iniciada correctamente. Bienvenido a CAJUMA."
                }
                .onFailure { notice = "No se pudo completar el acceso con Google: " + (it.message ?: "error de autenticación") }
            busy = false
        } else if (access.isNotBlank()) {
            busy = true
            runCatching { api.restoreSession(access, refresh) }
                .onSuccess {
                    session = api.user
                    if (callbackType == "recovery") {
                        recoveryMode = true
                        notice = "Verifica el enlace y establece tu nueva contraseña."
                    } else notice = "Sesión iniciada correctamente. Bienvenido a CAJUMA."
                }
                .onFailure { notice = friendlyCajumaError(it) }
            busy = false
        } else {
            notice = "La respuesta de Google no contiene un código de acceso. Vuelve a intentarlo."
        }
    }

    LaunchedEffect(showNewChat, session?.id, homeTab, showSettings, cajumaMode) {
        // Carga exclusivamente los familiares aprobados que devuelve Supabase bajo RLS.
        if ((showNewChat || homeTab == 3 || showSettings || cajumaMode == "infantil") && session != null) {
            val accountId = session?.id ?: return@LaunchedEffect
            // Never expose a previous account's family allowlist while a new account is loading.
            familyMembers.clear()
            childAuthorizedMembers.clear()
            contactRequests.clear()
            if (showSettings || cajumaMode == "infantil") {
                runCatching {
                    val approved = api.loadApprovedFamilyMembers()
                    if (session?.id == accountId) {
                        childAuthorizedMembers.clear()
                        childAuthorizedMembers.addAll(approved)
                    }
                }.onFailure {
                    if (session?.id == accountId) {
                        childAuthorizedMembers.clear()
                        notice = "No se pudieron validar los Contactos Autorizados. El Modo Infantil bloqueará los chats hasta recuperar la lista."
                    }
                }
            }
            runCatching {
                val loadedFamily = api.loadFamilyMembers()
                if (session?.id == accountId) {
                    familyMembers.clear()
                    familyMembers.addAll(loadedFamily)
                }
            }.onFailure { if (session?.id == accountId) notice = friendlyCajumaError(it) }
            runCatching {
                val incoming = api.loadIncomingContactRequests()
                if (session?.id == accountId) {
                    contactRequests.clear()
                    contactRequests.addAll(incoming)
                }
            }.onFailure { if (session?.id == accountId) notice = friendlyCajumaError(it) }
        } else {
            childAuthorizedMembers.clear()
        }
    }

    LaunchedEffect(session?.id) {
        val accountId = session?.id
        if (accountId != null) {
            runCatching {
                val fresh = api.loadConversations()
                if (session?.id == accountId) {
                    conversations.clear()
                    conversations.addAll(fresh)
                }
            }.onFailure { if (session?.id == accountId) notice = friendlyCajumaError(it) }
            runCatching { api.loadMyProfile() }
                .onSuccess { if (session?.id == accountId) currentProfile = it }
                .onFailure { if (session?.id == accountId) notice = friendlyCajumaError(it) }
        } else {
            currentProfile = null
            conversations.clear()
        }
    }

    LaunchedEffect(cajumaMode, session?.id) {
        if (session != null && cajumaMode == "infantil") {
            while (true) {
                val start = runCatching { java.time.LocalTime.parse(cajumaPrefs.getString("cajuma_goodnight_start", "20:30")) }
                    .getOrDefault(java.time.LocalTime.of(20, 30))
                val end = runCatching { java.time.LocalTime.parse(cajumaPrefs.getString("cajuma_goodnight_end", "07:00")) }
                    .getOrDefault(java.time.LocalTime.of(7, 0))
                val now = java.time.LocalTime.now()
                val inQuietHours = if (start <= end) now >= start && now < end else now >= start || now < end
                val effectiveRest = if (manualRestOverrideActive) manualRestOverrideEnabled else inQuietHours
                if (childRestMode != effectiveRest) {
                    childRestMode = effectiveRest
                    cajumaPrefs.edit().putBoolean("child_rest_mode", effectiveRest).apply()
                }
                kotlinx.coroutines.delay(60_000L)
            }
        }
    }

    LaunchedEffect(session?.id) {
        if (session != null) {
            runCatching { conversations.clear(); conversations.addAll(api.loadConversations()) }
                .onFailure { notice = friendlyCajumaError(it) }
            // Storage and memories are ancillary: they must not block the chat list.
            runCatching { galleryImages.clear(); galleryImages.addAll(api.loadAllConversationImages()) }
            runCatching { stories.clear(); stories.addAll(api.loadStories()) }
            runCatching {
                val memoryLikes = api.loadMemoryLikeStats()
                likedMemoryIds = memoryLikes.first
                memoryLikeCounts = memoryLikes.second
            }
        }
    }

    LaunchedEffect(notificationConversationId, session?.id, cajumaMode, childRestMode) {
        val requestedId = notificationConversationId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        if (session == null) return@LaunchedEffect
        runCatching {
            if (cajumaMode == "infantil") {
                if (childRestMode) throw SecurityException("Modo descanso activo. Pide a un adulto que desbloquee CAJUMA.")
                if (!api.isConversationAllowedForChild(requestedId)) {
                    throw SecurityException("Este chat no pertenece a tus Contactos Autorizados. Solo puedes hablar con tu familia aprobada.")
                }
            }
            val fresh = api.loadConversations()
            conversations.clear()
            conversations.addAll(fresh)
            val target = fresh.firstOrNull { it.id == requestedId }
            if (target != null) {
                selected = target
                homeTab = 0
            } else notice = "La conversación de esta notificación ya no está disponible."
        }.onFailure { notice = friendlyCajumaError(it) }
        onNotificationConsumed()
    }

    LaunchedEffect(cajumaMode, selected?.id, session?.id, childRestMode) {
        val activeId = selected?.id
        val accountId = session?.id
        if (activeId == null || accountId == null) {
            childChatAuthorized = cajumaMode != "infantil"
            return@LaunchedEffect
        }
        if (cajumaMode == "infantil") {
            childChatAuthorized = false
            val allowed = try {
                !childRestMode && api.isConversationAllowedForChild(activeId)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) { false }
            if (session?.id == accountId && selected?.id == activeId) {
                childChatAuthorized = allowed
                if (!allowed) {
                    selected = null
                    messages.clear()
                    sharedImages.clear()
                    notice = if (childRestMode) "Modo descanso activo. El chat se ha bloqueado."
                        else "Chat bloqueado: solo puedes abrir Contactos Autorizados (Solo familia)."
                }
            }
        } else childChatAuthorized = true
    }

    LaunchedEffect(selected?.id, childRestMode, cajumaMode, recordingConversationId) {
        val recordingChat = recordingConversationId
        if (voiceRecorder != null && (recordingChat == null || selected?.id != recordingChat ||
                (cajumaMode == "infantil" && childRestMode))) {
            val discarded = runCatching { voiceRecorder?.stop() }.getOrNull()
            discarded?.path?.let { runCatching { File(it).delete() } }
            voiceRecorder = null
            recordingConversationId = null
            pendingChildAudioChatId = null
            isRecordingVoice = false
            notice = "La grabación se ha detenido al salir del chat o activar el descanso."
        }
    }

    LaunchedEffect(session?.id, selected?.id) {
        val conversationId = selected?.id
        if (session != null && conversationId != null) {
            while (true) {
                // Renderiza primero las filas PostgreSQL; resuelve adjuntos en segundo plano.
                runCatching {
                    val fresh = api.loadMessages(conversationId)
                    messages.clear()
                    messages.addAll(fresh)
                    val withMedia = api.resolveMessageMedia(fresh)
                    if (withMedia.any { it.imageUrl.isNotBlank() }) {
                        messages.clear()
                        messages.addAll(withMedia)
                    }
                }.onFailure { notice = friendlyCajumaError(it) }
                runCatching {
                    val photos = api.loadConversationImages(conversationId)
                    sharedImages.clear()
                    sharedImages.addAll(photos)
                }
                kotlinx.coroutines.delay(4000)
            }
        } else messages.clear()
    }

    Surface(Modifier.fillMaxSize(), color = Bg) {
        if (!acceptedTerms) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.Start
            ) {
                Text("CAJUMA", color = Mint, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                Spacer(Modifier.height(18.dp))
                Text("Antes de entrar", color = Txt, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                Text("Lee y acepta las condiciones para utilizar CAJUMA. Edad mínima: 14 años.", color = Muted, fontSize = 14.sp)
                Spacer(Modifier.height(18.dp))
                Text("Términos de uso", color = Mint, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                    modifier = Modifier.clickable { legalDialog = "terms" })
                Text("Consulta las condiciones de uso antes de aceptar.", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(12.dp))
                Text("Política de privacidad", color = Mint, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                    modifier = Modifier.clickable { legalDialog = "privacy" })
                Text("Consulta qué datos utiliza la aplicación y cómo se comparten.", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = termsChecked,
                        onCheckedChange = { termsChecked = it },
                        colors = CheckboxDefaults.colors(checkedColor = Mint, checkmarkColor = Bg, uncheckedColor = Muted)
                    )
                    Text("He leído y acepto los términos y condiciones.", color = Txt, fontSize = 13.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = privacyChecked,
                        onCheckedChange = { privacyChecked = it },
                        colors = CheckboxDefaults.colors(checkedColor = Mint, checkmarkColor = Bg, uncheckedColor = Muted)
                    )
                    Text("He leído y acepto la política de privacidad.", color = Txt, fontSize = 13.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = ageConfirmed,
                        onCheckedChange = { ageConfirmed = it },
                        colors = CheckboxDefaults.colors(checkedColor = Mint, checkmarkColor = Bg, uncheckedColor = Muted)
                    )
                    Text("Confirmo que tengo 14 años o más.", color = Txt, fontSize = 13.sp)
                }
                Button(
                    onClick = {
                        context.getSharedPreferences("cajuma_preferences", 0)
                            .edit()
                            .putBoolean("terms_accepted_v2", true)
                            .putBoolean("privacy_accepted_v1", true)
                            .putBoolean("minimum_age_confirmed_v1", true)
                            .putBoolean("legal_consent_pending_sync", true)
                            .putString("legal_consent_accepted_at", java.time.Instant.now().toString())
                            .apply()
                        acceptedTerms = true
                    },
                    enabled = termsChecked && privacyChecked && ageConfirmed,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Bg, disabledContainerColor = CardBg, disabledContentColor = Muted)
                ) { Text("Aceptar y continuar", fontWeight = FontWeight.Bold) }
                Text("No podrás acceder a chats ni a tu cuenta hasta aceptar.", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 10.dp))
            }
        } else if (recoveryMode) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("CAJUMA", color = Mint, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                Spacer(Modifier.height(18.dp))
                Text("Crear contraseña nueva", color = Txt, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text("Introduce y confirma tu nueva contraseña.", color = Muted, fontSize = 13.sp)
                Spacer(Modifier.height(20.dp))
                OutlinedTextField(newPassword, { newPassword = it }, Modifier.fillMaxWidth(), label = { Text("Nueva contraseña") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                OutlinedTextField(confirmNewPassword, { confirmNewPassword = it }, Modifier.fillMaxWidth(), label = { Text("Repite la contraseña") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        runTask {
                            if (newPassword.length < 6) throw IllegalArgumentException("La contraseña debe tener al menos 6 caracteres.")
                            if (newPassword != confirmNewPassword) throw IllegalArgumentException("Las contraseñas no coinciden.")
                            api.updatePassword(newPassword)
                            recoveryMode = false
                            newPassword = ""
                            confirmNewPassword = ""
                            password = ""
                            notice = "Contraseña actualizada. Ya puedes utilizar CAJUMA."
                        }
                    },
                    Modifier.fillMaxWidth().height(50.dp),
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Bg)
                ) { Text(if (busy) "Guardando…" else "Guardar contraseña", fontWeight = FontWeight.Bold) }
                if (notice.isNotBlank()) Text(notice, color = if (notice.contains("actualizada")) Mint else Color(0xFFFF8A80), fontSize = 13.sp)
            }
        } else if (session == null) {
            val loginTeal = Color(0xFF0E5A6D)
            val loginDark = Color(0xFF111827)
            val loginMuted = Color(0xFF4B5563)
            val loginBackground = Brush.verticalGradient(
                colors = listOf(Color(0xFFDDF3F5), Color(0xFFFFFBF5), Color(0xFFFFEDE6))
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(loginBackground)
                    .systemBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Surface(
                    shape = CircleShape,
                    shadowElevation = 8.dp,
                    border = androidx.compose.foundation.BorderStroke(3.dp, Color.White),
                    modifier = Modifier.size(104.dp)
                ) {
                    androidx.compose.foundation.Image(
                        painter = androidx.compose.ui.res.painterResource(id = R.drawable.cajuma_family_icon),
                        contentDescription = "Logo familiar CAJUMA",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text("CAJUMA", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.sp, color = loginTeal)
                Spacer(Modifier.height(4.dp))
                Text("Conectados siempre ❤️", fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold, color = loginDark)
                Spacer(Modifier.height(22.dp))

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.White,
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (registerMode) {
                            OutlinedTextField(
                                value = displayName, onValueChange = { displayName = it },
                                modifier = Modifier.fillMaxWidth(), label = { Text("Nombre visible", color = loginMuted) },
                                singleLine = true, shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = loginDark, unfocusedTextColor = loginDark,
                                    focusedContainerColor = Color(0xFFF9FAFB), unfocusedContainerColor = Color(0xFFF9FAFB),
                                    focusedBorderColor = loginTeal, unfocusedBorderColor = Color(0xFF9CA3AF),
                                    focusedLabelColor = loginTeal, unfocusedLabelColor = loginMuted, cursorColor = loginTeal
                                )
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = username, onValueChange = { username = it.trimStart('@') },
                                modifier = Modifier.fillMaxWidth(), label = { Text("Nombre de usuario único", color = loginMuted) },
                                singleLine = true, shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = loginDark, unfocusedTextColor = loginDark,
                                    focusedContainerColor = Color(0xFFF9FAFB), unfocusedContainerColor = Color(0xFFF9FAFB),
                                    focusedBorderColor = loginTeal, unfocusedBorderColor = Color(0xFF9CA3AF),
                                    focusedLabelColor = loginTeal, unfocusedLabelColor = loginMuted, cursorColor = loginTeal
                                )
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = registrationPhone, onValueChange = { registrationPhone = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Número de teléfono (opcional)", color = loginMuted) },
                                placeholder = { Text("+34 600 123 456", color = loginMuted) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = loginDark, unfocusedTextColor = loginDark,
                                    focusedContainerColor = Color(0xFFF9FAFB), unfocusedContainerColor = Color(0xFFF9FAFB),
                                    focusedBorderColor = loginTeal, unfocusedBorderColor = Color(0xFF9CA3AF),
                                    focusedLabelColor = loginTeal, unfocusedLabelColor = loginMuted, cursorColor = loginTeal
                                )
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                        OutlinedTextField(
                            value = email,
                            onValueChange = { value ->
                                email = value
                                if (rememberSession && !registerMode) loginPrefs.edit().putString("saved_login_email", value.trim()).apply()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Correo electrónico", color = loginMuted) },
                            singleLine = true,
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Email),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = loginDark, unfocusedTextColor = loginDark,
                                focusedContainerColor = Color(0xFFF9FAFB), unfocusedContainerColor = Color(0xFFF9FAFB),
                                focusedBorderColor = loginTeal, unfocusedBorderColor = Color(0xFF9CA3AF),
                                focusedLabelColor = loginTeal, unfocusedLabelColor = loginMuted, cursorColor = loginTeal
                            )
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = password, onValueChange = { password = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Contraseña", color = loginMuted) },
                            singleLine = true,
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Password),
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                        contentDescription = "Mostrar u ocultar contraseña",
                                        tint = loginTeal
                                    )
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = loginDark, unfocusedTextColor = loginDark,
                                focusedContainerColor = Color(0xFFF9FAFB), unfocusedContainerColor = Color(0xFFF9FAFB),
                                focusedBorderColor = loginTeal, unfocusedBorderColor = Color(0xFF9CA3AF),
                                focusedLabelColor = loginTeal, unfocusedLabelColor = loginMuted, cursorColor = loginTeal
                            )
                        )
                        if (!registerMode) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Checkbox(
                                    checked = rememberSession,
                                    onCheckedChange = { enabled ->
                                        rememberSession = enabled
                                        api.setRememberSession(enabled)
                                        if (enabled) loginPrefs.edit().putString("saved_login_email", email.trim()).apply()
                                        else loginPrefs.edit().remove("saved_login_email").apply()
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = loginTeal)
                                )
                                Column(Modifier.padding(start = 4.dp)) {
                                    Text("Guardar inicio de sesión", fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp, color = loginDark)
                                    Text("Entra directo sin escribir tus datos cada vez",
                                        fontSize = 12.sp, color = loginMuted)
                                }
                            }
                        }
                        if (notice.isNotBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Surface(color = if (notice.startsWith("Cuenta creada") || notice.contains("correctamente")) Color(0xFFE6F4EA) else Color(0xFFFEE2E2),
                                shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Text(notice, color = if (notice.startsWith("Cuenta creada") || notice.contains("correctamente")) Color(0xFF166534) else Color(0xFFB91C1C),
                                    fontSize = 13.sp, modifier = Modifier.padding(10.dp))
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = {
                                runTask {
                                    if (email.isBlank() || password.length < 6) throw IllegalArgumentException("Introduce un correo y una contraseña de al menos 6 caracteres.")
                                    if (registerMode) {
                                        if (displayName.isBlank() || username.isBlank()) throw IllegalArgumentException("Completa el nombre y el usuario.")
                                        notice = api.signUp(email, password, displayName, username, registrationPhone)
                                        if (api.user != null) session = api.user
                                    } else {
                                        api.signIn(email, password)
                                        if (rememberSession) loginPrefs.edit().putString("saved_login_email", email.trim()).apply()
                                        session = api.user
                                    }
                                }
                            },
                            enabled = !busy,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = loginTeal),
                            modifier = Modifier.fillMaxWidth().height(52.dp)
                        ) {
                            if (busy) CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                            else Text(if (registerMode) "Crear cuenta" else "Iniciar sesión",
                                fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                        if (!registerMode) {
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(api.googleOAuthUrl()))) }
                                        .onFailure { notice = "No se pudo abrir Google: " + (it.message ?: "error") }
                                },
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                                enabled = !busy, shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White, contentColor = loginDark)
                            ) { Text("G   Continuar con Google", fontWeight = FontWeight.SemiBold) }
                        }
                        TextButton(onClick = { registerMode = !registerMode; notice = "" }) {
                            Text(if (registerMode) "Ya tengo cuenta · Iniciar sesión" else "Crear una cuenta nueva", color = loginTeal)
                        }
                        if (!registerMode) {
                            TextButton(
                                onClick = {
                                    runTask {
                                        if (email.isBlank()) throw IllegalArgumentException("Escribe primero tu correo electrónico.")
                                        api.requestPasswordRecovery(email)
                                        notice = "Te hemos enviado un enlace. Abre el correo en este móvil y pulsa Restablecer contraseña."
                                    }
                                },
                                enabled = !busy
                            ) { Text("¿Has olvidado tu contraseña?", color = loginTeal) }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Las cuentas y los mensajes se gestionan de forma segura.",
                    color = loginMuted, fontSize = 11.sp)
            }
        } else if (cajumaMode.isBlank() && session != null) {
            CAJUMAModeSelector(
                displayName = currentProfile?.displayName ?: session?.email?.substringBefore("@").orEmpty(),
                onSelect = { mode ->
                    if (mode == "infantil") {
                        parentVerificationPurpose = "child"
                        parentVerificationPassword = ""
                        showParentVerification = true
                    } else {
                        cajumaPrefs.edit().putString("cajuma_mode", "adulto").apply()
                        cajumaMode = "adulto"
                    }
                }
            )
        } else if (selected == null && showAdminPanel && ownerAdminAvailable) {
            CajumaOwnerAdminScreen(api = api, onBack = { showAdminPanel = false })
        } else if (selected == null && showSettings) {
            CajumaSettingsScreen(
                api = api, profile = currentProfile, email = session?.email.orEmpty(), familyMembers = childAuthorizedMembers,
                childStars = childStars,
                onChildStarsChanged = { delta ->
                    childStars = (childStars + delta).coerceIn(0, 999)
                    cajumaPrefs.edit().putInt("cajuma_stars", childStars).apply()
                },
                onRequestAdultMode = { password -> notice = ""; verifyAdultAndSwitchMode(password) },
                onRequestChildMode = { password ->
                    parentVerificationPurpose = "child"
                    notice = ""
                    verifyParentForSettings(password)
                },
                parentVerificationMessage = notice,
                parentVerificationBusy = busy,
                parentVerificationSucceeded = notice.startsWith("Verificación parental correcta") || notice.startsWith("Contraseña de adulto verificada"),
                onBack = { showSettings = false },
                onProfileUpdated = { currentProfile = it },
                onSignOut = { runTask { try { api.signOut() } finally { session = null; selected = null; showSettings = false; conversations.clear(); familyMembers.clear() } } },
                onThemeChanged = { (context as? Activity)?.recreate() },
                isAdmin = ownerAdminAvailable,
                onOpenAdmin = { if (ownerAdminAvailable) showAdminPanel = true }
            )
        } else if (cajumaMode == "infantil" && session != null && childRestMode) {
            CajumaKidsHomeScreen(
                profile = currentProfile, stars = childStars, restMode = true, notice = notice,
                onFamilyChat = { notice = "Modo descanso activo." },
                onAudio = { notice = "Modo descanso activo." },
                onPhoto = { notice = "Modo descanso activo." },
                onDrawing = { _, _, _ -> notice = "Modo descanso activo." },
                onHeart = { notice = "Modo descanso activo." },
                onSos = { notice = "Si necesitas ayuda urgente, pide ayuda a un adulto o llama a emergencias." },
                onLove = { notice = "Modo descanso activo." },
                onGoodNight = { },
                onOpenSettings = { openProtectedSettings() },
                onAdultMode = { passwordValue -> verifyAdultAndSwitchMode(passwordValue) }
            )
        } else if (selected == null && cajumaMode == "infantil" && session != null) {
            CajumaKidsHomeScreen(
                profile = currentProfile,
                stars = childStars,
                restMode = childRestMode,
                notice = notice,
                onFamilyChat = {
                    val adult = preferredAuthorizedAdult()
                    if (adult == null) notice = "Aún no hay familiares autorizados. Un adulto debe aprobar primero un contacto familiar."
                    else runTask {
                        val chat = api.createDirectConversation(adult.username)
                        conversations.removeAll { it.id == chat.id }; conversations.add(0, chat)
                        selected = chat; messages.clear(); messages.addAll(api.loadMessages(chat.id))
                    }
                },
                onAudio = {
                    val adult = preferredAuthorizedAdult()
                    if (adult == null) notice = "No hay un familiar autorizado para enviar el audio."
                    else runTask {
                        val chat = api.createDirectConversation(adult.username)
                        conversations.removeAll { it.id == chat.id }; conversations.add(0, chat)
                        selected = chat
                        messages.clear()
                        messages.addAll(api.loadMessages(chat.id))
                        if (selected?.id == chat.id && cajumaMode == "infantil" && !childRestMode) {
                            pendingChildAudioChatId = chat.id
                            audioPermission.launch(Manifest.permission.RECORD_AUDIO)
                        } else notice = "La grabación se ha cancelado porque el chat ya no está abierto."
                    }
                },
                onPhoto = { useCamera ->
                    val adult = preferredAuthorizedAdult()
                    if (adult == null) notice = "No hay un familiar autorizado para enviar la foto."
                    else runTask {
                        val chat = api.createDirectConversation(adult.username)
                        conversations.removeAll { it.id == chat.id }; conversations.add(0, chat)
                        selected = chat; messages.clear(); messages.addAll(api.loadMessages(chat.id))
                        if (useCamera) launchCamera("chat") else {
                             pendingImageConversationId = selected?.id
                             pendingImageAccountId = session?.id
                             imagePicker.launch("image/*")
                         }
                    }
                },
                onDrawing = { strokes, canvasWidth, canvasHeight ->
                    val adult = preferredAuthorizedAdult()
                    if (adult == null) notice = "No hay un familiar autorizado para recibir el dibujo."
                    else runTask {
                        val chat = api.createDirectConversation(adult.username)
                        val sourceWidth = canvasWidth.coerceAtLeast(1)
                        val sourceHeight = canvasHeight.coerceAtLeast(1)
                        val exportWidth = 900
                        val exportHeight = (exportWidth.toFloat() * sourceHeight / sourceWidth).toInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(exportWidth, exportHeight, Bitmap.Config.ARGB_8888)
                        val canvas = AndroidCanvas(bitmap)
                        canvas.drawColor(AndroidColor.WHITE)
                        val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                            style = AndroidPaint.Style.STROKE; strokeWidth = 12f
                            strokeCap = AndroidPaint.Cap.ROUND; strokeJoin = AndroidPaint.Join.ROUND
                        }
                        strokes.forEach { (strokeColor, points) ->
                            if (points.isNotEmpty()) {
                                paint.color = strokeColor
                                val path = AndroidPath().apply {
                                    moveTo(points.first().x * exportWidth / sourceWidth, points.first().y * exportHeight / sourceHeight)
                                }
                                points.drop(1).forEach {
                                    path.lineTo(it.x * exportWidth / sourceWidth, it.y * exportHeight / sourceHeight)
                                }
                                canvas.drawPath(path, paint)
                            }
                        }
                        val file = File(context.cacheDir, "cajuma_drawing_${System.currentTimeMillis()}.jpg")
                        try {
                            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                            api.uploadConversationImage(context, chat.id, Uri.fromFile(file), "Dibujo")
                        } finally {
                            bitmap.recycle()
                            runCatching { file.delete() }
                        }
                        selected = chat; conversations.removeAll { it.id == chat.id }; conversations.add(0, chat)
                        messages.clear(); messages.addAll(api.loadMessages(chat.id))
                        notice = "Dibujo enviado a tu familiar."
                    }
                },
                onHeart = {
                    val adult = preferredAuthorizedAdult()
                    if (adult == null) notice = "No hay un familiar autorizado para recibir tu corazón."
                    else runTask {
                        val chat = api.createDirectConversation(adult.username)
                        api.sendMessage(chat.id, "❤️ ¡Te quiero mucho!")
                        childStars = (childStars + 1).coerceAtMost(999)
                        cajumaPrefs.edit().putInt("cajuma_stars", childStars).apply()
                        notice = "¡Corazón enviado!"
                    }
                },
                onSos = {
                    val adult = preferredAuthorizedAdult()
                    if (adult == null) notice = "No hay un familiar autorizado para recibir el aviso SOS."
                    else runTask {
                        val chat = api.createDirectConversation(adult.username)
                        api.sendMessage(chat.id, "🚨 Necesito ayuda. ¿Puedes contactar conmigo, por favor?", messageType = "sos")
                         notice = "Aviso prioritario enviado a tu familiar autorizado."
                         conversations.removeAll { it.id == chat.id }
                         conversations.add(0, chat.copy(lastMessage = "🚨 Solicitud de ayuda", lastMessageAt = java.time.Instant.now().toString()))
                         selected = chat
                         runCatching { messages.clear(); messages.addAll(api.loadMessages(chat.id)) }
                         runCatching { val latest = api.loadConversations(); conversations.clear(); conversations.addAll(latest) }
                    }
                },
                onLove = {
                    val adult = preferredAuthorizedAdult()
                    if (adult == null) notice = "No hay un familiar autorizado para recibir tu mensaje."
                    else runTask {
                        val chat = api.createDirectConversation(adult.username)
                        api.sendMessage(chat.id, "❤️ ¡Te quiero mucho!")
                        notice = "Mensaje cariñoso enviado a tu familiar."
                    }
                },
                onGoodNight = {
                    manualRestOverrideActive = true
                    manualRestOverrideEnabled = !childRestMode
                    childRestMode = manualRestOverrideEnabled
                    cajumaPrefs.edit()
                        .putBoolean("child_rest_manual_override_active", true)
                        .putBoolean("child_rest_manual_override_enabled", manualRestOverrideEnabled)
                        .putBoolean("child_rest_mode", childRestMode)
                        .apply()
                },
                onOpenSettings = { openProtectedSettings() },
                onAdultMode = { password -> verifyAdultAndSwitchMode(password) }
            )
        } else if (selected == null && openingConversationId != null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Cargando chat...", color = Color(0xFF718187)) }
        } else if (selected == null) {
            CajumaHomeScreen(
                api = api,
                conversations = conversations,
                galleryImages = galleryImages,
                familyMembers = familyMembers,
                currentProfile = currentProfile,
                isSuperAdmin = ownerAdminAvailable,
                adminMode = showAdminPanel,
                onToggleAdminMode = { if (ownerAdminAvailable) showAdminPanel = !showAdminPanel },
                cajumaMode = cajumaMode,
                isDarkTheme = isDarkTheme,
                likedMemoryIds = likedMemoryIds,
                memoryLikeCounts = memoryLikeCounts,
                onToggleMemoryLike = { type, id ->
                    val key = "$type:$id"
                    val wasLiked = key in likedMemoryIds
                    likedMemoryIds = if (wasLiked) likedMemoryIds - key else likedMemoryIds + key
                    memoryLikeCounts = memoryLikeCounts.toMutableMap().apply {
                        this[key] = ((this[key] ?: 0) + if (wasLiked) -1 else 1).coerceAtLeast(0)
                    }
                    runTask {
                        api.setMemoryLike(type, id, !wasLiked)
                        val freshLikes = api.loadMemoryLikeStats()
                        likedMemoryIds = freshLikes.first
                        memoryLikeCounts = freshLikes.second
                    }
                },
busy = busy,
                notice = notice,
                directoryResults = searchResults,
                matchedDeviceContacts = matchedPhoneContacts,
                unmatchedDeviceContacts = unmatchedPhoneContacts,
                contactsSyncing = isSyncingContacts,
                onSearchDirectory = { searchCajumaDirectory(it) },
                onSendContactRequest = { profile -> runTask {
                    api.sendContactRequestToUser(profile.id)
                    searchResults.removeAll { it.id == profile.id }
                    notice = "Solicitud enviada a @${profile.username}."
                } },
                onSyncDeviceContacts = {
                    if (androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
                        runTask { refreshPhoneContacts() }
                    } else showContactsPermissionRationale = true
                },
                onInviteDeviceContact = { inviteCajumaContact(it) },
                onCopyDeviceContactInvitation = { contact ->
                    val configuredUrl = context.getString(R.string.cajuma_download_url).trim()
                    val suffix = if (configuredUrl.isNotBlank()) "\nDescarga CAJUMA: $configuredUrl" else ""
                    val text = "Hola ${contact.name}, te invito a unirte a CAJUMA, la aplicación de comunicación familiar. Podrás encontrarme por mi teléfono, correo o @usuario.$suffix"
                    val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText("Invitación a CAJUMA", text))
                    notice = "Invitación copiada. Ya puedes pegarla en un mensaje."
                },
                selectedTab = homeTab,
                onTabSelected = { homeTab = it },
                onOpenSettings = { openProtectedSettings() },
                onSwitchMode = {
                    if (cajumaMode == "infantil") {
                        parentVerificationPurpose = "adult"
                        parentVerificationPassword = ""
                        showParentVerification = true
                    } else {
                        parentVerificationPurpose = "child"
                        parentVerificationPassword = ""
                        showParentVerification = true
                    }
                },
                onOpenChat = { conversationId ->
                    openingConversationId = conversationId
                    selected = conversations.find { it.id == conversationId }
                    messages.clear()
                    sharedImages.clear()
                    if (selected == null) {
                        runTask {
                            try {
                                val fresh = api.loadConversations()
                                conversations.clear()
                                conversations.addAll(fresh)
                                selected = conversations.find { it.id == conversationId }
                            } catch (e: Exception) {
                                notice = friendlyCajumaError(e)
                            } finally { openingConversationId = null }
                        }
                    } else {
                        scope.launch {
                            try {
                                try { messages.addAll(api.loadMessages(conversationId)) }
                                catch (e: Exception) { notice = friendlyCajumaError(e) }
                                try { api.markConversationRead(conversationId) } catch (_: Exception) { }
                                try {
                                    sharedImages.clear()
                                    sharedImages.addAll(api.loadConversationImages(conversationId))
                                } catch (_: Exception) { }
                            } finally { openingConversationId = null }
                        }
                    }
                },
                onNewChat = { showNewChat = true },
                onAddMemory = { memoryPicker.launch("image/*") },
                onTakePhoto = { launchCamera("story") },
                stories = stories,
                onCreateTextStory = { body, background -> runTask { api.createTextStory(body, background); stories.clear(); stories.addAll(api.loadStories()) } },
                onReplyStory = { story, body -> runTask {
                    val member = familyMembers.firstOrNull { it.id == story.userId } ?: throw IllegalArgumentException("No se encuentra el familiar para responder.")
                    val chat = api.createDirectConversation(member.username)
                    api.sendMessage(chat.id, body)
                    conversations.removeAll { it.id == chat.id }
                    conversations.add(0, chat.copy(lastMessage = body))
                    selected = chat
                } },
                onDeleteConversation = { chat ->
                    runTask {
                        api.removeConversationForCurrentUser(chat.id)
                        conversations.clear()
                        conversations.addAll(api.loadConversations())
                        galleryImages.clear()
                        galleryImages.addAll(api.loadAllConversationImages())
                        notice = "Conversación eliminada de tu lista."
                    }
                },
                onRefresh = { runTask {
                    conversations.clear()
                    conversations.addAll(api.loadConversations())
                    galleryImages.clear()
                    galleryImages.addAll(api.loadAllConversationImages())
                } },
                onSignOut = { runTask { try { api.signOut() } finally { session = null; selected = null; conversations.clear(); familyMembers.clear() } } },
                onFamilyChat = { member -> runTask { val chat = api.createDirectConversation(member.username); conversations.removeAll { it.id == chat.id }; conversations.add(0, chat); selected = chat } },
                onFamilyCall = { member, audioOnly ->
                    runTask {
                        val activity = context as? Activity ?: throw IllegalStateException("No se pudo abrir la llamada.")
                        val chat = api.createDirectConversation(member.username)
                        val name = currentProfile?.displayName?.takeIf { it.isNotBlank() } ?: session?.email?.substringBefore("@") ?: "Usuario FamiLink"
                        launchCajumaCall(activity, chat.id, name, audioOnly)
                    }
                }
            )
        } else if (cajumaMode == "infantil" && !childChatAuthorized) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
                Text("Verificando contacto familiar…", modifier = Modifier.padding(top = 64.dp), color = Muted)
            }
        } else {
            Column(Modifier.fillMaxSize().background(chatWallpaperColor)) {
                TopAppBar(
                    modifier = Modifier.statusBarsPadding().height(52.dp).padding(horizontal = 8.dp, vertical = 3.dp)
                        .shadow(2.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp)),
                    windowInsets = WindowInsets(0.dp),
                    title = {
                        Row(Modifier.fillMaxWidth().clickable { showContactProfile = true }, verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(36.dp).clip(CircleShape)
                                    .background(cajumaAvatarColor(selected!!.title)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(selected!!.title.trim().take(1).uppercase().ifBlank { "C" },
                                    color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                if (selected!!.avatarUrl.isNotBlank()) {
                                    AsyncImage(model = selected!!.avatarUrl, contentDescription = selected!!.title,
                                        modifier = Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f).padding(end = 4.dp)) {
                                Text(selected!!.title, color = Color(0xFF172B32), fontWeight = FontWeight.Bold,
                                    maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                Text(chatPresenceLabel, color = if (chatPresenceLabel == "En línea" || chatPresenceLabel == "Escribiendo…") Color(0xFF239B68) else Color(0xFF718187), fontSize = 11.sp, maxLines = 1)
                            }
                        }
                    },
                    navigationIcon = { IconButton(onClick = { selected = null }) { Icon(Icons.Default.ArrowBack, "Volver", tint = Color(0xFF172B32)) } },
                    actions = {
                        TextButton(onClick = {
                            if (cajumaMode == "infantil") {
                                parentVerificationPurpose = "adult"
                                parentVerificationPassword = ""
                                showParentVerification = true
                            } else {
                                parentVerificationPurpose = "child"
                                parentVerificationPassword = ""
                                showParentVerification = true
                            }
                        }) {
                            Text(if (cajumaMode == "infantil") "Adulto" else "Infantil", color = Color(0xFF145E6E), fontSize = 11.sp)
                        }
                        IconButton(onClick = {
                            runCatching {
                                val activity = context as? Activity ?: throw IllegalStateException("No se pudo abrir la llamada.")
                                val name = currentProfile?.displayName?.takeIf { it.isNotBlank() } ?: session?.email?.substringBefore("@") ?: "Usuario CAJUMA"
                                launchCajumaCall(activity, selected!!.id, name, true)
                            }.onFailure { notice = "No se pudo iniciar la llamada: ${it.message ?: "error desconocido"}" }
                        }) { Icon(Icons.Default.Call, "Llamada de audio", tint = Color(0xFF145E6E)) }
                        IconButton(onClick = {
                            runCatching {
                                val activity = context as? Activity ?: throw IllegalStateException("No se pudo abrir la videollamada.")
                                val name = currentProfile?.displayName?.takeIf { it.isNotBlank() } ?: session?.email?.substringBefore("@") ?: "Usuario CAJUMA"
                                launchCajumaCall(activity, selected!!.id, name, false)
                            }.onFailure { notice = "No se pudo iniciar la videollamada: ${it.message ?: "error desconocido"}" }
                        }) { Icon(Icons.Default.Videocam, "Videollamada", tint = Color(0xFF145E6E)) }
                        IconButton(onClick = { confirmClearConversation = true }, enabled = !busy && cajumaMode != "infantil") {
                            Icon(Icons.Default.Delete, "Vaciar conversación para todos", tint = Color(0xFFB3261E))
                        }
                        IconButton(onClick = { runTask { messages.clear(); messages.addAll(api.loadMessages(selected!!.id)) } }) {
                            Icon(Icons.Default.Refresh, "Actualizar", tint = Color(0xFF145E6E))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
                )
                if (confirmClearConversation && selected != null) AlertDialog(
                    onDismissRequest = { confirmClearConversation = false },
                    title = { Text("Vaciar conversación para todos") },
                    text = { Text("Se eliminarán permanentemente todos los mensajes de esta conversación para todos sus participantes. Esta acción no se puede deshacer.") },
                    confirmButton = { TextButton(onClick = {
                        val chatId = selected!!.id
                        confirmClearConversation = false
                        runTask {
                            val removed = api.clearConversationForEveryone(chatId)
                            messages.clear()
                            notice = "Conversación vaciada para todos. Mensajes eliminados: " + removed
                        }
                    }) { Text("Vaciar para todos", color = Color(0xFFB3261E)) } },
                    dismissButton = { TextButton(onClick = { confirmClearConversation = false }) { Text("Cancelar") } }
                )
                LaunchedEffect(selected?.id, messages.size) {
                    if (messages.isNotEmpty()) {
                        try { chatListState.scrollToItem(messages.lastIndex) } catch (_: Exception) { }
                    }
                }
                LaunchedEffect(selected?.id) {
                    selected?.id?.let { id ->
                        runCatching { api.markConversationRead(id) }
                        runCatching { messages.clear(); messages.addAll(api.loadMessages(id)) }
                        runCatching {
                            val latest = api.loadConversations()
                            if (selected?.id == id) { conversations.clear(); conversations.addAll(latest) }
                        }
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth().background(Color(0xFFF3EFEA))) {
                    LazyColumn(state = chatListState, modifier = Modifier.fillMaxSize().background(Color(0xFFF3EFEA)).padding(horizontal = 12.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                    itemsIndexed(messages, key = { index, msg -> "${msg.id}_$index" }) { _, msg ->
                        val mine = msg.senderId == session!!.id
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).animateContentSize(),
                            horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                            Surface(
                                modifier = Modifier.wrapContentWidth().widthIn(min = 72.dp, max = 275.dp)
                                    .animateContentSize().pointerInput(msg.id) {
                                        var horizontalDrag = 0f
                                        detectHorizontalDragGestures(
                                            onHorizontalDrag = { change, dragAmount -> horizontalDrag += dragAmount; change.consume() },
                                            onDragEnd = { if (abs(horizontalDrag) > 48f) replyToMessage = msg; horizontalDrag = 0f },
                                            onDragCancel = { horizontalDrag = 0f }
                                        )
                                    }.combinedClickable(
                                        onClick = { replyToMessage = msg },
                                        onLongClick = { reactionMessage = msg }
                                    ),
                                shape = if (mine) RoundedCornerShape(16.dp, 4.dp, 16.dp, 16.dp)
                                    else RoundedCornerShape(4.dp, 16.dp, 16.dp, 16.dp),
                                color = if (mine) Color(0xFFD9FDD3) else Color(0xFFFFFFFF),
                                shadowElevation = 0.5.dp
                            ) {
                                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    if (!mine && selected?.isGroup == true) {
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Text(msg.senderName.ifBlank { selected?.title.orEmpty() },
                                                color = Color(0xFF145E6E), fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold, maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f).padding(bottom = 3.dp))
                                        }
                                    }
                                    if (msg.messageType == "file") {
                                        TextButton(onClick = {
                                            if (msg.imageUrl.isBlank()) notice = "El enlace del archivo ha caducado. Actualiza el chat."
                                            else runCatching {
                                                context.startActivity(Intent.createChooser(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(msg.imageUrl)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                                                    "Abrir o descargar archivo"
                                                ))
                                            }.onFailure { notice = "No hay ninguna aplicación compatible para abrir este archivo." }
                                        }) { Text("⬇ Descargar: " + msg.body, color = Color(0xFF145E6E)) }
                                    }
                                    if (msg.messageType == "audio") {
                                        TextButton(onClick = {
                                            if (msg.imageUrl.isNotBlank()) runCatching {
                                                MediaPlayer().apply {
                                                    setDataSource(msg.imageUrl)
                                                    setOnPreparedListener { player -> player.start() }
                                                    setOnCompletionListener { player -> player.release() }
                                                    prepareAsync()
                                                }
                                            }.onFailure { notice = "No se pudo reproducir la nota de voz." }
                                        }) { Text("▶ Escuchar nota de voz", color = Color(0xFF145E6E)) }
                                    }
                                    if (msg.imageUrl.isNotBlank() && msg.messageType != "audio") {
                                        AsyncImage(model = msg.imageUrl, contentDescription = "Fotografía del chat",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 150.dp, max = 300.dp)
                                                .clip(RoundedCornerShape(12.dp)).clickable { fullImageUrl = msg.imageUrl })
                                    }
                                    if (!msg.replyToId.isNullOrBlank()) {
                                        val quotedBody = messages.firstOrNull { it.id == msg.replyToId }?.body.orEmpty()
                                        Column(
                                            Modifier.fillMaxWidth().background(Color(0xFFEAF1F2), RoundedCornerShape(8.dp))
                                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                        ) {
                                            Text("Mensaje citado", color = Color(0xFF145E6E), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            Text(quotedBody.ifBlank { "Mensaje original no disponible" }, color = Color(0xFF475569),
                                                fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    if (msg.body.isNotBlank()) Text(msg.body, color = Color(0xFF111B21), fontSize = chatMessageFontSize)
                                    Row(Modifier.align(Alignment.End).padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(cajumaLocalMessageTime(msg.createdAt), color = Color(0xFF64748B), fontSize = 10.sp)
                                        if (mine) Text(if (msg.isRead) "  ✓✓" else "  ✓",
                                            color = if (msg.isRead) Color(0xFF1687C9) else Color(0xFF64748B),
                                            fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    messageReactions[msg.id]?.let {
                                        Text(it, fontSize = 17.sp, modifier = Modifier.align(Alignment.End).padding(top = 2.dp))
                                    }
                                    DropdownMenu(expanded = reactionMessage?.id == msg.id, onDismissRequest = { reactionMessage = null }) {
                                        listOf("❤️", "👍", "😂", "😮", "🙏").forEach { emoji ->
                                            DropdownMenuItem(text = { Text(emoji, fontSize = 20.sp) },
                                                onClick = { messageReactions[msg.id] = emoji; reactionMessage = null })
                                        }
                                        DropdownMenuItem(text = { Text("Responder") }, onClick = {
                                            replyToMessage = msg
                                            reactionMessage = null
                                        })
                                        DropdownMenuItem(text = { Text("Copiar mensaje") }, onClick = {
                                            val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
                                            clipboard?.setPrimaryClip(ClipData.newPlainText("Mensaje CAJUMA", msg.body))
                                            notice = "Mensaje copiado."
                                            reactionMessage = null
                                        })
                                        DropdownMenuItem(text = { Text("Reenviar") }, onClick = {
                                            messageToForward = msg
                                            reactionMessage = null
                                        })
                                        if (mine) DropdownMenuItem(text = { Text("Eliminar mensaje") }, onClick = {
                                            messageToDelete = msg
                                            reactionMessage = null
                                        })
                                    }
                                }
                            }
                        }
                    }
                }
                }
                if (cajumaMode == "infantil") {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth().background(Color(0xFFEAF9FF)).padding(horizontal = 8.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp)
                    ) {
                        items(listOf("Hablar con Papá", "Estoy bien ❤️", "Buenas noches 🌙")) { quickText ->
                            Button(onClick = {
                                runTask {
                                    val sent = api.sendMessage(selected!!.id, quickText)
                                    messages.add(sent)
                                    conversations.replaceAll { chat -> if (chat.id == selected!!.id) chat.copy(lastMessage = quickText, lastMessageAt = sent.createdAt, unreadCount = 0) else chat }
                                }
                            }, enabled = !busy, shape = RoundedCornerShape(20.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF7A9D0), contentColor = Color(0xFF493047))
                            ) { Text(quickText, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                    LazyRow(modifier = Modifier.fillMaxWidth().background(Color(0xFFFFE28A)).padding(vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
                        items(listOf("🥰", "😂", "🌈", "🦄", "🐻", "💖", "⭐", "🎉")) { sticker ->
                            Text(sticker, fontSize = 34.sp, modifier = Modifier.clickable(enabled = !busy) {
                                runTask {
                                    val sent = api.sendMessage(selected!!.id, sticker)
                                    messages.add(sent)
                                    conversations.replaceAll { chat -> if (chat.id == selected!!.id) chat.copy(lastMessage = sticker, lastMessageAt = sent.createdAt, unreadCount = 0) else chat }
                                }
                            }.padding(2.dp))
                        }
                    }
                }
                if (replyToMessage != null) Row(Modifier.fillMaxWidth().background(Color(0xFFE4EFF0)).padding(horizontal = 14.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Respondiendo: ${replyToMessage!!.body.take(70)}", modifier = Modifier.weight(1f), color = Color(0xFF145E6E), fontSize = 12.sp)
                    TextButton(onClick = { replyToMessage = null }) { Text("Cancelar") }
                }
                if (pendingAudioFile != null) {
                    Row(
                        Modifier.fillMaxWidth().navigationBarsPadding().background(Color(0xFFE8F1F0))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(onClick = {
                            pendingAudioPlayer?.let { runCatching { it.stop() }; runCatching { it.release() } }
                            pendingAudioPlayer = null
                            isPendingAudioPlaying = false
                            pendingAudioFile?.let { runCatching { it.delete() } }
                            pendingAudioFile = null
                            pendingAudioDurationMs = 0
                            pendingAudioPositionMs = 0
                        }, enabled = !busy) {
                            Icon(Icons.Default.Delete, "Borrar audio", tint = Color(0xFFB3261E))
                        }
                        IconButton(onClick = {
                            val file = pendingAudioFile ?: return@IconButton
                            if (isPendingAudioPlaying) {
                                pendingAudioPlayer?.let { player -> runCatching { player.pause(); pendingAudioPositionMs = player.currentPosition } }
                                isPendingAudioPlaying = false
                            } else {
                                val existing = pendingAudioPlayer
                                if (existing != null) {
                                    runCatching {
                                        if (pendingAudioPositionMs >= pendingAudioDurationMs && pendingAudioDurationMs > 0) {
                                            existing.seekTo(0); pendingAudioPositionMs = 0
                                        }
                                        existing.start()
                                        isPendingAudioPlaying = true
                                    }.onFailure { notice = "No se pudo reproducir la nota de voz." }
                                } else runCatching {
                                    MediaPlayer().apply {
                                        setDataSource(context, Uri.fromFile(file))
                                        setOnPreparedListener { player ->
                                            pendingAudioDurationMs = player.duration.coerceAtLeast(0)
                                            pendingAudioPlayer = player
                                            player.start()
                                            isPendingAudioPlaying = true
                                        }
                                        setOnCompletionListener { player ->
                                            pendingAudioPositionMs = 0
                                            isPendingAudioPlaying = false
                                            runCatching { player.seekTo(0) }
                                        }
                                        prepareAsync()
                                    }.also { pendingAudioPlayer = it }
                                }.onFailure { notice = "No se pudo reproducir la nota de voz." }
                            }
                        }, enabled = !busy) {
                            Text(if (isPendingAudioPlaying) "Ⅱ" else "▶", color = Color(0xFF145E6E), fontSize = 20.sp)
                        }
                        Column(Modifier.weight(1f)) {
                            LinearProgressIndicator(
                                progress = {
                                    if (pendingAudioDurationMs > 0) pendingAudioPositionMs.toFloat() / pendingAudioDurationMs else 0f
                                },
                                modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                                color = Color(0xFF145E6E), trackColor = Color(0xFFCAD8D7)
                            )
                            Text(
                                "${pendingAudioPositionMs / 1000 / 60}:${(pendingAudioPositionMs / 1000 % 60).toString().padStart(2, '0')} / ${pendingAudioDurationMs / 1000 / 60}:${(pendingAudioDurationMs / 1000 % 60).toString().padStart(2, '0')}",
                                color = Color(0xFF475569), fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        IconButton(onClick = {
                            val file = pendingAudioFile ?: return@IconButton
                            val chatId = selected?.id ?: return@IconButton
                            runTask {
                                val sent = api.sendVoiceNote(context, chatId, Uri.fromFile(file))
                                messages.add(sent)
                                conversations.replaceAll { chat -> if (chat.id == chatId) chat.copy(lastMessage = "Nota de voz", lastMessageAt = sent.createdAt, unreadCount = 0) else chat }
                                pendingAudioPlayer?.let { runCatching { it.stop() }; runCatching { it.release() } }
                                pendingAudioPlayer = null
                                isPendingAudioPlaying = false
                                runCatching { file.delete() }
                                pendingAudioFile = null
                                pendingAudioDurationMs = 0
                                pendingAudioPositionMs = 0
                            }
                        }, enabled = !busy) {
                            Box(Modifier.size(42.dp).background(Color(0xFF16865A), CircleShape), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Send, "Enviar nota de voz", tint = Color.White)
                            }
                        }
                    }
                } else {
                    Row(Modifier.fillMaxWidth().imePadding().heightIn(min = 46.dp).wrapContentHeight().navigationBarsPadding().background(Color(0xFFF3EFEA)).padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f).clip(CircleShape).background(Color.White).padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = {
                                pendingImageConversationId = selected?.id
                                pendingImageAccountId = session?.id
                                imagePicker.launch("image/*")
                            }, enabled = !busy && !isRecordingVoice) { Icon(Icons.Outlined.PhotoLibrary, "Elegir de la galería", tint = Color(0xFF145E6E)) }
                            IconButton(onClick = { launchCamera("chat") }, enabled = !busy && !isRecordingVoice) { Icon(Icons.Outlined.PhotoCamera, "Hacer foto", tint = Color(0xFF145E6E)) }
                            IconButton(onClick = { documentPicker.launch(arrayOf("*/*")) }, enabled = !busy && !isRecordingVoice) {
                                Icon(Icons.Default.AttachFile, "Adjuntar documento o archivo", tint = Color(0xFF145E6E))
                            }
                            IconButton(onClick = {
                                if (isRecordingVoice) {
                                    val uri = runCatching { voiceRecorder?.stop() }.getOrNull()
                                    voiceRecorder = null
                                    isRecordingVoice = false
                                    if (uri != null) {
                                        pendingAudioFile?.let { runCatching { it.delete() } }
                                        pendingAudioFile = uri.path?.let(::File)
                                        pendingAudioPositionMs = 0
                                        pendingAudioDurationMs = 0
                                        isPendingAudioPlaying = false
                                        pendingAudioPlayer?.let { runCatching { it.release() } }
                                        pendingAudioPlayer = null
                                        if (pendingAudioFile == null || pendingAudioFile?.exists() != true) {
                                            pendingAudioFile = null
                                            notice = "No se pudo guardar la grabación."
                                        }
                                    } else notice = "No se pudo guardar la grabación."
                                } else {
                                    if (androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                        audioPermission.launch(Manifest.permission.RECORD_AUDIO)
                                    } else audioPermission.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }, enabled = !busy) { Text(if (isRecordingVoice) "■" else "🎙", color = if (isRecordingVoice) Color.Red else Color(0xFF145E6E)) }
                            OutlinedTextField(
                                value = messageDraft, onValueChange = { messageDraft = it }, modifier = Modifier.weight(1f).heightIn(min = 46.dp).wrapContentHeight(),
                                placeholder = { Text("Escribe un mensaje…", color = Color(0xFF879397)) }, singleLine = true, shape = CircleShape,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
                                    focusedTextColor = Color(0xFF0F172A), unfocusedTextColor = Color(0xFF0F172A),
                                    focusedPlaceholderColor = Color(0xFF64748B), unfocusedPlaceholderColor = Color(0xFF64748B),
                                    focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent
                                )
                            )
                        }
                        Spacer(Modifier.width(7.dp))
                        IconButton(enabled = messageDraft.isNotBlank() && !busy, onClick = {
                            val text = messageDraft.trim(); messageDraft = ""
                            runTask {
                                val chatId = selected?.id ?: throw IllegalStateException("Abre una conversación para enviar.")
                                val sent = api.sendMessage(chatId, text, replyToMessage?.id)
                                messages.add(sent)
                                replyToMessage = null
                                conversations.replaceAll { chat -> if (chat.id == chatId) chat.copy(lastMessage = text, lastMessageAt = sent.createdAt, unreadCount = 0) else chat }
                            }
                        }) {
                            Box(Modifier.size(46.dp).background(Color(0xFF145E6E), CircleShape), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Send, "Enviar", tint = Color.White)
                            }
                        }
                    }
                }
                if (notice.isNotBlank()) Text(notice, color = Color(0xFFFF8A80), modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
            }
        }
    }


    LaunchedEffect(isPendingAudioPlaying) {
        while (isPendingAudioPlaying) {
            kotlinx.coroutines.delay(200)
            pendingAudioPlayer?.let { player ->
                runCatching { pendingAudioPositionMs = player.currentPosition.coerceAtLeast(0) }
            }
        }
    }

    if (pendingImageUri != null && selected != null) {
        Dialog(
            onDismissRequest = {
                pendingCameraFile?.let { runCatching { it.delete() } }
                pendingCameraFile = null
                pendingImageUri = null
                pendingImageConversationId = null
                pendingImageAccountId = null
                pendingImageCaption = ""
            },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(Modifier.fillMaxSize().background(Color(0xFF101820))) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("Vista previa de fotografía", color = Color.White, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        pendingCameraFile?.let { runCatching { it.delete() } }
                        pendingCameraFile = null
                        pendingImageUri = null
                        pendingImageConversationId = null
                        pendingImageAccountId = null
                        pendingImageCaption = ""
                    }) { Text("✕ Cancelar", color = Color.White) }
                }
                Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                    AsyncImage(model = pendingImageUri, contentDescription = "Vista previa de la fotografía",
                        contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                }
                Column(Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding().padding(12.dp)) {
                    OutlinedTextField(
                        value = pendingImageCaption, onValueChange = { pendingImageCaption = it },
                        modifier = Modifier.fillMaxWidth(), placeholder = { Text("Añadir un comentario o pie de foto...") },
                        maxLines = 3, shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            val uri = pendingImageUri ?: return@Button
                            val chatId = pendingImageConversationId ?: return@Button
                            val accountId = pendingImageAccountId ?: return@Button
                            if (session?.id != accountId || selected?.id != chatId) {
                                notice = "La foto no se ha enviado: vuelve a abrir el chat original."
                                return@Button
                            }
                            val caption = pendingImageCaption.trim()
                            runTask {
                                if (cajumaMode == "infantil" && !api.isConversationAllowedForChild(chatId)) {
                                    throw SecurityException("Este chat ya no pertenece a tus Contactos Autorizados.")
                                }
                                if (session?.id != accountId || selected?.id != chatId) {
                                    throw SecurityException("La cuenta o conversación cambió. Vuelve a seleccionar la foto.")
                                }
                                // An upload failure leaves the URI and preview intact for retry.
                                api.uploadConversationImage(context, chatId, uri, caption)
                                pendingCameraFile?.let { runCatching { it.delete() } }
                                pendingCameraFile = null
                                pendingImageUri = null
                                pendingImageConversationId = null
                                pendingImageAccountId = null
                                pendingImageCaption = ""
                                notice = "Foto enviada a tu familiar."
                                // Refresh failures must not turn a confirmed send into a false failure.
                                runCatching {
                                    messages.clear()
                                    messages.addAll(api.loadMessages(chatId))
                                }
                                runCatching {
                                    sharedImages.clear()
                                    sharedImages.addAll(api.loadConversationImages(chatId))
                                }
                                runCatching {
                                    galleryImages.clear()
                                    galleryImages.addAll(api.loadAllConversationImages())
                                }
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16865A))
                    ) { Text(if (busy) "Enviando..." else "➤ Enviar", color = Color.White) }
                }
            }
        }
    }

    if (showContactProfile && selected != null) {
        AlertDialog(
            onDismissRequest = { showContactProfile = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(46.dp).clip(CircleShape).background(cajumaAvatarColor(selected!!.title)),
                        contentAlignment = Alignment.Center) {
                        Text(selected!!.title.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
                        if (selected!!.avatarUrl.isNotBlank()) AsyncImage(selected!!.avatarUrl, selected!!.title,
                            Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
                    }
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(selected!!.title, color = Color(0xFF0F172A), fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(chatPresenceLabel, color = if (chatPresenceLabel == "En línea" || chatPresenceLabel == "Escribiendo…") Color(0xFF239B68) else Color(0xFF718187), fontSize = 12.sp)
                    }
                }
            },
            text = {
                Column(Modifier.fillMaxWidth()) {
                    Text(selected!!.subtitle.ifBlank { if (selected!!.isGroup) "Grupo familiar de CAJUMA" else "Contacto de CAJUMA" },
                        color = Color(0xFF475569), fontSize = 13.sp)
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Silenciar notificaciones", modifier = Modifier.weight(1f), color = Color(0xFF0F172A), fontSize = 13.sp)
                        Switch(checked = muteContactNotifications, onCheckedChange = {
                            muteContactNotifications = it
                            selected?.id?.let { id -> cajumaPrefs.edit().putBoolean("mute_chat_$id", it).apply() }
                        })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Multimedia", "Archivos", "Enlaces").forEachIndexed { index, label ->
                            FilterChip(selected = contactProfileTab == index, onClick = { contactProfileTab = index },
                                label = { Text(label, fontSize = 11.sp) })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    when (contactProfileTab) {
                        0 -> Text("${sharedImages.size} elementos multimedia compartidos", color = Color(0xFF475569), fontSize = 12.sp)
                        1 -> Text("Los archivos compartidos aparecerán aquí cuando estén disponibles.", color = Color(0xFF475569), fontSize = 12.sp)
                        else -> Text("Los enlaces compartidos aparecerán aquí cuando estén disponibles.", color = Color(0xFF475569), fontSize = 12.sp)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showContactProfile = false }) { Text("Cerrar") } },
            containerColor = Color.White
        )
    }

    if (legalDialog.isNotBlank()) {
        val isTerms = legalDialog == "terms"
        AlertDialog(
            onDismissRequest = { legalDialog = "" },
            title = { Text(if (isTerms) "Términos de uso de CAJUMA" else "Política de privacidad de CAJUMA") },
            text = {
                Text(
                    if (isTerms) "TÉRMINOS DE USO · CAJUMA (versión 1.0)\n\n1. Servicio. CAJUMA ofrece comunicación privada mediante mensajes, imágenes, archivos y llamadas por Internet. Necesitas conexión y un dispositivo compatible. La disponibilidad puede verse afectada por proveedores técnicos externos.\n\n2. Edad. El acceso está limitado a personas de 14 años o más. Al aceptar declaras que cumples esa edad. No se permite crear cuentas ni utilizar el servicio por debajo de esa edad.\n\n3. Uso permitido. Debes respetar la ley y los derechos de otras personas. Queda prohibido enviar amenazas, acoso, contenido ilícito, malware o material del que no tengas derechos. Eres responsable de la actividad realizada desde tu cuenta y de mantener tus credenciales seguras.\n\n4. Privacidad y contenido. Comparte únicamente información que tengas derecho a compartir. El contenido de una conversación puede ser visto por sus participantes. No utilices CAJUMA para emergencias ni como sustituto de servicios de urgencia.\n\n5. Seguridad y disponibilidad. Podemos limitar temporalmente funciones ante incidentes de seguridad, mantenimiento o uso abusivo. No garantizamos disponibilidad ininterrumpida ni que los mensajes sustituyan una copia de seguridad propia.\n\n6. Baja y consultas. Puedes dejar de utilizar el servicio y solicitar el ejercicio de tus derechos de protección de datos mediante laloma381@gmail.com."
                    else "POLÍTICA DE PRIVACIDAD · CAJUMA (versión 1.0)\n\nResponsable: titular y operador de CAJUMA. Contacto para privacidad y ejercicio de derechos: laloma381@gmail.com.\n\nDatos tratados. Datos de cuenta (correo, identificador y nombre de perfil), mensajes y archivos que decidas enviar, contactos cuando autorizas expresamente su sincronización, datos técnicos necesarios para seguridad y funcionamiento, y preferencias. La aplicación no debe utilizarse para compartir datos sensibles innecesarios.\n\nFinalidades y bases. Crear y mantener la cuenta y prestar mensajería/llamadas (ejecución del servicio); proteger el servicio y prevenir abusos (interés legítimo); y registrar la aceptación de estas condiciones y la declaración de edad (cumplimiento normativo y prueba de consentimiento cuando corresponda). La edad mínima de CAJUMA se fija en 14 años; el artículo 7 LOPDGDD regula el consentimiento de menores para el tratamiento basado en consentimiento y no sustituye la evaluación de otras bases jurídicas.\n\nDestinatarios y alojamiento. La infraestructura de autenticación, base de datos y almacenamiento utiliza Supabase en la región europea configurada para el proyecto. Los proveedores técnicos pueden tratar datos por cuenta del responsable. Los mensajes y archivos son accesibles a los participantes de cada conversación; la visibilidad de otros datos depende de la función y sus ajustes. No vendemos datos personales.\n\nConservación. Los datos se conservan mientras la cuenta y el servicio estén activos y durante los plazos necesarios para atender obligaciones o reclamaciones. Cerrar sesión no elimina la cuenta ni los mensajes.\n\nTus derechos. Puedes solicitar acceso, rectificación, supresión, oposición, limitación y portabilidad cuando proceda, escribiendo a laloma381@gmail.com. También puedes reclamar ante la Agencia Española de Protección de Datos (www.aepd.es).\n\nEsta política debe revisarse antes de la publicación comercial para completar, si procede, la identidad jurídica del responsable, los plazos concretos y los detalles contractuales de proveedores.",
                    modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())
                )
            },
            confirmButton = { TextButton(onClick = { legalDialog = "" }) { Text("Cerrar") } },
            containerColor = Color.White
        )
    }

    fullImageUrl?.let { imageUrl ->
        Dialog(onDismissRequest = { fullImageUrl = null }, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                AsyncImage(model = imageUrl, contentDescription = "Fotografía ampliada",
                    contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().fillMaxHeight(.92f))
                Text("×", color = Color.White, fontSize = 32.sp, modifier = Modifier.align(Alignment.TopEnd)
                    .clickable { fullImageUrl = null }.padding(12.dp))
            }
        }
    }
    messageToForward?.let { msg ->
        AlertDialog(
            onDismissRequest = { messageToForward = null },
            title = { Text("Reenviar mensaje") },
            text = {
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    val targets = conversations.filter { it.id != selected?.id }
                    if (targets.isEmpty()) Text("No hay otra conversación disponible.")
                    targets.forEach { target ->
                        TextButton(onClick = {
                            messageToForward = null
                            runTask {
                                api.sendMessage(target.id, msg.body)
                                val refreshed = api.loadConversations()
                                conversations.clear()
                                conversations.addAll(refreshed)
                                notice = "Mensaje reenviado a ${target.title}."
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text(target.title) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { messageToForward = null }) { Text("Cancelar") } }
        )
    }

    messageToDelete?.let { msg ->
        AlertDialog(onDismissRequest = { messageToDelete = null }, title = { Text("Eliminar mensaje") },
            text = { Text("Se eliminará este mensaje de la conversación.") },
            confirmButton = { TextButton(onClick = {
                val id = msg.id
                messageToDelete = null
                runTask { api.deleteMessage(id); messages.removeAll { it.id == id } }
            }) { Text("Eliminar", color = Color(0xFFB3261E)) } },
            dismissButton = { TextButton(onClick = { messageToDelete = null }) { Text("Cancelar") } })
    }

    if (showParentVerification) {
        AlertDialog(
            onDismissRequest = { if (!busy) { showParentVerification = false; parentVerificationPassword = "" } },
            title = { Text(when (parentVerificationPurpose) {
                "settings" -> "Verificación parental"
                "child" -> "Activar Modo Infantil"
                else -> "Activar Modo Adulto"
            }) },
            text = {
                Column {
                    Text("Introduce la contraseña de la cuenta adulta para continuar. Las cuentas que solo usan Google deben configurar una contraseña de CAJUMA antes de activar esta protección.")
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = parentVerificationPassword,
                        onValueChange = { parentVerificationPassword = it },
                        label = { Text("Contraseña de adulto") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        enabled = !busy
                    )
                    if (notice.isNotBlank()) Text(notice, color = Color(0xFFB3261E), fontSize = 12.sp)
                }
            },
            confirmButton = {
                TextButton(enabled = parentVerificationPassword.isNotBlank() && !busy, onClick = {
                    if (parentVerificationPurpose == "adult") verifyAdultAndSwitchMode(parentVerificationPassword)
                    else verifyParentForSettings(parentVerificationPassword)
                }) { Text(if (busy) "Verificando..." else "Verificar") }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { showParentVerification = false; parentVerificationPassword = "" }) { Text("Cancelar") }
            }
        )
    }

    if (showMemoryDestination && pendingMemoryUri != null) {
        AlertDialog(
            onDismissRequest = { showMemoryDestination = false; pendingMemoryUri = null },
            title = { Text("Guardar recuerdo", color = Txt) },
            text = {
                Column(Modifier.heightIn(max = 300.dp)) {
                    Text("Elige en qué conversación quieres compartir esta foto. También aparecerá en Recuerdos.",
                        color = Muted, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    if (conversations.isEmpty()) Text("Primero necesitas crear una conversación.", color = Muted)
                    else LazyColumn {
                        items(conversations, key = { it.id }) { chat ->
                            TextButton(onClick = {
                                val uri = pendingMemoryUri
                                showMemoryDestination = false
                                pendingMemoryUri = null
                                if (uri != null) runTask {
                                    api.uploadConversationImage(context, chat.id, uri)
                                    galleryImages.clear()
                                    galleryImages.addAll(api.loadAllConversationImages())
                                    notice = "Foto compartida y guardada en Recuerdos."
                                }
                            }, modifier = Modifier.fillMaxWidth()) { Text(chat.title, color = Txt) }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showMemoryDestination = false; pendingMemoryUri = null }) {
                Text("Cancelar", color = Mint)
            } },
            containerColor = Panel
        )
    }

    if (showNewChat) {
        AlertDialog(
            onDismissRequest = { showNewChat = false; newUsername = "" },
            title = { Text("Nuevo chat", color = Color(0xFF172B32), fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = newUsername, onValueChange = { newUsername = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Buscar por teléfono, correo o @usuario", color = Color(0xFF64748B)) }, placeholder = { Text("+34600123456 o correo@ejemplo.com", color = Color(0xFF64748B)) },
                        singleLine = true, shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color(0xFF0F172A), unfocusedTextColor = Color(0xFF0F172A),
                            focusedPlaceholderColor = Color(0xFF64748B), unfocusedPlaceholderColor = Color(0xFF64748B),
                            focusedLabelColor = Color(0xFF145E6E), focusedBorderColor = Color(0xFF145E6E),
                            unfocusedBorderColor = Color(0xFFD5E0E2), focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White
                        )
                    )
                    OutlinedButton(onClick = {
                        showPhoneContacts = true
                        if (androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
                            runTask { refreshPhoneContacts() }
                        } else showContactsPermissionRationale = true
                    }, modifier = Modifier.fillMaxWidth(), enabled = !isSyncingContacts) {
                        Text(if (isSyncingContacts) "Sincronizando agenda..." else "Sincronizar agenda del teléfono")
                    }
                    if (showPhoneContacts) {
                        Text("Ya están en CAJUMA", color = Color(0xFF145E6E), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                        if (matchedPhoneContacts.isEmpty()) Text("Todavía no hay coincidencias.", color = Color(0xFF718187), fontSize = 12.sp)
                        matchedPhoneContacts.forEach { match ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(match.contact.name, color = Color(0xFF172B32), fontSize = 13.sp)
                                    Text("@${match.profile.username}", color = Color(0xFF718187), fontSize = 11.sp)
                                }
                                if (familyMembers.any { it.id == match.profile.id }) {
                                    TextButton(onClick = { runTask {
                                        val chat = api.createDirectConversation(match.profile.username)
                                        conversations.removeAll { it.id == chat.id }; conversations.add(0, chat)
                                        selected = chat; showNewChat = false
                                    } }) { Text("Abrir chat") }
                                } else TextButton(onClick = { runTask { api.sendContactRequestByIdentifier(match.matchedIdentifier); notice = "Si la cuenta sigue disponible, la solicitud se ha enviado." } }) { Text("Enviar solicitud de contacto") }
                            }
                        }
                        Text("Invitar a CAJUMA", color = Color(0xFF145E6E), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                        if (unmatchedPhoneContacts.isEmpty()) Text("No hay contactos pendientes de invitación.", color = Color(0xFF718187), fontSize = 12.sp)
                        unmatchedPhoneContacts.forEach { contact ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(contact.name, color = Color(0xFF172B32), fontSize = 13.sp)
                                    Text(contact.phones.firstOrNull() ?: contact.emails.firstOrNull().orEmpty(), color = Color(0xFF718187), fontSize = 10.sp, maxLines = 1)
                                }
                                TextButton(onClick = { inviteCajumaContact(contact) }) { Text("Invitar") }
                            }
                        }
                    }
                    Button(onClick = { runTask {
                        api.sendContactRequestByIdentifier(newUsername)
                        searchResults.clear()
                        notice = "Si existe una cuenta con ese identificador, la solicitud se ha enviado. No se muestran datos del destinatario hasta que acepte."
                    } }, enabled = !busy && newUsername.trim().length >= 3, modifier = Modifier.fillMaxWidth()) { Text("Enviar solicitud privada") }
                    if (contactRequests.isNotEmpty()) {
                        Text("Solicitudes recibidas", color = Color(0xFF145E6E), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
                        contactRequests.forEach { request ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(request.displayName.ifBlank { request.username }, color = Color(0xFF172B32), fontWeight = FontWeight.SemiBold)
                                    Text("@${request.username}", color = Color(0xFF718187), fontSize = 12.sp)
                                }
                                TextButton(onClick = { runTask {
                                    api.respondToContactRequest(request.id, true)
                                    contactRequests.removeAll { it.id == request.id }
                                    familyMembers.clear(); familyMembers.addAll(api.loadFamilyMembers())
                                } }, enabled = !busy) { Text("Aceptar") }
                                TextButton(onClick = { runTask {
                                    api.respondToContactRequest(request.id, false)
                                    contactRequests.removeAll { it.id == request.id }
                                } }, enabled = !busy) { Text("Rechazar") }
                            }
                        }
                    }
                    if (searchResults.isNotEmpty()) {
                        Text("Resultados de búsqueda", color = Color(0xFF145E6E), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                        searchResults.forEach { result ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(result.displayName, color = Color(0xFF172B32), fontWeight = FontWeight.SemiBold)
                                    Text("@${result.username}", color = Color(0xFF718187), fontSize = 12.sp)
                                }
                                if (familyMembers.any { it.id == result.id }) {
                                    TextButton(onClick = { runTask {
                                        val chat = api.createDirectConversation(result.username)
                                        conversations.removeAll { it.id == chat.id }; conversations.add(0, chat)
                                        selected = chat; showNewChat = false
                                    } }, enabled = !busy) { Text("Abrir chat") }
                                } else TextButton(onClick = { runTask {
                                    api.sendContactRequestToUser(result.id)
                                    searchResults.removeAll { it.id == result.id }
                                    notice = "Solicitud enviada a @${result.username}."
                                } }, enabled = !busy) { Text("Enviar solicitud de contacto") }
                            }
                        }
                    }
                    val filteredMembers = familyMembers.filter {
                        newUsername.isBlank() || it.displayName.contains(newUsername, true) || it.username.contains(newUsername.removePrefix("@"), true)
                    }
                    Text("Contactos aceptados", color = Color(0xFF145E6E), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                    if (filteredMembers.isEmpty()) {
                        Text(if (familyMembers.isEmpty()) "Todavía no tienes contactos. Busca a alguien e invita por su @usuario." else "No hay coincidencias entre tus contactos.",
                            color = Color(0xFF718187), fontSize = 13.sp, modifier = Modifier.padding(12.dp))
                    } else LazyColumn(Modifier.heightIn(max = 220.dp)) {
                        items(filteredMembers, key = { it.id }) { member ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                    .clickable(enabled = !busy) {
                                        runTask {
                                            val chat = api.createDirectConversation(member.username)
                                            conversations.removeAll { it.id == chat.id }
                                            conversations.add(0, chat)
                                            selected = chat
                                            showNewChat = false
                                            newUsername = ""
                                        }
                                    }.padding(vertical = 9.dp, horizontal = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(44.dp).clip(CircleShape)
                                    .background(cajumaAvatarColor(member.displayName)), contentAlignment = Alignment.Center) {
                                    Text(member.displayName.trim().take(1).uppercase().ifBlank { "C" },
                                        color = Color.White, fontWeight = FontWeight.Bold)
                                    if (member.avatarUrl.isNotBlank()) AsyncImage(model = member.avatarUrl,
                                        contentDescription = member.displayName, contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize().clip(CircleShape))
                                }
                                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                    Text(member.displayName, color = Color(0xFF172B32), fontWeight = FontWeight.SemiBold)
                                    Text("@${member.username}", color = Color(0xFF718187), fontSize = 12.sp)
                                }
                                androidx.compose.material3.Icon(Icons.Default.ArrowForward, null, tint = Color(0xFF145E6E))
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showNewChat = false; newUsername = "" }) { Text("Cerrar", color = Color(0xFF145E6E)) } },
            containerColor = Color.White
        )
    }
}



@Composable
private fun CAJUMAModeSelector(displayName: String, onSelect: (String) -> Unit) {
    val ink = Color(0xFF172B32)
    val teal = Color(0xFF145E6E)
    Column(
        Modifier.fillMaxSize().background(Color(0xFFF4F7FA)).padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(82.dp).clip(RoundedCornerShape(26.dp)).background(teal), contentAlignment = Alignment.Center) {
            Text("♥", color = Color.White, fontSize = 42.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(18.dp))
        Text("CAJUMA", color = ink, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Text("Conectados siempre ❤️", color = teal, fontSize = 15.sp)
        Spacer(Modifier.height(10.dp))
        Text("Hola, $displayName", color = ink, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
        Text("¿Cómo quieres entrar?", color = Color(0xFF718187), fontSize = 14.sp)
        Spacer(Modifier.height(26.dp))
        Card(
            Modifier.fillMaxWidth().height(112.dp).clickable { onSelect("infantil") },
            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFE8F0)),
            shape = RoundedCornerShape(24.dp)
        ) {
            Row(Modifier.fillMaxSize().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("🧒", fontSize = 34.sp)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text("Modo Infantil", color = Color(0xFF713D69), fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("Una experiencia sencilla y visual", color = Color(0xFF815E79), fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Card(
            Modifier.fillMaxWidth().height(112.dp).clickable { onSelect("adulto") },
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(24.dp)
        ) {
            Row(Modifier.fillMaxSize().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("👨", fontSize = 34.sp)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text("Modo Adulto", color = ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("Conversaciones y gestión familiar", color = Color(0xFF718187), fontSize = 12.sp)
                }
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CajumaKidsHomeScreen(
    profile: CajumaProfile?,
    stars: Int,
    restMode: Boolean,
    notice: String = "",
    onFamilyChat: () -> Unit,
    onAudio: () -> Unit,
    onPhoto: (Boolean) -> Unit,
    onDrawing: (List<Pair<Int, List<Offset>>>, Int, Int) -> Unit,
    onHeart: () -> Unit,
    onLove: () -> Unit,
    onSos: () -> Unit,
    onGoodNight: () -> Unit,
    onOpenSettings: () -> Unit,
    onAdultMode: (String) -> Unit
) {
    val blue = Color(0xFF0878D8)
    val childName = profile?.takeIf { it.hasDisplayName }?.displayName?.trim()?.takeIf { it.isNotBlank() }
    var drawingOpen by remember { mutableStateOf(false) }
    var photoSourceOpen by remember { mutableStateOf(false) }
    var sosConfirmOpen by remember { mutableStateOf(false) }
    var adultExitConfirmOpen by remember { mutableStateOf(false) }
    var adultExitPassword by remember { mutableStateOf("") }
    val strokes = remember { mutableStateListOf<Pair<Int, List<Offset>>>() }
    var activeStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var drawingCanvasWidth by remember { mutableIntStateOf(0) }
    var drawingCanvasHeight by remember { mutableIntStateOf(0) }
    var drawingColor by remember { mutableIntStateOf(AndroidColor.rgb(30, 116, 220)) }
    var activeStrokeColor by remember { mutableIntStateOf(AndroidColor.rgb(30, 116, 220)) }
    if (restMode) {
        Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF082B59), Color(0xFF07162F)))).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("🌙", fontSize = 72.sp)
            Text("Buenas noches", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("Descansa. Tu familia está cerca.", color = Color.White.copy(alpha = .85f), fontSize = 16.sp)
            Spacer(Modifier.height(24.dp))
            TextButton(onClick = onOpenSettings) {
                Text("Ajustes para adultos", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }
        return
    }
    Scaffold(containerColor = Color(0xFFF3F7FF), topBar = {
        Row(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(Color(0xFF0756A8), Color(0xFF1686D9))))
            .statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(54.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                if (!profile?.avatarUrl.isNullOrBlank()) AsyncImage(profile!!.avatarUrl, "Avatar del perfil", Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
                else Text(childName?.take(1)?.uppercase() ?: "🙂", color = blue, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(if (childName != null) "Hola, $childName 👋" else "¡Hola! 👋", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text("● Conectado/a", color = Color(0xFFD9FBE8), fontSize = 12.sp)
            }
            Text("⭐ $stars", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            IconButton(onClick = onOpenSettings) { Icon(Icons.Default.Person, "Ajustes", tint = Color.White) }
        }
    }, bottomBar = {
        Column(Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onLove, modifier = Modifier.weight(1f)) {
                    Text("Te quiero mucho ❤️", color = Color(0xFFB72D79), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
                Button(onClick = onGoodNight, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF182D66)), shape = RoundedCornerShape(18.dp)) {
                    Text("🌙 Buenas Noches", color = Color.White, fontSize = 12.sp)
                }
            }
            TextButton(onClick = { adultExitConfirmOpen = true }, modifier = Modifier.align(Alignment.End)) { Text("Salir del Modo Infantil", color = Color(0xFF55708B), fontSize = 11.sp) }
        }
    }) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
            val minTile = if (maxWidth >= 600.dp) 220.dp else 145.dp
            Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp)) {
                if (notice.isNotBlank()) Text(notice, color = Color(0xFFB3261E), fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                Text("¿Qué quieres hacer?", color = Color(0xFF173A61), fontSize = 19.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 10.dp))
                LazyVerticalGrid(columns = GridCells.Adaptive(minSize = minTile), modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    item { KidsActionTile("Hablar con Familia", "💬", Color(0xFF1685E8), onFamilyChat) }
                    item { KidsActionTile("Enviar Audio", "🎙️", Color(0xFF23B66D), onAudio) }
                    item { KidsActionTile("Mandar Foto", "📷", Color(0xFF8954D8), { photoSourceOpen = true }) }
                    item { KidsActionTile("Enviar Dibujo", "🎨", Color(0xFFF39A24), { drawingOpen = true }) }
                    item { KidsActionTile("Enviar Corazón", "❤️", Color(0xFFE94E9B), onHeart) }
                    item { KidsActionTile("SOS Ayuda", "🆘", Color(0xFFD93636), { sosConfirmOpen = true }) }
                }
            }
        }
    }
    if (sosConfirmOpen) {
        AlertDialog(
            onDismissRequest = { sosConfirmOpen = false },
            title = { Text("¿Necesitas ayuda?") },
            text = { Text("Se enviará un aviso urgente a tu familiar autorizado. Pulsa enviar solo si necesitas ayuda.") },
            confirmButton = { TextButton(onClick = { sosConfirmOpen = false; onSos() }) { Text("Enviar SOS") } },
            dismissButton = { TextButton(onClick = { sosConfirmOpen = false }) { Text("Cancelar") } }
        )
    }
    if (adultExitConfirmOpen) {
        AlertDialog(
            onDismissRequest = { adultExitConfirmOpen = false },
            title = { Text("Salir del Modo Infantil") },
            text = {
                Column {
                    Text("Un adulto debe introducir la contraseña de su cuenta para salir del Modo Infantil.")
                    if (notice.isNotBlank()) Text(notice, color = Color(0xFFB3261E), fontSize = 12.sp)
                    OutlinedTextField(
                        value = adultExitPassword,
                        onValueChange = { adultExitPassword = it },
                        label = { Text("Contraseña de adulto") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation()
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = adultExitPassword.isNotBlank(), onClick = {
                    onAdultMode(adultExitPassword)
                }) { Text("Verificar y salir") }
            },
            dismissButton = { TextButton(onClick = { adultExitConfirmOpen = false; adultExitPassword = "" }) { Text("Seguir en Modo Infantil") } }
        )
    }
    if (photoSourceOpen) {
        AlertDialog(onDismissRequest = { photoSourceOpen = false },
            title = { Text("Mandar Foto") },
            text = { Text("¿Quieres hacer una foto o elegir una imagen de la galería?") },
            confirmButton = { TextButton(onClick = { photoSourceOpen = false; onPhoto(true) }) { Text("Abrir cámara") } },
            dismissButton = { TextButton(onClick = { photoSourceOpen = false; onPhoto(false) }) { Text("Elegir galería") } }
        )
    }
    if (drawingOpen) {
        AlertDialog(onDismissRequest = { drawingOpen = false; strokes.clear(); activeStroke = emptyList() },
            title = { Text("Mi dibujo") },
            text = {
                Column {
                    Text("Dibuja con el dedo y envíalo a tu familia.", fontSize = 12.sp)
                    Canvas(Modifier.fillMaxWidth().height(280.dp).clip(RoundedCornerShape(16.dp)).background(Color.White)
                        .onSizeChanged { size -> drawingCanvasWidth = size.width; drawingCanvasHeight = size.height }
                        .pointerInput(drawingOpen) {
                            detectDragGestures(
                                onDragStart = { start -> activeStrokeColor = drawingColor; activeStroke = listOf(start) },
                                onDrag = { change, _ -> activeStroke = activeStroke + change.position; change.consume() },
                                onDragEnd = { if (activeStroke.isNotEmpty()) strokes.add(activeStrokeColor to activeStroke); activeStroke = emptyList() }
                            )
                        }) {
                        (strokes.toList() + listOf(activeStrokeColor to activeStroke)).forEach { (strokeColor, points) ->
                            if (points.size > 1) {
                                val path = androidx.compose.ui.graphics.Path().apply {
                                    moveTo(points.first().x, points.first().y)
                                    points.drop(1).forEach { lineTo(it.x, it.y) }
                                }
                                drawPath(path, Color(strokeColor), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 8f))
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf(AndroidColor.RED, AndroidColor.rgb(30, 116, 220), AndroidColor.rgb(35, 170, 90), AndroidColor.rgb(245, 160, 30), AndroidColor.BLACK)
                            .forEach { color ->
                                Box(Modifier.size(32.dp).clip(CircleShape).background(Color(color))
                                    .border(if (drawingColor == color) 3.dp else 1.dp, if (drawingColor == color) Color.DarkGray else Color.LightGray, CircleShape)
                                    .clickable { drawingColor = color })
                            }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { strokes.clear(); activeStroke = emptyList() }) { Text("Borrar dibujo") }
                    }
                }
            },
            confirmButton = { TextButton(enabled = strokes.isNotEmpty() && drawingCanvasWidth > 0 && drawingCanvasHeight > 0, onClick = {
                onDrawing(strokes.toList(), drawingCanvasWidth, drawingCanvasHeight)
                drawingOpen = false
                strokes.clear()
            }) { Text("Enviar dibujo") } },
            dismissButton = { TextButton(onClick = { drawingOpen = false; strokes.clear() }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun KidsActionTile(title: String, symbol: String, color: Color, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth().height(142.dp), shape = RoundedCornerShape(25.dp),
        colors = CardDefaults.cardColors(containerColor = color), elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)) {
        Column(Modifier.fillMaxSize().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(symbol, fontSize = 37.sp)
            Spacer(Modifier.height(5.dp))
            Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun CajumaHomeScreen(
    api: SupabaseApi,
    conversations: List<CajumaConversation>,
    galleryImages: List<CajumaMedia>,
    familyMembers: List<CajumaProfile>,
    currentProfile: CajumaProfile?,
    isSuperAdmin: Boolean,
    adminMode: Boolean,
    onToggleAdminMode: () -> Unit,
    directoryResults: List<CajumaProfile>,
    matchedDeviceContacts: List<CajumaMatchedDeviceContact>,
    unmatchedDeviceContacts: List<CajumaDeviceContact>,
    contactsSyncing: Boolean,
    onSearchDirectory: (String) -> Unit,
    onSendContactRequest: (CajumaProfile) -> Unit,
    onSyncDeviceContacts: () -> Unit,
    onInviteDeviceContact: (CajumaDeviceContact) -> Unit,
    onCopyDeviceContactInvitation: (CajumaDeviceContact) -> Unit,
    cajumaMode: String,
    isDarkTheme: Boolean,
    likedMemoryIds: Set<String>,
    memoryLikeCounts: Map<String, Int>,
    onToggleMemoryLike: (String, String) -> Unit,
    busy: Boolean,
    notice: String,
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    onOpenChat: (String) -> Unit,
    onNewChat: () -> Unit,
    onAddMemory: () -> Unit,
    onTakePhoto: () -> Unit,
    stories: List<CajumaStory>,
    onCreateTextStory: (String, Int) -> Unit,
    onReplyStory: (CajumaStory, String) -> Unit,
    onDeleteConversation: (CajumaConversation) -> Unit,
    onRefresh: () -> Unit,
    onSignOut: () -> Unit,
    onFamilyChat: (CajumaProfile) -> Unit,
    onFamilyCall: (CajumaProfile, Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onSwitchMode: () -> Unit
) {
    var cajumaKidsVipOpen by remember { mutableStateOf(false) }
    val childMode = cajumaMode == "infantil"
    val teal = if (childMode) Color(0xFF83D9F6) else Color(0xFF36A9F5)
    val bg: Color = if (childMode) Color(0xFFEAF9FF) else if (isDarkTheme) Color(0xFF081321) else Color(0xFFF4F7FA)
    val ink = if (childMode) Color(0xFF16434A) else if (isDarkTheme) Color(0xFFF2F6FC) else Color(0xFF0F172A)
    val muted = if (childMode) Color(0xFF718187) else if (isDarkTheme) Color(0xFF9AADC1) else Color(0xFF475569)
    val panel = if (childMode || !isDarkTheme) Color.White else Color(0xFF17283D)
    val tabs = listOf("Chats", "Llamadas", "Estados", "Contactos", "Descubrir", "Ajustes")
    var searchVisible by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf("") }
    var menuOpen by remember { mutableStateOf(false) }
    var selectedChatMenu by remember { mutableStateOf<CajumaConversation?>(null) }
    var confirmDelete by remember { mutableStateOf<CajumaConversation?>(null) }
    var storyMedia by remember { mutableStateOf<CajumaMedia?>(null) }
    var storyToView by remember { mutableStateOf<CajumaStory?>(null) }
    var storyQueue by remember { mutableStateOf<List<CajumaStory>>(emptyList()) }
    var composeStory by remember { mutableStateOf(false) }
    var storyDraft by remember { mutableStateOf("") }
    var storyMood by remember { mutableStateOf("Feliz") }
    var storyColor by remember { mutableIntStateOf(0) }
    var storyReply by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("Todos") }
    val snackbar = remember { SnackbarHostState() }
    val homeContext = LocalContext.current
    val pinnedPrefs = remember { homeContext.getSharedPreferences("cajuma_preferences", 0) }
    var pinnedChatIds by remember { mutableStateOf(pinnedPrefs.getStringSet("pinned_chat_ids", emptySet())?.toSet() ?: emptySet()) }
    var globalAnnouncement by remember { mutableStateOf<CajumaGlobalAnnouncement?>(null) }
    var showGlobalAnnouncement by remember { mutableStateOf(false) }
    var showCajumaAssistant by remember { mutableStateOf(false) }
    var assistantLoading by remember { mutableStateOf(false) }
    var assistantMessages by remember { mutableStateOf<List<CajumaAssistantMessage>>(emptyList()) }
    val assistantScope = rememberCoroutineScope()

    fun sendAssistantMessage(rawMessage: String) {
        val message = rawMessage.trim()
        if (message.isBlank() || assistantLoading) return
        val previousTurns = assistantMessages.takeLast(10)
        assistantMessages = assistantMessages + CajumaAssistantMessage(message, true)
        assistantLoading = true
        assistantScope.launch {
            val lower = message.lowercase()
            val localContext = StringBuilder()
            try {
                val contactIntent = listOf(
                    "agenda", "contacto", "contactos", "teléfono", "telefono", "número de",
                    "numero de", "correo", "email", "llama a", "buscar a", "busca a", "quién es",
                    "quien es", "datos de"
                ).any { lower.contains(it) }
                val messageIntent = listOf(
                    "mensaje", "mensajes", "conversación", "conversaciones", "chat antiguo",
                    "qué me dijo", "que me dijo", "dónde hablamos", "donde hablamos"
                ).any { lower.contains(it) }

                if (contactIntent) {
                    val permissionGranted = androidx.core.content.ContextCompat.checkSelfPermission(
                        homeContext, Manifest.permission.READ_CONTACTS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!permissionGranted) {
                        localContext.append("La búsqueda de agenda no se pudo realizar: falta el permiso READ_CONTACTS. ")
                        localContext.append("Indica al usuario que lo conceda desde Contactos > Sincronizar agenda.")
                    } else {
                        val deviceContacts = withContext(Dispatchers.IO) { loadCajumaPhoneContacts(homeContext) }
                        val ignored = setOf(
                            "busca", "buscar", "encuentra", "localiza", "dime", "dame", "quiero", "necesito",
                            "agenda", "contacto", "contactos", "teléfono", "telefono", "número", "numero",
                            "correo", "email", "dirección", "direccion", "datos", "de", "del", "la", "el",
                            "los", "las", "un", "una", "mi", "mis", "en", "por", "favor", "quién", "quien",
                            "es", "tienes", "tiene", "hay", "llama", "a", "para", "cuál", "cual", "cuantos",
                            "cuántos", "dime", "sobre"
                        )
                        val terms = lower.split(Regex("[^\\p{L}\\p{N}]+"))
                            .filter { it.length >= 2 && it !in ignored }.distinct()
                        val countOnly = lower.contains("cuántos") || lower.contains("cuantos") ||
                            lower.contains("cuántas") || lower.contains("cuantas")
                        val matches = if (countOnly && terms.isEmpty()) emptyList() else deviceContacts.filter { contact ->
                            val haystack = listOf(contact.name) + contact.phones + contact.emails
                            terms.isNotEmpty() && terms.any { term -> haystack.any { it.contains(term, ignoreCase = true) } }
                        }.distinctBy { it.contactId }.take(8)
                        localContext.append("Resultado de búsqueda local en la agenda del dispositivo. ")
                        if (countOnly && terms.isEmpty()) {
                            localContext.append("Total de contactos disponibles: ${deviceContacts.size}.")
                        } else if (matches.isEmpty()) {
                            localContext.append("No se encontraron coincidencias para los términos: ${terms.joinToString(", ")}.")
                        } else {
                            localContext.append("Coincidencias (máximo 8):\n")
                            matches.forEach { contact ->
                                localContext.append("- ").append(contact.name)
                                contact.phones.firstOrNull()?.let { localContext.append(" | teléfono: ").append(it) }
                                contact.emails.firstOrNull()?.let { localContext.append(" | correo: ").append(it) }
                                localContext.append("\n")
                            }
                        }
                    }
                }

                if (messageIntent) {
                    val ignored = setOf(
                        "busca", "buscar", "encuentra", "mensaje", "mensajes", "conversación",
                        "conversaciones", "chat", "chats", "donde", "dónde", "hablamos", "hablé",
                        "dijo", "dijeron", "qué", "que", "me", "mi", "mis", "sobre", "quiero",
                        "recuerdo", "recuerdas", "último", "ultima", "última", "últimos", "ultimos"
                    )
                    val terms = lower.split(Regex("[^\\p{L}\\p{N}]+"))
                        .filter { it.length >= 3 && it !in ignored }.distinct()
                    if (terms.isNotEmpty()) {
                        val found = mutableListOf<String>()
                        for (chat in conversations.distinctBy { it.id }.take(30)) {
                            if (found.size >= 8) break
                            val chatMessages = runCatching { api.loadMessages(chat.id) }.getOrDefault(emptyList())
                            chatMessages.filter { item ->
                                item.body.isNotBlank() && terms.any { item.body.contains(it, ignoreCase = true) }
                            }.take(8 - found.size).forEach { item ->
                                found.add("- Chat «${chat.title}»: ${item.body.take(220)}")
                            }
                        }
                        localContext.append("Resultados de búsqueda local en conversaciones accesibles (máximo 8):\n")
                        localContext.append(if (found.isEmpty()) "No hay coincidencias en los últimos 30 chats consultados."
                            else found.joinToString("\n"))
                    } else {
                        localContext.append("El usuario quiere buscar una conversación o mensaje, pero no aportó palabras clave suficientes.")
                    }
                }

                val reply = api.askCajumaAssistant(
                    message = message,
                    history = previousTurns,
                    localContext = localContext.toString().takeIf { it.isNotBlank() }
                )
                assistantMessages = assistantMessages + CajumaAssistantMessage(reply, false)
            } catch (error: Exception) {
                assistantMessages = assistantMessages + CajumaAssistantMessage(
                    error.message ?: "No he podido completar la consulta. Inténtalo de nuevo.", false
                )
            } finally {
                assistantLoading = false
            }
        }
    }
    LaunchedEffect(api.user?.id) {
        val latest = runCatching { api.loadLatestGlobalAnnouncement() }.getOrNull()
        if (latest != null && pinnedPrefs.getString("last_global_announcement_id_${api.user?.id.orEmpty()}", "") != latest.id) {
            globalAnnouncement = latest
            showGlobalAnnouncement = true
            pinnedPrefs.edit().putString("last_global_announcement_id_${api.user?.id.orEmpty()}", latest.id).apply()
        }
    }
    if (showGlobalAnnouncement && globalAnnouncement != null) {
        AlertDialog(
            onDismissRequest = { showGlobalAnnouncement = false },
            title = { Text("📢 ${globalAnnouncement!!.title}") },
            text = { Text(globalAnnouncement!!.message) },
            confirmButton = { TextButton(onClick = { showGlobalAnnouncement = false }) { Text("Entendido") } }
        )
    }
    LaunchedEffect(notice) { if (notice.isNotBlank()) snackbar.showSnackbar(notice) }

    val visibleChats = conversations
        .distinctBy { chat -> chat.id }
        .filter { chat ->
            (searchText.isBlank() || chat.title.contains(searchText, true)) &&
                when (filter) {
                    "Familia" -> chat.isGroup
                    "No leídos" -> chat.unreadCount > 0
                    else -> true
                }
        }
        .sortedWith(compareByDescending<CajumaConversation> { it.id in pinnedChatIds }.thenByDescending { it.lastMessageAt })

    Scaffold(
        containerColor = bg,
        topBar = {
            TopAppBar(
                modifier = Modifier.statusBarsPadding().height(52.dp).background(
                    Brush.horizontalGradient(if (childMode) listOf(Color(0xFF00AFA8), Color(0xFF35C9BE))
                        else listOf(Color(0xFF081321), Color(0xFF142B45)))),
                windowInsets = WindowInsets(0.dp),
                title = { Column {
                    Text(if (cajumaMode == "infantil") "¡Hola, familia!" else "Mensajes", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text("Conectados siempre ❤️", color = Color.White.copy(alpha = .88f), fontSize = 9.sp)
                } },
                actions = {
                    if (!childMode) {
                        TextButton(onClick = { showCajumaAssistant = true }) {
                            Text("✨ IA", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (isSuperAdmin) {
                        TextButton(onClick = onToggleAdminMode) {
                            Text(if (adminMode) "Modo Usuario" else "Modo Administrador", color = Color(0xFF9FFFE0), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    TextButton(onClick = onSwitchMode) {
                        Text(if (cajumaMode == "infantil") "Modo adulto" else "Modo infantil", color = Color.White, fontSize = 11.sp)
                    }
                    IconButton(onClick = onTakePhoto, enabled = !busy) {
                        Icon(Icons.Outlined.PhotoCamera, "Hacer foto", tint = Color.White)
                    }
                    IconButton(onClick = { searchVisible = !searchVisible; if (!searchVisible) searchText = "" }) {
                        Icon(Icons.Outlined.Search, "Buscar", tint = Color.White)
                    }
                    Box {
                        Box(Modifier.padding(end = 4.dp).size(38.dp).clip(CircleShape)
                            .background(Color(0xFFFF6B6B)).clickable { onOpenSettings() }.shadow(3.dp, CircleShape),
                            contentAlignment = Alignment.Center) {
                            Text(currentProfile?.displayName?.trim()?.take(1)?.uppercase() ?: "C",
                                color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                            if (!currentProfile?.avatarUrl.isNullOrBlank()) {
                                AsyncImage(currentProfile!!.avatarUrl, "Mi perfil", Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
                            }
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(text = { Text("Ajustes") },
                                onClick = { menuOpen = false; onOpenSettings() },
                                leadingIcon = { Icon(Icons.Default.Person, null) })
                            DropdownMenuItem(text = { Text("Actualizar chats") },
                                onClick = { menuOpen = false; onRefresh() },
                                leadingIcon = { Icon(Icons.Default.Refresh, null) })
                            DropdownMenuItem(text = { Text("Cerrar sesión") },
                                onClick = { menuOpen = false; onSignOut() },
                                leadingIcon = { Icon(Icons.Default.Person, null) })
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        floatingActionButton = {
            if (selectedTab == 0) FloatingActionButton(
                onClick = onNewChat, containerColor = if (childMode) Color(0xFFF7A9D0) else Color(0xFF145E6E), contentColor = Color.White
            ) { Icon(Icons.Rounded.AddComment, "Nuevo mensaje", modifier = Modifier.size(if (childMode) 30.dp else 24.dp)) }
        },
        snackbarHost = {
            SnackbarHost(snackbar) { data ->
                Snackbar(snackbarData = data, containerColor = Color(0xFF183B43), contentColor = Color.White)
            }
        }
    ) { padding ->
        Row(Modifier.fillMaxSize().padding(padding).background(bg)) {
            CajumaSidebar(
                profile = currentProfile,
                selectedTab = selectedTab,
                childMode = childMode,
                onTabSelected = onTabSelected,
                onOpenSettings = onOpenSettings,
                onToggleTheme = {
                    val prefs = homeContext.getSharedPreferences("cajuma_preferences", 0)
                    val next = if (prefs.getString("app_theme", "Modo Claro") == "Modo Oscuro") "Modo Claro" else "Modo Oscuro"
                    prefs.edit().putString("app_theme", next).apply()
                    (homeContext as? Activity)?.recreate()
                },
                onSwitchMode = onSwitchMode
            )
            Column(Modifier.weight(1f).fillMaxHeight().background(bg)) {
            if (searchVisible && selectedTab == 0) {
                OutlinedTextField(
                    value = searchText, onValueChange = { searchText = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                    placeholder = { Text("Buscar una conversación", color = if (isDarkTheme) Color(0xFF9AADC1) else Color(0xFF64748B)) }, singleLine = true,
                    leadingIcon = { Icon(Icons.Outlined.Search, null, tint = teal) }
                )
            }
            when (selectedTab) {
                5 -> CajumaDiscoverScreen(onOpenKidsZone = { cajumaKidsVipOpen = true }, onOpenFamily = { onTabSelected(0) })
                0 -> Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
                    Spacer(Modifier.height(10.dp))
                    Text("ESTADOS", color = ink, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                        item(key = "add-memory") {
                            Column(Modifier.width(96.dp).clickable(enabled = !busy) { composeStory = true }, horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(width = 96.dp, height = 76.dp).clip(RoundedCornerShape(16.dp))
                                    .background(Brush.linearGradient(listOf(Color(0xFFFF8A65), Color(0xFFFFB74D), Color(0xFF1E8296)))),
                                    contentAlignment = Alignment.Center) {
                                    Icon(Icons.Outlined.PhotoLibrary, null, tint = Color.White, modifier = Modifier.size(30.dp))
                                    Box(Modifier.align(Alignment.BottomEnd).padding(5.dp).size(23.dp)
                                        .background(Color(0xFFFF6B6B), CircleShape), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Add, "Subir foto", tint = Color.White, modifier = Modifier.size(16.dp))
                                    }
                                }
                                Text("+ Añadir", color = Color(0xFFE56B4D), fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                        items(
                            stories.groupBy { it.userId.ifBlank { it.ownerName } }.values
                                .map { userStories -> userStories.sortedBy { it.createdAt } },
                            key = { userStories -> "story-user-" + userStories.first().userId.ifBlank { userStories.first().ownerName } }
                        ) { userStories ->
                            val story = userStories.last()
                            Column(Modifier.width(82.dp).clickable { storyQueue = userStories; storyToView = userStories.first(); }, horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(70.dp).clip(CircleShape)
                                    .background(Brush.sweepGradient(listOf(Color(0xFFFF6B6B), Color(0xFFFFB74D), Color(0xFF1E8296), Color(0xFFFF6B6B)))).padding(3.dp), contentAlignment = Alignment.Center) {
                                    Box(Modifier.fillMaxSize().clip(CircleShape).background(panel), contentAlignment = Alignment.Center) {
                                        if (story.type == "image" && story.imageUrl.isNotBlank()) AsyncImage(story.imageUrl, story.ownerName, Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
                                        else Text(story.body, color = teal, maxLines = 3, fontSize = 9.sp)
                                    }
                                    if (userStories.size > 1) Box(Modifier.align(Alignment.BottomEnd).size(20.dp).background(teal, CircleShape),
                                        contentAlignment = Alignment.Center) { Text(userStories.size.toString(), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                                }
                                Text(story.ownerName, color = ink, fontSize = 10.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        items(galleryImages, key = { it.id }) { media ->
                            Column(Modifier.width(96.dp).clickable { storyMedia = media }, horizontalAlignment = Alignment.CenterHorizontally) {
                                AsyncImage(model = media.url, contentDescription = media.fileName, contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(width = 96.dp, height = 76.dp).clip(RoundedCornerShape(12.dp)))
                                Text(media.ownerName.ifBlank { media.fileName.substringBefore("-") }, color = ink, fontSize = 11.sp, maxLines = 1)
                            }
                        }
                        if (galleryImages.isEmpty()) items(conversations.distinctBy { it.id }.take(8), key = { "chat-story-" + it.id }) { chat ->
                            Column(Modifier.width(96.dp).clickable { onOpenChat(chat.id) }, horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(width = 96.dp, height = 76.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF1B3548)), contentAlignment = Alignment.Center) {
                                    Text(chat.title.take(1).uppercase(), color = teal, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                                }
                                Text(chat.title, color = ink, fontSize = 11.sp, maxLines = 1)
                            }
                        }
                    }
                    Spacer(Modifier.height(15.dp))
                    Text("Conversaciones", color = ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Todos", "No leídos", "Familia").forEach { option ->
                            FilterChip(
                                selected = filter == option, onClick = { filter = option },
                                label = { Text(option, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = teal, selectedLabelColor = Color.White,
                                    containerColor = panel, labelColor = ink
                                )
                            )
                        }
                    }
                    if (visibleChats.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            if (filter == "Todos" && searchText.isBlank() && conversations.isEmpty()) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(28.dp)) {
                                    Box(Modifier.size(104.dp).background(Brush.linearGradient(listOf(Color(0xFFFFE0D2), Color(0xFFFFF0D5), Color(0xFFD9F0EC))), CircleShape),
                                        contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.ChatBubbleOutline, null, tint = Color(0xFF145E6E), modifier = Modifier.size(46.dp))
                                        Box(Modifier.align(Alignment.TopEnd).size(28.dp).background(Color(0xFFFF6B6B), CircleShape),
                                            contentAlignment = Alignment.Center) { Text("♥", color = Color.White, fontSize = 14.sp) }
                                    }
                                    Spacer(Modifier.height(18.dp))
                                    Text("Todavía no tienes conversaciones", color = ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    Text("Empieza a compartir mensajes, fotos y momentos con los tuyos.",
                                        color = muted, fontSize = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        modifier = Modifier.padding(top = 7.dp))
                                    Spacer(Modifier.height(14.dp))
                                    Button(onClick = onNewChat, shape = RoundedCornerShape(24.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF6B6B))) {
                                        Icon(Icons.Rounded.AddComment, null)
                                        Spacer(Modifier.width(7.dp))
                                        Text("Hablar con mi familia", fontWeight = FontWeight.Bold)
                                    }
                                }
                            } else Text(when {
                                filter == "No leídos" -> "No hay chats marcados como no leídos"
                                searchText.isNotBlank() -> "No encontramos esa conversación"
                                else -> "No hay conversaciones en esta sección"
                            }, color = muted)
                        }
                    } else LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 5.dp)) {
                        items(visibleChats, key = { it.id }) { chat ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).animateContentSize().shadow(2.dp, RoundedCornerShape(18.dp))
                                .background(panel, RoundedCornerShape(18.dp))
                                .combinedClickable(
                                    onClick = { onOpenChat(chat.id) },
                                    onLongClick = { selectedChatMenu = chat }
                                ).padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(46.dp).clip(CircleShape).background(cajumaAvatarColor(chat.title)), contentAlignment = Alignment.Center) {
                                    Text(chat.title.trim().take(1).uppercase().ifBlank { "C" },
                                        color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                                    if (chat.avatarUrl.isNotBlank()) AsyncImage(model = chat.avatarUrl, contentDescription = chat.title,
                                        Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
                                }
                                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                    Text(chat.title, color = ink, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (chat.subtitle.isNotBlank()) Text(chat.subtitle, color = muted, fontSize = 11.sp, maxLines = 1)
                                    Text(chat.lastMessage.ifBlank { if (chat.isGroup) "Grupo familiar" else "Toca para iniciar una conversación" },
                                        color = muted, fontSize = 12.sp, maxLines = 1)
                                }
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.Center) {
                                    Text(chat.lastMessageAt.substringAfter("T", "").take(5), color = muted, fontSize = 10.sp)
                                     if (chat.unreadCount > 0) {
                                         Surface(shape = CircleShape, color = Color(0xFF16865A), modifier = Modifier.padding(top = 4.dp)) {
                                             Text(if (chat.unreadCount > 99) "99+" else chat.unreadCount.toString(),
                                                 color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                                 modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                         }
                                     }
                                    if (chat.id in pinnedChatIds) {
                                        Text("Fijado", color = teal, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                Box {
                                    IconButton(onClick = { selectedChatMenu = chat }) { Icon(Icons.Outlined.MoreVert, "Opciones", tint = muted) }
                                    DropdownMenu(selectedChatMenu?.id == chat.id, onDismissRequest = { selectedChatMenu = null }) {
                                        DropdownMenuItem(
                                            text = { Text(if (chat.id in pinnedChatIds) "Desfijar arriba" else "Fijar arriba") },
                                            onClick = {
                                                val updated = pinnedChatIds.toMutableSet()
                                                if (!updated.add(chat.id)) updated.remove(chat.id)
                                                pinnedChatIds = updated
                                                pinnedPrefs.edit().putStringSet("pinned_chat_ids", updated).apply()
                                                selectedChatMenu = null
                                            },
                                            leadingIcon = { Icon(Icons.Outlined.MoreVert, null) }
                                        )
                                        DropdownMenuItem(text = { Text("Eliminar conversación") },
                                            onClick = { selectedChatMenu = null; confirmDelete = chat },
                                            leadingIcon = { Icon(Icons.Default.Delete, null) })
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Text("Recuerdos", color = ink, fontSize = if (childMode) 27.sp else 23.sp, fontWeight = FontWeight.Bold)
                    Text("Los momentos de la familia, siempre cerca.", color = muted, fontSize = 13.sp)
                    Spacer(Modifier.height(12.dp))
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = if (childMode) Color(0xFFFFE5D9) else Color(0xFFE5F2F2))) {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Text("Guarda un momento especial", color = ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("Comparte una foto para que todos puedan verla en Recuerdos.", color = muted, fontSize = 12.sp,
                                modifier = Modifier.padding(top = 3.dp, bottom = 10.dp))
                            Button(onClick = onAddMemory, enabled = !busy, modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = if (childMode) Color(0xFFFF8066) else teal)) {
                                Icon(Icons.Default.AddPhotoAlternate, null); Spacer(Modifier.width(8.dp))
                                Text("+ Subir nuevo recuerdo", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(onClick = onTakePhoto, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Outlined.PhotoCamera, null); Spacer(Modifier.width(8.dp))
                                Text("Hacer una foto con la cámara")
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (galleryImages.isEmpty() && stories.none { it.type == "image" && it.imageUrl.isNotBlank() }) {
                        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Text("Todavía no hay fotos compartidas. Sube el primer recuerdo de la familia.",
                                color = muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                    } else LazyVerticalGrid(columns = GridCells.Fixed(2), modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(stories.filter { it.type == "image" && it.imageUrl.isNotBlank() }, key = { "memory-story-" + it.id }) { story ->
                            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                                Column {
                                    Box(Modifier.fillMaxWidth().height(if (childMode) 180.dp else 150.dp).clickable { storyToView = story }) {
                                        AsyncImage(model = story.imageUrl, contentDescription = story.ownerName,
                                            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        Text(if ("story:${story.id}" in likedMemoryIds) "♥" else "♡", color = Color(0xFFE85D75), fontSize = 27.sp,
                                            modifier = Modifier.align(Alignment.TopEnd).clickable { onToggleMemoryLike("story", story.id) }.padding(8.dp))
                                        Text((memoryLikeCounts["story:${story.id}"] ?: 0).toString(), color = Color.White, fontSize = 11.sp, modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp))
                                    }
                                    Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                        Text(story.ownerName.ifBlank { "Familiar" }, color = ink, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(story.createdAt.take(10), color = muted, fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                        items(galleryImages, key = { it.id }) { media ->
                            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                                Column {
                                    Box(Modifier.fillMaxWidth().height(150.dp).clickable { storyMedia = media }) {
                                        AsyncImage(model = media.url, contentDescription = media.fileName,
                                            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        Text(if ("media:${media.id}" in likedMemoryIds) "♥" else "♡", color = Color(0xFFE85D75), fontSize = 27.sp,
                                            modifier = Modifier.align(Alignment.TopEnd).clickable { onToggleMemoryLike("media", media.id) }.padding(8.dp))
                                        Text((memoryLikeCounts["media:${media.id}"] ?: 0).toString(), color = Color.White, fontSize = 11.sp, modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp))
                                    }
                                    Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                        Text(media.ownerName.ifBlank { "Familiar" }, color = ink, fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(media.createdAt.take(10), color = muted, fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> Column(Modifier.fillMaxSize().padding(20.dp)) {
                    Text("Llamadas", color = ink, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    LazyColumn {
                        items(conversations, key = { it.id }) { chat ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).background(panel,
                                RoundedCornerShape(14.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(chat.title, color = ink, modifier = Modifier.weight(1f))
                                IconButton(onClick = { onOpenChat(chat.id) }) { Icon(Icons.Outlined.Call, "Abrir llamada", tint = teal) }
                            }
                        }
                    }
                }
                else -> Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Text("Mi familia", color = ink, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text("Mantén a los tuyos siempre cerca.", color = muted, fontSize = 13.sp)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = searchText, onValueChange = { searchText = it }, modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Teléfono, correo o @usuario", color = Color(0xFF64748B)) }, singleLine = true,
                        leadingIcon = { Icon(Icons.Outlined.Search, null, tint = teal) },
                        trailingIcon = {
                            IconButton(onClick = { onSearchDirectory(searchText) }, enabled = searchText.trim().isNotBlank() && !busy) {
                                Icon(Icons.Default.Search, "Buscar en CAJUMA", tint = teal)
                            }
                        }, shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color(0xFF0F172A), unfocusedTextColor = Color(0xFF0F172A),
                            focusedPlaceholderColor = Color(0xFF64748B), unfocusedPlaceholderColor = Color(0xFF64748B),
                            focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
                            focusedBorderColor = teal, unfocusedBorderColor = Color(0xFFDCE5E6))
                    )
                    Spacer(Modifier.height(8.dp))
                    if (directoryResults.isNotEmpty()) {
                        Text("Cuentas encontradas", color = teal, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 5.dp))
                        directoryResults.forEach { result ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(result.displayName, color = ink, fontWeight = FontWeight.SemiBold)
                                    Text("@${result.username}", color = muted, fontSize = 12.sp)
                                }
                                if (familyMembers.any { it.id == result.id }) {
                                    TextButton(onClick = { onFamilyChat(result) }, enabled = !busy) { Text("Abrir chat") }
                                } else {
                                    TextButton(onClick = { onSendContactRequest(result) }, enabled = !busy) { Text("Enviar solicitud de contacto") }
                                }
                            }
                        }
                    }
                    OutlinedButton(onClick = onSyncDeviceContacts, enabled = !contactsSyncing && !busy,
                        modifier = Modifier.fillMaxWidth()) {
                        Text(if (contactsSyncing) "Sincronizando agenda..." else "Sincronizar agenda del teléfono")
                    }
                    if (matchedDeviceContacts.isNotEmpty()) {
                        Text("Ya están en CAJUMA", color = teal, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 7.dp))
                        matchedDeviceContacts.forEach { match ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(match.contact.name, color = ink, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text("@${match.profile.username}", color = muted, fontSize = 11.sp)
                                }
                                if (familyMembers.any { it.id == match.profile.id }) {
                                    TextButton(onClick = { onFamilyChat(match.profile) }, enabled = !busy) { Text("Abrir chat") }
                                } else {
                                    TextButton(onClick = { onSendContactRequest(match.profile) }, enabled = !busy) { Text("Enviar solicitud de contacto") }
                                }
                            }
                        }
                    }
                    if (unmatchedDeviceContacts.isNotEmpty()) {
                        Text("Invitar a CAJUMA", color = teal, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 7.dp))
                        unmatchedDeviceContacts.forEach { contact ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(contact.name, color = ink, fontSize = 13.sp)
                                    Text(contact.phones.firstOrNull() ?: contact.emails.firstOrNull().orEmpty(), color = muted, fontSize = 10.sp, maxLines = 1)
                                }
                                TextButton(onClick = { onInviteDeviceContact(contact) }) { Text("Invitar") }
                                TextButton(onClick = { onCopyDeviceContactInvitation(contact) }) { Text("Copiar invitación") }
                            }
                        }
                    }
                    val filteredFamily = familyMembers.filter {
                        searchText.isBlank() || it.displayName.contains(searchText, true) || it.username.contains(searchText.removePrefix("@"), true)
                    }
                    if (filteredFamily.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(if (familyMembers.isEmpty()) "Todavía no hay familiares registrados." else "No se encontraron familiares.",
                                color = muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                    } else LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        items(filteredFamily, key = { it.id }) { member ->
                            Row(Modifier.fillMaxWidth().background(panel).padding(vertical = 10.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(50.dp).clip(CircleShape)
                                    .background(cajumaAvatarColor(member.displayName)), contentAlignment = Alignment.Center) {
                                    Text(member.displayName.trim().take(1).uppercase().ifBlank { "C" },
                                        color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                                    if (member.avatarUrl.isNotBlank()) AsyncImage(member.avatarUrl, member.displayName,
                                        Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
                                }
                                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                    Text(member.displayName, color = ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(7.dp).background(Color(0xFF2EAD65), CircleShape))
                                        Text("Miembro de CAJUMA", color = muted, fontSize = 11.sp, modifier = Modifier.padding(start = 5.dp))
                                    }
                                }
                                IconButton(onClick = { onFamilyCall(member, true) }, modifier = Modifier.size(38.dp).background(Color(0xFFE7F1F2), CircleShape)) {
                                    Icon(Icons.Default.Call, "Llamar a ${member.displayName}", tint = teal, modifier = Modifier.size(19.dp))
                                }
                                Spacer(Modifier.width(5.dp))
                                IconButton(onClick = { onFamilyCall(member, false) }, modifier = Modifier.size(38.dp).background(Color(0xFFE7F1F2), CircleShape)) {
                                    Icon(Icons.Default.Videocam, "Videollamar a ${member.displayName}", tint = teal, modifier = Modifier.size(19.dp))
                                }
                                Spacer(Modifier.width(5.dp))
                                IconButton(onClick = { onFamilyChat(member) }, modifier = Modifier.size(38.dp).background(Color(0xFFE7F1F2), CircleShape)) {
                                    Icon(Icons.Default.ChatBubbleOutline, "Abrir chat con ${member.displayName}", tint = teal, modifier = Modifier.size(19.dp))
                                }
                            }
                            Divider(color = Color(0xFFF0F3F3), thickness = 1.dp)
                        }
                    }
                }
            }
        }

    if (cajumaKidsVipOpen) {
        Dialog(onDismissRequest = { cajumaKidsVipOpen = false }, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            CajumaKidsZoneVipScreen(api = api, onBack = { cajumaKidsVipOpen = false })
        }
    }

    if (composeStory) {
        Dialog(onDismissRequest = { composeStory = false }) {
            val colors = listOf(Color(0xFF145E6E), Color(0xFF673AB7), Color(0xFFAD4B67), Color(0xFF245B45), Color(0xFF263238))
            Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(22.dp)).padding(16.dp)) {
                Text("Crear un estado", color = ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("¿Qué quieres compartir?", color = muted, fontSize = 12.sp)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(listOf("En familia ❤️", "De paseo", "Feliz", "Tranquilo", "Agradecido")) { mood ->
                        FilterChip(
                            selected = storyMood == mood,
                            onClick = { storyMood = mood },
                            label = { Text(mood, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFFFFE1D2),
                                selectedLabelColor = Color(0xFF9A4934)
                            )
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(16.dp)).background(colors[storyColor]), contentAlignment = Alignment.Center) {
                    OutlinedTextField(value = storyDraft, onValueChange = { storyDraft = it }, placeholder = { Text("Escribe tu frase", color = Color.White.copy(alpha=.8f)) },
                        textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold),
                        modifier = Modifier.fillMaxWidth().padding(8.dp), maxLines = 4,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    colors.forEachIndexed { index, color -> Box(Modifier.padding(7.dp).size(27.dp).clip(CircleShape).background(color)
                        .clickable { storyColor = index }.then(if (storyColor == index) Modifier.border(2.dp, ink, CircleShape) else Modifier)) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { composeStory = false; onAddMemory() }, modifier = Modifier.weight(1f)) { Text("Galería") }
                    OutlinedButton(onClick = { composeStory = false; onTakePhoto() }, modifier = Modifier.weight(1f)) { Text("Hacer foto") }
                    Button(onClick = { onCreateTextStory("$storyMood\n\n$storyDraft", storyColor); storyDraft = ""; composeStory = false },
                        enabled = storyDraft.isNotBlank(), modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = teal)) { Text("Texto") }
                }
            }
        }
    }
    storyToView?.let { story ->
        val progress = remember(story.id) { Animatable(0f) }
        androidx.compose.runtime.LaunchedEffect(story.id) {
            progress.animateTo(1f, animationSpec = tween(5000))
            val currentIndex = storyQueue.indexOfFirst { it.id == story.id }
            if (currentIndex >= 0 && currentIndex < storyQueue.lastIndex) storyToView = storyQueue[currentIndex + 1]
            else { storyToView = null; storyQueue = emptyList() }
        }
        Dialog(onDismissRequest = { storyToView = null }, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                if (story.type == "image" && story.imageUrl.isNotBlank()) AsyncImage(story.imageUrl, story.ownerName, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                else Box(Modifier.fillMaxSize().background(listOf(Color(0xFF145E6E), Color(0xFF673AB7), Color(0xFFAD4B67), Color(0xFF245B45), Color(0xFF263238))[story.backgroundIndex.coerceIn(0,4)]), contentAlignment = Alignment.Center) {
                    Text(story.body, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(24.dp))
                }
                Column(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(12.dp)) {
                    LinearProgressIndicator(progress = { progress.value }, modifier = Modifier.fillMaxWidth().height(3.dp), color = Color.White, trackColor = Color.Gray)
                    Text(story.ownerName, color = Color.White, modifier = Modifier.padding(top = 10.dp))
                }
                Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                        items(listOf("❤️", "😂", "😍", "👏", "🤗", "🎉")) { reaction ->
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = .18f),
                                modifier = Modifier.clickable {
                                    onReplyStory(story, reaction)
                                    storyToView = null
                                }
                            ) { Text(reaction, fontSize = 23.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = storyReply, onValueChange = { storyReply = it }, modifier = Modifier.weight(1f),
                        placeholder = { Text("Responder al estado…") }, singleLine = true, shape = CircleShape,
                        colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.White, unfocusedContainerColor = Color.White))
                    IconButton(onClick = {
                        val reply = storyReply.trim()
                        if (reply.isNotBlank()) { onReplyStory(story, reply); storyReply = ""; storyToView = null }
                    }, enabled = storyReply.isNotBlank()) { Icon(Icons.Default.Send, "Enviar respuesta", tint = Color.White) }
                    }
                }
                Text("×", color = Color.White, fontSize = 32.sp, modifier = Modifier.align(Alignment.TopEnd).clickable { storyToView = null }.padding(12.dp))
            }
        }
    }

    storyMedia?.let { media ->
        val storyProgress = remember(media.id) { Animatable(0f) }
        androidx.compose.runtime.LaunchedEffect(media.id) {
            storyProgress.animateTo(1f, animationSpec = tween(durationMillis = 5000))
            if (storyMedia?.id == media.id) storyMedia = null
        }
        Dialog(onDismissRequest = { storyMedia = null }) {
            Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                AsyncImage(model = media.url, contentDescription = media.fileName,
                    contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().fillMaxHeight(.88f))
                Column(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp)) {
                    LinearProgressIndicator(
                        progress = { storyProgress.value }, modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape),
                        color = Color.White, trackColor = Color.White.copy(alpha = .35f)
                    )
                    Text(media.ownerName.ifBlank { "Recuerdo" }, color = Color.White, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 12.dp))
                }
                Text("×", color = Color.White, fontSize = 30.sp, modifier = Modifier.align(Alignment.TopEnd)
                    .clickable { storyMedia = null }.padding(12.dp))
            }
        }
    }

    if (showCajumaAssistant && !childMode) {
        CajumaAssistantDialog(
            messages = assistantMessages,
            loading = assistantLoading,
            darkTheme = isDarkTheme,
            onSend = ::sendAssistantMessage,
            onDismiss = { showCajumaAssistant = false }
        )
    }

    confirmDelete?.let { chat ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Eliminar conversación", color = ink) },
            text = { Text("Se quitará de tu lista. La otra persona conservará su copia del chat.", color = muted) },
            confirmButton = { TextButton(onClick = { confirmDelete = null; onDeleteConversation(chat) }) {
                Text("Eliminar", color = Color(0xFFB3261E))
            } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancelar", color = teal) } },
            containerColor = Color.White
        )
    }
}

}

}

@Composable
private fun CajumaWallpaperCanvas(modifier: Modifier = Modifier, dark: Boolean = false) {
    Canvas(modifier) {
        val ink = if (dark) Color(0xFFB8D2DD).copy(alpha = 0.045f) else Color(0xFF527080).copy(alpha = 0.045f)
        val stepX = 92.dp.toPx()
        val stepY = 84.dp.toPx()
        var row = 0
        var y = 34.dp.toPx()
        while (y < size.height) {
            var x = (if (row % 2 == 0) 30.dp else 72.dp).toPx()
            while (x < size.width) {
                when ((row + (x / stepX).toInt()) % 4) {
                    0 -> {
                        drawCircle(ink, 5.dp.toPx(), Offset(x, y))
                        drawCircle(ink, 2.dp.toPx(), Offset(x + 10.dp.toPx(), y + 5.dp.toPx()))
                    }
                    1 -> {
                        val radius = 6.dp.toPx()
                        drawLine(ink, Offset(x - radius, y), Offset(x + radius, y), 1.2.dp.toPx())
                        drawLine(ink, Offset(x, y - radius), Offset(x, y + radius), 1.2.dp.toPx())
                        drawLine(ink, Offset(x - radius * .7f, y - radius * .7f), Offset(x + radius * .7f, y + radius * .7f), 1.dp.toPx())
                        drawLine(ink, Offset(x - radius * .7f, y + radius * .7f), Offset(x + radius * .7f, y - radius * .7f), 1.dp.toPx())
                    }
                    2 -> {
                        drawCircle(ink, 4.dp.toPx(), Offset(x - 3.dp.toPx(), y - 2.dp.toPx()))
                        drawCircle(ink, 4.dp.toPx(), Offset(x + 3.dp.toPx(), y - 2.dp.toPx()))
                        drawLine(ink, Offset(x - 6.dp.toPx(), y), Offset(x, y + 7.dp.toPx()), 1.4.dp.toPx())
                        drawLine(ink, Offset(x + 6.dp.toPx(), y), Offset(x, y + 7.dp.toPx()), 1.4.dp.toPx())
                    }
                    else -> {
                        drawCircle(ink, 2.5.dp.toPx(), Offset(x - 3.dp.toPx(), y + 4.dp.toPx()))
                        drawLine(ink, Offset(x - 1.dp.toPx(), y + 4.dp.toPx()), Offset(x - 1.dp.toPx(), y - 8.dp.toPx()), 1.3.dp.toPx())
                        drawLine(ink, Offset(x - 1.dp.toPx(), y - 8.dp.toPx()), Offset(x + 7.dp.toPx(), y - 5.dp.toPx()), 1.3.dp.toPx())
                    }
                }
                x += stepX
            }
            y += stepY
            row++
        }
    }
}

@Composable
private fun CajumaSidebar(
    profile: CajumaProfile?,
    selectedTab: Int,
    childMode: Boolean,
    onTabSelected: (Int) -> Unit,
    onOpenSettings: () -> Unit,
    onToggleTheme: () -> Unit,
    onSwitchMode: () -> Unit
) {
    val railBg = if (childMode) Color(0xFFFFE8F0) else Color(0xFF0D1B2A)
    val active = if (childMode) Color(0xFFB34F86) else Color(0xFF36A9F5)
    val inactive = if (childMode) Color(0xFF815E79) else Color(0xFF9AADC1)
    val context = LocalContext.current
    var darkTheme by remember { mutableStateOf(context.getSharedPreferences("cajuma_preferences", 0).getString("app_theme", "Modo Claro") == "Modo Oscuro") }
    val name = profile?.displayName?.ifBlank { "Mi perfil" } ?: "Mi perfil"
    Column(
        Modifier.width(60.dp).fillMaxHeight().background(railBg).padding(horizontal = 3.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(active), contentAlignment = Alignment.Center) {
            Text(name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
            if (!profile?.avatarUrl.isNullOrBlank()) AsyncImage(profile!!.avatarUrl, "Mi avatar", Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
            Box(Modifier.align(Alignment.BottomEnd).size(11.dp).clip(CircleShape).background(Color(0xFF35C46A)).border(1.dp, railBg, CircleShape))
        }
        Text(name, color = if (childMode) Color(0xFF713D69) else Color.White, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text("En línea", color = Color(0xFF35C46A), fontSize = 8.sp)
        Spacer(Modifier.height(18.dp))
        val entries = listOf(
            Triple("Chats", 0, Icons.Outlined.ChatBubble),
            Triple("Llamadas", 2, Icons.Outlined.Call),
            Triple("Estados", 1, Icons.Outlined.PhotoLibrary),
            Triple("Contactos", 3, Icons.Outlined.Groups),
            Triple("Descubrir", 5, Icons.Default.Search),
            Triple("Ajustes", 4, Icons.Default.Person)
        )
        entries.forEach { (label, tab, icon) ->
            val selected = if (tab == 4) false else selectedTab == tab
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (selected) active.copy(alpha = .20f) else Color.Transparent)
                    .clickable { if (tab == 4) onOpenSettings() else onTabSelected(tab) }.padding(vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(icon, label, tint = if (selected) active else inactive, modifier = Modifier.size(22.dp))
                Text(label, color = if (selected) active else inactive, fontSize = 10.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip)
            }
        }
        Spacer(Modifier.weight(1f))
        Text("Modo oscuro", color = inactive, fontSize = 8.sp, maxLines = 1)
        Switch(
            checked = darkTheme,
            onCheckedChange = { darkTheme = it; onToggleTheme() },
            modifier = Modifier.height(30.dp).width(48.dp).graphicsLayer(scaleX = 0.78f, scaleY = 0.78f),
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = active)
        )
        Spacer(Modifier.height(8.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onSwitchMode).padding(vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("🧒", fontSize = 16.sp)
            Text("Modo Infantil", color = inactive, fontSize = 10.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
    }
}
