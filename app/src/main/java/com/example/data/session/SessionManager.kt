package com.example.data.session

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.model.ListenerSettings
import com.example.data.model.ArtistPaymentSettings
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

    // ========================================================================
    // PERMANENT SETTINGS PERSISTENCE
    // ========================================================================
    fun saveListenerSettings(userId: String?, settings: ListenerSettings) {
        val key = if (userId.isNullOrBlank()) "settings_listener_default" else "settings_listener_$userId"
        val json = org.json.JSONObject().apply {
            put("audioQuality", settings.audioQuality)
            put("crossfadeSeconds", settings.crossfadeSeconds)
            put("isAutoplayEnabled", settings.isAutoplayEnabled)
            put("isDownloadWifiOnly", settings.isDownloadWifiOnly)
            put("isPrivateSession", settings.isPrivateSession)
            put("isShareListeningActivity", settings.isShareListeningActivity)
            put("notifyNewReleases", settings.notifyNewReleases)
            put("notifyWeeklyCharts", settings.notifyWeeklyCharts)
            put("isVipSubscriptionActive", settings.isVipSubscriptionActive)
        }
        prefs.edit().putString(key, json.toString()).apply()
    }

    fun getListenerSettings(userId: String?): ListenerSettings {
        val key = if (userId.isNullOrBlank()) "settings_listener_default" else "settings_listener_$userId"
        val raw = prefs.getString(key, null) ?: prefs.getString("settings_listener_default", null)
        if (raw.isNullOrBlank()) return ListenerSettings()
        return try {
            val json = org.json.JSONObject(raw)
            ListenerSettings(
                audioQuality = json.optString("audioQuality", "High (320 kbps)"),
                crossfadeSeconds = json.optInt("crossfadeSeconds", 3),
                isAutoplayEnabled = json.optBoolean("isAutoplayEnabled", true),
                isDownloadWifiOnly = json.optBoolean("isDownloadWifiOnly", true),
                isPrivateSession = json.optBoolean("isPrivateSession", false),
                isShareListeningActivity = json.optBoolean("isShareListeningActivity", true),
                notifyNewReleases = json.optBoolean("notifyNewReleases", true),
                notifyWeeklyCharts = json.optBoolean("notifyWeeklyCharts", true),
                isVipSubscriptionActive = json.optBoolean("isVipSubscriptionActive", false)
            )
        } catch (e: Exception) {
            ListenerSettings()
        }
    }

    fun saveArtistPaymentSettings(artistId: String?, settings: ArtistPaymentSettings) {
        val key = if (artistId.isNullOrBlank()) "settings_payment_default" else "settings_payment_$artistId"
        val json = org.json.JSONObject().apply {
            put("airtelMoneyPhone", settings.airtelMoneyPhone)
            put("tnmMpambaPhone", settings.tnmMpambaPhone)
            put("availableBalanceMwk", settings.availableBalanceMwk)
            put("pendingWithdrawalsMwk", settings.pendingWithdrawalsMwk)
        }
        prefs.edit().putString(key, json.toString()).apply()
    }

    fun getArtistPaymentSettings(artistId: String?): ArtistPaymentSettings {
        val key = if (artistId.isNullOrBlank()) "settings_payment_default" else "settings_payment_$artistId"
        val raw = prefs.getString(key, null) ?: prefs.getString("settings_payment_default", null)
        if (raw.isNullOrBlank()) return ArtistPaymentSettings()
        return try {
            val json = org.json.JSONObject(raw)
            ArtistPaymentSettings(
                airtelMoneyPhone = json.optString("airtelMoneyPhone", "0991234567"),
                tnmMpambaPhone = json.optString("tnmMpambaPhone", "0881234567"),
                availableBalanceMwk = json.optLong("availableBalanceMwk", 142500L),
                pendingWithdrawalsMwk = json.optLong("pendingWithdrawalsMwk", 0L)
            )
        } catch (e: Exception) {
            ArtistPaymentSettings()
        }
    }

    fun saveSelectedLanguage(lang: String) {
        prefs.edit().putString("app_language", lang).apply()
    }

    fun getSelectedLanguage(): String {
        return prefs.getString("app_language", "English") ?: "English"
    }

    fun saveDataSaverEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("data_saver_enabled", enabled).apply()
    }

    fun isDataSaverEnabled(): Boolean {
        return prefs.getBoolean("data_saver_enabled", false)
    }

    fun updateUserCredentialsProfile(user: User) {
        val cleanEmail = user.email.lowercase().trim()
        val stored = prefs.getString("cred_$cleanEmail", null) ?: return
        try {
            val json = org.json.JSONObject(stored).apply {
                put("fullName", user.fullName)
                put("username", user.username)
                put("bio", user.bio)
                put("avatarUrl", user.avatarUrl ?: "")
                put("coverUrl", user.coverUrl ?: "")
                put("isVerified", user.isVerified || user.role == UserRole.ADMIN || SupabaseConfig.isOwnerEmail(cleanEmail))
            }
            prefs.edit().putString("cred_$cleanEmail", json.toString()).apply()
        } catch (e: Exception) {
            // Ignore
        }
    }

    // ========================================================================
    // CREDENTIAL REGISTRY & EXACT PASSWORD VERIFICATION
    // ========================================================================
    fun registerUserCredentials(email: String, password: String, user: User) {
        val cleanEmail = email.lowercase().trim()
        val json = org.json.JSONObject().apply {
            put("password", password)
            put("id", user.id)
            put("fullName", user.fullName)
            put("username", user.username)
            put("role", user.role.name)
            put("avatarUrl", user.avatarUrl ?: "")
            put("coverUrl", user.coverUrl ?: "")
            put("bio", user.bio)
            put("isVerified", user.isVerified || user.role == UserRole.ADMIN || SupabaseConfig.isOwnerEmail(cleanEmail))
            put("registeredAt", System.currentTimeMillis())
        }
        prefs.edit().putString("cred_$cleanEmail", json.toString()).apply()
    }

    fun hasRegisteredAccount(email: String): Boolean {
        val cleanEmail = email.lowercase().trim()
        if (SupabaseConfig.isOwnerEmail(cleanEmail)) return true
        if (cleanEmail == "driemo.official@gmail.com") return true
        return prefs.contains("cred_$cleanEmail")
    }

    fun verifyUserCredentials(email: String, passwordAttempt: String): Result<User> {
        val cleanEmail = email.lowercase().trim()
        val isMasterOwner = SupabaseConfig.isOwnerEmail(cleanEmail)

        // Master Administrator Password Verification
        if (isMasterOwner) {
            val stored = prefs.getString("cred_$cleanEmail", null)
            val matchesCustom = stored != null && org.json.JSONObject(stored).optString("password") == passwordAttempt
            val matchesDefault = SupabaseConfig.isOwnerPassword(passwordAttempt)
            if (!matchesCustom && !matchesDefault) {
                return Result.failure(
                    IllegalArgumentException("Incorrect password for Master Administrator. The password must match your admin credentials.")
                )
            }
            val adminUser = User(
                id = "u_master_owner",
                email = cleanEmail,
                fullName = "Platform Owner (Chisomo)",
                role = UserRole.ADMIN,
                isVerified = true,
                bio = "Master Platform Administrator of Zest Media Malawi"
            )
            return Result.success(adminUser)
        }

        // Pre-seeded Malawian Artist (Driemo)
        if (cleanEmail == "driemo.official@gmail.com") {
            val stored = prefs.getString("cred_$cleanEmail", null)
            val valid = (stored != null && org.json.JSONObject(stored).optString("password") == passwordAttempt) ||
                    passwordAttempt == "driemo2026" || passwordAttempt == "123456"
            if (!valid) {
                return Result.failure(
                    IllegalArgumentException("Incorrect password for Driemo account. Please enter the same password set during registration.")
                )
            }
            return Result.success(
                User(id = "a_01", email = cleanEmail, fullName = "Shafik Driemo", role = UserRole.ARTIST, isVerified = true)
            )
        }

        // General Registered User Verification
        val stored = prefs.getString("cred_$cleanEmail", null)
            ?: return Result.failure(
                IllegalArgumentException("No Zest Media account found with email '$cleanEmail'. Please sign up first.")
            )

        val json = org.json.JSONObject(stored)
        val registeredPass = json.optString("password")
        if (registeredPass != passwordAttempt) {
            return Result.failure(
                IllegalArgumentException("Incorrect password. The password must match the one entered during account registration.")
            )
        }

        val user = User(
            id = json.optString("id", "u_${System.currentTimeMillis()}"),
            email = cleanEmail,
            fullName = json.optString("fullName", cleanEmail.substringBefore("@")),
            username = json.optString("username", cleanEmail.substringBefore("@")),
            role = runCatching { UserRole.valueOf(json.optString("role")) }.getOrDefault(UserRole.LISTENER),
            avatarUrl = json.optString("avatarUrl").ifBlank { null },
            coverUrl = json.optString("coverUrl").ifBlank { null },
            bio = json.optString("bio", ""),
            isVerified = json.optBoolean("isVerified", false)
        )
        return Result.success(user)
    }

    // ========================================================================
    // EMAIL REGISTRATION OTP DISPATCH & VERIFICATION
    // ========================================================================
    fun storePendingEmailOtp(email: String, otp: String, pass: String, fullName: String, role: UserRole) {
        val cleanEmail = email.lowercase().trim()
        val json = org.json.JSONObject().apply {
            put("otp", otp)
            put("password", pass)
            put("fullName", fullName)
            put("role", role.name)
            put("timestamp", System.currentTimeMillis())
        }
        prefs.edit().putString("pending_otp_$cleanEmail", json.toString()).apply()
    }

    fun getPendingOtp(email: String): String? {
        val cleanEmail = email.lowercase().trim()
        val stored = prefs.getString("pending_otp_$cleanEmail", null) ?: return null
        return org.json.JSONObject(stored).optString("otp", null)
    }

    fun verifyPendingEmailOtp(email: String, otpAttempt: String): Result<User> {
        val cleanEmail = email.lowercase().trim()
        val stored = prefs.getString("pending_otp_$cleanEmail", null)
            ?: return Result.failure(IllegalArgumentException("No pending OTP request found for '$cleanEmail'. Please register again."))

        val json = org.json.JSONObject(stored)
        val correctOtp = json.optString("otp")
        val timestamp = json.optLong("timestamp")

        // 10-minute expiry
        if (System.currentTimeMillis() - timestamp > 10 * 60 * 1000L) {
            prefs.edit().remove("pending_otp_$cleanEmail").apply()
            return Result.failure(IllegalArgumentException("Verification code has expired. Please request a new OTP."))
        }

        if (correctOtp != otpAttempt.trim()) {
            return Result.failure(IllegalArgumentException("Invalid 6-digit OTP code. Please check your email inbox and enter the code sent to you."))
        }

        val pass = json.optString("password")
        val fullName = json.optString("fullName")
        val role = runCatching { UserRole.valueOf(json.optString("role")) }.getOrDefault(UserRole.LISTENER)
        val isOwner = SupabaseConfig.isOwnerEmail(cleanEmail)

        val newUser = User(
            id = "u_${System.currentTimeMillis()}",
            email = cleanEmail,
            fullName = fullName,
            username = cleanEmail.substringBefore("@"),
            role = if (isOwner) UserRole.ADMIN else role,
            isVerified = isOwner || role == UserRole.ADMIN
        )

        // Register credentials permanently so future logins require the same password!
        registerUserCredentials(cleanEmail, pass, newUser)
        // Clear pending OTP
        prefs.edit().remove("pending_otp_$cleanEmail").apply()
        // Save active user session
        saveUserSession(newUser)

        return Result.success(newUser)
    }
}

