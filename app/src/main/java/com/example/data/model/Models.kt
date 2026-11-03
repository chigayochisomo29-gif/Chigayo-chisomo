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

data class Artist(
    val id: String,
    val profileId: String = "",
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
    val coverUrl: String? = null,
    val audioUrl: String,
    val durationSeconds: Int = 210,
    val playsCount: Long = 18450,
    val likesCount: Int = 1420,
    val isLiked: Boolean = false,
    val isOfflineDownloaded: Boolean = false,
    val localFilePath: String? = null,
    val genre: String = "Afro-Pop",
    val releaseYear: String = "2026",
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
    val pendingApprovals: Int = 4,
    val totalVerificationsRevenueMwk: Int = 78000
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
    val appId: String = "ca-app-pub-3940256099942544~3347511713",
    val bannerAdUnitId: String = "ca-app-pub-3940256099942544/6300978111",
    val interstitialAdUnitId: String = "ca-app-pub-3940256099942544/1033173712",
    val isAdsEnabled: Boolean = true,
    val impressionsToday: Int = 1420,
    val estimatedEarningsMwk: Int = 24500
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
    val totalStreams: Long = 48210,
    val totalMinutesListened: Long = 168735,
    val favoriteGenre: String = "Afro-Pop",
    val topArtistName: String = "Driemo",
    val estimatedEarningsMwK: String = "MK 142,500",
    val topCities: List<MalawiSoundscapeCity> = listOf(
        MalawiSoundscapeCity("Lilongwe", 46, "Afro-Pop & Gospel"),
        MalawiSoundscapeCity("Blantyre", 38, "Dancehall & Hip-Hop"),
        MalawiSoundscapeCity("Mzuzu", 11, "Traditional & Acoustic"),
        MalawiSoundscapeCity("Zomba", 5, "Urban R&B")
    ),
    val weeklyTrends: List<WeeklyStreamPoint> = listOf(
        WeeklyStreamPoint("Mon", 4200),
        WeeklyStreamPoint("Tue", 5100),
        WeeklyStreamPoint("Wed", 6800),
        WeeklyStreamPoint("Thu", 5900),
        WeeklyStreamPoint("Fri", 9400),
        WeeklyStreamPoint("Sat", 11200),
        WeeklyStreamPoint("Sun", 8600)
    )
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

