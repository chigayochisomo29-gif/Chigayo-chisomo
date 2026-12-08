package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.NewsArticleEntity
import com.example.data.local.ZestDatabase
import com.example.data.model.ArtistPrivacySettings
import com.example.data.model.ListenerSettings
import com.example.data.model.NewsArticle
import com.example.data.model.PayoutDestination
import com.example.data.model.Song
import com.example.data.model.UploadJobState
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.paychangu.PayChanguClient
import com.example.data.paychangu.PayChanguConfig
import com.example.data.repository.ZestMediaRepository
import com.example.data.session.SessionManager
import com.example.data.supabase.SupabaseClient
import com.example.data.supabase.SupabaseConfig
import com.example.data.supabase.SupabaseEmailNotConfirmedException
import com.example.viewmodel.ZestViewModel
import kotlinx.coroutines.flow.first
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
        assertFalse(vm.isFeedRefreshing.value)
        vm.setAppLanguage("Chichewa")
        assertEquals("Chichewa", vm.selectedLanguage.value)
        vm.toggleDataSaver()
        assertTrue(vm.isDataSaverEnabled.value)
    }

    @Test
    fun testRefreshMusicFeedCompletesWithoutCrash() = kotlinx.coroutines.runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = ZestViewModel(app)
        assertFalse(vm.isFeedRefreshing.value)
        vm.refreshMusicFeed()
        val deadline = System.currentTimeMillis() + 5_000L
        while (vm.isFeedRefreshing.value && System.currentTimeMillis() < deadline) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            kotlinx.coroutines.delay(25)
        }
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertFalse(vm.isFeedRefreshing.value)
    }

    @Test
    fun testRoomCachesSongMetadataAndPlayHistoryLocallyAcrossOfflineRestarts() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = ZestMediaRepository(context)
        val uid = "offline_listener_01"

        val offlineTrack = Song(
            id = "offline_song_99",
            title = "Lake Malawi Breeze",
            artistId = "artist_mw_99",
            artistName = "Malawi Acoustic Collective",
            coverUrl = "https://example.com/cover.jpg",
            audioUrl = "https://example.com/track.mp3",
            durationSeconds = 215,
            playsCount = 12,
            genre = "Acoustic",
            approved = true
        )

        repo.cacheSongMetadata(offlineTrack)
        val cachedSong = repo.songDao.getSongById(offlineTrack.id)
        assertTrue(cachedSong != null)
        assertEquals("Lake Malawi Breeze", cachedSong?.title)

        // Record play twice -> increments local playCount & queues pending remote sync
        repo.recordSongPlay(offlineTrack, userId = uid)
        repo.recordSongPlay(offlineTrack, userId = uid)

        val historyItems = repo.getPlayHistoryItems(uid).first()
        assertEquals(1, historyItems.size)
        assertEquals("offline_song_99", historyItems.first().song.id)
        assertEquals("Lake Malawi Breeze", historyItems.first().song.title)
        assertEquals(2, historyItems.first().playCount)
        assertTrue(historyItems.first().isPendingSync)

        // Even if the track is later removed from cached_songs, history keeps fallback metadata
        repo.songDao.deleteSongById(offlineTrack.id)
        val fallbackHistory = repo.getPlayHistoryItems(uid).first()
        assertEquals(1, fallbackHistory.size)
        assertEquals("Lake Malawi Breeze", fallbackHistory.first().song.title)
        assertEquals("Malawi Acoustic Collective", fallbackHistory.first().song.artistName)

        // News articles also persist in Room for offline reading
        val db = ZestDatabase.getInstance(context)
        db.newsArticleDao().insertArticle(
            NewsArticleEntity.fromModel(
                NewsArticle(
                    id = "news_offline_1",
                    title = "Zest Offline Ready",
                    summary = "Room cached announcement",
                    content = "Available without connectivity."
                )
            )
        )
        val cachedNews = db.newsArticleDao().getAllArticles().first()
        assertTrue(cachedNews.any { it.id == "news_offline_1" && it.title == "Zest Offline Ready" })

        repo.clearListeningHistory(uid)
        assertTrue(repo.getPlayHistoryItems(uid).first().isEmpty())
    }

    @Test
    fun testPlatformPayoutInitiationAndVerifyEdgeFunctions() = runTest {
        val okHttp = fakeOkHttp { method, path, headers, body ->
            assertFalse("Secret key must never leave client headers", headers.values.any { it.contains("sec-test-") || it.contains("sec-live-") })
            assertFalse("Secret key must never leave client body", body.contains("sec-test-") || body.contains("sec-live-"))

            if (method == "POST" && path == "/functions/v1/payout-processor") {
                val req = JSONObject(body)
                when (req.optString("admin_action")) {
                    "INITIATE_PLATFORM_PAYOUT" -> {
                        assertEquals("PLATFORM", req.optString("wallet_type"))
                        assertEquals("AIRTEL_MONEY", req.optString("destination"))
                        assertEquals("0990832409", req.optString("phone_number"))
                        200 to """
                            {
                              "success": true,
                              "external_reference": "PC-PLAT-900",
                              "reference_id": "tx_plat_900",
                              "status": "PROCESSING",
                              "amount_mwk": 5000,
                              "gateway_mode": "test",
                              "message": "Disbursement initiated via PayChangu"
                            }
                        """.trimIndent()
                    }
                    "VERIFY_PAYOUT" -> {
                        assertEquals("PC-PLAT-900", req.optString("charge_id"))
                        200 to """
                            {
                              "success": true,
                              "verified": true,
                              "external_reference": "PC-PLAT-900",
                              "status": "COMPLETED",
                              "raw_status": "successful",
                              "amount_mwk": 5000,
                              "message": "PayChangu payout confirmed"
                            }
                        """.trimIndent()
                    }
                    else -> 400 to """{"error":"Unsupported admin_action"}"""
                }
            } else {
                404 to "{}"
            }
        }

        val pcClient = PayChanguClient(
            client = okHttp,
            supabaseUrlProvider = { "https://wzqunphckmivzqucgbvh.supabase.co" },
            anonKeyProvider = { "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJvbGUiOiJhbm9uIn0.validSignaturePayload123456" },
            isSupabaseConfiguredProvider = { true }
        )

        val invalidPhoneRes = pcClient.initiatePlatformPayout(
            authToken = "jwt_admin",
            destination = PayoutDestination.AIRTEL_MONEY,
            phoneNumber = "0881234567",
            amountMwk = 5000.0,
            feeMwk = 100.0,
            netPayoutMwk = 4900.0,
            recipientName = "Chisomo Chigayo",
            recipientEmail = "chigayochisomo29@gmail.com",
            referenceId = "tx_plat_900",
            idempotencyKey = "idem_900"
        )
        assertTrue(invalidPhoneRes.isFailure)

        val initRes = pcClient.initiatePlatformPayout(
            authToken = "jwt_admin",
            destination = PayoutDestination.AIRTEL_MONEY,
            phoneNumber = "+265990832409",
            amountMwk = 5000.0,
            feeMwk = 100.0,
            netPayoutMwk = 4900.0,
            recipientName = "Chisomo Chigayo",
            recipientEmail = "chigayochisomo29@gmail.com",
            referenceId = "tx_plat_900",
            idempotencyKey = "idem_900"
        )
        assertTrue(initRes.isSuccess)
        assertEquals("PC-PLAT-900", initRes.getOrThrow().referenceId)
        assertEquals("PROCESSING", initRes.getOrThrow().status)

        val verifyRes = pcClient.verifyPayoutStatus(
            authToken = "jwt_admin",
            referenceId = "PC-PLAT-900",
            walletType = "PLATFORM"
        )
        assertTrue(verifyRes.isSuccess)
        assertTrue(verifyRes.getOrThrow().verified)
        assertEquals("COMPLETED", verifyRes.getOrThrow().status)
    }

    @Test
    fun testPublicWebsiteAssetsContainNoSecretsUnsafeDomOrEmojis() {
        val publicDir = listOf(File("public"), File("../public")).firstOrNull { it.exists() && it.isDirectory }
        assertTrue("public/ directory must exist", publicDir != null)
        val requiredFiles = listOf("index.html", "app.js", "config.js", "styles.css")
        requiredFiles.forEach { fileName ->
            val f = File(publicDir, fileName)
            assertTrue("public/$fileName must exist", f.exists())
            val content = f.readText()
            assertFalse("public/$fileName must not contain PAYCHANGU_SECRET_KEY", content.contains("PAYCHANGU_SECRET_KEY"))
            assertFalse("public/$fileName must not contain SUPABASE_SERVICE_ROLE_KEY", content.contains("SUPABASE_SERVICE_ROLE_KEY"))
            assertFalse("public/$fileName must not contain sec-test-", content.contains("sec-test-"))
            assertFalse("public/$fileName must not contain sec-live-", content.contains("sec-live-"))
            assertFalse("public/$fileName must not use innerHTML", content.contains("innerHTML"))
            val hasEmoji = content.codePoints().anyMatch { cp ->
                (cp in 0x1F300..0x1FAFF) || (cp in 0x2600..0x27BF)
            }
            assertFalse("public/$fileName must not contain emojis", hasEmoji)
        }
    }

    @Test
    fun testPayChanguPublicKeyRejectsSecretKeysAndPersistsPublicKeys() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sm = SessionManager(context)

        val rejectedTestSecret = sm.setPayChanguPublicKey("sec-test-1234567890")
        assertTrue(rejectedTestSecret.isFailure)

        val rejectedLiveSecret = sm.setPayChanguPublicKey("sec-live-abcdef1234")
        assertTrue(rejectedLiveSecret.isFailure)

        val acceptedPubKey = sm.setPayChanguPublicKey("pub-live-zestmw987654")
        assertTrue(acceptedPubKey.isSuccess)
        assertEquals("pub-live-zestmw987654", PayChanguConfig.publicKey)
        assertTrue(PayChanguConfig.isConfigured)
        assertFalse(PayChanguConfig.isTestMode)

        // Cleanup back to empty so other tests are unaffected
        sm.setPayChanguPublicKey("")
    }

    @Test
    fun testUploadedSongsStayStoredInAppDatabaseUntilExplicitlyDeleted(): Unit = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = ZestMediaRepository(context)
        repo.sessionManager.clearSession()
        SupabaseConfig.init(context)

        val artistUser = User(
            id = "artist_persist_test_01",
            fullName = "Persistent Artist",
            username = "persistent_mw",
            email = "persistent@zestmedia.mw",
            role = UserRole.ARTIST,
            authToken = "local_offline_token"
        )
        repo.updateLocalUser(artistUser)

        val tempAudio = File(context.cacheDir, "test_upload_audio_${System.currentTimeMillis()}.mp3").apply {
            writeBytes(ByteArray(2048) { (it % 127).toByte() })
        }
        val tempCover = File(context.cacheDir, "test_upload_cover_${System.currentTimeMillis()}.jpg").apply {
            writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte()))
        }

        val uploadRes = repo.uploadSongWithCloudStorage(
            title = "Persistent Lilongwe Anthem",
            genre = "Afro-Pop",
            releaseYear = "2026",
            audioUriString = tempAudio.toURI().toString(),
            coverUriString = tempCover.toURI().toString(),
            lyrics = "Malawi sound stays stored"
        )
        assertTrue("Upload must succeed offline and persist into Room", uploadRes.isSuccess)
        val uploadedSong = uploadRes.getOrThrow()
        val persistentAudioPath = uploadedSong.localFilePath!!
        assertTrue(File(persistentAudioPath).exists())

        // Song stays in Room cached_songs and artist track list until deleted
        val storedInDb = repo.songDao.getSongById(uploadedSong.id)
        assertTrue(storedInDb != null)
        assertEquals("Persistent Lilongwe Anthem", storedInDb?.title)
        assertTrue(repo.getSongsForArtist(artistUser.id).first().any { it.id == uploadedSong.id })
        val queuedJob = repo.uploadJobDao.getAllJobsList().firstOrNull { it.songId == uploadedSong.id }
        assertEquals(UploadJobState.QUEUED.name, queuedJob?.state)

        // Explicit deletion removes DB row, upload job, and persistent local file
        repo.deleteSong(uploadedSong.id)
        assertEquals(null, repo.songDao.getSongById(uploadedSong.id))
        assertFalse(repo.getSongsForArtist(artistUser.id).first().any { it.id == uploadedSong.id })
        assertFalse(File(persistentAudioPath).exists())
        tempAudio.delete()
        tempCover.delete()
    }

    @Test
    fun testLiveSettingsFlowsPropagateThroughRepositoryAndViewModel() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = ZestViewModel(app)
        val initialDark = vm.isDarkTheme.value
        vm.repository.updateDarkTheme(!initialDark)
        assertEquals(!initialDark, vm.isDarkTheme.value)

        vm.repository.updateSelectedLanguage("Tumbuka")
        assertEquals("Tumbuka", vm.selectedLanguage.value)

        vm.repository.updateDataSaverEnabled(true)
        assertTrue(vm.isDataSaverEnabled.value)

        vm.repository.updateDarkTheme(initialDark)
        vm.repository.updateSelectedLanguage("English")
        vm.repository.updateDataSaverEnabled(false)
    }

    @Test
    fun testSupabasePublishableKeyAndLiveConnectionSchemaProbe() = runTest {
        assertTrue(SupabaseConfig.isValidSupabaseApiKey("sb_publishable_testkey_1234567890"))
        assertFalse(SupabaseConfig.isValidSupabaseApiKey("sb_secret_forbidden_1234567890"))
        assertEquals("", SupabaseConfig.sanitizeKey("sb_secret_forbidden_1234567890"))

        val authHeadersSeen = mutableListOf<String?>()
        val okHttp = fakeOkHttp { method, path, headers, _ ->
            authHeadersSeen.add(headers["authorization"])
            when {
                method == "GET" && path == "/auth/v1/settings" -> {
                    assertEquals("sb_publishable_testkey_1234567890", headers["apikey"])
                    200 to """{"external":{"email":true,"google":true},"disable_signup":false}"""
                }
                method == "GET" && path == "/rest/v1/songs?select=id&limit=1" -> {
                    200 to """[{"id":"song_1"}]"""
                }
                else -> 404 to "{}"
            }
        }

        val client = SupabaseClient(
            client = okHttp,
            urlProvider = { "https://wzqunphckmivzqucgbvh.supabase.co" },
            keyProvider = { "sb_publishable_testkey_1234567890" },
            isConfiguredProvider = { true }
        )

        val res = client.testConnection(
            overrideUrl = "https://wzqunphckmivzqucgbvh.supabase.co",
            overrideAnonKey = "sb_publishable_testkey_1234567890"
        )
        assertTrue("testConnection should succeed with sb_publishable_ key", res.isSuccess)
        val msg = res.getOrThrow()
        assertTrue(msg.contains("DB=READY"))
        assertTrue(msg.contains("Email Auth=ON"))
        assertTrue(msg.contains("Google OAuth=ON"))
        assertTrue("sb_publishable_ must never be sent as Authorization Bearer", authHeadersSeen.all { it == null })
    }
}
