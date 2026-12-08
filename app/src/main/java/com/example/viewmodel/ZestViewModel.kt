package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.*
import com.example.data.model.*
import com.example.data.paychangu.PayChanguConfig
import com.example.data.repository.ZestMediaRepository
import com.example.data.session.SessionManager
import com.example.data.supabase.SupabaseConfig
import com.example.data.supabase.SupabaseEmailNotConfirmedException
import com.example.player.AudioPlayerManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed class Screen {
    object Home : Screen()
    object Charts : Screen()
    object Search : Screen()
    object Feed : Screen()
    object Library : Screen()
    object Insights : Screen()
    object Profile : Screen()
    object Settings : Screen()
    object AdminDashboard : Screen()
    data class CreatorEarnings(val artistId: String? = null) : Screen()
    data class ArtistDetail(val artistId: String) : Screen()
    data class SongDetail(val songId: String) : Screen()
    object Downloads : Screen()
    object UploadMusic : Screen()
    object PlatformRevenue : Screen()
    object Wallet : Screen()
    object Login : Screen()
    object SignUp : Screen()
    data class VerifyOtp(val email: String, val flowType: OtpFlowType = OtpFlowType.SIGNUP) : Screen()
    data class PlaylistView(val playlistId: String) : Screen()
}

class ZestViewModel(application: Application) : AndroidViewModel(application) {
    val repository = ZestMediaRepository(application.applicationContext, viewModelScope)
    val playerManager = AudioPlayerManager(application.applicationContext, viewModelScope)

    // Navigation Stack - First time opens directly to SignUp screen if not signed in
    private val initialScreen = if (repository.sessionManager.getUserSession() == null) Screen.SignUp else Screen.Home
    private val _currentScreen = MutableStateFlow<Screen>(initialScreen)
    val currentScreen: StateFlow<Screen> = _currentScreen.asStateFlow()

    private val screenStack = mutableListOf<Screen>(initialScreen)

    // Toast
    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    // Dark/Light Theme, Language, Data Saver & Live Sync State (directly backed by Repository + Supabase)
    val isDarkTheme: StateFlow<Boolean> = repository.isDarkTheme
    val selectedLanguage: StateFlow<String> = repository.selectedLanguage
    val isDataSaverEnabled: StateFlow<Boolean> = repository.isDataSaverEnabled
    val lastSettingsSyncTime: StateFlow<Long?> = repository.lastSettingsSyncTime
    val isSettingsSyncing: StateFlow<Boolean> = repository.isSettingsSyncing

    fun toggleTheme() {
        val next = !isDarkTheme.value
        repository.updateDarkTheme(next)
    }

    fun setAppLanguage(lang: String) {
        repository.updateSelectedLanguage(lang)
        showToast("Language changed to $lang")
    }

    fun toggleDataSaver() {
        val next = !isDataSaverEnabled.value
        repository.updateDataSaverEnabled(next)
        showToast(if (next) "Data Saver enabled (Low bandwidth audio)" else "Data Saver disabled (Full HQ)")
    }

    fun refreshLiveSettingsFromCloud(showConfirmation: Boolean = false) {
        viewModelScope.launch {
            val res = repository.refreshLiveSettingsFromCloud()
            if (showConfirmation) {
                if (res.isSuccess) {
                    showToast("Settings synced live with Supabase.")
                } else {
                    showToast(res.exceptionOrNull()?.message ?: "Showing local cached settings.")
                }
            }
        }
    }

    fun clearAudioCache() {
        viewModelScope.launch {
            val count = repository.clearAudioCache()
            showToast(
                if (count > 0) "Cleared $count temporary cache item(s). Uploaded & saved tracks preserved."
                else "Temporary audio cache is already clean. Uploaded & saved tracks preserved."
            )
        }
    }

