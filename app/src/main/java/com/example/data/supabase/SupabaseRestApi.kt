package com.example.data.supabase

import com.example.data.model.AdCampaign
import com.example.data.model.AdPlacement
import com.example.data.model.AdminReport
import com.example.data.model.AdminUser
import com.example.data.model.ApprovalStatus
import com.example.data.model.Artist
import com.example.data.model.ArtistMessage
import com.example.data.model.ArtistMonetizationRecord
import com.example.data.model.ArtistPaymentSettings
import com.example.data.model.ArtistPrivacySettings
import com.example.data.model.ArtistWallet
import com.example.data.model.BrandSponsorship
import com.example.data.model.ListenerSettings
import com.example.data.model.MessageCategory
import com.example.data.model.MonetizationApplication
import com.example.data.model.MonetizationStatus
import com.example.data.model.NewsArticle
import com.example.data.model.PaymentMethodItem
import com.example.data.model.PayoutDestination
import com.example.data.model.PayoutMethod
import com.example.data.model.PayoutStatus
import com.example.data.model.PlatformWallet
import com.example.data.model.Playlist
import com.example.data.model.PublicationStatus
import com.example.data.model.Song
import com.example.data.model.SongComment
import com.example.data.model.UserNotification
import com.example.data.model.UserRole
import com.example.data.model.VerificationRequest
import com.example.data.model.VerificationStatus
import com.example.data.model.WithdrawalRequest
import com.example.data.model.WithdrawalStatus
import com.example.data.model.WithdrawalTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

data class CloudAccountSettingsSnapshot(
    val listenerSettings: ListenerSettings = ListenerSettings(),
    val artistPrivacySettings: ArtistPrivacySettings = ArtistPrivacySettings(),
    val artistPaymentSettings: ArtistPaymentSettings = ArtistPaymentSettings(),
    val appLanguage: String = "English",
    val dataSaverEnabled: Boolean = false,
    val isDarkTheme: Boolean = true
)

data class CloudPlatformSettings(
    val isAdsEnabled: Boolean = true,
    val admobAppId: String = "ca-app-pub-1000215601760664~6465692106",
    val admobBannerUnitId: String = "ca-app-pub-1000215601760664/6465692106",
    val admobInterstitialUnitId: String = "ca-app-pub-1000215601760664/6465692106",
    val royaltyRatePerStream: Double = 3.50,
    val minWithdrawalMwk: Double = 2000.0,
    val gatewayMode: String = "SANDBOX",
    val airtelDisbursementsEnabled: Boolean = true,
    val tnmMpambaDisbursementsEnabled: Boolean = true,
    val vipPriceMwk: Int = 2500,
    val verificationFeeMwk: Int = 3000
)

internal fun parseIsoTimestampMillis(raw: String?, fallback: Long = System.currentTimeMillis()): Long {
    if (raw.isNullOrBlank()) return fallback
    val cleaned = raw.trim()
        .replace(" ", "T")
        .replace(Regex("\\.[0-9]+"), "")
        .replace(Regex("Z$"), "+00:00")
        .replace(Regex("([+-][0-9]{2}):([0-9]{2})$"), "$1$2")
    val formats = listOf("yyyy-MM-dd'T'HH:mm:ssZ", "yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd")
    for (pattern in formats) {
        val parsed = runCatching {
            SimpleDateFormat(pattern, Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.parse(cleaned)?.time
        }.getOrNull()
        if (parsed != null) return parsed
    }
    return fallback
}

internal fun formatDateLabel(raw: String?): String {
    if (raw.isNullOrBlank()) return "Today"
    val millis = parseIsoTimestampMillis(raw, -1L)
    if (millis <= 0L) return raw.take(10)
    return SimpleDateFormat("dd MMM yyyy", Locale.US).format(java.util.Date(millis))
}

internal fun SupabaseClient.execGetArray(pathAndQuery: String, authToken: String? = null): Result<JSONArray> {
    val cfg = requireConfigured()
    if (cfg.isFailure) return Result.failure(cfg.exceptionOrNull()!!)
    return try {
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/$pathAndQuery")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer ${userBearer(authToken)}")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                return Result.failure(Exception(parseSupabaseError(body, resp.code, "Database query failed")))
            }
            val arr = if (body.isBlank()) JSONArray() else JSONArray(body)
            Result.success(arr)
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}

internal fun SupabaseClient.execRpc(rpcName: String, params: JSONObject, authToken: String? = null): Result<JSONObject> {
    val cfg = requireConfigured()
    if (cfg.isFailure) return Result.failure(cfg.exceptionOrNull()!!)
    return try {
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/rpc/$rpcName")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer ${userBearer(authToken)}")
            .addHeader("Content-Type", "application/json")
            .post(params.toString().toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                return Result.failure(Exception(parseSupabaseError(body, resp.code, "RPC $rpcName failed")))
            }
            val obj = runCatching { JSONObject(body) }.getOrDefault(JSONObject())
            if (obj.has("success") && !obj.optBoolean("success", true)) {
                val err = obj.optString("error").ifBlank { "Operation declined by database" }
                return Result.failure(Exception(err))
            }
            Result.success(obj)
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}

suspend fun SupabaseClient.updateUserProfile(
    accessToken: String,
    userId: String,
    fullName: String,
    username: String,
    bio: String,
    avatarUrl: String? = null,
    coverUrl: String? = null
): Result<Unit> = withContext(Dispatchers.IO) {
    val cfg = requireConfigured()
    if (cfg.isFailure) return@withContext Result.failure(cfg.exceptionOrNull()!!)
    try {
        val json = JSONObject().apply {
            put("full_name", fullName)
            put("username", username)
            put("bio", bio)
            if (avatarUrl != null) put("avatar_url", avatarUrl)
            if (coverUrl != null) put("cover_url", coverUrl)
            put("updated_at", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.format(java.util.Date()))
        }
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/profiles?id=eq.$userId")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer ${userBearer(accessToken)}")
            .addHeader("Content-Type", "application/json")
            .patch(json.toString().toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.isSuccessful) Result.success(Unit)
            else Result.failure(Exception(parseSupabaseError(body, resp.code, "Profile update failed")))
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}

suspend fun SupabaseClient.updateArtistProfile(
    accessToken: String,
    artistId: String,
    artistName: String,
    bio: String,
    primaryGenre: String,
    topCity: String,
    avatarUrl: String? = null,
    bannerUrl: String? = null,
    airtelPhone: String? = null,
    mpambaPhone: String? = null
): Result<Unit> = withContext(Dispatchers.IO) {
    val cfg = requireConfigured()
    if (cfg.isFailure) return@withContext Result.failure(cfg.exceptionOrNull()!!)
    try {
        val json = JSONObject().apply {
            put("artist_name", artistName)
            put("bio", bio)
            put("primary_genre", primaryGenre)
            put("top_city", topCity)
            if (avatarUrl != null) put("avatar_url", avatarUrl)
            if (bannerUrl != null) put("banner_url", bannerUrl)
            if (airtelPhone != null) put("airtel_money_phone", airtelPhone)
            if (mpambaPhone != null) put("tnm_mpamba_phone", mpambaPhone)
        }
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/artists?or=(id.eq.$artistId,profile_id.eq.$artistId)")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer ${userBearer(accessToken)}")
            .addHeader("Content-Type", "application/json")
            .patch(json.toString().toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.isSuccessful) Result.success(Unit)
            else Result.failure(Exception(parseSupabaseError(body, resp.code, "Artist profile update failed")))
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}

