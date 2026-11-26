import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "npm:@supabase/supabase-js@2.49.1";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

function base64Url(input: Uint8Array | string): string {
  const bytes = typeof input === "string" ? new TextEncoder().encode(input) : input;
  let binary = "";
  for (const byte of bytes) binary += String.fromCharCode(byte);
  return btoa(binary).replace(/=/g, "").replace(/\+/g, "-").replace(/\//g, "_");
}

function pemToBytes(pem: string): Uint8Array {
  const body = pem.replace(/-----BEGIN PRIVATE KEY-----/g, "").replace(/-----END PRIVATE KEY-----/g, "").replace(/\s/g, "");
  const raw = atob(body);
  return Uint8Array.from(raw, (c) => c.charCodeAt(0));
}

async function googleAccessToken(serviceAccount: { client_email: string; private_key: string; token_uri?: string }) {
  const now = Math.floor(Date.now() / 1000);
  const header = base64Url(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const claim = base64Url(JSON.stringify({
    iss: serviceAccount.client_email,
    scope: "https://www.googleapis.com/auth/androidpublisher",
    aud: serviceAccount.token_uri || "https://oauth2.googleapis.com/token",
    iat: now,
    exp: now + 3600,
  }));
  const unsigned = header + "." + claim;
  const key = await crypto.subtle.importKey(
    "pkcs8",
    pemToBytes(serviceAccount.private_key),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"],
  );
  const signature = new Uint8Array(await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, new TextEncoder().encode(unsigned)));
  const assertion = unsigned + "." + base64Url(signature);
  const tokenResponse = await fetch(serviceAccount.token_uri || "https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion,
    }),
  });
  const tokenJson = await tokenResponse.json();
  if (!tokenResponse.ok || !tokenJson.access_token) throw new Error("No se pudo autenticar con Google Play Developer API.");
  return tokenJson.access_token as string;
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });

  try {
    if (req.method !== "POST") return json({ error: "Método no permitido." }, 405);
    const authorization = req.headers.get("Authorization");
    if (!authorization?.startsWith("Bearer ")) return json({ error: "Sesión no válida." }, 401);

    const supabaseUrl = Deno.env.get("SUPABASE_URL");
    const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    const packageName = Deno.env.get("GOOGLE_PLAY_PACKAGE_NAME");
    const serviceAccountRaw = Deno.env.get("GOOGLE_PLAY_SERVICE_ACCOUNT_JSON");
    if (!supabaseUrl || !anonKey || !serviceRoleKey) return json({ error: "Configuración de Supabase incompleta." }, 500);
    if (!packageName || !serviceAccountRaw) return json({ error: "Faltan los secretos GOOGLE_PLAY_PACKAGE_NAME y GOOGLE_PLAY_SERVICE_ACCOUNT_JSON." }, 503);

    const jwt = authorization.substring("Bearer ".length);
    const userClient = createClient(supabaseUrl, anonKey, {
      global: { headers: { Authorization: authorization } },
      auth: { persistSession: false, autoRefreshToken: false },
    });
    const { data: authData, error: authError } = await userClient.auth.getUser(jwt);
    if (authError || !authData.user) return json({ error: "No se pudo validar la sesión." }, 401);
    const userId = authData.user.id;

    const body = await req.json();
    const productId = String(body.productId || "");
    const purchaseToken = String(body.purchaseToken || "");
    if (!productId || !purchaseToken || purchaseToken.length > 4096) {
      return json({ error: "Falta el identificador del producto o el token de compra." }, 400);
    }

    const service = createClient(supabaseUrl, serviceRoleKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    });
    const { data: product, error: productError } = await service
      .from("store_products")
      .select("id, google_play_product_id, activo")
      .eq("google_play_product_id", productId)
      .single();
    if (productError || !product || product.activo !== true) return json({ error: "Producto no disponible." }, 404);

    const { data: priorToken } = await service
      .from("user_purchases")
      .select("user_id, product_id")
      .eq("purchase_token", purchaseToken)
      .maybeSingle();
    if (priorToken && (priorToken.user_id !== userId || priorToken.product_id !== product.id)) {
      return json({ error: "Este token ya está asociado a otra compra." }, 409);
    }

    const serviceAccount = JSON.parse(serviceAccountRaw);
    const googleToken = await googleAccessToken(serviceAccount);
    const encodedProductId = encodeURIComponent(productId);
    const encodedPurchaseToken = encodeURIComponent(purchaseToken);
    const purchaseUrl = `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${encodeURIComponent(packageName)}/purchases/productsv2/tokens/${encodedPurchaseToken}`;
    const googleResponse = await fetch(purchaseUrl, {
      headers: { Authorization: `Bearer ${googleToken}` },
    });
    const purchase = await googleResponse.json();
    const purchasedLine = (purchase.productLineItem || []).find((line: { productId?: string }) => line.productId === productId);
    const purchaseState = purchase.purchaseStateContext?.purchaseState;
    if (!googleResponse.ok || purchaseState !== "PURCHASED" || !purchasedLine) {
      return json({ error: "Google Play no ha confirmado una compra válida.", googleState: purchaseState ?? null }, 402);
    }
    const accountDigest = new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(userId)));
    const expectedAccountId = Array.from(accountDigest).map((byte) => byte.toString(16).padStart(2, "0")).join("");
    if (purchase.externalAccountIdentifiers?.obfuscatedExternalAccountId !== expectedAccountId) {
      return json({ error: "La compra no está vinculada a la cuenta CAJUMAV que inició el pago." }, 403);
    }

    // Acknowledge with Google Play before granting the permanent entitlement.
    // If acknowledgement fails, leave the purchase unrecorded so the client can
    // retry verification on its next launch; never grant VIP for an unacknowledged purchase.
    if (purchase.acknowledgementState !== "ACKNOWLEDGEMENT_STATE_ACKNOWLEDGED") {
      const ackResponse = await fetch(
        `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${encodeURIComponent(packageName)}/purchases/products/${encodedProductId}/tokens/${encodedPurchaseToken}:acknowledge`,
        {
          method: "POST",
          headers: { Authorization: `Bearer ${googleToken}`, "Content-Type": "application/json" },
          body: JSON.stringify({}),
        },
      );
      if (!ackResponse.ok) {
        console.error("Google Play acknowledgement failed", ackResponse.status, await ackResponse.text());
        return json({ error: "Google Play confirmó el pago, pero no se pudo completar el acuse. Se reintentará antes de activar VIP." }, 503);
      }
    }

    const { error: insertError } = await service.from("user_purchases").upsert({
      user_id: userId,
      product_id: product.id,
      purchase_token: purchaseToken,
      fecha_compra: purchase.purchaseCompletionTime
        ? new Date(purchase.purchaseCompletionTime).toISOString()
        : new Date().toISOString(),
      otorgado_por_admin: false,
    }, { onConflict: "user_id,product_id", ignoreDuplicates: true });
    if (insertError) throw insertError;

    return json({ verified: true, productId, message: "Compra verificada y pack desbloqueado." });
  } catch (error) {
    console.error("verify-google-play-purchase", error);
    return json({ error: error instanceof Error ? error.message : "Error interno al verificar la compra." }, 500);
  }
});
