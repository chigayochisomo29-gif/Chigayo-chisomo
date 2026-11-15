import { serve } from "https://deno.land/std@0.177.0/http/server.ts";
import {
  corsHeaders,
  detectPayChanguMode,
  extractGatewayError,
  fetchOperators,
  formatMalawiPhone,
  getServiceSupabase,
  isValidMalawiPhone,
  jsonResponse,
  matchOperatorRefId,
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
    const publicKey = (Deno.env.get("PAYCHANGU_PUBLIC_KEY") ?? "").trim();
    if (!secretKey) {
      return jsonResponse({
        error: "PayChangu payment gateway is not configured on the server. Set PAYCHANGU_SECRET_KEY in Supabase Edge Function Secrets.",
      }, 424);
    }

    const body = await req.json();
    const type = String(body.type || "standard_checkout"); // "standard_checkout" | "direct_charge"
    const purpose = String(body.purpose || "VERIFICATION_BADGE"); // "VERIFICATION_BADGE" | "VIP_PASS"
    if (purpose !== "VERIFICATION_BADGE" && purpose !== "VIP_PASS") {
      return jsonResponse({ error: "Unsupported payment purpose." }, 400);
    }

    // Server-authoritative MWK pricing from platform_settings
    const { data: settings } = await supabase
      .from("platform_settings")
      .select("verification_fee_mwk, vip_price_mwk")
      .eq("id", "default")
      .maybeSingle();

    const amountMwk = purpose === "VIP_PASS"
      ? Number(settings?.vip_price_mwk ?? 2500)
      : Number(settings?.verification_fee_mwk ?? 3000);

    const { data: profile } = await supabase
      .from("profiles")
      .select("full_name, email")
      .eq("id", user.id)
      .maybeSingle();

    const fullName = String(body.full_name || profile?.full_name || "Zest User").trim();
    const parts = fullName.split(/\s+/);
    const firstName = parts[0] || "Zest";
    const lastName = parts.slice(1).join(" ") || "Member";
    const email = String(profile?.email || user.email || "user@zestmedia.mw");
    const mode = detectPayChanguMode(secretKey, publicKey);
    const supabaseUrl = (Deno.env.get("SUPABASE_URL") ?? "").replace(/\/+$/, "");
    const webhookUrl = `${supabaseUrl}/functions/v1/payment-webhook`;

    if (type === "direct_charge") {
      const provider = String(body.provider || "").toUpperCase();
      const mobile = String(body.mobile || "");
      if (provider !== "AIRTEL_MONEY" && provider !== "TNM_MPAMBA") {
        return jsonResponse({ error: "Select AIRTEL_MONEY or TNM_MPAMBA." }, 400);
      }
      if (!isValidMalawiPhone(provider, mobile)) {
        return jsonResponse({
          error: `Invalid ${provider} number. Airtel uses 099/098 and TNM Mpamba uses 088/031 (10 digits).`,
        }, 400);
      }

      const operators = await fetchOperators(secretKey);
      const operatorRefId = matchOperatorRefId(operators, provider);
      if (!operatorRefId) {
        return jsonResponse({ error: `PayChangu operator directory has no active ${provider} channel.` }, 502);
      }

      const formattedMobile = formatMalawiPhone(mobile);
      const chargeId = String(body.charge_id || `ZEST-DC-${Date.now()}-${crypto.randomUUID().slice(0, 6)}`);

      const pcRes = await fetch(`${PAYCHANGU_BASE_URL}/mobile-money/payments/initialize`, {
        method: "POST",
        headers: {
          Accept: "application/json",
          "Content-Type": "application/json",
          Authorization: `Bearer ${secretKey}`,
        },
        body: JSON.stringify({
          mobile_money_operator_ref_id: operatorRefId,
          mobile: formattedMobile,
          amount: String(Math.round(amountMwk)),
          charge_id: chargeId,
          email,
          first_name: firstName,
          last_name: lastName,
        }),
      });
      const pcParsed = parseJsonSafe(await pcRes.text());
      if (!pcRes.ok) {
        return jsonResponse({
          error: extractGatewayError(pcParsed, `PayChangu direct charge failed (HTTP ${pcRes.status})`),
        }, 502);
      }

      const dataObj = pcParsed?.data ?? {};
      const returnedChargeId = String(dataObj.charge_id || dataObj.ref_id || chargeId);
      const rawStatus = String(dataObj.status || pcParsed.status || "pending").toLowerCase();

      await supabase.from("paychangu_transactions").insert({
        id: `pc_${crypto.randomUUID().slice(0, 14)}`,
        tx_ref: returnedChargeId,
        charge_id: returnedChargeId,
        user_id: user.id,
        purpose,
        provider,
        phone_number: formattedMobile,
        amount_mwk: amountMwk,
        currency: "MWK",
        mode,
        status: rawStatus === "failed" ? "failed" : "pending",
        gateway_payload: pcParsed,
      });

      return jsonResponse({
        success: true,
        reference_id: returnedChargeId,
        charge_id: returnedChargeId,
        status: rawStatus,
        amount_mwk: amountMwk,
        mode,
        message: pcParsed.message || `Mobile Money prompt sent to ${formattedMobile}. Approve on your handset then tap Verify Payment.`,
      }, 200);
    }

    // Standard Hosted Checkout
    const txRef = String(body.tx_ref || `ZEST-CHK-${Date.now()}-${crypto.randomUUID().slice(0, 6)}`);
    const title = purpose === "VIP_PASS" ? "Zest VIP Ad-Free Pass" : "Zest Artist Blue Verification";
    const description = purpose === "VIP_PASS"
      ? "Monthly VIP Ad-Free Pass on Zest Media Malawi"
      : "Verified Blue Artist Badge subscription on Zest Media Malawi";

    const pcRes = await fetch(`${PAYCHANGU_BASE_URL}/payment`, {
      method: "POST",
      headers: {
        Accept: "application/json",
        "Content-Type": "application/json",
        Authorization: `Bearer ${secretKey}`,
      },
      body: JSON.stringify({
        amount: String(Math.round(amountMwk)),
        currency: "MWK",
        email,
        first_name: firstName,
        last_name: lastName,
        tx_ref: txRef,
        callback_url: webhookUrl,
        return_url: "zestmedia://payment/return",
        customization: { title, description },
      }),
    });

    const pcParsed = parseJsonSafe(await pcRes.text());
    if (!pcRes.ok) {
      return jsonResponse({
        error: extractGatewayError(pcParsed, `PayChangu checkout failed (HTTP ${pcRes.status})`),
      }, 502);
    }

    const dataObj = pcParsed?.data ?? pcParsed;
    const checkoutUrl = String(dataObj?.checkout_url || "");
    const returnedTxRef = String(dataObj?.data?.tx_ref || dataObj?.tx_ref || txRef);
    if (!checkoutUrl) {
      return jsonResponse({ error: "PayChangu did not return a checkout_url." }, 502);
    }

    await supabase.from("paychangu_transactions").insert({
      id: `pc_${crypto.randomUUID().slice(0, 14)}`,
      tx_ref: returnedTxRef,
      user_id: user.id,
      purpose,
      provider: "PAYCHANGU_CHECKOUT",
      amount_mwk: amountMwk,
      currency: "MWK",
      mode,
      status: "pending",
      checkout_url: checkoutUrl,
      gateway_payload: pcParsed,
    });

    return jsonResponse({
      success: true,
      tx_ref: returnedTxRef,
      checkout_url: checkoutUrl,
      amount_mwk: amountMwk,
      mode,
      status: "pending",
      message: pcParsed.message || "PayChangu checkout initialized.",
    }, 200);
  } catch (err: any) {
    return jsonResponse({ error: err?.message || "Checkout error" }, 500);
  }
});
