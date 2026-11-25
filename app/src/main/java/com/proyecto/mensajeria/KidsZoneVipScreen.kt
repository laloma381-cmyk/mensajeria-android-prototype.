package com.proyecto.mensajeria

import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Path
import android.provider.MediaStore
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.concurrent.TimeUnit

private data class CajumaInkStroke(val points: List<Offset>, val color: Color, val width: Float)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CajumaKidsZoneVipScreen(api: SupabaseApi, onBack: () -> Unit) {
    val context = LocalContext.current
    var vip by remember(api.user?.id) { mutableStateOf(false) }
    var checked by remember(api.user?.id) { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }
    LaunchedEffect(api.user?.id) {
        vip = withContext(Dispatchers.IO) {
            runCatching {
                val user = api.user ?: return@runCatching false
                val request = Request.Builder()
                    .url(BuildConfig.SUPABASE_URL.trimEnd('/') + "/rest/v1/profiles?id=eq.${user.id}&select=is_vip")
                    .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
                    .header("Authorization", "Bearer ${user.accessToken}")
                    .get().build()
                OkHttpClient.Builder().connectTimeout(12, TimeUnit.SECONDS).readTimeout(12, TimeUnit.SECONDS).build()
                    .newCall(request).execute().use { response ->
                        response.isSuccessful && JSONArray(response.body?.string().orEmpty())
                            .optJSONObject(0)?.optBoolean("is_vip") == true
                    }
            }.getOrDefault(false)
        }
        checked = true
    }
    Scaffold(
        containerColor = Color(0xFF0B1021),
        topBar = {
            TopAppBar(
                title = { Text("🎨🎮 Zona Infantil VIP", color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = { TextButton(onClick = onBack) { Text("‹ Volver", color = Color(0xFF2CE6C8)) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF151C36))
            )
        }
    ) { padding ->
        if (!checked) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFF2CE6C8))
            }
        } else if (!vip) {
            Column(Modifier.fillMaxSize().padding(padding).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Un espacio creativo para pequeños artistas", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("Vista previa: dibujo, coloreado y rompecabezas. Desbloquea el acceso permanente con un único pago.", color = Color(0xFFB9C6E8))
                Text("🎨 Pizarra táctil · 🧩 Plantillas · 🎮 Puzzles 3×3 y 4×4", color = Color(0xFF2CE6C8))
                CajumaVipPassCard(api, onVipActivated = { vip = true })
                Text("Sin anuncios, sin enlaces externos y sin compras dentro de los juegos.", color = Color(0xFF9AA9CD), fontSize = 11.sp)
            }
        } else {
            Column(Modifier.fillMaxSize().padding(padding)) {
                TabRow(selectedTabIndex = tab, containerColor = Color(0xFF151C36), contentColor = Color(0xFF2CE6C8)) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("🎨 Dibujar", color = Color.White) })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("🎮 Puzzle", color = Color.White) })
                }
                if (tab == 0) CajumaDrawingBoard()
                else CajumaPuzzleGame()
            }
        }
    }
}

