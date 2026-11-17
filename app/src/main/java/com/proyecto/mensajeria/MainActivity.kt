package com.proyecto.mensajeria

import android.os.Bundle
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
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

private val Bg = Color(0xFFFFF8ED)
private val Panel = Color(0xFFFFFFFF)
private val CardBg = Color(0xFFE7F1EC)
private val Mint = Color(0xFF087F80)
private val Muted = Color(0xFF637B79)
private val Txt = Color(0xFF183B3B)

class MainActivity : ComponentActivity() {
    private var authCallback by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        authCallback = intent?.data
        window.statusBarColor = android.graphics.Color.rgb(11, 119, 120)
        window.navigationBarColor = android.graphics.Color.rgb(255, 248, 237)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Mint, onPrimary = Color.White, background = Bg, surface = Color.White, onSurface = Txt)) {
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
    var selected by remember { mutableStateOf<CajumaConversation?>(null) }
    val conversations = remember { mutableStateListOf<CajumaConversation>() }
    val messages = remember { mutableStateListOf<CajumaMessage>() }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var recoveryMode by remember { mutableStateOf(false) }
    var newPassword by remember { mutableStateOf("") }
    var confirmNewPassword by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var newUsername by remember { mutableStateOf("") }
    var messageDraft by remember { mutableStateOf("") }
    var registerMode by remember { mutableStateOf(false) }
    var showNewChat by remember { mutableStateOf(false) }
    var showNewGroup by remember { mutableStateOf(false) }
    var groupTitle by remember { mutableStateOf("") }
    var groupUsernames by remember { mutableStateOf("") }
    var groupError by remember { mutableStateOf("") }
    var chatError by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var legalAccepted by remember { mutableStateOf(false) }
    var showLegalInfo by remember { mutableStateOf(false) }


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

    fun runTask(task: suspend () -> Unit) {
        scope.launch {
            busy = true
            notice = ""
            try { task() } catch (e: Exception) { notice = e.message ?: "No se pudo completar la operación." }
            finally { busy = false }
        }
    }

    LaunchedEffect(session?.id) {
        if (session != null) {
            runCatching { conversations.clear(); conversations.addAll(api.loadConversations()) }
                .onFailure { notice = it.message ?: "No se pudieron cargar los chats." }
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
                }.onFailure { notice = it.message ?: "No se pudieron actualizar los mensajes." }
                kotlinx.coroutines.delay(4000)
            }
        } else messages.clear()
    }

    Surface(Modifier.fillMaxSize(), color = Bg) {
        if (recoveryMode) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 28.dp),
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
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.size(76.dp).background(Mint.copy(alpha = .14f), RoundedCornerShape(24.dp)), contentAlignment = Alignment.Center) {
                    Text("C", color = Mint, fontSize = 42.sp, fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.height(18.dp))
                Text("CAJUMA", color = Mint, fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                Text("La familia, siempre cerca", color = Txt, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text("Chats, recuerdos y momentos compartidos", color = Muted, fontSize = 13.sp)
                Text("Gratis · Solo necesitas correo electrónico e Internet · Sin número de teléfono", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(18.dp))
                Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text("Tu familia, más cerca", color = Txt, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("Un espacio para conversar y compartir recuerdos con las personas importantes.", color = Muted, fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.height(18.dp))
                if (registerMode) {
                    OutlinedTextField(displayName, { displayName = it }, Modifier.fillMaxWidth(), label = { Text("Nombre visible") }, singleLine = true)
                    OutlinedTextField(username, { username = it.trimStart('@') }, Modifier.fillMaxWidth(), label = { Text("Nombre de usuario único") }, singleLine = true)
                }
                OutlinedTextField(email, { email = it }, Modifier.fillMaxWidth(), label = { Text("Correo electrónico") }, placeholder = { Text("tu correo electrónico") }, singleLine = true)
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
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = legalAccepted, onCheckedChange = { legalAccepted = it })
                    Column(Modifier.weight(1f)) {
                        Text("He leído y acepto las Condiciones de uso y la Política de privacidad.", color = Txt, fontSize = 12.sp)
                        Text("Consultar documentos", color = Mint, fontSize = 12.sp, modifier = Modifier.clickable { showLegalInfo = true })
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (notice.isNotBlank()) {
                    Text(
                        notice,
                        color = if (notice.startsWith("Cuenta creada")) Mint else Color(0xFFB3261E),
                        fontSize = 13.sp,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                }
                Button(
                    onClick = {
                        runTask {
                            if (email.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) throw IllegalArgumentException("Introduce un correo electrónico válido.")
                            if (password.length < 6) throw IllegalArgumentException("La contraseña debe tener al menos 6 caracteres.")
                            if (registerMode) {
                                if (!legalAccepted) throw IllegalArgumentException("Debes aceptar las condiciones y la política de privacidad para crear una cuenta.")
                                if (displayName.isBlank() || username.isBlank()) throw IllegalArgumentException("Completa el nombre y el usuario.")
                                notice = api.signUp(email, password, displayName, username)
                                if (api.user != null) {
                                    api.recordConsent()
                                    session = api.user
                                }
                            } else {
                                api.signIn(email, password)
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
                Text("Las cuentas y los mensajes se gestionan en Supabase.", color = Muted, fontSize = 11.sp)
            }
        } else if (selected == null) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().background(Panel).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("CAJUMA", color = Mint, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                        Text("Tus conversaciones", color = Txt, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = { runTask { conversations.clear(); conversations.addAll(api.loadConversations()) } }) {
                        androidx.compose.material3.Icon(Icons.Default.Refresh, "Actualizar", tint = Mint)
                    }
                    TextButton(onClick = { runTask { try { api.signOut() } finally { session = null; selected = null; conversations.clear() } } }) { Text("Salir", color = Muted) }
                }
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Mensajes", color = Txt, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { chatError = ""; showNewChat = true }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Bg), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)) {
                            androidx.compose.material3.Icon(Icons.Default.Add, null)
                            Spacer(Modifier.width(4.dp))
                            Text("Nuevo chat", maxLines = 1)
                        }
                        OutlinedButton(onClick = { groupError = ""; showNewGroup = true }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)) {
                            Text("Nuevo grupo", color = Mint, maxLines = 1)
                        }
                    }
                }
                if (conversations.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Todavía no tienes conversaciones. Pulsa «Nuevo chat» para buscar a alguien por su usuario.", color = Muted, modifier = Modifier.padding(28.dp))
                    }
                } else {
                    LazyColumn(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
                        items(conversations, key = { it.id }) { chat ->
                            Row(
                                Modifier.fillMaxWidth().clickable { selected = chat }.padding(vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(48.dp).background(CardBg, CircleShape), contentAlignment = Alignment.Center) {
                                    Text(chat.title.take(1).uppercase(), color = Mint, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                                }
                                Column(Modifier.weight(1f).padding(start = 13.dp)) {
                                    Text(chat.title, color = Txt, fontWeight = FontWeight.SemiBold)
                                    Text(if (chat.isGroup) "Grupo" else "Conversación privada", color = Muted, fontSize = 12.sp)
                                }
                            }
                            HorizontalDivider(color = Txt.copy(alpha = .07f))
                        }
                    }
                }
                if (notice.isNotBlank()) Text(notice, color = Color(0xFFFF8A80), modifier = Modifier.padding(12.dp))
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().background(Panel).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { selected = null }) { androidx.compose.material3.Icon(Icons.Default.ArrowBack, "Volver", tint = Txt) }
                    Column(Modifier.weight(1f)) {
                        Text(selected!!.title, color = Txt, fontWeight = FontWeight.Bold)
                        Text("Mensajes guardados en la nube", color = Muted, fontSize = 11.sp)
                    }
                    IconButton(onClick = { runTask { messages.clear(); messages.addAll(api.loadMessages(selected!!.id)) } }) {
                        androidx.compose.material3.Icon(Icons.Default.Refresh, "Actualizar", tint = Mint)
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

    if (showLegalInfo) {
        var legalTab by remember { mutableStateOf("terms") }
        val terms = """CONDICIONES DE USO DE CAJUMA — BORRADOR

1. Servicio: CAJUMA ofrece herramientas de comunicación familiar mediante cuentas y conversaciones. El servicio se plantea como gratuito, sin suscripciones ni pagos integrados. Se necesita Internet y un dispositivo compatible.

2. Cuenta: el registro requiere correo electrónico y contraseña. No se exige número de teléfono ni tarjeta SIM. El usuario debe facilitar datos correctos y proteger sus credenciales.

3. Uso permitido: no se permite acosar, amenazar, suplantar identidades, compartir contenido ilegal, vulnerar derechos de terceros, distribuir malware ni interferir en el servicio.

4. Contenido: el usuario conserva los derechos sobre lo que comparte y declara tener permiso para hacerlo. CAJUMA necesita autorización técnica para alojar, transmitir y mostrar ese contenido a los destinatarios elegidos.

5. Privacidad y permisos: el tratamiento de datos se explica en la Política de privacidad. Cámara, micrófono y archivos solo deben solicitarse cuando se utilice la función correspondiente.

6. Seguridad: se aplican medidas razonables, pero no se garantiza disponibilidad continua ni ausencia absoluta de riesgos. CAJUMA no es un servicio de emergencias.

7. Bloqueo y denuncia: las cuentas podrán limitarse ante abusos, riesgos de seguridad o incumplimientos.

8. Baja: el usuario podrá solicitar la eliminación de su cuenta mediante el mecanismo que se habilite. Puede haber datos sujetos a conservación legal.

9. Cambios: las condiciones podrán actualizarse y los cambios relevantes se comunicarán.

10. Responsable y contacto: PENDIENTE DE COMPLETAR: nombre legal o empresa, dirección postal, correo de contacto y legislación aplicable.

IMPORTANTE: documento en BORRADOR. No es todavía un documento legal definitivo. Deben completarse los datos pendientes y revisarse antes del lanzamiento."""
        val privacy = """POLÍTICA DE PRIVACIDAD DE CAJUMA — BORRADOR

1. Responsable: PENDIENTE: nombre legal o empresa, dirección postal, correo de privacidad y correo de soporte.

2. Datos tratados: correo e identificador de cuenta; nombre visible y usuario; mensajes, fechas y participantes; archivos que el usuario decida compartir; metadatos técnicos de llamadas si se habilitan; y datos técnicos necesarios para seguridad y diagnóstico.

3. Finalidades: crear y proteger cuentas, prestar mensajería y funciones solicitadas, compartir archivos, gestionar llamadas cuando estén disponibles, prevenir abusos y atender solicitudes.

4. Proveedores y transferencias: infraestructura prevista: Supabase para autenticación, base de datos y almacenamiento. Proveedor de llamadas y notificaciones: pendiente de confirmar. Deben completarse encargados, ubicaciones y garantías antes de publicar.

5. Conservación: los datos se conservarán solo el tiempo necesario para prestar el servicio, cumplir obligaciones legales, resolver disputas y proteger la plataforma. Los plazos concretos están pendientes de definir.

6. Seguridad: se aplican controles de autenticación y autorización. No se afirma cifrado de extremo a extremo.

7. Derechos: podrán ejercerse los derechos de acceso, rectificación, supresión, oposición, limitación y portabilidad cuando correspondan. Contacto de privacidad: pendiente. También se puede reclamar ante la Agencia Española de Protección de Datos (AEPD).

8. Menores: antes de permitir cuentas de menores deben definirse edad mínima, consentimiento parental cuando sea exigible y medidas específicas de protección.

9. Eliminación: debe habilitarse un proceso visible en la aplicación para solicitar la eliminación de la cuenta y los datos asociados.

10. Cambios y contacto: URL pública, fecha de vigencia y correo de contacto: pendientes.

IMPORTANTE: documento en BORRADOR. No es una política definitiva. Deben completarse los campos y comprobarse todos los flujos reales de datos antes del lanzamiento."""
        AlertDialog(
            onDismissRequest = { showLegalInfo = false },
            title = { Text("Documentos de CAJUMA", color = Txt) },
            text = {
                Column(Modifier.heightIn(max = 430.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { legalTab = "terms" }) { Text("Condiciones", color = if (legalTab == "terms") Mint else Muted) }
                        TextButton(onClick = { legalTab = "privacy" }) { Text("Privacidad", color = if (legalTab == "privacy") Mint else Muted) }
                    }
                    Text(
                        if (legalTab == "terms") terms else privacy,
                        color = Txt,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showLegalInfo = false }) { Text("Cerrar", color = Mint) } },
            containerColor = Color.White
        )
    }

    if (showNewGroup) {
        AlertDialog(
            onDismissRequest = { if (!busy) showNewGroup = false },
            title = { Text("Crear grupo familiar", color = Txt) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(groupTitle, { groupTitle = it }, label = { Text("Nombre del grupo") }, singleLine = true)
                    OutlinedTextField(groupUsernames, { groupUsernames = it }, label = { Text("Usuarios de CAJUMA") },
                        placeholder = { Text("@usuario1, @usuario2") }, minLines = 2)
                    Text("Añade al menos dos cuentas CAJUMA existentes, separadas por comas. No incluyas tu propio usuario.", color = Muted, fontSize = 12.sp)
                    if (groupError.isNotBlank()) Text(groupError, color = Color(0xFFB3261E), fontSize = 12.sp)
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Mint)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        busy = true
                        groupError = ""
                        try {
                            val names = groupUsernames.split(",").map { it.trim() }.filter { it.isNotBlank() }.distinctBy { it.removePrefix("@").lowercase() }
                            if (groupTitle.trim().length < 2) throw IllegalArgumentException("Escribe un nombre de grupo de al menos 2 caracteres.")
                            if (names.size < 2) throw IllegalArgumentException("Añade dos usuarios CAJUMA distintos, además de tu cuenta.")
                            val group = api.createGroupConversation(groupTitle, names)
                            conversations.add(0, group)
                            selected = group
                            groupTitle = ""
                            groupUsernames = ""
                            showNewGroup = false
                        } catch (e: Exception) {
                            groupError = e.message ?: "No se pudo crear el grupo."
                        } finally { busy = false }
                    }
                }, enabled = !busy) { Text(if (busy) "Creando…" else "Crear grupo", color = Mint) }
            },
            dismissButton = { TextButton(onClick = { showNewGroup = false }) { Text("Cancelar", color = Muted) } },
            containerColor = Panel
        )
    }

    if (showNewChat) {
        AlertDialog(
            onDismissRequest = { if (!busy) showNewChat = false },
            title = { Text("Nuevo chat", color = Txt) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(newUsername, { newUsername = it; chatError = "" }, modifier = Modifier.fillMaxWidth(), label = { Text("Usuario de CAJUMA") }, placeholder = { Text("@usuario") }, singleLine = true)
                    Text("La otra persona debe tener una cuenta CAJUMA creada y confirmada.", color = Muted, fontSize = 12.sp)
                    if (chatError.isNotBlank()) Text(chatError, color = Color(0xFFB3261E), fontSize = 12.sp)
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Mint)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        busy = true
                        chatError = ""
                        try {
                            if (newUsername.trim().isBlank()) throw IllegalArgumentException("Escribe el nombre de usuario.")
                            val chat = api.createDirectConversation(newUsername)
                            conversations.add(0, chat)
                            selected = chat
                            newUsername = ""
                            showNewChat = false
                        } catch (e: Exception) {
                            chatError = e.message ?: "No se pudo crear el chat."
                        } finally { busy = false }
                    }
                }, enabled = !busy) { Text(if (busy) "Creando…" else "Crear", color = Mint) }
            },
            dismissButton = { TextButton(onClick = { showNewChat = false }) { Text("Cancelar", color = Muted) } },
            containerColor = Panel
        )
    }
}