suspend fun SupabaseClient.fetchAllProfiles(accessToken: String): Result<List<AdminUser>> = withContext(Dispatchers.IO) {
    execGetArray("profiles?select=id,email,full_name,username,role,is_verified,created_at&order=created_at.desc", accessToken).map { arr ->
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val email = o.optString("email")
                val role = runCatching { UserRole.valueOf(o.optString("role", "listener").uppercase()) }
                    .getOrDefault(UserRole.LISTENER)
                add(
                    AdminUser(
                        id = o.optString("id"),
                        email = email,
                        fullName = o.optString("full_name").ifBlank { email.substringBefore("@") },
                        username = o.optString("username").ifBlank { email.substringBefore("@") },
                        role = if (SupabaseConfig.isOwnerEmail(email)) UserRole.ADMIN else role,
                        isSuspended = false,
                        joinedDate = formatDateLabel(o.optString("created_at")),
                        isVerified = o.optBoolean("is_verified", false)
                    )
                )
            }
        }
    }
}

suspend fun SupabaseClient.fetchArtists(authToken: String? = null): Result<List<Artist>> = withContext(Dispatchers.IO) {
    execGetArray("artists?select=*&order=followers_count.desc", authToken).map { arr ->
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    Artist(
                        id = o.optString("id"),
                        profileId = o.optString("profile_id"),
                        artistName = o.optString("artist_name").ifBlank { "Zest Artist" },
                        bio = o.optString("bio"),
                        avatarUrl = o.optString("avatar_url").takeIf { it.isNotBlank() },
                        bannerUrl = o.optString("banner_url").takeIf { it.isNotBlank() },
                        verified = o.optBoolean("verified", false),
                        followersCount = o.optInt("followers_count", 0),
                        monthlyListeners = o.optInt("monthly_listeners", 0),
                        primaryGenre = o.optString("primary_genre", "Afro-Pop").ifBlank { "Afro-Pop" },
                        topCity = o.optString("top_city", "Blantyre").ifBlank { "Blantyre" }
                    )
                )
            }
        }
    }
}

suspend fun SupabaseClient.fetchAllSongs(authToken: String? = null): Result<List<Song>> = withContext(Dispatchers.IO) {
    execGetArray("songs?select=*&order=upload_date.desc", authToken).map { arr ->
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val approvedFlag = o.optBoolean("approved", false)
                val approvalStr = o.optString("approval_status", if (approvedFlag) "APPROVED" else "PENDING")
                val pubStr = o.optString("publication_status", if (approvedFlag) "PUBLISHED" else "UNPUBLISHED")
                add(
                    Song(
                        id = o.optString("id"),
                        title = o.optString("title"),
                        artistId = o.optString("artist_id"),
                        artistName = o.optString("artist_name"),
                        coverUrl = o.optString("cover_url").takeIf { it.isNotBlank() },
                        audioUrl = o.optString("audio_url"),
                        durationSeconds = o.optInt("duration_seconds", 0),
                        playsCount = o.optLong("plays_count", 0L),
                        likesCount = o.optInt("likes_count", 0),
                        genre = o.optString("genre", "Afro-Pop").ifBlank { "Afro-Pop" },
                        releaseYear = o.optString("release_year", "2026").ifBlank { "2026" },
                        approved = approvedFlag,
                        lyrics = o.optString("lyrics").takeIf { it.isNotBlank() },
                        audioBucket = o.optString("audio_bucket", "music").ifBlank { "music" },
                        audioObjectPath = o.optString("audio_object_path"),
                        artworkBucket = o.optString("artwork_bucket", "artwork").ifBlank { "artwork" },
                        artworkObjectPath = o.optString("artwork_object_path"),
                        fileSizeBytes = o.optLong("file_size_bytes", 0L),
                        artworkSizeBytes = o.optLong("artwork_size_bytes", 0L),
                        audioFormat = o.optString("audio_format", "mp3").ifBlank { "mp3" },
                        uploadDate = parseIsoTimestampMillis(o.optString("upload_date")),
                        approvalStatus = runCatching { ApprovalStatus.valueOf(approvalStr.uppercase()) }.getOrDefault(ApprovalStatus.PENDING),
                        publicationStatus = runCatching { PublicationStatus.valueOf(pubStr.uppercase()) }.getOrDefault(PublicationStatus.UNPUBLISHED),
                        contentHash = o.optString("content_hash")
                    )
                )
            }
        }
    }
}

suspend fun SupabaseClient.fetchUserLikes(userId: String, authToken: String): Result<List<String>> = withContext(Dispatchers.IO) {
    execGetArray("liked_songs?user_id=eq.$userId&select=song_id", authToken).map { arr ->
        List(arr.length()) { idx -> arr.optJSONObject(idx)?.optString("song_id").orEmpty() }.filter { it.isNotBlank() }
    }
}

suspend fun SupabaseClient.fetchUserFollows(userId: String, authToken: String): Result<List<String>> = withContext(Dispatchers.IO) {
    execGetArray("artist_follows?user_id=eq.$userId&select=artist_id", authToken).map { arr ->
        List(arr.length()) { idx -> arr.optJSONObject(idx)?.optString("artist_id").orEmpty() }.filter { it.isNotBlank() }
    }
}

suspend fun SupabaseClient.fetchPlaylists(userId: String, authToken: String): Result<List<Playlist>> = withContext(Dispatchers.IO) {
    execGetArray("user_playlists?user_id=eq.$userId&select=*&order=created_at.desc", authToken).map { arr ->
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    Playlist(
                        id = o.optString("id"),
                        userId = o.optString("user_id", userId),
                        title = o.optString("title"),
                        description = o.optString("description"),
                        createdAt = parseIsoTimestampMillis(o.optString("created_at"))
                    )
                )
            }
        }
    }
}

suspend fun SupabaseClient.fetchPlaylistSongs(playlistId: String, authToken: String): Result<List<String>> = withContext(Dispatchers.IO) {
    execGetArray("playlist_songs?playlist_id=eq.$playlistId&select=song_id", authToken).map { arr ->
        List(arr.length()) { idx -> arr.optJSONObject(idx)?.optString("song_id").orEmpty() }.filter { it.isNotBlank() }
    }
}

