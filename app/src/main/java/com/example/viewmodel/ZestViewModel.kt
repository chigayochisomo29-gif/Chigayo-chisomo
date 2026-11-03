package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.OfflineDownloadEntity
import com.example.data.model.*
import com.example.data.repository.ZestMediaRepository
import com.example.data.supabase.SupabaseConfig
import com.example.player.AudioPlayerManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed class Screen {
    object Home : Screen()
    object Search : Screen()
    object Library : Screen()
    object Insights : Screen()
    object Profile : Screen()
    object Settings : Screen()
    object AdminDashboard : Screen()
    data class ArtistDetail(val artistId: String) : Screen()
    data class SongDetail(val songId: String) : Screen()
    object Downloads : Screen()
    object UploadMusic : Screen()
    object Login : Screen()
    object SignUp : Screen()
    data class VerifyOtp(val email: String, val flowType: OtpFlowType = OtpFlowType.SIGNUP) : Screen()
    data class PlaylistView(val playlistId: String) : Screen()
}

class ZestViewModel(application: Application) : AndroidViewModel(application) {
    val repository = ZestMediaRepository(application.applicationContext, viewModelScope)
    val playerManager = AudioPlayerManager(application.applicationContext, viewModelScope)

    // Navigation Stack
    private val _currentScreen = MutableStateFlow<Screen>(Screen.Home)
    val currentScreen: StateFlow<Screen> = _currentScreen.asStateFlow()

    private val screenStack = mutableListOf<Screen>(Screen.Home)

    // Toast
    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    // Dark/Light Theme
    private val _isDarkTheme = MutableStateFlow(repository.sessionManager.isDarkTheme)
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    fun toggleTheme() {
        val next = !_isDarkTheme.value
        _isDarkTheme.value = next
        repository.sessionManager.isDarkTheme = next
    }

    // Data from Room Repository
    val currentUser: StateFlow<User?> = repository.currentUser
    val approvedSongs: StateFlow<List<Song>> = repository.approvedSongs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val likedSongs: StateFlow<List<Song>> = repository.getLikedSongs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val artists: StateFlow<List<Artist>> = repository.artists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Selected artist for streaming insights
    private val _selectedInsightsArtistId = MutableStateFlow<String?>(null)
    val selectedInsightsArtistId: StateFlow<String?> = _selectedInsightsArtistId.asStateFlow()

    fun selectInsightsArtist(artistId: String?) {
        _selectedInsightsArtistId.value = artistId
    }

    val offlineDownloads: StateFlow<List<OfflineDownloadEntity>> = repository.offlineDownloads
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val likedSongIds: StateFlow<Set<String>> = repository.likedSongIds

