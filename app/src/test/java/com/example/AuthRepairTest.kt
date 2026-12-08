package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.session.SessionManager
import com.example.data.supabase.OAuthPkceHelper
import com.example.data.supabase.SupabaseAuthSession
import com.example.data.supabase.SupabaseClient
import com.example.data.supabase.SupabaseConfig
import com.example.data.supabase.SupabaseEmailNotConfirmedException
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthRepairTest {

    private fun fakeClientWithHandler(
        handler: (method: String, pathAndQuery: String, requestBody: String) -> Pair<Int, String>
    ): SupabaseClient {
        val interceptor = Interceptor { chain ->
            val req = chain.request()
            val pathAndQuery = buildString {
                append(req.url.encodedPath)
                req.url.encodedQuery?.let { append("?").append(it) }
            }
            val buffer = Buffer()
            req.body?.writeTo(buffer)
            val bodyStr = buffer.readUtf8()
            val (code, respBody) = handler(req.method, pathAndQuery, bodyStr)
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message(if (code in 200..299) "OK" else "Error")
                .body(respBody.toResponseBody("application/json; charset=utf-8".toMediaType()))
                .build()
        }
        val okHttp = OkHttpClient.Builder().addInterceptor(interceptor).build()
        return SupabaseClient(
            client = okHttp,
            urlProvider = { "https://wzqunphckmivzqucgbvh.supabase.co" },
            keyProvider = { "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJvbGUiOiJhbm9uIn0.validSignaturePayload123456" },
            isConfiguredProvider = { true }
        )
    }

    @Test
    fun testSupabaseConfigRejectsDummyAndPlaceholderCredentials() {
        assertFalse(SupabaseConfig.isValidSupabaseJwt(""))
        assertFalse(SupabaseConfig.isValidSupabaseJwt("SUPABASE_ANON_KEY_DEFAULT_VALUE"))
        assertFalse(
            SupabaseConfig.isValidSupabaseJwt(
                "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJyb2xlIjoiYW5vbiJ9.dummy_token_placeholder"
            )
        )
        assertTrue(
            SupabaseConfig.isValidSupabaseJwt(
                "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJvbGUiOiJhbm9uIn0.realSignatureHashSegment12345"
            )
        )

        assertEquals("", SupabaseConfig.sanitizeGoogleClientId("GOOGLE_WEB_CLIENT_ID_DEFAULT_VALUE"))
        assertEquals("", SupabaseConfig.sanitizeGoogleClientId("213211128176-aistudio.apps.googleusercontent.com"))
        assertEquals(
            "9876543210-abc123def456.apps.googleusercontent.com",
            SupabaseConfig.sanitizeGoogleClientId("9876543210-abc123def456.apps.googleusercontent.com")
        )
    }

    @Test
    fun testEmailOtpSignupVerifyResendAndUnconfirmedLogin() = runTest {
        var sawSignup = false
        var sawVerify = false
        var sawResend = false

        val client = fakeClientWithHandler { method, path, body ->
            when {
                method == "POST" && path == "/auth/v1/signup" -> {
                    sawSignup = true
                    val req = JSONObject(body)
                    assertEquals("listener@zestmedia.mw", req.getString("email"))
                    200 to """
                        {
                          "id": "11111111-2222-3333-4444-555555555555",
                          "email": "listener@zestmedia.mw",
                          "confirmation_sent_at": "2026-11-13T18:50:00Z",
                          "identities": [{"id": "id_1", "provider": "email"}],
                          "user_metadata": {"full_name": "Chisomo Fan", "role": "listener"}
                        }
                    """.trimIndent()
                }
                method == "POST" && path == "/auth/v1/verify" -> {
                    sawVerify = true
                    val req = JSONObject(body)
                    if (req.getString("token") == "654321") {
                        200 to """
                            {
                              "access_token": "jwt.access.token123",
                              "refresh_token": "refresh_token_abc",
                              "expires_in": 3600,
                              "user": {
                                "id": "11111111-2222-3333-4444-555555555555",
                                "email": "listener@zestmedia.mw",
                                "email_confirmed_at": "2026-11-13T18:51:00Z",
                                "user_metadata": {"full_name": "Chisomo Fan", "role": "listener"},
                                "app_metadata": {"provider": "email"}
                              }
                            }
                        """.trimIndent()
                    } else {
                        403 to """{"code":403,"error_code":"otp_expired","msg":"Token has expired or is invalid"}"""
                    }
                }
                method == "POST" && path == "/auth/v1/resend" -> {
                    sawResend = true
                    200 to """{}"""
                }
                method == "POST" && path == "/auth/v1/token?grant_type=password" -> {
                    400 to """{"code":400,"error_code":"email_not_confirmed","msg":"Email not confirmed"}"""
                }
                method == "GET" && path.startsWith("/rest/v1/profiles") -> 200 to "[]"
                method == "POST" && path == "/rest/v1/profiles" -> 201 to "[]"
                method == "POST" && path == "/rest/v1/account_settings" -> 201 to "[]"
                else -> 404 to "{}"
            }
        }

        // 1. Signup dispatches confirmation
        val signupRes = client.signUpWithEmailOtp("listener@zestmedia.mw", "SecurePass123", "Chisomo Fan", UserRole.LISTENER)
        assertTrue(signupRes.isSuccess)
        assertTrue(sawSignup)
        assertTrue(signupRes.getOrThrow().confirmationSent)
        assertNull(signupRes.getOrThrow().immediateSession)

        // 2. Unconfirmed password login blocks bypass with typed exception
        val unconfirmedLogin = client.signInWithPasswordSession("listener@zestmedia.mw", "SecurePass123")
        assertTrue(unconfirmedLogin.isFailure)
        assertTrue(unconfirmedLogin.exceptionOrNull() is SupabaseEmailNotConfirmedException)

        // 3. Invalid OTP is strictly rejected
        val badOtp = client.verifyEmailOtp("listener@zestmedia.mw", "000000")
        assertTrue(badOtp.isFailure)
        assertTrue(badOtp.exceptionOrNull()?.message?.contains("expired or is invalid") == true)

        // 4. Resend OTP hits /auth/v1/resend
        val resendRes = client.resendSignupOtp("listener@zestmedia.mw")
        assertTrue(resendRes.isSuccess)
        assertTrue(sawResend)

        // 5. Genuine OTP verification returns session
        val goodOtp = client.verifyEmailOtp("listener@zestmedia.mw", "654321")
        assertTrue(goodOtp.isSuccess)
        assertTrue(sawVerify)
        val session = goodOtp.getOrThrow()
        assertEquals("11111111-2222-3333-4444-555555555555", session.user.id)
        assertEquals("jwt.access.token123", session.accessToken)
        assertEquals("refresh_token_abc", session.refreshToken)
    }

    @Test
    fun testDuplicateEmailSignupAndSmtpFailureNeverReportSuccess() = runTest {
        val dupClient = fakeClientWithHandler { _, _, _ ->
            200 to """{"id":"existing-id","email":"dup@zestmedia.mw","identities":[]}"""
        }
        val dupRes = dupClient.signUpWithEmailOtp("dup@zestmedia.mw", "Secret123", "Dup User", UserRole.LISTENER)
        assertTrue(dupRes.isFailure)

        val smtpErrorClient = fakeClientWithHandler { _, _, _ ->
            500 to """{"code":500,"msg":"Error sending confirmation email"}"""
        }
        val smtpRes = smtpErrorClient.signUpWithEmailOtp("new@zestmedia.mw", "Secret123", "New User", UserRole.LISTENER)
        assertTrue(smtpRes.isFailure)
        assertTrue(smtpRes.exceptionOrNull()?.message?.contains("Error sending confirmation email") == true)
    }

    @Test
    fun testGoogleIdTokenAndPkceOAuthExchangePreserveExistingProfile() = runTest {
        val client = fakeClientWithHandler { method, path, body ->
            when {
                method == "POST" && path == "/auth/v1/token?grant_type=id_token" -> {
                    val req = JSONObject(body)
                    assertEquals("google", req.getString("provider"))
                    assertEquals("google_id_token_xyz", req.getString("id_token"))
                    assertEquals("raw_nonce_123", req.getString("nonce"))
                    200 to """
                        {
                          "access_token": "supa_google_jwt",
                          "refresh_token": "supa_google_refresh",
                          "expires_in": 3600,
                          "user": {
                            "id": "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee",
                            "email": "artist.mw@gmail.com",
                            "email_confirmed_at": "2026-11-13T18:52:00Z",
                            "user_metadata": {
                              "full_name": "Zeze Official",
                              "avatar_url": "https://lh3.googleusercontent.com/a/photo"
                            },
                            "app_metadata": {"provider": "google"}
                          }
                        }
                    """.trimIndent()
                }
                method == "POST" && path == "/auth/v1/token?grant_type=pkce" -> {
                    val req = JSONObject(body)
                    assertEquals("pkce_code_999", req.getString("auth_code"))
                    assertFalse(req.getString("code_verifier").isBlank())
                    200 to """
                        {
                          "access_token": "supa_pkce_jwt",
                          "refresh_token": "supa_pkce_refresh",
                          "expires_in": 3600,
                          "user": {
                            "id": "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee",
                            "email": "artist.mw@gmail.com",
                            "email_confirmed_at": "2026-11-13T18:52:00Z",
                            "user_metadata": {"full_name": "Zeze Official"},
                            "app_metadata": {"provider": "google"}
                          }
                        }
                    """.trimIndent()
                }
                method == "GET" && path.startsWith("/rest/v1/profiles") -> {
                    200 to """
                        [
                          {
                            "id": "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee",
                            "email": "artist.mw@gmail.com",
                            "full_name": "Zeze Kingston",
                            "username": "zezekingston",
                            "role": "artist",
                            "bio": "Kusangalala hitmaker",
                            "avatar_url": "https://lh3.googleusercontent.com/a/photo",
                            "is_verified": true
                          }
                        ]
                    """.trimIndent()
                }
                else -> 404 to "{}"
            }
        }

        val idRes = client.signInWithGoogleIdToken("google_id_token_xyz", "raw_nonce_123", UserRole.LISTENER)
        assertTrue(idRes.isSuccess)
        val user = idRes.getOrThrow().user
        // Preserves canonical DB role (ARTIST), verified status, and custom full name instead of overwriting!
        assertEquals(UserRole.ARTIST, user.role)
        assertEquals("Zeze Kingston", user.fullName)
        assertEquals("zezekingston", user.username)
        assertTrue(user.isVerified)

        val verifier = OAuthPkceHelper.generateCodeVerifier()
        val challenge = OAuthPkceHelper.generateCodeChallenge(verifier)
        val authUrl = client.buildGoogleOAuthAuthorizeUrl(challenge)
        assertTrue(authUrl.contains("/auth/v1/authorize?provider=google"))
        assertTrue(authUrl.contains("code_challenge_method=s256"))
        assertTrue(authUrl.contains("zestmedia%3A%2F%2Fauth%2Fcallback"))

        val pkceRes = client.exchangeOAuthPkceCode("pkce_code_999", verifier)
        assertTrue(pkceRes.isSuccess)
        assertEquals("supa_pkce_jwt", pkceRes.getOrThrow().accessToken)
    }

    @Test
    fun testSessionManagerPersistenceRefreshExpiryAndClear() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sm = SessionManager(context)
        sm.clearSession()

        val user = User(
            id = "uuid-1234",
            email = "fan@zestmedia.mw",
            fullName = "Zest Fan",
            username = "zestfan",
            role = UserRole.LISTENER,
            authToken = "access_jwt_1",
            isVerified = true
        )
        val session = SupabaseAuthSession(
            user = user,
            accessToken = "access_jwt_1",
            refreshToken = "refresh_jwt_1",
            expiresInSeconds = 3600L,
            expiresAtMillis = System.currentTimeMillis() + 3_600_000L,
            authProvider = "google"
        )
        sm.saveAuthSession(session)

        val restored = sm.getUserSession()
        assertNotNull(restored)
        assertEquals("uuid-1234", restored?.id)
        assertEquals("access_jwt_1", restored?.authToken)
        assertEquals("refresh_jwt_1", sm.getRefreshToken())
        assertEquals("google", sm.getAuthProvider())
        assertFalse(sm.isSessionNearExpiry())

        sm.saveOAuthPkceState("verifier_xyz", UserRole.ARTIST)
        val consumed = sm.consumeOAuthPkceState()
        assertNotNull(consumed)
        assertEquals("verifier_xyz", consumed?.first)
        assertEquals(UserRole.ARTIST, consumed?.second)
        assertNull(sm.consumeOAuthPkceState())

        sm.clearSession()
        assertNull(sm.getUserSession())
        assertNull(sm.getRefreshToken())
    }

    @Test
    fun testBrandedHtmlOtpTemplatesContainDynamicSupabaseVariablesAndNoEmojis() {
        val candidates = listOf(
            File("supabase/templates/confirm_signup_otp.html"),
            File("../supabase/templates/confirm_signup_otp.html")
        )
        val templateFile = candidates.firstOrNull { it.exists() }
        assertNotNull("confirm_signup_otp.html must exist", templateFile)
        val html = templateFile!!.readText()

        assertTrue(html.contains("{{ .Token }}"))
        assertTrue(html.contains("{{ .Email }}"))
        assertTrue(html.contains("Welcome to Zest Media Malawi"))
        assertTrue(html.contains("Stream. Discover. Vibe."))
        assertTrue(html.contains("#1E78FF"))
        assertTrue(html.contains("#081022"))
        assertTrue(html.contains("zest-media-logo.png"))

        // Ensure zero emojis exist in the HTML template
        val hasEmoji = html.codePoints().anyMatch { cp ->
            (cp in 0x1F300..0x1FAFF) || (cp in 0x2600..0x27BF)
        }
        assertFalse("Email template must not contain emojis", hasEmoji)
    }

    @Test
    fun testPendingOtpMetaPreservesFullNameAndRole() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sm = SessionManager(context)
        val email = "NewArtist@ZestMedia.mw"

        sm.storePendingOtpMeta(email, "Temwa Mwale", UserRole.ARTIST, ttlSeconds = 600L)
        assertEquals("Temwa Mwale", sm.getPendingOtpFullName("newartist@zestmedia.mw"))
        val (role, remaining) = sm.getPendingOtpMeta("newartist@zestmedia.mw")
        assertEquals(UserRole.ARTIST, role)
        assertTrue(remaining in 590L..600L)

        sm.clearPendingOtpMeta(email)
        assertNull(sm.getPendingOtpFullName(email))
    }
}
