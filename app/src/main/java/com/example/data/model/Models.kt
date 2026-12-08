package com.example.data.model

data class User(
    val id: String,
    val email: String,
    val fullName: String,
    val username: String = "",
    val avatarUrl: String? = null,
    val coverUrl: String? = null,
    val role: UserRole = UserRole.LISTENER,
    val bio: String = "",
    val authToken: String? = null,
    val isVerified: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    val isArtist: Boolean get() = role == UserRole.ARTIST
    val isAdmin: Boolean get() = role == UserRole.ADMIN
    val artistProfileId: String? get() = if (isArtist) id else null
}

data class VerificationRequest(
    val id: String,
    val userId: String,
    val artistName: String,
    val email: String,
    val paymentMethod: String,
    val senderPhone: String,
    val senderName: String,
    val transactionRef: String,
    val amountKwk: Int = 3000,
    val proofNote: String = "",
    val submittedAt: String,
    val status: VerificationStatus = VerificationStatus.PENDING,
    val rejectionReason: String? = null,
    val reviewedByAdminId: String? = null,
    val reviewedAt: String? = null,
    val paychanguTxRef: String? = null
)

enum class VerificationStatus {
    PENDING,
    APPROVED,
    REJECTED
}

enum class UserRole {
    LISTENER,
    ARTIST,
    ADMIN
}

enum class OtpFlowType {
    SIGNUP,
    LOGIN_UNCONFIRMED,
    PASSWORD_RESET
}

data class Artist(
    val id: String,
    val profileId: String = "",
    val artistName: String,
    val bio: String,
    val avatarUrl: String? = null,
    val bannerUrl: String? = null,
    val verified: Boolean = false,
    val followersCount: Int = 0,
    val monthlyListeners: Int = 0,
    val primaryGenre: String = "Afro-Pop",
    val topCity: String = "Blantyre",
    val isFollowed: Boolean = false,
    val isFeatured: Boolean = false
)

enum class ApprovalStatus {
    PENDING,
    APPROVED,
    REJECTED
}

enum class PublicationStatus {
    UNPUBLISHED,
    PUBLISHED,
    ARCHIVED
}

enum class UploadJobState(val label: String) {
    QUEUED("Queued"),
    VALIDATING("Validating Audio & Hash"),
    UPLOADING_ARTWORK("Uploading Cover Artwork"),
    UPLOADING_AUDIO("Uploading Audio File"),
    VERIFYING("Verifying Cloud Storage Object"),
    SAVING_METADATA("Saving Song Record"),
    COMPLETED("Uploaded & Verified"),
    FAILED("Upload Failed — Retry Available")
}

data class Song(
    val id: String,
    val title: String,
    val artistId: String,
    val artistName: String,
    val albumId: String? = null,
    val coverUrl: String? = null,
    val audioUrl: String,
    val durationSeconds: Int = 210,
    val playsCount: Long = 0,
    val likesCount: Int = 0,
    val isLiked: Boolean = false,
    val isOfflineDownloaded: Boolean = false,
    val localFilePath: String? = null,
    val genre: String = "Afro-Pop",
    val releaseYear: String = "2026",
    val approved: Boolean = true,
    val isFeatured: Boolean = false,
    val lyrics: String? = null,
    val audioBucket: String = "music",
    val audioObjectPath: String = "",
    val artworkBucket: String = "artwork",
    val artworkObjectPath: String = "",
    val fileSizeBytes: Long = 0L,
    val artworkSizeBytes: Long = 0L,
    val audioFormat: String = "mp3",
    val uploadDate: Long = System.currentTimeMillis(),
    val approvalStatus: ApprovalStatus = if (approved) ApprovalStatus.APPROVED else ApprovalStatus.PENDING,
    val publicationStatus: PublicationStatus = if (approved) PublicationStatus.PUBLISHED else PublicationStatus.UNPUBLISHED,
    val contentHash: String = ""
) {
    val effectiveCoverUrl: String
        get() = coverUrl?.takeIf { it.isNotBlank() }
            ?: "https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4?w=600&q=80"

    val tags: List<String>
        get() = listOf(genre, "Malawi", releaseYear)

    val createdAt: Long
        get() = uploadDate

    val isPublished: Boolean
        get() = approvalStatus == ApprovalStatus.APPROVED && publicationStatus == PublicationStatus.PUBLISHED

    val isCloudStored: Boolean
        get() = audioObjectPath.isNotBlank() && (audioBucket == "music" || audioBucket == "private-uploads")
}

