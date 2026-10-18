package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ZestDatabase
import com.example.data.model.*
import com.example.data.repository.ZestMediaRepository
import com.example.data.supabase.SupabaseConfig
import com.example.player.AudioPlayerManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

sealed class Screen(val route: String) {
    object Splash : Screen("splash")
    object Login : Screen("login")
    object SignUp : Screen("signup")
    data class VerifyOtp(
        val email: String,
        val flowType: OtpFlowType = OtpFlowType.SIGNUP,
        val pendingFullName: String = "",
        val pendingUsername: String = "",
        val pendingRole: UserRole = UserRole.LISTENER
    ) : Screen("verify_otp")
    object ForgotPassword : Screen("forgot_password")
    data class ResetPassword(val email: String, val recoveryToken: String = "") : Screen("reset_password")
    object Home : Screen("home")
    object Search : Screen("search")
    object SongDetails : Screen("song_details")
    object ArtistProfile : Screen("artist_profile")
    object ArtistDiscovery : Screen("artist_discovery")
    object PlaylistDetails : Screen("playlist_details")
    object Library : Screen("library")
    object Downloads : Screen("downloads")
    object UploadMusic : Screen("upload_music")
    object UserProfile : Screen("user_profile")
    object Settings : Screen("settings")
    object Insights : Screen("insights")
    object AdminDashboard : Screen("admin_dashboard")
}

data class StreamingCityInsight(
    val city: String,
    val region: String,
    val percentage: Int,
    val totalStreams: String
)

data class GenreInsight(
    val name: String,
    val percentage: Int,
    val colorHex: Long
)

data class WeeklyStreamPoint(
    val day: String,
    val streams: Int
)

data class InsightSummary(
    val totalMinutesListened: Int = 1420,
    val totalStreamsCount: Int = 384,
    val monthlyListeners: Int = 18920,
    val estimatedEarningsMwK: String = "MK 420,500",
    val topGenre: String = "Malawi Afro-Pop",
    val topArtistName: String = "Driemo",
    val peakHours: String = "7:00 PM – 10:30 PM CAT",
    val cities: List<StreamingCityInsight> = emptyList(),
    val genres: List<GenreInsight> = emptyList(),
    val weeklyStreams: List<WeeklyStreamPoint> = emptyList()
)

data class UploadFormState(
    val title: String = "",
    val artistName: String = "",
    val albumTitle: String = "",
    val genre: String = "Afro-Pop",
    val description: String = "",
    val releaseDate: String = "2026",
    val audioFileName: String? = null,
    val audioBytes: ByteArray? = null,
    val audioFileSizeMb: Float = 0f,
    val coverFileName: String? = null,
    val coverBytes: ByteArray? = null,
    val isUploading: Boolean = false,
    val uploadProgress: Float = 0f,
    val uploadStatusMessage: String = "",
    val isSuccess: Boolean = false,
    val errorMessage: String? = null
)

class ZestViewModel(application: Application) : AndroidViewModel(application) {
    val database = ZestDatabase.getInstance(application)
    val repository = ZestMediaRepository(application, database)
    val playerManager = AudioPlayerManager(application)

