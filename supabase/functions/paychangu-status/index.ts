import { serve } from "https://deno.land/std@0.177.0/http/server.ts";
import {
  corsHeaders,
  detectPayChanguMode,
  fetchOperators,
  getServiceSupabase,
  isVerifiedAdmin,
  jsonResponse,
  requireAuthenticatedUser,
} from "../_shared/paychangu.ts";

serve(async (req) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }

  try {
    const supabase = getServiceSupabase();
    const { user, error: authErr } = await requireAuthenticatedUser(req, supabase);
    if (!user) {
      return jsonResponse({ error: authErr || "Unauthorized" }, 401);
    }

    const adminOk = await isVerifiedAdmin(supabase, user.id, user.email);
    if (!adminOk) {
      return jsonResponse({ error: "Forbidden: Master Administrator access required." }, 403);
    }

    const secretKey = (Deno.env.get("PAYCHANGU_SECRET_KEY") ?? "").trim();
    const publicKey = (Deno.env.get("PAYCHANGU_PUBLIC_KEY") ?? "").trim();
    const webhookSecret = (Deno.env.get("PAYCHANGU_WEBHOOK_SECRET") ?? "").trim();
    const mode = detectPayChanguMode(secretKey, publicKey);

    if (!secretKey) {
      const statusRow = {
        id: "default",
        is_configured: false,
        mode,
        public_key_configured: publicKey.length > 0,
        secret_key_configured: false,
        webhook_secret_configured: webhookSecret.length > 0,
        active_operators: [],
        last_checked_at: new Date().toISOString(),
        last_error: "PAYCHANGU_SECRET_KEY is not configured in Supabase Edge Function Secrets.",
        updated_by: user.id,
        updated_at: new Date().toISOString(),
      };
      await supabase.from("paychangu_integration_status").upsert(statusRow, { onConflict: "id" });
      return jsonResponse({
        connected: false,
        is_configured: false,
        mode,
        public_key_configured: statusRow.public_key_configured,
        secret_key_configured: false,
        webhook_secret_configured: statusRow.webhook_secret_configured,
        operators: [],
        message: statusRow.last_error,
      }, 424);
    }

    const operators = await fetchOperators(secretKey);
    const nowIso = new Date().toISOString();
    const statusRow = {
      id: "default",
      is_configured: true,
      mode,
      public_key_configured: publicKey.length > 0,
      secret_key_configured: true,
      webhook_secret_configured: webhookSecret.length > 0,
      active_operators: operators,
      last_checked_at: nowIso,
      last_error: null,
      updated_by: user.id,
      updated_at: nowIso,
    };
    await supabase.from("paychangu_integration_status").upsert(statusRow, { onConflict: "id" });

    return jsonResponse({
      connected: true,
      is_configured: true,
      mode,
      public_key_configured: statusRow.public_key_configured,
      secret_key_configured: true,
      webhook_secret_configured: statusRow.webhook_secret_configured,
      operators,
      message: `Connected to PayChangu (${mode.toUpperCase()}). ${operators.length} Malawi operator(s) active.`,
    }, 200);
  } catch (err: any) {
    return jsonResponse({
      connected: false,
      error: err?.message || "PayChangu gateway connectivity check failed.",
    }, 502);
  }
});
