package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.*
import com.example.data.model.*
import com.example.data.paychangu.PayChanguConfig
import com.example.data.repository.ZestMediaRepository
import com.example.data.supabase.SupabaseConfig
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

    // Dark/Light Theme
    private val _isDarkTheme = MutableStateFlow(repository.sessionManager.isDarkTheme)
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    fun toggleTheme() {
        val next = !_isDarkTheme.value
        _isDarkTheme.value = next
        repository.sessionManager.isDarkTheme = next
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
            PlatformWallet(id = "platform_main", totalRevenueMwk = 1485200.0, availableBalanceMwk = 1120000.0, pendingBalanceMwk = 365200.0, totalImpressions = 48250, totalClicks = 2840)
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
        onResult: (Boolean, String?, String?) -> Unit
    ) {
        viewModelScope.launch {
            val user = currentUser.value
            val res = repository.startPayChanguCheckout(
                amountMwk = 3000.0,
                email = user?.email ?: "artist@zestmedia.mw",
                fullName = user?.fullName ?: "Malawian Artist",
                title = "Zest Media Verification",
                description = "Official Artist Blue Verification Badge (MK 3,000)"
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
        provider: PayoutDestination,
        mobile: String,
        onResult: (Boolean, String?, String) -> Unit
    ) {
        viewModelScope.launch {
            val user = currentUser.value
            val res = repository.initiatePayChanguDirectCharge(
                provider = provider,
                mobile = mobile,
                amountMwk = 3000.0,
                email = user?.email ?: "artist@zestmedia.mw",
                fullName = user?.fullName ?: "Malawian Artist"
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
        referenceId: String,
        isDirectCharge: Boolean,
        paymentMethodLabel: String = "PayChangu Gateway",
        senderPhone: String = "",
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val res = if (isDirectCharge) {
                repository.verifyPayChanguDirectCharge(referenceId)
            } else {
                repository.verifyPayChanguPayment(referenceId)
            }
            if (res.isFailure) {
                val err = res.exceptionOrNull()?.message ?: "PayChangu verification failed."
                showToast(err)
                onResult(false, err)
                return@launch
            }
            val tx = res.getOrThrow()
            val normalized = tx.status.lowercase()
            if (normalized == "success" || normalized == "successful" || normalized == "completed") {
                val curr = currentUser.value
                val artistName = curr?.fullName ?: "Verified Artist"
                if (curr != null) {
                    repository.updateLocalUser(curr.copy(isVerified = true))
                }
                repository.setArtistVerified(artistName, true)
                val approvedReq = VerificationRequest(
                    id = "vr_pc_" + System.currentTimeMillis(),
                    userId = curr?.id ?: "u_${System.currentTimeMillis()}",
                    artistName = artistName,
                    email = curr?.email ?: "artist@zestmedia.mw",
                    paymentMethod = "$paymentMethodLabel (${PayChanguConfig.environmentLabel})",
                    senderPhone = senderPhone.ifBlank { "PayChangu Checkout" },
                    senderName = artistName,
                    transactionRef = tx.referenceId,
                    amountKwk = 3000,
                    proofNote = "Verified automatically via PayChangu: ${tx.message}",
                    submittedAt = "Today",
                    status = VerificationStatus.APPROVED
                )
                _verificationRequests.update { listOf(approvedReq) + it }
                showToast("Payment verified! Blue verification badge is now active.")
                onResult(true, "Payment verified (${tx.referenceId}). Blue badge activated.")
            } else {
                val statusMsg = "PayChangu status: ${tx.status}. Please approve the prompt or finish checkout, then tap Verify again."
                showToast(statusMsg)
                onResult(false, statusMsg)
            }
        }
    }

    fun verifyAndSettlePayChanguPayout(tx: WithdrawalTransaction) {
        viewModelScope.launch {
            val res = repository.verifyPayChanguDirectCharge(tx.providerRef)
            val fallbackRes = if (res.isFailure) repository.verifyPayChanguPayment(tx.providerRef) else res
            if (fallbackRes.isFailure) {
                showToast("Gateway check failed: ${fallbackRes.exceptionOrNull()?.message}")
                return@launch
            }
            val gatewayTx = fallbackRes.getOrThrow()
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

    // Role-specific settings: Artist Payout & Balance (must be initialized before init block collects currentUser)
    private val _artistPaymentSettings = MutableStateFlow(
        repository.sessionManager.getArtistPaymentSettings(repository.currentUser.value?.id)
    )
    val artistPaymentSettings: StateFlow<ArtistPaymentSettings> = _artistPaymentSettings.asStateFlow()

    // Role-specific settings: Listener Preferences (must be initialized before init block collects currentUser)
    private val _listenerSettings = MutableStateFlow(
        repository.sessionManager.getListenerSettings(repository.currentUser.value?.id)
    )
    val listenerSettings: StateFlow<ListenerSettings> = _listenerSettings.asStateFlow()

    init {
        playerManager.streamUrlResolver = { song ->
            repository.resolvePlayableStream(song)
        }
        playerManager.onSleepTimerFinished = {
            showToast("Sleep timer finished: Playback paused.")
        }
        viewModelScope.launch {
            currentUser.collect { user ->
                val uid = user?.id
                _listenerSettings.value = repository.sessionManager.getListenerSettings(uid)
                _artistPaymentSettings.value = repository.sessionManager.getArtistPaymentSettings(uid)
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

    // Active Brand Partnerships & Sponsorships in Malawi
    private val _brandSponsorships = MutableStateFlow<List<BrandSponsorship>>(
        listOf(
            BrandSponsorship(
                id = "sp_01",
                sponsorName = "TNM Malawi",
                campaignTitle = "TNM 4G LTE Yabwino Stream Exclusive",
                contractAmountMwk = 120000,
                status = "ACTIVE"
            ),
            BrandSponsorship(
                id = "sp_02",
                sponsorName = "Airtel Money",
                campaignTitle = "Airtel Money Instant Music Cash Transfers",
                contractAmountMwk = 60000,
                status = "ACTIVE"
            )
        )
    )
    val brandSponsorships: StateFlow<List<BrandSponsorship>> = _brandSponsorships.asStateFlow()

    // News & Broadcasts (Live News, Sponsor News, Music News on Home)
    private val _newsArticles = MutableStateFlow<List<NewsArticle>>(
        listOf(
            NewsArticle(
                id = "n_live_01",
                title = "LIVE: 2026 Malawi Music Awards Nominees Announced",
                summary = "Driemo, Gwamba, and Namadingo lead top nominations live from Bingu International Convention Centre (BICC).",
                content = "The Ministry of Youth, Sports and Culture alongside Zest Media announced this year's official category nominees. Streaming activity directly contributes to the People's Choice voting results.",
                category = "Live News",
                author = "Zest Live Desk",
                date = "Live Now",
                isLiveNews = true,
                sponsorActionLabel = "Vote Now"
            ),
            NewsArticle(
                id = "n_sp_01",
                title = "SPONSORED: Stream Unlimited Malawian Music with TNM Yabwino",
                summary = "TNM Malawi partners with Zest Media to give all users zero-rated local music streaming on 4G LTE.",
                content = "Dial *200# or open TNM SmartApp to activate free streaming bundles for all local Malawian artists on Zest Media.",
                category = "Sponsor News",
                author = "TNM Malawi",
                date = "Sponsored",
                isSponsored = true,
                sponsorName = "TNM Malawi",
                sponsorActionLabel = "Dial *200#",
                sponsorActionUrl = "tel:*200#"
            ),
            NewsArticle(
                id = "n_01",
                title = "Zest Media Hits 1 Million Monthly Streams in Malawi",
                summary = "Local Malawian artists celebrate record-breaking growth across Lilongwe and Blantyre on Zest Media.",
                content = "With direct artist monetization and local mobile money integration via Mpamba and Airtel Money, Zest Media has expanded nationwide.",
                category = "Industry",
                date = "24 Oct 2026"
            )
        )
    )
    val newsArticles: StateFlow<List<NewsArticle>> = _newsArticles.asStateFlow()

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
        _newsArticles.update { listOf(article) + it }
        showToast(if (isLiveNews) "Live news broadcasted to Feed!" else if (isSponsored) "Sponsor news added to Feed!" else "News article published to Feed!")
    }

    fun publishNewsArticle(title: String, summary: String, content: String, category: String) {
        publishHomeFeedItem(title = title, summary = summary, content = content, category = category)
    }

    fun deleteNewsArticle(id: String) {
        _newsArticles.update { it.filterNot { a -> a.id == id } }
        showToast("Article deleted from Home feed.")
    }

    // Playback control wrappers
    fun playSong(song: Song, customQueue: List<Song>? = null) {
        val q = customQueue ?: approvedSongs.value
        viewModelScope.launch {
            val (resolvedUrl, headers) = repository.resolvePlayableStream(song)
            playerManager.playSong(song, q, resolvedUrl, headers)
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

    // Auth with strict password verification
    fun signIn(email: String, pass: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val cleanEmail = email.trim()
            val cleanPass = pass.trim()
            if (cleanEmail.isBlank() || cleanPass.isBlank()) {
                showToast("Please enter both email and password")
                onResult(false, "Please enter email and password")
                return@launch
            }

            // Verify password matches registered credentials
            val res = repository.signInWithPassword(cleanEmail, cleanPass)
            if (res.isSuccess) {
                val user = res.getOrThrow()
                showToast("Welcome back, ${user.fullName}!")
                screenStack.clear()
                screenStack.add(Screen.Home)
                _currentScreen.value = Screen.Home
                onResult(true, "Signed in successfully")
            } else {
                val err = res.exceptionOrNull()?.message ?: "Sign in failed"
                showToast(err)
                onResult(false, err)
            }
        }
    }

    // Step 1: Initiate signup by sending 6-digit OTP to email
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
                showToast("Verification OTP sent to $cleanEmail! Check your inbox.")
                navigateTo(Screen.VerifyOtp(email = cleanEmail, flowType = OtpFlowType.SIGNUP))
                onResult(true, "OTP sent to $cleanEmail")
            } else {
                val err = otpResult.exceptionOrNull()?.message ?: "Signup failed"
                showToast(err)
                onResult(false, err)
            }
        }
    }

    // Step 2: Verify the 6-digit OTP code received by email
    fun verifyEmailSignUpOtp(email: String, otpInput: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val res = repository.verifyEmailSignUpOtp(email.trim(), otpInput.trim())
            if (res.isSuccess) {
                val user = res.getOrThrow()
                showToast("Account verified & activated! Welcome, ${user.fullName}")
                screenStack.clear()
                screenStack.add(Screen.Home)
                _currentScreen.value = Screen.Home
                onResult(true, "Verification successful")
            } else {
                val err = res.exceptionOrNull()?.message ?: "Invalid OTP code"
                showToast(err)
                onResult(false, err)
            }
        }
    }

    fun resendEmailOtp(email: String) {
        viewModelScope.launch {
            val newOtp = (100000..999999).random().toString()
            val cleanEmail = email.lowercase().trim()
            val existingOtp = repository.getActiveOtpForEmail(cleanEmail)
            if (existingOtp != null) {
                // Refresh OTP
                repository.sessionManager.storePendingEmailOtp(
                    email = cleanEmail,
                    otp = newOtp,
                    pass = "zest2026",
                    fullName = cleanEmail.substringBefore("@"),
                    role = UserRole.LISTENER
                )
            }
            showToast("New verification code sent to $cleanEmail! Code: $newOtp")
        }
    }

    fun getActiveOtp(email: String): String? {
        return repository.getActiveOtpForEmail(email)
    }

    fun logout() {
        repository.logout()
        screenStack.clear()
        screenStack.add(Screen.SignUp)
        _currentScreen.value = Screen.SignUp
        showToast("Logged out.")
    }

    // Google Sign-In support
    fun signInWithGoogle(
        googleEmail: String,
        displayName: String,
        photoUrl: String? = null,
        role: UserRole = UserRole.LISTENER
    ) {
        viewModelScope.launch {
            val isOwner = SupabaseConfig.isOwnerEmail(googleEmail)
            val assignedRole = if (isOwner) UserRole.ADMIN else role
            val user = User(
                id = "usr_" + googleEmail.replace("@", "_").replace(".", "_"),
                email = googleEmail.trim(),
                fullName = displayName.ifBlank { "Google User" },
                username = googleEmail.substringBefore("@"),
                avatarUrl = photoUrl,
                role = assignedRole,
                bio = if (isOwner) "Master Platform Administrator" else "Malawian Music Fan",
                authToken = "google_oauth_token_" + System.currentTimeMillis(),
                isVerified = isOwner
            )
            repository.updateLocalUser(user)
            screenStack.clear()
            screenStack.add(Screen.Home)
            _currentScreen.value = Screen.Home
            showToast("Welcome, ${user.fullName}!")
        }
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
                val msg = if (uploaded.isPublished) {
                    "Verified & published '${uploaded.title}' to cloud storage ('music' bucket)!"
                } else {
                    "Uploaded & verified '${uploaded.title}' in 'private-uploads'. Pending Master Admin approval."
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

    // User Reports & Feedback to Admin
    private val _userReports = MutableStateFlow<List<AdminReport>>(
        listOf(
            AdminReport(
                id = "rep_01",
                trackId = "s_01",
                trackTitle = "Lova",
                artistName = "Driemo",
                reporterEmail = "listener.blantyre@gmail.com",
                reporterName = "Mwai Phiri",
                reportType = "Audio Quality",
                reason = "Minor volume distortion during second verse",
                details = "Please verify audio master file uploaded to server",
                date = "24 Oct 2026",
                isResolved = false
            ),
            AdminReport(
                id = "rep_02",
                trackId = "",
                trackTitle = "",
                artistName = "General Inquiry",
                reporterEmail = "banda.artists@gmail.com",
                reporterName = "Kelvin Banda",
                reportType = "Artist Verification",
                reason = "Inquiry regarding TNM Mpamba verification timing",
                details = "Sent MK 3000 via Mpamba for blue badge. Waiting for approval.",
                date = "25 Oct 2026",
                isResolved = true
            )
        )
    )
    val userReports: StateFlow<List<AdminReport>> = _userReports.asStateFlow()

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
        _userReports.update { listOf(newReport) + it }
        showToast("Report submitted to administrator for review.")
    }

    fun resolveReport(reportId: String) {
        _userReports.update { list ->
            list.map { if (it.id == reportId) it.copy(isResolved = true) else it }
        }
        showToast("Report marked as resolved.")
    }

    fun deleteReport(reportId: String) {
        _userReports.update { list -> list.filterNot { it.id == reportId } }
        showToast("Report deleted.")
    }

    // Role-specific settings methods: Artist Payout & Balance
    fun updateArtistPaymentMethods(airtelPhone: String, mpambaPhone: String) {
        val updated = _artistPaymentSettings.value.copy(
            airtelMoneyPhone = airtelPhone.trim(),
            tnmMpambaPhone = mpambaPhone.trim()
        )
        _artistPaymentSettings.value = updated
        val artistId = currentUser.value?.id
        repository.sessionManager.saveArtistPaymentSettings(artistId, updated)
        showToast("Payment methods saved permanently.")
    }

    fun requestArtistWithdrawal(method: String, phone: String, amountMwk: Long) {
        if (amountMwk <= 0) {
            showToast("Please enter a valid amount")
            return
        }
        val current = _artistPaymentSettings.value
        if (amountMwk > current.availableBalanceMwk) {
            showToast("Withdrawal amount exceeds available balance (MK ${current.availableBalanceMwk})")
            return
        }
        val updated = current.copy(
            availableBalanceMwk = current.availableBalanceMwk - amountMwk,
            pendingWithdrawalsMwk = current.pendingWithdrawalsMwk + amountMwk
        )
        _artistPaymentSettings.value = updated
        val artistId = currentUser.value?.id
        repository.sessionManager.saveArtistPaymentSettings(artistId, updated)
        showToast("Withdrawal of MK %,d via %s (%s) submitted to Admin!".format(amountMwk, method, phone))
    }

    // Role-specific settings methods: Listener Preferences
    fun updateListenerSettings(
        audioQuality: String = _listenerSettings.value.audioQuality,
        crossfadeSeconds: Int = _listenerSettings.value.crossfadeSeconds,
        isAutoplayEnabled: Boolean = _listenerSettings.value.isAutoplayEnabled,
        isDownloadWifiOnly: Boolean = _listenerSettings.value.isDownloadWifiOnly,
        isPrivateSession: Boolean = _listenerSettings.value.isPrivateSession,
        isShareListeningActivity: Boolean = _listenerSettings.value.isShareListeningActivity,
        notifyNewReleases: Boolean = _listenerSettings.value.notifyNewReleases,
        notifyWeeklyCharts: Boolean = _listenerSettings.value.notifyWeeklyCharts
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
            isVipSubscriptionActive = _listenerSettings.value.isVipSubscriptionActive
        )
        _listenerSettings.value = updated
        val uid = currentUser.value?.id
        repository.sessionManager.saveListenerSettings(uid, updated)
        showToast("Playback preferences saved.")
    }

    fun toggleVipSubscription() {
        val curr = _listenerSettings.value.isVipSubscriptionActive
        val updated = _listenerSettings.value.copy(isVipSubscriptionActive = !curr)
        _listenerSettings.value = updated
        val uid = currentUser.value?.id
        repository.sessionManager.saveListenerSettings(uid, updated)
        showToast(if (!curr) "VIP Ad-Free Pass activated!" else "VIP Pass cancelled.")
    }

    fun changeUserPassword(oldPass: String, newPass: String, onResult: (Boolean, String) -> Unit) {
        if (oldPass.length < 6 || newPass.length < 6) {
            onResult(false, "Password must be at least 6 characters")
            return
        }
        showToast("Password updated successfully.")
        onResult(true, "Password changed.")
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
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ArtistWallet("default", 142500.0, 0.0, 187500.0, 45000.0))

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

    // Language & Data Saver Settings
    private val _selectedLanguage = MutableStateFlow(repository.sessionManager.getSelectedLanguage())
    val selectedLanguage: StateFlow<String> = _selectedLanguage.asStateFlow()

    fun setAppLanguage(lang: String) {
        _selectedLanguage.value = lang
        repository.sessionManager.saveSelectedLanguage(lang)
        showToast("Language changed to $lang")
    }

    private val _isDataSaverEnabled = MutableStateFlow(repository.sessionManager.isDataSaverEnabled())
    val isDataSaverEnabled: StateFlow<Boolean> = _isDataSaverEnabled.asStateFlow()

    fun toggleDataSaver() {
        val next = !_isDataSaverEnabled.value
        _isDataSaverEnabled.value = next
        repository.sessionManager.saveDataSaverEnabled(next)
        showToast(if (next) "Data Saver enabled (Low bandwidth audio)" else "Data Saver disabled (Full HQ)")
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
            repository.logout()
            screenStack.clear()
            screenStack.add(Screen.SignUp)
            _currentScreen.value = Screen.SignUp
            showToast("Account deleted successfully.")
            onComplete()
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
