package com.proyecto.mensajeria

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Navy = Color(0xFF101827)
private val Panel = Color(0xFF1B293B)
private val Mint = Color(0xFF66E0C2)
private val Muted = Color(0xFFB8C5D6)
private val Bubble = Color(0xFF263A50)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Mint, background = Navy,
                surface = Panel, onPrimary = Navy, onBackground = Color.White, onSurface = Color.White)) {
                MessengerDemo()
            }
        }
    }
}

private data class Chat(val name: String, val preview: String, val unread: Int = 0)
private data class Message(val text: String, val mine: Boolean)

@Composable
private fun MessengerDemo() {
    var page by remember { mutableStateOf("welcome") }
    var method by remember { mutableStateOf("Cuenta privada") }
    var name by remember { mutableStateOf("") }
    var credential by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var currentUser by remember { mutableStateOf("Usuario de prueba") }
    var selectedChat by remember { mutableStateOf("") }
    var draft by remember { mutableStateOf("") }
    var newContact by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }
    val chats = remember { mutableStateListOf(
        Chat("Lucía", "¡Hola! ¿Cómo estás?", 2),
        Chat("Grupo familiar", "Mamá: Nos vemos luego"),
        Chat("Notas personales", "Este es tu espacio privado")
    ) }
    val contacts = remember { mutableStateListOf("Lucía", "Mamá", "Papá", "Grupo familiar") }
    val messages = remember { mutableStateMapOf<String, MutableList<Message>>() }
    val activeMessages = messages.getOrPut(selectedChat) { mutableStateListOf<Message>() }

    Surface(Modifier.fillMaxSize(), color = Navy) {
        when (page) {
            "welcome", "register" -> {
                Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center) {
                    Box(Modifier.size(76.dp).background(Mint.copy(alpha=.14f), CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Lock, null, tint = Mint, modifier = Modifier.size(38.dp))
                    }
                    Spacer(Modifier.height(22.dp))
                    Text("Mensajería", fontSize = 32.sp, fontWeight = FontWeight.Bold)
                    Text("Tu espacio para comunicarte", color = Muted)
                    Spacer(Modifier.height(28.dp))
                    if (page == "welcome") {
                        Text("Elige cómo quieres entrar", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(14.dp))
                        AccessButton("Continuar con teléfono", "Verificación simulada", Icons.Default.PhoneAndroid) { method = "Teléfono"; page = "register" }
                        Spacer(Modifier.height(10.dp))
                        AccessButton("Continuar con correo", "Acceso de demostración", Icons.Default.Email) { method = "Correo"; page = "register" }
                        Spacer(Modifier.height(10.dp))
                        AccessButton("Crear cuenta privada", "Sin teléfono ni correo", Icons.Default.Person) { method = "Cuenta privada"; page = "register" }
                        Spacer(Modifier.height(18.dp))
                        Text("MODO DEMOSTRACIÓN · No se envían SMS ni correos.", color = Muted, fontSize = 11.sp, textAlign = TextAlign.Center)
                    } else {
                        Text("Crear perfil · $method", color = Mint, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(16.dp))
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Tu nombre") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        if (method != "Cuenta privada") {
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(value = credential, onValueChange = { credential = it },
                                label = { Text(if (method == "Teléfono") "Número de teléfono" else "Correo electrónico") },
                                keyboardOptions = KeyboardOptions(keyboardType = if (method == "Teléfono") KeyboardType.Phone else KeyboardType.Email),
                                singleLine = true, modifier = Modifier.fillMaxWidth())
                        } else {
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(value = credential, onValueChange = { credential = it }, label = { Text("Nombre de usuario") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Contraseña de prueba") },
                            visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(18.dp))
                        Button(onClick = {
                            if (name.isBlank() || credential.isBlank() || password.length < 4) notice = "Completa los campos y usa 4 caracteres como mínimo."
                            else { currentUser = name.trim(); notice = ""; page = "home" }
                        }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Entrar en la demostración") }
                        if (notice.isNotBlank()) Text(notice, color = Color(0xFFFFB4AB), modifier = Modifier.padding(8.dp))
                        TextButton(onClick = { page = "welcome"; notice = "" }) { Text("Volver") }
                        Text("Los datos de acceso son ficticios y solo sirven para probar la interfaz.", color = Muted, fontSize = 11.sp, textAlign = TextAlign.Center)
                    }
                }
            }
            "home" -> {
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Mensajería", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                            Text("Hola, $currentUser", color = Muted, fontSize = 13.sp)
                        }
                        IconButton(onClick = { page = "settings" }) { Icon(Icons.Default.Settings, "Ajustes", tint = Mint) }
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = true, onClick = {}, label = { Text("Chats") }, leadingIcon = { Icon(Icons.Default.Chat, null) })
                        FilterChip(selected = false, onClick = { page = "contacts" }, label = { Text("Contactos") }, leadingIcon = { Icon(Icons.Default.People, null) })
                    }
                    LazyColumn(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        items(chats) { chat ->
                            Row(Modifier.fillMaxWidth().clickable { selectedChat = chat.name; page = "chat" }.padding(vertical = 13.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(48.dp).background(Bubble, CircleShape), contentAlignment = Alignment.Center) {
                                    Text(chat.name.take(1).uppercase(), color = Mint, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                                }
                                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                    Text(chat.name, fontWeight = FontWeight.SemiBold)
                                    Text(chat.preview, color = Muted, fontSize = 13.sp)
                                }
                                if (chat.unread > 0) Box(Modifier.background(Mint, CircleShape).padding(horizontal = 8.dp, vertical = 4.dp)) { Text(chat.unread.toString(), color = Navy, fontSize = 11.sp) }
                            }
                            HorizontalDivider(color = Color.White.copy(alpha=.07f))
                        }
                    }
                    Button(onClick = { page = "contacts" }, modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                        Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("Nuevo chat")
                    }
                    Text("DEMO LOCAL · Los mensajes no salen de este móvil", color = Muted, fontSize = 10.sp,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp), textAlign = TextAlign.Center)
                }
            }
            "chat" -> {
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxWidth().background(Panel).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { page = "home" }) { Icon(Icons.Default.ArrowBack, "Volver") }
                        Column(Modifier.weight(1f)) { Text(selectedChat, fontWeight = FontWeight.Bold); Text("Conversación de prueba", color = Muted, fontSize = 11.sp) }
                    }
                    if (activeMessages.isEmpty()) {
                        Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.Forum, null, tint = Mint, modifier = Modifier.size(42.dp))
                            Text("Empieza la conversación", fontWeight = FontWeight.SemiBold)
                            Text("Escribe abajo para probar el envío local.", color = Muted, fontSize = 12.sp)
                        }
                    } else {
                        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(activeMessages) { msg ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (msg.mine) Arrangement.End else Arrangement.Start) {
                                    Box(Modifier.widthIn(max = 290.dp).background(if (msg.mine) Mint else Panel, RoundedCornerShape(16.dp)).padding(12.dp)) {
                                        Text(msg.text, color = if (msg.mine) Navy else Color.White)
                                    }
                                }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = draft, onValueChange = { draft = it }, modifier = Modifier.weight(1f),
                            placeholder = { Text("Escribe un mensaje…") }, shape = RoundedCornerShape(24.dp), maxLines = 4)
                        IconButton(onClick = {
                            if (draft.isNotBlank()) {
                                messages.getOrPut(selectedChat) { mutableStateListOf() }.add(Message(draft.trim(), true))
                                val idx = chats.indexOfFirst { it.name == selectedChat }
                                if (idx >= 0) chats[idx] = chats[idx].copy(preview = draft.trim(), unread = 0)
                                draft = ""
                            }
                        }) { Icon(Icons.Default.Send, "Enviar", tint = Mint) }
                    }
                }
            }
            "contacts" -> {
                Column(Modifier.fillMaxSize().padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { page = "home" }) { Icon(Icons.Default.ArrowBack, "Volver") }
                        Text("Contactos", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = newContact, onValueChange = { newContact = it }, modifier = Modifier.weight(1f), label = { Text("Nombre del contacto") }, singleLine = true)
                        IconButton(onClick = {
                            if (newContact.isNotBlank() && !contacts.contains(newContact.trim())) {
                                contacts.add(newContact.trim()); chats.add(0, Chat(newContact.trim(), "Nuevo contacto")); newContact = ""
                            }
                        }) { Icon(Icons.Default.AddCircle, "Añadir", tint = Mint) }
                    }
                    Spacer(Modifier.height(12.dp))
                    LazyColumn {
                        items(contacts) { contact ->
                            Row(Modifier.fillMaxWidth().clickable {
                                if (chats.none { it.name == contact }) chats.add(0, Chat(contact, "Nueva conversación"))
                                selectedChat = contact; page = "chat"
                            }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AccountCircle, null, tint = Mint, modifier = Modifier.size(34.dp))
                                Text(contact, modifier = Modifier.padding(start = 12.dp).weight(1f))
                                Icon(Icons.Default.Chat, null, tint = Muted)
                            }
                            HorizontalDivider(color = Color.White.copy(alpha=.08f))
                        }
                    }
                }
            }
            "settings" -> {
                Column(Modifier.fillMaxSize().padding(22.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { page = "home" }) { Icon(Icons.Default.ArrowBack, "Volver") }
                        Text("Ajustes", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(18.dp))
                    Text("Perfil", color = Mint, fontWeight = FontWeight.Bold)
                    Text(currentUser, fontSize = 20.sp)
                    Spacer(Modifier.height(18.dp))
                    SettingLine("Privacidad", "Pantalla de demostración")
                    SettingLine("Notificaciones", "No conectadas en esta versión")
                    SettingLine("Copias de seguridad", "No configuradas")
                    SettingLine("Versión", "Prototipo interactivo 0.2")
                    Spacer(Modifier.height(20.dp))
                    Text("Esta versión permite explorar pantallas, crear contactos y escribir mensajes guardados temporalmente en la sesión. No tiene servidor, cuentas reales, cifrado de extremo a extremo ni comunicación entre móviles.", color = Muted, fontSize = 13.sp)
                    Spacer(Modifier.height(20.dp))
                    OutlinedButton(onClick = { page = "welcome"; name = ""; credential = ""; password = "" }, modifier = Modifier.fillMaxWidth()) { Text("Cerrar sesión de prueba") }
                }
            }
        }
    }
}

@Composable
private fun AccessButton(title: String, detail: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().height(64.dp), shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Mint)) {
        Icon(icon, null, tint = Navy)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(title, color = Navy, fontWeight = FontWeight.Bold)
            Text(detail, color = Navy.copy(alpha=.72f), fontSize = 11.sp)
        }
    }
}

@Composable
private fun SettingLine(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Text(title, fontWeight = FontWeight.SemiBold)
        Text(subtitle, color = Muted, fontSize = 12.sp)
    }
    HorizontalDivider(color = Color.White.copy(alpha=.08f))
}
