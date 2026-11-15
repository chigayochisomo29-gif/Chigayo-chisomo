import { serve } from "https://deno.land/std@0.177.0/http/server.ts";
import {
  corsHeaders,
  extractGatewayError,
  getServiceSupabase,
  grantEntitlementIdempotent,
  isVerifiedAdmin,
  jsonResponse,
  parseJsonSafe,
  PAYCHANGU_BASE_URL,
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

    const secretKey = (Deno.env.get("PAYCHANGU_SECRET_KEY") ?? "").trim();
    if (!secretKey) {
      return jsonResponse({
        error: "PAYCHANGU_SECRET_KEY is not configured in Supabase Edge Function Secrets.",
      }, 424);
    }

    const body = await req.json();
    const referenceId = String(body.reference_id || body.tx_ref || body.charge_id || "").trim();
    const isDirectCharge = Boolean(body.is_direct_charge);
    if (!referenceId) {
      return jsonResponse({ error: "Missing payment reference_id." }, 400);
    }

    const { data: txRecord } = await supabase
      .from("paychangu_transactions")
      .select("*")
      .or(`tx_ref.eq.${referenceId},charge_id.eq.${referenceId}`)
      .maybeSingle();

    if (!txRecord) {
      return jsonResponse({ error: "Transaction record not found." }, 404);
    }

    const adminOk = await isVerifiedAdmin(supabase, user.id, user.email);
    if (txRecord.user_id !== user.id && !adminOk) {
      return jsonResponse({ error: "Forbidden: You cannot verify another user's payment." }, 403);
    }

    if (txRecord.entitlement_granted === true) {
      return jsonResponse({
        verified: true,
        status: "successful",
        already_processed: true,
        reference_id: referenceId,
        amount_mwk: Number(txRecord.amount_mwk),
        message: "Payment already verified and entitlement active.",
      }, 200);
    }

    // Re-query PayChangu directly from server
    const verifyUrl = isDirectCharge
      ? `${PAYCHANGU_BASE_URL}/mobile-money/payments/${encodeURIComponent(referenceId)}/verify`
      : `${PAYCHANGU_BASE_URL}/verify-payment/${encodeURIComponent(referenceId)}`;

    const pcRes = await fetch(verifyUrl, {
      method: "GET",
      headers: {
        Accept: "application/json",
        Authorization: `Bearer ${secretKey}`,
      },
    });

    const pcParsed = parseJsonSafe(await pcRes.text());
    if (!pcRes.ok) {
      return jsonResponse({
        verified: false,
        status: "failed",
        error: extractGatewayError(pcParsed, `PayChangu verify HTTP ${pcRes.status}`),
      }, 502);
    }

    const dataObj = pcParsed?.data ?? {};
    const rawStatus = String(dataObj.status || pcParsed.status || "pending").toLowerCase();
    const paidAmount = Number(dataObj.amount ?? txRecord.amount_mwk ?? 0);
    const currency = String(dataObj.currency || "MWK").toUpperCase();

    if ((rawStatus === "success" || rawStatus === "successful") && currency === "MWK") {
      await grantEntitlementIdempotent(supabase, txRecord, paidAmount, pcParsed);
      return jsonResponse({
        verified: true,
        status: "successful",
        reference_id: referenceId,
        amount_mwk: paidAmount,
        message: "PayChangu payment verified successfully and entitlement activated.",
      }, 200);
    }

    if (rawStatus === "failed" || rawStatus === "cancelled") {
      await supabase
        .from("paychangu_transactions")
        .update({ status: rawStatus, gateway_payload: pcParsed, updated_at: new Date().toISOString() })
        .eq("id", txRecord.id);
    }

    return jsonResponse({
      verified: false,
      status: rawStatus,
      reference_id: referenceId,
      amount_mwk: paidAmount,
      message: `Current PayChangu payment status is '${rawStatus}'. Approve prompt and try verifying again.`,
    }, 200);
  } catch (err: any) {
    return jsonResponse({ verified: false, error: err?.message || "Verification error" }, 500);
  }
});
