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
  withdrawal_id?: string;
  wallet_type?: "ARTIST" | "PLATFORM";
  admin_action: "APPROVE_AND_DISBURSE" | "REJECT" | "RETRY" | "INITIATE_PLATFORM_PAYOUT" | "VERIFY_PAYOUT";
  rejection_reason?: string;
  // Platform direct disbursement fields
  destination?: "AIRTEL_MONEY" | "TNM_MPAMBA";
  phone_number?: string;
  amount_mwk?: number;
  fee_mwk?: number;
  net_payout_mwk?: number;
  recipient_name?: string;
  recipient_email?: string;
  idempotency_key?: string;
  reference_id?: string;
  charge_id?: string;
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
    const adminAction = String(payload.admin_action || "").toUpperCase();

    const secretKey = (Deno.env.get("PAYCHANGU_SECRET_KEY") ?? "").trim();
    const publicKey = (Deno.env.get("PAYCHANGU_PUBLIC_KEY") ?? "").trim();

    // =========================================================================
    // FLOW A: MASTER ADMIN PLATFORM REVENUE WITHDRAWAL (DIRECT PAYCHANGU B2C)
    // =========================================================================
    if (adminAction === "INITIATE_PLATFORM_PAYOUT") {
      if (!secretKey) {
        return jsonResponse({
          success: false,
          error: "PAYCHANGU_SECRET_KEY is not configured in Supabase Edge Function Secrets.",
        }, 424);
      }

      const destination = String(payload.destination || "AIRTEL_MONEY").toUpperCase();
      const rawPhone = String(payload.phone_number || "").trim();
      const amountMwk = Number(payload.amount_mwk ?? 0);
      const feeMwk = Number(payload.fee_mwk ?? Math.min(1500, Math.max(50, amountMwk * 0.015)));
      const netPayoutMwk = Number(payload.net_payout_mwk ?? Math.max(0, amountMwk - feeMwk));
      const recipientName = String(payload.recipient_name || "Zest Media Platform Owner").trim();
      const recipientEmail = String(payload.recipient_email || user.email || "chigayochisomo29@gmail.com").trim();
      const idempotencyKey = String(payload.idempotency_key || `IDEMP_PLAT_${Date.now()}`).trim();
      const prefix = destination === "TNM_MPAMBA" ? "PC-MP" : "PC-AM";
      const chargeId = String(payload.reference_id || payload.charge_id || `${prefix}-${Date.now()}`).trim();

      if (destination !== "AIRTEL_MONEY" && destination !== "TNM_MPAMBA") {
        return jsonResponse({ success: false, error: "Destination must be AIRTEL_MONEY or TNM_MPAMBA." }, 400);
      }
      if (!isValidMalawiPhone(destination, rawPhone)) {
        return jsonResponse({
          success: false,
          error: `Invalid ${destination} phone number (${rawPhone}).`,
        }, 400);
      }
      if (!Number.isFinite(amountMwk) || amountMwk < 500) {
        return jsonResponse({ success: false, error: "Minimum platform withdrawal is MK 500." }, 400);
      }

      // Check idempotency in withdrawal_transactions
      const { data: existingTx } = await supabase
        .from("withdrawal_transactions")
        .select("*")
        .eq("idempotency_key", idempotencyKey)
        .maybeSingle();

      if (existingTx) {
        return jsonResponse({
          success: existingTx.status !== "FAILED",
          duplicate: true,
          withdrawal_id: existingTx.id,
          external_reference: existingTx.external_reference || existingTx.provider_reference,
          reference_id: existingTx.provider_reference,
          status: existingTx.status,
          amount_mwk: Number(existingTx.amount_mwk),
          fee_mwk: Number(existingTx.fee_mwk),
          net_payout_mwk: Number(existingTx.net_payout_mwk),
          message: `Existing platform withdrawal (${existingTx.status}). Ref: ${existingTx.provider_reference}`,
        }, 200);
      }

      // Ensure platform_wallet exists and verify sufficient balance
      const { data: wallet } = await supabase
        .from("platform_wallet")
        .select("*")
        .eq("id", "MAIN_PLATFORM_WALLET")
        .maybeSingle();

      if (!wallet) {
        return jsonResponse({ success: false, error: "MAIN_PLATFORM_WALLET not found. Run MASTER_BACKEND_SETUP.sql." }, 404);
      }
      const availableBal = Number(wallet.available_balance_mwk ?? 0);
      if (availableBal < amountMwk) {
        return jsonResponse({
          success: false,
          error: `Insufficient platform wallet balance (Available: MK ${availableBal.toLocaleString()}).`,
        }, 400);
      }

      const mode = detectPayChanguMode(secretKey, publicKey);
      const gatewayModeLabel = mode === "test" ? "SANDBOX" : "PRODUCTION";

      const operators = await fetchOperators(secretKey);
      const operatorRefId = matchOperatorRefId(operators, destination);
      if (!operatorRefId) {
        return jsonResponse({
          success: false,
          status: "FAILED",
          error: `Could not locate ${destination} operator in PayChangu.`,
        }, 502);
      }

      const formattedPhone = formatMalawiPhone(rawPhone);
      const nameParts = recipientName.split(/\s+/);
      const firstName = nameParts[0] || "Chisomo";
      const lastName = nameParts.slice(1).join(" ") || "ZestMedia";
      const disburseAmount = Math.max(100, Math.round(netPayoutMwk > 0 ? netPayoutMwk : amountMwk));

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
          amount: String(disburseAmount),
          charge_id: chargeId,
          first_name: firstName,
          last_name: lastName,
        }),
      });

      const pcParsed = parseJsonSafe(await pcRes.text());
      const txObj = pcParsed?.data?.transaction ?? pcParsed?.data ?? {};
      const externalRef = String(txObj.charge_id || txObj.ref_id || chargeId);
      const rawStatus = String(txObj.status || pcParsed.status || "").toLowerCase();
      const nowIso = new Date().toISOString();
      const txUuid = crypto.randomUUID();

      if (!pcRes.ok) {
        const errMsg = extractGatewayError(pcParsed, `PayChangu disbursement failed (HTTP ${pcRes.status})`);
        await supabase.from("withdrawal_transactions").insert({
          id: txUuid,
          recipient_email: recipientEmail,
          recipient_name: recipientName,
          destination,
          phone_number: formattedPhone,
          amount_mwk: amountMwk,
          fee_mwk: feeMwk,
          net_payout_mwk: netPayoutMwk,
          status: "FAILED",
          provider_reference: chargeId,
          external_reference: externalRef,
          idempotency_key: idempotencyKey,
          gateway_mode: gatewayModeLabel,
          failure_reason: errMsg,
          notes: `PayChangu ${gatewayModeLabel} error: ${errMsg}`,
          created_at: nowIso,
          updated_at: nowIso,
        });

        await supabase.from("payout_transactions").insert({
          id: "ptx_" + crypto.randomUUID().slice(0, 12),
          withdrawal_id: txUuid,
          provider: destination,
          external_reference: externalRef,
          amount: amountMwk,
          fee: feeMwk,
          status: "FAILED",
          idempotency_key: `${idempotencyKey}_ptx`,
          gateway_mode: gatewayModeLabel,
          raw_response: pcParsed,
          created_at: nowIso,
        });

        return jsonResponse({
          success: false,
          status: "FAILED",
          error: errMsg,
          external_reference: externalRef,
        }, 502);
      }

      const isImmediatelySuccessful = rawStatus === "successful" || rawStatus === "success" || rawStatus === "completed";
      const dbStatus = isImmediatelySuccessful ? "COMPLETED" : "PROCESSING";

      await supabase
        .from("platform_wallet")
        .update({
          available_balance_mwk: Math.max(0, availableBal - amountMwk),
          pending_revenue_mwk: isImmediatelySuccessful
            ? Number(wallet.pending_revenue_mwk ?? 0)
            : Number(wallet.pending_revenue_mwk ?? 0) + amountMwk,
          total_withdrawn_mwk: isImmediatelySuccessful
            ? Number(wallet.total_withdrawn_mwk ?? 0) + amountMwk
            : Number(wallet.total_withdrawn_mwk ?? 0),
          updated_at: nowIso,
        })
        .eq("id", "MAIN_PLATFORM_WALLET");

      await supabase.from("withdrawal_transactions").insert({
        id: txUuid,
        recipient_email: recipientEmail,
        recipient_name: recipientName,
        destination,
        phone_number: formattedPhone,
        amount_mwk: amountMwk,
        fee_mwk: feeMwk,
        net_payout_mwk: netPayoutMwk,
        status: dbStatus,
        provider_reference: chargeId,
        external_reference: externalRef,
        idempotency_key: idempotencyKey,
        gateway_mode: gatewayModeLabel,
        notes: `PayChangu ${gatewayModeLabel} payout (${rawStatus || "sent"}). Ref: ${externalRef}`,
        completed_at: isImmediatelySuccessful ? nowIso : null,
        created_at: nowIso,
        updated_at: nowIso,
      });

      await supabase.from("payout_transactions").insert({
        id: "ptx_" + crypto.randomUUID().slice(0, 12),
        withdrawal_id: txUuid,
        provider: destination,
        external_reference: externalRef,
        amount: amountMwk,
        fee: feeMwk,
        status: isImmediatelySuccessful ? "SUCCESS" : "SENT",
        idempotency_key: `${idempotencyKey}_ptx`,
        gateway_mode: gatewayModeLabel,
        raw_response: pcParsed,
        created_at: nowIso,
      });

      await supabase.from("admin_approval_logs").insert({
        id: "log_" + crypto.randomUUID().slice(0, 14),
        request_id: txUuid,
        request_type: "PLATFORM_WITHDRAWAL",
        target_user_id: user.id,
        decision: isImmediatelySuccessful ? "COMPLETED" : "DISPATCHED",
        administrator_id: user.id,
        administrator_email: user.email || recipientEmail,
        metadata: { external_reference: externalRef, destination, phone: formattedPhone, mode: gatewayModeLabel },
      });

      return jsonResponse({
        success: true,
        withdrawal_id: txUuid,
        status: dbStatus,
        gateway_mode: gatewayModeLabel,
        external_reference: externalRef,
        reference_id: chargeId,
        amount_mwk: amountMwk,
        fee_mwk: feeMwk,
        net_payout_mwk: netPayoutMwk,
        message: pcParsed.message || `Platform payout ${dbStatus.toLowerCase()} via PayChangu (${gatewayModeLabel}). Ref: ${externalRef}`,
      }, 200);
    }

    // =========================================================================
    // FLOW B: VERIFY OUTGOING PAYOUT STATUS VIA PAYCHANGU PAYOUTS API
    // =========================================================================
    if (adminAction === "VERIFY_PAYOUT") {
      if (!secretKey) {
        return jsonResponse({
          success: false,
          error: "PAYCHANGU_SECRET_KEY is not configured in Supabase Edge Function Secrets.",
        }, 424);
      }

      const refToVerify = String(payload.charge_id || payload.reference_id || payload.withdrawal_id || "").trim();
      if (!refToVerify) {
        return jsonResponse({ success: false, error: "Missing payout reference_id or charge_id." }, 400);
      }

      const verifyRes = await fetch(
        `${PAYCHANGU_BASE_URL}/mobile-money/payouts/${encodeURIComponent(refToVerify)}/details`,
        {
          method: "GET",
          headers: {
            Accept: "application/json",
            Authorization: `Bearer ${secretKey}`,
          },
        }
      );

      const verifyText = await verifyRes.text();
      const verifyParsed = parseJsonSafe(verifyText);
      if (!verifyRes.ok) {
        return jsonResponse({
          success: false,
          verified: false,
          status: "PROCESSING",
          error: extractGatewayError(verifyParsed, `PayChangu payout lookup failed (HTTP ${verifyRes.status})`),
        }, verifyRes.status === 404 ? 404 : 502);
      }

      const txData = verifyParsed?.data?.transaction ?? verifyParsed?.data ?? {};
      const rawStatus = String(txData.status || verifyParsed.status || "pending").toLowerCase();
      const nowIso = new Date().toISOString();

      let mappedStatus: "COMPLETED" | "FAILED" | "PROCESSING" = "PROCESSING";
      if (rawStatus === "successful" || rawStatus === "success" || rawStatus === "completed") {
        mappedStatus = "COMPLETED";
      } else if (rawStatus === "failed" || rawStatus === "cancelled" || rawStatus === "declined") {
        mappedStatus = "FAILED";
      }

      // Reconcile matching platform withdrawal_transactions row if found
      const { data: platTx } = await supabase
        .from("withdrawal_transactions")
        .select("*")
        .or(`provider_reference.eq.${refToVerify},external_reference.eq.${refToVerify}`)
        .maybeSingle();

      if (platTx && platTx.status !== "COMPLETED") {
        const { data: wallet } = await supabase
          .from("platform_wallet")
          .select("*")
          .eq("id", "MAIN_PLATFORM_WALLET")
          .maybeSingle();

        if (mappedStatus === "COMPLETED") {
          if (wallet) {
            await supabase
              .from("platform_wallet")
              .update({
                pending_revenue_mwk: Math.max(0, Number(wallet.pending_revenue_mwk ?? 0) - Number(platTx.amount_mwk ?? 0)),
                total_withdrawn_mwk: Number(wallet.total_withdrawn_mwk ?? 0) + Number(platTx.amount_mwk ?? 0),
                updated_at: nowIso,
              })
              .eq("id", "MAIN_PLATFORM_WALLET");
          }
          await supabase
            .from("withdrawal_transactions")
            .update({ status: "COMPLETED", completed_at: nowIso, updated_at: nowIso })
            .eq("id", platTx.id);
        } else if (mappedStatus === "FAILED") {
          if (wallet) {
            await supabase
              .from("platform_wallet")
              .update({
                available_balance_mwk: Number(wallet.available_balance_mwk ?? 0) + Number(platTx.amount_mwk ?? 0),
                pending_revenue_mwk: Math.max(0, Number(wallet.pending_revenue_mwk ?? 0) - Number(platTx.amount_mwk ?? 0)),
                updated_at: nowIso,
              })
              .eq("id", "MAIN_PLATFORM_WALLET");
          }
          await supabase
            .from("withdrawal_transactions")
            .update({
              status: "FAILED",
              failure_reason: verifyParsed?.message || "PayChangu payout failed",
              updated_at: nowIso,
            })
            .eq("id", platTx.id);
        }
      }

      // Reconcile matching artist withdrawal_requests row if found
      const { data: artWdr } = await supabase
        .from("withdrawal_requests")
        .select("*")
        .eq("reference_id", refToVerify)
        .maybeSingle();

      if (artWdr && artWdr.status !== "COMPLETED") {
        const { data: aWallet } = await supabase
          .from("artist_wallets")
          .select("available_balance, pending_balance, total_withdrawn")
          .eq("artist_id", artWdr.artist_id)
          .maybeSingle();

        if (mappedStatus === "COMPLETED") {
          if (aWallet) {
            await supabase
              .from("artist_wallets")
              .update({
                pending_balance: Math.max(0, Number(aWallet.pending_balance) - Number(artWdr.amount)),
                total_withdrawn: Number(aWallet.total_withdrawn) + Number(artWdr.amount),
                updated_at: nowIso,
              })
              .eq("artist_id", artWdr.artist_id);
          }
          await supabase
            .from("withdrawal_requests")
            .update({ status: "COMPLETED", processed_at: nowIso })
            .eq("id", artWdr.id);
        } else if (mappedStatus === "FAILED") {
          if (aWallet) {
            await supabase
              .from("artist_wallets")
              .update({
                available_balance: Number(aWallet.available_balance) + Number(artWdr.amount),
                pending_balance: Math.max(0, Number(aWallet.pending_balance) - Number(artWdr.amount)),
                updated_at: nowIso,
              })
              .eq("artist_id", artWdr.artist_id);
          }
          await supabase
            .from("withdrawal_requests")
            .update({
              status: "FAILED",
              failure_reason: verifyParsed?.message || "PayChangu payout failed",
              retry_eligible: true,
              processed_at: nowIso,
            })
            .eq("id", artWdr.id);
        }
      }

      return jsonResponse({
        success: true,
        verified: mappedStatus === "COMPLETED",
        status: mappedStatus,
        raw_status: rawStatus,
        reference_id: refToVerify,
        external_reference: String(txData.charge_id || txData.ref_id || refToVerify),
        amount_mwk: Number(txData.amount ?? platTx?.amount_mwk ?? artWdr?.amount ?? 0),
        message: verifyParsed?.message || `PayChangu payout status: ${mappedStatus}`,
      }, 200);
    }

    // =========================================================================
    // FLOW C: ARTIST WITHDRAWAL APPROVAL / REJECTION / RETRY
    // =========================================================================
    const { withdrawal_id, rejection_reason } = payload;
    if (!withdrawal_id) {
      return jsonResponse({ error: "Missing withdrawal_id" }, 400);
    }

    const { data: withdrawal, error: fetchErr } = await supabase
      .from("withdrawal_requests")
      .select("*")
      .eq("id", withdrawal_id)
      .single();

    if (fetchErr || !withdrawal) {
      return jsonResponse({ error: "Withdrawal request not found" }, 404);
    }

    if (adminAction === "REJECT") {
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
      amount_mwk: Number(withdrawal.amount),
      message: pcParsed.message || `Disbursement initialized via PayChangu (${gatewayModeLabel}). Ref: ${externalRef}`,
    }, 200);
  } catch (err: any) {
    return jsonResponse({ error: err?.message || "Internal payout error" }, 500);
  }
});