suspend fun SupabaseClient.deletePlaylistRemote(playlistId: String, authToken: String): Result<Unit> = withContext(Dispatchers.IO) {
    val cfg = requireConfigured()
    if (cfg.isFailure) return@withContext Result.failure(cfg.exceptionOrNull()!!)
    try {
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/user_playlists?id=eq.$playlistId")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer ${userBearer(authToken)}")
            .delete()
            .build()
        client.newCall(req).execute().use { resp ->
            if (resp.isSuccessful) Result.success(Unit)
            else Result.failure(Exception(parseSupabaseError(resp.body?.string().orEmpty(), resp.code, "Delete playlist failed")))
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}

suspend fun SupabaseClient.syncPlaylistSong(playlistId: String, songId: String, add: Boolean, authToken: String): Result<Unit> = withContext(Dispatchers.IO) {
    val cfg = requireConfigured()
    if (cfg.isFailure) return@withContext Result.failure(cfg.exceptionOrNull()!!)
    try {
        val req = if (add) {
            val payload = JSONObject().apply {
                put("playlist_id", playlistId)
                put("song_id", songId)
            }
            Request.Builder()
                .url("${baseUrl()}/rest/v1/playlist_songs")
                .addHeader("apikey", anonKey())
                .addHeader("Authorization", "Bearer ${userBearer(authToken)}")
                .addHeader("Prefer", "resolution=ignore-duplicates")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
        } else {
            Request.Builder()
                .url("${baseUrl()}/rest/v1/playlist_songs?playlist_id=eq.$playlistId&song_id=eq.$songId")
                .addHeader("apikey", anonKey())
                .addHeader("Authorization", "Bearer ${userBearer(authToken)}")
                .delete()
                .build()
        }
        client.newCall(req).execute().use { resp ->
            if (resp.isSuccessful) Result.success(Unit)
            else Result.failure(Exception(parseSupabaseError(resp.body?.string().orEmpty(), resp.code, "Playlist song sync failed")))
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}

suspend fun SupabaseClient.fetchSongComments(songId: String, authToken: String? = null): Result<List<SongComment>> = withContext(Dispatchers.IO) {
    execGetArray("song_comments?song_id=eq.$songId&select=*&order=created_at.desc", authToken).map { arr ->
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    SongComment(
                        id = o.optString("id"),
                        songId = o.optString("song_id", songId),
                        userId = o.optString("user_id"),
                        userName = o.optString("user_name"),
                        text = o.optString("text"),
                        createdAt = parseIsoTimestampMillis(o.optString("created_at"))
                    )
                )
            }
        }
    }
}

suspend fun SupabaseClient.incrementSongPlayRpc(songId: String, authToken: String? = null): Result<Long> = withContext(Dispatchers.IO) {
    val payload = JSONObject().apply { put("p_song_id", songId) }
    execRpc("increment_song_play", payload, authToken).map { obj -> obj.optLong("plays_count", 0L) }
}

suspend fun SupabaseClient.fetchListeningHistory(userId: String, authToken: String): Result<List<Pair<String, Long>>> = withContext(Dispatchers.IO) {
    execGetArray("user_listening_history?user_id=eq.$userId&select=song_id,played_at&order=played_at.desc&limit=20", authToken).map { arr ->
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val sid = o.optString("song_id")
                if (sid.isNotBlank()) add(sid to parseIsoTimestampMillis(o.optString("played_at")))
            }
        }
    }
}

suspend fun SupabaseClient.fetchAccountSettings(userId: String, authToken: String): Result<CloudAccountSettingsSnapshot?> = withContext(Dispatchers.IO) {
    execGetArray("account_settings?user_id=eq.$userId&select=*", authToken).map { arr ->
        if (arr.length() == 0) return@map null
        val o = arr.optJSONObject(0) ?: return@map null
        CloudAccountSettingsSnapshot(
            listenerSettings = ListenerSettings(
                audioQuality = o.optString("audio_quality", "High (320 kbps)").ifBlank { "High (320 kbps)" },
                crossfadeSeconds = o.optInt("crossfade_seconds", 3),
                isAutoplayEnabled = o.optBoolean("autoplay_similar", true),
                isDownloadWifiOnly = o.optBoolean("download_wifi_only", true),
                isPrivateSession = o.optBoolean("private_listening", false),
                isShareListeningActivity = o.optBoolean("share_listening_activity", true),
                notifyNewReleases = o.optBoolean("new_release_notifications", true),
                notifyWeeklyCharts = o.optBoolean("live_news_notifications", true),
                isVipSubscriptionActive = o.optBoolean("ad_free_subscription", false)
            ),
            artistPrivacySettings = ArtistPrivacySettings(
                isProfilePublic = o.optBoolean("public_discoverable", true),
                notifyStreamMilestones = o.optBoolean("notify_milestones", true),
                notifyRoyaltyPayouts = o.optBoolean("allow_listener_notes", true)
            ),
            artistPaymentSettings = ArtistPaymentSettings(
                airtelMoneyPhone = o.optString("airtel_money_phone", ""),
                tnmMpambaPhone = o.optString("tnm_mpamba_phone", "")
            ),
            appLanguage = o.optString("app_language", "English").ifBlank { "English" },
            dataSaverEnabled = o.optBoolean("data_saver_enabled", false),
            isDarkTheme = o.optBoolean("is_dark_theme", true)
        )
    }
}

