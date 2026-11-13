package com.example.data.paychangu

import com.example.data.model.PayoutDestination
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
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
    val message: String
)

data class PayChanguTransactionResult(
    val referenceId: String,
    val status: String,
    val amountMwk: Double,
    val message: String,
    val rawStatus: String
)

object PayChanguOperatorMatcher {
    fun formatMalawiPhone(rawPhone: String): String {
        val digitsOnly = rawPhone.replace(" ", "").replace("-", "").trim()
        val stripped = digitsOnly.removePrefix("+265").removePrefix("265")
        return if (stripped.startsWith("0")) stripped else "0$stripped"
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

class PayChanguClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun requireSecretKey(): String? {
        return if (PayChanguConfig.isSecretKeyConfigured) PayChanguConfig.secretKey else null
    }

    private fun missingKeysFailure(): Exception {
        return IllegalStateException(
            "PayChangu API keys are not configured. Enter PAYCHANGU_PUBLIC_KEY and PAYCHANGU_SECRET_KEY in the AI Studio Secrets panel."
        )
    }

    /**
     * Fetches supported Malawian Mobile Money operators and their PayChangu ref_id values.
     */
    suspend fun fetchMobileMoneyOperators(): Result<List<PayChanguOperator>> = withContext(Dispatchers.IO) {
        val secretKey = requireSecretKey() ?: return@withContext Result.failure(missingKeysFailure())
        try {
            val request = Request.Builder()
                .url("${PayChanguConfig.BASE_URL}/mobile-money")
                .addHeader("Accept", "application/json")
                .addHeader("Authorization", "Bearer $secretKey")
                .get()
                .build()

            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        Exception(extractErrorMessage(body, "PayChangu HTTP ${resp.code}"))
                    )
                }
                val root = JSONObject(body)
                val dataArr = root.optJSONArray("data") ?: JSONArray()
                val operators = mutableListOf<PayChanguOperator>()
                for (i in 0 until dataArr.length()) {
                    val obj = dataArr.optJSONObject(i) ?: continue
                    val refId = obj.optString("ref_id").ifBlank { obj.optString("id") }
                    val name = obj.optString("name", "")
                    val shortCode = obj.optString("short_code", obj.optString("code", ""))
                    if (refId.isNotBlank()) {
                        operators.add(PayChanguOperator(refId = refId, name = name, shortCode = shortCode))
                    }
                }
                if (operators.isEmpty()) {
                    Result.failure(Exception("PayChangu returned no active mobile money operators."))
                } else {
                    Result.success(operators)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Initializes a hosted PayChangu Standard Checkout session (POST /payment).
     */
    suspend fun initiateStandardCheckout(
        txRef: String,
        amountMwk: Double,
        email: String,
        firstName: String,
        lastName: String,
        title: String,
        description: String
    ): Result<PayChanguCheckoutResult> = withContext(Dispatchers.IO) {
        val secretKey = requireSecretKey() ?: return@withContext Result.failure(missingKeysFailure())
        try {
            val payload = JSONObject().apply {
                put("amount", amountMwk.toLong().toString())
                put("currency", PayChanguConfig.CURRENCY_MWK)
                put("email", email.ifBlank { "listener@zestmedia.mw" })
                put("first_name", firstName.ifBlank { "Zest" })
                put("last_name", lastName.ifBlank { "User" })
                put("tx_ref", txRef)
                put("callback_url", PayChanguConfig.CALLBACK_URL)
                put("return_url", PayChanguConfig.RETURN_URL)
                put("customization", JSONObject().apply {
                    put("title", title)
                    put("description", description)
                })
            }

            val request = Request.Builder()
                .url("${PayChanguConfig.BASE_URL}/payment")
                .addHeader("Accept", "application/json")
                .addHeader("Content-Type", "application/json")
                .addHeader("Authorization", "Bearer $secretKey")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        Exception(extractErrorMessage(body, "PayChangu checkout failed (${resp.code})"))
                    )
                }
                val root = JSONObject(body)
                val data = root.optJSONObject("data") ?: root
                val checkoutUrl = data.optString("checkout_url")
                val nestedData = data.optJSONObject("data")
                val returnedTxRef = nestedData?.optString("tx_ref")?.takeIf { it.isNotBlank() }
                    ?: data.optString("tx_ref").takeIf { it.isNotBlank() }
                    ?: txRef
                val status = root.optString("status", "success")
                val message = root.optString("message", "PayChangu checkout initialized")

                if (checkoutUrl.isBlank()) {
                    Result.failure(Exception("PayChangu did not return a checkout URL."))
                } else {
                    Result.success(
                        PayChanguCheckoutResult(
                            txRef = returnedTxRef,
                            checkoutUrl = checkoutUrl,
                            status = status,
                            message = message
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Collects a direct Mobile Money payment (Airtel Money / TNM Mpamba) via PayChangu.
     */
    suspend fun initiateDirectMobileMoneyCharge(
        provider: PayoutDestination,
        mobile: String,
        amountMwk: Double,
        chargeId: String,
        email: String,
        firstName: String,
        lastName: String
    ): Result<PayChanguTransactionResult> = withContext(Dispatchers.IO) {
        val operatorsRes = fetchMobileMoneyOperators()
        if (operatorsRes.isFailure) {
            return@withContext Result.failure(operatorsRes.exceptionOrNull()!!)
        }
        val operatorRefId = PayChanguOperatorMatcher.matchOperatorRefId(operatorsRes.getOrThrow(), provider)
            ?: return@withContext Result.failure(
                Exception("Could not find ${provider.displayName} operator in PayChangu operator directory.")
            )

        val secretKey = requireSecretKey() ?: return@withContext Result.failure(missingKeysFailure())
        val formattedMobile = PayChanguOperatorMatcher.formatMalawiPhone(mobile)

        try {
            val payload = JSONObject().apply {
                put("mobile_money_operator_ref_id", operatorRefId)
                put("mobile", formattedMobile)
                put("amount", amountMwk.toLong().toString())
                put("charge_id", chargeId)
                put("email", email.ifBlank { "listener@zestmedia.mw" })
                put("first_name", firstName.ifBlank { "Zest" })
                put("last_name", lastName.ifBlank { "User" })
            }

            val request = Request.Builder()
                .url("${PayChanguConfig.BASE_URL}/mobile-money/payments/initialize")
                .addHeader("Accept", "application/json")
                .addHeader("Content-Type", "application/json")
                .addHeader("Authorization", "Bearer $secretKey")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        Exception(extractErrorMessage(body, "PayChangu charge failed (${resp.code})"))
                    )
                }
                val root = JSONObject(body)
                val data = root.optJSONObject("data") ?: JSONObject()
                val refId = data.optString("charge_id").ifBlank {
                    data.optString("ref_id").ifBlank { chargeId }
                }
                val rawStatus = data.optString("status", root.optString("status", "pending"))
                val message = root.optString("message", "Mobile Money prompt sent to $formattedMobile")

                Result.success(
                    PayChanguTransactionResult(
                        referenceId = refId,
                        status = rawStatus,
                        amountMwk = data.optDouble("amount", amountMwk),
                        message = message,
                        rawStatus = rawStatus
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Initiates a Mobile Money disbursement/payout to Airtel Money or TNM Mpamba via PayChangu.
     */
    suspend fun initiateMobileMoneyPayout(
        provider: PayoutDestination,
        mobile: String,
        amountMwk: Double,
        chargeId: String,
        email: String,
        firstName: String,
        lastName: String
    ): Result<PayChanguTransactionResult> = withContext(Dispatchers.IO) {
        val operatorsRes = fetchMobileMoneyOperators()
        if (operatorsRes.isFailure) {
            return@withContext Result.failure(operatorsRes.exceptionOrNull()!!)
        }
        val operatorRefId = PayChanguOperatorMatcher.matchOperatorRefId(operatorsRes.getOrThrow(), provider)
            ?: return@withContext Result.failure(
                Exception("Could not find ${provider.displayName} payout operator in PayChangu.")
            )

        val secretKey = requireSecretKey() ?: return@withContext Result.failure(missingKeysFailure())
        val formattedMobile = PayChanguOperatorMatcher.formatMalawiPhone(mobile)

        try {
            val payload = JSONObject().apply {
                put("mobile_money_operator_ref_id", operatorRefId)
                put("mobile", formattedMobile)
                put("amount", amountMwk.toLong().toString())
                put("charge_id", chargeId)
                if (email.isNotBlank()) put("email", email)
                if (firstName.isNotBlank()) put("first_name", firstName)
                if (lastName.isNotBlank()) put("last_name", lastName)
                if (PayChanguConfig.isTestMode) {
                    put("transaction_status", "successful")
                }
            }

            val request = Request.Builder()
                .url("${PayChanguConfig.BASE_URL}/mobile-money/payouts/initialize")
                .addHeader("Accept", "application/json")
                .addHeader("Content-Type", "application/json")
                .addHeader("Authorization", "Bearer $secretKey")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        Exception(extractErrorMessage(body, "PayChangu payout failed (${resp.code})"))
                    )
                }
                val root = JSONObject(body)
                val data = root.optJSONObject("data") ?: JSONObject()
                val transactionObj = data.optJSONObject("transaction") ?: data
                val refId = transactionObj.optString("charge_id").ifBlank {
                    transactionObj.optString("ref_id").ifBlank { chargeId }
                }
                val rawStatus = transactionObj.optString("status", root.optString("status", "pending"))
                val message = root.optString("message", "PayChangu disbursement initialized")

                Result.success(
                    PayChanguTransactionResult(
                        referenceId = refId,
                        status = rawStatus,
                        amountMwk = transactionObj.optDouble("amount", amountMwk),
                        message = message,
                        rawStatus = rawStatus
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Verifies a Standard Checkout transaction status by tx_ref (GET /verify-payment/{tx_ref}).
     */
    suspend fun verifyPayment(txRef: String): Result<PayChanguTransactionResult> = withContext(Dispatchers.IO) {
        val secretKey = requireSecretKey() ?: return@withContext Result.failure(missingKeysFailure())
        try {
            val request = Request.Builder()
                .url("${PayChanguConfig.BASE_URL}/verify-payment/$txRef")
                .addHeader("Accept", "application/json")
                .addHeader("Authorization", "Bearer $secretKey")
                .get()
                .build()

            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        Exception(extractErrorMessage(body, "PayChangu verify HTTP ${resp.code}"))
                    )
                }
                val root = JSONObject(body)
                val data = root.optJSONObject("data") ?: JSONObject()
                val status = data.optString("status", root.optString("status", "pending"))
                val amount = data.optDouble("amount", 0.0)
                val ref = data.optString("tx_ref", txRef)
                val msg = root.optString("message", "Verification status: $status")
                Result.success(
                    PayChanguTransactionResult(
                        referenceId = ref,
                        status = status,
                        amountMwk = amount,
                        message = msg,
                        rawStatus = status
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Verifies a Direct Mobile Money charge status by charge_id (GET /mobile-money/payments/{chargeId}/verify).
     */
    suspend fun verifyDirectMobileMoneyCharge(chargeId: String): Result<PayChanguTransactionResult> = withContext(Dispatchers.IO) {
        val secretKey = requireSecretKey() ?: return@withContext Result.failure(missingKeysFailure())
        try {
            val request = Request.Builder()
                .url("${PayChanguConfig.BASE_URL}/mobile-money/payments/$chargeId/verify")
                .addHeader("Accept", "application/json")
                .addHeader("Authorization", "Bearer $secretKey")
                .get()
                .build()

            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        Exception(extractErrorMessage(body, "PayChangu charge verify HTTP ${resp.code}"))
                    )
                }
                val root = JSONObject(body)
                val data = root.optJSONObject("data") ?: JSONObject()
                val status = data.optString("status", root.optString("status", "pending"))
                val amount = data.optDouble("amount", 0.0)
                val msg = root.optString("message", "Charge status: $status")
                Result.success(
                    PayChanguTransactionResult(
                        referenceId = chargeId,
                        status = status,
                        amountMwk = amount,
                        message = msg,
                        rawStatus = status
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun extractErrorMessage(body: String, fallback: String): String {
        if (body.isBlank()) return fallback
        return try {
            val obj = JSONObject(body)
            obj.optString("message").ifBlank {
                obj.optJSONObject("errors")?.toString() ?: fallback
            }
        } catch (_: Exception) {
            fallback
        }
    }
}
