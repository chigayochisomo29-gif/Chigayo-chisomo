package com.example.data.session

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.ArtistPaymentSettings
import com.example.data.model.ArtistPrivacySettings
import com.example.data.model.ListenerSettings
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.paychangu.PayChanguConfig
import com.example.data.supabase.SupabaseAuthSession
import com.example.data.supabase.SupabaseConfig

class SessionManager(private val context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun setSupabaseConfig(url: String, anonKey: String, googleWebClientId: String? = null) {
        SupabaseConfig.saveConfig(context, url, anonKey, googleWebClientId)
    }

    fun setPayChanguPublicKey(publicKey: String): Result<String> {
        return PayChanguConfig.savePublicKey(context, publicKey)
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
        private const val KEY_REFRESH_TOKEN = "user_refresh_token"
        private const val KEY_EXPIRES_AT = "user_token_expires_at"
        private const val KEY_AUTH_PROVIDER = "user_auth_provider"
        private const val KEY_IS_VERIFIED = "user_is_verified"
        private const val KEY_IS_DARK_THEME = "user_is_dark_theme"
        private const val KEY_ADS_ENABLED = "user_ads_enabled"
        private const val KEY_OAUTH_PKCE_VERIFIER = "oauth_pkce_verifier"
        private const val KEY_OAUTH_PENDING_ROLE = "oauth_pending_role"
        const val DEFAULT_OTP_EXPIRY_SECONDS = 600L
    }

    fun saveAuthSession(session: SupabaseAuthSession) {
        saveUserSession(session.user)
        prefs.edit()
            .putString(KEY_AUTH_TOKEN, session.accessToken)
            .putString(KEY_REFRESH_TOKEN, session.refreshToken)
            .putLong(KEY_EXPIRES_AT, session.expiresAtMillis)
            .putString(KEY_AUTH_PROVIDER, session.authProvider)
            .apply()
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

    fun getRefreshToken(): String? = prefs.getString(KEY_REFRESH_TOKEN, null)?.takeIf { it.isNotBlank() }

    fun getTokenExpiresAt(): Long = prefs.getLong(KEY_EXPIRES_AT, 0L)

    fun getAuthProvider(): String = prefs.getString(KEY_AUTH_PROVIDER, "email") ?: "email"

    fun isSessionNearExpiry(bufferMillis: Long = 120_000L): Boolean {
        val expiresAt = getTokenExpiresAt()
        if (expiresAt <= 0L) return false
        return System.currentTimeMillis() + bufferMillis >= expiresAt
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
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_EXPIRES_AT)
            .remove(KEY_AUTH_PROVIDER)
            .remove(KEY_IS_VERIFIED)
            .remove(KEY_OAUTH_PKCE_VERIFIER)
            .remove(KEY_OAUTH_PENDING_ROLE)
            .apply()
    }

    fun saveOAuthPkceState(codeVerifier: String, preferredRole: UserRole) {
        prefs.edit()
            .putString(KEY_OAUTH_PKCE_VERIFIER, codeVerifier)
            .putString(KEY_OAUTH_PENDING_ROLE, preferredRole.name)
            .apply()
    }

    fun consumeOAuthPkceState(): Pair<String, UserRole>? {
        val verifier = prefs.getString(KEY_OAUTH_PKCE_VERIFIER, null)?.takeIf { it.isNotBlank() } ?: return null
        val roleStr = prefs.getString(KEY_OAUTH_PENDING_ROLE, UserRole.LISTENER.name) ?: UserRole.LISTENER.name
        val role = runCatching { UserRole.valueOf(roleStr) }.getOrDefault(UserRole.LISTENER)
        prefs.edit()
            .remove(KEY_OAUTH_PKCE_VERIFIER)
            .remove(KEY_OAUTH_PENDING_ROLE)
            .apply()
        return verifier to role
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
        val raw = prefs.getString(key, null)
            ?: if (userId.isNullOrBlank()) prefs.getString("settings_listener_default", null) else null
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
        } catch (_: Exception) {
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
        val raw = prefs.getString(key, null)
            ?: if (artistId.isNullOrBlank()) prefs.getString("settings_payment_default", null) else null
        if (raw.isNullOrBlank()) return ArtistPaymentSettings()
        return try {
            val json = org.json.JSONObject(raw)
            ArtistPaymentSettings(
                airtelMoneyPhone = json.optString("airtelMoneyPhone", ""),
                tnmMpambaPhone = json.optString("tnmMpambaPhone", ""),
                availableBalanceMwk = json.optLong("availableBalanceMwk", 0L),
                pendingWithdrawalsMwk = json.optLong("pendingWithdrawalsMwk", 0L)
            )
        } catch (_: Exception) {
            ArtistPaymentSettings()
        }
    }

    fun saveArtistPrivacySettings(artistId: String?, settings: ArtistPrivacySettings) {
        val key = if (artistId.isNullOrBlank()) "settings_artist_privacy_default" else "settings_artist_privacy_$artistId"
        val json = org.json.JSONObject().apply {
            put("isProfilePublic", settings.isProfilePublic)
            put("notifyStreamMilestones", settings.notifyStreamMilestones)
            put("notifyRoyaltyPayouts", settings.notifyRoyaltyPayouts)
        }
        prefs.edit().putString(key, json.toString()).apply()
    }

    fun getArtistPrivacySettings(artistId: String?): ArtistPrivacySettings {
        val key = if (artistId.isNullOrBlank()) "settings_artist_privacy_default" else "settings_artist_privacy_$artistId"
        val raw = prefs.getString(key, null)
        if (raw.isNullOrBlank()) return ArtistPrivacySettings()
        return try {
            val json = org.json.JSONObject(raw)
            ArtistPrivacySettings(
                isProfilePublic = json.optBoolean("isProfilePublic", true),
                notifyStreamMilestones = json.optBoolean("notifyStreamMilestones", true),
                notifyRoyaltyPayouts = json.optBoolean("notifyRoyaltyPayouts", true)
            )
        } catch (_: Exception) {
            ArtistPrivacySettings()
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

    var isAccountSettingsPendingSync: Boolean
        get() = prefs.getBoolean("account_settings_pending_sync", false)
        set(value) = prefs.edit().putBoolean("account_settings_pending_sync", value).apply()

    var isPlatformSettingsPendingSync: Boolean
        get() = prefs.getBoolean("platform_settings_pending_sync", false)
        set(value) = prefs.edit().putBoolean("platform_settings_pending_sync", value).apply()

    fun updateUserCredentialsProfile(user: User) {
        // Profile updates persist via saveUserSession and Supabase profiles table
        saveUserSession(user)
    }

    // ========================================================================
    // OTP COUNTDOWN METADATA (CLIENT UI ONLY - NEVER STORES OR BYPASSES OTP)
    // ========================================================================
    fun storePendingOtpMeta(email: String, fullName: String, role: UserRole, ttlSeconds: Long = DEFAULT_OTP_EXPIRY_SECONDS) {
        val cleanEmail = email.lowercase().trim()
        val expiresAt = System.currentTimeMillis() + ttlSeconds * 1000L
        val json = org.json.JSONObject().apply {
            put("fullName", fullName)
            put("role", role.name)
            put("expiresAt", expiresAt)
        }
        prefs.edit().putString("otp_meta_$cleanEmail", json.toString()).apply()
    }

    fun getPendingOtpMeta(email: String): Pair<UserRole, Long> {
        val cleanEmail = email.lowercase().trim()
        val raw = prefs.getString("otp_meta_$cleanEmail", null)
            ?: return UserRole.LISTENER to DEFAULT_OTP_EXPIRY_SECONDS
        return try {
            val json = org.json.JSONObject(raw)
            val role = runCatching { UserRole.valueOf(json.optString("role")) }.getOrDefault(UserRole.LISTENER)
            val expiresAt = json.optLong("expiresAt", 0L)
            val remSec = ((expiresAt - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
            role to remSec
        } catch (_: Exception) {
            UserRole.LISTENER to DEFAULT_OTP_EXPIRY_SECONDS
        }
    }

    fun getPendingOtpFullName(email: String): String? {
        val cleanEmail = email.lowercase().trim()
        val raw = prefs.getString("otp_meta_$cleanEmail", null) ?: return null
        return try {
            val json = org.json.JSONObject(raw)
            json.optString("fullName").takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    fun clearPendingOtpMeta(email: String) {
        val cleanEmail = email.lowercase().trim()
        prefs.edit().remove("otp_meta_$cleanEmail").apply()
    }

    /**
     * Emergency bootstrap login for Master Administrator ONLY when Supabase keys are not yet configured,
     * allowing the platform owner to open Master Admin -> Supabase Live to set credentials.
     */
    fun verifyMasterAdminBootstrap(email: String, passwordAttempt: String): Result<User> {
        val cleanEmail = email.lowercase().trim()
        if (!SupabaseConfig.isOwnerEmail(cleanEmail) || !SupabaseConfig.isOwnerPassword(passwordAttempt)) {
            return Result.failure(
                IllegalStateException(
                    "Supabase Auth is not configured yet. Add SUPABASE_ANON_KEY in AI Studio Secrets or sign in as Master Administrator to configure it."
                )
            )
        }
        val adminUser = User(
            id = "u_master_owner",
            email = cleanEmail,
            fullName = "Platform Owner (Chisomo)",
            username = cleanEmail.substringBefore("@"),
            role = UserRole.ADMIN,
            isVerified = true,
            bio = "Master Platform Administrator of Zest Media Malawi"
        )
        return Result.success(adminUser)
    }
}
