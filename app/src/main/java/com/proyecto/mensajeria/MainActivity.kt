package com.proyecto.mensajeria

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Navy = Color(0xFF101827)
private val Panel = Color(0xFF1B293B)
private val Mint = Color(0xFF66E0C2)
private val Muted = Color(0xFFB8C5D6)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Mint,
                background = Navy,
                surface = Panel,
                onPrimary = Navy,
                onBackground = Color.White,
                onSurface = Color.White
            )) {
                WelcomeScreen()
            }
        }
    }
}

@Composable
private fun WelcomeScreen() {
    Surface(modifier = Modifier.fillMaxSize(), color = Navy) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .background(Mint.copy(alpha = 0.14f), RoundedCornerShape(28.dp))
                    .padding(22.dp)
            ) {
                Icon(Icons.Default.Lock, contentDescription = "Privacidad",
                    tint = Mint, modifier = Modifier.height(42.dp))
            }
            Spacer(Modifier.height(28.dp))
            Text(
                "Tu espacio para comunicarte",
                fontSize = 27.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "Mensajes, llamadas y una inteligencia artificial útil. " +
                    "Con privacidad y sin obligación de usar un número de teléfono.",
                color = Muted,
                textAlign = TextAlign.Center,
                lineHeight = 23.sp
            )
            Spacer(Modifier.height(32.dp))

            AccessOption(
                title = "Continuar con teléfono",
                detail = "Verificación mediante SMS",
                icon = { Icon(Icons.Default.PhoneAndroid, contentDescription = null) },
                onClickLabel = "Opción preparada: teléfono"
            )
            Spacer(Modifier.height(12.dp))
            AccessOption(
                title = "Continuar con correo",
                detail = "Verificación mediante email",
                icon = { Icon(Icons.Default.Email, contentDescription = null) },
                onClickLabel = "Opción preparada: correo"
            )
            Spacer(Modifier.height(12.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = Panel),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = Mint)
                        Text("  Sin teléfono ni correo", fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Crear una cuenta con nombre de usuario y claves de recuperación.",
                        color = Muted,
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Mint)
                    ) {
                        Text("Crear cuenta privada")
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            Text(
                "PROTOTIPO INICIAL · El registro y los mensajes todavía no están conectados a un servidor.",
                color = Muted.copy(alpha = 0.75f),
                fontSize = 11.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun AccessOption(
    title: String,
    detail: String,
    icon: @Composable () -> Unit,
    onClickLabel: String
) {
    Button(
        onClick = { },
        modifier = Modifier.fillMaxWidth().height(62.dp),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Mint)
    ) {
        icon()
        Column(
            modifier = Modifier.weight(1f).padding(start = 14.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(title, fontWeight = FontWeight.Bold, color = Navy)
            Text(detail, fontSize = 12.sp, color = Navy.copy(alpha = 0.75f))
        }
    }
}
