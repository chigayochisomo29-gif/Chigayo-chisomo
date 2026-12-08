import { createClient, SupabaseClient } from "https://esm.sh/@supabase/supabase-js@2.39.0";

export const PAYCHANGU_BASE_URL = "https://api.paychangu.com";
export const MASTER_ADMIN_EMAIL = "chigayochisomo29@gmail.com";

export const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type, x-idempotency-key, signature, x-paychangu-signature, x-webhook-signature",
};

export function jsonResponse(payload: unknown, status = 200): Response {
  return new Response(JSON.stringify(payload), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });
}

export function getServiceSupabase(): SupabaseClient {
  const url = Deno.env.get("SUPABASE_URL") ?? "";
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
  if (!url || !serviceKey) {
    throw new Error("Server misconfiguration: SUPABASE_URL or SUPABASE_SERVICE_ROLE_KEY missing.");
  }
  return createClient(url, serviceKey);
}

export async function requireAuthenticatedUser(req: Request, supabase: SupabaseClient) {
  const authHeader = req.headers.get("Authorization") ?? "";
  const token = authHeader.replace(/^Bearer\s+/i, "").trim();
  if (!token) {
    return { user: null, error: "Missing Authorization Bearer token" };
  }
  const { data, error } = await supabase.auth.getUser(token);
  if (error || !data?.user) {
    return { user: null, error: error?.message || "Invalid or expired authentication session" };
  }
  return { user: data.user, error: null };
}

export async function isVerifiedAdmin(supabase: SupabaseClient, userId: string, email?: string | null): Promise<boolean> {
  if (email && email.trim().toLowerCase() === MASTER_ADMIN_EMAIL) {
    return true;
  }
  const { data } = await supabase
    .from("profiles")
    .select("role")
    .eq("id", userId)
    .maybeSingle();
  return String(data?.role ?? "").toLowerCase() === "admin";
}

export function detectPayChanguMode(secretKey: string, publicKey = ""): "test" | "live" {
  if (secretKey.toLowerCase().startsWith("sec-test-") || publicKey.toLowerCase().startsWith("pub-test-")) {
    return "test";
  }
  return "live";
}

export function formatMalawiPhone(rawPhone: string): string {
  const digits = rawPhone.replace(/[^0-9]/g, "");
  const stripped = digits.startsWith("265") ? digits.substring(3) : digits;
  return stripped.startsWith("0") ? stripped : `0${stripped}`;
}

export function isValidMalawiPhone(provider: string, phone: string): boolean {
  const local = formatMalawiPhone(phone);
  if (local.length !== 10) return false;
  if (provider === "AIRTEL_MONEY") {
    return local.startsWith("099") || local.startsWith("098");
  }
  if (provider === "TNM_MPAMBA") {
    return local.startsWith("088") || local.startsWith("031");
  }
  return false;
}

export async function fetchOperators(secretKey: string) {
  const res = await fetch(`${PAYCHANGU_BASE_URL}/mobile-money`, {
    method: "GET",
    headers: {
      Accept: "application/json",
      Authorization: `Bearer ${secretKey}`,
    },
  });
  const text = await res.text();
  const parsed = parseJsonSafe(text);
  if (!res.ok) {
    throw new Error(extractGatewayError(parsed, `PayChangu HTTP ${res.status}`));
  }
  const list = Array.isArray(parsed?.data) ? parsed.data : [];
  return list.map((item: any) => ({
    ref_id: String(item.ref_id ?? item.id ?? ""),
    name: String(item.name ?? ""),
    short_code: String(item.short_code ?? item.code ?? ""),
  })).filter((o: any) => o.ref_id.length > 0);
}

export function matchOperatorRefId(operators: Array<{ ref_id: string; name: string; short_code: string }>, provider: string): string | null {
  const keywords = provider === "AIRTEL_MONEY" ? ["airtel"] : ["tnm", "mpamba"];
  const found = operators.find((op) => {
    const combined = `${op.name} ${op.short_code}`.toLowerCase();
    return keywords.some((kw) => combined.includes(kw));
  });
  return found?.ref_id ?? null;
}

export function parseJsonSafe(raw: string): any {
  if (!raw) return {};
  try {
    return JSON.parse(raw);
  } catch {
    return { raw };
  }
}

export function extractGatewayError(parsed: any, fallback: string): string {
  if (!parsed || typeof parsed !== "object") return fallback;
  if (typeof parsed.message === "string" && parsed.message.trim().length > 0) return parsed.message;
  if (typeof parsed.error === "string" && parsed.error.trim().length > 0) return parsed.error;
  if (parsed.errors && typeof parsed.errors === "object") return JSON.stringify(parsed.errors);
  return fallback;
}

