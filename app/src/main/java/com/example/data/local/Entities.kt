package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.Artist
import com.example.data.model.ArtistMessage
import com.example.data.model.MessageCategory
import com.example.data.model.MonetizationApplication
import com.example.data.model.MonetizationStatus
import com.example.data.model.ArtistMonetizationRecord
import com.example.data.model.Song
import com.example.data.model.VerificationRequest
import com.example.data.model.VerificationStatus
import com.example.data.model.AdCampaign
import com.example.data.model.AdPlacement
import com.example.data.model.PlatformWallet
import com.example.data.model.WithdrawalTransaction
import com.example.data.model.PayoutDestination
import com.example.data.model.PayoutStatus
import com.example.data.model.SongComment
import com.example.data.model.Playlist
import com.example.data.model.ApprovalStatus
import com.example.data.model.PublicationStatus
import com.example.data.model.UploadJob
import com.example.data.model.UploadJobState
import com.example.data.model.UserNotification
import com.example.data.model.NewsArticle

@Entity(tableName = "cached_songs")
data class SongEntity(
    @PrimaryKey val id: String,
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
    val approvalStatus: String = ApprovalStatus.APPROVED.name,
    val publicationStatus: String = PublicationStatus.PUBLISHED.name,
    val contentHash: String = "",
    val cachedAt: Long = System.currentTimeMillis()
) {
    fun toSong(): Song = Song(
        id = id,
        title = title,
        artistId = artistId,
        artistName = artistName,
        albumId = albumId,
        coverUrl = coverUrl?.takeIf { it.isNotBlank() } ?: "https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4?w=600&q=80",
        audioUrl = audioUrl,
        durationSeconds = durationSeconds,
        playsCount = playsCount,
        likesCount = likesCount,
        isLiked = isLiked,
        isOfflineDownloaded = isOfflineDownloaded,
        localFilePath = localFilePath,
        genre = genre,
        releaseYear = releaseYear,
        approved = approved,
        isFeatured = isFeatured,
        lyrics = lyrics,
        audioBucket = audioBucket,
        audioObjectPath = audioObjectPath,
        artworkBucket = artworkBucket,
        artworkObjectPath = artworkObjectPath,
        fileSizeBytes = fileSizeBytes,
        artworkSizeBytes = artworkSizeBytes,
        audioFormat = audioFormat,
        uploadDate = uploadDate,
        approvalStatus = runCatching { ApprovalStatus.valueOf(approvalStatus) }.getOrDefault(if (approved) ApprovalStatus.APPROVED else ApprovalStatus.PENDING),
        publicationStatus = runCatching { PublicationStatus.valueOf(publicationStatus) }.getOrDefault(if (approved) PublicationStatus.PUBLISHED else PublicationStatus.UNPUBLISHED),
        contentHash = contentHash
    )

    companion object {
        fun fromSong(song: Song): SongEntity = SongEntity(
            id = song.id,
            title = song.title,
            artistId = song.artistId,
            artistName = song.artistName,
            albumId = song.albumId,
            coverUrl = song.effectiveCoverUrl,
            audioUrl = song.audioUrl,
            durationSeconds = song.durationSeconds,
            playsCount = song.playsCount,
            likesCount = song.likesCount,
            isLiked = song.isLiked,
            isOfflineDownloaded = song.isOfflineDownloaded,
            localFilePath = song.localFilePath,
            genre = song.genre,
            releaseYear = song.releaseYear,
            approved = song.approved,
            isFeatured = song.isFeatured,
            lyrics = song.lyrics,
            audioBucket = song.audioBucket,
            audioObjectPath = song.audioObjectPath,
            artworkBucket = song.artworkBucket,
            artworkObjectPath = song.artworkObjectPath,
            fileSizeBytes = song.fileSizeBytes,
            artworkSizeBytes = song.artworkSizeBytes,
            audioFormat = song.audioFormat,
            uploadDate = song.uploadDate,
            approvalStatus = song.approvalStatus.name,
            publicationStatus = song.publicationStatus.name,
            contentHash = song.contentHash
        )
    }
}

@Entity(tableName = "liked_songs", primaryKeys = ["songId", "userId"])
data class LikedSongEntity(
    val songId: String,
    val userId: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "offline_downloads")
