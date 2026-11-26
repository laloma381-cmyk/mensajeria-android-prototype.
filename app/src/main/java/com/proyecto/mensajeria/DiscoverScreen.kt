package com.proyecto.mensajeria

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun CajumaDiscoverScreen(onOpenKidsZone: () -> Unit, isDarkTheme: Boolean) {
    val background = if (isDarkTheme) Color(0xFF081321) else Color(0xFFF4F7FA)
    val panel = if (isDarkTheme) Color(0xFF17283D) else Color.White
    val ink = if (isDarkTheme) Color(0xFFF2F6FC) else Color(0xFF0F172A)
    val muted = if (isDarkTheme) Color(0xFF9AADC1) else Color(0xFF475569)
    val accent = Color(0xFF36A9F5)
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("🌈 Descubrir", color = ink, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
            Text("Encuentra espacios para compartir en CAJUMA", color = muted, fontSize = 12.sp)
        }
        item {
            DiscoverCard("Canales", "Novedades y publicaciones de tus espacios familiares", "📣", Icons.Default.Explore, panel, ink, muted, accent)
        }
        item {
            DiscoverCard("Grupos", "Explora conversaciones y comunidades familiares", "👨‍👩‍👧‍👦", Icons.Default.Groups, panel, ink, muted, accent)
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenKidsZone),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Column(
                    Modifier.fillMaxWidth().background(
                        Brush.linearGradient(listOf(Color(0xFF4A2C91), Color(0xFFB23E79), Color(0xFFEF795F)))
                    ).padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Text("EXCLUSIVO PASE VIP", color = Color(0xFFFFF1A8), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                    Text("🎨🎮 Zona Infantil VIP", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Pizarra para dibujar, plantillas para colorear y puzzles para jugar sin anuncios.", color = Color.White, fontSize = 12.sp)
                    Surface(color = Color.White.copy(alpha = .18f), shape = RoundedCornerShape(14.dp)) {
                        Text("Entrar en la zona infantil  →", color = Color.White, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
                    }
                }
            }
        }
        item {
            DiscoverCard("Chats en familia", "Continúa tus conversaciones privadas con las personas que conoces", "💬", Icons.Default.Forum, panel, ink, muted, accent)
        }
        item {
            Text("CAJUMA · Sin anuncios ni enlaces externos", color = muted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun DiscoverCard(title: String, subtitle: String, emoji: String, icon: androidx.compose.ui.graphics.vector.ImageVector, panel: Color, ink: Color, muted: Color, accent: Color) {
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = panel)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, fontSize = 28.sp)
            Column(Modifier.weight(1f).padding(start = 13.dp)) {
                Text(title, color = ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(subtitle, color = muted, fontSize = 12.sp)
            }
            Icon(icon, null, tint = accent)
        }
    }
}
