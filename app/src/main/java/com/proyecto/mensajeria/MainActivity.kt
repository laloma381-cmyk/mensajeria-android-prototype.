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
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Phone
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


private fun friendlyCajumaError(error: Throwable): String {
    val message = error.message.orEmpty().lowercase()
    return when {
        message.contains("network") || message.contains("connect") || message.contains("timeout") ->
            "No se ha podido conectar. Comprueba tu conexión a Internet e inténtalo de nuevo."
        message.contains("jwt") || message.contains("token") || message.contains("auth") || message.contains("credential") ->
            "Tu sesión necesita actualizarse. Cierra sesión y vuelve a entrar."
        message.contains("row-level security") || message.contains("permission") || message.contains("policy") ->
            "No tienes permiso para realizar esta acción. Revisa los permisos de la conversación."
        else -> "No se ha podido completar la operación. Comprueba tu conexión e inténtalo de nuevo."
    }
}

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
            try { task() } catch (e: Exception) { notice = friendlyCajumaError(e) }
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
                .onFailure { notice = friendlyCajumaError(it) }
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
                }.onFailure { notice = friendlyCajumaError(it) }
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
    val cream = Color(0xFFF7F8F8)
    val teal = Color(0xFF145E6E)
    val ink = Color(0xFF172B32)
    val soft = Color(0xFF718187)
    val tabs = listOf("Chats", "Recuerdos", "Llamadas", "Familia")
    var menuConversation by remember { mutableStateOf<CajumaConversation?>(null) }
    var confirmDelete by remember { mutableStateOf<CajumaConversation?>(null) }
    var topMenu by remember { mutableStateOf(false) }
    var searchVisible by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf("") }
    var chatFilter by remember { mutableStateOf("Todos") }

    val visibleChats = conversations.filter { chat ->
        val matchesSearch = searchText.isBlank() || chat.title.contains(searchText, ignoreCase = true)
        val matchesFilter = when (chatFilter) {
            "Familia" -> chat.isGroup
            // El modelo actual no contiene un indicador de lectura por usuario.
            "No leídos" -> false
            else -> true
        }
        matchesSearch && matchesFilter
    }

    Column(Modifier.fillMaxSize().background(cream)) {
        Row(
            Modifier.fillMaxWidth().background(teal).padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("CAJUMA", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.1.sp, modifier = Modifier.weight(1f).padding(start = 8.dp))
            IconButton(onClick = { onTabSelected(1) }) {
                Icon(Icons.Default.CameraAlt, "Recuerdos", tint = Color.White)
            }
            IconButton(onClick = { searchVisible = !searchVisible; if (!searchVisible) searchText = "" }) {
                Icon(Icons.Default.Search, "Buscar", tint = Color.White)
            }
            Box {
                IconButton(onClick = { topMenu = true }) {
                    Icon(Icons.Default.MoreVert, "Menú", tint = Color.White)
                }
                DropdownMenu(expanded = topMenu, onDismissRequest = { topMenu = false }) {
                    DropdownMenuItem(text = { Text("Actualizar") },
                        leadingIcon = { Icon(Icons.Default.Refresh, null) },
                        onClick = { topMenu = false; onRefresh() })
                    DropdownMenuItem(text = { Text("Cerrar sesión") },
                        leadingIcon = { Icon(Icons.Default.Person, null) },
                        onClick = { topMenu = false; onSignOut() })
                }
            }
        }

        if (searchVisible && selectedTab == 0) {
            OutlinedTextField(
                value = searchText, onValueChange = { searchText = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 7.dp),
                placeholder = { Text("Buscar una conversación") }, singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, null, tint = teal) },
                shape = RoundedCornerShape(16.dp)
            )
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (selectedTab) {
                0 -> {
                    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
                        Spacer(Modifier.height(12.dp))
                        Text("Recuerdos de hoy", color = ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("Los momentos de tu familia, siempre cerca", color = soft, fontSize = 12.sp)
                        Spacer(Modifier.height(12.dp))
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(68.dp).clickable { onTabSelected(1) }) {
                                Box(Modifier.size(62.dp).background(Color(0xFFE5EFF0), CircleShape),
                                    contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.PhotoLibrary, null, tint = teal, modifier = Modifier.size(28.dp))
                                    Box(Modifier.align(Alignment.BottomEnd).size(22.dp).background(teal, CircleShape),
                                        contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Add, "Añadir recuerdo", tint = Color.White, modifier = Modifier.size(16.dp))
                                    }
                                }
                                Spacer(Modifier.height(5.dp))
                                Text("Tu recuerdo", color = ink, fontSize = 11.sp, maxLines = 1)
                            }
                            conversations.take(12).forEach { chat ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.width(68.dp).clickable { onOpenChat(chat) }) {
                                    Box(Modifier.size(62.dp).background(teal, CircleShape), contentAlignment = Alignment.Center) {
                                        Box(Modifier.size(54.dp).background(Color(0xFFE5EFF0), CircleShape),
                                            contentAlignment = Alignment.Center) {
                                            Text(chat.title.take(1).uppercase(), color = teal, fontWeight = FontWeight.Bold, fontSize = 21.sp)
                                        }
                                    }
                                    Spacer(Modifier.height(5.dp))
                                    Text(chat.title, color = ink, fontSize = 11.sp, maxLines = 1)
                                }
                            }
                        }
                        Spacer(Modifier.height(17.dp))
                        Text("Mensajes", color = ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            listOf("Todos", "No leídos", "Familia").forEach { filter ->
                                FilterChip(
                                    selected = chatFilter == filter,
                                    onClick = { chatFilter = filter },
                                    label = { Text(filter, fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = teal, selectedLabelColor = Color.White,
                                        containerColor = Color.White, labelColor = ink
                                    )
                                )
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        if (visibleChats.isEmpty()) {
                            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.ChatBubbleOutline, null, tint = soft, modifier = Modifier.size(40.dp))
                                    Spacer(Modifier.height(9.dp))
                                    Text(when {
                                        chatFilter == "No leídos" -> "No hay chats marcados como no leídos"
                                        searchText.isNotBlank() -> "No encontramos esa conversación"
                                        else -> "Todavía no tienes conversaciones"
                                    }, color = ink, fontWeight = FontWeight.SemiBold)
                                    Text(if (chatFilter == "No leídos")
                                        "El estado de lectura aún no está disponible en esta versión."
                                        else "Pulsa el botón para iniciar un chat.", color = soft, fontSize = 12.sp)
                                }
                            }
                        } else {
                            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(top = 4.dp, bottom = 18.dp)) {
                                items(visibleChats, key = { it.id }) { chat ->
                                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)
                                        .background(Color.White, RoundedCornerShape(16.dp))
                                        .clickable { onOpenChat(chat) }.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(49.dp).background(Color(0xFFE5EFF0), CircleShape),
                                            contentAlignment = Alignment.Center) {
                                            Text(chat.title.take(1).uppercase(), color = teal, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                                        }
                                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                            Text(chat.title, color = ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                            Text(if (chat.isGroup) "Grupo familiar" else "Conversación privada", color = soft, fontSize = 12.sp)
                                        }
                                        Box {
                                            IconButton(onClick = { menuConversation = chat }) {
                                                Icon(Icons.Default.MoreVert, "Opciones del chat", tint = soft)
                                            }
                                            DropdownMenu(expanded = menuConversation?.id == chat.id,
                                                onDismissRequest = { menuConversation = null }) {
                                                DropdownMenuItem(
                                                    text = { Text("Eliminar conversación") },
                                                    leadingIcon = { Icon(Icons.Default.Delete, null) },
                                                    onClick = { menuConversation = null; confirmDelete = chat }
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
                    Column(Modifier.fillMaxSize().padding(20.dp)) {
                        Text("Recuerdos", color = ink, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        Text("Las fotos compartidas en tus conversaciones aparecerán aquí.", color = soft, fontSize = 14.sp)
                        Spacer(Modifier.height(18.dp))
                        Box(Modifier.fillMaxWidth().weight(1f).background(Color.White, RoundedCornerShape(20.dp)),
                            contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.PhotoLibrary, null, tint = teal, modifier = Modifier.size(48.dp))
                                Text("Todavía no hay recuerdos compartidos", color = ink, fontWeight = FontWeight.SemiBold)
                                Text("Comparte una foto desde cualquier chat.", color = soft, fontSize = 13.sp)
                            }
                        }
                    }
                }
                2 -> {
                    Column(Modifier.fillMaxSize().padding(20.dp)) {
                        Text("Llamadas", color = ink, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        Text("Abre una conversación para iniciar una llamada.", color = soft, fontSize = 14.sp)
                        LazyColumn {
                            items(conversations, key = { it.id }) { chat ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)
                                    .background(Color.White, RoundedCornerShape(16.dp)).padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Text(chat.title, color = ink, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                                    IconButton(onClick = { onOpenChat(chat) }) {
                                        Icon(Icons.Default.Phone, "Abrir llamada", tint = teal)
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    Column(Modifier.fillMaxSize().padding(20.dp)) {
                        Text("Mi familia", color = ink, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        Text("Mantén a los tuyos siempre cerca.", color = soft, fontSize = 14.sp)
                        Spacer(Modifier.height(18.dp))
                        Row(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(18.dp))
                            .clickable { onNewChat() }.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Groups, null, tint = teal, modifier = Modifier.size(34.dp))
                            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                                Text("Añadir a un familiar", color = ink, fontWeight = FontWeight.Bold)
                                Text("Busca su nombre de usuario para empezar.", color = soft, fontSize = 12.sp)
                            }
                            Icon(Icons.Default.ArrowForward, null, tint = teal)
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("Tus conversaciones familiares", color = ink, fontWeight = FontWeight.Bold)
                        conversations.filter { it.isGroup }.forEach { chat ->
                            Row(Modifier.fillMaxWidth().padding(top = 9.dp).background(Color.White, RoundedCornerShape(15.dp))
                                .clickable { onOpenChat(chat) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Groups, null, tint = teal)
                                Text(chat.title, color = ink, modifier = Modifier.weight(1f).padding(start = 12.dp))
                                Icon(Icons.Default.ArrowForward, null, tint = soft)
                            }
                        }
                    }
                }
            }

            if (selectedTab == 0) {
                FloatingActionButton(
                    onClick = onNewChat,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = 18.dp),
                    containerColor = teal, contentColor = Color.White, shape = CircleShape
                ) {
                    Icon(Icons.Default.ChatBubbleOutline, "Nuevo mensaje")
                }
            }
        }

        if (notice.isNotBlank()) {
            Surface(color = Color(0xFFEAF2F3), contentColor = teal, shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp)) {
                Text(notice, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp))
            }
        }

        NavigationBar(containerColor = Color.White, contentColor = teal) {
            val icons = listOf(Icons.Default.ChatBubbleOutline, Icons.Default.PhotoLibrary, Icons.Default.Call, Icons.Default.Groups)
            tabs.forEachIndexed { index, label ->
                NavigationBarItem(
                    selected = selectedTab == index, onClick = { onTabSelected(index) },
                    icon = { Icon(icons[index], contentDescription = label) },
                    label = { Text(label, fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = teal, selectedTextColor = teal, indicatorColor = Color(0xFFE5EFF0),
                        unselectedIconColor = soft, unselectedTextColor = soft
                    )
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
                TextButton(onClick = { confirmDelete = null; onDeleteConversation(chat) }) {
                    Text("Eliminar", color = Color(0xFFB3261E))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) { Text("Cancelar", color = teal) }
            },
            containerColor = Color.White
        )
    }
}