export async function grantEntitlementIdempotent(
  supabase: SupabaseClient,
  txRecord: any,
  verifiedAmount: number,
  rawPayload: unknown
) {
  if (!txRecord || txRecord.entitlement_granted === true) {
    return { alreadyGranted: true };
  }

  // Verify amount matches transaction expectation
  const expectedAmount = Number(txRecord.amount_mwk ?? 0);
  if (expectedAmount > 0 && verifiedAmount > 0 && verifiedAmount + 0.01 < expectedAmount) {
    throw new Error(`Paid amount MK ${verifiedAmount} is below required MK ${expectedAmount}.`);
  }

  const nowIso = new Date().toISOString();

  // Atomically claim entitlement grant so concurrent webhook + verify calls cannot double-grant
  const { data: claimed, error: claimErr } = await supabase
    .from("paychangu_transactions")
    .update({
      status: "successful",
      verified_by_gateway: true,
      verified_at: nowIso,
      entitlement_granted: true,
      gateway_payload: rawPayload,
      updated_at: nowIso,
    })
    .eq("id", txRecord.id)
    .eq("entitlement_granted", false)
    .select("*")
    .maybeSingle();

  if (claimErr) throw new Error(claimErr.message);
  if (!claimed) {
    return { alreadyGranted: true };
  }

  const userId = String(txRecord.user_id ?? "");
  const purpose = String(txRecord.purpose ?? "");
  const txRef = String(txRecord.tx_ref ?? txRecord.charge_id ?? txRecord.id);

  if (purpose === "VERIFICATION_BADGE" && userId) {
    await supabase
      .from("profiles")
      .update({ is_verified: true, updated_at: nowIso })
      .eq("id", userId);

    await supabase
      .from("artists")
      .update({ verified: true })
      .or(`id.eq.${userId},profile_id.eq.${userId}`);

    const { data: profile } = await supabase
      .from("profiles")
      .select("full_name, email")
      .eq("id", userId)
      .maybeSingle();

    await supabase.from("verification_requests").upsert({
      id: `vr_pc_${txRef}`,
      user_id: userId,
      artist_name: profile?.full_name || "Zest Artist",
      email: profile?.email || "",
      payment_method: `PayChangu (${txRecord.provider || "Checkout"})`,
      sender_phone: txRecord.phone_number || "",
      sender_name: profile?.full_name || "",
      transaction_ref: txRef,
      paychangu_tx_ref: txRef,
      amount_mwk: Math.round(expectedAmount || 3000),
      proof_note: `Verified automatically via PayChangu (${txRecord.mode})`,
      status: "APPROVED",
      decision: "APPROVED",
      reviewed_at: nowIso,
    }, { onConflict: "id" });

    await supabase.from("user_notifications").insert({
      id: `notif_${crypto.randomUUID().slice(0, 14)}`,
      user_id: userId,
      title: "Blue Verification Badge Activated",
      message: `Your MK ${Math.round(expectedAmount || 3000)} PayChangu payment (${txRef}) succeeded and your Blue Badge is active.`,
      notification_type: "PAYMENT_VERIFIED",
      related_request_id: txRef,
    });
  } else if (purpose === "VIP_PASS" && userId) {
    await supabase.from("account_settings").upsert({
      user_id: userId,
      ad_free_subscription: true,
      updated_at: nowIso,
    }, { onConflict: "user_id" });

    await supabase.from("user_notifications").insert({
      id: `notif_${crypto.randomUUID().slice(0, 14)}`,
      user_id: userId,
      title: "Zest VIP Ad-Free Pass Activated",
      message: `Your MK ${Math.round(expectedAmount || 2500)} PayChangu payment (${txRef}) is confirmed. Enjoy ad-free streaming.`,
      notification_type: "VIP_ACTIVATED",
      related_request_id: txRef,
    });
  }

  return { alreadyGranted: false };
}

export async function verifyHmacSha256Hex(secret: string, rawBody: string, providedSig: string): Promise<boolean> {
  const cleanSig = providedSig.trim().replace(/^sha256=/i, "").toLowerCase();
  if (!secret || !cleanSig) return false;
  const encoder = new TextEncoder();
  const key = await crypto.subtle.importKey(
    "raw",
    encoder.encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"]
  );
  const sigBytes = await crypto.subtle.sign("HMAC", key, encoder.encode(rawBody));
  const expectedHex = Array.from(new Uint8Array(sigBytes))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");

  if (expectedHex.length !== cleanSig.length) return false;
  let diff = 0;
  for (let i = 0; i < expectedHex.length; i++) {
    diff |= expectedHex.charCodeAt(i) ^ cleanSig.charCodeAt(i);
  }
  return diff === 0;
}