suspend fun SupabaseClient.upsertAccountSettings(
    userId: String,
    authToken: String,
    listenerSettings: ListenerSettings,
    privacySettings: ArtistPrivacySettings,
    paymentSettings: ArtistPaymentSettings,
    appLanguage: String,
    dataSaverEnabled: Boolean,
    isDarkTheme: Boolean
): Result<Unit> = withContext(Dispatchers.IO) {
    val cfg = requireConfigured()
    if (cfg.isFailure) return@withContext Result.failure(cfg.exceptionOrNull()!!)
    try {
        val bodyJson = JSONObject().apply {
            put("audio_quality", listenerSettings.audioQuality)
            put("download_wifi_only", listenerSettings.isDownloadWifiOnly)
            put("crossfade_seconds", listenerSettings.crossfadeSeconds)
            put("autoplay_similar", listenerSettings.isAutoplayEnabled)
            put("new_release_notifications", listenerSettings.notifyNewReleases)
            put("live_news_notifications", listenerSettings.notifyWeeklyCharts)
            put("private_listening", listenerSettings.isPrivateSession)
            put("share_listening_activity", listenerSettings.isShareListeningActivity)
            put("notify_milestones", privacySettings.notifyStreamMilestones)
            put("allow_listener_notes", privacySettings.notifyRoyaltyPayouts)
            put("public_discoverable", privacySettings.isProfilePublic)
            put("app_language", appLanguage)
            put("data_saver_enabled", dataSaverEnabled)
            put("is_dark_theme", isDarkTheme)
            put("airtel_money_phone", paymentSettings.airtelMoneyPhone)
            put("tnm_mpamba_phone", paymentSettings.tnmMpambaPhone)
        }
        val bearer = userBearer(authToken)
        // PATCH existing row first without overwriting server-controlled ad_free_subscription
        val patchReq = Request.Builder()
            .url("${baseUrl()}/rest/v1/account_settings?user_id=eq.$userId")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer $bearer")
            .addHeader("Prefer", "return=representation")
            .addHeader("Content-Type", "application/json")
            .patch(bodyJson.toString().toRequestBody(jsonMediaType))
            .build()
        client.newCall(patchReq).execute().use { patchResp ->
            val patchBody = patchResp.body?.string().orEmpty()
            if (!patchResp.isSuccessful) {
                return@withContext Result.failure(Exception(parseSupabaseError(patchBody, patchResp.code, "Settings update failed")))
            }
            val arr = runCatching { JSONArray(patchBody) }.getOrNull()
            if (arr != null && arr.length() > 0) {
                return@withContext Result.success(Unit)
            }
        }
        // Row did not exist yet -> insert row with ad_free_subscription omitted (defaults false)
        bodyJson.put("user_id", userId)
        val insertReq = Request.Builder()
            .url("${baseUrl()}/rest/v1/account_settings")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer $bearer")
            .addHeader("Prefer", "resolution=merge-duplicates")
            .addHeader("Content-Type", "application/json")
            .post(bodyJson.toString().toRequestBody(jsonMediaType))
            .build()
        client.newCall(insertReq).execute().use { insResp ->
            val insBody = insResp.body?.string().orEmpty()
            if (insResp.isSuccessful) Result.success(Unit)
            else Result.failure(Exception(parseSupabaseError(insBody, insResp.code, "Settings insert failed")))
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}

suspend fun SupabaseClient.fetchPlatformSettings(authToken: String? = null): Result<CloudPlatformSettings?> = withContext(Dispatchers.IO) {
    execGetArray("platform_settings?id=eq.default&select=*", authToken).map { arr ->
        if (arr.length() == 0) return@map null
        val o = arr.optJSONObject(0) ?: return@map null
        CloudPlatformSettings(
            isAdsEnabled = o.optBoolean("is_ads_enabled", true),
            admobAppId = o.optString("admob_app_id").ifBlank { "ca-app-pub-1000215601760664~6465692106" },
            admobBannerUnitId = o.optString("admob_banner_unit_id").ifBlank { "ca-app-pub-1000215601760664/6465692106" },
            admobInterstitialUnitId = o.optString("admob_interstitial_unit_id").ifBlank { "ca-app-pub-1000215601760664/6465692106" },
            royaltyRatePerStream = o.optDouble("royalty_rate_per_stream", 3.50),
            minWithdrawalMwk = o.optDouble("min_withdrawal_mwk", 2000.0),
            gatewayMode = o.optString("gateway_mode", "SANDBOX").ifBlank { "SANDBOX" },
            airtelDisbursementsEnabled = o.optBoolean("airtel_disbursements_enabled", true),
            tnmMpambaDisbursementsEnabled = o.optBoolean("tnm_mpamba_disbursements_enabled", true),
            vipPriceMwk = o.optInt("vip_price_mwk", 2500),
            verificationFeeMwk = o.optInt("verification_fee_mwk", 3000)
        )
    }
}

suspend fun SupabaseClient.upsertPlatformSettings(
    authToken: String,
    settings: CloudPlatformSettings
): Result<Unit> = withContext(Dispatchers.IO) {
    val cfg = requireConfigured()
    if (cfg.isFailure) return@withContext Result.failure(cfg.exceptionOrNull()!!)
    try {
        val json = JSONObject().apply {
            put("id", "default")
            put("is_ads_enabled", settings.isAdsEnabled)
            put("admob_app_id", settings.admobAppId)
            put("admob_banner_unit_id", settings.admobBannerUnitId)
            put("admob_interstitial_unit_id", settings.admobInterstitialUnitId)
            put("royalty_rate_per_stream", settings.royaltyRatePerStream)
            put("min_withdrawal_mwk", settings.minWithdrawalMwk)
            put("gateway_mode", settings.gatewayMode)
            put("airtel_disbursements_enabled", settings.airtelDisbursementsEnabled)
            put("tnm_mpamba_disbursements_enabled", settings.tnmMpambaDisbursementsEnabled)
            put("vip_price_mwk", settings.vipPriceMwk)
            put("verification_fee_mwk", settings.verificationFeeMwk)
        }
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/platform_settings")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer ${userBearer(authToken)}")
            .addHeader("Prefer", "resolution=merge-duplicates")
            .addHeader("Content-Type", "application/json")
            .post(json.toString().toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.isSuccessful) Result.success(Unit)
            else Result.failure(Exception(parseSupabaseError(body, resp.code, "Platform settings update failed")))
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}

suspend fun SupabaseClient.fetchVerificationRequests(userId: String?, isAdmin: Boolean, authToken: String): Result<List<VerificationRequest>> = withContext(Dispatchers.IO) {
    val query = if (isAdmin) {
        "verification_requests?select=*&order=submitted_at.desc"
    } else {
        "verification_requests?user_id=eq.${userId.orEmpty()}&select=*&order=submitted_at.desc"
    }
    execGetArray(query, authToken).map { arr ->
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    VerificationRequest(
                        id = o.optString("id"),
                        userId = o.optString("user_id"),
                        artistName = o.optString("artist_name"),
                        email = o.optString("email"),
                        paymentMethod = o.optString("payment_method"),
                        senderPhone = o.optString("sender_phone"),
                        senderName = o.optString("sender_name"),
                        transactionRef = o.optString("transaction_ref"),
                        amountKwk = o.optInt("amount_mwk", 3000),
                        proofNote = o.optString("proof_note"),
                        submittedAt = formatDateLabel(o.optString("submitted_at")),
                        status = runCatching { VerificationStatus.valueOf(o.optString("status", "PENDING").uppercase()) }
                            .getOrDefault(VerificationStatus.PENDING),
                        rejectionReason = o.optString("rejection_reason").takeIf { it.isNotBlank() },
                        reviewedByAdminId = o.optString("reviewed_by_admin_id").takeIf { it.isNotBlank() },
                        reviewedAt = o.optString("reviewed_at").takeIf { it.isNotBlank() }?.let(::formatDateLabel),
                        paychanguTxRef = o.optString("paychangu_tx_ref").takeIf { it.isNotBlank() }
                    )
                )
            }
        }
    }
}

suspend fun SupabaseClient.submitVerificationRequestRemote(reqModel: VerificationRequest, authToken: String): Result<Unit> = withContext(Dispatchers.IO) {
    val cfg = requireConfigured()
    if (cfg.isFailure) return@withContext Result.failure(cfg.exceptionOrNull()!!)
    try {
        val json = JSONObject().apply {
            put("id", reqModel.id)
            put("user_id", reqModel.userId)
            put("artist_name", reqModel.artistName)
            put("email", reqModel.email)
            put("payment_method", reqModel.paymentMethod)
            put("sender_phone", reqModel.senderPhone)
            put("sender_name", reqModel.senderName)
            put("transaction_ref", reqModel.transactionRef)
            if (!reqModel.paychanguTxRef.isNullOrBlank()) put("paychangu_tx_ref", reqModel.paychanguTxRef)
            put("amount_mwk", reqModel.amountKwk)
            put("proof_note", reqModel.proofNote)
            put("status", "PENDING")
        }
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/verification_requests")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer ${userBearer(authToken)}")
            .addHeader("Prefer", "resolution=merge-duplicates")
            .addHeader("Content-Type", "application/json")
            .post(json.toString().toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.isSuccessful) Result.success(Unit)
            else Result.failure(Exception(parseSupabaseError(body, resp.code, "Verification request submission failed")))
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}

suspend fun SupabaseClient.reviewVerificationRpc(
    requestId: String,
    decision: String,
    rejectionReason: String?,
    authToken: String
): Result<Unit> = withContext(Dispatchers.IO) {
    val payload = JSONObject().apply {
        put("p_request_id", requestId)
        put("p_decision", decision)
        if (!rejectionReason.isNullOrBlank()) put("p_rejection_reason", rejectionReason)
    }
    execRpc("admin_review_verification", payload, authToken).map { Unit }
}

suspend fun SupabaseClient.reviewSongRpc(
    songId: String,
    decision: String,
    rejectionReason: String?,
    authToken: String
): Result<Unit> = withContext(Dispatchers.IO) {
    val payload = JSONObject().apply {
        put("p_song_id", songId)
        put("p_decision", decision)
        if (!rejectionReason.isNullOrBlank()) put("p_rejection_reason", rejectionReason)
    }
    execRpc("admin_review_song", payload, authToken).map { Unit }
}

