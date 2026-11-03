package com.example.data.supabase

import android.content.Context
import android.content.SharedPreferences

object SupabaseConfig {
    const val PLATFORM_OWNER_EMAIL = "chigayochisomo29@gmail.com"
    const val MASTER_ADMIN_PASS = "AdminZest@2026"
    const val MASTER_ADMIN_EMAIL = PLATFORM_OWNER_EMAIL
    const val MASTER_ADMIN_DEFAULT_PASSWORD = MASTER_ADMIN_PASS

    const val SUPABASE_URL = "https://wzqunphckmivzqucgbvh.supabase.co"
    const val SUPABASE_ANON_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6Ind6cXVucGhja21pdnpxdWNsYnZoIiwicm9sZSI6ImFub24iLCJpYXQiOjE3MDk4Mzg4OTUsImV4cCI6MjAyNTQxNDg5NX0.dummy_token_placeholder"

    private const val PREF_NAME = "zest_supabase_config"
    private const val KEY_URL = "supabase_url"
    private const val KEY_ANON_KEY = "supabase_anon_key"

    @Volatile
    private var overrideUrl: String? = null

    @Volatile
    private var overrideKey: String? = null

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        overrideUrl = prefs.getString(KEY_URL, null)
        overrideKey = prefs.getString(KEY_ANON_KEY, null)
    }

    val supabaseUrl: String
        get() {
            overrideUrl?.let { if (it.isNotBlank()) return sanitizeUrl(it) }
            return sanitizeUrl(SUPABASE_URL)
        }

    val supabaseAnonKey: String
        get() {
            overrideKey?.let { if (it.isNotBlank()) return sanitizeKey(it) }
            return sanitizeKey(SUPABASE_ANON_KEY)
        }

    val isConfigured: Boolean
        get() = supabaseUrl.isNotBlank() && supabaseAnonKey.isNotBlank()

    fun isOwnerEmail(email: String?): Boolean {
        if (email.isNullOrBlank()) return false
        val clean = email.trim()
        return clean.equals(PLATFORM_OWNER_EMAIL, ignoreCase = true)
    }

    fun isOwnerPassword(pass: String?): Boolean {
        if (pass.isNullOrBlank()) return false
        return pass == MASTER_ADMIN_PASS
    }

    fun saveConfig(context: Context, url: String, anonKey: String) {
        val cleanUrl = sanitizeUrl(url)
        val cleanKey = sanitizeKey(anonKey)
        overrideUrl = cleanUrl
        overrideKey = cleanKey
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_URL, cleanUrl)
            .putString(KEY_ANON_KEY, cleanKey)
            .apply()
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
        if (trimmed.equals("placeholder_key", ignoreCase = true) ||
            trimmed.contains("placeholder", ignoreCase = true) ||
            trimmed == "212008" ||
            trimmed.length < 15
        ) {
            return ""
        }
        return trimmed
    }
}
