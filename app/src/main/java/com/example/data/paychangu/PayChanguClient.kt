package com.example.data.paychangu

import com.example.data.model.PayoutDestination
import com.example.data.supabase.SupabaseConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class PayChanguOperator(
    val refId: String,
    val name: String,
    val shortCode: String
)

data class PayChanguCheckoutResult(
    val txRef: String,
    val checkoutUrl: String,
    val status: String,
    val message: String,
    val amountMwk: Double = 0.0,
    val mode: String = "test"
)

data class PayChanguTransactionResult(
    val referenceId: String,
    val status: String,
    val amountMwk: Double,
    val message: String,
    val rawStatus: String,
    val verified: Boolean = false
)

object PayChanguOperatorMatcher {
    fun formatMalawiPhone(rawPhone: String): String {
        val digitsOnly = rawPhone.replace(Regex("[^0-9+]"), "").trim()
        val stripped = digitsOnly.removePrefix("+265").removePrefix("265")
        return if (stripped.startsWith("0")) stripped else "0$stripped"
    }

    fun isValidMalawiPhone(provider: PayoutDestination, rawPhone: String): Boolean {
        val formatted = formatMalawiPhone(rawPhone)
        return formatted.length == 10 && provider.prefixes.any { formatted.startsWith(it) }
    }

    fun matchOperatorRefId(
        operators: List<PayChanguOperator>,
        provider: PayoutDestination
    ): String? {
        val keywords = when (provider) {
            PayoutDestination.AIRTEL_MONEY -> listOf("airtel")
            PayoutDestination.TNM_MPAMBA -> listOf("tnm", "mpamba")
        }
        return operators.firstOrNull { op ->
            val combined = "${op.name} ${op.shortCode}".lowercase()
            keywords.any { kw -> combined.contains(kw) }
        }?.refId
    }
}

/**
 * Zero-secret PayChangu client: all secret-key operations (checkout, direct mobile money charge,
 * payment verification, gateway health check, and B2C disbursements) execute exclusively through
 * authenticated Supabase Edge Functions where server-side payment credentials live.
 */
class PayChanguClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build(),
    private val supabaseUrlProvider: () -> String = { SupabaseConfig.supabaseUrl },
    private val anonKeyProvider: () -> String = { SupabaseConfig.supabaseAnonKey },
    private val isSupabaseConfiguredProvider: () -> Boolean = { SupabaseConfig.isConfigured }
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun requireAuthContext(authToken: String?): Result<Pair<String, String>> {
        if (!isSupabaseConfiguredProvider()) {
            return Result.failure(
                IllegalStateException(
                    "Supabase backend is not configured. Enter SUPABASE_URL and SUPABASE_ANON_KEY in AI Studio Secrets."
                )
            )
        }
        val cleanToken = authToken?.trim().orEmpty()
        if (cleanToken.isBlank() || cleanToken.startsWith("local_") || cleanToken.startsWith("google_oauth_token_")) {
            return Result.failure(
                IllegalStateException("Authenticated Supabase session required before processing PayChangu payments.")
            )
        }
        return Result.success(anonKeyProvider().trim() to cleanToken)
    }

    private fun edgeUrl(fn: String): String =
        PayChanguConfig.edgeFunctionUrl(fn, supabaseUrlProvider())

    /**
     * Admin-only backend check: verifies server-side payment and webhook credentials
     * on Supabase Edge Functions and fetches active Malawian mobile money operators.
     */
    suspend fun checkGatewayStatus(authToken: String?): Result<PayChanguGatewayStatus> = withContext(Dispatchers.IO) {
        val authRes = requireAuthContext(authToken)
        if (authRes.isFailure) return@withContext Result.failure(authRes.exceptionOrNull()!!)
        val (anonKey, jwt) = authRes.getOrThrow()

        try {
            val req = Request.Builder()
                .url(edgeUrl("paychangu-status"))
                .addHeader("Accept", "application/json")
                .addHeader("apikey", anonKey)
                .addHeader("Authorization", "Bearer $jwt")
                .addHeader("Content-Type", "application/json")
                .post("{}".toRequestBody(jsonMediaType))
                .build()

            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val obj = runCatching { JSONObject(body) }.getOrNull() ?: JSONObject()
                val operatorsArr = obj.optJSONArray("operators")
                val status = PayChanguGatewayStatus(
                    isConfigured = obj.optBoolean("is_configured", false) || obj.optBoolean("connected", false),
                    mode = obj.optString("mode", if (PayChanguConfig.isTestMode) "test" else "live"),
                    publicKeyConfigured = PayChanguConfig.isPublicKeyConfigured || obj.optBoolean("public_key_configured", false),
                    secretKeyConfigured = obj.optBoolean("secret_key_configured", false),
                    webhookSecretConfigured = obj.optBoolean("webhook_secret_configured", false),
                    operatorsCount = operatorsArr?.length() ?: 0,
                    message = obj.optString("message").ifBlank {
                        obj.optString("error").ifBlank { "PayChangu Edge Function HTTP ${resp.code}" }
                    }
                )
                PayChanguConfig.lastBackendStatus = status

                if (resp.isSuccessful && status.isConfigured) {
                    Result.success(status)
                } else {
                    val friendly = when (resp.code) {
                        404 -> "Supabase Edge Function 'paychangu-status' is not deployed yet."
                        424 -> status.message
                        401, 403 -> obj.optString("error").ifBlank { "Master Admin authentication required for gateway diagnostics." }
                        else -> status.message
                    }
                    Result.failure(IllegalStateException(friendly))
                }
            }
        } catch (e: IOException) {
            Result.failure(IOException("Network error contacting PayChangu backend: ${e.message}", e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Initializes a hosted PayChangu Standard Checkout session via Supabase Edge Function `paychangu-checkout`.
     */
    suspend fun initiateStandardCheckout(
        authToken: String?,
        purpose: String,
        fullName: String,
        txRef: String = "ZEST-CHK-${System.currentTimeMillis()}"
    ): Result<PayChanguCheckoutResult> = withContext(Dispatchers.IO) {
        val authRes = requireAuthContext(authToken)
        if (authRes.isFailure) return@withContext Result.failure(authRes.exceptionOrNull()!!)
        val (anonKey, jwt) = authRes.getOrThrow()

        try {
            val payload = JSONObject().apply {
                put("type", "standard_checkout")
                put("purpose", purpose)
                put("full_name", fullName)
                put("tx_ref", txRef)
            }
            val req = Request.Builder()
                .url(edgeUrl("paychangu-checkout"))
                .addHeader("Accept", "application/json")
                .addHeader("apikey", anonKey)
                .addHeader("Authorization", "Bearer $jwt")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        Exception(extractErrorMessage(body, "PayChangu checkout failed (HTTP ${resp.code})"))
                    )
                }
                val root = JSONObject(body)
                val checkoutUrl = root.optString("checkout_url")
                if (checkoutUrl.isBlank()) {
                    return@withContext Result.failure(Exception("PayChangu backend did not return a checkout URL."))
                }
                Result.success(
                    PayChanguCheckoutResult(
                        txRef = root.optString("tx_ref", txRef),
                        checkoutUrl = checkoutUrl,
                        status = root.optString("status", "pending"),
                        message = root.optString("message", "Checkout initialized."),
                        amountMwk = root.optDouble("amount_mwk", 0.0),
                        mode = root.optString("mode", "test")
                    )
                )
            }
        } catch (e: IOException) {
            Result.failure(IOException("Network error creating checkout: ${e.message}", e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Collects a direct Mobile Money payment (Airtel Money / TNM Mpamba) via Supabase Edge Function `paychangu-checkout`.
     */
    suspend fun initiateDirectMobileMoneyCharge(
        authToken: String?,
        purpose: String,
        provider: PayoutDestination,
        mobile: String,
        fullName: String,
        chargeId: String = "ZEST-DC-${System.currentTimeMillis()}"
    ): Result<PayChanguTransactionResult> = withContext(Dispatchers.IO) {
        if (!PayChanguOperatorMatcher.isValidMalawiPhone(provider, mobile)) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    "Invalid ${provider.displayName} number. Use prefix ${provider.prefixes.joinToString("/")} (10 digits)."
                )
            )
        }
        val authRes = requireAuthContext(authToken)
        if (authRes.isFailure) return@withContext Result.failure(authRes.exceptionOrNull()!!)
        val (anonKey, jwt) = authRes.getOrThrow()

        try {
            val payload = JSONObject().apply {
                put("type", "direct_charge")
                put("purpose", purpose)
                put("provider", provider.name)
                put("mobile", PayChanguOperatorMatcher.formatMalawiPhone(mobile))
                put("full_name", fullName)
                put("charge_id", chargeId)
            }
            val req = Request.Builder()
                .url(edgeUrl("paychangu-checkout"))
                .addHeader("Accept", "application/json")
                .addHeader("apikey", anonKey)
                .addHeader("Authorization", "Bearer $jwt")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        Exception(extractErrorMessage(body, "PayChangu charge failed (HTTP ${resp.code})"))
                    )
                }
                val root = JSONObject(body)
                val status = root.optString("status", "pending")
                Result.success(
                    PayChanguTransactionResult(
                        referenceId = root.optString("reference_id", root.optString("charge_id", chargeId)),
                        status = status,
                        amountMwk = root.optDouble("amount_mwk", 0.0),
                        message = root.optString("message", "Mobile Money prompt sent."),
                        rawStatus = status,
                        verified = false
                    )
                )
            }
        } catch (e: IOException) {
            Result.failure(IOException("Network error sending mobile money prompt: ${e.message}", e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Re-queries PayChangu through Supabase Edge Function `paychangu-verify` and grants entitlement server-side.
     */
    suspend fun verifyPayment(
        authToken: String?,
        referenceId: String,
        isDirectCharge: Boolean
    ): Result<PayChanguTransactionResult> = withContext(Dispatchers.IO) {
        val authRes = requireAuthContext(authToken)
        if (authRes.isFailure) return@withContext Result.failure(authRes.exceptionOrNull()!!)
        val (anonKey, jwt) = authRes.getOrThrow()

        try {
            val payload = JSONObject().apply {
                put("reference_id", referenceId)
                put("is_direct_charge", isDirectCharge)
            }
            val req = Request.Builder()
                .url(edgeUrl("paychangu-verify"))
                .addHeader("Accept", "application/json")
                .addHeader("apikey", anonKey)
                .addHeader("Authorization", "Bearer $jwt")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        Exception(extractErrorMessage(body, "PayChangu verification failed (HTTP ${resp.code})"))
                    )
                }
                val root = JSONObject(body)
                val status = root.optString("status", "pending")
                val verified = root.optBoolean("verified", false)
                Result.success(
                    PayChanguTransactionResult(
                        referenceId = root.optString("reference_id", referenceId),
                        status = status,
                        amountMwk = root.optDouble("amount_mwk", 0.0),
                        message = root.optString("message", "Status: $status"),
                        rawStatus = status,
                        verified = verified
                    )
                )
            }
        } catch (e: IOException) {
            Result.failure(IOException("Network error verifying payment: ${e.message}", e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Dispatches or rejects an artist withdrawal via Supabase Edge Function `payout-processor`.
     */
    suspend fun processArtistPayout(
        authToken: String?,
        withdrawalId: String,
        adminAction: String,
        rejectionReason: String? = null
    ): Result<PayChanguTransactionResult> = withContext(Dispatchers.IO) {
        val authRes = requireAuthContext(authToken)
        if (authRes.isFailure) return@withContext Result.failure(authRes.exceptionOrNull()!!)
        val (anonKey, jwt) = authRes.getOrThrow()

        try {
            val payload = JSONObject().apply {
                put("withdrawal_id", withdrawalId)
                put("admin_action", adminAction)
                if (!rejectionReason.isNullOrBlank()) put("rejection_reason", rejectionReason)
            }
            val req = Request.Builder()
                .url(edgeUrl("payout-processor"))
                .addHeader("Accept", "application/json")
                .addHeader("apikey", anonKey)
                .addHeader("Authorization", "Bearer $jwt")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        Exception(extractErrorMessage(body, "Payout processor failed (HTTP ${resp.code})"))
                    )
                }
                val root = JSONObject(body)
                val status = root.optString("status", "PROCESSING")
                Result.success(
                    PayChanguTransactionResult(
                        referenceId = root.optString("external_reference")
                            .ifBlank { root.optString("reference_id", withdrawalId) },
                        status = status,
                        amountMwk = root.optDouble("amount_mwk", 0.0),
                        message = root.optString("message", "Payout status: $status"),
                        rawStatus = status,
                        verified = root.optBoolean("success", false)
                    )
                )
            }
        } catch (e: IOException) {
            Result.failure(IOException("Network error contacting payout processor: ${e.message}", e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Dispatches a direct Master Admin platform wallet withdrawal to Airtel Money or TNM Mpamba
     * through Supabase Edge Function `payout-processor` (`INITIATE_PLATFORM_PAYOUT`).
     */
    suspend fun initiatePlatformPayout(
        authToken: String?,
        destination: PayoutDestination,
        phoneNumber: String,
        amountMwk: Double,
        feeMwk: Double,
        netPayoutMwk: Double,
        recipientName: String,
        recipientEmail: String,
        referenceId: String,
        idempotencyKey: String
    ): Result<PayChanguTransactionResult> = withContext(Dispatchers.IO) {
        if (!PayChanguOperatorMatcher.isValidMalawiPhone(destination, phoneNumber)) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    "Invalid ${destination.displayName} number. Use prefix ${destination.prefixes.joinToString("/")} (10 digits)."
                )
            )
        }
        val authRes = requireAuthContext(authToken)
        if (authRes.isFailure) return@withContext Result.failure(authRes.exceptionOrNull()!!)
        val (anonKey, jwt) = authRes.getOrThrow()

        try {
            val payload = JSONObject().apply {
                put("admin_action", "INITIATE_PLATFORM_PAYOUT")
                put("wallet_type", "PLATFORM")
                put("destination", destination.name)
                put("phone_number", PayChanguOperatorMatcher.formatMalawiPhone(phoneNumber))
                put("amount_mwk", amountMwk)
                put("fee_mwk", feeMwk)
                put("net_payout_mwk", netPayoutMwk)
                put("recipient_name", recipientName)
                put("recipient_email", recipientEmail)
                put("reference_id", referenceId)
                put("idempotency_key", idempotencyKey)
            }
            val req = Request.Builder()
                .url(edgeUrl("payout-processor"))
                .addHeader("Accept", "application/json")
                .addHeader("apikey", anonKey)
                .addHeader("Authorization", "Bearer $jwt")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        Exception(extractErrorMessage(body, "Platform PayChangu payout failed (HTTP ${resp.code})"))
                    )
                }
                val root = JSONObject(body)
                val status = root.optString("status", "PROCESSING")
                val isCompleted = status.equals("COMPLETED", ignoreCase = true) ||
                    status.equals("SUCCESSFUL", ignoreCase = true) ||
                    status.equals("SUCCESS", ignoreCase = true)
                Result.success(
                    PayChanguTransactionResult(
                        referenceId = root.optString("external_reference")
                            .ifBlank { root.optString("reference_id", referenceId) },
                        status = status,
                        amountMwk = root.optDouble("amount_mwk", amountMwk),
                        message = root.optString("message", "Payout status: $status"),
                        rawStatus = root.optString("gateway_mode", status),
                        verified = isCompleted
                    )
                )
            }
        } catch (e: IOException) {
            Result.failure(IOException("Network error contacting platform payout processor: ${e.message}", e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Queries PayChangu outgoing payout details via Supabase Edge Function `payout-processor` (`VERIFY_PAYOUT`).
     */
    suspend fun verifyPayoutStatus(
        authToken: String?,
        referenceId: String,
        walletType: String = "PLATFORM",
        withdrawalId: String? = null
    ): Result<PayChanguTransactionResult> = withContext(Dispatchers.IO) {
        val authRes = requireAuthContext(authToken)
        if (authRes.isFailure) return@withContext Result.failure(authRes.exceptionOrNull()!!)
        val (anonKey, jwt) = authRes.getOrThrow()

        try {
            val payload = JSONObject().apply {
                put("admin_action", "VERIFY_PAYOUT")
                put("wallet_type", walletType)
                put("reference_id", referenceId)
                put("charge_id", referenceId)
                if (!withdrawalId.isNullOrBlank()) put("withdrawal_id", withdrawalId)
            }
            val req = Request.Builder()
                .url(edgeUrl("payout-processor"))
                .addHeader("Accept", "application/json")
                .addHeader("apikey", anonKey)
                .addHeader("Authorization", "Bearer $jwt")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        Exception(extractErrorMessage(body, "Payout status verification failed (HTTP ${resp.code})"))
                    )
                }
                val root = JSONObject(body)
                val status = root.optString("status", "PROCESSING")
                Result.success(
                    PayChanguTransactionResult(
                        referenceId = root.optString("external_reference")
                            .ifBlank { root.optString("reference_id", referenceId) },
                        status = status,
                        amountMwk = root.optDouble("amount_mwk", 0.0),
                        message = root.optString("message", "Payout status: $status"),
                        rawStatus = root.optString("raw_status", status),
                        verified = root.optBoolean("verified", false)
                    )
                )
            }
        } catch (e: IOException) {
            Result.failure(IOException("Network error verifying PayChangu payout: ${e.message}", e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun extractErrorMessage(body: String, fallback: String): String {
        if (body.isBlank()) return fallback
        return try {
            val obj = JSONObject(body)
            obj.optString("error").ifBlank {
                obj.optString("message").ifBlank {
                    obj.optString("msg").ifBlank { fallback }
                }
            }
        } catch (_: Exception) {
            fallback
        }
    }
}
