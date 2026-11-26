package com.proyecto.mensajeria

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Navy = Color(0xFF172554)
private val Blue = Color(0xFF4776E6)
private val Lilac = Color(0xFF8B5CF6)
private val SurfaceSoft = Color(0xFFF4F6FF)

class CajumaHomeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(244, 246, 255)
        window.navigationBarColor = android.graphics.Color.rgb(244, 246, 255)
        window.decorView.systemUiVisibility = android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        setContent { CajumaApp { message -> Toast.makeText(this, message, Toast.LENGTH_SHORT).show() } }
    }
}

private data class DemoChat(val name: String, val preview: String, val time: String, val emoji: String, val unread: Int = 0)
private data class ChatMessage(val text: String, val mine: Boolean)

@Composable
private fun CajumaApp(notify: (String) -> Unit) {
    var tab by remember { mutableStateOf("Chats") }
    var selected by remember { mutableStateOf<String?>(null) }
    val chats = remember { mutableStateListOf(
        DemoChat("Mamá", "¡Que tengas un buen día! 💙", "09:42", "👩", 2),
        DemoChat("Lucía", "¿Jugamos esta tarde?", "Ayer", "🦋", 1),
        DemoChat("Grupo clase", "Pablo: ¡Hecho!", "Ayer", "🎒"),
        DemoChat("Alex", "Te he enviado una foto", "Lun", "🛹")
    ) }
    val messages = remember { mutableStateMapOf<String, SnapshotStateList<ChatMessage>>() }
    MaterialTheme(colorScheme = lightColorScheme(primary = Blue, secondary = Lilac, background = SurfaceSoft, surface = Color.White)) {
        Surface(Modifier.fillMaxSize(), color = SurfaceSoft) {
            if (selected != null) {
                val name = selected!!
                val thread = messages.getOrPut(name) { mutableStateListOf(ChatMessage("¡Hola! 👋 Este es el espacio de chat de CAJUMA.", false)) }
                ChatScreen(name, thread, onBack = { selected = null }, onSend = { text -> thread.add(ChatMessage(text, true)) })
            } else {
                Column(Modifier.fillMaxSize()) {
                    Header(tab)
                    when (tab) {
                        "Chats" -> ChatsScreen(chats, onOpen = { selected = it })
                        "Llamadas" -> CallsScreen(notify)
                        "CAJUMA IA" -> AiScreen()
                        else -> FamilyScreen(notify)
                    }
                    NavigationBar(containerColor = Color.White, tonalElevation = 8.dp) {
                        listOf("Chats" to "💬", "Llamadas" to "📞", "CAJUMA IA" to "✨", "Familia" to "🛡️").forEach { (label, icon) ->
                            NavigationBarItem(selected = tab == label, onClick = { tab = label }, icon = { Text(icon, fontSize = 20.sp) }, label = { Text(label, fontSize = 10.sp) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(tab: String) {
    Column(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(Blue, Lilac))).padding(start = 22.dp, end = 22.dp, top = 24.dp, bottom = 22.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("CAJUMA", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
            Spacer(Modifier.weight(1f))
            Text("● Conectado", color = Color.White.copy(alpha = .9f), fontSize = 12.sp)
        }
        Spacer(Modifier.height(18.dp))
        Text(when(tab) { "Chats" -> "¡Hola! ¿Con quién hablamos?"; "Llamadas" -> "Siempre cerca de los tuyos"; "CAJUMA IA" -> "Tu asistente de confianza"; else -> "Un espacio seguro para todos" }, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Text(when(tab) { "Chats" -> "Tus conversaciones"; "Llamadas" -> "Audio y vídeo"; "CAJUMA IA" -> "Pregunta lo que necesites"; else -> "Familia y protección" }, color = Color.White.copy(alpha = .85f), fontSize = 13.sp)
    }
}

@Composable
private fun ColumnScope.ChatsScreen(chats: List<DemoChat>, onOpen: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    Column(Modifier.weight(1f).fillMaxWidth().padding(16.dp)) {
        Surface(shape = RoundedCornerShape(18.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("⌕", fontSize = 22.sp, color = Blue); Spacer(Modifier.width(10.dp))
                BasicTextField(query, { query = it }, singleLine = true, modifier = Modifier.fillMaxWidth(), decorationBox = { inner -> if(query.isEmpty()) Text("Buscar chats o amigos", color = Color.Gray); inner() })
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("MENSAJES RECIENTES", color = Navy, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Spacer(Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(chats.filter { it.name.contains(query, true) || it.preview.contains(query, true) }) { chat ->
                Surface(color = Color.White, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().clickable { onOpen(chat.name) }) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(50.dp).background(Color(0xFFE9EDFF), CircleShape), contentAlignment = Alignment.Center) { Text(chat.emoji, fontSize = 25.sp) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) { Text(chat.name, color = Navy, fontWeight = FontWeight.Bold, fontSize = 15.sp); Spacer(Modifier.height(4.dp)); Text(chat.preview, color = Color.Gray, fontSize = 12.sp, maxLines = 1) }
                        Column(horizontalAlignment = Alignment.End) { Text(chat.time, color = Color.Gray, fontSize = 10.sp); if(chat.unread > 0) { Spacer(Modifier.height(6.dp)); Box(Modifier.size(21.dp).background(Blue, CircleShape), contentAlignment = Alignment.Center) { Text(chat.unread.toString(), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold) } } }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatScreen(name: String, messages: List<ChatMessage>, onBack: () -> Unit, onSend: (String) -> Unit) {
    var draft by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(SurfaceSoft)) {
        Row(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(Blue, Lilac))).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("‹", color = Color.White, fontSize = 32.sp, modifier = Modifier.clickable { onBack() })
            Spacer(Modifier.width(14.dp)); Column { Text(name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp); Text("Conversación", color = Color.White.copy(alpha = .8f), fontSize = 11.sp) }
            Spacer(Modifier.weight(1f)); Text("📞", Modifier.clickable { }, fontSize = 22.sp); Spacer(Modifier.width(14.dp)); Text("🎥", Modifier.clickable { }, fontSize = 22.sp)
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            items(messages) { msg ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if(msg.mine) Arrangement.End else Arrangement.Start) {
                    Surface(color = if(msg.mine) Color(0xFFDDE7FF) else Color.White, shape = RoundedCornerShape(18.dp)) { Text(msg.text, Modifier.widthIn(max = 280.dp).padding(horizontal = 14.dp, vertical = 11.dp), color = Navy, fontSize = 14.sp) }
                }
            }
        }
        Row(Modifier.fillMaxWidth().background(Color.White).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(Modifier.weight(1f), color = SurfaceSoft, shape = RoundedCornerShape(24.dp)) { BasicTextField(draft, { draft = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp), decorationBox = { inner -> if(draft.isEmpty()) Text("Escribe un mensaje…", color = Color.Gray); inner() }) }
            Spacer(Modifier.width(8.dp))
            Surface(color = Blue, shape = CircleShape, modifier = Modifier.size(46.dp).clickable { val value = draft.trim(); if(value.isNotEmpty()) { onSend(value); draft = "" } }) { Box(contentAlignment = Alignment.Center) { Text("➤", color = Color.White, fontSize = 20.sp) } }
        }
    }
}

@Composable
private fun ColumnScope.CallsScreen(notify: (String) -> Unit) {
    Column(Modifier.weight(1f).fillMaxWidth().padding(18.dp)) {
        Surface(color = Color.White, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Text("📞  Llamadas de audio", color = Navy, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("Llamadas gratuitas a través de Internet.", color = Color.Gray, fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
                Button(onClick = { notify("Las llamadas seguras se habilitarán al conectar el servicio de comunicaciones.") }, modifier = Modifier.fillMaxWidth()) { Text("Iniciar llamada") }
                Spacer(Modifier.height(12.dp))
                Text("🎥  Videollamadas", color = Navy, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("Conecta cara a cara con tus contactos autorizados.", color = Color.Gray, fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = { notify("Las videollamadas seguras se habilitarán al conectar el servicio.") }, modifier = Modifier.fillMaxWidth()) { Text("Iniciar videollamada") }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("Las llamadas necesitan conexión Wi-Fi o Internet móvil. No consumen minutos de tu tarifa.", color = Navy, fontSize = 13.sp)
    }
}

@Composable
private fun ColumnScope.AiScreen() {
    var question by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("¡Hola! Soy CAJUMA IA. Puedo ayudarte con ideas, dudas y consejos para navegar con seguridad. La conexión con el asistente inteligente estará disponible al configurar el servicio.") }
    Column(Modifier.weight(1f).fillMaxWidth().padding(16.dp)) {
        Surface(color = Color.White, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Text("✨  Hola, soy CAJUMA", color = Navy, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp)); Text(answer, color = Color.DarkGray, fontSize = 14.sp)
                Spacer(Modifier.height(18.dp))
                BasicTextField(question, { question = it }, Modifier.fillMaxWidth().background(SurfaceSoft, RoundedCornerShape(14.dp)).padding(14.dp), decorationBox = { inner -> if(question.isEmpty()) Text("Escribe tu pregunta…", color = Color.Gray); inner() })
                Spacer(Modifier.height(10.dp))
                Button(onClick = { if(question.isNotBlank()) { answer = "He recibido tu pregunta: «$question». El asistente online se conectará en la siguiente fase."; question = "" } }, modifier = Modifier.fillMaxWidth()) { Text("Enviar pregunta") }
            }
        }
    }
}

@Composable
private fun ColumnScope.FamilyScreen(notify: (String) -> Unit) {
    Column(Modifier.weight(1f).fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf("🛡️  Contactos autorizados" to "Solo personas aprobadas podrán contactar contigo.", "🔒  Privacidad" to "Tu perfil y tus conversaciones deben estar protegidos.", "🚩  Bloquear y denunciar" to "Pide ayuda si alguien te incomoda.", "👨‍👩‍👧  Espacio familiar" to "Herramientas para acompañar y proteger.").forEach { (title, desc) ->
            Surface(color = Color.White, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().clickable { notify("Esta opción formará parte del panel de seguridad familiar.") }) {
                Column(Modifier.padding(16.dp)) { Text(title, color = Navy, fontWeight = FontWeight.Bold, fontSize = 15.sp); Spacer(Modifier.height(5.dp)); Text(desc, color = Color.Gray, fontSize = 12.sp) }
            }
        }
    }
}
