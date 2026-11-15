import { serve } from "https://deno.land/std@0.177.0/http/server.ts";
import {
  corsHeaders,
  detectPayChanguMode,
  extractGatewayError,
  fetchOperators,
  formatMalawiPhone,
  getServiceSupabase,
  isValidMalawiPhone,
  isVerifiedAdmin,
  jsonResponse,
  matchOperatorRefId,
  parseJsonSafe,
  PAYCHANGU_BASE_URL,
  requireAuthenticatedUser,
} from "../_shared/paychangu.ts";

interface PayoutRequest {
  withdrawal_id: string;
  admin_action: "APPROVE_AND_DISBURSE" | "REJECT" | "RETRY";
  rejection_reason?: string;
}

serve(async (req) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }

  try {
    const supabase = getServiceSupabase();
    const { user, error: authErr } = await requireAuthenticatedUser(req, supabase);
    if (!user) {
      return jsonResponse({ error: authErr || "Missing or invalid authorization token" }, 401);
    }

    const adminOk = await isVerifiedAdmin(supabase, user.id, user.email);
    if (!adminOk) {
      return jsonResponse({ error: "Forbidden: Master Admin privileges verified against profiles required." }, 403);
    }

    const payload: PayoutRequest = await req.json();
    const { withdrawal_id, admin_action, rejection_reason } = payload;

    const { data: withdrawal, error: fetchErr } = await supabase
      .from("withdrawal_requests")
      .select("*")
      .eq("id", withdrawal_id)
      .single();

    if (fetchErr || !withdrawal) {
      return jsonResponse({ error: "Withdrawal request not found" }, 404);
    }

    // 1. REJECT ACTION -> restore artist wallet funds & log audit
    if (admin_action === "REJECT") {
      if (withdrawal.status === "COMPLETED") {
        return jsonResponse({ error: "Completed withdrawal cannot be rejected." }, 409);
      }
      const { data: wallet } = await supabase
        .from("artist_wallets")
        .select("available_balance, pending_balance")
        .eq("artist_id", withdrawal.artist_id)
        .maybeSingle();

      if (wallet) {
        await supabase
          .from("artist_wallets")
          .update({
            available_balance: Number(wallet.available_balance) + Number(withdrawal.amount),
            pending_balance: Math.max(0, Number(wallet.pending_balance) - Number(withdrawal.amount)),
            updated_at: new Date().toISOString(),
          })
          .eq("artist_id", withdrawal.artist_id);
      }

      const reasonText = (rejection_reason || "Declined by platform administration").trim();
      await supabase
        .from("withdrawal_requests")
        .update({
          status: "REJECTED",
          failure_reason: reasonText,
          processed_at: new Date().toISOString(),
        })
        .eq("id", withdrawal_id);

      await supabase.from("admin_approval_logs").insert({
        id: "log_" + crypto.randomUUID().slice(0, 14),
        request_id: withdrawal_id,
        request_type: "ARTIST_WITHDRAWAL",
        target_user_id: withdrawal.artist_id,
        decision: "REJECTED",
        administrator_id: user.id,
        administrator_email: user.email || "",
        rejection_reason: reasonText,
      });

      await supabase.from("user_notifications").insert({
        id: "notif_" + crypto.randomUUID().slice(0, 14),
        user_id: withdrawal.artist_id,
        title: "Withdrawal Request Declined",
        message: `Your withdrawal of MK ${withdrawal.amount} was declined (${reasonText}). Funds have been returned to your wallet.`,
        notification_type: "PAYOUT_REJECTED",
        related_request_id: withdrawal_id,
      });

      return jsonResponse({
        success: true,
        status: "REJECTED",
        message: "Withdrawal rejected and funds restored to artist wallet.",
      }, 200);
    }

    // 2. APPROVE_AND_DISBURSE / RETRY -> real PayChangu API (no fake local fallback!)
    const secretKey = (Deno.env.get("PAYCHANGU_SECRET_KEY") ?? "").trim();
    const publicKey = (Deno.env.get("PAYCHANGU_PUBLIC_KEY") ?? "").trim();
    if (!secretKey) {
      return jsonResponse({
        success: false,
        error: "PAYCHANGU_SECRET_KEY is not configured in Supabase Edge Function Secrets.",
      }, 424);
    }

    const mode = detectPayChanguMode(secretKey, publicKey);
    const gatewayModeLabel = mode === "test" ? "SANDBOX" : "PRODUCTION";

    if (!isValidMalawiPhone(withdrawal.payment_method, withdrawal.phone_number)) {
      return jsonResponse({
        success: false,
        error: `Invalid ${withdrawal.payment_method} number (${withdrawal.phone_number}).`,
      }, 400);
    }

    await supabase
      .from("withdrawal_requests")
      .update({ status: "PROCESSING" })
      .eq("id", withdrawal_id);

    const operators = await fetchOperators(secretKey);
    const operatorRefId = matchOperatorRefId(operators, withdrawal.payment_method);
    if (!operatorRefId) {
      await supabase
        .from("withdrawal_requests")
        .update({ status: "FAILED", failure_reason: `Operator ${withdrawal.payment_method} unavailable`, retry_eligible: true })
        .eq("id", withdrawal_id);
      return jsonResponse({
        success: false,
        status: "FAILED",
        error: `Could not locate ${withdrawal.payment_method} operator in PayChangu.`,
      }, 502);
    }

    const formattedPhone = formatMalawiPhone(withdrawal.phone_number);
    const nameParts = String(withdrawal.account_holder_name || "Zest Artist").trim().split(/\s+/);
    const firstName = nameParts[0] || "Zest";
    const lastName = nameParts.slice(1).join(" ") || "Artist";
    const chargeId = `${withdrawal.reference_id}-${Date.now().toString().slice(-4)}`;

    const pcRes = await fetch(`${PAYCHANGU_BASE_URL}/mobile-money/payouts/initialize`, {
      method: "POST",
      headers: {
        Accept: "application/json",
        "Content-Type": "application/json",
        Authorization: `Bearer ${secretKey}`,
      },
      body: JSON.stringify({
        mobile_money_operator_ref_id: operatorRefId,
        mobile: formattedPhone,
        amount: String(Math.round(Number(withdrawal.amount))),
        charge_id: chargeId,
        first_name: firstName,
        last_name: lastName,
      }),
    });

    const pcParsed = parseJsonSafe(await pcRes.text());
    const txObj = pcParsed?.data?.transaction ?? pcParsed?.data ?? {};
    const externalRef = String(txObj.charge_id || txObj.ref_id || chargeId);
    const rawStatus = String(txObj.status || pcParsed.status || "").toLowerCase();

    const payoutTxId = "ptx_" + crypto.randomUUID().slice(0, 12);
    await supabase.from("payout_transactions").insert({
      id: payoutTxId,
      withdrawal_id: withdrawal.id,
      provider: withdrawal.payment_method,
      external_reference: externalRef,
      amount: withdrawal.amount,
      status: pcRes.ok ? (rawStatus === "successful" || rawStatus === "success" ? "SUCCESS" : "SENT") : "FAILED",
      idempotency_key: `${withdrawal.idempotency_key}_${Date.now()}`,
      gateway_mode: gatewayModeLabel,
      raw_response: pcParsed,
      created_at: new Date().toISOString(),
    });

    if (!pcRes.ok) {
      const errMsg = extractGatewayError(pcParsed, `PayChangu disbursement failed (HTTP ${pcRes.status})`);
      await supabase
        .from("withdrawal_requests")
        .update({
          status: "FAILED",
          failure_reason: errMsg,
          retry_eligible: true,
          processed_at: new Date().toISOString(),
        })
        .eq("id", withdrawal_id);

      return jsonResponse({
        success: false,
        status: "FAILED",
        error: errMsg,
        retry_eligible: true,
      }, 502);
    }

    const isImmediatelySuccessful = rawStatus === "successful" || rawStatus === "success";
    if (isImmediatelySuccessful) {
      const { data: wallet } = await supabase
        .from("artist_wallets")
        .select("total_withdrawn, pending_balance")
        .eq("artist_id", withdrawal.artist_id)
        .maybeSingle();

      if (wallet) {
        await supabase
          .from("artist_wallets")
          .update({
            pending_balance: Math.max(0, Number(wallet.pending_balance) - Number(withdrawal.amount)),
            total_withdrawn: Number(wallet.total_withdrawn) + Number(withdrawal.amount),
            updated_at: new Date().toISOString(),
          })
          .eq("artist_id", withdrawal.artist_id);
      }
    }

    await supabase
      .from("withdrawal_requests")
      .update({
        status: isImmediatelySuccessful ? "COMPLETED" : "PROCESSING",
        processed_at: isImmediatelySuccessful ? new Date().toISOString() : null,
        admin_notes: `PayChangu ${gatewayModeLabel} dispatch (${rawStatus || "sent"}). Ref: ${externalRef}`,
      })
      .eq("id", withdrawal_id);

    await supabase.from("admin_approval_logs").insert({
      id: "log_" + crypto.randomUUID().slice(0, 14),
      request_id: withdrawal_id,
      request_type: "ARTIST_WITHDRAWAL",
      target_user_id: withdrawal.artist_id,
      decision: isImmediatelySuccessful ? "COMPLETED" : "DISPATCHED",
      administrator_id: user.id,
      administrator_email: user.email || "",
      metadata: { external_reference: externalRef, mode: gatewayModeLabel },
    });

    await supabase.from("user_notifications").insert({
      id: "notif_" + crypto.randomUUID().slice(0, 14),
      user_id: withdrawal.artist_id,
      title: isImmediatelySuccessful ? "Payout Disbursed" : "Payout Processing",
      message: `MK ${withdrawal.amount} via ${withdrawal.payment_method} (${externalRef}).`,
      notification_type: "PAYOUT_DISBURSED",
      related_request_id: withdrawal_id,
    });

    return jsonResponse({
      success: true,
      status: isImmediatelySuccessful ? "COMPLETED" : "PROCESSING",
      gateway_mode: gatewayModeLabel,
      external_reference: externalRef,
      message: pcParsed.message || `Disbursement initialized via PayChangu (${gatewayModeLabel}). Ref: ${externalRef}`,
    }, 200);
  } catch (err: any) {
    return jsonResponse({ error: err?.message || "Internal payout error" }, 500);
  }
});
