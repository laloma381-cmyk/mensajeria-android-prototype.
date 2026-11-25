package com.proyecto.mensajeria

import android.app.Activity
import android.Manifest
import java.io.File
import androidx.core.content.FileProvider
import android.app.AlertDialog as NativeAlertDialog
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.imageLoader
import kotlinx.coroutines.launch
import org.json.JSONObject

private val SettingsTeal = Color(0xFF36A9F5)
private val SettingsMuted = Color(0xFFB7C7D8)
private val SettingsInk = Color(0xFFFFFFFF)

private fun cleanRingtoneTitle(context: Context, uriValue: String): String {
    if (uriValue.isBlank()) return "Predeterminado"
    return runCatching {
        RingtoneManager.getRingtone(context, Uri.parse(uriValue))?.getTitle(context)
            ?.takeIf { it.isNotBlank() }
    }.getOrNull() ?: "Tono personalizado"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CajumaSettingsScreen(
    api: SupabaseApi,
    profile: CajumaProfile?,
    email: String,
    onBack: () -> Unit,
    onProfileUpdated: (CajumaProfile?) -> Unit,
    onSignOut: () -> Unit,
    onThemeChanged: () -> Unit,
    isAdmin: Boolean = false,
    onOpenAdmin: () -> Unit = {},
    familyMembers: List<CajumaProfile> = emptyList(),
    childStars: Int = 0,
    onChildStarsChanged: (Int) -> Unit = {},
    onRequestAdultMode: (String) -> Unit = {},
    onRequestChildMode: (String) -> Unit = {},
    parentVerificationMessage: String = "",
    parentVerificationBusy: Boolean = false,
    parentVerificationSucceeded: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("cajuma_preferences", Context.MODE_PRIVATE) }
    var name by remember(profile?.displayName) { mutableStateOf(profile?.displayName.orEmpty()) }
    var phone by remember(profile?.phone) { mutableStateOf(profile?.phone.orEmpty()) }
    var status by remember { mutableStateOf(prefs.getString("profile_status", "Disponible").orEmpty()) }
    var fontSize by remember { mutableStateOf(prefs.getString("chat_font_size", "Mediano").orEmpty()) }
    var wallpaper by remember { mutableStateOf(prefs.getString("chat_wallpaper", "Crema WhatsApp").orEmpty()) }
    var appTheme by remember { mutableStateOf(prefs.getString("app_theme", "Modo Claro").orEmpty()) }
    var childModeEnabled by remember { mutableStateOf(prefs.getString("cajuma_mode", prefs.getString("familink_mode", "adulto")) == "infantil") }
    var showAdultModeAuth by remember { mutableStateOf(false) }
    var adultAuthPurpose by remember { mutableStateOf("disable") }
    var adultModePassword by remember { mutableStateOf("") }
    var primaryFamilyId by remember { mutableStateOf(prefs.getString("cajuma_primary_family_contact", "").orEmpty()) }
    var goodnightStart by remember { mutableStateOf(prefs.getString("cajuma_goodnight_start", "20:30").orEmpty()) }
    var goodnightEnd by remember { mutableStateOf(prefs.getString("cajuma_goodnight_end", "07:00").orEmpty()) }
    var messageSound by remember { mutableStateOf(prefs.getBoolean("message_sound", true)) }
    var vibration by remember { mutableStateOf(prefs.getBoolean("vibration", true)) }
    var callSound by remember { mutableStateOf(prefs.getBoolean("call_sound", true)) }
    var readReceipts by remember { mutableStateOf(prefs.getBoolean("read_receipts", true)) }
    var lastSeen by remember { mutableStateOf(prefs.getBoolean("last_seen", true)) }
    var mobilePhotos by remember { mutableStateOf(prefs.getBoolean("mobile_photo_download", false)) }
    var messageTone by remember { mutableStateOf(prefs.getString("message_tone", "").orEmpty()) }
    var callTone by remember { mutableStateOf(prefs.getString("call_tone", "").orEmpty()) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var passwordDialog by remember { mutableStateOf(false) }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var confirmLogout by remember { mutableStateOf(false) }
    var confirmDeleteAccount by remember { mutableStateOf(false) }
    var confirmClearCache by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var profileUri by remember { mutableStateOf<Uri?>(null) }
    var avatarUrl by remember(profile?.avatarUrl) {
        mutableStateOf(profile?.avatarUrl?.takeIf { it.isNotBlank() } ?: prefs.getString("profile_avatar_url", "").orEmpty())
    }
    var showPhotoSource by remember { mutableStateOf(false) }
    var pendingProfileCameraUri by remember { mutableStateOf<Uri?>(null) }
    var blockedContactIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showBlockedContacts by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { runCatching { blockedContactIds = api.loadBlockedContacts() } }

    fun syncPreferences() {
        val values = JSONObject()
            .put("chat_font_size", fontSize).put("chat_wallpaper", wallpaper).put("app_theme", appTheme)
            .put("message_sound", messageSound).put("vibration", vibration).put("call_sound", callSound)
            .put("message_tone", messageTone).put("call_tone", callTone)
            .put("read_receipts", readReceipts).put("last_seen", lastSeen)
            .put("mobile_photo_download", mobilePhotos).put("profile_status", status)
        prefs.edit()
            .putString("chat_font_size", fontSize).putString("chat_wallpaper", wallpaper).putString("app_theme", appTheme)
            .putBoolean("message_sound", messageSound).putBoolean("vibration", vibration).putBoolean("call_sound", callSound)
            .putString("message_tone", messageTone).putString("call_tone", callTone)
            .putBoolean("read_receipts", readReceipts).putBoolean("last_seen", lastSeen)
            .putBoolean("mobile_photo_download", mobilePhotos).putString("profile_status", status).apply()
        scope.launch {
            runCatching { api.savePreferences(values) }
                .onFailure { notice = "Guardado en este teléfono. No se pudo sincronizar con Supabase: ${it.message}" }
        }
    }

    val profilePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) profileUri = uri
    }
    val profileCamera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        if (saved) profileUri = pendingProfileCameraUri
        else notice = "No se ha guardado ninguna fotografía."
    }
    val profileCameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val uri = pendingProfileCameraUri
        if (granted && uri != null) profileCamera.launch(uri)
        else if (!granted) notice = "Debes permitir el acceso a la cámara para hacer fotos."
    }
    fun takeProfilePhoto() {
        runCatching {
            val directory = File(context.cacheDir, "camera").apply { mkdirs() }
            val photo = File.createTempFile("cajuma_profile_", ".jpg", directory)
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photo)
        }.onSuccess { uri ->
            pendingProfileCameraUri = uri
            profileCameraPermission.launch(Manifest.permission.CAMERA)
        }.onFailure { notice = "No se pudo preparar la cámara: ${it.message ?: "error"}" }
    }
    val messageTonePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            messageTone = result.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)?.toString().orEmpty()
            syncPreferences()
        }
    }
    val callTonePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            callTone = result.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)?.toString().orEmpty()
            syncPreferences()
        }
    }

    if (showPhotoSource) {
        AlertDialog(
            onDismissRequest = { showPhotoSource = false },
            title = { Text("Cambiar foto de perfil") },
            text = { Text("¿Cómo quieres añadir tu fotografía?") },
            confirmButton = {
                TextButton(onClick = { showPhotoSource = false; takeProfilePhoto() }) { Text("Hacer foto con cámara") }
            },
            dismissButton = {
                TextButton(onClick = { showPhotoSource = false; profilePicker.launch("image/*") }) { Text("Elegir de la galería") }
            }
        )
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF0D1B2A))) {
        TopAppBar(
            title = { Text("Ajustes", color = Color.White, fontWeight = FontWeight.Bold) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Volver", tint = Color.White) } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF0D1B2A))
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1B263B)), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(104.dp).clip(CircleShape).background(SettingsTeal).clickable { showPhotoSource = true },
                        contentAlignment = Alignment.Center) {
                        val previewModel: Any? = profileUri ?: avatarUrl.takeIf { it.isNotBlank() }
                        if (previewModel != null) AsyncImage(model = previewModel, contentDescription = "Foto de perfil",
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape))
                        else Text(name.take(1).ifBlank { "C" }.uppercase(), color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Bold)
                        Box(Modifier.align(Alignment.BottomEnd).size(30.dp).clip(CircleShape).background(SettingsTeal),
                            contentAlignment = Alignment.Center) { Icon(Icons.Default.CameraAlt, "Cambiar foto", tint = Color.White, modifier = Modifier.size(17.dp)) }
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre visible") },
                        singleLine = true, modifier = Modifier.fillMaxWidth(), textStyle = androidx.compose.ui.text.TextStyle(color = Color.White), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedLabelColor = Color(0xFF72C7D5), unfocusedLabelColor = Color(0xFFB7C7D8), cursorColor = Color(0xFF72C7D5), focusedBorderColor = Color(0xFF36A9F5), unfocusedBorderColor = Color(0xFF60758D)))
                    OutlinedTextField(
                        value = "@${profile?.username.orEmpty()}", onValueChange = {}, readOnly = true,
                        label = { Text("Nombre de usuario") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = androidx.compose.ui.text.TextStyle(color = Color.White),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                            focusedLabelColor = Color(0xFF72C7D5), unfocusedLabelColor = Color(0xFFB7C7D8),
                            focusedBorderColor = Color(0xFF36A9F5), unfocusedBorderColor = Color(0xFF60758D)
                        )
                    )
                    OutlinedTextField(
                        value = email, onValueChange = {}, readOnly = true,
                        label = { Text("Correo electrónico") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = androidx.compose.ui.text.TextStyle(color = Color.White),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                            disabledTextColor = Color.White, focusedLabelColor = Color(0xFF72C7D5),
                            unfocusedLabelColor = Color(0xFFB7C7D8), cursorColor = Color(0xFF72C7D5),
                            focusedBorderColor = Color(0xFF36A9F5), unfocusedBorderColor = Color(0xFF60758D)
                        )
                    )
                    OutlinedTextField(
                        value = phone, onValueChange = { phone = it },
                        label = { Text("Número de teléfono") },
                        placeholder = { Text("+34 600 123 456", color = SettingsMuted) },
                        singleLine = true, modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone),
                        textStyle = androidx.compose.ui.text.TextStyle(color = Color.White),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                            focusedLabelColor = Color(0xFF72C7D5), unfocusedLabelColor = Color(0xFFB7C7D8),
                            cursorColor = Color(0xFF72C7D5), focusedBorderColor = Color(0xFF36A9F5),
                            unfocusedBorderColor = Color(0xFF60758D)
                        )
                    )
                    Text("Se guardará normalizado con prefijo internacional. Tu correo de acceso no cambia.",
                        color = SettingsMuted, fontSize = 11.sp)
                    OutlinedTextField(value = status, onValueChange = { status = it }, label = { Text("Estado / Info") },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(onClick = {
                        scope.launch {
                            busy = true
                            runCatching {
                                val savedAvatarUrl = profileUri?.let { api.uploadProfileImage(context, it) } ?: avatarUrl
                                api.updateProfile(name, status, phone, savedAvatarUrl.takeIf { it.isNotBlank() })
                                prefs.edit().putString("profile_status", status)
                                    .putString("profile_avatar_url", savedAvatarUrl).apply()
                                avatarUrl = savedAvatarUrl
                                val old = profile
                                onProfileUpdated(CajumaProfile(old?.id.orEmpty(), old?.username.orEmpty(),
                                    name.trim(), savedAvatarUrl, old?.email ?: email, phone.trim().takeIf { it.isNotBlank() }?.let(::normalizeCajumaPhone).orEmpty(), old?.isAdmin == true))
                                profileUri = null
                                notice = "Perfil actualizado correctamente."
                            }.onFailure { notice = it.message ?: "No se pudo actualizar el perfil." }
                            busy = false
                        }
                    }, enabled = !busy && name.isNotBlank(), modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF36A9F5), contentColor = Color.White)) { Text("Guardar perfil", color = Color.White) }
                }
            }

            CajumaVipPassCard(api = api)

            SettingsSection("Chats y apariencia", Icons.Default.Palette) {
                SettingsChoice("Tamaño de letra de los mensajes", fontSize, listOf("Pequeño", "Mediano", "Grande")) {
                    fontSize = it; syncPreferences()
                }
                SettingsChoice("Fondo de las conversaciones", wallpaper,
                    listOf("Crema WhatsApp", "Azul suave", "Verde menta", "Blanco puro")) {
                    wallpaper = it; syncPreferences()
                }
                SettingsChoice("Tema de la aplicación", appTheme, listOf("Modo Claro", "Modo Oscuro", "Automático")) {
                    appTheme = it; syncPreferences(); onThemeChanged()
                }
            }

            SettingsSection("Control parental CAJUMA", Icons.Default.Lock) {
                SettingsToggle("Perfil Infantil", childModeEnabled) { enabled ->
                    if (enabled) {
                        adultAuthPurpose = "enable"
                        adultModePassword = ""
                        showAdultModeAuth = true
                    } else {
                        adultAuthPurpose = "disable"
                        showAdultModeAuth = true
                    }
                }
                Text("Contactos Autorizados (Solo familia)", color = SettingsInk, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text("Solo aparecen contactos cuya solicitud familiar ya ha sido aceptada. No se pueden añadir cuentas desde esta lista.", color = SettingsMuted, fontSize = 11.sp)
                if (familyMembers.isEmpty()) {
                    Text("Todavía no hay familiares aprobados.", color = SettingsMuted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp))
                } else {
                    familyMembers.forEach { member ->
                        Row(Modifier.fillMaxWidth().clickable {
                            primaryFamilyId = member.id
                            prefs.edit().putString("cajuma_primary_family_contact", member.id).apply()
                            notice = "Contacto familiar principal actualizado."
                        }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(member.displayName.ifBlank { member.username }, color = SettingsInk, fontWeight = FontWeight.SemiBold)
                                Text(if (member.id == primaryFamilyId) "Familiar principal autorizado" else "Familiar aprobado", color = SettingsMuted, fontSize = 11.sp)
                            }
                            RadioButton(selected = member.id == primaryFamilyId, onClick = {
                                primaryFamilyId = member.id
                                prefs.edit().putString("cajuma_primary_family_contact", member.id).apply()
                                notice = "Contacto familiar principal actualizado."
                            })
                        }
                    }
                }
                Divider(color = Color(0xFF40536B))
                SettingsChoice("Horario Buenas Noches · inicio", goodnightStart,
                    listOf("19:30", "20:00", "20:30", "21:00", "21:30", "22:00")) {
                    goodnightStart = it; prefs.edit().putString("cajuma_goodnight_start", it).apply()
                }
                SettingsChoice("Horario Buenas Noches · fin", goodnightEnd,
                    listOf("06:00", "06:30", "07:00", "07:30", "08:00", "08:30")) {
                    goodnightEnd = it; prefs.edit().putString("cajuma_goodnight_end", it).apply()
                }
                Text("Recompensas (estrellas)", color = SettingsInk, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("⭐ $childStars", color = Color(0xFFFFD45C), fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    TextButton(onClick = { onChildStarsChanged(-1) }, enabled = childStars > 0) { Text("−") }
                    TextButton(onClick = { onChildStarsChanged(1) }, enabled = childStars < 999) { Text("+") }
                }
                Text("Las estrellas se guardan en este dispositivo y las gestiona el adulto responsable.", color = SettingsMuted, fontSize = 11.sp)
            }

            SettingsSection("Permisos de llamadas y segundo plano", Icons.Default.Notifications) {
                SettingsAction("Permitir actividad en segundo plano", "Evita que MIUI/HyperOS detenga CAJUMA") {
                    runCatching {
                        context.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${context.packageName}")))
                    }.onFailure { notice = "No se pudieron abrir los ajustes de la aplicación." }
                }
                SettingsAction("Optimización de batería", "Seleccionar «Sin restricciones» para CAJUMA") {
                    runCatching {
                        context.startActivity(Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:${context.packageName}")))
                    }.onFailure {
                        runCatching { context.startActivity(Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                            .onFailure { notice = "No se pudieron abrir los ajustes de batería." }
                    }
                }
                SettingsAction("Ventanas flotantes", "Permitir superposición para la pantalla de llamada") {
                    runCatching {
                        context.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")))
                    }.onFailure { notice = "No se pudieron abrir los ajustes de ventanas flotantes." }
                }
                SettingsAction("Notificaciones en pantalla completa", "Permitir avisos de llamada con el móvil bloqueado") {
                    runCatching {
                        if (Build.VERSION.SDK_INT >= 34) {
                            context.startActivity(Intent("android.settings.MANAGE_APP_USE_FULL_SCREEN_INTENT",
                                Uri.parse("package:${context.packageName}")))
                        } else {
                            context.startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName))
                        }
                    }.onFailure { notice = "No se pudieron abrir los ajustes de notificaciones." }
                }
            }

            SettingsSection("Notificaciones y tonos", Icons.Default.Notifications) {
                SettingsToggle("Sonido de mensajes", messageSound) { messageSound = it; syncPreferences() }
                SettingsToggle("Vibración", vibration) { vibration = it; syncPreferences() }
                SettingsToggle("Sonido de llamadas entrantes", callSound) { callSound = it; syncPreferences() }
                SettingsAction("Tono de notificación", cleanRingtoneTitle(context, messageTone)) {
                    messageTonePicker.launch(Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                        putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                        putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Tono de notificación")
                        putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(messageTone).takeIf { messageTone.isNotBlank() })
                    })
                }
                SettingsAction("Tono de llamada", cleanRingtoneTitle(context, callTone)) {
                    callTonePicker.launch(Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                        putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
                        putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Tono de llamada")
                        putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(callTone).takeIf { callTone.isNotBlank() })
                    })
                }
            }

            SettingsSection("Privacidad y seguridad", Icons.Default.Lock) {
                SettingsToggle("Confirmaciones de lectura (doble check)", readReceipts) { readReceipts = it; syncPreferences() }
                SettingsToggle("Mostrar última vez / En línea", lastSeen) { lastSeen = it; syncPreferences() }
                SettingsAction("Cambiar contraseña", "Actualizar contraseña") { passwordDialog = true }
            }

            SettingsSection("Datos y almacenamiento", Icons.Default.CleaningServices) {
                SettingsToggle("Descarga automática de fotos con datos móviles", mobilePhotos) { mobilePhotos = it; syncPreferences() }
                SettingsAction("Limpiar caché de imágenes", "Liberar espacio") { confirmClearCache = true }
            }

            SettingsSection("Acerca de CAJUMA", Icons.Default.Info) {
                SettingsValue("Aplicación", "CAJUMA")
                val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "No disponible" }
                SettingsValue("Versión", version)
            }

            SettingsSection("Cuenta", Icons.Default.Person) {
                SettingsValue("Correo electrónico", email)
                SettingsAction("Sesión actual", "Cuenta y dispositivo activos") { notice = "Sesión iniciada como " + email + " en " + android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL + ". Para cerrar de forma segura, usa «Cerrar sesión en este teléfono»." }
                SettingsAction("Eliminar mi cuenta y mis datos", "Borrado permanente de CAJUMA") { confirmDeleteAccount = true }
            }
            if (isAdmin || email.trim().equals("laloma381@gmail.com", ignoreCase = true)) {
                SettingsSection("Administración del propietario", Icons.Default.Lock) {
                    Button(onClick = onOpenAdmin, modifier = Modifier.fillMaxWidth().height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF36A9F5), contentColor = Color.White)) {
                        Text("Panel de Gestión (Dueño)", fontWeight = FontWeight.Bold)
                    }
                    Text("Acceso privado de la cuenta propietaria de CAJUMA.", color = SettingsMuted, fontSize = 11.sp)
                }
            }
            SettingsSection("Llamadas", Icons.Default.Notifications) {
                SettingsToggle("Sonido de llamadas", callSound) { callSound = it; syncPreferences() }
                SettingsValue("Videollamadas", "Jitsi · cajuma-")
            }
            SettingsSection("Estados", Icons.Default.Info) {
                SettingsValue("Visibilidad", "Solo contactos aceptados")
                SettingsValue("Duración", "24 horas")
            }
            SettingsSection("Idioma", Icons.Default.Info) {
                SettingsAction("Idioma de la aplicación", "Español · Cambiar idioma") { showLanguageDialog = true }
            }
            SettingsSection("Privacidad y seguridad", Icons.Default.Lock) {
                SettingsAction("Contactos bloqueados", "Bloquear o desbloquear familiares aceptados") { showBlockedContacts = true }
            }
            SettingsSection("Dispositivos y sesiones", Icons.Default.Lock) {
                SettingsValue("Dispositivo actual", android.os.Build.MODEL)
                SettingsAction("Cerrar sesión en este teléfono", "Salir de CAJUMA") { confirmLogout = true }
            }
            SettingsSection("Ayuda", Icons.Default.Info) {
                SettingsAction("Ayuda y preguntas frecuentes", "Preguntas sobre chats, contactos, privacidad y Modo Infantil") { showHelpDialog = true }
            }
            SettingsSection("Acerca de", Icons.Default.Info) {
                val packageInfo = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull() }
                SettingsValue("Nombre", "CAJUMA · Conectados siempre")
                SettingsValue("Versión instalada", packageInfo?.versionName ?: "No disponible")
                SettingsValue("Paquete Android", context.packageName)
                SettingsValue("Dispositivo", "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
                SettingsValue("Android", android.os.Build.VERSION.RELEASE ?: "No disponible")
            }

            Button(onClick = { confirmLogout = true }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB3261E)),
                modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Icon(Icons.Default.Logout, null); Spacer(Modifier.width(8.dp)); Text("Cerrar sesión", fontWeight = FontWeight.Bold)
            }
            if (notice.isNotBlank()) Text(notice, color = SettingsMuted, fontSize = 12.sp)
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }

    if (showLanguageDialog) AlertDialog(
        onDismissRequest = { showLanguageDialog = false },
        title = { Text("Idioma de CAJUMA") },
        text = { Text("Actualmente la interfaz de CAJUMA está disponible en español. La selección de otros idiomas se habilitará cuando estén traducidas todas las pantallas.") },
        confirmButton = { TextButton(onClick = { showLanguageDialog = false }) { Text("Entendido") } }
    )
    if (showHelpDialog) AlertDialog(
        onDismissRequest = { showHelpDialog = false },
        title = { Text("Ayuda y preguntas frecuentes") },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                Text("¿Cómo inicio un chat?\nAbre Nuevo chat, busca por teléfono, correo o @usuario y envía una solicitud privada. Cuando la otra persona la acepte, podrás conversar.", color = SettingsInk)
                Spacer(Modifier.height(10.dp))
                Text("¿Cómo sincronizo mis contactos?\nPulsa Sincronizar agenda del teléfono y concede el permiso de contactos. CAJUMA compara los datos mediante identificadores privados.", color = SettingsInk)
                Spacer(Modifier.height(10.dp))
                Text("¿Qué hace el Modo Infantil?\nLimita los chats a familiares con solicitud aceptada. Los cambios de adulto requieren verificación parental.", color = SettingsInk)
                Spacer(Modifier.height(10.dp))
                Text("¿Cómo recibo mensajes?\nPermite las notificaciones de CAJUMA y mantén conexión a Internet.", color = SettingsInk)
                Spacer(Modifier.height(10.dp))
                Text("¿Cómo cierro sesión?\nEn Dispositivos y sesiones, pulsa Cerrar sesión en este teléfono y confirma.", color = SettingsInk)
                Spacer(Modifier.height(10.dp))
                Text("CAJUMA no es un servicio de emergencias. En una situación urgente, contacta con los servicios de emergencia.", color = Color(0xFFFFB4A9))
            }
        },
        confirmButton = { TextButton(onClick = { showHelpDialog = false }) { Text("Cerrar") } }
    )

    LaunchedEffect(parentVerificationSucceeded) {
        if (parentVerificationSucceeded) {
            showAdultModeAuth = false
            adultModePassword = ""
        }
    }
    if (showAdultModeAuth) AlertDialog(
        onDismissRequest = { if (!parentVerificationBusy) { showAdultModeAuth = false; adultModePassword = "" } },
        title = { Text("Verificación de adulto") },
        text = {
            Column {
                Text(if (adultAuthPurpose == "enable")
                    "Verifica la contraseña de la cuenta adulta antes de activar el Perfil Infantil. Esto garantiza que el adulto podrá salir después."
                    else "Introduce la contraseña de la cuenta adulta para desactivar el Perfil Infantil.")
                if (parentVerificationMessage.isNotBlank()) Text(parentVerificationMessage, color = Color(0xFFB3261E), fontSize = 12.sp)
                OutlinedTextField(
                    value = adultModePassword,
                    onValueChange = { adultModePassword = it },
                    label = { Text("Contraseña de adulto") },
                    singleLine = true,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    enabled = !parentVerificationBusy
                )
            }
        },
        confirmButton = {
            TextButton(enabled = adultModePassword.isNotBlank() && !busy, onClick = {
                val password = adultModePassword
                if (adultAuthPurpose == "enable") onRequestChildMode(password) else onRequestAdultMode(password)
            }) { Text(if (adultAuthPurpose == "enable") "Verificar y activar" else "Verificar y desactivar") }
        },
        dismissButton = {
            TextButton(enabled = !parentVerificationBusy, onClick = { showAdultModeAuth = false; adultModePassword = "" }) { Text("Cancelar") }
        }
    )

    if (passwordDialog) AlertDialog(
        onDismissRequest = { passwordDialog = false },
        title = { Text("Cambiar contraseña") },
        text = {
            Column {
                OutlinedTextField(newPassword, { newPassword = it }, label = { Text("Nueva contraseña") }, singleLine = true)
                OutlinedTextField(confirmPassword, { confirmPassword = it }, label = { Text("Repetir contraseña") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                scope.launch {
                    if (newPassword.length < 8 || newPassword != confirmPassword) {
                        notice = "Usa al menos 8 caracteres y asegúrate de que ambas contraseñas coincidan."
                    } else runCatching {
                        api.updatePassword(newPassword)
                        notice = "Contraseña actualizada."
                        passwordDialog = false
                        newPassword = ""; confirmPassword = ""
                    }.onFailure { notice = it.message ?: "No se pudo cambiar la contraseña." }
                }
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = { passwordDialog = false }) { Text("Cancelar") } }
    )
    if (confirmClearCache) AlertDialog(
        onDismissRequest = { confirmClearCache = false },
        title = { Text("Limpiar caché de imágenes") },
        text = { Text("Se eliminarán archivos temporales de imágenes de este teléfono. Las fotos guardadas en tus conversaciones no se borrarán.") },
        confirmButton = { TextButton(onClick = {
            confirmClearCache = false
            runCatching {
                context.imageLoader.memoryCache?.clear()
                context.imageLoader.diskCache?.clear()
            }.onSuccess { notice = "Caché de imágenes de Coil limpiada." }
                .onFailure { notice = "No se pudo limpiar toda la caché: ${it.message}" }
        }) { Text("Limpiar", color = Color(0xFFB3261E)) } },
        dismissButton = { TextButton(onClick = { confirmClearCache = false }) { Text("Cancelar") } }
    )
    if (confirmDeleteAccount) AlertDialog(
        onDismissRequest = { confirmDeleteAccount = false },
        title = { Text("Eliminar mi cuenta y mis datos") },
        text = { Text("Esta acción es permanente. Se eliminará tu cuenta y los datos asociados. No podrás recuperar tus conversaciones ni tu perfil.") },
        confirmButton = { TextButton(enabled = !busy, onClick = {
            confirmDeleteAccount = false
            scope.launch {
                busy = true
                runCatching { api.deleteMyAccount() }
                    .onSuccess { notice = "Cuenta eliminada."; onSignOut() }
                    .onFailure { notice = it.message ?: "No se pudo eliminar la cuenta." }
                busy = false
            }
        }) { Text("Eliminar definitivamente", color = Color(0xFFB3261E)) } },
        dismissButton = { TextButton(onClick = { confirmDeleteAccount = false }) { Text("Cancelar") } }
    )
    if (confirmLogout) AlertDialog(
        onDismissRequest = { confirmLogout = false },
        title = { Text("Cerrar sesión") },
        text = { Text("¿Quieres salir de tu cuenta de CAJUMA en este teléfono?") },
        confirmButton = { TextButton(onClick = { confirmLogout = false; onSignOut() }) { Text("Cerrar sesión", color = Color(0xFFB3261E)) } },
        dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("Cancelar") } }
    )
    if (showBlockedContacts) AlertDialog(
        onDismissRequest = { showBlockedContacts = false },
        title = { Text("Contactos bloqueados") },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                if (familyMembers.isEmpty()) Text("No hay contactos familiares aceptados para gestionar.")
                familyMembers.forEach { member ->
                    val blocked = member.id in blockedContactIds
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(member.displayName.ifBlank { member.username })
                            Text(if (blocked) "Bloqueado" else "Permitido", color = SettingsMuted, fontSize = 11.sp)
                        }
                        TextButton(enabled = !busy, onClick = {
                            scope.launch {
                                busy = true
                                runCatching {
                                    if (blocked) api.unblockContact(member.id) else api.blockContact(member.id)
                                    blockedContactIds = api.loadBlockedContacts()
                                    notice = if (blocked) "Contacto desbloqueado." else "Contacto bloqueado."
                                }.onFailure { notice = it.message ?: "No se pudo actualizar el bloqueo." }
                                busy = false
                            }
                        }) { Text(if (blocked) "Desbloquear" else "Bloquear") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { showBlockedContacts = false }) { Text("Cerrar") } }
    )
}

@Composable
private fun SettingsSection(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1B263B)), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = SettingsTeal)
                Text(title, color = SettingsInk, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 9.dp))
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingsToggle(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = SettingsInk, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SettingsChoice(title: String, selected: String, options: List<String>, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(title, color = SettingsInk, fontSize = 13.sp)
        Box {
            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) {
                Text(selected, color = Color.White, modifier = Modifier.weight(1f)); Text("⌄", color = Color.White)
            }
            DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = { expanded = false; onSelect(option) }) }
            }
        }
    }
}

@Composable
private fun SettingsAction(title: String, detail: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(title, color = SettingsInk, fontSize = 14.sp); Text(detail, color = SettingsMuted, fontSize = 11.sp) }
        Text("›", color = Color(0xFF36A9F5), fontSize = 24.sp)
    }
}

@Composable
private fun SettingsValue(title: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = SettingsMuted, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(value, color = SettingsInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}