data class PlayHistoryItem(
    val id: String,
    val song: Song,
    val playedAt: Long,
    val playCount: Int = 1,
    val isPendingSync: Boolean = false
)

data class UploadJob(
    val id: String,
    val songId: String,
    val artistId: String,
    val artistName: String,
    val title: String,
    val genre: String,
    val releaseYear: String = "2026",
    val lyrics: String? = null,
    val stagedAudioPath: String,
    val stagedArtworkPath: String?,
    val audioBucket: String,
    val audioObjectPath: String,
    val artworkBucket: String = "artwork",
    val artworkObjectPath: String = "",
    val fileSizeBytes: Long = 0L,
    val artworkSizeBytes: Long = 0L,
    val audioFormat: String = "mp3",
    val durationSeconds: Int = 0,
    val contentHash: String = "",
    val state: UploadJobState = UploadJobState.QUEUED,
    val progress: Float = 0f,
    val errorMessage: String? = null,
    val retryCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class StorageBucketStatus(
    val bucketName: String,
    val isPublic: Boolean,
    val existsRemotely: Boolean,
    val objectCount: Int,
    val totalBytes: Long,
    val statusNote: String
)

data class StorageObjectRecord(
    val bucket: String,
    val objectPath: String,
    val sizeBytes: Long,
    val mimeType: String = "",
    val updatedAt: String = ""
) {
    val fullKey: String get() = "$bucket/$objectPath"
}

data class ArtistStorageUsage(
    val artistId: String,
    val artistName: String,
    val songCount: Int,
    val audioBytes: Long,
    val artworkBytes: Long,
    val pendingApprovalCount: Int
) {
    val totalBytes: Long get() = audioBytes + artworkBytes
}

data class StorageDashboardSummary(
    val totalStorageUsedBytes: Long = 0L,
    val quotaBytes: Long = 1024L * 1024L * 1024L, // 1 GB Supabase Free Tier baseline
    val totalUploadedSongs: Int = 0,
    val publishedSongsCount: Int = 0,
    val pendingApprovalCount: Int = 0,
    val totalAudioStorageBytes: Long = 0L,
    val totalArtworkStorageBytes: Long = 0L,
    val totalProfileMediaBytes: Long = 0L,
    val failedUploadsCount: Int = 0,
    val orphanedFiles: List<StorageObjectRecord> = emptyList(),
    val bucketStatuses: List<StorageBucketStatus> = emptyList(),
    val artistUsages: List<ArtistStorageUsage> = emptyList(),
    val estimatedMonthlyCostUsd: Double = 0.0,
    val estimatedMonthlyCostMwk: Double = 0.0,
    val isRemoteSynced: Boolean = false,
    val lastAuditedAt: Long = System.currentTimeMillis()
) {
    val availableQuotaBytes: Long
        get() = (quotaBytes - totalStorageUsedBytes).coerceAtLeast(0L)

    val quotaUsageRatio: Float
        get() = if (quotaBytes > 0L) (totalStorageUsedBytes.toFloat() / quotaBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

object AudioStorageValidator {
    const val BUCKET_MUSIC = "music"
    const val BUCKET_ARTWORK = "artwork"
    const val BUCKET_ARTIST_PROFILES = "artist-profiles"
    const val BUCKET_PRIVATE_UPLOADS = "private-uploads"

    const val MAX_AUDIO_SIZE_BYTES = 100L * 1024L * 1024L // 100 MB
    const val MAX_ARTWORK_SIZE_BYTES = 10L * 1024L * 1024L // 10 MB
    const val BUNDLED_DEMO_COUNT = 11

    val SUPPORTED_AUDIO_EXTENSIONS = setOf("mp3", "wav", "m4a", "aac", "ogg", "flac")
    val SUPPORTED_ARTWORK_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp")

    fun resolveAudioExtension(fileNameOrMime: String?): String? {
        val lower = fileNameOrMime?.lowercase()?.trim().orEmpty()
        return when {
            lower.endsWith(".mp3") || lower == "audio/mpeg" || lower == "audio/mp3" -> "mp3"
            lower.endsWith(".wav") || lower == "audio/wav" || lower == "audio/x-wav" -> "wav"
            lower.endsWith(".m4a") || lower == "audio/mp4" || lower == "audio/m4a" || lower == "audio/x-m4a" -> "m4a"
            lower.endsWith(".aac") || lower == "audio/aac" -> "aac"
            lower.endsWith(".ogg") || lower == "audio/ogg" || lower == "application/ogg" -> "ogg"
            lower.endsWith(".flac") || lower == "audio/flac" || lower == "audio/x-flac" -> "flac"
            else -> null
        }
    }

    fun audioMimeTypeForExtension(ext: String): String = when (ext.lowercase()) {
        "mp3" -> "audio/mpeg"
        "wav" -> "audio/wav"
        "m4a" -> "audio/mp4"
        "aac" -> "audio/aac"
        "ogg" -> "audio/ogg"
        "flac" -> "audio/flac"
        else -> "audio/mpeg"
    }

    fun resolveArtworkExtension(fileNameOrMime: String?): String {
        val lower = fileNameOrMime?.lowercase()?.trim().orEmpty()
        return when {
            lower.endsWith(".png") || lower == "image/png" -> "png"
            lower.endsWith(".webp") || lower == "image/webp" -> "webp"
            else -> "jpg"
        }
    }

    fun sanitizePathSegment(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return cleaned.ifBlank { "unknown" }
    }

    fun buildAudioObjectPath(artistId: String, songId: String, ext: String): String {
        val safeArtist = sanitizePathSegment(artistId)
        val safeSong = sanitizePathSegment(songId)
        val safeExt = ext.lowercase().takeIf { it in SUPPORTED_AUDIO_EXTENSIONS } ?: "mp3"
        return "$safeArtist/$safeSong.$safeExt"
    }

    fun buildArtworkObjectPath(artistId: String, songId: String, ext: String = "jpg"): String {
        val safeArtist = sanitizePathSegment(artistId)
        val safeSong = sanitizePathSegment(songId)
        val safeExt = ext.lowercase().takeIf { it in SUPPORTED_ARTWORK_EXTENSIONS } ?: "jpg"
        return "$safeArtist/${safeSong}_cover.$safeExt"
    }

    fun buildProfileImageObjectPath(userId: String, kind: String, timestamp: Long, ext: String = "jpg"): String {
        val safeUser = sanitizePathSegment(userId)
        val safeKind = if (kind.equals("cover", ignoreCase = true)) "cover" else "avatar"
        val safeExt = ext.lowercase().takeIf { it in SUPPORTED_ARTWORK_EXTENSIONS } ?: "jpg"
        return "$safeUser/${safeKind}_$timestamp.$safeExt"
    }

    fun isBundledCatalogTrackId(songId: String): Boolean {
        if (!songId.startsWith("s_")) return false
        val num = songId.removePrefix("s_").toIntOrNull() ?: return false
        return num in 1..BUNDLED_DEMO_COUNT
    }

    fun calculateMonthlyCostUsd(totalBytes: Long, quotaBytes: Long = 1024L * 1024L * 1024L): Double {
        if (totalBytes <= quotaBytes) return 0.0
        val overageGb = (totalBytes - quotaBytes) / (1024.0 * 1024.0 * 1024.0)
        return overageGb * 0.021 // Supabase Storage overage $0.021 per GB/month
    }

    fun filterSafeOrphans(
        remoteObjects: List<StorageObjectRecord>,
        referencedFullKeys: Set<String>
    ): List<StorageObjectRecord> {
        return remoteObjects.filter { obj ->
            obj.fullKey !in referencedFullKeys && obj.objectPath !in referencedFullKeys
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return "%.1f KB".format(kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return "%.2f MB".format(mb)
        val gb = mb / 1024.0
        return "%.2f GB".format(gb)
    }
}

data class Album(
    val id: String,
    val title: String,
    val artistId: String,
    val artistName: String,
    val coverUrl: String? = null,
    val releaseYear: String = "2026",
    val trackCount: Int = 10,
    val genre: String = "Afro-Pop"
)

data class Playlist(
    val id: String,
    val userId: String,
    val title: String,
    val description: String = "",
    val coverUrl: String? = null,
    val songCount: Int = 0,
    val isPublic: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

data class DownloadItem(
    val id: String,
    val songId: String,
    val songTitle: String,
    val artistName: String,
    val coverUrl: String?,
    val localFilePath: String,
    val fileSizeMb: Float,
    val downloadedAt: Long = System.currentTimeMillis()
)

data class GenreItem(
    val id: String,
    val name: String,
    val accentHex: Long,
    val songCount: Int
)

data class AdminPlatformStats(
    val totalUsers: Int = 0,
    val totalArtists: Int = 0,
    val totalSongs: Int = 0,
    val totalStreams: Long = 0,
    val pendingApprovals: Int = 0,
    val totalVerificationsRevenueMwk: Int = 0
)

data class AdminUser(
    val id: String,
    val email: String,
    val fullName: String,
    val username: String,
    val role: UserRole,
    val isSuspended: Boolean = false,
    val joinedDate: String = "Jan 2026",
    val isVerified: Boolean = false
)

data class AdminReport(
    val id: String,
    val trackId: String = "",
    val trackTitle: String = "",
    val artistName: String = "",
    val reporterEmail: String = "",
    val reporterName: String = "User",
    val reportType: String = "Content & Copyright",
    val reason: String,
    val details: String = "",
    val date: String = "Today",
    val isResolved: Boolean = false
)

data class NewsArticle(
    val id: String,
    val title: String,
    val summary: String,
    val content: String,
    val category: String = "Malawi Music",
    val author: String = "Zest Editorial",
    val date: String = "Today",
    val imageUrl: String? = null,
    val isLiveNews: Boolean = false,
    val isSponsored: Boolean = false,
    val sponsorName: String? = null,
    val sponsorActionUrl: String? = null,
    val sponsorActionLabel: String? = null
)

data class BrandSponsorship(
    val id: String,
    val sponsorName: String,
    val campaignTitle: String,
    val contractAmountMwk: Int,
    val status: String = "ACTIVE",
    val startDate: String = "01 Nov 2026",
    val endDate: String = "30 Nov 2026"
)

enum class SleepTimerDuration(val minutes: Int, val label: String) {
    OFF(0, "Off"),
    MIN_15(15, "15 minutes"),
    MIN_30(30, "30 minutes"),
    MIN_45(45, "45 minutes"),
    MIN_60(60, "1 hour"),
    END_OF_TRACK(-1, "End of current track"),
    CUSTOM(-2, "Custom duration")
}

data class AdMobConfig(
    val appId: String = "ca-app-pub-1000215601760664~6465692106",
    val bannerAdUnitId: String = "ca-app-pub-1000215601760664/6465692106",
    val interstitialAdUnitId: String = "ca-app-pub-1000215601760664/6465692106",
    val isAdsEnabled: Boolean = true,
    val impressionsToday: Int = 0,
    val estimatedEarningsMwk: Int = 0,
    val sponsorshipRevenueMwk: Int = 0,
    val safeAdFilterStrict: Boolean = true,
    val maxAdContentRating: String = "G",
    val blockedSensualCategories: List<String> = listOf("Adult & Suggestive", "Sensual Content", "Dating & Romance", "Gambling & Betting")
)

data class MalawiSoundscapeCity(
    val cityName: String,
    val streamPercentage: Int,
    val topGenre: String
)

data class WeeklyStreamPoint(
    val day: String,
    val streamCount: Int
)

data class InsightSummary(
    val totalStreams: Long = 0,
    val totalMinutesListened: Long = 0,
    val favoriteGenre: String = "Afro-Pop",
    val topArtistName: String = "None",
    val estimatedEarningsMwK: String = "MK 0",
    val topCities: List<MalawiSoundscapeCity> = emptyList(),
    val weeklyTrends: List<WeeklyStreamPoint> = emptyList()
)

data class ArtistMessage(
    val id: String,
    val artistId: String,
    val artistName: String,
    val title: String,
    val content: String,
    val category: MessageCategory = MessageCategory.MILESTONE,
    val metricHighlight: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val isRead: Boolean = false,
    val sentByAdmin: Boolean = true
)

enum class MessageCategory {
    MILESTONE,      // e.g. "10,000 streams milestone reached"
    CITY_TREND,     // e.g. "Gaining popularity in Blantyre"
    GROWTH,         // e.g. "+25% monthly listeners increase"
    ENGAGEMENT,     // e.g. "Increased attention this week"
    ADVISORY,       // e.g. "Performance advisory & promotion tips"
    EXECUTIVE       // Direct notes from the Master Admin
}

data class ArtistPaymentSettings(
    val airtelMoneyPhone: String = "",
    val tnmMpambaPhone: String = "",
    val availableBalanceMwk: Long = 0L,
    val pendingWithdrawalsMwk: Long = 0L
)

data class ArtistPrivacySettings(
    val isProfilePublic: Boolean = true,
    val notifyStreamMilestones: Boolean = true,
    val notifyRoyaltyPayouts: Boolean = true
)

data class UserNotification(
    val id: String,
    val userId: String,
    val title: String,
    val message: String,
    val type: String = "SYSTEM",
    val referenceId: String? = null,
    val isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

data class ListenerSettings(
    val audioQuality: String = "High (320 kbps)",
    val crossfadeSeconds: Int = 3,
    val isAutoplayEnabled: Boolean = true,
    val isDownloadWifiOnly: Boolean = true,
    val isPrivateSession: Boolean = false,
    val isShareListeningActivity: Boolean = true,
    val notifyNewReleases: Boolean = true,
    val notifyWeeklyCharts: Boolean = true,
    val isVipSubscriptionActive: Boolean = false
)

data class ArtistWallet(
    val artistId: String,
    val availableBalance: Double = 0.0,
    val pendingBalance: Double = 0.0,
    val lifetimeEarnings: Double = 0.0,
    val totalWithdrawn: Double = 0.0,
    val currency: String = "MWK",
    val isFrozen: Boolean = false,
    val lastReconciledAt: String = "Today"
)

enum class PayoutMethod(val title: String, val network: String, val prefixHint: String) {
    AIRTEL_MONEY("Airtel Money", "Airtel Malawi", "099 or 098"),
    TNM_MPAMBA("TNM Mpamba", "TNM Malawi", "088 or 031")
}

data class PaymentMethodItem(
    val id: String,
    val artistId: String,
    val provider: PayoutMethod,
    val phoneNumber: String,
    val accountName: String,
    val isVerified: Boolean = false,
    val isDefault: Boolean = false,
    val verifiedAt: String? = null
)

data class RoyaltyTransaction(
    val id: String,
    val artistId: String,
    val songId: String,
    val songTitle: String,
    val streamCount: Long,
    val ratePerStream: Double = 3.50,
    val grossAmountMwk: Double,
    val netRoyaltyMwk: Double,
    val periodLabel: String = "Current Cycle",
    val date: String = "Today"
)

enum class WithdrawalStatus {
    PENDING,
    APPROVED,
    PROCESSING,
    COMPLETED,
    REJECTED,
    FAILED
}

data class WithdrawalRequest(
    val id: String,
    val artistId: String,
    val artistName: String,
    val amount: Double,
    val paymentMethod: PayoutMethod,
    val phoneNumber: String,
    val accountHolderName: String,
    val status: WithdrawalStatus = WithdrawalStatus.PENDING,
    val referenceId: String,
    val idempotencyKey: String,
    val adminNotes: String? = null,
    val failureReason: String? = null,
    val retryEligible: Boolean = false,
    val requestedAt: String = "Today",
    val processedAt: String? = null
)

data class PayoutTransactionRecord(
    val id: String,
    val withdrawalId: String,
    val provider: PayoutMethod,
    val externalReference: String,
    val amount: Double,
    val status: String,
    val gatewayMode: String = "SANDBOX",
    val rawResponseSummary: String,
    val timestamp: String = "Today"
)

data class PayoutEngineConfig(
    val royaltyRatePerStream: Double = 3.50, // MWK 3.50 per valid verified stream
    val minWithdrawalMwk: Double = 2000.0,
    val gatewayMode: String = "SANDBOX", // "SANDBOX" (Certified Testnet) or "PRODUCTION" (Live B2C)
    val airtelDisbursementsEnabled: Boolean = true,
    val tnmMpambaDisbursementsEnabled: Boolean = true,
    val autoDisburseApprovedUnderMwk: Double = 50000.0,
    val requireAdminApprovalAboveMwk: Double = 100000.0
)

const val MIN_MONETIZATION_FOLLOWERS = 20_000
const val MIN_MONETIZATION_LISTENERS = 800_000L

enum class MonetizationStatus(val label: String) {
    NOT_ELIGIBLE("Not Eligible"),
    ELIGIBLE("Eligible to Apply"),
    PENDING_REVIEW("Under Admin Review"),
    APPROVED("Approved & Monetized"),
    REJECTED("Application Declined"),
    SUSPENDED("Monetization Suspended")
}

data class MonetizationApplication(
    val id: String,
    val artistId: String,
    val artistName: String,
    val artistEmail: String,
    val followersCount: Int,
    val totalListeners: Long,
    val primaryGenre: String = "Afro-Pop",
    val contactPhone: String,
    val mobileMoneyProvider: String, // AIRTEL_MONEY or TNM_MPAMBA
    val nationalIdOrPassport: String = "",
    val statementNote: String = "",
    val status: MonetizationStatus = MonetizationStatus.PENDING_REVIEW,
    val appliedAt: String = "Today",
    val reviewedAt: String? = null,
    val reviewedBy: String? = null,
    val adminNotes: String? = null
)

data class ArtistMonetizationRecord(
    val artistId: String,
    val status: MonetizationStatus = MonetizationStatus.NOT_ELIGIBLE,
    val isMonetized: Boolean = false,
    val followersCount: Int = 0,
    val totalListeners: Long = 0L,
    val approvedAt: String? = null,
    val approvedBy: String? = null,
    val suspendedAt: String? = null,
    val suspensionReason: String? = null,
    val totalEarningsMwk: Double = 0.0,
    val availableBalanceMwk: Double = 0.0,
    val totalWithdrawnMwk: Double = 0.0,
    val applicationHistory: List<MonetizationApplication> = emptyList()
) {
    val isEligibleToApply: Boolean
        get() = followersCount >= MIN_MONETIZATION_FOLLOWERS && totalListeners >= MIN_MONETIZATION_LISTENERS
}

data class MonetizationAuditAction(
    val id: String,
    val applicationId: String?,
    val artistId: String,
    val artistName: String,
    val actionType: String,
    val performedBy: String,
    val notes: String = "",
    val timestamp: String = "Today"
)

enum class AdPlacement(val title: String) {
    DISCOVER_BANNER("Discover Banner"),
    SPONSORED_CARD("Sponsored Music Card"),
    FEED_INLINE("Feed Inline"),
    PLAYER_BANNER("Player Bottom Banner")
}

data class AdCampaign(
    val id: String,
    val title: String,
    val advertiserName: String,
    val description: String,
    val ctaText: String = "Learn More",
    val ctaUrl: String = "https://zestmedia.mw",
    val bannerImageUrl: String = "",
    val placement: AdPlacement = AdPlacement.DISCOVER_BANNER,
    val status: String = "ACTIVE",
    val cpmMwk: Double = 1200.0,
    val cpcMwk: Double = 25.0,
    val totalImpressions: Long = 0,
    val validClicks: Long = 0,
    val totalSpentMwk: Double = 0.0,
    val isTestMode: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
) {
    val isActive: Boolean
        get() = status.equals("ACTIVE", ignoreCase = true)

    val actionLabel: String
        get() = ctaText
}

data class PlatformWallet(
    val id: String = "platform_main",
    val totalRevenueMwk: Double = 0.0,
    val availableBalanceMwk: Double = 0.0,
    val pendingBalanceMwk: Double = 0.0,
    val totalWithdrawnMwk: Double = 0.0,
    val totalImpressions: Long = 0,
    val totalClicks: Long = 0,
    val lastUpdated: Long = System.currentTimeMillis()
)

enum class PayoutDestination(val displayName: String, val prefixes: List<String>) {
    AIRTEL_MONEY("Airtel Money Malawi", listOf("099", "098")),
    TNM_MPAMBA("TNM Mpamba", listOf("088", "031"))
}

enum class PayoutStatus(val label: String) {
    PENDING("Pending"),
    PROCESSING("Processing"),
    SUCCESSFUL("Successful"),
    FAILED("Failed"),
    REVERSED("Reversed")
}

data class WithdrawalTransaction(
    val id: String,
    val walletType: String, // "PLATFORM" or "ARTIST"
    val ownerId: String,
    val ownerName: String,
    val provider: PayoutDestination,
    val phoneNumber: String,
    val amountMwk: Double,
    val feeMwk: Double,
    val netAmountMwk: Double,
    val status: PayoutStatus = PayoutStatus.SUCCESSFUL,
    val providerRef: String,
    val idempotencyKey: String,
    val notes: String = "",
    val failureReason: String? = null,
    val isSandboxMode: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
)

data class SongComment(
    val id: String,
    val songId: String,
    val userId: String,
    val userName: String,
    val text: String,
    val createdAt: Long = System.currentTimeMillis()
)

enum class AudioModEffect(val label: String, val speed: Float, val pitch: Float) {
    NORMAL("Normal", 1.0f, 1.0f),
    SLOWED("Slowed & Reverb", 0.85f, 0.85f),
    SPED_UP("Sped Up", 1.25f, 1.15f),
    NIGHTCORE("Nightcore", 1.35f, 1.3f)
}
