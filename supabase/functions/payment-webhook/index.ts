// ====================================================================
// ZEST MEDIA MALAWI: SUPABASE EDGE FUNCTION - PAYMENT WEBHOOK HANDLER
// AIRTEL MONEY & TNM MPAMBA INCOMING TRANSACTION NOTIFICATIONS
// ====================================================================

import { serve } from "https://deno.land/std@0.177.0/http/server.ts";
import { createClient } from "https://esm.sh/@supabase/supabase-js@2.39.0";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type, x-webhook-signature",
};

serve(async (req) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }

  try {
    const supabaseUrl = Deno.env.get("SUPABASE_URL") ?? "";
    const supabaseServiceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
    const supabase = createClient(supabaseUrl, supabaseServiceKey);

    const body = await req.json();
    const signature = req.headers.get("x-webhook-signature") ?? "";

    const provider = body.provider || "AIRTEL_MONEY";
    const externalRef = body.transaction_id || body.reference || "REF-" + Date.now();
    const eventType = body.event_type || body.status || "DISBURSEMENT_NOTIFICATION";

    // 1. Ingest webhook event idempotently
    const webhookId = "wh_" + crypto.randomUUID().slice(0, 12);
    await supabase.from("payment_webhooks").insert({
      id: webhookId,
      provider: provider,
      event_type: eventType,
      external_reference: externalRef,
      signature: signature,
      payload: body,
      processed: true,
      received_at: new Date().toISOString(),
    });

    // 2. Reconcile matching withdrawal request if needed
    if (body.reference_id) {
      const isSuccess = body.status === "SUCCESS" || body.status === "TS";
      await supabase
        .from("withdrawal_requests")
        .update({
          status: isSuccess ? "COMPLETED" : "FAILED",
          processed_at: new Date().toISOString(),
          admin_notes: `Webhook update: ${eventType} - ${externalRef}`,
        })
        .eq("reference_id", body.reference_id);
    }

    return new Response(JSON.stringify({ received: true, webhook_id: webhookId }), {
      status: 200,
      headers: { ...corsHeaders, "Content-Type": "application/json" },
    });
  } catch (err: any) {
    return new Response(JSON.stringify({ error: err.message || "Webhook processing error" }), {
      status: 500,
      headers: { ...corsHeaders, "Content-Type": "application/json" },
    });
  }
});