@Composable
private fun CajumaDrawingBoard() {
    val context = LocalContext.current
    val strokes = remember { mutableStateListOf<CajumaInkStroke>() }
    val colors = listOf(Color(0xFFFF5A79), Color(0xFFFFD84D), Color(0xFF2CE6C8), Color(0xFF5B4BFF), Color.White, Color(0xFF111827))
    var color by remember { mutableStateOf(colors[0]) }
    var width by remember { mutableFloatStateOf(8f) }
    var eraser by remember { mutableStateOf(false) }
    var template by remember { mutableStateOf("Libre") }
    var drawingSize by remember { mutableStateOf(IntSize.Zero) }
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            colors.forEach { swatch ->
                Box(Modifier.size(30.dp).background(swatch, RoundedCornerShape(50)).clickable { color = swatch; eraser = false })
            }
            TextButton(onClick = { eraser = !eraser }) { Text(if (eraser) "Pincel" else "Goma", color = Color.White) }
            TextButton(onClick = { strokes.clear() }) { Text("Borrar todo", color = Color(0xFFFF8A9B)) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Grosor", color = Color.White, fontSize = 12.sp)
            Slider(value = width, onValueChange = { width = it }, valueRange = 2f..24f, modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Libre", "☀️", "🌈", "❤️").forEach { item ->
                FilterChip(selected = template == item, onClick = { template = item }, label = { Text(item) })
            }
        }
        Canvas(
            Modifier.fillMaxWidth().weight(1f).background(Color.White, RoundedCornerShape(18.dp))
                .onSizeChanged { drawingSize = it }
                .pointerInput(color, width, eraser) {
                    detectDragGestures(
                        onDragStart = { point -> strokes.add(CajumaInkStroke(listOf(point), if (eraser) Color.White else color, if (eraser) 28f else width)) },
                        onDrag = { change, _ ->
                            change.consume()
                            val last = strokes.lastOrNull() ?: return@detectDragGestures
                            strokes[strokes.lastIndex] = last.copy(points = last.points + change.position)
                        }
                    )
                }
        ) {
            if (template != "Libre") {
                val label = when (template) { "☀️" -> "☀"; "🌈" -> "⌒"; else -> "♡" }
                drawContext.canvas.nativeCanvas.drawText(label, size.width / 2f - 45f, size.height / 2f + 45f,
                    android.graphics.Paint().apply { textSize = 120f; this.color = android.graphics.Color.LTGRAY; textAlign = android.graphics.Paint.Align.CENTER })
            }
            strokes.forEach { stroke ->
                val path = androidx.compose.ui.graphics.Path()
                stroke.points.forEachIndexed { index, point -> if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y) }
                drawPath(path, stroke.color, style = Stroke(stroke.width, cap = StrokeCap.Round))
                if (stroke.points.size == 1) drawCircle(stroke.color, stroke.width / 2, stroke.points.first())
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                runCatching {
                    val bitmap = Bitmap.createBitmap(900, 1100, Bitmap.Config.ARGB_8888)
                    val canvas = android.graphics.Canvas(bitmap)
                    canvas.drawColor(android.graphics.Color.WHITE)
                    if (drawingSize.width > 0 && drawingSize.height > 0) {
                        canvas.save()
                        canvas.scale(900f / drawingSize.width, 1100f / drawingSize.height)
                    }
                    strokes.forEach { stroke ->
                        val path = Path()
                        stroke.points.forEachIndexed { i, p -> if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y) }
                        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            this.color = stroke.color.toArgb()
                            strokeWidth = stroke.width
                            style = Paint.Style.STROKE
                            strokeCap = Paint.Cap.ROUND
                            strokeJoin = Paint.Join.ROUND
                        })
                    }
                    if (drawingSize.width > 0 && drawingSize.height > 0) canvas.restore()
                    val values = ContentValues().apply { put(MediaStore.Images.Media.DISPLAY_NAME, "CAJUMA_Dibujo_${System.currentTimeMillis()}.png"); put(MediaStore.Images.Media.MIME_TYPE, "image/png") }
                    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)!!
                    context.contentResolver.openOutputStream(uri)!!.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    bitmap.recycle()
                    android.widget.Toast.makeText(context, "Dibujo guardado en Fotos", android.widget.Toast.LENGTH_SHORT).show()
                }.onFailure { android.widget.Toast.makeText(context, "No se pudo guardar el dibujo", android.widget.Toast.LENGTH_SHORT).show() }
            }, modifier = Modifier.weight(1f)) { Text("Guardar") }
            OutlinedButton(onClick = {
                val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "¡He creado un dibujo en CAJUMA! 🎨") }
                context.startActivity(Intent.createChooser(send, "Compartir dibujo"))
            }, modifier = Modifier.weight(1f)) { Text("Compartir") }
        }
    }
}

@Composable
private fun CajumaPuzzleGame() {
    var size by remember { mutableIntStateOf(3) }
    var tiles by remember(size) { mutableStateOf((1 until size * size).toList().shuffled() + 0) }
    var moves by remember { mutableIntStateOf(0) }
    var selected by remember { mutableIntStateOf(-1) }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = size == 3, onClick = { size = 3; moves = 0; selected = -1 }, label = { Text("3×3") })
            FilterChip(selected = size == 4, onClick = { size = 4; moves = 0; selected = -1 }, label = { Text("4×4") })
            Text("Movimientos: $moves", color = Color.White, fontSize = 12.sp)
        }
        Text("Ordena las piezas para completar la ilustración 🌈", color = Color(0xFFB9C6E8), fontSize = 12.sp)
        LazyVerticalGrid(columns = GridCells.Fixed(size), modifier = Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(tiles) { index, tile ->
                val emojis = listOf("🌈","☀️","🦋","🌸","🍓","🐠","⭐","🌻","🎈","🍉","🐢","🌺","🦄","🌼","🐬")
                Card(
                    modifier = Modifier.aspectRatio(1f).clickable {
                        if (tile != 0) {
                            if (selected == -1) selected = index
                            else {
                                val blank = tiles.indexOf(0)
                                if (index == blank || selected == blank || (kotlin.math.abs(index / size - blank / size) + kotlin.math.abs(index % size - blank % size) == 1)) {
                                    val mutable = tiles.toMutableList()
                                    mutable[blank] = mutable[selected]
                                    mutable[selected] = 0
                                    tiles = mutable
                                    moves++
                                }
                                selected = -1
                            }
                        }
                    },
                    shape = RoundedCornerShape(13.dp),
                    colors = CardDefaults.cardColors(containerColor = if (index == selected) Color(0xFF5B4BFF) else if (tile == 0) Color(0xFF151C36) else Color(0xFF27345A))
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (tile != 0) Text(emojis[(tile - 1) % emojis.size], fontSize = if (size == 3) 34.sp else 25.sp)
                    }
                }
            }
        }
        Text(if (tiles == (1 until size * size).toList() + 0) "¡Puzzle completado! 🎉" else "Selecciona dos piezas para intercambiarlas.", color = Color(0xFF2CE6C8), fontWeight = FontWeight.Bold, fontSize = 12.sp)
        OutlinedButton(onClick = { tiles = (1 until size * size).toList().shuffled() + 0; moves = 0; selected = -1 }, modifier = Modifier.fillMaxWidth()) { Text("Mezclar de nuevo") }
    }
}