suspend fun SupabaseClient.fetchUserNotifications(userId: String, authToken: String): Result<List<UserNotification>> = withContext(Dispatchers.IO) {
    execGetArray("user_notifications?user_id=eq.$userId&select=*&order=created_at.desc", authToken).map { arr ->
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    UserNotification(
                        id = o.optString("id"),
                        userId = o.optString("user_id", userId),
                        title = o.optString("title"),
                        message = o.optString("message"),
                        type = o.optString("notification_type", "SYSTEM"),
                        referenceId = o.optString("related_request_id").takeIf { it.isNotBlank() },
                        isRead = o.optBoolean("is_read", false),
                        createdAt = parseIsoTimestampMillis(o.optString("created_at"))
                    )
                )
            }
        }
    }
}

suspend fun SupabaseClient.markNotificationReadRemote(notificationId: String, authToken: String): Result<Unit> = withContext(Dispatchers.IO) {
    val cfg = requireConfigured()
    if (cfg.isFailure) return@withContext Result.failure(cfg.exceptionOrNull()!!)
    try {
        val json = JSONObject().apply { put("is_read", true) }
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/user_notifications?id=eq.$notificationId")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer ${userBearer(authToken)}")
            .addHeader("Content-Type", "application/json")
            .patch(json.toString().toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().use { resp ->
            if (resp.isSuccessful) Result.success(Unit)
            else Result.failure(Exception(parseSupabaseError(resp.body?.string().orEmpty(), resp.code, "Failed marking notification read")))
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}

suspend fun SupabaseClient.fetchArtistMessages(artistId: String?, isAdmin: Boolean, authToken: String): Result<List<ArtistMessage>> = withContext(Dispatchers.IO) {
    val query = if (isAdmin) {
        "artist_messages?select=*&order=timestamp.desc"
    } else {
        "artist_messages?artist_id=eq.${artistId.orEmpty()}&select=*&order=timestamp.desc"
    }
    execGetArray(query, authToken).map { arr ->
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    ArtistMessage(
                        id = o.optString("id"),
                        artistId = o.optString("artist_id"),
                        artistName = o.optString("artist_name"),
                        title = o.optString("title"),
                        content = o.optString("content"),
                        category = runCatching { MessageCategory.valueOf(o.optString("category", "MILESTONE").uppercase()) }
                            .getOrDefault(MessageCategory.MILESTONE),
                        metricHighlight = o.optString("metric_highlight").takeIf { it.isNotBlank() },
                        timestamp = o.optLong("timestamp", System.currentTimeMillis()),
                        isRead = o.optBoolean("is_read", false),
                        sentByAdmin = o.optBoolean("sent_by_admin", true)
                    )
                )
            }
        }
    }
}

suspend fun SupabaseClient.insertArtistMessageRemote(msg: ArtistMessage, authToken: String): Result<Unit> = withContext(Dispatchers.IO) {
    val cfg = requireConfigured()
    if (cfg.isFailure) return@withContext Result.failure(cfg.exceptionOrNull()!!)
    try {
        val json = JSONObject().apply {
            put("id", msg.id)
            put("artist_id", msg.artistId)
            put("artist_name", msg.artistName)
            put("title", msg.title)
            put("content", msg.content)
            put("category", msg.category.name)
            if (!msg.metricHighlight.isNullOrBlank()) put("metric_highlight", msg.metricHighlight)
            put("timestamp", msg.timestamp)
            put("is_read", msg.isRead)
            put("sent_by_admin", msg.sentByAdmin)
        }
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/artist_messages")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer ${userBearer(authToken)}")
            .addHeader("Prefer", "resolution=merge-duplicates")
            .addHeader("Content-Type", "application/json")
            .post(json.toString().toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.isSuccessful) Result.success(Unit)
            else Result.failure(Exception(parseSupabaseError(body, resp.code, "Artist message send failed")))
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}

suspend fun SupabaseClient.markArtistMessageReadRemote(messageId: String, authToken: String): Result<Unit> = withContext(Dispatchers.IO) {
    val cfg = requireConfigured()
    if (cfg.isFailure) return@withContext Result.failure(cfg.exceptionOrNull()!!)
    try {
        val json = JSONObject().apply { put("is_read", true) }
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/artist_messages?id=eq.$messageId")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer ${userBearer(authToken)}")
            .addHeader("Content-Type", "application/json")
            .patch(json.toString().toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().use { resp ->
            if (resp.isSuccessful) Result.success(Unit)
            else Result.failure(Exception(parseSupabaseError(resp.body?.string().orEmpty(), resp.code, "Message read update failed")))
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}

suspend fun SupabaseClient.fetchMonetizationApplications(artistId: String?, isAdmin: Boolean, authToken: String): Result<List<MonetizationApplication>> = withContext(Dispatchers.IO) {
    val query = if (isAdmin) {
        "monetization_applications?select=*&order=applied_at.desc"
    } else {
        "monetization_applications?artist_id=eq.${artistId.orEmpty()}&select=*&order=applied_at.desc"
    }
    execGetArray(query, authToken).map { arr ->
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    MonetizationApplication(
                        id = o.optString("id"),
                        artistId = o.optString("artist_id"),
                        artistName = o.optString("artist_name"),
                        artistEmail = o.optString("artist_email"),
                        followersCount = o.optInt("followers_count", 0),
                        totalListeners = o.optLong("total_listeners", 0L),
                        primaryGenre = o.optString("primary_genre", "Afro-Pop"),
                        contactPhone = o.optString("contact_phone"),
                        mobileMoneyProvider = o.optString("mobile_money_provider"),
                        nationalIdOrPassport = o.optString("national_id_or_passport"),
                        statementNote = o.optString("statement_note"),
                        status = runCatching { MonetizationStatus.valueOf(o.optString("status", "PENDING_REVIEW").uppercase()) }
                            .getOrDefault(MonetizationStatus.PENDING_REVIEW),
                        appliedAt = formatDateLabel(o.optString("applied_at")),
                        reviewedAt = o.optString("reviewed_at").takeIf { it.isNotBlank() }?.let(::formatDateLabel),
                        reviewedBy = o.optString("reviewed_by").takeIf { it.isNotBlank() },
                        adminNotes = o.optString("admin_notes").takeIf { it.isNotBlank() }
                    )
                )
            }
        }
    }
}

suspend fun SupabaseClient.fetchArtistMonetizations(artistId: String?, isAdmin: Boolean, authToken: String): Result<List<ArtistMonetizationRecord>> = withContext(Dispatchers.IO) {
    val query = if (isAdmin) {
        "artist_monetization?select=*"
    } else {
        "artist_monetization?artist_id=eq.${artistId.orEmpty()}&select=*"
    }
    execGetArray(query, authToken).map { arr ->
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    ArtistMonetizationRecord(
                        artistId = o.optString("artist_id"),
                        status = runCatching { MonetizationStatus.valueOf(o.optString("status", "NOT_ELIGIBLE").uppercase()) }
                            .getOrDefault(MonetizationStatus.NOT_ELIGIBLE),
                        isMonetized = o.optBoolean("is_monetized", false),
                        followersCount = o.optInt("followers_at_evaluation", 0),
                        totalListeners = o.optLong("listeners_at_evaluation", 0L),
                        approvedAt = o.optString("approved_at").takeIf { it.isNotBlank() }?.let(::formatDateLabel),
                        approvedBy = o.optString("approved_by").takeIf { it.isNotBlank() },
                        suspendedAt = o.optString("suspended_at").takeIf { it.isNotBlank() }?.let(::formatDateLabel),
                        suspensionReason = o.optString("suspension_reason").takeIf { it.isNotBlank() }
                    )
                )
            }
        }
    }
}

