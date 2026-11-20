package com.proyecto.mensajeria

import android.os.Bundle
import android.app.Activity
import java.net.URL
import org.jitsi.meet.sdk.JitsiMeetActivity
import org.jitsi.meet.sdk.JitsiMeetConferenceOptions
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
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
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import coil.compose.AsyncImage

private val Bg = Color(0xFF09131F)
private val Panel = Color(0xFF142536)
private val CardBg = Color(0xFF1B3043)
private val Mint = Color(0xFF55E2BD)
private val Muted = Color(0xFFA9BACB)
private val Txt = Color(0xFFF4F8FC)

private fun launchCajumaCall(context: Activity, conversation: CajumaConversation, audioOnly: Boolean) {
    val room = "cajuma-" + conversation.id.replace("-", "")
    val options = JitsiMeetConferenceOptions.Builder()
        .setServerURL(URL("https://meet.jit.si"))
        .setRoom(room)
        .setAudioOnly(audioOnly)
        .setAudioMuted(false)
        .setVideoMuted(audioOnly)
        .setFeatureFlag("welcomepage.enabled", false)
        .setConfigOverride("requireDisplayName", true)
        .build()
    JitsiMeetActivity.launch(context, options)
}

class MainActivity : ComponentActivity() {
    private var authCallback by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        authCallback = intent?.data
        window.statusBarColor = android.graphics.Color.rgb(9, 19, 31)
        window.navigationBarColor = android.graphics.Color.rgb(9, 19, 31)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Mint, onPrimary = Bg, background = Bg, surface = Panel, onSurface = Txt)) {
                CajumaApp(authCallback)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        authCallback = intent.data
    }
}