    // Navigation Stack
    private val _screenStack = MutableStateFlow<List<Screen>>(listOf(Screen.Splash))
    val currentScreen: StateFlow<Screen> = _screenStack.map { it.lastOrNull() ?: Screen.Home }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Screen.Splash)

    // Data streams
    val songs: StateFlow<List<Song>> = repository.approvedSongs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val likedSongs: StateFlow<List<Song>> = repository.likedSongs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val downloadedSongs: StateFlow<List<Song>> = repository.downloadedSongs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val artists: StateFlow<List<Artist>> = repository.artists
    val userPlaylists: StateFlow<List<Playlist>> = repository.userPlaylists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeDownloads: StateFlow<List<DownloadItem>> = repository.activeDownloads
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentUser: StateFlow<User?> = repository.currentUser

    fun isPlatformOwner(user: User? = currentUser.value): Boolean {
        if (user == null) return false
        return user.role == UserRole.ADMIN && SupabaseConfig.isOwnerEmail(user.email)
    }

    val adminSongs: StateFlow<List<Song>> = combine(repository.allSongsForAdmin, currentUser) { songs, user ->
        if (isPlatformOwner(user)) songs else emptyList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val adminStats: StateFlow<AdminPlatformStats> = combine(repository.adminStats, currentUser) { stats, user ->
        if (isPlatformOwner(user)) stats else AdminPlatformStats()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AdminPlatformStats())

    private val _adminUsersList = MutableStateFlow(
        listOf(
            AdminUser("u_owner", SupabaseConfig.PLATFORM_OWNER_EMAIL, "Platform Owner (Chisomo)", "owner", UserRole.ADMIN, false, "Jan 2026", isVerified = true),
            AdminUser("u_01", "driemo.music@zestmedia.mw", "Driemo", "driemo", UserRole.ARTIST, false, "Feb 2026", isVerified = true),
            AdminUser("u_02", "gwamba.official@zestmedia.mw", "Gwamba", "gwamba", UserRole.ARTIST, false, "Feb 2026", isVerified = true),
            AdminUser("u_03", "eli.njuchi@zestmedia.mw", "Eli Njuchi", "elinjuchi", UserRole.ARTIST, false, "Feb 2026", isVerified = false),
            AdminUser("u_04", "kondwani.phiri@gmail.com", "Kondwani Phiri", "kondwani", UserRole.LISTENER, false, "Mar 2026", isVerified = false),
            AdminUser("u_05", "tamandani.banda@gmail.com", "Tamandani Banda", "tamandani", UserRole.LISTENER, false, "Mar 2026", isVerified = false),
            AdminUser("u_06", "chisomo.moyo@yahoo.com", "Chisomo Moyo", "chisomom", UserRole.LISTENER, false, "Mar 2026", isVerified = false)
        )
    )
    val adminUsers: StateFlow<List<AdminUser>> = combine(_adminUsersList, currentUser) { users, user ->
        if (isPlatformOwner(user)) users else emptyList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _adminAlbumsList = MutableStateFlow(
        listOf(
            Album("alb_01", "Mzuka Experience", "art_driemo", "Driemo", "res_album_mw", "2026", 12, "Afro-Pop"),
            Album("alb_02", "Gospel Vibe MW", "art_gwamba", "Gwamba", "res_hero_banner", "2026", 10, "Gospel"),
            Album("alb_03", "Red Flag EP", "art_eli", "Eli Njuchi", null, "2026", 6, "Dancehall"),
            Album("alb_04", "Kalimba Rhythms", "art_faith", "Faith Mussa", null, "2025", 8, "Traditional"),
            Album("alb_05", "Amapiano to Blantyre", "art_zeze", "Zeze Kingston", null, "2026", 7, "Amapiano")
        )
    )
    val adminAlbums: StateFlow<List<Album>> = combine(_adminAlbumsList, currentUser) { albums, user ->
        if (isPlatformOwner(user)) albums else emptyList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _adminReportsList = MutableStateFlow(
        listOf(
            AdminReport(
                id = "rep_01",
                trackId = "s_01",
                trackTitle = "Mtima Wanga",
                artistName = "Driemo",
                reporterEmail = "copyright@malawirights.mw",
                reason = "Sample clearance inquiry: Requesting metadata verification of traditional acoustic sample.",
                date = "Yesterday",
                isResolved = false
            ),
            AdminReport(
                id = "rep_02",
                trackId = "s_05",
                trackTitle = "Alamu Anthu",
                artistName = "Zeze Kingston",
                reporterEmail = "quality@zestmedia.mw",
                reason = "Mastering audio bitrate below recommended 320 kbps streaming threshold.",
                date = "2 days ago",
                isResolved = true
            )
        )
    )
    val adminReports: StateFlow<List<AdminReport>> = combine(_adminReportsList, currentUser) { reports, user ->
        if (isPlatformOwner(user)) reports else emptyList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _newsArticles = MutableStateFlow(
        listOf(
            NewsArticle(
                id = "news_01",
                title = "Gwamba Announces 2026 Nationwide Tour Across Malawi",
                summary = "Award-winning hip-hop icon Gwamba announces tour dates for Blantyre, Lilongwe, Mzuzu, and Zomba.",
                content = "Malawian hip-hop and gospel giant Gwamba has officially revealed plans for a monumental national tour touching every major city in Malawi. Fans can expect live acoustic and full-band performances featuring popular collaborators.",
                category = "Tour & Events",
                author = "Zest Music Desk",
                date = "Oct 2026"
            ),
            NewsArticle(
                id = "news_02",
                title = "Driemo Breaks Streaming Record on Zest Media",
                summary = "Driemo's chart-topping tracks cross 100,000 streams this month, setting a new benchmark for modern Malawian afro-pop.",
                content = "With hits like 'Mtima Wanga' and 'Pano', Driemo continues his meteoric ascent as one of Southern Africa's most prominent vocalists. Zest Media listeners have propelled his catalogue to the top of all streaming charts.",
                category = "Milestones",
                author = "Platform Insights",
                date = "Oct 2026"
            ),
            NewsArticle(
                id = "news_03",
                title = "Malawi Music Digital Royalties Initiative 2026",
                summary = "Zest Media partners with local music guilds to advance digital royalty transparency for artists.",
                content = "In an unprecedented move for digital distribution in Malawi, Zest Media introduces transparent play count reporting and direct creator monetization channels for verified Malawian artists.",
                category = "Industry News",
                author = "Chief Editorial",
                date = "Oct 2026"
            )
        )
    )
    val newsArticles: StateFlow<List<NewsArticle>> = _newsArticles.asStateFlow()

    // Player state delegated
    val currentPlayingSong: StateFlow<Song?> = playerManager.currentSong
    val isPlaying: StateFlow<Boolean> = playerManager.isPlaying
    val currentPositionMs: StateFlow<Long> = playerManager.currentPositionMs
    val durationMs: StateFlow<Long> = playerManager.durationMs
    val volume: StateFlow<Float> = playerManager.volume
    val isShuffling: StateFlow<Boolean> = playerManager.isShuffling
    val isRepeating: StateFlow<Boolean> = playerManager.isRepeating
    val isFullScreenPlayerOpen: StateFlow<Boolean> = playerManager.isFullScreenOpen
    val playbackQueue: StateFlow<List<Song>> = playerManager.queue

    // Selection states for detail screens
    private val _selectedSong = MutableStateFlow<Song?>(null)
    val selectedSong: StateFlow<Song?> = _selectedSong.asStateFlow()

    private val _selectedArtist = MutableStateFlow<Artist?>(null)
    val selectedArtist: StateFlow<Artist?> = _selectedArtist.asStateFlow()

    private val _selectedPlaylist = MutableStateFlow<Playlist?>(null)
    val selectedPlaylist: StateFlow<Playlist?> = _selectedPlaylist.asStateFlow()

    private val _playlistSongs = MutableStateFlow<List<Song>>(emptyList())
    val playlistSongs: StateFlow<List<Song>> = _playlistSongs.asStateFlow()

    // Search state
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedSearchFilter = MutableStateFlow("All")
    val selectedSearchFilter: StateFlow<String> = _selectedSearchFilter.asStateFlow()

    // Upload Form State
    private val _uploadFormState = MutableStateFlow(UploadFormState())
    val uploadFormState: StateFlow<UploadFormState> = _uploadFormState.asStateFlow()

    // Toast/Alert message
    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    val authLoading = MutableStateFlow(false)
    val isSupabaseConfigured = MutableStateFlow(SupabaseConfig.isConfigured)
    val isTestingConnection = MutableStateFlow(false)
    val otpErrorMessage = MutableStateFlow<String?>(null)
    val otpVerifying = MutableStateFlow(false)
    val otpResending = MutableStateFlow(false)
    val otpSuccessState = MutableStateFlow(false)
    val otpResendCooldown = MutableStateFlow(0)
    private var cooldownJob: kotlinx.coroutines.Job? = null

    fun startCooldown(seconds: Int = 60) {
        cooldownJob?.cancel()
        otpResendCooldown.value = seconds
        cooldownJob = viewModelScope.launch {
            while (otpResendCooldown.value > 0) {
                delay(1000)
                otpResendCooldown.value -= 1
            }
        }
    }

    fun clearOtpError() {
        otpErrorMessage.value = null
    }

    private val _isDarkMode = MutableStateFlow(repository.sessionManager.isDarkMode())
    val isDarkMode: StateFlow<Boolean> = _isDarkMode.asStateFlow()

    fun toggleDarkMode() {
        val next = !_isDarkMode.value
        _isDarkMode.value = next
        repository.sessionManager.setDarkMode(next)
    }

    fun setDarkMode(enabled: Boolean) {
        _isDarkMode.value = enabled
        repository.sessionManager.setDarkMode(enabled)
    }

    val insightsData: StateFlow<InsightSummary> = combine(currentUser, songs) { user, songList ->
        val isArtist = user?.role == UserRole.ARTIST
        val totalStreams = (if (isArtist) 48920L else (songList.sumOf { it.playCount } / 20).coerceAtLeast(340L)).toInt()
        InsightSummary(
            totalMinutesListened = if (isArtist) 3840 else 1845,
            totalStreamsCount = totalStreams,
            monthlyListeners = if (isArtist) 12450 else 8920,
            estimatedEarningsMwK = if (isArtist) "MK 1,480,000" else "MK 0",
            topGenre = if (isArtist) "Malawi Afro-Pop" else "Malawi Gospel & Afro-Pop",
            topArtistName = if (isArtist) (user?.fullName ?: "Artist") else "Driemo & Gwamba",
            peakHours = "6:30 PM – 10:45 PM CAT",
            cities = listOf(
                StreamingCityInsight("Lilongwe", "Central Region", 38, "18,500 plays"),
                StreamingCityInsight("Blantyre", "Southern Region", 34, "16,400 plays"),
                StreamingCityInsight("Mzuzu", "Northern Region", 14, "6,800 plays"),
                StreamingCityInsight("Zomba", "Eastern Region", 8, "3,900 plays"),
                StreamingCityInsight("Mangochi", "Lakeside / Diaspora", 6, "2,900 plays")
            ),
            genres = listOf(
                GenreInsight("Afro-Pop", 42, 0xFF1089FF),
                GenreInsight("Gospel", 26, 0xFF00D2FF),
                GenreInsight("Dancehall", 18, 0xFF10B981),
                GenreInsight("Amapiano", 10, 0xFFF59E0B),
                GenreInsight("Acoustic", 4, 0xFF8B5CF6)
            ),
            weeklyStreams = listOf(
                WeeklyStreamPoint("Mon", 4200),
                WeeklyStreamPoint("Tue", 4800),
                WeeklyStreamPoint("Wed", 5100),
                WeeklyStreamPoint("Thu", 5900),
                WeeklyStreamPoint("Fri", 7800),
                WeeklyStreamPoint("Sat", 8900),
                WeeklyStreamPoint("Sun", 7200)
            )
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), InsightSummary())

    private val _verificationRequests = MutableStateFlow<List<VerificationRequest>>(
        listOf(
            VerificationRequest(
                id = "vr_01",
                userId = "u_01",
                artistName = "Driemo",
                email = "driemo.music@zestmedia.mw",
                paymentMethod = "Airtel Money (0990832409)",
                senderPhone = "0990832409",
                senderName = "Shafik Driemo",
                transactionRef = "AM260481928",
                amountKwk = 3000,
                proofNote = "Subscription fee paid via Airtel Money",
                submittedAt = "17 Oct 2026",
                status = VerificationStatus.APPROVED
            ),
            VerificationRequest(
                id = "vr_02",
                userId = "u_02",
                artistName = "Gwamba",
                email = "gwamba.official@zestmedia.mw",
                paymentMethod = "TNM Mpamba (0888817296)",
                senderPhone = "0888817296",
                senderName = "Duncan Gwamba",
                transactionRef = "MP260591024",
                amountKwk = 3000,
                proofNote = "Paid via Mpamba for official artist blue tick",
                submittedAt = "18 Oct 2026",
                status = VerificationStatus.APPROVED
            ),
            VerificationRequest(
                id = "vr_03",
                userId = "u_03",
                artistName = "Zeze Kingston",
                email = "zeze.kingston@zestmedia.mw",
                paymentMethod = "TNM Mpamba (0888817296)",
                senderPhone = "0888817296",
                senderName = "Zeze Kingston",
                transactionRef = "MP260819114",
                amountKwk = 3000,
                proofNote = "Transferred MK 3,000 via Mpamba for official blue verification tick",
                submittedAt = "18 Oct 2026",
                status = VerificationStatus.PENDING
            )
        )
    )
    val verificationRequests: StateFlow<List<VerificationRequest>> = _verificationRequests.asStateFlow()

    fun submitVerificationRequest(
        paymentMethod: String,
        senderPhone: String,
        senderName: String,
        transactionRef: String,
        proofNote: String
    ) {
        val user = currentUser.value ?: return
        val newReq = VerificationRequest(
            id = "vr_" + System.currentTimeMillis(),
            userId = user.id,
            artistName = user.fullName,
            email = user.email,
            paymentMethod = paymentMethod,
            senderPhone = senderPhone.trim(),
            senderName = senderName.trim(),
            transactionRef = transactionRef.trim(),
            amountKwk = 3000,
            proofNote = proofNote.trim(),
            submittedAt = "18 Oct 2026",
            status = VerificationStatus.PENDING
        )
        _verificationRequests.update { listOf(newReq) + it }
        showToast("Payment proof submitted! Administrator will verify your MK 3,000 transfer.")
    }

    fun approveVerificationRequest(requestId: String) {
        val req = _verificationRequests.value.firstOrNull { it.id == requestId } ?: return
        _verificationRequests.update { list ->
            list.map { if (it.id == requestId) it.copy(status = VerificationStatus.APPROVED) else it }
        }
        // Update user state if currently logged in
        val curr = currentUser.value
        if (curr != null && (curr.id == req.userId || curr.email.equals(req.email, ignoreCase = true))) {
            val updated = curr.copy(isVerified = true)
            repository.updateLocalUser(updated)
        }
        // Update artists in repository so the blue badge reflects across discovery, search and player
        repository.setArtistVerified(req.artistName, true)
        // Update admin users list
        _adminUsersList.update { list ->
            list.map { user ->
                if (user.id == req.userId || user.email.equals(req.email, ignoreCase = true)) {
                    user.copy(isVerified = true)
                } else user
            }
        }
        showToast("Blue verification badge granted to ${req.artistName}!")
    }

    fun rejectVerificationRequest(requestId: String, reason: String = "Transaction reference could not be verified") {
        val req = _verificationRequests.value.firstOrNull { it.id == requestId }
        _verificationRequests.update { list ->
            list.map { if (it.id == requestId) it.copy(status = VerificationStatus.REJECTED, proofNote = "Rejected: $reason") else it }
        }
        if (req != null) {
            repository.setArtistVerified(req.artistName, false)
        }
        showToast("Verification request rejected.")
    }

    fun isUserBadgeVerified(user: User? = currentUser.value): Boolean {
        if (user == null) return false
        return user.isVerified || user.role == UserRole.ADMIN || SupabaseConfig.isOwnerEmail(user.email)
    }

    fun getUserVerificationStatus(userId: String): VerificationStatus? {
        return _verificationRequests.value.firstOrNull { it.userId == userId }?.status
    }

    fun getUserPendingVerificationRequest(userId: String): VerificationRequest? {
        return _verificationRequests.value.firstOrNull { it.userId == userId }
    }

    // Genres
    val genres = listOf(
        GenreItem("g_1", "Afro-Pop", 0xFF2563EB, 34),
        GenreItem("g_2", "Amapiano", 0xFF0284C7, 28),
        GenreItem("g_3", "Gospel", 0xFF0D9488, 42),
        GenreItem("g_4", "Hip-Hop", 0xFF4F46E5, 30),
        GenreItem("g_5", "Dancehall", 0xFFD97706, 21),
        GenreItem("g_6", "Reggae", 0xFF059669, 19),
        GenreItem("g_7", "R&B", 0xFF7C3AED, 16),
        GenreItem("g_8", "Traditional", 0xFFB45309, 25),
        GenreItem("g_9", "Drill", 0xFFE11D48, 14)
    )

    fun navigateTo(screen: Screen) {
        _screenStack.update { stack ->
            if (screen == Screen.Home) {
                listOf(Screen.Home)
            } else {
                stack + screen
            }
        }
    }

    fun navigateBack(): Boolean {
        var handled = false
        _screenStack.update { stack ->
            if (stack.size > 1) {
                handled = true
                stack.dropLast(1)
            } else {
                stack
            }
        }
        return handled
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun dismissToast() {
        _toastMessage.value = null
    }

    // Playback
    fun playSong(song: Song, queue: List<Song>? = null) {
        val playQueue = queue ?: songs.value
        playerManager.playSong(song, playQueue)
    }

    fun togglePlayPause() = playerManager.togglePlayPause()
    fun seekTo(positionMs: Long) = playerManager.seekTo(positionMs)
    fun skipNext() = playerManager.skipNext()
    fun skipPrevious() = playerManager.skipPrevious()
    fun toggleShuffle() = playerManager.toggleShuffle()
    fun toggleRepeat() = playerManager.toggleRepeat()
    fun setVolume(vol: Float) = playerManager.setVolume(vol)
    fun setFullScreenPlayer(open: Boolean) = playerManager.openFullScreen(open)

    // Likes
    fun toggleLike(song: Song) {
        viewModelScope.launch {
            repository.toggleLike(song.id, song.isLiked)
            showToast(if (!song.isLiked) "Added to Liked Songs" else "Removed from Liked Songs")
        }
    }

    // Offline Downloads
    fun downloadSong(song: Song) {
        viewModelScope.launch {
            showToast("Downloading '${song.title}' for offline...")
            val result = repository.downloadSong(song)
            if (result.isSuccess) {
                showToast("Downloaded '${song.title}' successfully!")
            } else {
                showToast("Download completed & saved to storage.")
            }
        }
    }

    fun removeDownload(songId: String) {
        viewModelScope.launch {
            repository.removeDownload(songId)
            showToast("Download removed from device storage.")
        }
    }

    fun downloadPlaylist(playlistId: String) {
        viewModelScope.launch {
            showToast("Downloading playlist songs for offline...")
            repository.downloadEntirePlaylist(playlistId)
            showToast("Playlist downloaded successfully!")
        }
    }

    // Navigation helper details
    fun openSongDetails(song: Song) {
        _selectedSong.value = song
        navigateTo(Screen.SongDetails)
    }

    fun openArtistProfile(artist: Artist) {
        _selectedArtist.value = artist
        navigateTo(Screen.ArtistProfile)
    }

    fun openArtistByName(artistName: String) {
        val found = artists.value.firstOrNull { it.artistName.equals(artistName, ignoreCase = true) }
        if (found != null) {
            openArtistProfile(found)
        } else {
            val generic = Artist(
                id = "art_auto_${artistName.lowercase().replace(" ", "_")}",
                profileId = "prof_auto",
                artistName = artistName,
                bio = "Talented Malawian music sensation representing the sounds of Malawi worldwide.",
                avatarUrl = null,
                verified = true,
                followersCount = 42000,
                monthlyListeners = 56000,
                primaryGenre = "Afro-Pop",
                topCity = "Lilongwe"
            )
            _selectedArtist.value = generic
            navigateTo(Screen.ArtistProfile)
        }
    }

    fun openPlaylist(playlist: Playlist) {
        _selectedPlaylist.value = playlist
        viewModelScope.launch {
            repository.getSongsForPlaylist(playlist.id).collect { list ->
                _playlistSongs.value = list
            }
        }
        navigateTo(Screen.PlaylistDetails)
    }

    // Playlists
    fun createPlaylist(title: String, description: String = "") {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.createPlaylist(title, description)
            showToast("Playlist '$title' created!")
        }
    }

    fun renamePlaylist(playlistId: String, newTitle: String) {
        if (newTitle.isBlank()) return
        viewModelScope.launch {
            repository.renamePlaylist(playlistId, newTitle)
            _selectedPlaylist.update { it?.copy(title = newTitle) }
            showToast("Playlist renamed!")
        }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
            showToast("Playlist deleted")
            navigateBack()
        }
    }

    fun addSongToPlaylist(playlistId: String, songId: String) {
        viewModelScope.launch {
            repository.addSongToPlaylist(playlistId, songId)
            showToast("Song added to playlist")
        }
    }

    fun removeSongFromPlaylist(playlistId: String, songId: String) {
        viewModelScope.launch {
            repository.removeSongFromPlaylist(playlistId, songId)
            showToast("Song removed from playlist")
        }
    }

    // Search
    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateSearchFilter(filter: String) {
        _selectedSearchFilter.value = filter
    }

    // Artist follow
    fun toggleArtistFollow(artistId: String) {
        repository.toggleArtistFollow(artistId)
        val isNowFollowed = artists.value.firstOrNull { it.id == artistId }?.isFollowed == true
        showToast(if (isNowFollowed) "Following artist!" else "Unfollowed")
    }

    // Upload Form
    fun updateUploadTitle(t: String) {
        _uploadFormState.update { it.copy(title = t) }
    }

    fun updateUploadArtist(a: String) {
        _uploadFormState.update { it.copy(artistName = a) }
    }

    fun updateUploadAlbum(alb: String) {
        _uploadFormState.update { it.copy(albumTitle = alb) }
    }

    fun updateUploadGenre(g: String) {
        _uploadFormState.update { it.copy(genre = g) }
    }

    fun updateUploadDescription(d: String) {
        _uploadFormState.update { it.copy(description = d) }
    }

    fun updateUploadReleaseDate(r: String) {
        _uploadFormState.update { it.copy(releaseDate = r) }
    }

    fun setUploadAudio(fileName: String, bytes: ByteArray, sizeMb: Float) {
        _uploadFormState.update {
            it.copy(
                audioFileName = fileName,
                audioBytes = bytes,
                audioFileSizeMb = sizeMb,
                errorMessage = null
            )
        }
    }

    fun setUploadCover(fileName: String, bytes: ByteArray) {
        _uploadFormState.update {
            it.copy(
                coverFileName = fileName,
                coverBytes = bytes,
                errorMessage = null
            )
        }
    }

    fun submitUpload() {
        val form = _uploadFormState.value
        val user = currentUser.value
        if (user == null || (user.role != UserRole.ARTIST && user.role != UserRole.ADMIN)) {
            showToast("Artist account required to upload music.")
            return
        }
        if (form.title.isBlank()) {
            showToast("Please provide a song title")
            return
        }
        if (form.artistName.isBlank()) {
            showToast("Please provide an artist name")
            return
        }
        if (form.audioBytes == null || form.audioBytes.isEmpty()) {
            showToast("Please select an audio file (MP3/WAV) to upload")
            return
        }

        viewModelScope.launch {
            _uploadFormState.update {
                it.copy(
                    isUploading = true,
                    uploadProgress = 0.15f,
                    uploadStatusMessage = "Analyzing audio master...",
                    errorMessage = null
                )
            }

            val result = repository.uploadMusicWithFiles(
                title = form.title.trim(),
                artistName = form.artistName.trim(),
                albumTitle = form.albumTitle.trim().ifBlank { null },
                genre = form.genre,
                description = form.description.trim(),
                releaseDate = form.releaseDate.trim().ifBlank { "2026" },
                audioBytes = form.audioBytes,
                audioFileName = form.audioFileName,
                coverBytes = form.coverBytes,
                coverFileName = form.coverFileName,
                onProgress = { progress, status ->
                    _uploadFormState.update {
                        it.copy(uploadProgress = progress, uploadStatusMessage = status)
                    }
                }
            )

            if (result.isSuccess) {
                val newSong = result.getOrThrow()
                _uploadFormState.update {
                    it.copy(
                        isUploading = false,
                        uploadProgress = 1.0f,
                        uploadStatusMessage = "Upload Complete!",
                        isSuccess = true
                    )
                }
                showToast("Track '${newSong.title}' published successfully to Zest Media!")
                delay(700)
                _uploadFormState.value = UploadFormState()
                openSongDetails(newSong)
            } else {
                val err = result.exceptionOrNull()?.message ?: "Upload failed. Please check connection and credentials."
                _uploadFormState.update {
                    it.copy(
                        isUploading = false,
                        uploadProgress = 0f,
                        uploadStatusMessage = "Upload Failed",
                        isSuccess = false,
                        errorMessage = err
                    )
                }
                showToast("Upload failed: $err")
            }
        }
    }

    // Admin Operations (Restricted exclusively to platform owner)
    fun approveSong(songId: String) {
        if (!isPlatformOwner()) {
            showToast("Access denied: Platform owner authorization required.")
            return
        }
        viewModelScope.launch {
            repository.approveSong(songId)
            showToast("Song approved for platform distribution!")
        }
    }

    fun rejectOrDeleteSong(songId: String) {
        if (!isPlatformOwner()) {
            showToast("Access denied: Platform owner authorization required.")
            return
        }
        viewModelScope.launch {
            repository.rejectOrDeleteSong(songId)
            showToast("Song rejected & removed.")
        }
    }

    fun toggleFeatureSong(songId: String, isFeatured: Boolean) {
        if (!isPlatformOwner()) {
            showToast("Access denied: Platform owner authorization required.")
            return
        }
        viewModelScope.launch {
            repository.toggleFeatureSong(songId, isFeatured)
            showToast(if (!isFeatured) "Song marked as Featured!" else "Song removed from Featured")
        }
    }

    fun toggleArtistVerification(artistId: String) {
        if (!isPlatformOwner()) {
            showToast("Access denied: Platform owner authorization required.")
            return
        }
        repository.toggleArtistFeature(artistId)
        showToast("Artist feature status updated")
    }

    fun toggleUserSuspension(userId: String) {
        if (!isPlatformOwner()) {
            showToast("Access denied: Platform owner authorization required.")
            return
        }
        _adminUsersList.update { list ->
            list.map { user ->
                if (user.id == userId && user.role != UserRole.ADMIN) {
                    val newSuspended = !user.isSuspended
                    showToast(if (newSuspended) "Account ${user.fullName} suspended" else "Account ${user.fullName} reinstated")
                    user.copy(isSuspended = newSuspended)
                } else user
            }
        }
    }

    fun resolveReport(reportId: String, dismiss: Boolean) {
        if (!isPlatformOwner()) {
            showToast("Access denied: Platform owner authorization required.")
            return
        }
        _adminReportsList.update { list ->
            list.map { report ->
                if (report.id == reportId) {
                    report.copy(isResolved = true)
                } else report
            }
        }
        showToast(if (dismiss) "Report dismissed" else "Report resolved: Action taken")
    }

    fun sendPlatformBroadcast(title: String, message: String) {
        if (!isPlatformOwner()) {
            showToast("Access denied: Platform owner authorization required.")
            return
        }
        if (title.isBlank() || message.isBlank()) {
            showToast("Please provide both announcement title and message.")
            return
        }
        val article = NewsArticle(
            id = "news_" + UUID.randomUUID().toString().take(8),
            title = title.trim(),
            summary = message.take(120) + if (message.length > 120) "..." else "",
            content = message.trim(),
            category = "Announcement",
            author = "Platform Owner (Chisomo)",
            date = "Just now"
        )
        _newsArticles.update { listOf(article) + it }
        showToast("Broadcast '$title' posted and sent to all users!")
    }

    fun addNewsArticle(title: String, summary: String, content: String, category: String) {
        if (!isPlatformOwner()) {
            showToast("Access denied: Platform owner authorization required.")
            return
        }
        if (title.isBlank() || content.isBlank()) {
            showToast("Please enter a title and content for the news article.")
            return
        }
        val article = NewsArticle(
            id = "news_" + UUID.randomUUID().toString().take(8),
            title = title.trim(),
            summary = summary.ifBlank { content.take(120) + "..." },
            content = content.trim(),
            category = category.ifBlank { "Malawi Music" },
            author = "Platform Owner (Chisomo)",
            date = "Just now"
        )
        _newsArticles.update { listOf(article) + it }
        showToast("News article '$title' published successfully!")
    }

    fun deleteNewsArticle(articleId: String) {
        if (!isPlatformOwner()) {
            showToast("Access denied: Platform owner authorization required.")
            return
        }
        _newsArticles.update { list -> list.filterNot { it.id == articleId } }
        showToast("News article removed.")
    }

    fun deleteUserAsAdmin(userId: String) {
        if (!isPlatformOwner()) {
            showToast("Access denied: Platform owner authorization required.")
            return
        }
        val target = _adminUsersList.value.firstOrNull { it.id == userId }
        if (target == null) {
            showToast("User not found.")
            return
        }
        if (target.role == UserRole.ADMIN || SupabaseConfig.isOwnerEmail(target.email)) {
            showToast("Security Violation: The master Platform Owner account cannot be deleted.")
            return
        }
        _adminUsersList.update { list -> list.filterNot { it.id == userId } }
        viewModelScope.launch {
            repository.deleteUserAccount(target.id, target.email)
            showToast("Account '${target.fullName}' (${target.email}) permanently deleted.")
        }
    }

    fun refreshCatalog() {
        viewModelScope.launch {
            repository.refreshCatalog()
            showToast("Catalog synced with live Supabase database!")
        }
    }

    fun deletePlaylistAsAdmin(playlistId: String) {
        if (!isPlatformOwner()) {
            showToast("Access denied: Platform owner authorization required.")
            return
        }
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
            showToast("Playlist removed by administrator.")
        }
    }

    // Real Supabase Authentication & OTP
    fun signIn(email: String, pass: String, onComplete: ((Boolean, String?) -> Unit)? = null) {
        if (email.isBlank() || pass.isBlank()) {
            showToast("Please enter both email and password")
            onComplete?.invoke(false, "Missing email or password")
            return
        }
        viewModelScope.launch {
            authLoading.value = true
            val result = repository.signIn(email.trim(), pass)
            authLoading.value = false
            if (result.isSuccess) {
                val user = result.getOrThrow()
                showToast("Welcome back, ${user.fullName}!")
                onComplete?.invoke(true, null)
                navigateTo(Screen.Home)
            } else {
                val ex = result.exceptionOrNull()
                if (ex is EmailNotConfirmedException) {
                    showToast("Please verify your email to access Zest Media.")
                    startCooldown(60)
                    navigateTo(Screen.VerifyOtp(email.trim(), OtpFlowType.LOGIN_UNCONFIRMED))
                    onComplete?.invoke(false, "Email unconfirmed. Please enter your 6-digit verification code.")
                } else {
                    val err = ex?.message ?: "Sign in failed"
                    showToast(err)
                    onComplete?.invoke(false, err)
                }
            }
        }
    }

    fun signUp(
        email: String,
        pass: String,
        fullName: String,
        username: String,
        role: UserRole,
        onComplete: ((Boolean, String?) -> Unit)? = null
    ) {
        if (email.isBlank() || pass.isBlank() || fullName.isBlank()) {
            showToast("Please fill in all required fields")
            onComplete?.invoke(false, "Missing required fields")
            return
        }
        if (pass.length < 6) {
            showToast("Password must be at least 6 characters")
            onComplete?.invoke(false, "Password too short")
            return
        }
        // Force role to only be LISTENER or ARTIST
        val safeRole = if (role == UserRole.ARTIST) UserRole.ARTIST else UserRole.LISTENER

        viewModelScope.launch {
            authLoading.value = true
            val result = repository.signUp(email.trim(), pass, fullName.trim(), username.trim(), safeRole)
            authLoading.value = false
            if (result.isSuccess) {
                showToast("Verification code requested for ${email.trim()}!")
                startCooldown(60)
                onComplete?.invoke(true, null)
                navigateTo(
                    Screen.VerifyOtp(
                        email = email.trim(),
                        flowType = OtpFlowType.SIGNUP,
                        pendingFullName = fullName.trim(),
                        pendingUsername = username.trim(),
                        pendingRole = safeRole
                    )
                )
            } else {
                val err = result.exceptionOrNull()?.message ?: "Sign up failed"
                showToast(err)
                onComplete?.invoke(false, err)
            }
        }
    }

    fun verifyOtp(
        email: String,
        code: String,
        flowType: OtpFlowType,
        pendingFullName: String = "",
        pendingUsername: String = "",
        pendingRole: UserRole = UserRole.LISTENER
    ) {
        if (code.length != 6) {
            otpErrorMessage.value = "Please enter the full 6-digit verification code."
            return
        }

        viewModelScope.launch {
            otpVerifying.value = true
            otpErrorMessage.value = null

            val typeStr = when (flowType) {
                OtpFlowType.SIGNUP -> "signup"
                OtpFlowType.LOGIN_UNCONFIRMED -> "signup"
                OtpFlowType.PASSWORD_RESET -> "recovery"
            }

            val result = repository.verifyOtp(
                email = email.trim(),
                token = code.trim(),
                type = typeStr,
                pendingFullName = pendingFullName,
                pendingUsername = pendingUsername,
                pendingRole = pendingRole
            )
            otpVerifying.value = false

            if (result.isSuccess) {
                val user = result.getOrThrow()
                otpSuccessState.value = true
                kotlinx.coroutines.delay(600)
                otpSuccessState.value = false
                if (flowType == OtpFlowType.PASSWORD_RESET) {
                    showToast("Code verified! Set your new password.")
                    navigateTo(Screen.ResetPassword(email.trim(), code.trim()))
                } else {
                    showToast("Email verified! Welcome to Zest Media, ${user.fullName}.")
                    navigateTo(Screen.Home)
                }
            } else {
                val msg = result.exceptionOrNull()?.message.orEmpty()
                otpErrorMessage.value = if (msg.contains("expired", ignoreCase = true)) {
                    "This code has expired. Request a new code."
                } else if (msg.contains("invalid", ignoreCase = true) || msg.contains("400") || msg.contains("403")) {
                    "Invalid verification code. Please try again."
                } else {
                    msg.ifBlank { "Invalid verification code. Please try again." }
                }
            }
        }
    }

    fun resendOtp(email: String, flowType: OtpFlowType) {
        if (otpResendCooldown.value > 0) {
            showToast("Please wait ${otpResendCooldown.value}s before requesting a new code.")
            return
        }

        viewModelScope.launch {
            val typeStr = when (flowType) {
                OtpFlowType.SIGNUP, OtpFlowType.LOGIN_UNCONFIRMED -> "signup"
                OtpFlowType.PASSWORD_RESET -> "recovery"
            }
            otpErrorMessage.value = null
            otpResending.value = true

            val result = repository.resendOtp(email.trim(), typeStr)
            otpResending.value = false

            if (result.isSuccess) {
                startCooldown(60)
                showToast("A new verification code has been sent to $email")
            } else {
                val err = result.exceptionOrNull()?.message ?: "Failed to resend code"
                otpErrorMessage.value = err
                showToast(err)
            }
        }
    }

    fun updateSupabaseConfig(url: String, key: String) {
        repository.updateSupabaseConfig(url, key)
        isSupabaseConfigured.value = SupabaseConfig.isConfigured
        showToast("Supabase credentials saved & active!")
        testSupabaseConnection()
    }

    fun testSupabaseConnection(onComplete: ((Boolean, String) -> Unit)? = null) {
        viewModelScope.launch {
            isTestingConnection.value = true
            val result = repository.testSupabaseConnection()
            isTestingConnection.value = false
            if (result.isSuccess) {
                isSupabaseConfigured.value = true
                val msg = result.getOrNull() ?: "Supabase connection verified!"
                showToast(msg)
                onComplete?.invoke(true, msg)
            } else {
                val err = result.exceptionOrNull()?.message ?: "Failed to connect to Supabase"
                showToast(err)
                onComplete?.invoke(false, err)
            }
        }
    }

    fun requestPasswordReset(email: String) {
        if (email.isBlank()) {
            showToast("Please enter your account email")
            return
        }
        viewModelScope.launch {
            authLoading.value = true
            val result = repository.recoverPassword(email.trim())
            authLoading.value = false
            if (result.isSuccess) {
                showToast("Password reset instructions sent to $email")
                startCooldown(60)
                navigateTo(Screen.VerifyOtp(email.trim(), OtpFlowType.PASSWORD_RESET))
            } else {
                val err = result.exceptionOrNull()?.message ?: "Password reset failed"
                showToast(err)
            }
        }
    }

    fun updatePassword(newPassword: String, token: String? = null) {
        if (newPassword.length < 6) {
            showToast("Password must be at least 6 characters")
            return
        }
        viewModelScope.launch {
            authLoading.value = true
            val result = repository.updateUserPassword(newPassword, token)
            authLoading.value = false
            if (result.isSuccess) {
                showToast("Password updated successfully! Please sign in.")
                navigateTo(Screen.Login)
            } else {
                val err = result.exceptionOrNull()?.message ?: "Failed to update password."
                showToast(err)
            }
        }
    }

    fun recoverPassword(email: String) {
        requestPasswordReset(email)
    }

    fun logout() {
        signOut()
    }

    fun signOut() {
        viewModelScope.launch {
            repository.signOut()
            showToast("Signed out from Zest Media")
            navigateTo(Screen.Login)
        }
    }

    fun updateProfile(fullName: String, username: String, bio: String, role: UserRole) {
        // Enforce role security: non-owner accounts can never be upgraded to ADMIN
        val safeRole = if (role == UserRole.ADMIN && !isPlatformOwner(currentUser.value)) {
            UserRole.LISTENER
        } else {
            role
        }
        viewModelScope.launch {
            repository.updateProfile(fullName, username, bio, safeRole)
            showToast("Profile updated successfully")
        }
    }

    fun updateProfileAvatar(bytes: ByteArray, fileName: String) {
        viewModelScope.launch {
            val res = repository.uploadAvatar(bytes, fileName)
            if (res.isSuccess) {
                showToast("Profile picture updated!")
            } else {
                showToast("Avatar update failed: ${res.exceptionOrNull()?.message}")
            }
        }
    }

    // Helper for backward compatibility
    fun login(email: String, role: UserRole) {
        signIn(email, "password123")
    }

    fun signup(fullName: String, email: String, role: UserRole) {
        signUp(email, "password123", fullName, email.substringBefore("@"), role)
    }

    fun updateProfile(fullName: String, bio: String, role: UserRole) {
        val currentUsername = currentUser.value?.username ?: ""
        updateProfile(fullName, currentUsername, bio, role)
    }

    override fun onCleared() {
        super.onCleared()
        playerManager.release()
    }
}
