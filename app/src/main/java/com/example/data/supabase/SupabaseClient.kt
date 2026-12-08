package com.example.data.supabase

import android.util.Base64
import com.example.data.model.User
import com.example.data.model.UserRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

data class SupabaseAuthSession(
    val user: User,
    val accessToken: String,
    val refreshToken: String,
    val expiresInSeconds: Long,
    val expiresAtMillis: Long,
    val authProvider: String
)

data class SupabaseSignUpResult(
    val userId: String,
    val email: String,
    val confirmationSent: Boolean,
    val immediateSession: SupabaseAuthSession? = null
)

class SupabaseEmailNotConfirmedException(
    val email: String,
    message: String = "Email address is not verified yet. Please enter the verification code sent to your inbox."
) : Exception(message)

class SupabaseUnauthorizedException(message: String) : Exception(message)

object OAuthPkceHelper {
    fun generateCodeVerifier(): String {
        val bytes = ByteArray(48)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }

    fun generateCodeChallenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }

    fun generateNoncePair(): Pair<String, String> {
        val bytes = ByteArray(24)
        SecureRandom().nextBytes(bytes)
        val rawNonce = Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
        val hashedBytes = MessageDigest.getInstance("SHA-256").digest(rawNonce.toByteArray(Charsets.UTF_8))
        val hashedNonce = hashedBytes.joinToString("") { "%02x".format(it) }
        return rawNonce to hashedNonce
    }
}

