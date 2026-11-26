package com.proyecto.mensajeria

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SportsEsports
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
fun CajumaDiscoverScreen(
    onOpenGames: () -> Unit,
    onOpenFamily: () -> Unit = {}
) {
    val background = Color(0xFFF4F8FF)
    val ink = Color(0xFF24304A)
    val muted = Color(0xFF68758F)
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(background),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("¡Hola! 👋", color = ink, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
            Text("Este es tu espacio para imaginar, aprender y divertirte.", color = muted, fontSize = 14.sp)
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Column(
                    Modifier.fillMaxWidth().background(
                        Brush.linearGradient(listOf(Color(0xFF6257D9), Color(0xFF9A62D6), Color(0xFFFF8B9B)))
                    ).padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(color = Color.White.copy(alpha = .20f), shape = RoundedCornerShape(50)) {
                        Text("✨ CAJUMA · TU MUNDO", color = Color.White, fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                    }
                    Text("¡Crea, juega y comparte!", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Juega, dibuja y comparte tus ideas con toda la comunidad.", color = Color.White.copy(alpha = .94f), fontSize = 14.sp)
                    Button(
                        onClick = onOpenGames,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF6257D9)),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Default.SportsEsports, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Explorar actividades", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            Text("¿Qué te apetece hoy?", color = ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        item {
            YouthFeatureCard(
                title = "Retos y puzles",
                subtitle = "Pon a prueba tu ingenio con los puzzles.",
                emoji = "🧩",
                icon = Icons.Default.Extension,
                colors = listOf(Color(0xFFE7F4FF), Color(0xFFDDEBFF)),
                onClick = onOpenKidsZone
            )
        }
        item {
            YouthFeatureCard(
                title = "Pizarra creativa",
                subtitle = "Usa la pizarra para dar vida a tus ideas.",
                emoji = "🎨",
                icon = Icons.Default.Palette,
                colors = listOf(Color(0xFFFFECF2), Color(0xFFFFE0E9)),
                onClick = onOpenKidsZone
            )
        }
        item {
            YouthFeatureCard(
                title = "Descubre y aprende",
                subtitle = "Un espacio para la curiosidad y la creatividad.",
                emoji = "🚀",
                icon = Icons.Default.School,
                colors = listOf(Color(0xFFE6F8EF), Color(0xFFD9F2E6)),
                onClick = onOpenKidsZone
            )
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenFamily),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF4D9))
            ) {
                Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("💛", fontSize = 30.sp)
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text("Mi familia", color = ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text("Habla con las personas de confianza de tu familia.", color = muted, fontSize = 12.sp)
                    }
                    Icon(Icons.Default.FamilyRestroom, null, tint = Color(0xFFB47B20))
                }
            }
        }
        item {
            Text("CAJUMA · Un espacio positivo, creativo y seguro.", color = muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun YouthFeatureCard(
    title: String,
    subtitle: String,
    emoji: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    colors: List<Color>,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Row(
            Modifier.fillMaxWidth().background(Brush.linearGradient(colors)).padding(17.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(emoji, fontSize = 31.sp)
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(title, color = Color(0xFF26334D), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(subtitle, color = Color(0xFF586783), fontSize = 12.sp)
            }
            Icon(icon, null, tint = Color(0xFF5363A5))
        }
    }
}