@Composable
private fun CajumaApp(authCallback: Uri?) {
    val context = LocalContext.current
    val api = remember { SupabaseApi(context, BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_ANON_KEY) }
    val scope = rememberCoroutineScope()
    var session by remember { mutableStateOf<CajumaUser?>(null) }
    var acceptedTerms by remember {
        mutableStateOf(context.getSharedPreferences("cajuma_preferences", 0).getBoolean("terms_accepted_v1", false))
    }
    var termsChecked by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<CajumaConversation?>(null) }
    val conversations = remember { mutableStateListOf<CajumaConversation>() }
    val messages = remember { mutableStateListOf<CajumaMessage>() }
    val sharedImages = remember { mutableStateListOf<CajumaMedia>() }
    val galleryImages = remember { mutableStateListOf<CajumaMedia>() }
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
    var newUsername by remember { mutableStateOf("") }
    var messageDraft by remember { mutableStateOf("") }
    var registerMode by remember { mutableStateOf(false) }
    var showNewChat by remember { mutableStateOf(false) }
    var homeTab by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }

    fun runTask(task: suspend () -> Unit) {
        scope.launch {
            busy = true
            notice = ""
            try { task() } catch (e: Exception) { notice = e.message ?: "No se pudo completar la operación." }
            finally { busy = false }
        }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val chat = selected
        if (uri != null && chat != null) runTask {
            api.uploadConversationImage(context, chat.id, uri)
            sharedImages.clear()
            sharedImages.addAll(api.loadConversationImages(chat.id))
            galleryImages.clear()
            galleryImages.addAll(api.loadAllConversationImages())
            notice = "Foto guardada en el chat y en Recuerdos compartidos."
        }
    }


    LaunchedEffect(Unit) {
        if (authCallback == null) {
            busy = true
            runCatching { api.restoreSavedSession() }
                .onSuccess { restored -> if (restored) session = api.user }
                .onFailure { notice = it.message ?: "No se pudo restaurar la sesión." }
            busy = false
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
        if (error != null) notice = "El enlace no es válido o ha caducado. Solicita uno nuevo desde CAJUMA."
        else if (access.isNotBlank()) {
            busy = true
            runCatching { api.restoreSession(access, refresh) }
                .onSuccess {
                    session = api.user
                    if (callbackType == "recovery") {
                        recoveryMode = true
                        notice = "Verifica el enlace y establece tu nueva contraseña."
                    } else notice = "Correo confirmado. Bienvenido a CAJUMA."
                }
                .onFailure { notice = it.message ?: "No se pudo validar el enlace. Solicita uno nuevo." }
            busy = false
        }
    }

    LaunchedEffect(session?.id) {
        if (session != null) {
            runCatching {
                conversations.clear()
                conversations.addAll(api.loadConversations())
                galleryImages.clear()
                galleryImages.addAll(api.loadAllConversationImages())
            }.onFailure { notice = it.message ?: "No se pudieron cargar los chats y recuerdos." }
        }
    }

    LaunchedEffect(session?.id, selected?.id) {
        val conversationId = selected?.id
        if (session != null && conversationId != null) {
            while (true) {
                runCatching {
                    val fresh = api.loadMessages(conversationId)
                    messages.clear()
                    messages.addAll(fresh)
                    val photos = api.loadConversationImages(conversationId)
                    sharedImages.clear()
                    sharedImages.addAll(photos)
                }.onFailure { notice = it.message ?: "No se pudieron actualizar los mensajes." }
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
                Text("Lee y acepta las condiciones para utilizar CAJUMA.", color = Muted, fontSize = 14.sp)
                Spacer(Modifier.height(18.dp))
                Text("Términos de uso", color = Mint, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(
                    "CAJUMA permite enviar mensajes y compartir contenido con otros usuarios. Debes utilizarla de forma legal y respetuosa, no enviar contenido ilícito, amenazante o que vulnere derechos de otras personas, y proteger tus credenciales. Eres responsable del contenido que compartes. No utilices la aplicación para emergencias. Las comunicaciones pueden depender de servicios externos y de la conexión a Internet.",
                    color = Txt, fontSize = 13.sp, lineHeight = 19.sp
                )
                Spacer(Modifier.height(12.dp))
                Text("Privacidad", color = Mint, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(
                    "Los datos de cuenta, mensajes y archivos se procesan mediante los servicios conectados a CAJUMA para prestar sus funciones. No compartas información sensible si no deseas que la reciban los participantes de la conversación. Puedes dejar de utilizar la aplicación cerrando sesión.",
                    color = Txt, fontSize = 13.sp, lineHeight = 19.sp
                )
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = termsChecked,
                        onCheckedChange = { termsChecked = it },
                        colors = CheckboxDefaults.colors(checkedColor = Mint, checkmarkColor = Bg, uncheckedColor = Muted)
                    )
                    Text("He leído y acepto los términos y condiciones.", color = Txt, fontSize = 13.sp)
                }
                Button(
                    onClick = {
                        context.getSharedPreferences("cajuma_preferences", 0)
                            .edit().putBoolean("terms_accepted_v1", true).apply()
                        acceptedTerms = true
                    },
                    enabled = termsChecked,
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
            Column(
                Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.size(76.dp).background(Mint.copy(alpha = .14f), RoundedCornerShape(24.dp)), contentAlignment = Alignment.Center) {
                    Text("C", color = Mint, fontSize = 42.sp, fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.height(18.dp))
                Text("CAJUMA", color = Mint, fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                Text("Mensajería real, entre personas", color = Txt, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(22.dp))
                if (registerMode) {
                    OutlinedTextField(displayName, { displayName = it }, Modifier.fillMaxWidth(), label = { Text("Nombre visible") }, singleLine = true)
                    OutlinedTextField(username, { username = it.trimStart('@') }, Modifier.fillMaxWidth(), label = { Text("Nombre de usuario único") }, singleLine = true)
                }
                OutlinedTextField(email, { value ->
                    email = value
                    if (rememberSession && !registerMode) loginPrefs.edit().putString("saved_login_email", value.trim()).apply()
                }, Modifier.fillMaxWidth(), label = { Text("Correo electrónico") }, singleLine = true)
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Contraseña") },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (passwordVisible) "Ocultar contraseña" else "Mostrar contraseña",
                                tint = Mint
                            )
                        }
                    }
                )
                if (!registerMode) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = rememberSession,
                            onCheckedChange = { enabled ->
                                rememberSession = enabled
                                api.setRememberSession(enabled)
                                if (enabled) loginPrefs.edit().putString("saved_login_email", email.trim()).apply()
                                else loginPrefs.edit().remove("saved_login_email").apply()
                            },
                            colors = CheckboxDefaults.colors(checkedColor = Mint, checkmarkColor = Bg, uncheckedColor = Muted)
                        )
                        Column(Modifier.weight(1f)) {
                            Text("Guardar inicio de sesión", color = Txt, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text("No tendrás que escribir tu correo y contraseña cada vez.", color = Muted, fontSize = 11.sp)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        runTask {
                            if (email.isBlank() || password.length < 6) throw IllegalArgumentException("Introduce un correo y una contraseña de al menos 6 caracteres.")
                            if (registerMode) {
                                if (displayName.isBlank() || username.isBlank()) throw IllegalArgumentException("Completa el nombre y el usuario.")
                                notice = api.signUp(email, password, displayName, username)
                                if (api.user != null) session = api.user
                            } else {
                                api.signIn(email, password)
                                if (rememberSession) loginPrefs.edit().putString("saved_login_email", email.trim()).apply()
                                session = api.user
                            }
                        }
                    },
                    Modifier.fillMaxWidth().height(50.dp),
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Bg)
                ) { Text(if (busy) "Conectando…" else if (registerMode) "Crear cuenta" else "Iniciar sesión", fontWeight = FontWeight.Bold) }
                TextButton(onClick = { registerMode = !registerMode; notice = "" }) {
                    Text(if (registerMode) "Ya tengo cuenta · Iniciar sesión" else "Crear una cuenta nueva", color = Mint)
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
                    ) { Text("¿Has olvidado tu contraseña?", color = Mint) }
                }
                if (notice.isNotBlank()) Text(notice, color = if (notice.startsWith("Cuenta creada")) Mint else Color(0xFFFF8A80), fontSize = 13.sp)
                Text("Las cuentas y los mensajes se gestionan en Supabase.", color = Muted, fontSize = 11.sp)
            }
        } else if (selected == null) {
            CajumaHomeScreen(
                conversations = conversations,
                galleryImages = galleryImages,
                busy = busy,
                notice = notice,
                selectedTab = homeTab,
                onTabSelected = { homeTab = it },
                onOpenChat = { selected = it },
                onNewChat = { showNewChat = true },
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
                onSignOut = { runTask { try { api.signOut() } finally { session = null; selected = null; conversations.clear() } } }
            )
        } else {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().background(Panel).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { selected = null }) { androidx.compose.material3.Icon(Icons.Default.ArrowBack, "Volver", tint = Txt) }
                    Column(Modifier.weight(1f)) {
                        Text(selected!!.title, color = Txt, fontWeight = FontWeight.Bold)
                        Text("Mensajes guardados en la nube", color = Muted, fontSize = 11.sp)
                    }
                    IconButton(onClick = {
                        runCatching { launchCajumaCall(context as? Activity ?: throw IllegalStateException("No se pudo abrir la llamada desde esta pantalla."), selected!!, audioOnly = true) }
                            .onFailure { notice = "No se pudo iniciar la llamada: ${it.message ?: "error desconocido"}" }
                    }) {
                        androidx.compose.material3.Icon(Icons.Default.Call, "Llamada de audio", tint = Mint)
                    }
                    IconButton(onClick = {
                        runCatching { launchCajumaCall(context as? Activity ?: throw IllegalStateException("No se pudo abrir la llamada desde esta pantalla."), selected!!, audioOnly = false) }
                            .onFailure { notice = "No se pudo iniciar la videollamada: ${it.message ?: "error desconocido"}" }
                    }) {
                        androidx.compose.material3.Icon(Icons.Default.Videocam, "Videollamada", tint = Mint)
                    }
                    IconButton(onClick = { runTask { messages.clear(); messages.addAll(api.loadMessages(selected!!.id)) } }) {
                        androidx.compose.material3.Icon(Icons.Default.Refresh, "Actualizar", tint = Mint)
                    }
                }
                if (sharedImages.isNotEmpty()) {
                    Text("Fotos compartidas", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(start = 14.dp, top = 8.dp, bottom = 4.dp))
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        sharedImages.forEach { photo ->
                            AsyncImage(model = photo.url, contentDescription = photo.fileName, modifier = Modifier.size(112.dp).background(CardBg, RoundedCornerShape(12.dp)))
                        }
                    }
                }
                LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(12.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                    items(messages, key = { it.id }) { msg ->
                        val mine = msg.senderId == session!!.id
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                            Text(
                                msg.body,
                                color = Txt,
                                modifier = Modifier.widthIn(max = 300.dp).background(if (mine) Color(0xFF155B50) else CardBg, RoundedCornerShape(16.dp)).padding(13.dp)
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().background(Panel).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { imagePicker.launch("image/*") }, enabled = !busy) {
                        androidx.compose.material3.Icon(Icons.Default.AddPhotoAlternate, "Adjuntar foto", tint = Mint)
                    }
                    OutlinedTextField(messageDraft, { messageDraft = it }, Modifier.weight(1f), placeholder = { Text("Escribe un mensaje…") }, maxLines = 4)
                    IconButton(
                        enabled = messageDraft.isNotBlank() && !busy,
                        onClick = {
                            val text = messageDraft.trim()
                            messageDraft = ""
                            runTask {
                                api.sendMessage(selected!!.id, text)
                                messages.clear()
                                messages.addAll(api.loadMessages(selected!!.id))
                            }
                        }
                    ) { androidx.compose.material3.Icon(Icons.Default.Send, "Enviar", tint = Mint) }
                }
                if (notice.isNotBlank()) Text(notice, color = Color(0xFFFF8A80), modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
            }
        }
    }

    if (showNewChat) {
        AlertDialog(
            onDismissRequest = { showNewChat = false },
            title = { Text("Nuevo chat", color = Txt) },
            text = {
                OutlinedTextField(newUsername, { newUsername = it }, label = { Text("Usuario de CAJUMA") }, placeholder = { Text("@usuario") }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    runTask {
                        val chat = api.createDirectConversation(newUsername)
                        conversations.add(0, chat)
                        selected = chat
                        newUsername = ""
                        showNewChat = false
                    }
                }) { Text("Crear", color = Mint) }
            },
            dismissButton = { TextButton(onClick = { showNewChat = false }) { Text("Cancelar", color = Muted) } },
            containerColor = Panel
        )
    }
}


