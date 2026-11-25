package com.proyecto.mensajeria

import androidx.compose.foundation.background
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
    var moderation by remember { mutableStateOf<List<CajumaModerationItem>>(emptyList()) }
    var announcements by remember { mutableStateOf<List<CajumaGlobalAnnouncement>>(emptyList()) }
    var search by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<CajumaAdminUser?>(null) }
    var announcementTitle by remember { mutableStateOf("") }
    var announcementMessage by remember { mutableStateOf("") }
    var confirmModeration by remember { mutableStateOf<CajumaModerationItem?>(null) }
    val ownerId = api.user?.id.orEmpty()

    fun refresh() {
        scope.launch {
            busy = true
            notice = ""
            try {
                if (!api.isSuperAdmin()) throw IllegalStateException("Supabase no confirma el rol super_admin.")
                users = api.adminListUsers()
                overview = api.adminGetReports()
                moderation = api.adminLoadModerationItems()
                announcements = api.adminListAnnouncements()
            } catch (e: Exception) {
                notice = e.message ?: "No se pudo cargar el panel."
            } finally { busy = false }
        }
    }
    LaunchedEffect(Unit) { refresh() }

    val filtered = users.filter {
        search.isBlank() || listOf(it.displayName, it.username, it.email, it.phone)
            .any { value -> value.contains(search.trim(), ignoreCase = true) }
    }
    val filteredModeration = moderation.filter {
        search.isBlank() || it.title.contains(search, true) || it.detail.contains(search, true) || it.kind.contains(search, true)
    }

    Scaffold(
        containerColor = AdminNavy,
        topBar = {
            TopAppBar(
                modifier = Modifier.statusBarsPadding(),
                title = { Column {
                    Text("Panel de Gestión", color = Color.White, fontWeight = FontWeight.Bold)
                    Text("Superadministración verificada", color = AdminMuted, fontSize = 11.sp)
                } },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Volver", tint = Color.White) } },
                actions = { IconButton(onClick = { refresh() }, enabled = !busy) { Icon(Icons.Default.Refresh, "Actualizar", tint = Color.White) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AdminNavy)
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).navigationBarsPadding().padding(horizontal = 12.dp)) {
            TabRow(selectedTabIndex = tab, containerColor = AdminNavy, contentColor = AdminBlue) {
                listOf("Usuarios", "Soporte", "Moderación", "Avisos").forEachIndexed { index, title ->
                    Tab(selected = tab == index, onClick = { tab = index }, text = {
                        Text(title, color = if (tab == index) Color.White else AdminMuted, fontSize = 10.sp)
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
                            cursorColor = AdminBlue
                        )
                    )
                    if (tab == 0) {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                            item { Text("REGISTROS: ${filtered.size} de ${users.size}", color = AdminMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                            items(filtered, key = { it.id }) { user ->
                                AdminUserCard(user, false, user.id == ownerId,
                                    onRecovery = {}, onToggleStatus = {}, onDelete = {},
                                    onToggleVip = {
                                        scope.launch {
                                            busy = true
                                            runCatching { api.adminSetUserVip(user.id, !user.isVip) }
                                                .onSuccess { users = users.map { u -> if (u.id == user.id) u.copy(isVip = !user.isVip) else u }; notice = "Estado VIP actualizado." }
                                                .onFailure { notice = it.message ?: "No se pudo actualizar VIP." }
                                            busy = false
                                        }
                                    })
                            }
                        }
                    } else {
                        val reports = overview?.reports.orEmpty()
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AdminStat("Usuarios", overview?.totalUsers ?: users.size, Modifier.weight(1f))
                                    AdminStat("Activos", overview?.activeUsers ?: 0, Modifier.weight(1f))
                                    AdminStat("Bloqueados", overview?.suspendedUsers ?: 0, Modifier.weight(1f))
                                }
                                Text("SOPORTE Y MODERACIÓN DE CUENTAS", color = AdminBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 18.dp, bottom = 6.dp))
                            }
                            items(filtered, key = { "support:${it.id}" }) { user ->
                                AdminUserCard(user, true, user.id == ownerId,
                                    onRecovery = {
                                        scope.launch {
                                            busy = true
                                            runCatching { api.adminSendPasswordReset(user.id) }
                                                .onSuccess { notice = "Recuperación enviada a ${user.email}." }
                                                .onFailure { notice = it.message ?: "No se pudo enviar recuperación." }
                                            busy = false
                                        }
                                    },
                                    onToggleStatus = {
                                        scope.launch {
                                            busy = true
                                            runCatching { api.adminToggleUserStatus(user.id, !user.isSuspended) }
                                                .onSuccess {
                                                    users = users.map { u -> if (u.id == user.id) u.copy(isSuspended = !user.isSuspended) else u }
                                                    notice = if (user.isSuspended) "Cuenta desbloqueada." else "Cuenta bloqueada."
                                                }
                                                .onFailure { notice = it.message ?: "No se pudo cambiar el estado." }
                                            busy = false
                                        }
                                    },
                                    onToggleVip = {},
                                    onDelete = { deleteTarget = user })
                            }
                            item {
                                Text("DENUNCIAS ABIERTAS: ${overview?.openReports ?: 0}", color = AdminBlue, fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp, modifier = Modifier.padding(top = 12.dp))
                            }
                            items(reports, key = { "report:${it.id}" }) { report ->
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
                        }
                    }
                }
                2 -> {
                    OutlinedTextField(value = search, onValueChange = { search = it }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        placeholder = { Text("Filtrar mensajes, momentos o grupos", color = AdminMuted) }, singleLine = true)
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                        items(filteredModeration, key = { "${it.kind}:${it.id}" }) { item ->
                            Card(colors = CardDefaults.cardColors(containerColor = AdminPanel), shape = RoundedCornerShape(14.dp)) {
                                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                    Text(when(item.kind) { "message" -> "MENSAJE"; "story" -> "MOMENTO"; else -> "GRUPO / CANAL" },
                                        color = AdminBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Text(item.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 3)
                                    Text(item.detail, color = AdminMuted, fontSize = 10.sp)
                                    Text(item.createdAt.replace("T", " ").take(16), color = AdminMuted, fontSize = 10.sp)
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        TextButton(onClick = { confirmModeration = item }) {
                                            Text(if (item.kind == "message") "Eliminar mensaje" else if (item.kind == "story") "Eliminar momento" else "Eliminar grupo", color = Color(0xFFFF8A80))
                                        }
                                    }
                                }
                            }
                        }
                        if (filteredModeration.isEmpty()) item { Text("No hay contenido para moderar.", color = AdminMuted, modifier = Modifier.padding(16.dp)) }
                    }
                }
                else -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 10.dp, horizontal = 2.dp)) {
                        item {
                            Text("AVISO GLOBAL PARA TODOS LOS USUARIOS", color = AdminBlue, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            OutlinedTextField(announcementTitle, { announcementTitle = it }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                label = { Text("Título") }, singleLine = true)
                            OutlinedTextField(announcementMessage, { announcementMessage = it }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                label = { Text("Mensaje para todos") }, minLines = 3, maxLines = 5)
                            Button(onClick = {
                                scope.launch {
                                    busy = true
                                    runCatching { api.adminSendGlobalAnnouncement(announcementTitle, announcementMessage) }
                                        .onSuccess { announcementTitle = ""; announcementMessage = ""; notice = "Aviso global publicado."; announcements = api.adminListAnnouncements() }
                                        .onFailure { notice = it.message ?: "No se pudo publicar el aviso." }
                                    busy = false
                                }
                            }, enabled = !busy && announcementTitle.isNotBlank() && announcementMessage.isNotBlank(),
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Publicar aviso global") }
                            Text("Los avisos activos aparecen al abrir CAJUMA y se muestran una vez por dispositivo y aviso.",
                                color = AdminMuted, fontSize = 10.sp, modifier = Modifier.padding(vertical = 8.dp))
                        }
                        items(announcements, key = { it.id }) { item ->
                            Card(colors = CardDefaults.cardColors(containerColor = AdminPanel), shape = RoundedCornerShape(12.dp)) {
                                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                    Text(item.title, color = Color.White, fontWeight = FontWeight.Bold)
                                    Text(item.message, color = AdminMuted, fontSize = 12.sp)
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(if (item.isActive) "Publicado" else "Retirado", color = if (item.isActive) Color(0xFF80D6A0) else AdminMuted, fontSize = 10.sp)
                                        TextButton(onClick = {
                                            scope.launch { busy = true; runCatching { api.adminSetAnnouncementActive(item.id, !item.isActive) }
                                                .onSuccess { announcements = announcements.map { a -> if (a.id == item.id) a.copy(isActive = !item.isActive) else a }; notice = "Aviso actualizado." }
                                                .onFailure { notice = it.message ?: "No se pudo actualizar." }; busy = false }
                                        }) { Text(if (item.isActive) "Retirar" else "Reactivar") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmModeration != null) {
        val item = confirmModeration!!
        AlertDialog(
            onDismissRequest = { confirmModeration = null },
            title = { Text("Confirmar moderación") },
            text = { Text("Se eliminará este elemento: ${item.title.take(180)}") },
            confirmButton = {
                TextButton(onClick = {
                    confirmModeration = null
                    scope.launch {
                        busy = true
                        runCatching {
                            when(item.kind) {
                                "message" -> api.adminModerateMessage(item.id)
                                "story" -> api.adminDeleteStory(item.id)
                                else -> api.adminDeleteGroup(item.id)
                            }
                        }.onSuccess { moderation = moderation.filterNot { it.id == item.id }; notice = "Contenido eliminado." }
                            .onFailure { notice = it.message ?: "No se pudo moderar el contenido." }
                        busy = false
                    }
                }) { Text("Eliminar", color = Color(0xFFB3261E)) }
            },
            dismissButton = { TextButton(onClick = { confirmModeration = null }) { Text("Cancelar") } }
        )
    }

    if (deleteTarget != null) {
        val target = deleteTarget!!
        AlertDialog(onDismissRequest = { deleteTarget = null }, title = { Text("Eliminar cuenta") },
            text = { Text("Se eliminará la cuenta de ${target.email}. Esta acción no se puede deshacer.") },
            confirmButton = { TextButton(onClick = {
                deleteTarget = null
                scope.launch { busy = true; runCatching { api.adminDeleteUser(target.id) }
                    .onSuccess { users = users.filterNot { it.id == target.id }; notice = "Cuenta eliminada." }
                    .onFailure { notice = it.message ?: "No se pudo eliminar la cuenta." }; busy = false }
            }) { Text("Eliminar", color = Color(0xFFB3261E)) } },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancelar") } })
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
                    Text(if (user.isSuspended) "Bloqueado" else "Activo", color = Color.White, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
                }
            }
            Text(user.email, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(top = 9.dp))
            Text("Teléfono: ${user.phone.ifBlank { "No indicado" }}", color = AdminMuted, fontSize = 11.sp)
            Text("Alta: ${user.createdAt.replace("T", " ").take(16)}", color = AdminMuted, fontSize = 10.sp)
            Text("Última actividad: ${user.lastSignInAt.replace("T", " ").take(16).ifBlank { "Sin registro" }}", color = AdminMuted, fontSize = 10.sp)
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
                    OutlinedButton(onClick = onRecovery, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 5.dp)) { Text("Recuperar", fontSize = 10.sp) }
                    OutlinedButton(onClick = onToggleStatus, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 5.dp)) { Text(if (user.isSuspended) "Desbloquear" else "Bloquear", fontSize = 10.sp) }
                    OutlinedButton(onClick = onDelete, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 5.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFF8A80))) { Text("Eliminar", fontSize = 10.sp) }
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
