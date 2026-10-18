package com.example.data.model

data class User(
    val id: String,
    val email: String,
    val fullName: String,
    val username: String = "",
    val avatarUrl: String? = null,
    val role: UserRole = UserRole.LISTENER,
    val bio: String = "",
    val authToken: String? = null,
    val isVerified: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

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
    val status: VerificationStatus = VerificationStatus.PENDING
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

class EmailNotConfirmedException(
    val email: String,
    message: String = "Email not confirmed. Please enter the verification code sent to your email."
) : Exception(message)

data class Artist(
    val id: String,
    val profileId: String,
    val artistName: String,
    val bio: String,
    val avatarUrl: String? = null,
    val bannerUrl: String? = null,
    val verified: Boolean = false,
    val followersCount: Int = 12500,
    val monthlyListeners: Int = 45000,
    val primaryGenre: String = "Afro-Pop",
    val topCity: String = "Blantyre",
    val isFollowed: Boolean = false,
    val isFeatured: Boolean = false
)

data class Song(
    val id: String,
    val title: String,
    val artistId: String,
    val artistName: String,
    val albumId: String? = null,
    val albumTitle: String? = null,
    val coverUrl: String? = null,
    val audioUrl: String? = null,
    val durationSec: Int = 214,
    val genre: String = "Afro-Pop",
    val releaseDate: String = "2026",
    val playCount: Long = 18450,
    val likesCount: Int = 3420,
    val isLiked: Boolean = false,
    val isDownloaded: Boolean = false,
    val localFilePath: String? = null,
    val fileSizeMb: Float = 5.2f,
    val approved: Boolean = true,
    val isFeatured: Boolean = false,
    val lyrics: String? = null
)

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
    val totalUsers: Int = 8940,
    val totalArtists: Int = 342,
    val totalSongs: Int = 1280,
    val totalStreams: Long = 428900,
    val pendingApprovals: Int = 4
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
    val trackId: String,
    val trackTitle: String,
    val artistName: String,
    val reporterEmail: String,
    val reason: String,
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
    val imageUrl: String? = null
)