suspend fun SupabaseClient.submitMonetizationApplicationRpc(
    artistId: String,
    artistName: String,
    artistEmail: String,
    phone: String,
    provider: String,
    nationalId: String,
    notes: String,
    authToken: String
): Result<String> = withContext(Dispatchers.IO) {
    val payload = JSONObject().apply {
        put("p_artist_id", artistId)
        put("p_artist_name", artistName)
        put("p_artist_email", artistEmail)
        put("p_phone", phone)
        put("p_provider", provider)
        put("p_national_id", nationalId)
        put("p_notes", notes)
    }
    execRpc("submit_monetization_application", payload, authToken).map { obj ->
        obj.optString("application_id", "mon_app_${System.currentTimeMillis()}")
    }
}

suspend fun SupabaseClient.reviewMonetizationRpc(
    appId: String,
    decision: String,
    notes: String?,
    authToken: String
): Result<Unit> = withContext(Dispatchers.IO) {
    val payload = JSONObject().apply {
        put("p_app_id", appId)
        put("p_decision", decision)
        if (!notes.isNullOrBlank()) put("p_notes", notes)
    }
    execRpc("admin_review_monetization", payload, authToken).map { Unit }
}

suspend fun SupabaseClient.fetchArtistWallet(artistId: String, authToken: String): Result<ArtistWallet?> = withContext(Dispatchers.IO) {
    execGetArray("artist_wallets?artist_id=eq.$artistId&select=*", authToken).map { arr ->
        if (arr.length() == 0) return@map null
        val o = arr.optJSONObject(0) ?: return@map null
        ArtistWallet(
            artistId = o.optString("artist_id", artistId),
            availableBalance = o.optDouble("available_balance", 0.0),
            pendingBalance = o.optDouble("pending_balance", 0.0),
            lifetimeEarnings = o.optDouble("lifetime_earnings", 0.0),
            totalWithdrawn = o.optDouble("total_withdrawn", 0.0),
            currency = o.optString("currency", "MWK").ifBlank { "MWK" },
            isFrozen = o.optBoolean("is_frozen", false),
            lastReconciledAt = formatDateLabel(o.optString("last_reconciled_at"))
        )
    }
}

suspend fun SupabaseClient.requestArtistWithdrawalRpc(
    artistId: String,
    amount: Double,
    paymentMethod: String,
    phoneNumber: String,
    accountName: String,
    idempotencyKey: String,
    authToken: String
): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
    val payload = JSONObject().apply {
        put("p_artist_id", artistId)
        put("p_amount", amount)
        put("p_payment_method", paymentMethod)
        put("p_phone_number", phoneNumber)
        put("p_account_name", accountName)
        put("p_idempotency_key", idempotencyKey)
    }
    execRpc("request_artist_withdrawal", payload, authToken).map { obj ->
        obj.optString("withdrawal_id") to obj.optString("reference_id")
    }
}

suspend fun SupabaseClient.fetchWithdrawalRequests(artistId: String?, isAdmin: Boolean, authToken: String): Result<List<WithdrawalRequest>> = withContext(Dispatchers.IO) {
    val query = if (isAdmin) {
        "withdrawal_requests?select=*&order=requested_at.desc"
    } else {
        "withdrawal_requests?artist_id=eq.${artistId.orEmpty()}&select=*&order=requested_at.desc"
    }
    execGetArray(query, authToken).map { arr ->
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    WithdrawalRequest(
                        id = o.optString("id"),
                        artistId = o.optString("artist_id"),
                        artistName = o.optString("account_holder_name").ifBlank { o.optString("artist_id") },
                        amount = o.optDouble("amount", 0.0),
                        paymentMethod = runCatching { PayoutMethod.valueOf(o.optString("payment_method", "AIRTEL_MONEY").uppercase()) }
                            .getOrDefault(PayoutMethod.AIRTEL_MONEY),
                        phoneNumber = o.optString("phone_number"),
                        accountHolderName = o.optString("account_holder_name"),
                        status = runCatching { WithdrawalStatus.valueOf(o.optString("status", "PENDING").uppercase()) }
                            .getOrDefault(WithdrawalStatus.PENDING),
                        referenceId = o.optString("reference_id"),
                        idempotencyKey = o.optString("idempotency_key"),
                        adminNotes = o.optString("admin_notes").takeIf { it.isNotBlank() },
                        failureReason = o.optString("failure_reason").takeIf { it.isNotBlank() },
                        retryEligible = o.optBoolean("retry_eligible", false),
                        requestedAt = formatDateLabel(o.optString("requested_at")),
                        processedAt = o.optString("processed_at").takeIf { it.isNotBlank() }?.let(::formatDateLabel)
                    )
                )
            }
        }
    }
}

suspend fun SupabaseClient.fetchPaymentMethods(artistId: String, authToken: String): Result<List<PaymentMethodItem>> = withContext(Dispatchers.IO) {
    execGetArray("payment_methods?artist_id=eq.$artistId&select=*&order=created_at.desc", authToken).map { arr ->
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    PaymentMethodItem(
                        id = o.optString("id"),
                        artistId = o.optString("artist_id", artistId),
                        provider = runCatching { PayoutMethod.valueOf(o.optString("provider", "AIRTEL_MONEY").uppercase()) }
                            .getOrDefault(PayoutMethod.AIRTEL_MONEY),
                        phoneNumber = o.optString("phone_number"),
                        accountName = o.optString("account_name"),
                        isVerified = o.optBoolean("is_verified", false),
                        isDefault = o.optBoolean("is_default", false),
                        verifiedAt = o.optString("verified_at").takeIf { it.isNotBlank() }?.let(::formatDateLabel)
                    )
                )
            }
        }
    }
}

suspend fun SupabaseClient.upsertPaymentMethod(item: PaymentMethodItem, authToken: String): Result<Unit> = withContext(Dispatchers.IO) {
    val cfg = requireConfigured()
    if (cfg.isFailure) return@withContext Result.failure(cfg.exceptionOrNull()!!)
    try {
        val json = JSONObject().apply {
            put("id", item.id)
            put("artist_id", item.artistId)
            put("provider", item.provider.name)
            put("phone_number", item.phoneNumber)
            put("account_name", item.accountName)
            put("is_verified", item.isVerified)
            put("is_default", item.isDefault)
        }
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/payment_methods")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer ${userBearer(authToken)}")
            .addHeader("Prefer", "resolution=merge-duplicates")
            .addHeader("Content-Type", "application/json")
            .post(json.toString().toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.isSuccessful) Result.success(Unit)
            else Result.failure(Exception(parseSupabaseError(body, resp.code, "Payment method save failed")))
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}

