package com.proyecto.mensajeria

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

private val AdminNavy = Color(0xFF0D1B2A)
private val AdminPanel = Color(0xFF1B263B)
private val AdminBlue = Color(0xFF36A9F5)
private val AdminMuted = Color(0xFFB7C7D8)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CajumaOwnerAdminScreen(api: SupabaseApi, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) }
    var users by remember { mutableStateOf<List<CajumaAdminUser>>(emptyList()) }
    var overview by remember { mutableStateOf<CajumaAdminOverview?>(null) }
    var search by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<CajumaAdminUser?>(null) }
    val ownerId = api.user?.id.orEmpty()

    fun refresh() {
        scope.launch {
            busy = true
            notice = ""
            try {
                users = api.adminListUsers()
                overview = api.adminGetReports()
            } catch (e: Exception) {
                notice = e.message ?: "No se pudo cargar el panel de administración."
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(Unit) { refresh() }

    val filtered = users.filter {
        search.isBlank() || listOf(it.displayName, it.username, it.email, it.phone)
            .any { value -> value.contains(search.trim(), ignoreCase = true) }
    }

    Scaffold(
        containerColor = AdminNavy,
        topBar = {
            TopAppBar(
                title = { Column {
                    Text("Panel de Gestión", color = Color.White, fontWeight = FontWeight.Bold)
                    Text("Administración exclusiva del dueño", color = AdminMuted, fontSize = 11.sp)
                } },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Volver", tint = Color.White) } },
                actions = { IconButton(onClick = { refresh() }, enabled = !busy) { Icon(Icons.Default.Refresh, "Actualizar", tint = Color.White) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AdminNavy)
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 12.dp)) {
            TabRow(selectedTabIndex = tab, containerColor = AdminNavy, contentColor = AdminBlue) {
                listOf("Usuarios", "Soporte", "Moderación").forEachIndexed { index, title ->
                    Tab(selected = tab == index, onClick = { tab = index }, text = {
                        Text(title, color = if (tab == index) Color.White else AdminMuted, fontSize = 11.sp)
                    })
                }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = AdminBlue)
            if (notice.isNotBlank()) Text(notice, color = Color(0xFFFFB4AB), fontSize = 12.sp, modifier = Modifier.padding(8.dp))
            when (tab) {
                0, 1 -> {
                    OutlinedTextField(
                        value = search, onValueChange = { search = it },
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp),
                        placeholder = { Text("Buscar nombre, @usuario, correo o teléfono", color = AdminMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                            focusedBorderColor = AdminBlue, unfocusedBorderColor = AdminMuted,
                            focusedLabelColor = AdminBlue, unfocusedLabelColor = AdminMuted,
                            cursorColor = AdminBlue
                        )
                    )
                    Text(if (tab == 0) "REGISTROS: ${filtered.size} de ${users.size}" else "ACCIONES DE SOPORTE",
                        color = AdminMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 7.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                        items(filtered, key = { it.id }) { user ->
                            AdminUserCard(
                                user = user,
                                supportMode = tab == 1,
                                isOwner = user.id == ownerId,
                                onRecovery = {
                                    scope.launch {
                                        busy = true
                                        runCatching { api.adminSendPasswordReset(user.id) }
                                            .onSuccess { notice = "Correo de recuperación enviado a ${user.email}." }
                                            .onFailure { notice = it.message ?: "No se pudo enviar el correo." }
                                        busy = false
                                    }
                                },
                                onToggleVip = {
                                    scope.launch {
                                        busy = true
                                        runCatching { api.adminSetUserVip(user.id, !user.isVip) }
                                            .onSuccess {
                                                users = users.map { if (it.id == user.id) it.copy(isVip = !user.isVip) else it }
                                                notice = if (user.isVip) "VIP desactivado." else "VIP activado: acceso premium gratuito."
                                            }
                                            .onFailure { notice = it.message ?: "No se pudo cambiar el estado VIP." }
                                        busy = false
                                    }
                                },
                                onToggleStatus = {
                                    scope.launch {
                                        busy = true
                                        runCatching { api.adminToggleUserStatus(user.id, !user.isSuspended) }
                                            .onSuccess {
                                                users = users.map { if (it.id == user.id) it.copy(isSuspended = !user.isSuspended) else it }
                                                notice = if (user.isSuspended) "Acceso reactivado." else "Usuario bloqueado."
                                            }
                                            .onFailure { notice = it.message ?: "No se pudo cambiar el estado." }
                                        busy = false
                                    }
                                },
                                onDelete = { deleteTarget = user }
                            )
                        }
                        if (filtered.isEmpty() && !busy) item {
                            Text("No hay usuarios que coincidan con la búsqueda.", color = AdminMuted, modifier = Modifier.padding(18.dp))
                        }
                    }
                }
                else -> {
                    val stats = overview
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp)) {
                        item {
                            Text("ACTIVIDAD GENERAL", color = AdminMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                                AdminStat("Usuarios", stats?.totalUsers ?: users.size, Modifier.weight(1f))
                                AdminStat("Activos", stats?.activeUsers ?: 0, Modifier.weight(1f))
                                AdminStat("Bloqueados", stats?.suspendedUsers ?: 0, Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                                AdminStat("Mensajes", stats?.totalMessages ?: 0, Modifier.weight(1f))
                                AdminStat("Denuncias abiertas", stats?.openReports ?: 0, Modifier.weight(1f))
                            }
                            Text("DENUNCIAS RECIBIDAS", color = AdminMuted, fontSize = 10.sp,
                                fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
                        }
                        items(stats?.reports.orEmpty(), key = { it.id }) { report ->
                            Card(colors = CardDefaults.cardColors(containerColor = AdminPanel), shape = RoundedCornerShape(14.dp)) {
                                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                                    Text(report.reason.ifBlank { "Denuncia sin descripción" }, color = Color.White, fontWeight = FontWeight.SemiBold)
                                    Text("Denunciante: ${report.reporterName} · Usuario señalado: ${report.reportedName}",
                                        color = AdminMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp))
                                    Text("Estado: ${report.status.ifBlank { "Pendiente" }} · ${report.createdAt.replace("T", " ").take(16)}",
                                        color = AdminBlue, fontSize = 10.sp, modifier = Modifier.padding(top = 5.dp))
                                    if (report.adminNote.isNotBlank()) Text("Nota: ${report.adminNote}", color = AdminMuted, fontSize = 11.sp)
                                }
                            }
                        }
                        if (stats?.reports.isNullOrEmpty()) item {
                            Text("No hay denuncias registradas.", color = AdminMuted, modifier = Modifier.padding(16.dp))
                        }
                    }
                }
            }
        }
    }

    if (deleteTarget != null) {
        val target = deleteTarget!!
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Eliminar cuenta") },
            text = { Text("Se eliminará la cuenta de ${target.email} y sus datos asociados según las reglas de Supabase. Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget = null
                    scope.launch {
                        busy = true
                        runCatching { api.adminDeleteUser(target.id) }
                            .onSuccess { users = users.filterNot { it.id == target.id }; notice = "Cuenta eliminada." }
                            .onFailure { notice = it.message ?: "No se pudo eliminar la cuenta." }
                        busy = false
                    }
                }) { Text("Eliminar", color = Color(0xFFB3261E)) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun AdminUserCard(
    user: CajumaAdminUser,
    supportMode: Boolean,
    isOwner: Boolean,
    onRecovery: () -> Unit,
    onToggleStatus: () -> Unit,
    onToggleVip: () -> Unit,
    onDelete: () -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = AdminPanel), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(46.dp).clip(CircleShape).background(AdminBlue), contentAlignment = Alignment.Center) {
                    if (user.avatarUrl.isNotBlank()) AsyncImage(user.avatarUrl, "Foto de perfil", Modifier.fillMaxSize().clip(CircleShape))
                    else Text(user.displayName.take(1).ifBlank { "?" }.uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
                }
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(user.displayName.ifBlank { "Sin nombre" }, color = Color.White, fontWeight = FontWeight.Bold)
                    Text("@${user.username.ifBlank { "sin_usuario" }}", color = AdminBlue, fontSize = 11.sp)
                }
                Surface(color = if (user.isSuspended) Color(0xFF7F1D1D) else Color(0xFF14532D), shape = RoundedCornerShape(20.dp)) {
                    Text(if (user.isSuspended) "Bloqueado" else "Activo", color = Color.White, fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
                }
            }
            Text(user.email, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(top = 9.dp))
            Text("Teléfono: ${user.phone.ifBlank { "No indicado" }}", color = AdminMuted, fontSize = 11.sp)
            Text("Alta: ${user.createdAt.replace("T", " ").take(16)}", color = AdminMuted, fontSize = 10.sp)
            Text("Última actividad: ${user.lastSignInAt.replace("T", " ").take(16).ifBlank { "Sin registro" }}",
                color = AdminMuted, fontSize = 10.sp)
            if (!supportMode && !isOwner) {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Acceso VIP gratuito", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        Text("Desbloquea las ventajas premium de CAJUMA", color = AdminMuted, fontSize = 10.sp)
                    }
                    Switch(checked = user.isVip, onCheckedChange = { onToggleVip() })
                }
            }
            if (supportMode && !isOwner) {
                HorizontalDivider(color = Color(0xFF34465C), modifier = Modifier.padding(vertical = 9.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onRecovery, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 5.dp)) {
                        Text("Recuperar", fontSize = 10.sp)
                    }
                    OutlinedButton(onClick = onToggleStatus, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 5.dp)) {
                        Text(if (user.isSuspended) "Desbloquear" else "Bloquear", fontSize = 10.sp)
                    }
                    OutlinedButton(onClick = onDelete, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 5.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFF8A80))) {
                        Text("Eliminar", fontSize = 10.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminStat(title: String, value: Int, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = AdminPanel), shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Text(value.toString(), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(title, color = AdminMuted, fontSize = 10.sp)
        }
    }
}
