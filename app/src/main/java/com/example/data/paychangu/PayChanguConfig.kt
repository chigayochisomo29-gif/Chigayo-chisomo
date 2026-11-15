package com.example.data.paychangu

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

    @Volatile
    var lastBackendStatus: PayChanguGatewayStatus? = null

    val publicKey: String
        get() = BuildConfig.PAYCHANGU_PUBLIC_KEY.trim()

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