suspend fun SupabaseClient.fetchUserReports(userId: String?, isAdmin: Boolean, authToken: String): Result<List<AdminReport>> = withContext(Dispatchers.IO) {
    val query = if (isAdmin) {
        "user_reports?select=*&order=created_at.desc"
    } else {
        "user_reports?user_id=eq.${userId.orEmpty()}&select=*&order=created_at.desc"
    }
    execGetArray(query, authToken).map { arr ->
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    AdminReport(
                        id = o.optString("id"),
                        trackId = o.optString("track_id"),
                        trackTitle = o.optString("track_title"),
                        artistName = o.optString("artist_name"),
                        reporterEmail = o.optString("reporter_email"),
                        reporterName = o.optString("reporter_name").ifBlank { "User" },
                        reportType = o.optString("report_type", "General Support"),
                        reason = o.optString("reason"),
                        details = o.optString("details"),
                        date = formatDateLabel(o.optString("created_at")),
                        isResolved = o.optBoolean("is_resolved", false)
                    )
                )
            }
        }
    }
}

suspend fun SupabaseClient.submitReportRemote(
    id: String,
    userId: String,
    reporterEmail: String,
    reporterName: String,
    reportType: String,
    trackId: String,
    trackTitle: String,
    artistName: String,
    reason: String,
    details: String,
    authToken: String
): Result<Unit> = withContext(Dispatchers.IO) {
    val cfg = requireConfigured()
    if (cfg.isFailure) return@withContext Result.failure(cfg.exceptionOrNull()!!)
    try {
        val json = JSONObject().apply {
            put("id", id)
            put("user_id", userId)
            put("reporter_email", reporterEmail)
            put("reporter_name", reporterName)
            put("report_type", reportType)
            put("track_id", trackId)
            put("track_title", trackTitle)
            put("artist_name", artistName)
            put("reason", reason)
            put("details", details)
            put("is_resolved", false)
        }
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/user_reports")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer ${userBearer(authToken)}")
            .addHeader("Content-Type", "application/json")
            .post(json.toString().toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.isSuccessful) Result.success(Unit)
            else Result.failure(Exception(parseSupabaseError(body, resp.code, "Report submission failed")))
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}

suspend fun SupabaseClient.resolveReportRemote(reportId: String, authToken: String): Result<Unit> = withContext(Dispatchers.IO) {
    val cfg = requireConfigured()
    if (cfg.isFailure) return@withContext Result.failure(cfg.exceptionOrNull()!!)
    try {
        val json = JSONObject().apply { put("is_resolved", true) }
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/user_reports?id=eq.$reportId")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer ${userBearer(authToken)}")
            .addHeader("Content-Type", "application/json")
            .patch(json.toString().toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().use { resp ->
            if (resp.isSuccessful) Result.success(Unit)
            else Result.failure(Exception(parseSupabaseError(resp.body?.string().orEmpty(), resp.code, "Resolve report failed")))
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}

suspend fun SupabaseClient.deleteReportRemote(reportId: String, authToken: String): Result<Unit> = withContext(Dispatchers.IO) {
    val cfg = requireConfigured()
    if (cfg.isFailure) return@withContext Result.failure(cfg.exceptionOrNull()!!)
    try {
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/user_reports?id=eq.$reportId")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer ${userBearer(authToken)}")
            .delete()
            .build()
        client.newCall(req).execute().use { resp ->
            if (resp.isSuccessful) Result.success(Unit)
            else Result.failure(Exception(parseSupabaseError(resp.body?.string().orEmpty(), resp.code, "Delete report failed")))
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}

suspend fun SupabaseClient.fetchNewsArticles(authToken: String? = null): Result<List<NewsArticle>> = withContext(Dispatchers.IO) {
    execGetArray("news_articles?select=*&order=created_at.desc", authToken).map { arr ->
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    NewsArticle(
                        id = o.optString("id"),
                        title = o.optString("title"),
                        summary = o.optString("summary"),
                        content = o.optString("content"),
                        category = o.optString("category", "Malawi Music"),
                        author = o.optString("author", "Zest Editorial"),
                        date = formatDateLabel(o.optString("created_at")),
                        imageUrl = o.optString("image_url").takeIf { it.isNotBlank() },
                        isLiveNews = o.optBoolean("is_live_news", false),
                        isSponsored = o.optBoolean("is_sponsored", false),
                        sponsorName = o.optString("sponsor_name").takeIf { it.isNotBlank() },
                        sponsorActionUrl = o.optString("sponsor_action_url").takeIf { it.isNotBlank() },
                        sponsorActionLabel = o.optString("sponsor_action_label").takeIf { it.isNotBlank() }
                    )
                )
            }
        }
    }
}

suspend fun SupabaseClient.publishNewsArticleRemote(article: NewsArticle, authToken: String): Result<Unit> = withContext(Dispatchers.IO) {
    val cfg = requireConfigured()
    if (cfg.isFailure) return@withContext Result.failure(cfg.exceptionOrNull()!!)
    try {
        val json = JSONObject().apply {
            put("id", article.id)
            put("title", article.title)
            put("summary", article.summary)
            put("content", article.content)
            put("category", article.category)
            put("author", article.author)
            if (!article.imageUrl.isNullOrBlank()) put("image_url", article.imageUrl)
            put("is_live_news", article.isLiveNews)
            put("is_sponsored", article.isSponsored)
            if (!article.sponsorName.isNullOrBlank()) put("sponsor_name", article.sponsorName)
            if (!article.sponsorActionUrl.isNullOrBlank()) put("sponsor_action_url", article.sponsorActionUrl)
            if (!article.sponsorActionLabel.isNullOrBlank()) put("sponsor_action_label", article.sponsorActionLabel)
        }
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/news_articles")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer ${userBearer(authToken)}")
            .addHeader("Prefer", "resolution=merge-duplicates")
            .addHeader("Content-Type", "application/json")
            .post(json.toString().toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.isSuccessful) Result.success(Unit)
            else Result.failure(Exception(parseSupabaseError(body, resp.code, "Publish news failed")))
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}

suspend fun SupabaseClient.deleteNewsArticleRemote(articleId: String, authToken: String): Result<Unit> = withContext(Dispatchers.IO) {
    val cfg = requireConfigured()
    if (cfg.isFailure) return@withContext Result.failure(cfg.exceptionOrNull()!!)
    try {
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/news_articles?id=eq.$articleId")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer ${userBearer(authToken)}")
            .delete()
            .build()
        client.newCall(req).execute().use { resp ->
            if (resp.isSuccessful) Result.success(Unit)
            else Result.failure(Exception(parseSupabaseError(resp.body?.string().orEmpty(), resp.code, "Delete news failed")))
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}

suspend fun SupabaseClient.fetchBrandSponsorships(authToken: String): Result<List<BrandSponsorship>> = withContext(Dispatchers.IO) {
    execGetArray("brand_sponsorships?select=*&order=created_at.desc", authToken).map { arr ->
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    BrandSponsorship(
                        id = o.optString("id"),
                        sponsorName = o.optString("sponsor_name"),
                        campaignTitle = o.optString("campaign_title"),
                        contractAmountMwk = o.optInt("contract_amount_mwk", 0),
                        status = o.optString("status", "ACTIVE"),
                        startDate = o.optString("start_date"),
                        endDate = o.optString("end_date")
                    )
                )
            }
        }
    }
}

