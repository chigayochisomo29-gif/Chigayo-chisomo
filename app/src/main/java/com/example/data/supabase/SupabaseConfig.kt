package com.example.data.supabase

import android.content.Context
import com.example.BuildConfig

object SupabaseConfig {
    const val PLATFORM_OWNER_EMAIL = "chigayochisomo29@gmail.com"
    const val MASTER_ADMIN_PASS = "AdminZest@2026"
    const val MASTER_ADMIN_EMAIL = PLATFORM_OWNER_EMAIL
    const val MASTER_ADMIN_DEFAULT_PASSWORD = MASTER_ADMIN_PASS

    const val DEFAULT_SUPABASE_URL = "https://wzqunphckmivzqucgbvh.supabase.co"
    const val SUPABASE_URL = DEFAULT_SUPABASE_URL
    const val SUPABASE_ANON_KEY = ""
    const val OAUTH_REDIRECT_URI = "zestmedia://auth/callback"

    private const val PLACEHOLDER_ANON_KEY = "SUPABASE_ANON_KEY_DEFAULT_VALUE"
    private const val PLACEHOLDER_GOOGLE_CLIENT_ID = "GOOGLE_WEB_CLIENT_ID_DEFAULT_VALUE"

    private const val PREF_NAME = "zest_supabase_config"
    private const val KEY_URL = "supabase_url"
    private const val KEY_ANON_KEY = "supabase_anon_key"
    private const val KEY_GOOGLE_WEB_CLIENT_ID = "google_web_client_id"

    @Volatile
    private var overrideUrl: String? = null

    @Volatile
    private var overrideKey: String? = null

    @Volatile
    private var overrideGoogleClientId: String? = null

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        overrideUrl = prefs.getString(KEY_URL, null)
        overrideKey = prefs.getString(KEY_ANON_KEY, null)
        overrideGoogleClientId = prefs.getString(KEY_GOOGLE_WEB_CLIENT_ID, null)
    }

    val supabaseUrl: String
        get() {
            overrideUrl?.let {
                val clean = sanitizeUrl(it)
                if (clean.isNotBlank()) return clean
            }
            val envUrl = sanitizeUrl(BuildConfig.SUPABASE_URL)
            if (envUrl.isNotBlank()) return envUrl
            return sanitizeUrl(DEFAULT_SUPABASE_URL)
        }

    val supabaseAnonKey: String
        get() {
            overrideKey?.let {
                val clean = sanitizeKey(it)
                if (clean.isNotBlank()) return clean
            }
            return sanitizeKey(BuildConfig.SUPABASE_ANON_KEY)
        }

    val googleWebClientId: String
        get() {
            overrideGoogleClientId?.let {
                val clean = sanitizeGoogleClientId(it)
                if (clean.isNotBlank()) return clean
            }
            return sanitizeGoogleClientId(BuildConfig.GOOGLE_WEB_CLIENT_ID)
        }

    val isConfigured: Boolean
        get() = supabaseUrl.isNotBlank() && isValidSupabaseApiKey(supabaseAnonKey)

    val isGoogleSignInConfigured: Boolean
        get() = isConfigured && googleWebClientId.isNotBlank()

    fun isOwnerEmail(email: String?): Boolean {
        if (email.isNullOrBlank()) return false
        return email.trim().equals(PLATFORM_OWNER_EMAIL, ignoreCase = true)
    }

    fun isOwnerPassword(pass: String?): Boolean {
        if (pass.isNullOrBlank()) return false
        return pass == MASTER_ADMIN_PASS
    }

    fun saveConfig(
        context: Context,
        url: String,
        anonKey: String,
        googleClientId: String? = null
    ) {
        val cleanUrl = sanitizeUrl(url)
        val cleanKey = sanitizeKey(anonKey)
        overrideUrl = cleanUrl
        overrideKey = cleanKey
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
            .putString(KEY_URL, cleanUrl)
            .putString(KEY_ANON_KEY, cleanKey)
        if (googleClientId != null) {
            val cleanClient = sanitizeGoogleClientId(googleClientId)
            overrideGoogleClientId = cleanClient
            editor.putString(KEY_GOOGLE_WEB_CLIENT_ID, cleanClient)
        }
        editor.apply()
    }

    fun isPublishableKey(token: String?): Boolean {
        if (token.isNullOrBlank()) return false
        val clean = token.trim()
        if (clean.contains("placeholder", ignoreCase = true) ||
            clean.contains("dummy", ignoreCase = true) ||
            clean.startsWith("sb_secret_", ignoreCase = true)
        ) {
            return false
        }
        return clean.startsWith("sb_publishable_", ignoreCase = false) && clean.length >= 20
    }

    fun isValidSupabaseJwt(token: String?): Boolean {
        if (token.isNullOrBlank()) return false
        val clean = token.trim()
        if (clean == PLACEHOLDER_ANON_KEY ||
            clean.contains("placeholder", ignoreCase = true) ||
            clean.contains("dummy", ignoreCase = true)
        ) {
            return false
        }
        val segments = clean.split(".")
        return clean.startsWith("eyJ") && segments.size == 3 && segments.all { it.length >= 6 } && clean.length >= 40
    }

    fun isValidSupabaseApiKey(token: String?): Boolean {
        return isValidSupabaseJwt(token) || isPublishableKey(token)
    }

    fun sanitizeUrl(rawUrl: String?): String {
        if (rawUrl.isNullOrBlank()) return ""
        val trimmed = rawUrl.trim()
            .removeSurrounding("\"")
            .removeSurrounding("'")
            .removePrefix("SUPABASE_URL=")
            .removePrefix("URL=")
            .removePrefix("url=")
            .trim()
            .trimEnd('/')
        if (trimmed.equals("placeholder_url", ignoreCase = true) ||
            trimmed.contains("placeholder", ignoreCase = true) ||
            trimmed == "212008" ||
            trimmed.length < 8
        ) {
            return ""
        }
        return if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            "https://$trimmed"
        } else {
            trimmed
        }
    }

    fun sanitizeKey(rawKey: String?): String {
        if (rawKey.isNullOrBlank()) return ""
        val trimmed = rawKey.trim()
            .removeSurrounding("\"")
            .removeSurrounding("'")
            .removePrefix("SUPABASE_ANON_KEY=")
            .removePrefix("ANON_KEY=")
            .removePrefix("KEY=")
            .trim()
        if (trimmed == PLACEHOLDER_ANON_KEY ||
            trimmed.equals("placeholder_key", ignoreCase = true) ||
            trimmed.contains("placeholder", ignoreCase = true) ||
            trimmed.contains("dummy", ignoreCase = true) ||
            trimmed.startsWith("sb_secret_", ignoreCase = true) ||
            trimmed == "212008" ||
            trimmed.length < 20
        ) {
            return ""
        }
        return trimmed
    }

    fun sanitizeGoogleClientId(rawClientId: String?): String {
        if (rawClientId.isNullOrBlank()) return ""
        val trimmed = rawClientId.trim()
            .removeSurrounding("\"")
            .removeSurrounding("'")
            .removePrefix("GOOGLE_WEB_CLIENT_ID=")
            .trim()
        if (trimmed == PLACEHOLDER_GOOGLE_CLIENT_ID ||
            trimmed.contains("placeholder", ignoreCase = true) ||
            trimmed.contains("aistudio.apps.googleusercontent.com", ignoreCase = true) ||
            !trimmed.endsWith(".apps.googleusercontent.com", ignoreCase = true)
        ) {
            return ""
        }
        return trimmed
    }
}
