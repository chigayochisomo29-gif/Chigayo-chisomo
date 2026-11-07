package com.example.data.local

import androidx.room.Entity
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
        lyrics = lyrics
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
            lyrics = song.lyrics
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
    val followersCount: Int = 12500,
    val monthlyListeners: Int = 45000,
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
    val status: String = "PENDING"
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
        status = runCatching { VerificationStatus.valueOf(status) }.getOrDefault(VerificationStatus.PENDING)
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
            status = model.status.name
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



