package com.proyecto.mensajeria

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.launch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private const val CAJUMA_CONTACT_QR_PREFIX = "cajuma://contact/"

/**
 * Diálogo reutilizable para compartir el identificador de CAJUMA o escanear
 * el QR de otra persona. La creación de la solicitud se realiza mediante la
 * RPC create_contact_request, que la guarda inicialmente con estado pending.
 */
@Composable
fun QrContactDialog(
    api: SupabaseApi,
    profile: CajumaProfile?,
    isChildMode: Boolean,
    onDismiss: () -> Unit,
    onContactRequestCreated: () -> Unit = {}
) {
    var selectedTab by remember { mutableStateOf(0) }
    var scannedUserId by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Añadir contacto") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Mi Código QR") })
                    Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Escanear QR") })
                }
                if (selectedTab == 0) {
                    MyCajumaQr(profile = profile)
                } else {
                    CajumaQrScanner(
                        onQrDetected = { id ->
                            if (scannedUserId == null && !sending) scannedUserId = id
                        }
                    )
                    if (scannedUserId != null) {
                        Text("Código detectado. Comprueba que corresponde a la persona que quieres añadir.")
                        Text(scannedUserId.orEmpty(), style = MaterialTheme.typography.labelSmall)
                    }
                }
                message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
                if (isChildMode) {
                    Text(
                        "Modo Infantil: la solicitud se guardará como pendiente y no autorizará el chat automáticamente.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        },
        confirmButton = {
            if (selectedTab == 1 && scannedUserId != null) {
                Button(
                    enabled = !sending,
                    onClick = {
                        val targetId = scannedUserId.orEmpty()
                        sending = true
                        message = null
                        scope.launch {
                            try {
                                api.sendContactRequestToUser(targetId)
                                message = if (isChildMode) {
                                    "Solicitud enviada y pendiente de aprobación. El contacto no queda autorizado todavía."
                                } else {
                                    "Solicitud enviada. Está pendiente de aceptación."
                                }
                                scannedUserId = null
                                onContactRequestCreated()
                            } catch (error: Exception) {
                                message = error.message ?: "No se pudo enviar la solicitud."
                            } finally {
                                sending = false
                            }
                        }
                    }
                ) {
                    if (sending) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Text("Enviar solicitud")
                }
            }
        },
        dismissButton = {
            Row {
                if (selectedTab == 1) {
                    TextButton(onClick = { scannedUserId = null; message = null }) { Text("Volver a escanear") }
                }
                TextButton(onClick = onDismiss) { Text("Cerrar") }
            }
        }
    )
}

@Composable
private fun MyCajumaQr(profile: CajumaProfile?) {
    val userId = profile?.id.orEmpty()
    val qrPayload = if (userId.isNotBlank()) "$CAJUMA_CONTACT_QR_PREFIX$userId" else ""
    val qrImageUrl = if (qrPayload.isNotBlank()) {
        "https://quickchart.io/qr?size=280&margin=2&text=" + Uri.encode(qrPayload)
    } else null

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (profile?.avatarUrl?.isNotBlank() == true) {
            AsyncImage(
                model = profile.avatarUrl,
                contentDescription = "Avatar de ${profile.displayName}",
                modifier = Modifier.size(64.dp).clip(CircleShape)
            )
        } else {
            Box(
                modifier = Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(profile?.displayName?.take(1)?.uppercase().orEmpty().ifBlank { "C" }, style = MaterialTheme.typography.headlineMedium)
            }
        }
        Text(profile?.displayName ?: "Perfil no disponible", style = MaterialTheme.typography.titleMedium)
        Text("@${profile?.username.orEmpty()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (qrImageUrl != null) {
            AsyncImage(
                model = qrImageUrl,
                contentDescription = "Código QR personal de CAJUMA",
                modifier = Modifier.size(220.dp).clip(RoundedCornerShape(12.dp))
            )
        } else {
            Text("Inicia sesión y carga tu perfil para mostrar tu código QR.")
        }
        Text("Escanea este código para enviar una solicitud de contacto.", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun CajumaQrScanner(onQrDetected: (String) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasCameraPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var cameraError by remember { mutableStateOf<String?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCameraPermission = granted
        if (!granted) cameraError = "Se necesita permiso de cámara para escanear códigos QR."
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    if (!hasCameraPermission) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(cameraError ?: "Permite el acceso a la cámara para leer el QR.")
            OutlinedButton(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) { Text("Permitir cámara") }
        }
        return
    }

    val scanner = remember { BarcodeScanning.getClient() }
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val alreadyDetected = remember { AtomicBoolean(false) }

    DisposableEffect(lifecycleOwner, scanner, cameraExecutor) {
        onDispose {
            cameraExecutor.shutdown()
            scanner.close()
        }
    }

    Box(
        modifier = Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(16.dp)).background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { viewContext ->
                val previewView = PreviewView(viewContext)
                val providerFuture = ProcessCameraProvider.getInstance(viewContext)
                providerFuture.addListener({
                    try {
                        val provider = providerFuture.get()
                        val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                        val analysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                        analysis.setAnalyzer(cameraExecutor) { proxy ->
                            val mediaImage = proxy.image
                            if (mediaImage == null || alreadyDetected.get()) {
                                proxy.close()
                            } else {
                                val image = InputImage.fromMediaImage(mediaImage, proxy.imageInfo.rotationDegrees)
                                scanner.process(image)
                                    .addOnSuccessListener { barcodes ->
                                        val raw = barcodes.firstNotNullOfOrNull { it.rawValue }
                                        val userId = parseCajumaContactQr(raw)
                                        if (userId != null && alreadyDetected.compareAndSet(false, true)) {
                                            previewView.post { onQrDetected(userId) }
                                        }
                                    }
                                    .addOnCompleteListener { proxy.close() }
                            }
                        }
                        provider.unbindAll()
                        provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                    } catch (error: Exception) {
                        cameraError = error.message ?: "No se pudo iniciar la cámara."
                    }
                }, ContextCompat.getMainExecutor(viewContext))
                previewView
            }
        )
        Surface(
            modifier = Modifier.size(190.dp),
            color = Color.Transparent,
            shape = RoundedCornerShape(14.dp),
            border = null
        ) {
            Box(Modifier.fillMaxSize().padding(2.dp).background(Color.Transparent))
        }
    }
    cameraError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    Text("Centra el código QR dentro del recuadro.", style = MaterialTheme.typography.bodySmall)
}

private fun parseCajumaContactQr(rawValue: String?): String? {
    if (rawValue.isNullOrBlank()) return null
    val value = rawValue.trim()
    val id = when {
        value.startsWith(CAJUMA_CONTACT_QR_PREFIX, ignoreCase = true) -> value.removePrefix(CAJUMA_CONTACT_QR_PREFIX)
        value.startsWith("cajuma://contact/", ignoreCase = true) -> Uri.parse(value).lastPathSegment.orEmpty()
        else -> return null
    }
    return id.takeIf {
        it.matches(Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[1-8][0-9a-fA-F]{3}-[89aAbB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}$"))
    }
}