@Composable
private fun CajumaHomeScreen(
    conversations: List<CajumaConversation>,
    galleryImages: List<CajumaMedia>,
    busy: Boolean,
    notice: String,
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    onOpenChat: (CajumaConversation) -> Unit,
    onNewChat: () -> Unit,
    onDeleteConversation: (CajumaConversation) -> Unit,
    onRefresh: () -> Unit,
    onSignOut: () -> Unit
) {
    val cream = Color(0xFFFFF9F0)
    val teal = Color(0xFF087F83)
    val ink = Color(0xFF153A42)
    val soft = Color(0xFF71858A)
    val tabs = listOf("Chats", "Galería", "Familia", "Perfil")
    var menuConversation by remember { mutableStateOf<CajumaConversation?>(null) }
    var confirmDelete by remember { mutableStateOf<CajumaConversation?>(null) }
    Column(Modifier.fillMaxSize().background(cream)) {
        Row(
            Modifier.fillMaxWidth().background(teal).padding(horizontal = 20.dp, vertical = 17.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("CAJUMA", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                Text("La familia, siempre cerca", color = Color.White.copy(alpha = .88f), fontSize = 12.sp)
            }
            IconButton(onClick = onRefresh, enabled = !busy) {
                Icon(Icons.Default.Refresh, contentDescription = "Actualizar", tint = Color.White)
            }
            IconButton(onClick = onSignOut) {
                Icon(Icons.Default.Person, contentDescription = "Salir", tint = Color.White)
            }
        }
        when (selectedTab) {
            0 -> {
                Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp)) {
                    Spacer(Modifier.height(15.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Recuerdos de hoy", color = ink, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                            Text("Comparte fotos y momentos especiales", color = soft, fontSize = 13.sp)
                        }
                        Icon(Icons.Default.ArrowForward, contentDescription = null, tint = teal)
                    }
                    Spacer(Modifier.height(12.dp))
                    AsyncImage(
                        model = "https://images.unsplash.com/photo-1511895426328-dc8714191300?w=1200&auto=format&fit=crop",
                        contentDescription = "Familia compartiendo un momento",
                        modifier = Modifier.fillMaxWidth().height(174.dp).background(Color(0xFFD8E9E2), RoundedCornerShape(22.dp)),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                    )
                    Spacer(Modifier.height(19.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Conversaciones", color = ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        TextButton(onClick = onNewChat) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = teal)
                            Text("Nuevo chat", color = teal, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (conversations.isEmpty()) {
                        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(68.dp).background(Color(0xFFE1F1E9), CircleShape), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Groups, contentDescription = null, tint = teal, modifier = Modifier.size(34.dp))
                                }
                                Spacer(Modifier.height(12.dp))
                                Text("Tu familia te espera", color = ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Text("Inicia un chat buscando el usuario de un familiar.", color = soft, fontSize = 13.sp)
                                Spacer(Modifier.height(12.dp))
                                Button(onClick = onNewChat, colors = ButtonDefaults.buttonColors(containerColor = teal, contentColor = Color.White)) {
                                    Text("Empezar una conversación")
                                }
                            }
                        }
                    } else {
                        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 14.dp)) {
                            items(conversations, key = { it.id }) { chat ->
                                Row(
                                    Modifier.fillMaxWidth().padding(vertical = 7.dp).background(Color.White, RoundedCornerShape(18.dp))
                                        .clickable { onOpenChat(chat) }.padding(13.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(Modifier.size(49.dp).background(Color(0xFFDDF1E9), CircleShape), contentAlignment = Alignment.Center) {
                                        Text(chat.title.take(1).uppercase(), color = teal, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                                    }
                                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                        Text(chat.title, color = ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                        Text(if (chat.isGroup) "Grupo familiar" else "Conversación privada", color = soft, fontSize = 12.sp)
                                    }
                                    Box {
                                        IconButton(onClick = { menuConversation = chat }) {
                                            Icon(Icons.Default.MoreVert, contentDescription = "Opciones del chat", tint = soft)
                                        }
                                        DropdownMenu(
                                            expanded = menuConversation?.id == chat.id,
                                            onDismissRequest = { menuConversation = null }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Eliminar conversación") },
                                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                                                onClick = {
                                                    menuConversation = null
                                                    confirmDelete = chat
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                Column(Modifier.weight(1f).fillMaxWidth().padding(20.dp)) {
                    Text("Recuerdos compartidos", color = ink, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text("Todas las fotos de tus conversaciones familiares.", color = soft, fontSize = 14.sp)
                    Spacer(Modifier.height(14.dp))
                    if (galleryImages.isEmpty()) {
                        Box(Modifier.fillMaxWidth().weight(1f).background(Color.White, RoundedCornerShape(20.dp)), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = teal, modifier = Modifier.size(48.dp))
                                Text("Todavía no hay recuerdos compartidos", color = ink, fontWeight = FontWeight.SemiBold)
                                Text("Comparte una foto desde cualquier chat.", color = soft, fontSize = 13.sp)
                            }
                        }
                    } else {
                        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(galleryImages, key = { it.id }) { photo ->
                                Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(16.dp)).padding(10.dp)) {
                                    AsyncImage(model = photo.url, contentDescription = photo.fileName, modifier = Modifier.fillMaxWidth().height(190.dp).background(Color(0xFFE6EFEB), RoundedCornerShape(12.dp)), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                                    Text(photo.fileName, color = ink, fontSize = 12.sp, modifier = Modifier.padding(top = 7.dp))
                                }
                            }
                        }
                    }
                }
            }
            2 -> {
                Column(Modifier.weight(1f).fillMaxWidth().padding(20.dp)) {
                    Text("Mi familia", color = ink, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text("Mantén a los tuyos siempre cerca.", color = soft, fontSize = 14.sp)
                    Spacer(Modifier.height(18.dp))
                    Row(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(18.dp)).clickable { onNewChat() }.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Groups, contentDescription = null, tint = teal, modifier = Modifier.size(34.dp))
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Text("Añadir a un familiar", color = ink, fontWeight = FontWeight.Bold)
                            Text("Busca su nombre de usuario para empezar.", color = soft, fontSize = 12.sp)
                        }
                        Icon(Icons.Default.ArrowForward, contentDescription = null, tint = teal)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Tus conversaciones familiares", color = ink, fontWeight = FontWeight.Bold)
                    conversations.forEach { chat ->
                        Row(Modifier.fillMaxWidth().padding(top = 9.dp).background(Color.White, RoundedCornerShape(15.dp)).clickable { onOpenChat(chat) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Person, contentDescription = null, tint = teal)
                            Text(chat.title, color = ink, modifier = Modifier.weight(1f).padding(start = 12.dp))
                            Icon(Icons.Default.ArrowForward, contentDescription = null, tint = soft)
                        }
                    }
                }
            }
            else -> {
                Column(Modifier.weight(1f).fillMaxWidth().padding(20.dp)) {
                    Text("Mi perfil", color = ink, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text("Tu espacio personal en CAJUMA.", color = soft, fontSize = 14.sp)
                    Spacer(Modifier.height(20.dp))
                    Row(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(18.dp)).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(58.dp).background(Color(0xFFDDF1E9), CircleShape), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Person, contentDescription = null, tint = teal, modifier = Modifier.size(32.dp))
                        }
                        Text("Cuenta de CAJUMA", color = ink, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 14.dp))
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = onSignOut, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = teal, contentColor = Color.White)) {
                        Text("Cerrar sesión")
                    }
                }
            }
        }
        if (notice.isNotBlank()) Text(notice, color = Color(0xFFB3261E), fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        NavigationBar(containerColor = Color.White, contentColor = teal) {
            val icons = listOf(Icons.Default.Home, Icons.Default.PhotoLibrary, Icons.Default.Groups, Icons.Default.Person)
            tabs.forEachIndexed { index, label ->
                NavigationBarItem(
                    selected = selectedTab == index,
                    onClick = { onTabSelected(index) },
                    icon = { Icon(icons[index], contentDescription = label) },
                    label = { Text(label, fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = teal, selectedTextColor = teal, indicatorColor = Color(0xFFDDF1E9), unselectedIconColor = soft, unselectedTextColor = soft)
                )
            }
        }
    }
    confirmDelete?.let { chat ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Eliminar conversación", color = ink) },
            text = { Text("Se quitará de tu lista. La otra persona conservará su copia del chat.", color = soft) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = null
                    onDeleteConversation(chat)
                }) { Text("Eliminar", color = Color(0xFFB3261E)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) { Text("Cancelar", color = teal) }
            },
            containerColor = Color.White
        )
    }
}