    // Secure Artist Messages (Admin sees all; artist sees strictly their own)
    val allMessagesForAdmin: StateFlow<List<ArtistMessage>> = repository.getAllMessagesForAdmin()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val currentArtistMessages: StateFlow<List<ArtistMessage>> = currentUser
        .flatMapLatest { user ->
            if (user == null) {
                flowOf(emptyList())
            } else {
                val artistId = artists.value.firstOrNull {
                    it.artistName.equals(user.fullName, ignoreCase = true) || it.id == user.id
                }?.id ?: user.id
                repository.getMessagesForArtist(artistId, user.id, isPlatformOwner(user))
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun sendAdminMessageToArtist(
        artistId: String,
        artistName: String,
        title: String,
        content: String,
        category: MessageCategory = MessageCategory.EXECUTIVE,
        highlight: String? = null
    ) {
        viewModelScope.launch {
            repository.sendAdminCustomMessage(artistId, artistName, title, content, category, highlight)
            showToast("Personalized note delivered to $artistName.")
        }
    }

    fun generateAutomatedMessagesForAllArtists() {
        viewModelScope.launch {
            val count = repository.generateAutomatedMessagesForAllArtists()
            showToast("Generated $count personalized performance reports from live stream metrics.")
        }
    }

    fun markMessageAsRead(messageId: String) {
        viewModelScope.launch {
            repository.markMessageRead(messageId)
        }
    }

    fun deleteArtistMessage(messageId: String) {
        viewModelScope.launch {
            repository.deleteMessage(messageId)
            showToast("Message removed.")
        }
    }

    // Audio Player State
    val currentSong: StateFlow<Song?> = playerManager.currentSong
    val isPlaying: StateFlow<Boolean> = playerManager.isPlaying
    val currentPositionMs: StateFlow<Long> = playerManager.currentPositionMs
    val durationMs: StateFlow<Long> = playerManager.durationMs
    val isShuffle: StateFlow<Boolean> = playerManager.isShuffle
    val isRepeat: StateFlow<Boolean> = playerManager.isRepeat

    // Sleep Timer
    val sleepTimerPreset: StateFlow<SleepTimerDuration> = playerManager.sleepTimerPreset
    val sleepTimerRemainingSeconds: StateFlow<Int?> = playerManager.sleepTimerRemainingSeconds
    var showSleepTimerModal = MutableStateFlow(false)

    init {
        playerManager.onSleepTimerFinished = {
            showToast("Sleep timer finished: Playback paused.")
        }
    }

    fun setSleepTimer(preset: SleepTimerDuration, customMinutes: Int? = null) {
        playerManager.setSleepTimer(preset, customMinutes)
        val msg = when (preset) {
            SleepTimerDuration.OFF -> "Sleep timer turned off."
            SleepTimerDuration.END_OF_TRACK -> "Sleep timer set: Will pause at the end of this track."
            SleepTimerDuration.CUSTOM -> "Sleep timer set for ${customMinutes ?: 15} minutes."
            else -> "Sleep timer set for ${preset.label}."
        }
        showToast(msg)
    }

    fun cancelSleepTimer() {
        playerManager.cancelSleepTimer()
        showToast("Sleep timer cancelled.")
    }

    // ==========================================
    // VERIFICATION BADGE & PROOFS WORKFLOW
    // ==========================================

    private val _verificationRequests = MutableStateFlow<List<VerificationRequest>>(
        listOf(
            VerificationRequest(
                id = "vr_01",
                userId = "a_01",
                artistName = "Driemo",
                email = "driemo.music@zestmedia.mw",
                paymentMethod = "Airtel Money (0990832409)",
                senderPhone = "0990832409",
                senderName = "Shafik Driemo",
                transactionRef = "AM260481928",
                amountKwk = 3000,
                proofNote = "Official artist verification fee paid via Airtel Money",
                submittedAt = "18 Oct 2026",
                status = VerificationStatus.APPROVED
            ),
            VerificationRequest(
                id = "vr_02",
                userId = "a_02",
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
                userId = "a_04",
                artistName = "Zeze Kingston",
                email = "zeze.kingston@zestmedia.mw",
                paymentMethod = "TNM Mpamba (0888817296)",
                senderPhone = "0888817296",
                senderName = "Zeze Kingston",
                transactionRef = "MP260819114",
                amountKwk = 3000,
                proofNote = "Transferred MK 3,000 via Mpamba for official blue verification tick",
                submittedAt = "23 Oct 2026",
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
        val user = currentUser.value
        val artistName = user?.fullName ?: senderName.ifBlank { "Malawian Artist" }
        val email = user?.email ?: "artist@zestmedia.mw"
        val uid = user?.id ?: "u_${System.currentTimeMillis()}"

        val newReq = VerificationRequest(
            id = "vr_" + System.currentTimeMillis(),
            userId = uid,
            artistName = artistName,
            email = email,
            paymentMethod = paymentMethod,
            senderPhone = senderPhone.trim(),
            senderName = senderName.trim(),
            transactionRef = transactionRef.trim(),
            amountKwk = 3000,
            proofNote = proofNote.trim(),
            submittedAt = "Today",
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
        val curr = currentUser.value
        if (curr != null && (curr.id == req.userId || curr.email.equals(req.email, ignoreCase = true))) {
            val updated = curr.copy(isVerified = true)
            repository.updateLocalUser(updated)
        }
        viewModelScope.launch {
            repository.setArtistVerified(req.artistName, true)
        }
        showToast("Blue verification badge granted to ${req.artistName}!")
    }

    fun rejectVerificationRequest(requestId: String, reason: String = "Transaction reference could not be verified") {
        val req = _verificationRequests.value.firstOrNull { it.id == requestId }
        _verificationRequests.update { list ->
            list.map { if (it.id == requestId) it.copy(status = VerificationStatus.REJECTED, proofNote = "Rejected: $reason") else it }
        }
        if (req != null) {
            viewModelScope.launch {
                repository.setArtistVerified(req.artistName, false)
            }
        }
        showToast("Verification request rejected.")
    }

    fun isUserBadgeVerified(user: User? = currentUser.value): Boolean {
        if (user == null) return false
        return user.isVerified || user.role == UserRole.ADMIN || SupabaseConfig.isOwnerEmail(user.email)
    }

    fun isPlatformOwner(user: User? = currentUser.value): Boolean {
        if (user == null) return false
        return user.role == UserRole.ADMIN || SupabaseConfig.isOwnerEmail(user.email)
    }

    // ==========================================
    // ADSENSE / ADMOB MONETIZATION
    // ==========================================

    private val _adConfig = MutableStateFlow(
        AdMobConfig(
            isAdsEnabled = repository.sessionManager.isAdsEnabled
        )
    )
    val adConfig: StateFlow<AdMobConfig> = _adConfig.asStateFlow()

    fun toggleAds() {
        val next = !_adConfig.value.isAdsEnabled
        _adConfig.update { it.copy(isAdsEnabled = next) }
        repository.sessionManager.isAdsEnabled = next
        showToast(if (next) "Ad monetization activated." else "Ad monetization disabled.")
    }

    fun updateAdMobCredentials(appId: String, bannerUnitId: String) {
        _adConfig.update { it.copy(appId = appId.trim(), bannerAdUnitId = bannerUnitId.trim()) }
        showToast("AdMob configuration updated successfully.")
    }

    fun recordAdImpression() {
        _adConfig.update { it.copy(
            impressionsToday = it.impressionsToday + 1,
            estimatedEarningsMwk = it.estimatedEarningsMwk + 15
        ) }
    }

    // News & Broadcasts
    private val _newsArticles = MutableStateFlow<List<NewsArticle>>(
        listOf(
            NewsArticle(
                id = "n_01",
                title = "Zest Media Hits 1 Million Monthly Streams in Malawi",
                summary = "Local Malawian artists celebrate record-breaking growth across Lilongwe and Blantyre on Zest Media.",
                content = "With direct artist monetization and local mobile money integration via Mpamba and Airtel Money, Zest Media has expanded nationwide.",
                category = "Industry",
                date = "24 Oct 2026"
            ),
            NewsArticle(
                id = "n_02",
                title = "Driemo Announces New Nationwide Acoustic Tour",
                summary = "Malawian Afro-Pop superstar Driemo prepares for a multi-city live experience starting in Zomba.",
                content = "Fans can stream the exclusive tour playlist and rehearsal cuts directly inside Zest Media.",
                category = "Concerts",
                date = "22 Oct 2026"
            )
        )
    )
    val newsArticles: StateFlow<List<NewsArticle>> = _newsArticles.asStateFlow()

    fun publishNewsArticle(title: String, summary: String, content: String, category: String) {
        val article = NewsArticle(
            id = "n_" + System.currentTimeMillis(),
            title = title,
            summary = summary,
            content = content,
            category = category,
            date = "Today"
        )
        _newsArticles.update { listOf(article) + it }
        showToast("News article published successfully!")
    }

    fun deleteNewsArticle(id: String) {
        _newsArticles.update { it.filterNot { a -> a.id == id } }
        showToast("Article deleted.")
    }

    // Playback control wrappers
    fun playSong(song: Song) {
        playerManager.playSong(song, approvedSongs.value)
        viewModelScope.launch {
            repository.recordSongPlay(song.id)
        }
    }

    fun togglePlayPause() = playerManager.togglePlayPause()
    fun playNext() = playerManager.playNext()
    fun playPrevious() = playerManager.playPrevious()
    fun toggleShuffle() = playerManager.toggleShuffle()
    fun toggleRepeat() = playerManager.toggleRepeat()
    fun seekTo(posMs: Long) = playerManager.seekTo(posMs)

    fun toggleLike(song: Song) {
        viewModelScope.launch {
            repository.toggleLike(song)
        }
    }

    fun downloadSong(song: Song) {
        viewModelScope.launch {
            val res = repository.downloadSongForOffline(song)
            if (res.isSuccess) {
                showToast("Downloaded '${song.title}' for offline listening!")
            } else {
                showToast("Download failed: ${res.exceptionOrNull()?.message}")
            }
        }
    }

    fun deleteDownload(songId: String) {
        viewModelScope.launch {
            repository.deleteOfflineDownload(songId)
            showToast("Removed from offline storage.")
        }
    }

    // Navigation methods
    fun navigateTo(screen: Screen) {
        screenStack.add(screen)
        _currentScreen.value = screen
    }

    fun navigateBack(): Boolean {
        if (screenStack.size > 1) {
            screenStack.removeAt(screenStack.size - 1)
            _currentScreen.value = screenStack.last()
            return true
        }
        return false
    }

    // Auth
    fun signIn(email: String, pass: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val res = repository.supabaseClient.signIn(email, pass)
            if (res.isSuccess) {
                val user = res.getOrThrow()
                repository.updateLocalUser(user)
                showToast("Welcome back, ${user.fullName}!")
                navigateTo(Screen.Home)
                onResult(true, "Signed in successfully")
            } else {
                val err = res.exceptionOrNull()?.message ?: "Sign in failed"
                showToast(err)
                onResult(false, err)
            }
        }
    }

    fun signUp(email: String, pass: String, fullName: String, role: UserRole, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val res = repository.supabaseClient.signUp(email, pass, fullName, role)
            if (res.isSuccess) {
                val user = res.getOrThrow()
                repository.updateLocalUser(user)
                showToast("Account created! Welcome, ${user.fullName}")
                navigateTo(Screen.Home)
                onResult(true, "Account created")
            } else {
                val err = res.exceptionOrNull()?.message ?: "Signup failed"
                showToast(err)
                onResult(false, err)
            }
        }
    }

    fun logout() {
        repository.logout()
        showToast("Logged out.")
        navigateTo(Screen.Home)
    }

    override fun onCleared() {
        super.onCleared()
        playerManager.release()
    }
}
