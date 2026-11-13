package com.example.data.paychangu

import com.example.BuildConfig

object PayChanguConfig {
    const val BASE_URL = "https://api.paychangu.com"
    const val CURRENCY_MWK = "MWK"
    const val CALLBACK_URL = "https://zestmedia.mw/api/paychangu/callback"
    const val RETURN_URL = "https://zestmedia.mw/payment/return"

    private const val PLACEHOLDER_PUBLIC = "PAYCHANGU_PUBLIC_KEY_DEFAULT_VALUE"
    private const val PLACEHOLDER_SECRET = "PAYCHANGU_SECRET_KEY_DEFAULT_VALUE"

    val publicKey: String
        get() = BuildConfig.PAYCHANGU_PUBLIC_KEY.trim()

    val secretKey: String
        get() = BuildConfig.PAYCHANGU_SECRET_KEY.trim()

    val isPublicKeyConfigured: Boolean
        get() = publicKey.isNotBlank() && publicKey != PLACEHOLDER_PUBLIC

    val isSecretKeyConfigured: Boolean
        get() = secretKey.isNotBlank() && secretKey != PLACEHOLDER_SECRET

    val isConfigured: Boolean
        get() = isPublicKeyConfigured && isSecretKeyConfigured

    val isTestMode: Boolean
        get() = secretKey.startsWith("sec-test-", ignoreCase = true) ||
            publicKey.startsWith("pub-test-", ignoreCase = true)

    val environmentLabel: String
        get() = when {
            !isConfigured -> "Not Configured (Set Secrets)"
            isTestMode -> "PayChangu Sandbox (Test)"
            else -> "PayChangu Live Production"
        }
}
