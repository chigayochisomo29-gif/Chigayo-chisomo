import { serve } from "https://deno.land/std@0.177.0/http/server.ts";
import {
  corsHeaders,
  getServiceSupabase,
  grantEntitlementIdempotent,
  jsonResponse,
  parseJsonSafe,
  PAYCHANGU_BASE_URL,
  verifyHmacSha256Hex,
} from "../_shared/paychangu.ts";

serve(async (req) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }

  try {
    const rawBody = await req.text();
    const webhookSecret = (Deno.env.get("PAYCHANGU_WEBHOOK_SECRET") ?? "").trim();
    const secretKey = (Deno.env.get("PAYCHANGU_SECRET_KEY") ?? "").trim();

    if (!webhookSecret) {
      return jsonResponse({ error: "Webhook verification secret not configured on server." }, 500);
    }

    const signatureHeader =
      req.headers.get("Signature") ??
      req.headers.get("signature") ??
      req.headers.get("x-paychangu-signature") ??
      req.headers.get("x-webhook-signature") ??
      "";

    const sigOk = await verifyHmacSha256Hex(webhookSecret, rawBody, signatureHeader);
    if (!sigOk) {
      return jsonResponse({ error: "Invalid or missing PayChangu webhook signature." }, 401);
    }

    const body = parseJsonSafe(rawBody);
    const supabase = getServiceSupabase();

    const txRef = String(body.tx_ref || body.charge_id || body.reference || body.reference_id || "").trim();
    const eventType = String(body.event_type || body.type || body.status || "PAYCHANGU_WEBHOOK");
    const provider = String(body.provider || "PAYCHANGU");

    if (!txRef) {
      return jsonResponse({ error: "Webhook payload missing transaction reference." }, 400);
    }

    // Idempotent duplicate check
    const { data: existingHook } = await supabase
      .from("payment_webhooks")
      .select("id, processed")
      .eq("external_reference", txRef)
      .eq("event_type", eventType)
      .eq("processed", true)
      .maybeSingle();

    if (existingHook) {
      return jsonResponse({ received: true, duplicate: true, webhook_id: existingHook.id }, 200);
    }

    const webhookId = "wh_" + crypto.randomUUID().slice(0, 12);
    await supabase.from("payment_webhooks").insert({
      id: webhookId,
      provider,
      event_type: eventType,
      external_reference: txRef,
      signature: signatureHeader.slice(0, 128),
      payload: body,
      processed: false,
      received_at: new Date().toISOString(),
    });

    // Re-query PayChangu directly when matching a customer payment before granting entitlement
    const { data: txRecord } = await supabase
      .from("paychangu_transactions")
      .select("*")
      .or(`tx_ref.eq.${txRef},charge_id.eq.${txRef}`)
      .maybeSingle();

    if (txRecord && secretKey) {
      const isDirect = Boolean(txRecord.charge_id && txRecord.charge_id === txRef);
      const verifyUrl = isDirect
        ? `${PAYCHANGU_BASE_URL}/mobile-money/payments/${encodeURIComponent(txRef)}/verify`
        : `${PAYCHANGU_BASE_URL}/verify-payment/${encodeURIComponent(txRef)}`;

      const verifyRes = await fetch(verifyUrl, {
        method: "GET",
        headers: { Accept: "application/json", Authorization: `Bearer ${secretKey}` },
      });
      const verifyParsed = parseJsonSafe(await verifyRes.text());
      const vData = verifyParsed?.data ?? {};
      const verifiedStatus = String(vData.status || verifyParsed.status || "").toLowerCase();
      const verifiedAmount = Number(vData.amount ?? txRecord.amount_mwk ?? 0);

      if (verifyRes.ok && (verifiedStatus === "success" || verifiedStatus === "successful")) {
        await grantEntitlementIdempotent(supabase, txRecord, verifiedAmount, verifyParsed);
      } else if (verifiedStatus === "failed" || verifiedStatus === "cancelled") {
        await supabase
          .from("paychangu_transactions")
          .update({ status: verifiedStatus, gateway_payload: verifyParsed, updated_at: new Date().toISOString() })
          .eq("id", txRecord.id);
      }
    }

    // Reconcile matching withdrawal_requests payout status if reference matches
    const rawWebhookStatus = String(body.status || "").toLowerCase();
    const { data: wdr } = await supabase
      .from("withdrawal_requests")
      .select("id, artist_id, amount, status")
      .eq("reference_id", txRef)
      .maybeSingle();

    if (wdr && wdr.status !== "COMPLETED") {
      if (rawWebhookStatus === "successful" || rawWebhookStatus === "success") {
        const { data: wallet } = await supabase
          .from("artist_wallets")
          .select("pending_balance, total_withdrawn")
          .eq("artist_id", wdr.artist_id)
          .maybeSingle();

        if (wallet) {
          await supabase
            .from("artist_wallets")
            .update({
              pending_balance: Math.max(0, Number(wallet.pending_balance) - Number(wdr.amount)),
              total_withdrawn: Number(wallet.total_withdrawn) + Number(wdr.amount),
              updated_at: new Date().toISOString(),
            })
            .eq("artist_id", wdr.artist_id);
        }

        await supabase
          .from("withdrawal_requests")
          .update({
            status: "COMPLETED",
            processed_at: new Date().toISOString(),
            admin_notes: `PayChangu webhook confirmed: ${txRef}`,
          })
          .eq("id", wdr.id);
      } else if (rawWebhookStatus === "failed") {
        await supabase
          .from("withdrawal_requests")
          .update({
            status: "FAILED",
            failure_reason: body.message || "PayChangu payout webhook reported failure",
            retry_eligible: true,
            processed_at: new Date().toISOString(),
          })
          .eq("id", wdr.id);
      }
    }

    // Reconcile matching platform withdrawal_transactions if reference matches
    const { data: platTx } = await supabase
      .from("withdrawal_transactions")
      .select("id, amount_mwk, status")
      .or(`provider_reference.eq.${txRef},external_reference.eq.${txRef}`)
      .maybeSingle();

    if (platTx && platTx.status !== "COMPLETED") {
      const nowIso = new Date().toISOString();
      const { data: pWallet } = await supabase
        .from("platform_wallet")
        .select("available_balance_mwk, pending_revenue_mwk, total_withdrawn_mwk")
        .eq("id", "MAIN_PLATFORM_WALLET")
        .maybeSingle();

      if (rawWebhookStatus === "successful" || rawWebhookStatus === "success" || rawWebhookStatus === "completed") {
        if (pWallet) {
          await supabase
            .from("platform_wallet")
            .update({
              pending_revenue_mwk: Math.max(0, Number(pWallet.pending_revenue_mwk ?? 0) - Number(platTx.amount_mwk ?? 0)),
              total_withdrawn_mwk: Number(pWallet.total_withdrawn_mwk ?? 0) + Number(platTx.amount_mwk ?? 0),
              updated_at: nowIso,
            })
            .eq("id", "MAIN_PLATFORM_WALLET");
        }
        await supabase
          .from("withdrawal_transactions")
          .update({
            status: "COMPLETED",
            completed_at: nowIso,
            updated_at: nowIso,
            notes: `PayChangu webhook confirmed: ${txRef}`,
          })
          .eq("id", platTx.id);
      } else if (rawWebhookStatus === "failed" || rawWebhookStatus === "cancelled") {
        if (pWallet) {
          await supabase
            .from("platform_wallet")
            .update({
              available_balance_mwk: Number(pWallet.available_balance_mwk ?? 0) + Number(platTx.amount_mwk ?? 0),
              pending_revenue_mwk: Math.max(0, Number(pWallet.pending_revenue_mwk ?? 0) - Number(platTx.amount_mwk ?? 0)),
              updated_at: nowIso,
            })
            .eq("id", "MAIN_PLATFORM_WALLET");
        }
        await supabase
          .from("withdrawal_transactions")
          .update({
            status: "FAILED",
            failure_reason: body.message || "PayChangu payout webhook reported failure",
            updated_at: nowIso,
          })
          .eq("id", platTx.id);
      }
    }

    await supabase
      .from("payment_webhooks")
      .update({ processed: true })
      .eq("id", webhookId);

    return jsonResponse({ received: true, webhook_id: webhookId }, 200);
  } catch (err: any) {
    return jsonResponse({ error: err?.message || "Webhook processing error" }, 500);
  }
});
