package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.Artist
import com.example.data.model.ArtistMessage
import com.example.data.model.MessageCategory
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
        coverUrl = coverUrl,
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
            coverUrl = song.coverUrl,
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

