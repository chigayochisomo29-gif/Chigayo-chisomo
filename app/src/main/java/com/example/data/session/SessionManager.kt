package com.example.data.session

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.supabase.SupabaseConfig

class SessionManager(private val context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun setSupabaseConfig(url: String, anonKey: String) {
        SupabaseConfig.saveConfig(context, url, anonKey)
    }

    companion object {
        private const val PREF_NAME = "zest_user_session"
        private const val KEY_ID = "user_id"
        private const val KEY_EMAIL = "user_email"
        private const val KEY_FULL_NAME = "user_full_name"
        private const val KEY_USERNAME = "user_username"
        private const val KEY_AVATAR_URL = "user_avatar_url"
        private const val KEY_COVER_URL = "user_cover_url"
        private const val KEY_ROLE = "user_role"
        private const val KEY_BIO = "user_bio"
        private const val KEY_AUTH_TOKEN = "user_auth_token"
        private const val KEY_IS_VERIFIED = "user_is_verified"
        private const val KEY_IS_DARK_THEME = "user_is_dark_theme"
        private const val KEY_ADS_ENABLED = "user_ads_enabled"
    }

    fun saveUserSession(user: User) {
        prefs.edit()
            .putString(KEY_ID, user.id)
            .putString(KEY_EMAIL, user.email)
            .putString(KEY_FULL_NAME, user.fullName)
            .putString(KEY_USERNAME, user.username)
            .putString(KEY_AVATAR_URL, user.avatarUrl)
            .putString(KEY_COVER_URL, user.coverUrl)
            .putString(KEY_ROLE, user.role.name)
            .putString(KEY_BIO, user.bio)
            .putString(KEY_AUTH_TOKEN, user.authToken)
            .putBoolean(KEY_IS_VERIFIED, user.isVerified || user.role == UserRole.ADMIN || SupabaseConfig.isOwnerEmail(user.email))
            .apply()
    }

    fun getUserSession(): User? {
        val id = prefs.getString(KEY_ID, null) ?: return null
        val email = prefs.getString(KEY_EMAIL, "") ?: ""
        val fullName = prefs.getString(KEY_FULL_NAME, "User") ?: "User"
        val username = prefs.getString(KEY_USERNAME, "") ?: ""
        val avatarUrl = prefs.getString(KEY_AVATAR_URL, null)
        val coverUrl = prefs.getString(KEY_COVER_URL, null)
        val roleStr = prefs.getString(KEY_ROLE, UserRole.LISTENER.name) ?: UserRole.LISTENER.name
        val role = runCatching { UserRole.valueOf(roleStr) }.getOrDefault(UserRole.LISTENER)
        val bio = prefs.getString(KEY_BIO, "") ?: ""
        val authToken = prefs.getString(KEY_AUTH_TOKEN, null)
        val isVerified = prefs.getBoolean(KEY_IS_VERIFIED, false) || role == UserRole.ADMIN || SupabaseConfig.isOwnerEmail(email)

        return User(
            id = id,
            email = email,
            fullName = fullName,
            username = username,
            avatarUrl = avatarUrl,
            coverUrl = coverUrl,
            role = role,
            bio = bio,
            authToken = authToken,
            isVerified = isVerified
        )
    }

    fun clearSession() {
        prefs.edit()
            .remove(KEY_ID)
            .remove(KEY_EMAIL)
            .remove(KEY_FULL_NAME)
            .remove(KEY_USERNAME)
            .remove(KEY_AVATAR_URL)
            .remove(KEY_COVER_URL)
            .remove(KEY_ROLE)
            .remove(KEY_BIO)
            .remove(KEY_AUTH_TOKEN)
            .remove(KEY_IS_VERIFIED)
            .apply()
    }

    var isDarkTheme: Boolean
        get() = prefs.getBoolean(KEY_IS_DARK_THEME, true)
        set(value) = prefs.edit().putBoolean(KEY_IS_DARK_THEME, value).apply()

    var isAdsEnabled: Boolean
        get() = prefs.getBoolean(KEY_ADS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_ADS_ENABLED, value).apply()
}
