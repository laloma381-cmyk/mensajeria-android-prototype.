package com.proyecto.mensajeria

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.billingclient.api.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

private const val CAJUMA_VIP_PRODUCT_ID = "cajuma_vip_pass"

private class CajumaVipBillingController(
    context: Context,
    private val api: SupabaseApi,
    private val onMessage: (String) -> Unit,
    private val onActivated: () -> Unit,
    private val onReady: (Boolean) -> Unit
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var productDetails: ProductDetails? = null
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()
    private val billingClient = BillingClient.newBuilder(appContext)
        .setListener { result, purchases ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                if (result.responseCode != BillingClient.BillingResponseCode.USER_CANCELED) {
                    onMessage("Google Play: ${result.debugMessage}")
                }
            } else {
                processPurchases(purchases.orEmpty())
            }
        }
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()
        )
        .build()

    fun connect() {
        if (billingClient.isReady) {
            queryProduct()
            return
        }
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    queryProduct()
                    val purchasesParams = QueryPurchasesParams.newBuilder()
                        .setProductType(BillingClient.ProductType.INAPP).build()
                    billingClient.queryPurchasesAsync(purchasesParams) { purchaseResult, purchases ->
                        if (purchaseResult.responseCode == BillingClient.BillingResponseCode.OK) {
                            processPurchases(purchases)
                        }
                    }
                } else onMessage("No se pudo conectar con Google Play: ${result.debugMessage}")
            }
            override fun onBillingServiceDisconnected() {
                onMessage("Conexión con Google Play interrumpida. Vuelve a intentarlo.")
            }
        })
    }

    private fun processPurchases(purchases: List<Purchase>) {
        purchases.filter { it.products.contains(CAJUMA_VIP_PRODUCT_ID) }
            .filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
            .forEach { verifyPurchase(it) }
    }

    private fun queryProduct() {
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(CAJUMA_VIP_PRODUCT_ID)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()
                )
            ).build()
        billingClient.queryProductDetailsAsync(params) { result, details ->
            // Billing 7.1.1 returns List<ProductDetails> in the callback.
            productDetails = details.firstOrNull()
            onReady(result.responseCode == BillingClient.BillingResponseCode.OK && productDetails != null)
            if (productDetails == null) {
                onMessage("El Pase VIP aún no está publicado o disponible en Google Play.")
            }
        }
    }

    fun buy(activity: Activity?) {
        val details = productDetails
        val uid = api.user?.id.orEmpty()
        if (activity == null || uid.isBlank() || details == null || !billingClient.isReady) {
            onMessage("No se ha podido iniciar la compra. Comprueba tu sesión y Google Play.")
            return
        }
        val accountHash = MessageDigest.getInstance("SHA-256")
            .digest(uid.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val product = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .build()
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(product))
            .setObfuscatedAccountId(accountHash)
            .build()
        val result = billingClient.launchBillingFlow(activity, params)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            onMessage("No se pudo abrir Google Play: ${result.debugMessage}")
        }
    }

    private fun verifyPurchase(purchase: Purchase) {
        val current = api.user ?: run {
            onMessage("Inicia sesión para verificar la compra.")
            return
        }
        Thread {
            try {
                val body = JSONObject()
                    .put("productId", CAJUMA_VIP_PRODUCT_ID)
                    .put("purchaseToken", purchase.purchaseToken)
                    .toString()
                val request = Request.Builder()
                    .url(BuildConfig.SUPABASE_URL.trimEnd('/') + "/functions/v1/verify-google-play-purchase")
                    .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
                    .header("Authorization", "Bearer ${current.accessToken}")
                    .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                http.newCall(request).execute().use { response ->
                    val payload = response.body?.string().orEmpty()
                    val json = runCatching { JSONObject(payload) }.getOrNull()
                    if (!response.isSuccessful || json?.optBoolean("verified") != true) {
                        val errorMessage = json?.optString("error")?.takeIf { it.isNotBlank() }
                            ?: "No se pudo verificar el pago. No se activará VIP hasta confirmarlo."
                        mainHandler.post { onMessage(errorMessage) }
                        return@use
                    }
                    mainHandler.post {
                        onActivated()
                        onMessage("¡Pase VIP CAJUMA activado para siempre!")
                    }
                }
            } catch (error: Exception) {
                val errorMessage = "Compra realizada, pero falta verificarla: ${error.message ?: "error de conexión"}. Abre CAJUMA con conexión para reintentar."
                mainHandler.post { onMessage(errorMessage) }
            }
        }.start()
    }

    fun close() {
        if (billingClient.isReady) billingClient.endConnection()
    }
}

@Composable
fun CajumaVipPassCard(api: SupabaseApi, onVipActivated: (() -> Unit)? = null) {
    val context = LocalContext.current
    var isVip by remember(api.user?.id) { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf("") }
    val controller = remember(api.user?.id) {
        CajumaVipBillingController(
            context, api,
            onMessage = { message = it },
            onActivated = { isVip = true; onVipActivated?.invoke() },
            onReady = { ready = it; busy = false }
        )
    }

    LaunchedEffect(api.user?.id) {
        busy = true
        isVip = withContext(Dispatchers.IO) {
            runCatching {
                val userId = api.user?.id.orEmpty()
                val token = api.user?.accessToken.orEmpty()
                if (userId.isBlank() || token.isBlank()) return@runCatching false
                val request = Request.Builder()
                    .url(BuildConfig.SUPABASE_URL.trimEnd('/') +
                        "/rest/v1/profiles?id=eq.$userId&select=is_vip")
                    .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
                    .header("Authorization", "Bearer $token")
                    .get().build()
                httpVipClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) false
                    else JSONArray(response.body?.string().orEmpty())
                        .optJSONObject(0)?.optBoolean("is_vip") == true
                }
            }.getOrDefault(false)
        }
        busy = false
        if (!isVip) controller.connect()
    }
    DisposableEffect(controller) { onDispose { controller.close() } }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Column(
            Modifier.fillMaxWidth().background(
                Brush.linearGradient(listOf(Color(0xFF211A55), Color(0xFF38266B), Color(0xFF172E49)))
            ).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text("✨ CAJUMA VIP", color = Color(0xFFFFE66D), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                if (isVip) "Tu Pase VIP está activo" else "Desbloquea CAJUMA al completo",
                color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold
            )
            Text(
                if (isVip) "Ya tienes acceso VIP permanente. Gracias por apoyar CAJUMA."
                else "Filtros avanzados en Momentos · calidad HD · marcos luminosos y ventajas exclusivas.",
                color = Color(0xFFE0E7FF), fontSize = 12.sp
            )
            if (isVip) {
                Text("✓ ACTIVADO · SIN CUOTAS NI RENOVACIONES", color = Color(0xFF64F0CF), fontWeight = FontWeight.Bold, fontSize = 11.sp)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("3,00 €", color = Color(0xFFFFE66D), fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.width(9.dp))
                    Text("Pago único · para siempre", color = Color.White, fontSize = 12.sp)
                }
                Button(
                    onClick = { controller.buy(context as? Activity) },
                    enabled = ready && !busy,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFF5A79),
                        contentColor = Color.White
                    )
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    else Text("Comprar Pase VIP · 3,00 €", fontWeight = FontWeight.Bold)
                }
                Text("Compra segura mediante Google Play. No es una suscripción.", color = Color(0xFFB9C9E9), fontSize = 10.sp)
            }
            if (message.isNotBlank()) Text(message, color = Color.White, fontSize = 11.sp)
        }
    }
}

private val httpVipClient = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(20, TimeUnit.SECONDS)
    .build()