data class OfflineDownloadEntity(
    @PrimaryKey val id: String,
    val songId: String,
    val title: String,
    val artistName: String,
    val coverUrl: String?,
    val localFilePath: String,
    val fileSizeMb: Float,
    val downloadedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_artists")
data class ArtistEntity(
    @PrimaryKey val id: String,
    val profileId: String,
    val artistName: String,
    val bio: String,
    val avatarUrl: String?,
    val bannerUrl: String?,
    val verified: Boolean = false,
    val followersCount: Int = 0,
    val monthlyListeners: Int = 0,
    val primaryGenre: String = "Afro-Pop",
    val topCity: String = "Blantyre",
    val isFeatured: Boolean = false
) {
    fun toArtist(): Artist = Artist(
        id = id,
        profileId = profileId,
        artistName = artistName,
        bio = bio,
        avatarUrl = avatarUrl,
        bannerUrl = bannerUrl,
        verified = verified,
        followersCount = followersCount,
        monthlyListeners = monthlyListeners,
        primaryGenre = primaryGenre,
        topCity = topCity,
        isFeatured = isFeatured
    )

    companion object {
        fun fromArtist(artist: Artist): ArtistEntity = ArtistEntity(
            id = artist.id,
            profileId = artist.profileId,
            artistName = artist.artistName,
            bio = artist.bio,
            avatarUrl = artist.avatarUrl,
            bannerUrl = artist.bannerUrl,
            verified = artist.verified,
            followersCount = artist.followersCount,
            monthlyListeners = artist.monthlyListeners,
            primaryGenre = artist.primaryGenre,
            topCity = artist.topCity,
            isFeatured = artist.isFeatured
        )
    }
}

@Entity(tableName = "verification_requests")
data class VerificationRequestEntity(
    @PrimaryKey val id: String,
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
    val status: String = "PENDING",
    val rejectionReason: String? = null,
    val reviewedByAdminId: String? = null,
    val reviewedAt: String? = null,
    val paychanguTxRef: String? = null
) {
    fun toModel(): VerificationRequest = VerificationRequest(
        id = id,
        userId = userId,
        artistName = artistName,
        email = email,
        paymentMethod = paymentMethod,
        senderPhone = senderPhone,
        senderName = senderName,
        transactionRef = transactionRef,
        amountKwk = amountKwk,
        proofNote = proofNote,
        submittedAt = submittedAt,
        status = runCatching { VerificationStatus.valueOf(status) }.getOrDefault(VerificationStatus.PENDING),
        rejectionReason = rejectionReason,
        reviewedByAdminId = reviewedByAdminId,
        reviewedAt = reviewedAt,
        paychanguTxRef = paychanguTxRef
    )

    companion object {
        fun fromModel(model: VerificationRequest): VerificationRequestEntity = VerificationRequestEntity(
            id = model.id,
            userId = model.userId,
            artistName = model.artistName,
            email = model.email,
            paymentMethod = model.paymentMethod,
            senderPhone = model.senderPhone,
            senderName = model.senderName,
            transactionRef = model.transactionRef,
            amountKwk = model.amountKwk,
            proofNote = model.proofNote,
            submittedAt = model.submittedAt,
            status = model.status.name,
            rejectionReason = model.rejectionReason,
            reviewedByAdminId = model.reviewedByAdminId,
            reviewedAt = model.reviewedAt,
            paychanguTxRef = model.paychanguTxRef
        )
    }
}

@Entity(tableName = "artist_messages")
data class ArtistMessageEntity(
    @PrimaryKey val id: String,
    val artistId: String,
    val artistName: String,
    val title: String,
    val content: String,
    val category: String,
    val metricHighlight: String?,
    val timestamp: Long = System.currentTimeMillis(),
    val isRead: Boolean = false,
    val sentByAdmin: Boolean = true
) {
    fun toModel(): ArtistMessage = ArtistMessage(
        id = id,
        artistId = artistId,
        artistName = artistName,
        title = title,
        content = content,
        category = runCatching { MessageCategory.valueOf(category) }.getOrDefault(MessageCategory.MILESTONE),
        metricHighlight = metricHighlight,
        timestamp = timestamp,
        isRead = isRead,
        sentByAdmin = sentByAdmin
    )

    companion object {
        fun fromModel(model: ArtistMessage): ArtistMessageEntity = ArtistMessageEntity(
            id = model.id,
            artistId = model.artistId,
            artistName = model.artistName,
            title = model.title,
            content = model.content,
            category = model.category.name,
            metricHighlight = model.metricHighlight,
            timestamp = model.timestamp,
            isRead = model.isRead,
            sentByAdmin = model.sentByAdmin
        )
    }
}

@Entity(tableName = "monetization_applications")
data class MonetizationApplicationEntity(
    @PrimaryKey val id: String,
    val artistId: String,
    val artistName: String,
    val artistEmail: String,
    val followersCount: Int,
    val totalListeners: Long,
    val primaryGenre: String = "Afro-Pop",
    val contactPhone: String,
    val mobileMoneyProvider: String,
    val nationalIdOrPassport: String = "",
    val statementNote: String = "",
    val status: String = "PENDING_REVIEW",
    val appliedAt: String = "Today",
    val reviewedAt: String? = null,
    val reviewedBy: String? = null,
    val adminNotes: String? = null
) {
    fun toModel(): MonetizationApplication = MonetizationApplication(
        id = id,
        artistId = artistId,
        artistName = artistName,
        artistEmail = artistEmail,
        followersCount = followersCount,
        totalListeners = totalListeners,
        primaryGenre = primaryGenre,
        contactPhone = contactPhone,
        mobileMoneyProvider = mobileMoneyProvider,
        nationalIdOrPassport = nationalIdOrPassport,
        statementNote = statementNote,
        status = runCatching { MonetizationStatus.valueOf(status) }.getOrDefault(MonetizationStatus.PENDING_REVIEW),
        appliedAt = appliedAt,
        reviewedAt = reviewedAt,
        reviewedBy = reviewedBy,
        adminNotes = adminNotes
    )

    companion object {
        fun fromModel(model: MonetizationApplication): MonetizationApplicationEntity = MonetizationApplicationEntity(
            id = model.id,
            artistId = model.artistId,
            artistName = model.artistName,
            artistEmail = model.artistEmail,
            followersCount = model.followersCount,
            totalListeners = model.totalListeners,
            primaryGenre = model.primaryGenre,
            contactPhone = model.contactPhone,
            mobileMoneyProvider = model.mobileMoneyProvider,
            nationalIdOrPassport = model.nationalIdOrPassport,
            statementNote = model.statementNote,
            status = model.status.name,
            appliedAt = model.appliedAt,
            reviewedAt = model.reviewedAt,
            reviewedBy = model.reviewedBy,
            adminNotes = model.adminNotes
        )
    }
}

@Entity(tableName = "artist_monetization")
data class ArtistMonetizationEntity(
    @PrimaryKey val artistId: String,
    val status: String = "NOT_ELIGIBLE",
    val isMonetized: Boolean = false,
    val followersCount: Int = 0,
    val totalListeners: Long = 0L,
    val approvedAt: String? = null,
    val approvedBy: String? = null,
    val suspendedAt: String? = null,
    val suspensionReason: String? = null,
    val totalEarningsMwk: Double = 0.0,
    val availableBalanceMwk: Double = 0.0,
    val totalWithdrawnMwk: Double = 0.0
) {
    fun toModel(history: List<MonetizationApplication> = emptyList()): ArtistMonetizationRecord = ArtistMonetizationRecord(
        artistId = artistId,
        status = runCatching { MonetizationStatus.valueOf(status) }.getOrDefault(MonetizationStatus.NOT_ELIGIBLE),
        isMonetized = isMonetized,
        followersCount = followersCount,
        totalListeners = totalListeners,
        approvedAt = approvedAt,
        approvedBy = approvedBy,
        suspendedAt = suspendedAt,
        suspensionReason = suspensionReason,
        totalEarningsMwk = totalEarningsMwk,
        availableBalanceMwk = availableBalanceMwk,
        totalWithdrawnMwk = totalWithdrawnMwk,
        applicationHistory = history
    )

    companion object {
        fun fromModel(model: ArtistMonetizationRecord): ArtistMonetizationEntity = ArtistMonetizationEntity(
            artistId = model.artistId,
            status = model.status.name,
            isMonetized = model.isMonetized,
            followersCount = model.followersCount,
            totalListeners = model.totalListeners,
            approvedAt = model.approvedAt,
            approvedBy = model.approvedBy,
            suspendedAt = model.suspendedAt,
            suspensionReason = model.suspensionReason,
            totalEarningsMwk = model.totalEarningsMwk,
            availableBalanceMwk = model.availableBalanceMwk,
            totalWithdrawnMwk = model.totalWithdrawnMwk
        )
    }
}

/**
 * Persists historical and periodic earnings data per creator in Room for charts and trends.
 */
@Entity(tableName = "creator_financial_records")
data class CreatorFinancialRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val artistId: String,
    val periodLabel: String, // e.g., "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun" or "Jan", "Feb"
    val streamsCount: Long,
    val grossEarningsMwk: Double,
    val netRoyaltyMwk: Double,
    val periodType: String = "WEEKLY", // "DAILY", "WEEKLY", "MONTHLY"
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Persists admin and creator withdrawals to Airtel Money & TNM Mpamba in Room.
 */
@Entity(tableName = "admin_withdrawal_logs")
data class AdminWithdrawalLogEntity(
    @PrimaryKey val id: String, // UUID
    val artistId: String,
    val artistName: String,
    val amountMwk: Double,
    val provider: String, // "Airtel Money" or "TNM Mpamba"
    val recipientPhone: String,
    val recipientName: String,
    val transactionRef: String,
    val processedBy: String = "Master Admin (chigayochisomo29@gmail.com)",
    val status: String = "COMPLETED", // "COMPLETED", "PENDING", "REJECTED"
    val notes: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Persists artist follows per listener in Room.
 */
@Entity(
    tableName = "artist_follows",
    indices = [Index(value = ["artistId", "userId"], unique = true)]
)
data class ArtistFollowEntity(
    @PrimaryKey val id: String, // "follow_${artistId}_${userId}"
    val artistId: String,
    val userId: String,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Advertising campaigns supporting banners, sponsored music, and promotions.
 */
@Entity(tableName = "ad_campaigns")
data class AdCampaignEntity(
    @PrimaryKey val id: String,
    val title: String,
    val advertiserName: String,
    val description: String,
    val ctaText: String = "Learn More",
    val ctaUrl: String = "https://zestmedia.mw",
    val bannerImageUrl: String = "",
    val placement: String, // "DISCOVER_BANNER", "SPONSORED_CARD", "FEED_INLINE", "PLAYER_BANNER"
    val status: String = "ACTIVE", // "ACTIVE", "PAUSED", "COMPLETED"
    val cpmMwk: Double = 1200.0,
    val cpcMwk: Double = 25.0,
    val totalImpressions: Long = 0,
    val validClicks: Long = 0,
    val totalSpentMwk: Double = 0.0,
    val isTestMode: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toModel(): AdCampaign = AdCampaign(
        id = id,
        title = title,
        advertiserName = advertiserName,
        description = description,
        ctaText = ctaText,
        ctaUrl = ctaUrl,
        bannerImageUrl = bannerImageUrl,
        placement = runCatching { AdPlacement.valueOf(placement) }.getOrDefault(AdPlacement.DISCOVER_BANNER),
        status = status,
        cpmMwk = cpmMwk,
        cpcMwk = cpcMwk,
        totalImpressions = totalImpressions,
        validClicks = validClicks,
        totalSpentMwk = totalSpentMwk,
        isTestMode = isTestMode,
        createdAt = createdAt
    )

    companion object {
        fun fromModel(model: AdCampaign): AdCampaignEntity = AdCampaignEntity(
            id = model.id,
            title = model.title,
            advertiserName = model.advertiserName,
            description = model.description,
            ctaText = model.ctaText,
            ctaUrl = model.ctaUrl,
            bannerImageUrl = model.bannerImageUrl,
            placement = model.placement.name,
            status = model.status,
            cpmMwk = model.cpmMwk,
            cpcMwk = model.cpcMwk,
            totalImpressions = model.totalImpressions,
            validClicks = model.validClicks,
            totalSpentMwk = model.totalSpentMwk,
            isTestMode = model.isTestMode,
            createdAt = model.createdAt
        )
    }
}

/**
 * Audit log of every impression and valid click for billing and analytics.
 */
@Entity(tableName = "ad_event_logs")
data class AdEventLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val campaignId: String,
    val eventType: String, // "IMPRESSION", "CLICK"
    val revenueMwk: Double,
    val userId: String = "anonymous",
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Main platform financial wallet storing verified platform ad and transaction revenue.
 */
@Entity(tableName = "platform_wallet")
data class PlatformWalletEntity(
    @PrimaryKey val id: String = "platform_main",
    val totalRevenueMwk: Double = 0.0,
    val availableBalanceMwk: Double = 0.0,
    val pendingBalanceMwk: Double = 0.0,
    val totalWithdrawnMwk: Double = 0.0,
    val totalImpressions: Long = 0,
    val totalClicks: Long = 0,
    val lastUpdated: Long = System.currentTimeMillis()
) {
    fun toModel(): PlatformWallet = PlatformWallet(
        id = id,
        totalRevenueMwk = totalRevenueMwk,
        availableBalanceMwk = availableBalanceMwk,
        pendingBalanceMwk = pendingBalanceMwk,
        totalWithdrawnMwk = totalWithdrawnMwk,
        totalImpressions = totalImpressions,
        totalClicks = totalClicks,
        lastUpdated = lastUpdated
    )
}

/**
 * Immutable ledger of Airtel Money and TNM Mpamba withdrawals.
 */
@Entity(tableName = "withdrawal_transactions")
data class WithdrawalTransactionEntity(
    @PrimaryKey val id: String, // UUID
    val walletType: String, // "PLATFORM" or "ARTIST"
    val ownerId: String,
    val ownerName: String,
    val provider: String, // "AIRTEL_MONEY" or "TNM_MPAMBA"
    val phoneNumber: String,
    val amountMwk: Double,
    val feeMwk: Double,
    val netAmountMwk: Double,
    val status: String, // "PENDING", "PROCESSING", "SUCCESSFUL", "FAILED", "REVERSED"
    val providerRef: String,
    val idempotencyKey: String,
    val notes: String = "",
    val failureReason: String? = null,
    val isSandboxMode: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
) {
    fun toModel(): WithdrawalTransaction = WithdrawalTransaction(
        id = id,
        walletType = walletType,
        ownerId = ownerId,
        ownerName = ownerName,
        provider = runCatching { PayoutDestination.valueOf(provider) }.getOrDefault(PayoutDestination.AIRTEL_MONEY),
        phoneNumber = phoneNumber,
        amountMwk = amountMwk,
        feeMwk = feeMwk,
        netAmountMwk = netAmountMwk,
        status = runCatching { PayoutStatus.valueOf(status) }.getOrDefault(PayoutStatus.SUCCESSFUL),
        providerRef = providerRef,
        idempotencyKey = idempotencyKey,
        notes = notes,
        failureReason = failureReason,
        isSandboxMode = isSandboxMode,
        createdAt = createdAt,
        completedAt = completedAt
    )
}

@Entity(
    tableName = "song_comments",
    indices = [Index(value = ["songId"])]
)
data class SongCommentEntity(
    @PrimaryKey val id: String,
    val songId: String,
    val userId: String,
    val userName: String,
    val text: String,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toModel(): SongComment = SongComment(
        id = id,
        songId = songId,
        userId = userId,
        userName = userName,
        text = text,
        createdAt = createdAt
    )
}

@Entity(
    tableName = "user_playlists",
    indices = [Index(value = ["userId"])]
)
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val description: String = "",
    val coverUrl: String? = null,
    val songCount: Int = 0,
    val isPublic: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toModel(): Playlist = Playlist(
        id = id,
        userId = userId,
        title = title,
        description = description,
        coverUrl = coverUrl,
        songCount = songCount,
        isPublic = isPublic,
        createdAt = createdAt
    )

    companion object {
        fun fromModel(model: Playlist): PlaylistEntity = PlaylistEntity(
            id = model.id,
            userId = model.userId,
            title = model.title,
            description = model.description,
            coverUrl = model.coverUrl,
            songCount = model.songCount,
            isPublic = model.isPublic,
            createdAt = model.createdAt
        )
    }
}

@Entity(
    tableName = "playlist_songs",
    primaryKeys = ["playlistId", "songId"],
    indices = [Index(value = ["playlistId"]), Index(value = ["songId"])]
)
data class PlaylistSongEntity(
    val playlistId: String,
    val songId: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "user_listening_history",
    indices = [Index(value = ["userId", "songId"]), Index(value = ["userId", "playedAt"])]
)
data class UserListeningHistoryEntity(
    @PrimaryKey val id: String, // "hist_${userId}_${songId}"
    val userId: String,
    val songId: String,
    val playedAt: Long = System.currentTimeMillis(),
    val songTitle: String = "",
    val artistId: String = "",
    val artistName: String = "",
    val coverUrl: String? = null,
    val audioUrl: String = "",
    val genre: String = "Afro-Pop",
    val durationSeconds: Int = 210,
    val playCount: Int = 1,
    val pendingRemoteSyncCount: Int = 0,
    val lastSyncedAt: Long = 0L
) {
    fun toFallbackSong(): Song = Song(
        id = songId,
        title = songTitle.ifBlank { "Cached Track" },
        artistId = artistId.ifBlank { "cached_artist" },
        artistName = artistName.ifBlank { "Malawian Artist" },
        coverUrl = coverUrl,
        audioUrl = audioUrl,
        durationSeconds = durationSeconds,
        genre = genre.ifBlank { "Afro-Pop" },
        approved = true
    )
}

@Entity(
    tableName = "upload_jobs",
    indices = [Index(value = ["artistId"]), Index(value = ["contentHash"])]
)
data class UploadJobEntity(
    @PrimaryKey val id: String,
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
    val state: String = UploadJobState.QUEUED.name,
    val progress: Float = 0f,
    val errorMessage: String? = null,
    val retryCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toModel(): UploadJob = UploadJob(
        id = id,
        songId = songId,
        artistId = artistId,
        artistName = artistName,
        title = title,
        genre = genre,
        releaseYear = releaseYear,
        lyrics = lyrics,
        stagedAudioPath = stagedAudioPath,
        stagedArtworkPath = stagedArtworkPath,
        audioBucket = audioBucket,
        audioObjectPath = audioObjectPath,
        artworkBucket = artworkBucket,
        artworkObjectPath = artworkObjectPath,
        fileSizeBytes = fileSizeBytes,
        artworkSizeBytes = artworkSizeBytes,
        audioFormat = audioFormat,
        durationSeconds = durationSeconds,
        contentHash = contentHash,
        state = runCatching { UploadJobState.valueOf(state) }.getOrDefault(UploadJobState.FAILED),
        progress = progress,
        errorMessage = errorMessage,
        retryCount = retryCount,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    companion object {
        fun fromModel(model: UploadJob): UploadJobEntity = UploadJobEntity(
            id = model.id,
            songId = model.songId,
            artistId = model.artistId,
            artistName = model.artistName,
            title = model.title,
            genre = model.genre,
            releaseYear = model.releaseYear,
            lyrics = model.lyrics,
            stagedAudioPath = model.stagedAudioPath,
            stagedArtworkPath = model.stagedArtworkPath,
            audioBucket = model.audioBucket,
            audioObjectPath = model.audioObjectPath,
            artworkBucket = model.artworkBucket,
            artworkObjectPath = model.artworkObjectPath,
            fileSizeBytes = model.fileSizeBytes,
            artworkSizeBytes = model.artworkSizeBytes,
            audioFormat = model.audioFormat,
            durationSeconds = model.durationSeconds,
            contentHash = model.contentHash,
            state = model.state.name,
            progress = model.progress,
            errorMessage = model.errorMessage,
            retryCount = model.retryCount,
            createdAt = model.createdAt,
            updatedAt = model.updatedAt
        )
    }
}

@Entity(
    tableName = "user_notifications",
    indices = [Index(value = ["userId"])]
)
data class UserNotificationEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val message: String,
    val type: String = "SYSTEM",
    val referenceId: String? = null,
    val isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toModel(): UserNotification = UserNotification(
        id = id,
        userId = userId,
        title = title,
        message = message,
        type = type,
        referenceId = referenceId,
        isRead = isRead,
        createdAt = createdAt
    )

    companion object {
        fun fromModel(model: UserNotification): UserNotificationEntity = UserNotificationEntity(
            id = model.id,
            userId = model.userId,
            title = model.title,
            message = model.message,
            type = model.type,
            referenceId = model.referenceId,
            isRead = model.isRead,
            createdAt = model.createdAt
        )
    }
}

@Entity(tableName = "cached_news_articles")
data class NewsArticleEntity(
    @PrimaryKey val id: String,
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
    val sponsorActionLabel: String? = null,
    val cachedAt: Long = System.currentTimeMillis()
) {
    fun toModel(): NewsArticle = NewsArticle(
        id = id,
        title = title,
        summary = summary,
        content = content,
        category = category,
        author = author,
        date = date,
        imageUrl = imageUrl,
        isLiveNews = isLiveNews,
        isSponsored = isSponsored,
        sponsorName = sponsorName,
        sponsorActionUrl = sponsorActionUrl,
        sponsorActionLabel = sponsorActionLabel
    )

    companion object {
        fun fromModel(model: NewsArticle): NewsArticleEntity = NewsArticleEntity(
            id = model.id,
            title = model.title,
            summary = model.summary,
            content = model.content,
            category = model.category,
            author = model.author,
            date = model.date,
            imageUrl = model.imageUrl,
            isLiveNews = model.isLiveNews,
            isSponsored = model.isSponsored,
            sponsorName = model.sponsorName,
            sponsorActionUrl = model.sponsorActionUrl,
            sponsorActionLabel = model.sponsorActionLabel
        )
    }
}