class SupabaseClient(
    internal val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build(),
    private val urlProvider: () -> String = { SupabaseConfig.supabaseUrl },
    private val keyProvider: () -> String = { SupabaseConfig.supabaseAnonKey },
    internal val isConfiguredProvider: () -> Boolean = { SupabaseConfig.isConfigured }
) {
    internal val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    internal fun baseUrl(): String = urlProvider().trim().trimEnd('/')
    internal fun anonKey(): String = keyProvider().trim()

    internal fun requireConfigured(): Result<Unit> {
        if (!isConfiguredProvider()) {
            return Result.failure(
                IllegalStateException(
                    "Supabase Auth is not configured yet. Add SUPABASE_URL and your genuine SUPABASE_ANON_KEY in AI Studio Secrets or Master Admin -> Supabase Live."
                )
            )
        }
        return Result.success(Unit)
    }

    internal fun parseSupabaseError(body: String, httpCode: Int, fallback: String): String {
        if (body.isBlank()) return "$fallback (HTTP $httpCode)"
        return try {
            val obj = JSONObject(body)
            obj.optString("msg").takeIf { it.isNotBlank() }
                ?: obj.optString("error_description").takeIf { it.isNotBlank() }
                ?: obj.optString("message").takeIf { it.isNotBlank() }
                ?: obj.optString("error").takeIf { it.isNotBlank() }
                ?: "$fallback (HTTP $httpCode)"
        } catch (_: Exception) {
            "$fallback (HTTP $httpCode)"
        }
    }

    private fun isEmailNotConfirmedError(body: String): Boolean {
        if (body.isBlank()) return false
        return try {
            val obj = JSONObject(body)
            val errCode = obj.optString("error_code")
            val msg = obj.optString("msg") + " " + obj.optString("error_description")
            errCode.equals("email_not_confirmed", ignoreCase = true) ||
                msg.contains("email not confirmed", ignoreCase = true)
        } catch (_: Exception) {
            body.contains("email_not_confirmed", ignoreCase = true)
        }
    }

    private fun extractUserFromJson(userObj: JSONObject, authToken: String?, fallbackRole: UserRole = UserRole.LISTENER): User {
        val uid = userObj.optString("id").takeIf { it.isNotBlank() } ?: ""
        val email = userObj.optString("email").trim()
        val meta = userObj.optJSONObject("user_metadata")
        val appMeta = userObj.optJSONObject("app_metadata")

        val metaName = meta?.optString("full_name")?.takeIf { it.isNotBlank() }
            ?: meta?.optString("name")?.takeIf { it.isNotBlank() }
            ?: email.substringBefore("@").replaceFirstChar { it.uppercase() }

        val username = meta?.optString("username")?.takeIf { it.isNotBlank() }
            ?: email.substringBefore("@")

        val avatar = meta?.optString("avatar_url")?.takeIf { it.isNotBlank() }
            ?: meta?.optString("picture")?.takeIf { it.isNotBlank() }

        val roleStr = appMeta?.optString("role")?.takeIf { it.isNotBlank() }
            ?: meta?.optString("role")?.takeIf { it.isNotBlank() }
            ?: fallbackRole.name

        val parsedRole = runCatching {
            UserRole.valueOf(roleStr.uppercase())
        }.getOrDefault(fallbackRole)

        val isOwner = SupabaseConfig.isOwnerEmail(email)
        val effectiveRole = if (isOwner) UserRole.ADMIN else if (parsedRole == UserRole.ADMIN) UserRole.LISTENER else parsedRole

        return User(
            id = uid,
            email = email,
            fullName = metaName,
            username = username,
            avatarUrl = avatar,
            role = effectiveRole,
            authToken = authToken,
            isVerified = isOwner
        )
    }

    private fun parseSessionResponse(body: String, defaultProvider: String, fallbackRole: UserRole = UserRole.LISTENER): SupabaseAuthSession? {
        val obj = JSONObject(body)
        val accessToken = obj.optString("access_token")
        if (accessToken.isBlank()) return null
        val refreshToken = obj.optString("refresh_token")
        val expiresIn = obj.optLong("expires_in", 3600L).coerceAtLeast(60L)
        val expiresAt = System.currentTimeMillis() + expiresIn * 1000L
        val userObj = obj.optJSONObject("user") ?: return null
        val provider = userObj.optJSONObject("app_metadata")?.optString("provider")?.takeIf { it.isNotBlank() }
            ?: defaultProvider
        val user = extractUserFromJson(userObj, accessToken, fallbackRole)
        if (user.id.isBlank()) return null

        return SupabaseAuthSession(
            user = user,
            accessToken = accessToken,
            refreshToken = refreshToken,
            expiresInSeconds = expiresIn,
            expiresAtMillis = expiresAt,
            authProvider = provider
        )
    }

    suspend fun testConnection(
        overrideUrl: String? = null,
        overrideAnonKey: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        val targetUrl = if (overrideUrl != null) SupabaseConfig.sanitizeUrl(overrideUrl) else baseUrl()
        val targetKey = if (overrideAnonKey != null) SupabaseConfig.sanitizeKey(overrideAnonKey) else anonKey()

        if (targetUrl.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Enter a valid Supabase project URL (for example ${SupabaseConfig.DEFAULT_SUPABASE_URL}).")
            )
        }
        if (!SupabaseConfig.isValidSupabaseApiKey(targetKey)) {
            return@withContext Result.failure(
                IllegalStateException("Enter your genuine Supabase Anon (eyJ...) or Publishable (sb_publishable_...) key from Project Settings -> API Keys.")
            )
        }
        try {
            val base = targetUrl.trimEnd('/')
            val url = "$base/auth/v1/settings"
            val reqBuilder = Request.Builder()
                .url(url)
                .addHeader("apikey", targetKey)
                .get()
            if (SupabaseConfig.isValidSupabaseJwt(targetKey)) {
                reqBuilder.addHeader("Authorization", "Bearer $targetKey")
            }

            client.newCall(reqBuilder.build()).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    val settings = runCatching { JSONObject(body) }.getOrNull()
                    val ext = settings?.optJSONObject("external")
                    val googleEnabled = ext?.optBoolean("google", false) == true
                    val emailEnabled = ext?.optBoolean("email", true) != false
                    val disableSignup = settings?.optBoolean("disable_signup", false) == true
                    val host = targetUrl.substringAfter("https://").substringBefore(".supabase")

                    // Probe public songs table to verify schema SQL has been applied
                    val schemaStatus = runCatching {
                        val dbReq = Request.Builder()
                            .url("$base/rest/v1/songs?select=id&limit=1")
                            .addHeader("apikey", targetKey)
                            .apply {
                                if (SupabaseConfig.isValidSupabaseJwt(targetKey)) {
                                    addHeader("Authorization", "Bearer $targetKey")
                                }
                            }
                            .get()
                            .build()
                        client.newCall(dbReq).execute().use { dbResp ->
                            when {
                                dbResp.isSuccessful -> "DB=READY"
                                dbResp.code == 404 || dbResp.body?.string()?.contains("Could not find the table", ignoreCase = true) == true ->
                                    "DB=Run MASTER_BACKEND_SETUP.sql"
                                else -> "DB=HTTP ${dbResp.code}"
                            }
                        }
                    }.getOrDefault("DB=Checked")

                    Result.success(
                        "Success: Connected to $host ($schemaStatus, Email Auth=${if (emailEnabled) "ON" else "OFF"}, Google OAuth=${if (googleEnabled) "ON" else "OFF"}, Signups=${if (disableSignup) "DISABLED" else "OPEN"})"
                    )
                } else {
                    Result.failure(Exception(parseSupabaseError(body, response.code, "Supabase HTTP error")))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Step 1 of Email OTP Registration: Calls Supabase Auth /auth/v1/signup so Supabase
     * generates a dynamic OTP and dispatches the branded verification email via SMTP.
     */
    suspend fun signUpWithEmailOtp(
        email: String,
        password: String,
        fullName: String,
        role: UserRole
    ): Result<SupabaseSignUpResult> = withContext(Dispatchers.IO) {
        val cfg = requireConfigured()
        if (cfg.isFailure) return@withContext Result.failure(cfg.exceptionOrNull()!!)

        val cleanEmail = email.lowercase().trim()
        val cleanName = fullName.trim()
        val cleanUsername = cleanEmail.substringBefore("@")
            .replace(Regex("[^a-zA-Z0-9._-]"), "")
            .ifBlank { "zestuser" }
        val requestedRole = if (role == UserRole.ARTIST) "artist" else "listener"
        try {
            val url = "${baseUrl()}/auth/v1/signup"
            val json = JSONObject().apply {
                put("email", cleanEmail)
                put("password", password)
                put("data", JSONObject().apply {
                    put("full_name", cleanName)
                    put("username", cleanUsername)
                    put("role", requestedRole)
                })
            }
            val request = Request.Builder()
                .url(url)
                .addHeader("apikey", anonKey())
                .addHeader("Content-Type", "application/json")
                .post(json.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val rawErr = parseSupabaseError(body, resp.code, "Registration or OTP email dispatch failed")
                    val friendlyErr = when {
                        rawErr.contains("Database error saving new user", ignoreCase = true) ->
                            "Database trigger error creating account. Run supabase/schema/MASTER_BACKEND_SETUP.sql in Supabase SQL Editor and retry."
                        rawErr.contains("already registered", ignoreCase = true) ||
                            rawErr.contains("user_already_exists", ignoreCase = true) ->
                            "An account with '$cleanEmail' already exists. Sign in instead or verify your email."
                        else -> rawErr
                    }
                    return@withContext Result.failure(Exception(friendlyErr))
                }

                val obj = JSONObject(body)
                val immediate = parseSessionResponse(body, "email", role)
                val userObj = obj.optJSONObject("user") ?: obj
                val uid = userObj.optString("id")

                // Supabase obfuscates duplicate accounts when email confirmation is enabled by returning empty identities[]
                val identities = userObj.optJSONArray("identities")
                if (immediate == null && (identities == null || identities.length() == 0)) {
                    return@withContext Result.failure(
                        Exception("An account with '$cleanEmail' is already registered. Please sign in or request a confirmation resend.")
                    )
                }

                val sentAt = userObj.optString("confirmation_sent_at")
                    .ifBlank { obj.optString("confirmation_sent_at") }
                if (immediate == null && sentAt.isBlank()) {
                    return@withContext Result.failure(
                        Exception("Supabase did not confirm OTP email dispatch. Check SMTP and 'Confirm email' settings in Supabase Auth.")
                    )
                }

                if (immediate != null) {
                    ensureProfileSynced(immediate, role)
                }

                Result.success(
                    SupabaseSignUpResult(
                        userId = uid,
                        email = cleanEmail,
                        confirmationSent = immediate != null || sentAt.isNotBlank(),
                        immediateSession = immediate
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Step 2 of Email OTP Registration: Verifies the genuine 6-digit OTP generated by Supabase
     * via POST /auth/v1/verify and establishes an authenticated Supabase session.
     */
    suspend fun verifyEmailOtp(
        email: String,
        otpToken: String,
        type: String = "signup",
        preferredRole: UserRole = UserRole.LISTENER
    ): Result<SupabaseAuthSession> = withContext(Dispatchers.IO) {
        val cfg = requireConfigured()
        if (cfg.isFailure) return@withContext Result.failure(cfg.exceptionOrNull()!!)

        val cleanEmail = email.lowercase().trim()
        val cleanToken = otpToken.trim()
        if (cleanToken.length < 6) {
            return@withContext Result.failure(IllegalArgumentException("Please enter the complete verification code from your email."))
        }

        try {
            val url = "${baseUrl()}/auth/v1/verify"
            val json = JSONObject().apply {
                put("email", cleanEmail)
                put("token", cleanToken)
                put("type", type)
            }
            val request = Request.Builder()
                .url(url)
                .addHeader("apikey", anonKey())
                .addHeader("Content-Type", "application/json")
                .post(json.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        Exception(parseSupabaseError(body, resp.code, "OTP verification failed"))
                    )
                }
                val session = parseSessionResponse(body, "email", preferredRole)
                    ?: return@withContext Result.failure(Exception("Verification succeeded but no active session token was returned."))
                val synced = ensureProfileSynced(session, preferredRole)
                Result.success(synced)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Requests Supabase Auth to generate and send a fresh OTP email via SMTP.
     */
    suspend fun resendSignupOtp(email: String): Result<Unit> = withContext(Dispatchers.IO) {
        val cfg = requireConfigured()
        if (cfg.isFailure) return@withContext Result.failure(cfg.exceptionOrNull()!!)

        val cleanEmail = email.lowercase().trim()
        try {
            val url = "${baseUrl()}/auth/v1/resend"
            val json = JSONObject().apply {
                put("type", "signup")
                put("email", cleanEmail)
            }
            val request = Request.Builder()
                .url(url)
                .addHeader("apikey", anonKey())
                .addHeader("Content-Type", "application/json")
                .post(json.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    Result.success(Unit)
                } else {
                    Result.failure(Exception(parseSupabaseError(body, resp.code, "Failed to resend OTP email")))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Password sign-in against Supabase GoTrue (/auth/v1/token?grant_type=password).
     * Surfaces SupabaseEmailNotConfirmedException when email verification is incomplete.
     */
    suspend fun signInWithPasswordSession(email: String, pass: String): Result<SupabaseAuthSession> = withContext(Dispatchers.IO) {
        val cfg = requireConfigured()
        if (cfg.isFailure) return@withContext Result.failure(cfg.exceptionOrNull()!!)

        val cleanEmail = email.lowercase().trim()
        try {
            val url = "${baseUrl()}/auth/v1/token?grant_type=password"
            val json = JSONObject().apply {
                put("email", cleanEmail)
                put("password", pass)
            }
            val request = Request.Builder()
                .url(url)
                .addHeader("apikey", anonKey())
                .addHeader("Content-Type", "application/json")
                .post(json.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    if (isEmailNotConfirmedError(body)) {
                        return@withContext Result.failure(SupabaseEmailNotConfirmedException(cleanEmail))
                    }
                    val obj = runCatching { JSONObject(body) }.getOrNull()
                    val errCode = obj?.optString("error_code").orEmpty()
                    val rawMsg = listOfNotNull(
                        obj?.optString("msg"),
                        obj?.optString("error_description"),
                        obj?.optString("message")
                    ).joinToString(" ")
                    val mappedError = when {
                        errCode.equals("invalid_credentials", ignoreCase = true) ||
                            rawMsg.contains("invalid login credentials", ignoreCase = true) ||
                            rawMsg.contains("invalid email or password", ignoreCase = true) ->
                            "Incorrect email or password."
                        errCode.equals("user_not_found", ignoreCase = true) ->
                            "No account found with that email address."
                        else -> parseSupabaseError(body, resp.code, "Incorrect email or password.")
                    }
                    return@withContext Result.failure(Exception(mappedError))
                }
                val session = parseSessionResponse(body, "email")
                    ?: return@withContext Result.failure(Exception("Sign in response did not contain a valid session."))
                val synced = ensureProfileSynced(session, session.user.role)
                Result.success(synced)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Google Sign-In via native Android Credential Manager ID Token -> Supabase Auth.
     * POST /auth/v1/token?grant_type=id_token
     */
    suspend fun signInWithGoogleIdToken(
        idToken: String,
        rawNonce: String? = null,
        preferredRole: UserRole = UserRole.LISTENER
    ): Result<SupabaseAuthSession> = withContext(Dispatchers.IO) {
        val cfg = requireConfigured()
        if (cfg.isFailure) return@withContext Result.failure(cfg.exceptionOrNull()!!)
        if (idToken.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Missing Google ID token."))
        }

        try {
            val url = "${baseUrl()}/auth/v1/token?grant_type=id_token"
            val json = JSONObject().apply {
                put("provider", "google")
                put("id_token", idToken)
                if (!rawNonce.isNullOrBlank()) {
                    put("nonce", rawNonce)
                }
            }
            val request = Request.Builder()
                .url(url)
                .addHeader("apikey", anonKey())
                .addHeader("Content-Type", "application/json")
                .post(json.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        Exception(parseSupabaseError(body, resp.code, "Google authentication with Supabase failed"))
                    )
                }
                val session = parseSessionResponse(body, "google", preferredRole)
                    ?: return@withContext Result.failure(Exception("Supabase did not return an active session for this Google account."))
                val synced = ensureProfileSynced(session, preferredRole)
                Result.success(synced)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Builds the official Supabase Google OAuth2 PKCE authorization URL for Android redirect fallback.
     */
    fun buildGoogleOAuthAuthorizeUrl(
        codeChallenge: String,
        redirectUri: String = SupabaseConfig.OAUTH_REDIRECT_URI
    ): String {
        val encodedRedirect = URLEncoder.encode(redirectUri, "UTF-8")
        val encodedChallenge = URLEncoder.encode(codeChallenge, "UTF-8")
        return "${baseUrl()}/auth/v1/authorize?provider=google&redirect_to=$encodedRedirect&code_challenge=$encodedChallenge&code_challenge_method=s256"
    }

    /**
     * Exchanges the OAuth2 PKCE authorization code returned to zestmedia://auth/callback?code=...
     * for a real Supabase Auth session.
     */
    suspend fun exchangeOAuthPkceCode(
        authCode: String,
        codeVerifier: String,
        preferredRole: UserRole = UserRole.LISTENER
    ): Result<SupabaseAuthSession> = withContext(Dispatchers.IO) {
        val cfg = requireConfigured()
        if (cfg.isFailure) return@withContext Result.failure(cfg.exceptionOrNull()!!)

        try {
            val url = "${baseUrl()}/auth/v1/token?grant_type=pkce"
            val json = JSONObject().apply {
                put("auth_code", authCode)
                put("code_verifier", codeVerifier)
            }
            val request = Request.Builder()
                .url(url)
                .addHeader("apikey", anonKey())
                .addHeader("Content-Type", "application/json")
                .post(json.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        Exception(parseSupabaseError(body, resp.code, "Google OAuth callback exchange failed"))
                    )
                }
                val session = parseSessionResponse(body, "google", preferredRole)
                    ?: return@withContext Result.failure(Exception("OAuth exchange returned an empty session."))
                val synced = ensureProfileSynced(session, preferredRole)
                Result.success(synced)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Hydrates a session when Supabase returns tokens directly on a verified OAuth callback fragment.
     */
    suspend fun hydrateSessionFromTokens(
        accessToken: String,
        refreshToken: String,
        expiresInSeconds: Long
    ): Result<SupabaseAuthSession> = withContext(Dispatchers.IO) {
        val userRes = fetchAuthenticatedUser(accessToken)
        if (userRes.isFailure) return@withContext Result.failure(userRes.exceptionOrNull()!!)
        val user = userRes.getOrThrow()
        val session = SupabaseAuthSession(
            user = user,
            accessToken = accessToken,
            refreshToken = refreshToken,
            expiresInSeconds = expiresInSeconds,
            expiresAtMillis = System.currentTimeMillis() + expiresInSeconds.coerceAtLeast(60L) * 1000L,
            authProvider = "google"
        )
        val synced = ensureProfileSynced(session, user.role)
        Result.success(synced)
    }

    /**
     * Validates an active access token against Supabase backend /auth/v1/user.
     */
    suspend fun fetchAuthenticatedUser(accessToken: String): Result<User> = withContext(Dispatchers.IO) {
        val cfg = requireConfigured()
        if (cfg.isFailure) return@withContext Result.failure(cfg.exceptionOrNull()!!)

        try {
            val url = "${baseUrl()}/auth/v1/user"
            val request = Request.Builder()
                .url(url)
                .addHeader("apikey", anonKey())
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()

            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val msg = parseSupabaseError(body, resp.code, "Session expired")
                    if (resp.code == 401 || resp.code == 403) {
                        return@withContext Result.failure(SupabaseUnauthorizedException(msg))
                    }
                    return@withContext Result.failure(Exception(msg))
                }
                val userObj = JSONObject(body)
                Result.success(extractUserFromJson(userObj, accessToken))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Refreshes an expired or near-expiry Supabase access token using its refresh_token.
     */
    suspend fun refreshSession(refreshToken: String): Result<SupabaseAuthSession> = withContext(Dispatchers.IO) {
        val cfg = requireConfigured()
        if (cfg.isFailure) return@withContext Result.failure(cfg.exceptionOrNull()!!)
        if (refreshToken.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Missing refresh token."))
        }

        try {
            val url = "${baseUrl()}/auth/v1/token?grant_type=refresh_token"
            val json = JSONObject().apply {
                put("refresh_token", refreshToken)
            }
            val request = Request.Builder()
                .url(url)
                .addHeader("apikey", anonKey())
                .addHeader("Content-Type", "application/json")
                .post(json.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val msg = parseSupabaseError(body, resp.code, "Session refresh failed")
                    val lower = body.lowercase()
                    if (resp.code == 400 || resp.code == 401 || resp.code == 403 ||
                        lower.contains("invalid_grant") || lower.contains("invalid refresh token")
                    ) {
                        return@withContext Result.failure(SupabaseUnauthorizedException(msg))
                    }
                    return@withContext Result.failure(Exception(msg))
                }
                val session = parseSessionResponse(body, "email")
                    ?: return@withContext Result.failure(Exception("Refresh response missing access_token."))
                val synced = ensureProfileSynced(session, session.user.role)
                Result.success(synced)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Signs out on Supabase Auth server to revoke active refresh session.
     */
    suspend fun signOut(accessToken: String?): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfiguredProvider() || accessToken.isNullOrBlank()) return@withContext Result.success(Unit)
        try {
            val url = "${baseUrl()}/auth/v1/logout"
            val request = Request.Builder()
                .url(url)
                .addHeader("apikey", anonKey())
                .addHeader("Authorization", "Bearer $accessToken")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().use { resp ->
                if (resp.isSuccessful || resp.code == 401 || resp.code == 403) {
                    Result.success(Unit)
                } else {
                    Result.failure(Exception("Logout failed (HTTP ${resp.code})"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Updates the authenticated user's password via Supabase Auth PUT /auth/v1/user.
     */
    suspend fun updatePassword(accessToken: String, newPassword: String): Result<Unit> = withContext(Dispatchers.IO) {
        val cfg = requireConfigured()
        if (cfg.isFailure) return@withContext Result.failure(cfg.exceptionOrNull()!!)
        if (accessToken.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Active Supabase session required to update password."))
        }
        try {
            val url = "${baseUrl()}/auth/v1/user"
            val json = JSONObject().apply {
                put("password", newPassword)
            }
            val request = Request.Builder()
                .url(url)
                .addHeader("apikey", anonKey())
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .put(json.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    Result.success(Unit)
                } else {
                    Result.failure(Exception(parseSupabaseError(body, resp.code, "Password update failed")))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Ensures a single canonical row exists in public.profiles & public.account_settings for the
     * authenticated Supabase user ID without overwriting existing profile edits or admin roles.
     */
    suspend fun ensureProfileSynced(
        session: SupabaseAuthSession,
        preferredRole: UserRole = UserRole.LISTENER
    ): SupabaseAuthSession = withContext(Dispatchers.IO) {
        if (!isConfiguredProvider()) return@withContext session
        val authUser = session.user
        val token = session.accessToken
        if (authUser.id.isBlank() || token.isBlank()) return@withContext session

        try {
            // 1. Check if profile already exists for this Supabase UUID
            val getReq = Request.Builder()
                .url("${baseUrl()}/rest/v1/profiles?id=eq.${authUser.id}&select=*")
                .addHeader("apikey", anonKey())
                .addHeader("Authorization", "Bearer $token")
                .get()
                .build()

            var existingProfile: JSONObject? = null
            client.newCall(getReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val arr = runCatching { JSONArray(resp.body?.string().orEmpty()) }.getOrNull()
                    if (arr != null && arr.length() > 0) {
                        existingProfile = arr.optJSONObject(0)
                    }
                }
            }

            if (existingProfile != null) {
                val p = existingProfile!!
                val dbRole = runCatching { UserRole.valueOf(p.optString("role").uppercase()) }
                    .getOrDefault(authUser.role)
                val isOwner = SupabaseConfig.isOwnerEmail(authUser.email)
                val mergedUser = authUser.copy(
                    fullName = p.optString("full_name").ifBlank { authUser.fullName },
                    username = p.optString("username").ifBlank { authUser.username },
                    avatarUrl = p.optString("avatar_url").ifBlank { authUser.avatarUrl ?: "" }.ifBlank { null },
                    coverUrl = p.optString("cover_url").ifBlank { authUser.coverUrl ?: "" }.ifBlank { null },
                    bio = p.optString("bio").ifBlank { authUser.bio },
                    role = if (isOwner) UserRole.ADMIN else dbRole,
                    isVerified = isOwner || p.optBoolean("is_verified", authUser.isVerified)
                )
                if (mergedUser.role == UserRole.ARTIST) {
                    ensureArtistRowSynced(mergedUser, token)
                }
                return@withContext session.copy(user = mergedUser)
            }

            // 2. Create canonical profile row linked to auth.users(id)
            val isOwner = SupabaseConfig.isOwnerEmail(authUser.email)
            val assignedRole = if (isOwner) "admin" else if (preferredRole == UserRole.ARTIST || authUser.role == UserRole.ARTIST) "artist" else "listener"
            val profileJson = JSONObject().apply {
                put("id", authUser.id)
                put("email", authUser.email)
                put("full_name", authUser.fullName.ifBlank { authUser.email.substringBefore("@") })
                put("username", authUser.username.ifBlank { authUser.email.substringBefore("@") })
                put("role", assignedRole)
                if (!authUser.avatarUrl.isNullOrBlank()) put("avatar_url", authUser.avatarUrl)
                put("bio", authUser.bio)
                put("is_verified", isOwner || authUser.isVerified)
            }
            val insertProfileReq = Request.Builder()
                .url("${baseUrl()}/rest/v1/profiles")
                .addHeader("apikey", anonKey())
                .addHeader("Authorization", "Bearer $token")
                .addHeader("Prefer", "resolution=merge-duplicates,return=representation")
                .addHeader("Content-Type", "application/json")
                .post(profileJson.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(insertProfileReq).execute().close()

            // 3. Ensure default account_settings row exists
            val settingsJson = JSONObject().apply { put("user_id", authUser.id) }
            val settingsReq = Request.Builder()
                .url("${baseUrl()}/rest/v1/account_settings")
                .addHeader("apikey", anonKey())
                .addHeader("Authorization", "Bearer $token")
                .addHeader("Prefer", "resolution=ignore-duplicates")
                .addHeader("Content-Type", "application/json")
                .post(settingsJson.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(settingsReq).execute().close()

            val effectiveUser = authUser.copy(
                role = if (isOwner) UserRole.ADMIN else if (assignedRole == "artist") UserRole.ARTIST else UserRole.LISTENER
            )
            if (assignedRole == "artist") {
                ensureArtistRowSynced(effectiveUser, token)
            }

            session.copy(user = effectiveUser)
        } catch (_: Exception) {
            session
        }
    }

    private fun ensureArtistRowSynced(user: User, token: String) {
        try {
            val checkReq = Request.Builder()
                .url("${baseUrl()}/rest/v1/artists?or=(id.eq.${user.id},profile_id.eq.${user.id})&select=id")
                .addHeader("apikey", anonKey())
                .addHeader("Authorization", "Bearer $token")
                .get()
                .build()
            var exists = false
            client.newCall(checkReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val arr = runCatching { JSONArray(resp.body?.string().orEmpty()) }.getOrNull()
                    exists = arr != null && arr.length() > 0
                }
            }
            if (!exists) {
                val artistJson = JSONObject().apply {
                    put("id", user.id)
                    put("profile_id", user.id)
                    put("artist_name", user.fullName.ifBlank { user.email.substringBefore("@") })
                    put("bio", user.bio)
                    if (!user.avatarUrl.isNullOrBlank()) put("avatar_url", user.avatarUrl)
                    put("verified", false)
                    put("followers_count", 0)
                    put("monthly_listeners", 0)
                    put("primary_genre", "Afro-Pop")
                    put("top_city", "Blantyre")
                }
                val insertArtistReq = Request.Builder()
                    .url("${baseUrl()}/rest/v1/artists?on_conflict=id")
                    .addHeader("apikey", anonKey())
                    .addHeader("Authorization", "Bearer $token")
                    .addHeader("Prefer", "resolution=merge-duplicates")
                    .addHeader("Content-Type", "application/json")
                    .post(artistJson.toString().toRequestBody(jsonMediaType))
                    .build()
                client.newCall(insertArtistReq).execute().close()
            }
        } catch (_: Exception) {
        }
    }

    /**
     * Permanently deletes the signed-in user (or a target user when called by Master Admin)
     * through the authenticated Supabase Edge Function `account-delete`.
     */
    suspend fun deleteAccount(accessToken: String, targetUserId: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        val cfg = requireConfigured()
        if (cfg.isFailure) return@withContext Result.failure(cfg.exceptionOrNull()!!)
        val jwt = accessToken.trim()
        if (jwt.isBlank() || jwt.startsWith("local_")) {
            return@withContext Result.failure(IllegalStateException("Valid Supabase authentication session required to delete an account."))
        }
        try {
            val json = JSONObject().apply {
                if (!targetUserId.isNullOrBlank()) put("target_user_id", targetUserId)
            }
            val request = Request.Builder()
                .url("${baseUrl()}/functions/v1/account-delete")
                .addHeader("apikey", anonKey())
                .addHeader("Authorization", "Bearer $jwt")
                .addHeader("Content-Type", "application/json")
                .post(json.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    Result.success(Unit)
                } else {
                    Result.failure(Exception(parseSupabaseError(body, resp.code, "Account deletion failed")))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Legacy compatibility wrapper for password login returning Result<User>.
     */
    suspend fun signIn(email: String, pass: String): Result<User> {
        return signInWithPasswordSession(email, pass).map { it.user }
    }

    /**
     * Legacy compatibility wrapper for signup returning Result<User>.
     */
    suspend fun signUp(email: String, pass: String, fullName: String, role: UserRole): Result<User> {
        val res = signUpWithEmailOtp(email, pass, fullName, role)
        if (res.isFailure) return Result.failure(res.exceptionOrNull()!!)
        val signUpRes = res.getOrThrow()
        val user = signUpRes.immediateSession?.user ?: User(
            id = signUpRes.userId,
            email = signUpRes.email,
            fullName = fullName,
            role = if (SupabaseConfig.isOwnerEmail(signUpRes.email)) UserRole.ADMIN else role,
            isVerified = false
        )
        return Result.success(user)
    }

    internal fun userBearer(authToken: String?): String {
        val sessionToken = authToken?.takeIf {
            it.isNotBlank() && !it.startsWith("local_") && !it.startsWith("google_oauth_token_")
        }
        if (sessionToken != null) return sessionToken
        val key = anonKey()
        return if (SupabaseConfig.isValidSupabaseJwt(key)) key else ""
    }

    internal fun Request.Builder.withSupabaseHeaders(authToken: String? = null): Request.Builder {
        addHeader("apikey", anonKey())
        val bearer = userBearer(authToken)
        if (bearer.isNotBlank()) {
            addHeader("Authorization", "Bearer $bearer")
        }
        return this
    }

    suspend fun syncFollow(artistId: String, userId: String, isFollowing: Boolean, authToken: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfiguredProvider()) return@withContext Result.success(Unit)
        try {
            if (isFollowing) {
                val deterministicId = java.util.UUID.nameUUIDFromBytes("follow_${artistId}_$userId".toByteArray()).toString()
                val url = "${baseUrl()}/rest/v1/artist_follows?on_conflict=user_id,artist_id"
                val json = JSONObject().apply {
                    put("id", deterministicId)
                    put("artist_id", artistId)
                    put("user_id", userId)
                }
                val request = Request.Builder()
                    .url(url)
                    .withSupabaseHeaders(authToken)
                    .addHeader("Prefer", "resolution=merge-duplicates")
                    .addHeader("Content-Type", "application/json")
                    .post(json.toString().toRequestBody(jsonMediaType))
                    .build()
                client.newCall(request).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(Exception(parseSupabaseError(body, resp.code, "Follow sync failed")))
                    }
                }
            } else {
                val url = "${baseUrl()}/rest/v1/artist_follows?artist_id=eq.$artistId&user_id=eq.$userId"
                val request = Request.Builder()
                    .url(url)
                    .withSupabaseHeaders(authToken)
                    .delete()
                    .build()
                client.newCall(request).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(Exception(parseSupabaseError(body, resp.code, "Unfollow sync failed")))
                    }
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncSongLike(songId: String, userId: String, isLiked: Boolean, authToken: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfiguredProvider()) return@withContext Result.success(Unit)
        try {
            if (isLiked) {
                val url = "${baseUrl()}/rest/v1/liked_songs"
                val json = JSONObject().apply {
                    put("song_id", songId)
                    put("user_id", userId)
                }
                val request = Request.Builder()
                    .url(url)
                    .withSupabaseHeaders(authToken)
                    .addHeader("Prefer", "resolution=merge-duplicates")
                    .addHeader("Content-Type", "application/json")
                    .post(json.toString().toRequestBody(jsonMediaType))
                    .build()
                client.newCall(request).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(Exception(parseSupabaseError(body, resp.code, "Song like sync failed")))
                    }
                }
            } else {
                val url = "${baseUrl()}/rest/v1/liked_songs?song_id=eq.$songId&user_id=eq.$userId"
                val request = Request.Builder()
                    .url(url)
                    .withSupabaseHeaders(authToken)
                    .delete()
                    .build()
                client.newCall(request).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(Exception(parseSupabaseError(body, resp.code, "Song unlike sync failed")))
                    }
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncComment(id: String, songId: String, userId: String, userName: String, text: String, authToken: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfiguredProvider()) return@withContext Result.success(Unit)
        try {
            val url = "${baseUrl()}/rest/v1/song_comments"
            val json = JSONObject().apply {
                put("id", id)
                put("song_id", songId)
                put("user_id", userId)
                put("user_name", userName)
                put("text", text)
            }
            val request = Request.Builder()
                .url(url)
                .withSupabaseHeaders(authToken)
                .addHeader("Prefer", "resolution=merge-duplicates")
                .addHeader("Content-Type", "application/json")
                .post(json.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(Exception(parseSupabaseError(body, resp.code, "Comment sync failed")))
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncPlaylist(id: String, userId: String, title: String, description: String, authToken: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfiguredProvider()) return@withContext Result.success(Unit)
        try {
            val url = "${baseUrl()}/rest/v1/user_playlists"
            val json = JSONObject().apply {
                put("id", id)
                put("user_id", userId)
                put("title", title)
                put("description", description)
            }
            val request = Request.Builder()
                .url(url)
                .withSupabaseHeaders(authToken)
                .addHeader("Prefer", "resolution=merge-duplicates")
                .addHeader("Content-Type", "application/json")
                .post(json.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(Exception(parseSupabaseError(body, resp.code, "Playlist sync failed")))
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
