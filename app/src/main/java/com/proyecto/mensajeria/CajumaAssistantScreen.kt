package com.proyecto.mensajeria

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

data class CajumaAssistantMessage(val text: String, val fromUser: Boolean)

@Composable
fun CajumaAssistantDialog(
    messages: List<CajumaAssistantMessage>,
    loading: Boolean,
    darkTheme: Boolean,
    onSend: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember { mutableStateOf("") }
    val background = if (darkTheme) Color(0xFF101D2E) else Color(0xFFF5F8FC)
    val surface = if (darkTheme) Color(0xFF1B2D43) else Color.White
    val ink = if (darkTheme) Color(0xFFF2F6FC) else Color(0xFF132238)
    val muted = if (darkTheme) Color(0xFFB0C0D0) else Color(0xFF607086)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.92f).padding(horizontal = 12.dp),
            shape = RoundedCornerShape(28.dp),
            color = background,
            tonalElevation = 8.dp
        ) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(15.dp), color = Color(0xFF176D79)) {
                        Icon(Icons.Default.AutoAwesome, null, tint = Color.White, modifier = Modifier.padding(11.dp))
                    }
                    Column(Modifier.weight(1f).padding(start = 11.dp)) {
                        Text("CAJUMA IA", color = ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text("Tu asistente dentro de CAJUMA", color = muted, fontSize = 11.sp)
                    }
                    TextButton(onClick = onDismiss) { Text("Cerrar", color = muted) }
                }
                Spacer(Modifier.height(12.dp))
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp), reverseLayout = false) {
                    if (messages.isEmpty()) {
                        item {
                            Surface(color = surface, shape = RoundedCornerShape(18.dp)) {
                                Column(Modifier.padding(16.dp)) {
                                    Text("¡Hola! 👋 ¿Qué necesitas?", color = ink, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                                    Spacer(Modifier.height(8.dp))
                                    Text("Puedo ayudarte a localizar contactos de tu agenda, buscar mensajes en tus conversaciones y responder preguntas sobre CAJUMA.", color = muted, fontSize = 13.sp)
                                    Spacer(Modifier.height(10.dp))
                                    Text("Prueba: «Busca a Marta en mi agenda»", color = Color(0xFF1686A0), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                    items(messages) { item ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = if (item.fromUser) Arrangement.End else Arrangement.Start) {
                            Surface(
                                color = if (item.fromUser) Color(0xFF176D79) else surface,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.widthIn(max = 310.dp)
                            ) {
                                Text(item.text, color = if (item.fromUser) Color.White else ink, modifier = Modifier.padding(13.dp), fontSize = 14.sp)
                            }
                        }
                    }
                    if (loading) item {
                        Text("CAJUMA IA está pensando…", color = muted, fontSize = 12.sp, modifier = Modifier.padding(8.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Escribe lo que necesitas…") },
                        shape = RoundedCornerShape(18.dp),
                        singleLine = false,
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { if (draft.isNotBlank() && !loading) { onSend(draft.trim()); draft = "" } })
                    )
                    Spacer(Modifier.width(8.dp))
                    FilledIconButton(
                        onClick = { if (draft.isNotBlank() && !loading) { onSend(draft.trim()); draft = "" } },
                        enabled = draft.isNotBlank() && !loading,
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFF176D79))
                    ) { Icon(Icons.AutoMirrored.Filled.Send, "Enviar", tint = Color.White) }
                }
                Spacer(Modifier.height(7.dp))
                Text("La agenda y los mensajes se buscan primero en el dispositivo. Solo se comparte con la IA el resultado necesario para responder a tu petición.", color = muted, fontSize = 10.sp)
            }
        }
    }
}