    fun testSupabaseLiveConnection(
        overrideUrl: String? = null,
        overrideAnonKey: String? = null,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.supabaseClient.testConnection(
                overrideUrl = overrideUrl,
                overrideAnonKey = overrideAnonKey
            )
            if (res.isSuccess) {
                val msg = res.getOrNull() ?: "Success: Realtime Supabase connection established."
                onResult(true, msg)
            } else {
                val err = "Error: ${res.exceptionOrNull()?.message ?: "Supabase connection failed."}"
                onResult(false, err)
            }
        }
    }

    fun saveAndSyncLiveBackendConfig(
        url: String,
        anonKey: String,
        googleClientId: String,
        payChanguPublicKey: String,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.saveAndSyncLiveBackendConfig(
                url = url,
                anonKey = anonKey,
                googleClientId = googleClientId,
                payChanguPublicKey = payChanguPublicKey
            )
            if (res.isSuccess) {
                val msg = res.getOrThrow()
                showToast("Backend & PayChangu config saved & synced live!")
                onResult(true, msg)
            } else {
                val err = res.exceptionOrNull()?.message ?: "Unable to verify live backend config."
                showToast(err)
                onResult(false, err)
            }
        }
    }

    private val _isFeedRefreshing = MutableStateFlow(false)
    val isFeedRefreshing: StateFlow<Boolean> = _isFeedRefreshing.asStateFlow()

    fun refreshMusicFeed() {
        if (_isFeedRefreshing.value) return
        viewModelScope.launch {
            _isFeedRefreshing.value = true
            try {
                val result = repository.forceRefreshFromSupabase()
                if (result.isSuccess) {
                    val count = result.getOrDefault(0)
                    showToast(
                        if (count > 0) "Feed refreshed ($count tracks synced from Supabase)"
                        else "Feed refreshed from Supabase"
                    )
                } else {
                    showToast(result.exceptionOrNull()?.message ?: "Unable to refresh feed from Supabase")
                }
            } finally {
                _isFeedRefreshing.value = false
            }
        }
    }

    // Data from Room Repository & Cloud Storage
    val currentUser: StateFlow<User?> = repository.currentUser
    val approvedSongs: StateFlow<List<Song>> = repository.approvedSongs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allSongsForAdmin: StateFlow<List<Song>> = repository.allSongsForAdmin
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingApprovalSongs: StateFlow<List<Song>> = repository.pendingApprovalSongs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeUploadJob: StateFlow<UploadJob?> = repository.activeUploadJob
    val downloadProgressMap: StateFlow<Map<String, Float>> = repository.downloadProgress

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val artistUploadJobs: StateFlow<List<UploadJob>> = currentUser
        .flatMapLatest { user ->
            when {
                user == null -> flowOf(emptyList())
                isPlatformOwner(user) -> repository.allUploadJobs
                else -> repository.getUploadJobsForArtist(user.id)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val currentArtistAllSongs: StateFlow<List<Song>> = currentUser
        .flatMapLatest { user ->
            if (user == null) flowOf(emptyList()) else repository.getSongsForArtist(user.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _storageDashboardSummary = MutableStateFlow(StorageDashboardSummary())
    val storageDashboardSummary: StateFlow<StorageDashboardSummary> = _storageDashboardSummary.asStateFlow()

    private val _isStorageLoading = MutableStateFlow(false)
    val isStorageLoading: StateFlow<Boolean> = _isStorageLoading.asStateFlow()

    val likedSongs: StateFlow<List<Song>> = repository.getLikedSongs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val artists: StateFlow<List<Artist>> = repository.artists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isOnline: StateFlow<Boolean> = repository.isOnline

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val playHistoryItems: StateFlow<List<PlayHistoryItem>> = currentUser
        .flatMapLatest { user ->
            repository.getPlayHistoryItems(user?.id ?: "guest_local")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val recentlyPlayedSongs: StateFlow<List<Song>> = currentUser
        .flatMapLatest { user ->
            repository.getRecentlyPlayedSongs(user?.id ?: "guest_local")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun clearPlayHistory() {
        viewModelScope.launch {
            repository.clearListeningHistory()
            showToast("Play history cleared.")
        }
    }

    // Selected artist for streaming insights
    private val _selectedInsightsArtistId = MutableStateFlow<String?>(null)
    val selectedInsightsArtistId: StateFlow<String?> = _selectedInsightsArtistId.asStateFlow()

    fun selectInsightsArtist(artistId: String?) {
        _selectedInsightsArtistId.value = artistId
    }

    val offlineDownloads: StateFlow<List<OfflineDownloadEntity>> = repository.offlineDownloads
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val likedSongIds: StateFlow<Set<String>> = repository.likedSongIds
    val followedArtistIds: StateFlow<Set<String>> = repository.followedArtistIds

    fun toggleFollowArtist(artistId: String) {
        val user = currentUser.value
        if (user != null && (user.id == artistId || (user.artistProfileId != null && user.artistProfileId == artistId))) {
            showToast("You cannot follow your own artist profile.")
            return
        }
        viewModelScope.launch {
            val artist = artists.value.firstOrNull { it.id == artistId }
            val following = repository.toggleFollowArtist(artistId)
            val name = artist?.artistName ?: "Artist"
            if (following) {
                showToast("Following $name!")
            } else {
                showToast("Unfollowed $name")
            }
        }
    }

    fun toggleFollowArtist(artist: Artist) {
        toggleFollowArtist(artist.id)
    }

    // AudioMod Effects & Volume Controls
    val audioModEffect: StateFlow<com.example.data.model.AudioModEffect> = playerManager.audioModEffect
    fun setAudioModEffect(effect: com.example.data.model.AudioModEffect) {
        playerManager.setAudioModEffect(effect)
        showToast("Audio effect: ${effect.label}")
    }

    val playerVolume: StateFlow<Float> = playerManager.volume
    fun setPlayerVolume(vol: Float) = playerManager.setVolume(vol)

    // Song Comments
    fun getCommentsForSong(songId: String): Flow<List<com.example.data.model.SongComment>> =
        repository.getCommentsForSong(songId)

    fun addSongComment(songId: String, text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            val ok = repository.addComment(songId, text)
            if (ok) {
                showToast("Comment posted!")
            }
        }
    }

    // Dismissible promo banner on discover
    private val _isBannerDismissed = MutableStateFlow(false)
    val isBannerDismissed: StateFlow<Boolean> = _isBannerDismissed.asStateFlow()

    fun dismissPromoBanner() {
        _isBannerDismissed.value = true
    }

    // Category filter for discover
    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    fun selectCategory(cat: String) {
        _selectedCategory.value = cat
    }

    // Advertising & Platform Revenue
    val activeAds: StateFlow<List<AdCampaign>> = repository.activeCampaigns
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val platformWallet: StateFlow<PlatformWallet> = repository.platformWallet
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            PlatformWallet(id = "platform_main")
        )

    val withdrawalTransactions: StateFlow<List<WithdrawalTransaction>> = repository.allWithdrawalTransactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun recordAdImpression(campaignId: String) {
        viewModelScope.launch {
            repository.recordAdImpression(campaignId)
        }
    }

    fun recordAdClick(campaignId: String) {
        viewModelScope.launch {
            repository.recordAdClick(campaignId)
        }
    }

    fun withdrawToMobileMoney(
        walletType: String, // "PLATFORM" or "ARTIST"
        provider: PayoutDestination,
        phoneNumber: String,
        amountMwk: Double,
        onSuccess: (WithdrawalTransaction) -> Unit = {}
    ) {
        viewModelScope.launch {
            val user = currentUser.value
            val ownerId = if (walletType == "PLATFORM") (user?.id ?: "admin_owner") else (user?.id ?: "artist_user")
            val ownerName = user?.fullName ?: "Platform Owner"
            val result = repository.initiateMobileMoneyPayout(
                walletType = walletType,
                ownerId = ownerId,
                ownerName = ownerName,
                provider = provider,
                phoneNumber = phoneNumber,
                amountMwk = amountMwk
            )
            if (result.isSuccess) {
                val tx = result.getOrThrow()
                val toastText = if (tx.status == com.example.data.model.PayoutStatus.SUCCESSFUL) {
                    "Disbursed MK %,.2f via ${provider.displayName} (${PayChanguConfig.environmentLabel})! Ref: ${tx.providerRef}".format(tx.netAmountMwk)
                } else {
                    "Withdrawal initiated via PayChangu! Ref: ${tx.providerRef}. MK %,.2f via ${provider.displayName} processing.".format(tx.netAmountMwk)
                }
                showToast(toastText)
                onSuccess(tx)
            } else {
                showToast("Withdrawal failed: ${result.exceptionOrNull()?.message}")
            }
        }
    }

    fun settlePayout(txId: String, isApproved: Boolean, adminNote: String? = null) {
        viewModelScope.launch {
            val result = repository.settleWithdrawalTransaction(txId, isApproved, adminNote)
            if (result.isSuccess) {
                val tx = result.getOrThrow()
                if (tx.status == com.example.data.model.PayoutStatus.SUCCESSFUL) {
                    showToast("Payout ${tx.providerRef} verified & settled! Funds disbursed.")
                } else {
                    showToast("Payout ${tx.providerRef} marked as ${tx.status.label}.")
                }
            } else {
                showToast("Settlement failed: ${result.exceptionOrNull()?.message}")
            }
        }
    }

    fun testPayChanguConnection(onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            val res = repository.testPayChanguConnection()
            if (res.isSuccess) {
                val msg = res.getOrThrow()
                showToast(msg)
                onResult(true, msg)
            } else {
                val err = res.exceptionOrNull()?.message ?: "PayChangu connection check failed."
                showToast(err)
                onResult(false, err)
            }
        }
    }

    fun startPayChanguVerificationCheckout(
        purpose: String = "VERIFICATION_BADGE",
        onResult: (Boolean, String?, String?) -> Unit
    ) {
        viewModelScope.launch {
            val user = currentUser.value
            val res = repository.startPayChanguCheckout(
                purpose = purpose,
                fullName = user?.fullName ?: "Zest Media User"
            )
            if (res.isSuccess) {
                val checkout = res.getOrThrow()
                showToast("PayChangu checkout ready (${checkout.txRef}). Complete payment and verify.")
                onResult(true, checkout.checkoutUrl, checkout.txRef)
            } else {
                val err = res.exceptionOrNull()?.message ?: "Unable to start PayChangu checkout."
                showToast(err)
                onResult(false, null, err)
            }
        }
    }

    fun initiatePayChanguDirectVerificationCharge(
        purpose: String = "VERIFICATION_BADGE",
        provider: PayoutDestination,
        mobile: String,
        onResult: (Boolean, String?, String) -> Unit
    ) {
        viewModelScope.launch {
            val user = currentUser.value
            val res = repository.initiatePayChanguDirectCharge(
                purpose = purpose,
                provider = provider,
                mobile = mobile,
                fullName = user?.fullName ?: "Zest Media User"
            )
            if (res.isSuccess) {
                val tx = res.getOrThrow()
                showToast(tx.message)
                onResult(true, tx.referenceId, tx.message)
            } else {
                val err = res.exceptionOrNull()?.message ?: "Mobile Money prompt failed."
                showToast(err)
                onResult(false, null, err)
            }
        }
    }

    fun verifyPayChanguVerificationPayment(
        purpose: String = "VERIFICATION_BADGE",
        referenceId: String,
        isDirectCharge: Boolean,
        paymentMethodLabel: String = "PayChangu Gateway",
        senderPhone: String = "",
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.verifyPayChanguPayment(referenceId, isDirectCharge = isDirectCharge)
            if (res.isFailure) {
                val err = res.exceptionOrNull()?.message ?: "PayChangu verification failed."
                showToast(err)
                onResult(false, err)
                return@launch
            }
            val tx = res.getOrThrow()
            val normalized = tx.status.lowercase()
            if (normalized == "success" || normalized == "successful" || normalized == "completed") {
                if (purpose == "VIP_PASS") {
                    val updated = repository.listenerSettings.value.copy(isVipSubscriptionActive = true)
                    repository.saveListenerSettings(updated)
                    repository.syncAllDataFromSupabase()
                    showToast("VIP Ad-Free Pass activated!")
                    onResult(true, "Payment verified (${tx.referenceId}). VIP Ad-Free Pass is now active.")
                } else {
                    val curr = currentUser.value
                    val artistName = curr?.fullName ?: "Verified Artist"
                    if (curr != null) {
                        repository.updateLocalUser(curr.copy(isVerified = true))
                    }
                    repository.setArtistVerified(artistName, true)
                    repository.syncAllDataFromSupabase()
                    showToast("Payment verified! Blue verification badge is now active.")
                    onResult(true, "Payment verified (${tx.referenceId}). Blue badge activated.")
                }
            } else {
                val statusMsg = "PayChangu status: ${tx.status}. Please approve the prompt or finish checkout, then tap Verify again."
                showToast(statusMsg)
                onResult(false, statusMsg)
            }
        }
    }

    fun verifyAndSettlePayChanguPayout(tx: WithdrawalTransaction) {
        viewModelScope.launch {
            val res = repository.verifyPayChanguPayoutStatus(tx)
            if (res.isFailure) {
                showToast("PayChangu payout check failed: ${res.exceptionOrNull()?.message}")
                return@launch
            }
            val gatewayTx = res.getOrThrow()
            val normalized = gatewayTx.status.lowercase()
            when (normalized) {
                "success", "successful", "completed" -> {
                    settlePayout(
                        txId = tx.id,
                        isApproved = true,
                        adminNote = "Verified by PayChangu (${gatewayTx.referenceId}): ${gatewayTx.message}"
                    )
                }
                "failed", "cancelled", "declined" -> {
                    settlePayout(
                        txId = tx.id,
                        isApproved = false,
                        adminNote = "PayChangu status '${gatewayTx.status}': ${gatewayTx.message}"
                    )
                }
                else -> {
                    showToast("PayChangu status for ${tx.providerRef}: ${gatewayTx.status}")
                }
            }
        }
    }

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
    val isBuffering: StateFlow<Boolean> = playerManager.isBuffering
    val bufferPercent: StateFlow<Int> = playerManager.bufferPercent
    val playbackError: StateFlow<String?> = playerManager.playbackError
    val currentPositionMs: StateFlow<Long> = playerManager.currentPositionMs
    val durationMs: StateFlow<Long> = playerManager.durationMs
    val isShuffle: StateFlow<Boolean> = playerManager.isShuffle
    val isRepeat: StateFlow<Boolean> = playerManager.isRepeat

    // Sleep Timer
    val sleepTimerPreset: StateFlow<SleepTimerDuration> = playerManager.sleepTimerPreset
    val sleepTimerRemainingSeconds: StateFlow<Int?> = playerManager.sleepTimerRemainingSeconds
    var showSleepTimerModal = MutableStateFlow(false)

    // Role-specific & account settings directly backed by Repository (Supabase + SessionManager)
    val artistPaymentSettings: StateFlow<ArtistPaymentSettings> = repository.artistPaymentSettings
    val listenerSettings: StateFlow<ListenerSettings> = repository.listenerSettings
    val artistPrivacySettings: StateFlow<ArtistPrivacySettings> = repository.artistPrivacySettings
    val adminUsers: StateFlow<List<AdminUser>> = repository.adminUsers
    val userNotifications: StateFlow<List<UserNotification>> = repository.userNotifications
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    init {
        playerManager.streamUrlResolver = { song ->
            repository.resolvePlayableStream(song)
        }
        playerManager.onSleepTimerFinished = {
            showToast("Sleep timer finished: Playback paused.")
        }
        viewModelScope.launch {
            repository.sessionExpiredMessage.collect { msg ->
                if (!msg.isNullOrBlank()) {
                    showToast(msg)
                    repository.clearSessionExpiredMessage()
                    if (isPrivateScreen(_currentScreen.value)) {
                        screenStack.clear()
                        screenStack.add(Screen.Login)
                        _currentScreen.value = Screen.Login
                    }
                }
            }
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

    val verificationRequests: StateFlow<List<VerificationRequest>> = repository.verificationRequests

    fun submitVerificationRequest(
        paymentMethod: String,
        senderPhone: String,
        senderName: String,
        transactionRef: String,
        proofNote: String
    ) {
        val user = currentUser.value ?: run {
            showToast("Sign in to submit verification payment proof.")
            return
        }
        val artistName = user.fullName.ifBlank { senderName.ifBlank { "Malawian Artist" } }
        val newReq = VerificationRequest(
            id = "vr_" + System.currentTimeMillis(),
            userId = user.id,
            artistName = artistName,
            email = user.email,
            paymentMethod = paymentMethod,
            senderPhone = senderPhone.trim(),
            senderName = senderName.trim(),
            transactionRef = transactionRef.trim(),
            amountKwk = 3000,
            proofNote = proofNote.trim(),
            submittedAt = "Today",
            status = VerificationStatus.PENDING
        )
        viewModelScope.launch {
            val res = repository.submitVerificationRequest(newReq)
            if (res.isSuccess) {
                showToast("Payment proof submitted! Administrator will verify your MK 3,000 transfer.")
            } else {
                showToast("Submission failed: ${res.exceptionOrNull()?.message}")
            }
        }
    }

    fun approveVerificationRequest(requestId: String) {
        viewModelScope.launch {
            val res = repository.approveVerificationRequest(requestId)
            if (res.isSuccess) {
                val req = res.getOrThrow()
                showToast("Blue verification badge granted to ${req.artistName}!")
            } else {
                showToast("Approval failed: ${res.exceptionOrNull()?.message}")
            }
        }
    }

    fun rejectVerificationRequest(requestId: String, reason: String = "Transaction reference could not be verified") {
        viewModelScope.launch {
            val res = repository.rejectVerificationRequest(requestId, reason)
            if (res.isSuccess) {
                showToast("Verification request rejected.")
            } else {
                showToast("Rejection failed: ${res.exceptionOrNull()?.message}")
            }
        }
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

    val adConfig: StateFlow<AdMobConfig> = repository.adConfig

    fun toggleAds() {
        val next = !adConfig.value.isAdsEnabled
        viewModelScope.launch {
            val res = repository.savePlatformSettingsToCloud(adsEnabled = next)
            if (res.isSuccess) {
                showToast(if (next) "Ad monetization activated." else "Ad monetization disabled.")
            } else {
                showToast("Failed to save ad setting: ${res.exceptionOrNull()?.message}")
            }
        }
    }

    fun updateAdMobCredentials(appId: String, bannerUnitId: String) {
        viewModelScope.launch {
            val res = repository.savePlatformSettingsToCloud(
                appId = appId.trim(),
                bannerId = bannerUnitId.trim()
            )
            if (res.isSuccess) {
                showToast("AdMob configuration saved to cloud.")
            } else {
                showToast("Failed to update AdMob config: ${res.exceptionOrNull()?.message}")
            }
        }
    }

    fun recordAdImpression() {
        val activeFirst = activeAds.value.firstOrNull { it.isActive } ?: return
        recordAdImpression(activeFirst.id)
    }

    // Brand Partnerships & Sponsorships (Supabase synced)
    val brandSponsorships: StateFlow<List<BrandSponsorship>> = repository.brandSponsorships

    // News & Broadcasts (Supabase synced)
    val newsArticles: StateFlow<List<NewsArticle>> = repository.newsArticles

    fun publishHomeFeedItem(
        title: String,
        summary: String,
        content: String,
        category: String,
        isLiveNews: Boolean = false,
        isSponsored: Boolean = false,
        sponsorName: String? = null,
        sponsorActionUrl: String? = null,
        sponsorActionLabel: String? = null
    ) {
        val article = NewsArticle(
            id = "n_" + System.currentTimeMillis(),
            title = title,
            summary = summary,
            content = content,
            category = category,
            author = if (isSponsored) (sponsorName ?: "Sponsored Partner") else if (isLiveNews) "Zest Live Desk" else "Zest Editorial",
            date = if (isLiveNews) "Live Now" else if (isSponsored) "Sponsored" else "Today",
            isLiveNews = isLiveNews,
            isSponsored = isSponsored,
            sponsorName = sponsorName,
            sponsorActionUrl = sponsorActionUrl,
            sponsorActionLabel = sponsorActionLabel
        )
        viewModelScope.launch {
            val res = repository.publishNewsArticle(article)
            if (res.isSuccess) {
                showToast(if (isLiveNews) "Live news broadcasted to Feed!" else if (isSponsored) "Sponsor news added to Feed!" else "News article published to Feed!")
            } else {
                showToast("Failed to publish article: ${res.exceptionOrNull()?.message}")
            }
        }
    }

    fun publishNewsArticle(title: String, summary: String, content: String, category: String) {
        publishHomeFeedItem(title = title, summary = summary, content = content, category = category)
    }

    fun deleteNewsArticle(id: String) {
        viewModelScope.launch {
            val res = repository.deleteNewsArticle(id)
            if (res.isSuccess) {
                showToast("Article deleted from Home feed.")
            } else {
                showToast("Failed to delete article: ${res.exceptionOrNull()?.message}")
            }
        }
    }

    // Playback control wrappers
    fun playSong(song: Song, customQueue: List<Song>? = null) {
        val q = customQueue ?: approvedSongs.value
        viewModelScope.launch {
            val (resolvedUrl, headers) = repository.resolvePlayableStream(song)
            playerManager.playSong(song, q, resolvedUrl, headers)
            repository.recordSongPlay(song)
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

    fun isPrivateScreen(screen: Screen): Boolean = when (screen) {
        is Screen.Profile,
        is Screen.Settings,
        is Screen.Downloads,
        is Screen.UploadMusic,
        is Screen.AdminDashboard,
        is Screen.CreatorEarnings,
        is Screen.Insights,
        is Screen.PlatformRevenue,
        is Screen.Wallet -> true
        else -> false
    }

    // Navigation methods
    fun navigateTo(screen: Screen) {
        if (isPrivateScreen(screen) && currentUser.value == null) {
            showToast("Please sign in to access your account and private features.")
            if (_currentScreen.value != Screen.Login) {
                screenStack.add(Screen.Login)
                _currentScreen.value = Screen.Login
            }
            return
        }
        if (screenStack.lastOrNull() == screen && _currentScreen.value == screen) return
        if (screen is Screen.Home || screen is Screen.Charts || screen is Screen.Search || screen is Screen.Feed || screen is Screen.Library) {
            if (screenStack.size <= 1 && (screenStack.firstOrNull() == Screen.SignUp || screenStack.firstOrNull() == Screen.Login)) {
                screenStack.clear()
            }
        }
        screenStack.add(screen)
        _currentScreen.value = screen
    }

    fun enterDiscoverAsGuest() {
        screenStack.clear()
        screenStack.add(Screen.Home)
        _currentScreen.value = Screen.Home
    }

    fun canNavigateBack(): Boolean = screenStack.size > 1

    fun navigateBack(): Boolean {
        if (screenStack.size > 1) {
            screenStack.removeAt(screenStack.size - 1)
            val prev = screenStack.last()
            if (isPrivateScreen(prev) && currentUser.value == null) {
                screenStack.clear()
                screenStack.add(Screen.Login)
                _currentScreen.value = Screen.Login
            } else {
                _currentScreen.value = prev
            }
            return true
        }
        return false
    }

    // Genuine Supabase Password Sign-In
    fun signIn(email: String, pass: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val cleanEmail = email.trim()
            val cleanPass = pass.trim()
            if (cleanEmail.isBlank() || cleanPass.isBlank()) {
                showToast("Please enter both email and password")
                onResult(false, "Please enter email and password")
                return@launch
            }

            val res = repository.signInWithPassword(cleanEmail, cleanPass)
            if (res.isSuccess) {
                val user = res.getOrThrow()
                showToast("Welcome back, ${user.fullName}!")
                screenStack.clear()
                screenStack.add(Screen.Home)
                _currentScreen.value = Screen.Home
                onResult(true, "Signed in successfully")
            } else {
                val ex = res.exceptionOrNull()
                if (ex is SupabaseEmailNotConfirmedException) {
                    showToast("Please verify your email to finish activating your account.")
                    repository.resendEmailSignupOtp(ex.email)
                    navigateTo(Screen.VerifyOtp(email = ex.email, flowType = OtpFlowType.LOGIN_UNCONFIRMED))
                    onResult(false, ex.message ?: "Email not verified")
                } else {
                    val err = ex?.message ?: "Sign in failed"
                    showToast(err)
                    onResult(false, err)
                }
            }
        }
    }

    // Step 1: Genuine Supabase Signup & Email OTP Dispatch
    fun signUp(email: String, pass: String, fullName: String, role: UserRole, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val cleanEmail = email.trim()
            val cleanPass = pass.trim()
            val cleanName = fullName.trim()

            if (cleanName.isBlank() || cleanEmail.isBlank() || cleanPass.isBlank()) {
                showToast("Please fill all required fields")
                onResult(false, "Missing required fields")
                return@launch
            }

            val otpResult = repository.initiateEmailSignUpWithOtp(cleanEmail, cleanPass, cleanName, role)
            if (otpResult.isSuccess) {
                val signUpRes = otpResult.getOrThrow()
                if (signUpRes.immediateSession != null) {
                    val user = signUpRes.immediateSession.user
                    showToast("Account created & signed in! Welcome, ${user.fullName}")
                    screenStack.clear()
                    screenStack.add(Screen.Home)
                    _currentScreen.value = Screen.Home
                    onResult(true, "Signed in")
                } else {
                    showToast("Verification code sent to ${signUpRes.email}. Check your inbox.")
                    navigateTo(Screen.VerifyOtp(email = signUpRes.email, flowType = OtpFlowType.SIGNUP))
                    onResult(true, "OTP dispatched to ${signUpRes.email}")
                }
            } else {
                val err = otpResult.exceptionOrNull()?.message ?: "Signup failed"
                showToast(err)
                onResult(false, err)
            }
        }
    }

    // Step 2: Genuine Supabase OTP Verification
    fun verifyEmailSignUpOtp(
        email: String,
        otpInput: String,
        flowType: OtpFlowType = OtpFlowType.SIGNUP,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val verifyType = when (flowType) {
                OtpFlowType.PASSWORD_RESET -> "recovery"
                OtpFlowType.SIGNUP, OtpFlowType.LOGIN_UNCONFIRMED -> "signup"
            }
            val res = repository.verifyEmailSignUpOtp(email.trim(), otpInput.trim(), verifyType)
            if (res.isSuccess) {
                val user = res.getOrThrow()
                showToast("Email verified! Welcome to Zest Media Malawi, ${user.fullName}.")
                screenStack.clear()
                screenStack.add(Screen.Home)
                _currentScreen.value = Screen.Home
                onResult(true, "Verification successful")
            } else {
                val err = res.exceptionOrNull()?.message ?: "Invalid or expired verification code"
                showToast(err)
                onResult(false, err)
            }
        }
    }

    fun resendEmailOtp(email: String, onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            val cleanEmail = email.lowercase().trim()
            val res = repository.resendEmailSignupOtp(cleanEmail)
            if (res.isSuccess) {
                val msg = "A new verification code was sent to $cleanEmail."
                showToast(msg)
                onResult(true, msg)
            } else {
                val err = res.exceptionOrNull()?.message ?: "Could not resend verification email."
                showToast(err)
                onResult(false, err)
            }
        }
    }

    fun getPendingOtpRemainingSeconds(email: String): Long {
        return repository.getPendingOtpRemainingSeconds(email)
    }

    fun logout() {
        repository.logout()
        screenStack.clear()
        screenStack.add(Screen.SignUp)
        _currentScreen.value = Screen.SignUp
        showToast("Logged out.")
    }

    // Genuine Google Sign-In via Supabase Auth id_token exchange
    fun signInWithGoogleIdToken(
        idToken: String,
        rawNonce: String? = null,
        role: UserRole = UserRole.LISTENER,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val res = repository.signInWithGoogleIdToken(idToken, rawNonce, role)
            if (res.isSuccess) {
                val user = res.getOrThrow()
                showToast("Signed in with Google! Welcome, ${user.fullName}")
                screenStack.clear()
                screenStack.add(Screen.Home)
                _currentScreen.value = Screen.Home
                onResult(true, "Signed in as ${user.email}")
            } else {
                val err = res.exceptionOrNull()?.message ?: "Google Sign-In failed"
                showToast(err)
                onResult(false, err)
            }
        }
    }

    fun prepareGoogleOAuthUrl(role: UserRole = UserRole.LISTENER): Result<String> {
        return repository.prepareGoogleOAuthAuthorizeUrl(role)
    }

    fun handleOAuthCallbackUri(uri: Uri?) {
        if (uri == null) return
        val scheme = uri.scheme?.lowercase()
        val host = uri.host?.lowercase()
        if (scheme != "zestmedia" || host != "auth") return

        val errDesc = uri.getQueryParameter("error_description") ?: uri.getQueryParameter("error")
        if (!errDesc.isNullOrBlank()) {
            showToast("Google authentication cancelled or failed: $errDesc")
            return
        }

        val code = uri.getQueryParameter("code")
        val fragmentParams = parseUrlFragmentParams(uri.fragment)
        val accessToken = uri.getQueryParameter("access_token") ?: fragmentParams["access_token"]
        val refreshToken = uri.getQueryParameter("refresh_token") ?: fragmentParams["refresh_token"]
        val expiresIn = (uri.getQueryParameter("expires_in") ?: fragmentParams["expires_in"])
            ?.toLongOrNull() ?: 3600L

        if (code.isNullOrBlank() && accessToken.isNullOrBlank()) return

        viewModelScope.launch {
            val res = repository.completeGoogleOAuthCallback(code, accessToken, refreshToken, expiresIn)
            if (res.isSuccess) {
                val user = res.getOrThrow()
                showToast("Signed in with Google! Welcome, ${user.fullName}")
                screenStack.clear()
                screenStack.add(Screen.Home)
                _currentScreen.value = Screen.Home
            } else {
                showToast(res.exceptionOrNull()?.message ?: "Google OAuth callback failed.")
            }
        }
    }

    private fun parseUrlFragmentParams(fragment: String?): Map<String, String> {
        if (fragment.isNullOrBlank()) return emptyMap()
        return fragment.split("&").mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx <= 0) null else {
                val k = android.net.Uri.decode(pair.substring(0, idx))
                val v = android.net.Uri.decode(pair.substring(idx + 1))
                k to v
            }
        }.toMap()
    }

    // Profile Customization
    fun updateUserProfile(fullName: String, bio: String) {
        val curr = currentUser.value ?: return
        val updated = curr.copy(fullName = fullName.trim(), bio = bio.trim())
        repository.updateLocalUser(updated)
        showToast("Profile details updated.")
    }

    fun updateUserAvatar(avatarUri: String) {
        val curr = currentUser.value ?: return
        viewModelScope.launch {
            val res = repository.uploadProfileImage(curr.id, "avatar", avatarUri)
            if (res.isSuccess) {
                val persistedUrl = res.getOrThrow()
                val updated = curr.copy(avatarUrl = persistedUrl)
                repository.updateLocalUser(updated)
                showToast("Profile picture saved permanently!")
            } else {
                showToast("Failed to save profile picture: ${res.exceptionOrNull()?.message}")
            }
        }
    }

    fun updateUserCover(coverUri: String) {
        val curr = currentUser.value ?: return
        viewModelScope.launch {
            val res = repository.uploadProfileImage(curr.id, "cover", coverUri)
            if (res.isSuccess) {
                val persistedUrl = res.getOrThrow()
                val updated = curr.copy(coverUrl = persistedUrl)
                repository.updateLocalUser(updated)
                showToast("Cover photo saved permanently!")
            } else {
                showToast("Failed to save cover photo: ${res.exceptionOrNull()?.message}")
            }
        }
    }

    // Real Cloud Storage Song Upload (for Artists and Admin)
    fun uploadSong(
        title: String,
        genre: String,
        releaseYear: String = "2026",
        audioPath: String,
        coverPath: String?,
        lyrics: String?,
        onComplete: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.uploadSongWithCloudStorage(
                title = title,
                genre = genre,
                releaseYear = releaseYear,
                audioUriString = audioPath,
                coverUriString = coverPath.orEmpty(),
                lyrics = lyrics
            )
            if (res.isSuccess) {
                val uploaded = res.getOrThrow()
                val msg = when {
                    !uploaded.isCloudStored -> "Saved '${uploaded.title}' in app database! It stays stored until deleted and will auto-sync to Supabase when online."
                    uploaded.isPublished -> "Verified & published '${uploaded.title}' to cloud storage ('music' bucket)!"
                    else -> "Uploaded & verified '${uploaded.title}' in 'private-uploads'. Pending Master Admin approval."
                }
                showToast(msg)
                onComplete(true, msg)
            } else {
                val err = res.exceptionOrNull()?.message ?: "Cloud upload failed."
                showToast(err)
                onComplete(false, err)
            }
        }
    }

    fun retryUploadJob(
        jobId: String,
        onComplete: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val res = repository.retryUploadJob(jobId)
            if (res.isSuccess) {
                val song = res.getOrThrow()
                val msg = if (song.isPublished) {
                    "Retry succeeded! '${song.title}' published to 'music' bucket."
                } else {
                    "Retry succeeded! '${song.title}' uploaded to 'private-uploads' for admin review."
                }
                showToast(msg)
                onComplete(true, msg)
            } else {
                val err = res.exceptionOrNull()?.message ?: "Retry failed."
                showToast(err)
                onComplete(false, err)
            }
        }
    }

    fun approveAndPublishSong(songId: String) {
        viewModelScope.launch {
            val res = repository.approveAndPublishSong(songId)
            if (res.isSuccess) {
                val song = res.getOrThrow()
                showToast("Approved '${song.title}' & moved to public 'music' bucket!")
                refreshStorageDashboard()
            } else {
                showToast("Approval failed: ${res.exceptionOrNull()?.message}")
            }
        }
    }

    fun rejectSong(songId: String, reason: String) {
        viewModelScope.launch {
            val res = repository.rejectSong(songId, reason)
            if (res.isSuccess) {
                showToast("Track rejected and artist notified.")
                refreshStorageDashboard()
            } else {
                showToast("Rejection failed: ${res.exceptionOrNull()?.message}")
            }
        }
    }

    fun refreshStorageDashboard() {
        viewModelScope.launch {
            _isStorageLoading.value = true
            runCatching { repository.computeStorageDashboardSummary() }
                .onSuccess { summary -> _storageDashboardSummary.value = summary }
            _isStorageLoading.value = false
        }
    }

    fun cleanupOrphanedStorageFiles() {
        viewModelScope.launch {
            val currentOrphans = _storageDashboardSummary.value.orphanedFiles
            val res = repository.cleanupOrphanedStorageFiles(currentOrphans)
            if (res.isSuccess) {
                val count = res.getOrDefault(0)
                showToast("Removed $count unreferenced orphaned file(s). All active songs & profiles untouched.")
                refreshStorageDashboard()
            } else {
                showToast("Cleanup failed: ${res.exceptionOrNull()?.message}")
            }
        }
    }

    // Delete Song (Artists can delete their uploaded songs, Admin can delete any song)
    fun deleteSong(songId: String) {
        viewModelScope.launch {
            val s = allSongsForAdmin.value.firstOrNull { it.id == songId } ?: approvedSongs.value.firstOrNull { it.id == songId }
            repository.deleteSong(songId)
            showToast("Song '${s?.title ?: songId}' removed.")
            refreshStorageDashboard()
        }
    }

    // User Reports & Feedback to Admin (Supabase synced)
    val userReports: StateFlow<List<AdminReport>> = repository.userReports

    fun submitAdminReport(
        reason: String,
        details: String,
        trackId: String = "",
        trackTitle: String = "",
        artistName: String = "",
        reportType: String = "Content & Copyright"
    ) {
        val user = currentUser.value
        val newReport = AdminReport(
            id = "rep_" + System.currentTimeMillis(),
            trackId = trackId,
            trackTitle = trackTitle,
            artistName = artistName,
            reporterEmail = user?.email ?: "user@zestmedia.mw",
            reporterName = user?.fullName ?: "Listener",
            reportType = reportType,
            reason = reason.trim(),
            details = details.trim(),
            date = "Today",
            isResolved = false
        )
        viewModelScope.launch {
            val res = repository.submitReport(newReport)
            if (res.isSuccess) {
                showToast("Report submitted to administrator for review.")
            } else {
                showToast("Failed to submit report: ${res.exceptionOrNull()?.message}")
            }
        }
    }

    fun resolveReport(reportId: String) {
        viewModelScope.launch {
            val res = repository.resolveReport(reportId)
            if (res.isSuccess) {
                showToast("Report marked as resolved.")
            } else {
                showToast("Failed to resolve report: ${res.exceptionOrNull()?.message}")
            }
        }
    }

    fun deleteReport(reportId: String) {
        viewModelScope.launch {
            val res = repository.deleteReport(reportId)
            if (res.isSuccess) {
                showToast("Report deleted.")
            } else {
                showToast("Failed to delete report: ${res.exceptionOrNull()?.message}")
            }
        }
    }

    // Role-specific settings methods: Artist Payout & Privacy
    fun updateArtistPaymentMethods(airtelPhone: String, mpambaPhone: String) {
        viewModelScope.launch {
            val res = repository.saveArtistPaymentSettings(airtelPhone, mpambaPhone)
            if (res.isSuccess) {
                showToast("Payment methods saved permanently.")
            } else {
                showToast("Failed to save payment methods: ${res.exceptionOrNull()?.message}")
            }
        }
    }

    fun updateArtistPrivacySettings(
        isProfilePublic: Boolean = artistPrivacySettings.value.isProfilePublic,
        notifyStreamMilestones: Boolean = artistPrivacySettings.value.notifyStreamMilestones,
        notifyRoyaltyPayouts: Boolean = artistPrivacySettings.value.notifyRoyaltyPayouts
    ) {
        val updated = ArtistPrivacySettings(
            isProfilePublic = isProfilePublic,
            notifyStreamMilestones = notifyStreamMilestones,
            notifyRoyaltyPayouts = notifyRoyaltyPayouts
        )
        viewModelScope.launch {
            val res = repository.saveArtistPrivacySettings(updated)
            if (res.isSuccess) {
                showToast("Artist privacy preferences saved.")
            } else {
                showToast("Failed to save privacy settings: ${res.exceptionOrNull()?.message}")
            }
        }
    }

    fun requestArtistWithdrawal(method: String, phone: String, amountMwk: Long) {
        if (amountMwk <= 0) {
            showToast("Please enter a valid amount")
            return
        }
        val payoutMethod = if (method.contains("Airtel", ignoreCase = true)) PayoutMethod.AIRTEL_MONEY else PayoutMethod.TNM_MPAMBA
        val accountName = currentUser.value?.fullName ?: "Artist"
        requestMobileMoneyWithdrawal(amountMwk.toDouble(), payoutMethod, phone, accountName)
    }

    // Role-specific settings methods: Listener Preferences
    fun updateListenerSettings(
        audioQuality: String = listenerSettings.value.audioQuality,
        crossfadeSeconds: Int = listenerSettings.value.crossfadeSeconds,
        isAutoplayEnabled: Boolean = listenerSettings.value.isAutoplayEnabled,
        isDownloadWifiOnly: Boolean = listenerSettings.value.isDownloadWifiOnly,
        isPrivateSession: Boolean = listenerSettings.value.isPrivateSession,
        isShareListeningActivity: Boolean = listenerSettings.value.isShareListeningActivity,
        notifyNewReleases: Boolean = listenerSettings.value.notifyNewReleases,
        notifyWeeklyCharts: Boolean = listenerSettings.value.notifyWeeklyCharts
    ) {
        val updated = ListenerSettings(
            audioQuality = audioQuality,
            crossfadeSeconds = crossfadeSeconds,
            isAutoplayEnabled = isAutoplayEnabled,
            isDownloadWifiOnly = isDownloadWifiOnly,
            isPrivateSession = isPrivateSession,
            isShareListeningActivity = isShareListeningActivity,
            notifyNewReleases = notifyNewReleases,
            notifyWeeklyCharts = notifyWeeklyCharts,
            isVipSubscriptionActive = listenerSettings.value.isVipSubscriptionActive
        )
        viewModelScope.launch {
            val res = repository.saveListenerSettings(updated)
            if (res.isSuccess) {
                showToast("Playback preferences saved.")
            } else {
                showToast("Failed to save preferences: ${res.exceptionOrNull()?.message}")
            }
        }
    }

    fun toggleVipSubscription() {
        val curr = listenerSettings.value
        if (curr.isVipSubscriptionActive) {
            viewModelScope.launch {
                val res = repository.saveListenerSettings(curr.copy(isVipSubscriptionActive = false))
                if (res.isSuccess) {
                    showToast("VIP Pass cancelled.")
                } else {
                    showToast("Failed to update subscription: ${res.exceptionOrNull()?.message}")
                }
            }
        } else {
            showToast("Complete the MK 2,500 PayChangu VIP Pass payment to activate ad-free streaming.")
        }
    }

    fun changeUserPassword(oldPass: String, newPass: String, onResult: (Boolean, String) -> Unit) {
        if (oldPass.length < 6 || newPass.length < 6) {
            onResult(false, "Password must be at least 6 characters")
            return
        }
        viewModelScope.launch {
            val res = repository.updatePassword(newPass)
            if (res.isSuccess) {
                showToast("Password updated successfully.")
                onResult(true, "Password changed.")
            } else {
                val err = res.exceptionOrNull()?.message ?: "Failed to update password."
                showToast(err)
                onResult(false, err)
            }
        }
    }

    // ====================================================================
    // AUTOMATED ARTIST ROYALTY & MOBILE MONEY PAYOUT ENGINE
    // ====================================================================

    val payoutConfig: StateFlow<PayoutEngineConfig> = repository.payoutConfig
    val allWithdrawalRequests: StateFlow<List<WithdrawalRequest>> = repository.withdrawalRequests
    val allPaymentMethods: StateFlow<List<PaymentMethodItem>> = repository.paymentMethods
    val payoutTransactions: StateFlow<List<PayoutTransactionRecord>> = repository.payoutTransactions

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val currentArtistWallet: StateFlow<ArtistWallet> = currentUser
        .flatMapLatest { user ->
            if (user == null) {
                flowOf(ArtistWallet("none"))
            } else {
                val artistId = artists.value.firstOrNull {
                    it.artistName.equals(user.fullName, ignoreCase = true) || it.id == user.id
                }?.id ?: user.id
                flow {
                    emit(repository.getWalletForArtist(artistId))
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ArtistWallet("default"))

    // Artist Actions
    fun requestMobileMoneyWithdrawal(
        amount: Double,
        method: PayoutMethod,
        phone: String,
        accountName: String,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val user = currentUser.value
            val artistId = artists.value.firstOrNull {
                it.artistName.equals(user?.fullName, ignoreCase = true) || it.id == user?.id
            }?.id ?: (user?.id ?: "artist_unknown")
            val artistName = user?.fullName ?: "Artist"

            val result = repository.submitWithdrawalRequest(artistId, artistName, amount, method, phone, accountName)
            if (result.isSuccess) {
                val req = result.getOrThrow()
                showToast("Withdrawal of MK %,.0f via %s submitted! Ref: %s".format(amount, method.title, req.referenceId))
                onComplete(true, "Withdrawal submitted successfully.")
            } else {
                val err = result.exceptionOrNull()?.message ?: "Withdrawal request failed."
                showToast(err)
                onComplete(false, err)
            }
        }
    }

    fun registerVerifiedMobileMoneyNumber(
        provider: PayoutMethod,
        phone: String,
        accountName: String,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val user = currentUser.value
        val artistId = artists.value.firstOrNull {
            it.artistName.equals(user?.fullName, ignoreCase = true) || it.id == user?.id
        }?.id ?: (user?.id ?: "artist_unknown")

        val result = repository.registerMobileMoneyAccount(artistId, provider, phone, accountName)
        if (result.isSuccess) {
            val item = result.getOrThrow()
            showToast("Verified %s (%s) for %s".format(provider.title, item.phoneNumber, item.accountName))
            onComplete(true, "Mobile money account verified.")
        } else {
            val err = result.exceptionOrNull()?.message ?: "Verification failed."
            showToast(err)
            onComplete(false, err)
        }
    }

    suspend fun getRoyaltySongBreakdown(): List<RoyaltyTransaction> {
        val user = currentUser.value
        val artistId = artists.value.firstOrNull {
            it.artistName.equals(user?.fullName, ignoreCase = true) || it.id == user?.id
        }?.id ?: (user?.id ?: "artist_unknown")
        return repository.getRoyaltyTransactionsForArtist(artistId)
    }

    // Master Admin Actions
    fun adminApprovePayout(withdrawalId: String, adminNotes: String? = null) {
        viewModelScope.launch {
            val res = repository.adminApproveAndDisburse(withdrawalId, adminNotes)
            if (res.isSuccess) {
                val ptx = res.getOrThrow()
                showToast("Payout of MK %,.0f disbursed via %s! Ref: %s".format(ptx.amount, ptx.provider.title, ptx.externalReference))
            } else {
                showToast(res.exceptionOrNull()?.message ?: "Disbursement failed.")
            }
        }
    }

    fun adminRejectPayout(withdrawalId: String, reason: String) {
        viewModelScope.launch {
            val res = repository.adminRejectWithdrawal(withdrawalId, reason)
            if (res.isSuccess) {
                showToast("Withdrawal rejected. Funds refunded to artist wallet.")
            } else {
                showToast(res.exceptionOrNull()?.message ?: "Failed to reject withdrawal.")
            }
        }
    }

    fun adminRetryPayout(withdrawalId: String) {
        viewModelScope.launch {
            val res = repository.adminRetryPayout(withdrawalId)
            if (res.isSuccess) {
                val ptx = res.getOrThrow()
                showToast("Retry succeeded! Disbursed MK %,.0f. Ref: %s".format(ptx.amount, ptx.externalReference))
            } else {
                showToast(res.exceptionOrNull()?.message ?: "Retry failed.")
            }
        }
    }

    fun adminSetPayoutGatewayMode(mode: String) {
        repository.adminUpdatePayoutConfig(gatewayMode = mode)
        showToast("Mobile Money Gateway set to: $mode")
    }

    fun adminSetRoyaltyRate(rate: Double) {
        repository.adminUpdatePayoutConfig(royaltyRate = rate)
        showToast("Configured Royalty Rate: MK %.2f per stream".format(rate))
    }

    fun adminUpdateRoyaltySettings(rate: Double, minWithdrawal: Double) {
        val safeRate = rate.coerceIn(0.5, 500.0)
        val safeMin = minWithdrawal.coerceIn(500.0, 1_000_000.0)
        repository.adminUpdatePayoutConfig(royaltyRate = safeRate, minWithdrawal = safeMin)
        showToast("Updated Royalty: MK %.2f/stream • Min Withdrawal: MK %,.0f".format(safeRate, safeMin))
    }

    fun adminToggleDisbursementRail(
        airtelEnabled: Boolean = payoutConfig.value.airtelDisbursementsEnabled,
        tnmEnabled: Boolean = payoutConfig.value.tnmMpambaDisbursementsEnabled
    ) {
        repository.adminUpdatePayoutConfig(
            airtelEnabled = airtelEnabled,
            mpambaEnabled = tnmEnabled
        )
        showToast("Mobile Money payout switches saved live.")
    }

    // ====================================================================
    // PLAYLISTS, FOLLOWED ARTISTS & ACCOUNT SETTINGS
    // ====================================================================

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val userPlaylists: StateFlow<List<Playlist>> = currentUser
        .flatMapLatest { user ->
            val uid = user?.id ?: "guest_local"
            repository.getPlaylistsForUser(uid)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun createPlaylist(title: String, description: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val uid = currentUser.value?.id ?: "guest_local"
            val pl = repository.createPlaylist(uid, title.trim(), description.trim())
            showToast("Playlist '${pl.title}' created and saved!")
        }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
            showToast("Playlist deleted.")
        }
    }

    fun addSongToPlaylist(playlistId: String, songId: String) {
        viewModelScope.launch {
            repository.addSongToPlaylist(playlistId, songId)
            showToast("Track added to playlist!")
        }
    }

    fun removeSongFromPlaylist(playlistId: String, songId: String) {
        viewModelScope.launch {
            repository.removeSongFromPlaylist(playlistId, songId)
            showToast("Track removed from playlist.")
        }
    }

    // ====================================================================
    // ARTIST MONETIZATION APPLICATION & VERIFICATION
    // ====================================================================

    val allMonetizationApplications: StateFlow<List<MonetizationApplication>> =
        repository.allMonetizationApplications.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList()
        )

    val allArtistMonetizations: StateFlow<List<ArtistMonetizationRecord>> =
        repository.allArtistMonetizations.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList()
        )

    fun getMonetizationForArtist(artistId: String): Flow<ArtistMonetizationRecord> =
        repository.getMonetizationForArtist(artistId)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val currentArtistMonetization: StateFlow<ArtistMonetizationRecord> =
        currentUser.flatMapLatest { user ->
            val artistId = user?.id ?: "a_01"
            repository.getMonetizationForArtist(artistId)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            ArtistMonetizationRecord(artistId = "unknown")
        )

    fun submitMonetizationApplication(
        phone: String,
        provider: String,
        nationalId: String = "",
        statementNote: String = "",
        onComplete: (success: Boolean, message: String) -> Unit
    ) {
        viewModelScope.launch {
            val user = currentUser.value
            if (user == null) {
                onComplete(false, "You must be signed in to submit an application.")
                return@launch
            }
            val artistId = user.id
            val result = repository.submitMonetizationApplication(
                artistId = artistId,
                artistName = user.fullName,
                artistEmail = user.email,
                phone = phone,
                provider = provider,
                nationalId = nationalId,
                statementNote = statementNote
            )
            result.onSuccess {
                showToast("Monetization application submitted successfully!")
                onComplete(true, "Application submitted for administrator review.")
            }.onFailure { err ->
                showToast(err.message ?: "Failed to submit application")
                onComplete(false, err.message ?: "Submission error")
            }
        }
    }

    fun adminApproveMonetization(applicationId: String, notes: String = "Approved by Master Administrator") {
        viewModelScope.launch {
            repository.adminApproveMonetization(applicationId, notes)
                .onSuccess { showToast("Artist monetization approved & activated!") }
                .onFailure { showToast("Error: ${it.message}") }
        }
    }

    fun adminRejectMonetization(applicationId: String, reason: String) {
        viewModelScope.launch {
            repository.adminRejectMonetization(applicationId, reason)
                .onSuccess { showToast("Monetization application declined.") }
                .onFailure { showToast("Error: ${it.message}") }
        }
    }

    fun adminSuspendMonetization(artistId: String, reason: String) {
        viewModelScope.launch {
            repository.adminSuspendMonetization(artistId, reason)
                .onSuccess { showToast("Artist monetization suspended.") }
                .onFailure { showToast("Error: ${it.message}") }
        }
    }

    fun adminReactivateMonetization(artistId: String) {
        viewModelScope.launch {
            repository.adminReactivateMonetization(artistId)
                .onSuccess { showToast("Artist monetization reactivated.") }
                .onFailure { showToast("Error: ${it.message}") }
        }
    }

    // Admin Account Deletion (Delete any user or artist account)
    fun adminDeleteAccount(targetUserIdOrArtistId: String, accountName: String) {
        viewModelScope.launch {
            repository.adminDeleteAccount(targetUserIdOrArtistId)
                .onSuccess { showToast("Account '$accountName' deleted successfully.") }
                .onFailure { showToast("Error deleting account: ${it.message}") }
        }
    }


    // Delete Account
    fun deleteUserAccount(onComplete: () -> Unit) {
        viewModelScope.launch {
            val res = repository.deleteOwnAccount()
            if (res.isSuccess) {
                screenStack.clear()
                screenStack.add(Screen.SignUp)
                _currentScreen.value = Screen.SignUp
                showToast("Account permanently deleted.")
                onComplete()
            } else {
                showToast("Account deletion failed: ${res.exceptionOrNull()?.message}")
            }
        }
    }

    // ========================================================================
    // FINANCIAL TRACKING & ADMIN / CREATOR WITHDRAWALS (ROOM PERSISTENCE)
    // ========================================================================
    val allFinancialRecords: StateFlow<List<CreatorFinancialRecordEntity>> =
        repository.allFinancialRecords.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    fun getFinancialRecordsForArtist(artistId: String): Flow<List<CreatorFinancialRecordEntity>> =
        repository.getFinancialRecordsForArtist(artistId)

    val allWithdrawalLogs: StateFlow<List<AdminWithdrawalLogEntity>> =
        repository.allWithdrawalLogs.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    fun getWithdrawalLogsForArtist(artistId: String): Flow<List<AdminWithdrawalLogEntity>> =
        repository.getWithdrawalLogsForArtist(artistId)

    /**
     * Executes withdrawal to Airtel Money or TNM Mpamba, saves log in Room, and updates balances.
     */
    fun processAdminWithdrawal(
        artistId: String,
        artistName: String,
        amountMwk: Double,
        provider: String,
        phone: String,
        recipientName: String,
        notes: String = "",
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val result = repository.recordAdminWithdrawal(
                artistId = artistId,
                artistName = artistName,
                amountMwk = amountMwk,
                provider = provider,
                recipientPhone = phone,
                recipientName = recipientName,
                notes = notes
            )
            result.onSuccess { log ->
                showToast("Payout of MK %,.2f via %s completed! Ref: %s".format(amountMwk, log.provider, log.transactionRef))
                onResult(true, "Transaction ${log.transactionRef} saved to Room database.")
            }.onFailure { err ->
                showToast("Payout error: ${err.message}")
                onResult(false, err.message ?: "Failed to process withdrawal.")
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        playerManager.release()
    }
}