suspend fun SupabaseClient.fetchAdCampaigns(authToken: String? = null): Result<List<AdCampaign>> = withContext(Dispatchers.IO) {
    execGetArray("ad_campaigns?select=*&order=created_at.desc", authToken).map { arr ->
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val isActive = o.optBoolean("is_active", true)
                add(
                    AdCampaign(
                        id = o.optString("id"),
                        title = o.optString("title"),
                        advertiserName = o.optString("advertiser_name"),
                        description = o.optString("description"),
                        ctaText = o.optString("action_label", "Learn More"),
                        ctaUrl = o.optString("target_url", "https://zestmedia.mw"),
                        placement = runCatching { AdPlacement.valueOf(o.optString("placement", "DISCOVER_BANNER").uppercase()) }
                            .getOrDefault(AdPlacement.DISCOVER_BANNER),
                        status = if (isActive) "ACTIVE" else "PAUSED",
                        cpmMwk = o.optDouble("cpm_mwk", 1200.0),
                        cpcMwk = o.optDouble("cpc_mwk", 25.0),
                        totalSpentMwk = o.optDouble("spent_mwk", 0.0),
                        createdAt = parseIsoTimestampMillis(o.optString("created_at"))
                    )
                )
            }
        }
    }
}

suspend fun SupabaseClient.upsertAdCampaignRemote(campaign: AdCampaign, authToken: String): Result<Unit> = withContext(Dispatchers.IO) {
    val cfg = requireConfigured()
    if (cfg.isFailure) return@withContext Result.failure(cfg.exceptionOrNull()!!)
    try {
        val json = JSONObject().apply {
            put("id", campaign.id)
            put("title", campaign.title)
            put("description", campaign.description)
            put("advertiser_name", campaign.advertiserName)
            put("placement", campaign.placement.name)
            put("action_label", campaign.ctaText)
            put("target_url", campaign.ctaUrl)
            put("cpm_mwk", campaign.cpmMwk)
            put("cpc_mwk", campaign.cpcMwk)
            put("spent_mwk", campaign.totalSpentMwk)
            put("is_active", campaign.isActive)
        }
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/ad_campaigns")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer ${userBearer(authToken)}")
            .addHeader("Prefer", "resolution=merge-duplicates")
            .addHeader("Content-Type", "application/json")
            .post(json.toString().toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.isSuccessful) Result.success(Unit)
            else Result.failure(Exception(parseSupabaseError(body, resp.code, "Ad campaign sync failed")))
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}

suspend fun SupabaseClient.recordAdEventRemote(
    campaignId: String,
    eventType: String,
    placement: String,
    userId: String?,
    revenueMwk: Double,
    authToken: String? = null
): Result<Unit> = withContext(Dispatchers.IO) {
    val cfg = requireConfigured()
    if (cfg.isFailure) return@withContext Result.failure(cfg.exceptionOrNull()!!)
    try {
        val json = JSONObject().apply {
            put("campaign_id", campaignId)
            put("event_type", eventType)
            put("placement", placement)
            if (!userId.isNullOrBlank()) put("user_id", userId)
            put("revenue_mwk", revenueMwk)
        }
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/ad_event_logs")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer ${userBearer(authToken)}")
            .addHeader("Content-Type", "application/json")
            .post(json.toString().toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().use { resp ->
            if (resp.isSuccessful) Result.success(Unit)
            else Result.failure(Exception(parseSupabaseError(resp.body?.string().orEmpty(), resp.code, "Ad event log failed")))
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}

suspend fun SupabaseClient.fetchPlatformWallet(authToken: String): Result<PlatformWallet?> = withContext(Dispatchers.IO) {
    execGetArray("platform_wallet?select=*&limit=1", authToken).map { arr ->
        if (arr.length() == 0) return@map null
        val o = arr.optJSONObject(0) ?: return@map null
        PlatformWallet(
            id = "platform_main",
            totalRevenueMwk = o.optDouble("total_revenue_mwk", 0.0),
            availableBalanceMwk = o.optDouble("available_balance_mwk", 0.0),
            pendingBalanceMwk = o.optDouble("pending_revenue_mwk", 0.0),
            totalWithdrawnMwk = o.optDouble("total_withdrawn_mwk", 0.0),
            totalImpressions = o.optLong("total_impressions", 0L),
            totalClicks = o.optLong("total_clicks", 0L),
            lastUpdated = parseIsoTimestampMillis(o.optString("updated_at"))
        )
    }
}

suspend fun SupabaseClient.fetchPlatformWithdrawals(authToken: String): Result<List<WithdrawalTransaction>> = withContext(Dispatchers.IO) {
    execGetArray("withdrawal_transactions?select=*&order=created_at.desc", authToken).map { arr ->
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    WithdrawalTransaction(
                        id = o.optString("id"),
                        walletType = "PLATFORM",
                        ownerId = o.optString("recipient_email"),
                        ownerName = o.optString("recipient_name"),
                        provider = runCatching { PayoutDestination.valueOf(o.optString("destination", "AIRTEL_MONEY").uppercase()) }
                            .getOrDefault(PayoutDestination.AIRTEL_MONEY),
                        phoneNumber = o.optString("phone_number"),
                        amountMwk = o.optDouble("amount_mwk", 0.0),
                        feeMwk = o.optDouble("fee_mwk", 0.0),
                        netAmountMwk = o.optDouble("net_payout_mwk", 0.0),
                        status = when (o.optString("status").uppercase()) {
                            "COMPLETED", "SUCCESSFUL" -> PayoutStatus.SUCCESSFUL
                            "PROCESSING" -> PayoutStatus.PROCESSING
                            "FAILED" -> PayoutStatus.FAILED
                            else -> PayoutStatus.PENDING
                        },
                        providerRef = o.optString("provider_reference"),
                        idempotencyKey = o.optString("idempotency_key"),
                        failureReason = o.optString("failure_reason").takeIf { it.isNotBlank() },
                        createdAt = parseIsoTimestampMillis(o.optString("created_at"))
                    )
                )
            }
        }
    }
}

suspend fun SupabaseClient.insertPlatformWithdrawalRecord(
    tx: WithdrawalTransaction,
    recipientEmail: String,
    authToken: String
): Result<Unit> = withContext(Dispatchers.IO) {
    val cfg = requireConfigured()
    if (cfg.isFailure) return@withContext Result.failure(cfg.exceptionOrNull()!!)
    try {
        val uuidId = runCatching { UUID.fromString(tx.id).toString() }.getOrElse { UUID.randomUUID().toString() }
        val dbStatus = when (tx.status) {
            PayoutStatus.SUCCESSFUL -> "COMPLETED"
            PayoutStatus.PROCESSING -> "PROCESSING"
            PayoutStatus.FAILED, PayoutStatus.REVERSED -> "FAILED"
            PayoutStatus.PENDING -> "PENDING"
        }
        val json = JSONObject().apply {
            put("id", uuidId)
            put("recipient_email", recipientEmail)
            put("recipient_name", tx.ownerName)
            put("destination", tx.provider.name)
            put("phone_number", tx.phoneNumber)
            put("amount_mwk", tx.amountMwk)
            put("fee_mwk", tx.feeMwk)
            put("net_payout_mwk", tx.netAmountMwk)
            put("status", dbStatus)
            put("provider_reference", tx.providerRef)
            put("idempotency_key", tx.idempotencyKey)
            if (!tx.failureReason.isNullOrBlank()) put("failure_reason", tx.failureReason)
        }
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/withdrawal_transactions")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer ${userBearer(authToken)}")
            .addHeader("Content-Type", "application/json")
            .post(json.toString().toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.isSuccessful) Result.success(Unit)
            else Result.failure(Exception(parseSupabaseError(body, resp.code, "Platform withdrawal record insert failed")))
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}
