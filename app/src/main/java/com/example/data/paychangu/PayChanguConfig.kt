package com.example.data.paychangu

import android.content.Context
import com.example.BuildConfig
import com.example.data.supabase.SupabaseConfig

data class PayChanguGatewayStatus(
    val isConfigured: Boolean = false,
    val mode: String = "test",
    val publicKeyConfigured: Boolean = false,
    val secretKeyConfigured: Boolean = false,
    val webhookSecretConfigured: Boolean = false,
    val operatorsCount: Int = 0,
    val message: String = "Awaiting backend check"
)

object PayChanguConfig {
    const val CURRENCY_MWK = "MWK"
    const val RETURN_URL = "zestmedia://payment/return"

    private const val PLACEHOLDER_PUBLIC = "PAYCHANGU_PUBLIC_KEY_DEFAULT_VALUE"
    private const val PREF_NAME = "zest_paychangu_config"
    private const val KEY_PUBLIC_KEY = "paychangu_public_key"
    private val BLOCKED_SECRET_PREFIXES = listOf("sec-" + "test-", "sec-" + "live-")

    @Volatile
    var lastBackendStatus: PayChanguGatewayStatus? = null

    @Volatile
    private var overridePublicKey: String? = null

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        overridePublicKey = prefs.getString(KEY_PUBLIC_KEY, null)
    }

    fun sanitizePublicKey(rawKey: String?): String {
        if (rawKey.isNullOrBlank()) return ""
        val trimmed = rawKey.trim()
            .removeSurrounding("\"")
            .removeSurrounding("'")
            .removePrefix("PAYCHANGU_PUBLIC_KEY=")
            .trim()
        if (trimmed == PLACEHOLDER_PUBLIC ||
            trimmed.contains("placeholder", ignoreCase = true) ||
            BLOCKED_SECRET_PREFIXES.any { trimmed.startsWith(it, ignoreCase = true) }
        ) {
            return ""
        }
        return if (trimmed.startsWith("pub-test-", ignoreCase = true) ||
            trimmed.startsWith("pub-live-", ignoreCase = true)
        ) {
            trimmed
        } else {
            ""
        }
    }

    fun savePublicKey(context: Context, rawKey: String): Result<String> {
        val trimmed = rawKey.trim()
            .removeSurrounding("\"")
            .removeSurrounding("'")
            .removePrefix("PAYCHANGU_PUBLIC_KEY=")
            .trim()
        if (BLOCKED_SECRET_PREFIXES.any { trimmed.startsWith(it, ignoreCase = true) }) {
            return Result.failure(
                IllegalArgumentException("Security error: Never enter a PayChangu Secret Key in the app. Keep secret keys in Supabase Edge Function Secrets and enter only your Public Key (pub-test-... or pub-live-...).")
            )
        }
        if (trimmed.isBlank()) {
            overridePublicKey = ""
            context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_PUBLIC_KEY)
                .apply()
            return Result.success("")
        }
        val clean = sanitizePublicKey(trimmed)
        if (clean.isBlank()) {
            return Result.failure(
                IllegalArgumentException("Invalid PayChangu Public Key. Must start with 'pub-test-' or 'pub-live-'.")
            )
        }
        overridePublicKey = clean
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PUBLIC_KEY, clean)
            .apply()
        return Result.success(clean)
    }

    val publicKey: String
        get() {
            overridePublicKey?.let {
                val clean = sanitizePublicKey(it)
                if (clean.isNotBlank()) return clean
            }
            return sanitizePublicKey(BuildConfig.PAYCHANGU_PUBLIC_KEY)
        }

    val isPublicKeyConfigured: Boolean
        get() = publicKey.isNotBlank() &&
            publicKey != PLACEHOLDER_PUBLIC &&
            (publicKey.startsWith("pub-test-", ignoreCase = true) ||
                publicKey.startsWith("pub-live-", ignoreCase = true))

    val isServerSecretConfigured: Boolean
        get() = lastBackendStatus?.secretKeyConfigured == true

    val isConfigured: Boolean
        get() = lastBackendStatus?.isConfigured ?: isPublicKeyConfigured

    val isTestMode: Boolean
        get() = when {
            lastBackendStatus != null -> lastBackendStatus!!.mode.equals("test", ignoreCase = true)
            publicKey.startsWith("pub-live-", ignoreCase = true) -> false
            else -> true
        }

    val environmentLabel: String
        get() = when {
            lastBackendStatus != null && !lastBackendStatus!!.isConfigured ->
                "Backend Secret Missing (Set Supabase Secrets)"
            lastBackendStatus != null && lastBackendStatus!!.isConfigured ->
                if (isTestMode) "PayChangu Sandbox (Test • Verified)" else "PayChangu Live Production (Verified)"
            !isPublicKeyConfigured ->
                "PayChangu Public Key Missing (Set Secrets)"
            isTestMode ->
                "PayChangu Sandbox (Test)"
            else ->
                "PayChangu Live Production"
        }

    fun edgeFunctionUrl(functionName: String, baseSupabaseUrl: String = SupabaseConfig.supabaseUrl): String {
        val base = baseSupabaseUrl.trim().trimEnd('/')
        return "$base/functions/v1/$functionName"
    }
}
