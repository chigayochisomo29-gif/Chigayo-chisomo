package com.example.data.session

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.User
import com.example.data.model.UserRole

class SessionManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("zest_session_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_IS_LOGGED_IN = "is_logged_in"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_EMAIL = "email"
        private const val KEY_FULL_NAME = "full_name"
        private const val KEY_USERNAME = "username"
        private const val KEY_ROLE = "role"
        private const val KEY_AVATAR_URL = "avatar_url"
        private const val KEY_BIO = "bio"
        private const val KEY_AUTH_TOKEN = "auth_token"
        private const val KEY_IS_VERIFIED = "is_verified"
        private const val KEY_CREATED_AT = "created_at"
    }

    fun saveUserSession(user: User) {
        prefs.edit()
            .putBoolean(KEY_IS_LOGGED_IN, true)
            .putString(KEY_USER_ID, user.id)
            .putString(KEY_EMAIL, user.email)
            .putString(KEY_FULL_NAME, user.fullName)
            .putString(KEY_USERNAME, user.username)
            .putString(KEY_ROLE, user.role.name)
            .putString(KEY_AVATAR_URL, user.avatarUrl)
            .putString(KEY_BIO, user.bio)
            .putString(KEY_AUTH_TOKEN, user.authToken)
            .putBoolean(KEY_IS_VERIFIED, user.isVerified || user.role == UserRole.ADMIN)
            .putLong(KEY_CREATED_AT, user.createdAt)
            .apply()
    }

    fun getUserSession(): User? {
        val isLoggedIn = prefs.getBoolean(KEY_IS_LOGGED_IN, false)
        if (!isLoggedIn) return null

        val id = prefs.getString(KEY_USER_ID, null) ?: return null
        val email = prefs.getString(KEY_EMAIL, "") ?: ""
        val fullName = prefs.getString(KEY_FULL_NAME, "") ?: ""
        val username = prefs.getString(KEY_USERNAME, "") ?: ""
        val roleStr = prefs.getString(KEY_ROLE, UserRole.LISTENER.name) ?: UserRole.LISTENER.name
        val avatarUrl = prefs.getString(KEY_AVATAR_URL, null)
        val bio = prefs.getString(KEY_BIO, "") ?: ""
        val token = prefs.getString(KEY_AUTH_TOKEN, null)
        val createdAt = prefs.getLong(KEY_CREATED_AT, System.currentTimeMillis())

        val role = try {
            UserRole.valueOf(roleStr)
        } catch (_: Exception) {
            UserRole.LISTENER
        }

        val isVerified = prefs.getBoolean(KEY_IS_VERIFIED, role == UserRole.ADMIN)

        return User(
            id = id,
            email = email,
            fullName = fullName,
            username = username,
            avatarUrl = avatarUrl,
            role = role,
            bio = bio,
            authToken = token,
            isVerified = isVerified,
            createdAt = createdAt
        )
    }

    fun getAuthToken(): String? {
        return prefs.getString(KEY_AUTH_TOKEN, null)
    }

    fun clearSession() {
        prefs.edit().clear().apply()
    }

    fun saveSupabaseConfig(url: String, anonKey: String) {
        prefs.edit()
            .putString("supabase_url", url.trim())
            .putString("supabase_anon_key", anonKey.trim())
            .apply()
    }

    fun getSavedSupabaseUrl(): String? = prefs.getString("supabase_url", null)
    fun getSavedSupabaseAnonKey(): String? = prefs.getString("supabase_anon_key", null)

    fun isDarkMode(): Boolean {
        return prefs.getBoolean("is_dark_mode", true)
    }

    fun setDarkMode(enabled: Boolean) {
        prefs.edit().putBoolean("is_dark_mode", enabled).apply()
    }
}
