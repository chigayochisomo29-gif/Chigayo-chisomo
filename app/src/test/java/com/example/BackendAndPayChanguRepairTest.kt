package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.ArtistPrivacySettings
import com.example.data.model.ListenerSettings
import com.example.data.model.PayoutDestination
import com.example.data.paychangu.PayChanguClient
import com.example.data.session.SessionManager
import com.example.data.supabase.SupabaseClient
import com.example.data.supabase.SupabaseEmailNotConfirmedException
import com.example.viewmodel.ZestViewModel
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
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackendAndPayChanguRepairTest {

    private fun fakeOkHttp(
        handler: (method: String, pathAndQuery: String, headers: Map<String, String>, body: String) -> Pair<Int, String>
    ): OkHttpClient {
        val interceptor = Interceptor { chain ->
            val req = chain.request()
            val pathAndQuery = buildString {
                append(req.url.encodedPath)
                req.url.encodedQuery?.let { append("?").append(it) }
            }
            val headerMap = mutableMapOf<String, String>()
            req.headers.names().forEach { name ->
                headerMap[name.lowercase()] = req.header(name).orEmpty()
            }
            val buffer = Buffer()
            req.body?.writeTo(buffer)
            val bodyStr = buffer.readUtf8()
            val (code, respBody) = handler(req.method, pathAndQuery, headerMap, bodyStr)
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message(if (code in 200..299) "OK" else "Error")
                .body(respBody.toResponseBody("application/json; charset=utf-8".toMediaType()))
                .build()
        }
        return OkHttpClient.Builder().addInterceptor(interceptor).build()
    }

    @Test
    fun testInvalidCredentialsMessageAndAccountDeletionEdgeFunction() = runTest {
        var deleteCalled = false
        val okHttp = fakeOkHttp { method, path, headers, body ->
            when {
                method == "POST" && path == "/auth/v1/token?grant_type=password" -> {
                    val req = JSONObject(body)
                    if (req.optString("password") == "WrongPass") {
                        400 to """{"error":"invalid_grant","error_description":"Invalid login credentials"}"""
                    } else {
                        400 to """{"code":400,"error_code":"email_not_confirmed","msg":"Email not confirmed"}"""
                    }
                }
                method == "POST" && path == "/functions/v1/account-delete" -> {
                    deleteCalled = true
                    assertEquals("Bearer jwt_user_1", headers["authorization"])
                    200 to """{"success":true,"deleted_user_id":"user-1"}"""
                }
                else -> 404 to "{}"
            }
        }
        val client = SupabaseClient(
            client = okHttp,
            urlProvider = { "https://wzqunphckmivzqucgbvh.supabase.co" },
            keyProvider = { "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJvbGUiOiJhbm9uIn0.validSignaturePayload123456" },
            isConfiguredProvider = { true }
        )

        val wrongRes = client.signInWithPasswordSession("artist@zestmedia.mw", "WrongPass")
        assertTrue(wrongRes.isFailure)
        assertEquals("Incorrect email or password.", wrongRes.exceptionOrNull()?.message)

        val unconfirmedRes = client.signInWithPasswordSession("artist@zestmedia.mw", "CorrectPass")
        assertTrue(unconfirmedRes.isFailure)
        assertTrue(unconfirmedRes.exceptionOrNull() is SupabaseEmailNotConfirmedException)

        val delRes = client.deleteAccount("jwt_user_1", targetUserId = null)
        assertTrue(delRes.isSuccess)
        assertTrue(deleteCalled)
    }

    @Test
    fun testZeroSecretPayChanguCheckoutVerifyAndPayoutEdgeFunctions() = runTest {
        val seenRequests = mutableListOf<String>()
        val okHttp = fakeOkHttp { method, path, headers, body ->
            seenRequests.add("$method $path | $body")
            // Strictly enforce zero secret keys ever leave the Android client
            assertFalse("Secret key must never be sent in headers", headers.values.any { it.contains("sec-test-") || it.contains("sec-live-") })
            assertFalse("Secret key must never be sent in body", body.contains("sec-test-") || body.contains("sec-live-"))

            when {
                method == "POST" && path == "/functions/v1/paychangu-status" -> {
                    200 to """
                        {
                          "is_configured": true,
                          "connected": true,
                          "mode": "test",
                          "secret_key_configured": true,
                          "webhook_secret_configured": true,
                          "operators": [{"ref_id": "op_airtel", "name": "Airtel Money"}, {"ref_id": "op_tnm", "name": "TNM Mpamba"}],
                          "message": "Connected to PayChangu Test (Sandbox)"
                        }
                    """.trimIndent()
                }
                method == "POST" && path == "/functions/v1/paychangu-checkout" -> {
                    val req = JSONObject(body)
                    if (req.optString("type") == "direct_charge") {
                        assertEquals("VIP_PASS", req.optString("purpose"))
                        200 to """
                            {
                              "charge_id": "ZM-CHG-999",
                              "status": "pending",
                              "amount_mwk": 2500,
                              "message": "Approve the Airtel Money prompt on your phone."
                            }
                        """.trimIndent()
                    } else {
                        assertEquals("VERIFICATION_BADGE", req.optString("purpose"))
                        200 to """
                            {
                              "tx_ref": "ZM-PC-123",
                              "checkout_url": "https://checkout.paychangu.com/pay/123",
                              "status": "pending",
                              "amount_mwk": 3000,
                              "mode": "test",
                              "message": "Checkout created"
                            }
                        """.trimIndent()
                    }
                }
                method == "POST" && path == "/functions/v1/paychangu-verify" -> {
                    val req = JSONObject(body)
                    assertEquals("ZM-CHG-999", req.optString("reference_id"))
                    assertTrue(req.optBoolean("is_direct_charge"))
                    200 to """
                        {
                          "reference_id": "ZM-CHG-999",
                          "status": "successful",
                          "amount_mwk": 2500,
                          "verified": true,
                          "message": "Payment verified and entitlement activated"
                        }
                    """.trimIndent()
                }
                method == "POST" && path == "/functions/v1/payout-processor" -> {
                    val req = JSONObject(body)
                    assertEquals("wdr_100", req.optString("withdrawal_id"))
                    assertEquals("APPROVE_AND_DISBURSE", req.optString("admin_action"))
                    200 to """
                        {
                          "success": true,
                          "external_reference": "PC-PO-100",
                          "status": "COMPLETED",
                          "message": "Disbursed via Airtel Money"
                        }
                    """.trimIndent()
                }
                else -> 404 to "{}"
            }
        }

        val pcClient = PayChanguClient(
            client = okHttp,
            supabaseUrlProvider = { "https://wzqunphckmivzqucgbvh.supabase.co" },
            anonKeyProvider = { "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJvbGUiOiJhbm9uIn0.validSignaturePayload123456" },
            isSupabaseConfiguredProvider = { true }
        )

        val statusRes = pcClient.checkGatewayStatus("jwt_admin")
        assertTrue(statusRes.isSuccess)
        assertTrue(statusRes.getOrThrow().secretKeyConfigured)
        assertEquals(2, statusRes.getOrThrow().operatorsCount)

        val checkoutRes = pcClient.initiateStandardCheckout(
            authToken = "jwt_artist",
            purpose = "VERIFICATION_BADGE",
            fullName = "Driemo",
            txRef = "ZM-PC-123"
        )
        assertTrue(checkoutRes.isSuccess)
        assertEquals("https://checkout.paychangu.com/pay/123", checkoutRes.getOrThrow().checkoutUrl)

        val directRes = pcClient.initiateDirectMobileMoneyCharge(
            authToken = "jwt_listener",
            purpose = "VIP_PASS",
            provider = PayoutDestination.AIRTEL_MONEY,
            mobile = "0990832409",
            fullName = "Zest Listener",
            chargeId = "ZM-CHG-999"
        )
        assertTrue(directRes.isSuccess)
        assertEquals("ZM-CHG-999", directRes.getOrThrow().referenceId)

        val verifyRes = pcClient.verifyPayment(
            authToken = "jwt_listener",
            referenceId = "ZM-CHG-999",
            isDirectCharge = true
        )
        assertTrue(verifyRes.isSuccess)
        assertTrue(verifyRes.getOrThrow().verified)

        val payoutRes = pcClient.processArtistPayout(
            authToken = "jwt_admin",
            withdrawalId = "wdr_100",
            adminAction = "APPROVE_AND_DISBURSE"
        )
        assertTrue(payoutRes.isSuccess)
        assertEquals("PC-PO-100", payoutRes.getOrThrow().referenceId)
        assertEquals(5, seenRequests.size)
    }

    @Test
    fun testPerUserSettingsIsolationInSessionManager() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sm = SessionManager(context)
        sm.clearSession()

        sm.saveListenerSettings("user_a", ListenerSettings(audioQuality = "Lossless", isVipSubscriptionActive = true))
        sm.saveListenerSettings("user_b", ListenerSettings(audioQuality = "128 kbps", isVipSubscriptionActive = false))
        sm.saveArtistPrivacySettings("artist_a", ArtistPrivacySettings(isProfilePublic = false, notifyStreamMilestones = false, notifyRoyaltyPayouts = true))

        val loadedA = sm.getListenerSettings("user_a")
        val loadedB = sm.getListenerSettings("user_b")
        val privacyA = sm.getArtistPrivacySettings("artist_a")
        val privacyDefault = sm.getArtistPrivacySettings("artist_b")

        assertTrue(loadedA.isVipSubscriptionActive)
        assertEquals("Lossless", loadedA.audioQuality)
        assertFalse(loadedB.isVipSubscriptionActive)
        assertEquals("128 kbps", loadedB.audioQuality)

        assertFalse(privacyA.isProfilePublic)
        assertFalse(privacyA.notifyStreamMilestones)
        assertTrue(privacyA.notifyRoyaltyPayouts)
        assertTrue(privacyDefault.isProfilePublic)
    }

    @Test
    fun testNoPayChanguSecretKeysExistInClientSourceOrEnvExample() {
        val roots = listOf(File("src/main"), File("app/src/main"))
        val sourceRoot = roots.firstOrNull { it.exists() }
        if (sourceRoot != null) {
            sourceRoot.walkTopDown()
                .filter { it.isFile && (it.extension == "kt" || it.extension == "java" || it.extension == "xml") }
                .forEach { file ->
                    val content = file.readText()
                    assertFalse("Client code must never contain PAYCHANGU_SECRET_KEY (${file.name})", content.contains("PAYCHANGU_SECRET_KEY"))
                    assertFalse("Client code must never embed sec-test- keys (${file.name})", content.contains("sec-test-"))
                    assertFalse("Client code must never embed sec-live- keys (${file.name})", content.contains("sec-live-"))
                }
        }

        val envFiles = listOf(File(".env.example"), File("../.env.example")).filter { it.exists() }
        envFiles.forEach { env ->
            val content = env.readText()
            assertFalse(".env.example must not declare PAYCHANGU_SECRET_KEY", content.contains("PAYCHANGU_SECRET_KEY"))
            assertFalse(".env.example must not contain sec-test-", content.contains("sec-test-"))
        }
    }

    @Test
    fun testZestViewModelInitializesWithoutInitOrderCrash() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = ZestViewModel(app)
        assertEquals("English", vm.selectedLanguage.value)
        assertFalse(vm.isDataSaverEnabled.value)
        vm.setAppLanguage("Chichewa")
        assertEquals("Chichewa", vm.selectedLanguage.value)
        vm.toggleDataSaver()
        assertTrue(vm.isDataSaverEnabled.value)
    }
}
