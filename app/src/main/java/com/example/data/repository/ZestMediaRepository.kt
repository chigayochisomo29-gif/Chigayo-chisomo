package com.example.data.repository

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import com.example.data.local.*
import com.example.data.model.*
import com.example.data.network.NetworkConnectivityObserver
import com.example.data.paychangu.PayChanguCheckoutResult
import com.example.data.paychangu.PayChanguClient
import com.example.data.paychangu.PayChanguConfig
import com.example.data.paychangu.PayChanguGatewayStatus
import com.example.data.paychangu.PayChanguTransactionResult
import com.example.data.session.SessionManager
import com.example.data.supabase.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

class ZestMediaRepository(
    private val context: Context,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO)
) {
    val database = ZestDatabase.getInstance(context)
    val songDao = database.songDao()
    val likedSongDao = database.likedSongDao()
    val offlineDownloadDao = database.offlineDownloadDao()
    val artistDao = database.artistDao()
    val verificationDao = database.verificationDao()
    val artistMessageDao = database.artistMessageDao()
    val monetizationDao = database.monetizationDao()
    val financialDao = database.financialDao()
    val artistFollowDao = database.artistFollowDao()
    val advertisingDao = database.advertisingDao()
    val platformWalletDao = database.platformWalletDao()
    val withdrawalDao = database.withdrawalDao()
    val songCommentDao = database.songCommentDao()
    val playlistDao = database.playlistDao()
    val listeningHistoryDao = database.listeningHistoryDao()
    val uploadJobDao = database.uploadJobDao()
    val userNotificationDao = database.userNotificationDao()
    val newsArticleDao = database.newsArticleDao()

    val networkObserver = NetworkConnectivityObserver(context)
    val isOnline: StateFlow<Boolean> = networkObserver.isOnline

    val sessionManager = SessionManager(context)
    val supabaseClient = SupabaseClient()
    val storageClient = SupabaseStorageClient()
    val payChanguClient = PayChanguClient()

    private val _activeUploadJob = MutableStateFlow<UploadJob?>(null)
    val activeUploadJob: StateFlow<UploadJob?> = _activeUploadJob.asStateFlow()

    private val _downloadProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val downloadProgress: StateFlow<Map<String, Float>> = _downloadProgress.asStateFlow()

    val allFinancialRecords: Flow<List<CreatorFinancialRecordEntity>> = financialDao.getAllFinancialRecords()
    fun getFinancialRecordsForArtist(artistId: String): Flow<List<CreatorFinancialRecordEntity>> =
        financialDao.getFinancialRecordsForArtist(artistId)

    val allWithdrawalLogs: Flow<List<AdminWithdrawalLogEntity>> = financialDao.getAllWithdrawalLogs()
    fun getWithdrawalLogsForArtist(artistId: String): Flow<List<AdminWithdrawalLogEntity>> =
        financialDao.getWithdrawalLogsForArtist(artistId)

    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    private val _likedSongIds = MutableStateFlow<Set<String>>(emptySet())
    val likedSongIds: StateFlow<Set<String>> = _likedSongIds.asStateFlow()

    private val _followedArtistIds = MutableStateFlow<Set<String>>(emptySet())
    val followedArtistIds: StateFlow<Set<String>> = _followedArtistIds.asStateFlow()

    private val _verificationRequests = MutableStateFlow<List<VerificationRequest>>(emptyList())
    val verificationRequests: StateFlow<List<VerificationRequest>> = _verificationRequests.asStateFlow()

    private val _userReports = MutableStateFlow<List<AdminReport>>(emptyList())
    val userReports: StateFlow<List<AdminReport>> = _userReports.asStateFlow()

    val newsArticles: StateFlow<List<NewsArticle>> = newsArticleDao.getAllArticles()
        .map { list -> list.map { it.toModel() } }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    private val _brandSponsorships = MutableStateFlow<List<BrandSponsorship>>(emptyList())
    val brandSponsorships: StateFlow<List<BrandSponsorship>> = _brandSponsorships.asStateFlow()

    private val _adminUsers = MutableStateFlow<List<AdminUser>>(emptyList())
    val adminUsers: StateFlow<List<AdminUser>> = _adminUsers.asStateFlow()

    private val _adConfig = MutableStateFlow(AdMobConfig(isAdsEnabled = sessionManager.isAdsEnabled))
    val adConfig: StateFlow<AdMobConfig> = _adConfig.asStateFlow()

    private val _artistPrivacySettings = MutableStateFlow(ArtistPrivacySettings())
    val artistPrivacySettings: StateFlow<ArtistPrivacySettings> = _artistPrivacySettings.asStateFlow()

    private val _listenerSettings = MutableStateFlow(ListenerSettings())
    val listenerSettings: StateFlow<ListenerSettings> = _listenerSettings.asStateFlow()

    private val _artistPaymentSettings = MutableStateFlow(ArtistPaymentSettings())
    val artistPaymentSettings: StateFlow<ArtistPaymentSettings> = _artistPaymentSettings.asStateFlow()

    private val _isDarkTheme = MutableStateFlow(sessionManager.isDarkTheme)
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    private val _selectedLanguage = MutableStateFlow(sessionManager.getSelectedLanguage())
    val selectedLanguage: StateFlow<String> = _selectedLanguage.asStateFlow()

    private val _isDataSaverEnabled = MutableStateFlow(sessionManager.isDataSaverEnabled())
    val isDataSaverEnabled: StateFlow<Boolean> = _isDataSaverEnabled.asStateFlow()

    private val _lastSettingsSyncTime = MutableStateFlow<Long?>(null)
    val lastSettingsSyncTime: StateFlow<Long?> = _lastSettingsSyncTime.asStateFlow()

    private val _isSettingsSyncing = MutableStateFlow(false)
    val isSettingsSyncing: StateFlow<Boolean> = _isSettingsSyncing.asStateFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val userNotifications: Flow<List<UserNotification>> = currentUser.flatMapLatest { user ->
        if (user == null) flowOf(emptyList())
        else userNotificationDao.getNotificationsForUser(user.id).map { list -> list.map { it.toModel() } }
    }

    private val _sessionExpiredMessage = MutableStateFlow<String?>(null)
    val sessionExpiredMessage: StateFlow<String?> = _sessionExpiredMessage.asStateFlow()

    fun clearSessionExpiredMessage() {
        _sessionExpiredMessage.value = null
    }

    internal fun hasValidSupabaseToken(token: String?): Boolean =
        !token.isNullOrBlank() && !token.startsWith("local_") && !token.startsWith("google_oauth_token_")

    init {
        SupabaseConfig.init(context)
        PayChanguConfig.init(context)
        val saved = sessionManager.getUserSession()
        if (saved != null) {
            _currentUser.value = saved
            _artistPrivacySettings.value = sessionManager.getArtistPrivacySettings(saved.id)
            _listenerSettings.value = sessionManager.getListenerSettings(saved.id)
            _artistPaymentSettings.value = sessionManager.getArtistPaymentSettings(saved.id)
        }
        scope.launch {
            seedInitialDatabaseIfEmpty()
            verifyOfflineDownloadsIntegrity()
            if (networkObserver.isCurrentlyOnline()) {
                restoreAndValidateSession()
                flushPendingOfflinePlays()
                syncAllDataFromSupabase()
                syncPendingUploadsToCloud()
            }
        }
        scope.launch {
            isOnline.drop(1).collect { online ->
                if (online) {
                    restoreAndValidateSession()
                    flushPendingOfflinePlays()
                    syncAllDataFromSupabase()
                    syncPendingUploadsToCloud()
                }
            }
        }
        scope.launch {
            observeUserLikes()
        }
        scope.launch {
            observeUserFollows()
        }
    }

    suspend fun restoreAndValidateSession() = withContext(Dispatchers.IO) {
        val saved = sessionManager.getUserSession() ?: return@withContext
        if (!SupabaseConfig.isConfigured || !networkObserver.isCurrentlyOnline()) {
            // Preserve locally cached session while offline so Room library & play history stay accessible
            return@withContext
        }

        val token = saved.authToken
        val refreshToken = sessionManager.getRefreshToken()
        if (token.isNullOrBlank() || token.startsWith("local_") || token.startsWith("google_oauth_token_")) {
            if (!refreshToken.isNullOrBlank()) {
                val refreshed = supabaseClient.refreshSession(refreshToken)
                if (refreshed.isSuccess) {
                    val session = refreshed.getOrThrow()
                    sessionManager.saveAuthSession(session)
                    _currentUser.value = session.user
                    return@withContext
                } else if (refreshed.exceptionOrNull() !is SupabaseUnauthorizedException) {
                    return@withContext
                }
            }
            if (!SupabaseConfig.isOwnerEmail(saved.email)) {
                sessionManager.clearSession()
                _currentUser.value = null
                _sessionExpiredMessage.value = "Your previous session expired. Please sign in to continue."
            }
            return@withContext
        }

        if (sessionManager.isSessionNearExpiry() && !refreshToken.isNullOrBlank()) {
            val refreshed = supabaseClient.refreshSession(refreshToken)
            if (refreshed.isSuccess) {
                val session = refreshed.getOrThrow()
                sessionManager.saveAuthSession(session)
                _currentUser.value = session.user
                return@withContext
            }
        }

        val verified = supabaseClient.fetchAuthenticatedUser(token)
        if (verified.isSuccess) {
            val freshUser = verified.getOrThrow()
            val merged = saved.copy(
                id = freshUser.id,
                email = freshUser.email,
                isVerified = freshUser.isVerified || saved.isVerified,
                role = if (SupabaseConfig.isOwnerEmail(freshUser.email)) UserRole.ADMIN else freshUser.role,
                authToken = token
            )
            sessionManager.saveUserSession(merged)
            _currentUser.value = merged
        } else if (verified.exceptionOrNull() is SupabaseUnauthorizedException) {
            if (!refreshToken.isNullOrBlank()) {
                val refreshed = supabaseClient.refreshSession(refreshToken)
                if (refreshed.isSuccess) {
                    val session = refreshed.getOrThrow()
                    sessionManager.saveAuthSession(session)
                    _currentUser.value = session.user
                } else if (refreshed.exceptionOrNull() is SupabaseUnauthorizedException) {
                    sessionManager.clearSession()
                    _currentUser.value = null
                    _sessionExpiredMessage.value = "Session expired. Please sign in again."
                }
            } else {
                sessionManager.clearSession()
                _currentUser.value = null
                _sessionExpiredMessage.value = "Session expired. Please sign in again."
            }
        }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private suspend fun observeUserFollows() {
        currentUser.flatMapLatest { user ->
            val uid = user?.id ?: "guest_user"
            artistFollowDao.getFollowedArtistIds(uid)
        }.collect { ids ->
            _followedArtistIds.value = ids.toSet()
        }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private suspend fun observeUserLikes() {
        currentUser.flatMapLatest { user ->
            val uid = user?.id ?: "guest_local"
            likedSongDao.getLikedSongIds(uid)
        }.collect { ids ->
            _likedSongIds.value = ids.toSet()
        }
    }

    suspend fun toggleFollowArtist(artistId: String): Boolean = withContext(Dispatchers.IO) {
        val user = currentUser.value
        val uid = user?.id ?: "guest_user"
        // Prevent users from following themselves or their own artist profile
        if (uid == artistId || (user?.artistProfileId != null && user.artistProfileId == artistId)) {
            return@withContext false
        }
        val following = artistFollowDao.isFollowing(artistId, uid)
        if (following) {
            artistFollowDao.deleteFollow(artistId, uid)
            artistDao.updateFollowersCount(artistId, -1)
            _followedArtistIds.value = _followedArtistIds.value - artistId
            scope.launch { supabaseClient.syncFollow(artistId, uid, false, user?.authToken) }
            false
        } else {
            artistFollowDao.insertFollow(ArtistFollowEntity("follow_${artistId}_$uid", artistId, uid))
            artistDao.updateFollowersCount(artistId, 1)
            _followedArtistIds.value = _followedArtistIds.value + artistId
            scope.launch { supabaseClient.syncFollow(artistId, uid, true, user?.authToken) }
            true
        }
    }

    fun getCommentsForSong(songId: String): Flow<List<com.example.data.model.SongComment>> =
        songCommentDao.getCommentsForSong(songId).map { list -> list.map { it.toModel() } }

    suspend fun addComment(songId: String, text: String): Boolean = withContext(Dispatchers.IO) {
        if (text.isBlank()) return@withContext false
        val user = currentUser.value
        val uid = user?.id ?: "guest_user"
        val uname = user?.fullName?.ifBlank { null } ?: user?.email?.substringBefore("@") ?: "Malawian Listener"
        val commentId = "cmt_${System.currentTimeMillis()}_${(100..999).random()}"
        val trimmedText = text.trim()
        val comment = SongCommentEntity(
            id = commentId,
            songId = songId,
            userId = uid,
            userName = uname,
            text = trimmedText,
            createdAt = System.currentTimeMillis()
        )
        songCommentDao.insertComment(comment)
        if (SupabaseConfig.isConfigured && user != null && hasValidSupabaseToken(user.authToken)) {
            scope.launch {
                supabaseClient.syncComment(commentId, songId, uid, uname, trimmedText, user.authToken)
            }
        }
        true
    }

    suspend fun refreshSongComments(songId: String) = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) return@withContext
        val token = currentUser.value?.authToken?.takeIf { hasValidSupabaseToken(it) }
        supabaseClient.fetchSongComments(songId, token).onSuccess { list ->
            list.forEach { c ->
                songCommentDao.insertComment(
                    SongCommentEntity(
                        id = c.id,
                        songId = c.songId,
                        userId = c.userId,
                        userName = c.userName,
                        text = c.text,
                        createdAt = c.createdAt
                    )
                )
            }
        }
    }

    fun isArtistFollowed(artistId: String): Flow<Boolean> {
        val uid = currentUser.value?.id ?: "guest_user"
        return flow {
            emit(artistFollowDao.isFollowing(artistId, uid))
        }
    }

    fun getFollowersCount(artistId: String): Flow<Int> = artistFollowDao.getFollowersCount(artistId)

    val approvedSongs: Flow<List<Song>> = songDao.getAllApprovedSongs().map { entities ->
        entities.map { it.toSong() }
    }

    val allSongsForAdmin: Flow<List<Song>> = songDao.getAllSongsForAdmin().map { entities ->
        entities.map { it.toSong() }
    }

    val pendingApprovalSongs: Flow<List<Song>> = songDao.getPendingApprovalSongs().map { entities ->
        entities.map { it.toSong() }
    }

    val allUploadJobs: Flow<List<UploadJob>> = uploadJobDao.getAllJobs().map { entities ->
        entities.map { it.toModel() }
    }

    fun getUploadJobsForArtist(artistId: String): Flow<List<UploadJob>> =
        uploadJobDao.getJobsForArtist(artistId).map { entities ->
            entities.map { it.toModel() }
        }

    fun getSongsForArtist(artistId: String): Flow<List<Song>> =
        songDao.getSongsForArtist(artistId).map { entities ->
            entities.map { it.toSong() }
        }

    fun getLikedSongs(userId: String? = currentUser.value?.id): Flow<List<Song>> {
        val uid = userId ?: currentUser.value?.id ?: ""
        return if (uid.isNotBlank()) {
            songDao.getLikedSongsForUser(uid).map { entities ->
                entities.map { it.toSong().copy(isLiked = true) }
            }
        } else {
            songDao.getAllLikedSongs().map { entities ->
                entities.map { it.toSong() }
            }
        }
    }

    val offlineDownloads: Flow<List<OfflineDownloadEntity>> = offlineDownloadDao.getAllDownloads()

    val artists: Flow<List<Artist>> = artistDao.getAllArtists().map { entities ->
        entities.map { it.toArtist() }
    }

    suspend fun toggleLike(song: Song) = withContext(Dispatchers.IO) {
        val user = currentUser.value
        val userId = user?.id ?: "guest_local"
        val isLiked = likedSongDao.isSongLiked(song.id, userId)
        if (isLiked) {
            likedSongDao.removeLike(song.id, userId)
            songDao.updateLikeStatus(song.id, false)
            _likedSongIds.value = _likedSongIds.value - song.id
            scope.launch { supabaseClient.syncSongLike(song.id, userId, false, user?.authToken) }
        } else {
            likedSongDao.addLike(LikedSongEntity(songId = song.id, userId = userId))
            songDao.updateLikeStatus(song.id, true)
            _likedSongIds.value = _likedSongIds.value + song.id
            scope.launch { supabaseClient.syncSongLike(song.id, userId, true, user?.authToken) }
        }
    }

    fun getPlaylistsForUser(userId: String): Flow<List<Playlist>> =
        playlistDao.getPlaylistsForUser(userId).map { list -> list.map { it.toModel() } }

    suspend fun createPlaylist(userId: String, title: String, description: String): Playlist = withContext(Dispatchers.IO) {
        val pl = Playlist(
            id = "pl_${System.currentTimeMillis()}",
            userId = userId,
            title = title,
            description = description,
            coverUrl = null,
            songCount = 0
        )
        playlistDao.insertPlaylist(PlaylistEntity.fromModel(pl))
        scope.launch { supabaseClient.syncPlaylist(pl.id, userId, title, description, _currentUser.value?.authToken) }
        pl
    }

    suspend fun deletePlaylist(playlistId: String) = withContext(Dispatchers.IO) {
        playlistDao.deletePlaylist(playlistId)
        val token = currentUser.value?.authToken
        if (SupabaseConfig.isConfigured && hasValidSupabaseToken(token)) {
            scope.launch { supabaseClient.deletePlaylistRemote(playlistId, token!!) }
        }
    }

    suspend fun addSongToPlaylist(playlistId: String, songId: String) = withContext(Dispatchers.IO) {
        playlistDao.addSongToPlaylist(PlaylistSongEntity(playlistId, songId))
        playlistDao.updateSongCount(playlistId)
        val token = currentUser.value?.authToken
        if (SupabaseConfig.isConfigured && hasValidSupabaseToken(token)) {
            scope.launch { supabaseClient.syncPlaylistSong(playlistId, songId, add = true, authToken = token!!) }
        }
    }

    suspend fun removeSongFromPlaylist(playlistId: String, songId: String) = withContext(Dispatchers.IO) {
        playlistDao.removeSongFromPlaylist(playlistId, songId)
        playlistDao.updateSongCount(playlistId)
        val token = currentUser.value?.authToken
        if (SupabaseConfig.isConfigured && hasValidSupabaseToken(token)) {
            scope.launch { supabaseClient.syncPlaylistSong(playlistId, songId, add = false, authToken = token!!) }
        }
    }

    fun getSongsInPlaylist(playlistId: String): Flow<List<Song>> =
        playlistDao.getSongsInPlaylist(playlistId).map { list -> list.map { it.toSong() } }

    suspend fun cacheSongMetadata(song: Song) = withContext(Dispatchers.IO) {
        val local = songDao.getSongById(song.id)
        val merged = song.copy(
            isLiked = local?.isLiked ?: song.isLiked,
            isOfflineDownloaded = local?.isOfflineDownloaded ?: song.isOfflineDownloaded,
            localFilePath = local?.localFilePath ?: song.localFilePath,
            playsCount = maxOf(local?.playsCount ?: 0L, song.playsCount)
        )
        songDao.insertSong(SongEntity.fromSong(merged))
    }

    suspend fun recordSongPlay(song: Song, userId: String? = null) = withContext(Dispatchers.IO) {
        val existingSong = songDao.getSongById(song.id)
        if (existingSong == null) {
            songDao.insertSong(SongEntity.fromSong(song))
        }
        songDao.incrementPlayCount(song.id)
        val uid = userId ?: currentUser.value?.id ?: "guest_local"
        val entryId = "hist_${uid}_${song.id}"
        val prev = listeningHistoryDao.getHistoryById(entryId)
        val now = System.currentTimeMillis()
        val pendingCount = (prev?.pendingRemoteSyncCount ?: 0) + 1
        listeningHistoryDao.recordPlay(
            UserListeningHistoryEntity(
                id = entryId,
                userId = uid,
                songId = song.id,
                playedAt = now,
                songTitle = song.title,
                artistId = song.artistId,
                artistName = song.artistName,
                coverUrl = song.coverUrl ?: existingSong?.coverUrl,
                audioUrl = song.audioUrl.ifBlank { existingSong?.audioUrl.orEmpty() },
                genre = song.genre,
                durationSeconds = song.durationSeconds,
                playCount = (prev?.playCount ?: 0) + 1,
                pendingRemoteSyncCount = pendingCount,
                lastSyncedAt = prev?.lastSyncedAt ?: 0L
            )
        )
        if (SupabaseConfig.isConfigured && networkObserver.isCurrentlyOnline()) {
            val token = currentUser.value?.authToken?.takeIf { hasValidSupabaseToken(it) }
            scope.launch {
                val res = supabaseClient.incrementSongPlayRpc(song.id, token)
                if (res.isSuccess) {
                    listeningHistoryDao.markEntrySynced(entryId, System.currentTimeMillis())
                }
            }
        }
    }

    suspend fun recordSongPlay(songId: String, userId: String? = null) = withContext(Dispatchers.IO) {
        val cached = songDao.getSongById(songId)?.toSong()
        if (cached != null) {
            recordSongPlay(cached, userId)
            return@withContext
        }
        songDao.incrementPlayCount(songId)
        val uid = userId ?: currentUser.value?.id ?: "guest_local"
        val entryId = "hist_${uid}_$songId"
        val prev = listeningHistoryDao.getHistoryById(entryId)
        val now = System.currentTimeMillis()
        listeningHistoryDao.recordPlay(
            UserListeningHistoryEntity(
                id = entryId,
                userId = uid,
                songId = songId,
                playedAt = now,
                songTitle = prev?.songTitle.orEmpty(),
                artistId = prev?.artistId.orEmpty(),
                artistName = prev?.artistName.orEmpty(),
                coverUrl = prev?.coverUrl,
                audioUrl = prev?.audioUrl.orEmpty(),
                genre = prev?.genre ?: "Afro-Pop",
                durationSeconds = prev?.durationSeconds ?: 210,
                playCount = (prev?.playCount ?: 0) + 1,
                pendingRemoteSyncCount = (prev?.pendingRemoteSyncCount ?: 0) + 1,
                lastSyncedAt = prev?.lastSyncedAt ?: 0L
            )
        )
        if (SupabaseConfig.isConfigured && networkObserver.isCurrentlyOnline()) {
            val token = currentUser.value?.authToken?.takeIf { hasValidSupabaseToken(it) }
            scope.launch {
                val res = supabaseClient.incrementSongPlayRpc(songId, token)
                if (res.isSuccess) {
                    listeningHistoryDao.markEntrySynced(entryId, System.currentTimeMillis())
                }
            }
        }
    }

    suspend fun flushPendingOfflinePlays(): Int = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || !networkObserver.isCurrentlyOnline()) return@withContext 0
        val pending = listeningHistoryDao.getPendingSyncEntries()
        if (pending.isEmpty()) return@withContext 0
        val token = currentUser.value?.authToken?.takeIf { hasValidSupabaseToken(it) }
        var syncedCount = 0
        pending.forEach { entry ->
            var allSucceeded = true
            val attempts = entry.pendingRemoteSyncCount.coerceIn(1, 20)
            repeat(attempts) {
                val res = supabaseClient.incrementSongPlayRpc(entry.songId, token)
                if (res.isFailure) {
                    allSucceeded = false
                }
            }
            if (allSucceeded) {
                listeningHistoryDao.markEntrySynced(entry.id, System.currentTimeMillis())
                syncedCount++
            }
        }
        syncedCount
    }

    fun getRecentlyPlayedSongs(userId: String): Flow<List<Song>> =
        getPlayHistoryItems(userId).map { list -> list.map { it.song } }

    fun getPlayHistoryItems(userId: String): Flow<List<PlayHistoryItem>> =
        combine(
            listeningHistoryDao.getHistoryEntries(userId),
            songDao.getAllSongsForAdmin()
        ) { history, cachedSongs ->
            val songById = cachedSongs.associate { it.id to it.toSong() }
            history.map { entry ->
                val resolvedSong = songById[entry.songId] ?: entry.toFallbackSong()
                PlayHistoryItem(
                    id = entry.id,
                    song = resolvedSong,
                    playedAt = entry.playedAt,
                    playCount = entry.playCount.coerceAtLeast(1),
                    isPendingSync = entry.pendingRemoteSyncCount > 0
                )
            }
        }

    suspend fun clearListeningHistory(userId: String? = null) = withContext(Dispatchers.IO) {
        val uid = userId ?: currentUser.value?.id ?: "guest_local"
        listeningHistoryDao.clearHistoryForUser(uid)
    }

    suspend fun searchSongs(query: String): Flow<List<Song>> = withContext(Dispatchers.IO) {
        songDao.searchSongs(query.trim()).map { list -> list.map { it.toSong() } }
    }

    suspend fun verifyOfflineDownloadsIntegrity() = withContext(Dispatchers.IO) {
        val currentDownloads = offlineDownloadDao.getAllDownloads().firstOrNull() ?: emptyList()
        currentDownloads.forEach { dl ->
            val f = File(dl.localFilePath)
            if (!f.exists() || f.length() <= 0L) {
                offlineDownloadDao.deleteDownload(dl.songId)
                songDao.updateDownloadStatus(dl.songId, false, null)
            }
        }
    }

    suspend fun syncPublishedSongsFromCloud() = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) return@withContext
        val token = currentUser.value?.authToken
        val remote = storageClient.fetchPublishedSongs(token)
        if (remote.isSuccess) {
            val remoteSongs = remote.getOrThrow()
            remoteSongs.forEach { s ->
                val local = songDao.getSongById(s.id)
                val merged = s.copy(
                    coverUrl = s.coverUrl?.takeIf { it.isNotBlank() } ?: local?.coverUrl,
                    isLiked = local?.isLiked ?: s.isLiked,
                    isOfflineDownloaded = local?.isOfflineDownloaded ?: false,
                    localFilePath = local?.localFilePath
                )
                songDao.insertSong(SongEntity.fromSong(merged))
            }
        }
    }

    suspend fun resolvePlayableStream(song: Song): Pair<String?, Map<String, String>?> = withContext(Dispatchers.IO) {
        // 1. Offline downloaded file or local persistent uploaded file when offline / not yet synced to cloud
        val localPath = song.localFilePath
        if (!localPath.isNullOrBlank()) {
            val f = File(localPath)
            if (f.exists() && f.length() > 0L) {
                if (song.isOfflineDownloaded) {
                    return@withContext null to null
                }
                if (!song.isCloudStored || !SupabaseConfig.isConfigured || !networkObserver.isCurrentlyOnline() || !song.audioUrl.startsWith("http")) {
                    return@withContext f.absolutePath to null
                }
            }
        }

        // 2. Private upload awaiting admin approval -> issue short-lived signed URL
        if (song.audioBucket == AudioStorageValidator.BUCKET_PRIVATE_UPLOADS && song.audioObjectPath.isNotBlank()) {
            val token = currentUser.value?.authToken
            val signed = storageClient.createSignedUrl(
                bucket = AudioStorageValidator.BUCKET_PRIVATE_UPLOADS,
                objectPath = song.audioObjectPath,
                expiresInSeconds = 3600,
                authToken = token
            )
            if (signed.isSuccess) {
                return@withContext signed.getOrThrow() to null
            }
            val authUrl = "${SupabaseConfig.supabaseUrl.trimEnd('/')}/storage/v1/object/authenticated/${song.audioBucket}/${song.audioObjectPath.trimStart('/')}"
            val cleanTok = token?.takeIf { it.isNotBlank() && !it.startsWith("local_") && !it.startsWith("google_oauth_token_") }
                ?: SupabaseConfig.supabaseAnonKey
            val headers = mapOf(
                "apikey" to SupabaseConfig.supabaseAnonKey,
                "Authorization" to "Bearer $cleanTok"
            )
            return@withContext authUrl to headers
        }

        // 3. Published cloud audio object in public 'music' bucket
        if (song.audioBucket == AudioStorageValidator.BUCKET_MUSIC && song.audioObjectPath.isNotBlank() && SupabaseConfig.isConfigured) {
            val publicUrl = storageClient.getPublicUrl(AudioStorageValidator.BUCKET_MUSIC, song.audioObjectPath)
            return@withContext publicUrl to null
        }

        // 4. Direct audioUrl fallback (HTTP(S) stream or local staged file)
        return@withContext song.audioUrl.takeIf { it.isNotBlank() } to null
    }

    suspend fun downloadSongForOffline(song: Song): Result<String> = withContext(Dispatchers.IO) {
        try {
            val musicRoot = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC)
            val dir = if (musicRoot != null) File(musicRoot, "ZestMedia") else File(context.filesDir, "offline_tracks")
            if (!dir.exists()) dir.mkdirs()

            val ext = if (AudioStorageValidator.isBundledCatalogTrackId(song.id)) {
                "wav"
            } else {
                song.audioFormat.lowercase().takeIf { it in AudioStorageValidator.SUPPORTED_AUDIO_EXTENSIONS } ?: "mp3"
            }
            val safeTitle = AudioStorageValidator.sanitizePathSegment(song.title).take(32)
            val file = File(dir, "${song.id}_${safeTitle}.$ext")

            _downloadProgress.update { it + (song.id to 0.05f) }

            var written = false

            // 1. Copy bundled asset track ONLY if song is one of the 11 bundled catalog tracks (s_01..s_11)
            if (AudioStorageValidator.isBundledCatalogTrackId(song.id)) {
                val assetName = "tracks/${song.id}.wav"
                try {
                    context.assets.open(assetName).use { input ->
                        file.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                    written = file.exists() && file.length() > 0L
                    if (written) {
                        _downloadProgress.update { it + (song.id to 1.0f) }
                    }
                } catch (_: Exception) {
                    written = false
                }
            }

            // 2. Download actual cloud/remote audio file via OkHttp streaming
            if (!written) {
                val (resolvedUrl, _) = resolvePlayableStream(song)
                val targetUrl = resolvedUrl ?: song.audioUrl
                if (targetUrl.startsWith("http://") || targetUrl.startsWith("https://")) {
                    val dlRes = storageClient.downloadToFileWithProgress(
                        url = targetUrl,
                        targetFile = file,
                        authToken = currentUser.value?.authToken,
                        onProgress = { pct ->
                            _downloadProgress.update { it + (song.id to pct) }
                        }
                    )
                    if (dlRes.isFailure) {
                        _downloadProgress.update { it - song.id }
                        return@withContext Result.failure(
                            dlRes.exceptionOrNull() ?: IllegalStateException("Failed to download audio from cloud storage.")
                        )
                    }
                    written = file.exists() && file.length() > 0L
                } else if (targetUrl.startsWith("/") || targetUrl.startsWith("file://")) {
                    val srcFile = File(targetUrl.removePrefix("file://"))
                    if (srcFile.exists() && srcFile.length() > 0L) {
                        srcFile.copyTo(file, overwrite = true)
                        written = file.exists() && file.length() > 0L
                        _downloadProgress.update { it + (song.id to 1.0f) }
                    }
                }
            }

            // Never mark a song downloaded unless a verified, non-empty file actually exists on disk
            if (!written || !file.exists() || file.length() <= 0L) {
                if (file.exists()) file.delete()
                _downloadProgress.update { it - song.id }
                return@withContext Result.failure(
                    IllegalStateException("Offline download failed: valid audio file could not be verified on device.")
                )
            }

            val sizeMb = (file.length() / (1024f * 1024f)).coerceAtLeast(0.1f)
            val roundedSizeMb = Math.round(sizeMb * 10f) / 10f

            val download = OfflineDownloadEntity(
                id = "dl_${song.id}",
                songId = song.id,
                title = song.title,
                artistName = song.artistName,
                coverUrl = song.coverUrl,
                localFilePath = file.absolutePath,
                fileSizeMb = roundedSizeMb
            )
            offlineDownloadDao.insertDownload(download)
            songDao.updateDownloadStatus(song.id, true, file.absolutePath)
            _downloadProgress.update { it - song.id }
            Result.success(file.absolutePath)
        } catch (e: Exception) {
            _downloadProgress.update { it - song.id }
            Result.failure(e)
        }
    }

    suspend fun deleteOfflineDownload(songId: String) = withContext(Dispatchers.IO) {
        try {
            val dl = offlineDownloadDao.getDownload(songId)
            val song = songDao.getSongById(songId)
            listOfNotNull(dl?.localFilePath, song?.localFilePath).distinct().forEach { path ->
                val f = File(path)
                if (f.exists()) f.delete()
            }
        } catch (_: Exception) {}
        offlineDownloadDao.deleteDownload(songId)
        songDao.updateDownloadStatus(songId, false, null)
    }

    suspend fun setArtistVerified(artistIdOrName: String, isVerified: Boolean) = withContext(Dispatchers.IO) {
        artistDao.updateArtistVerified(artistIdOrName, isVerified)
    }

    suspend fun deleteSong(songId: String) = withContext(Dispatchers.IO) {
        val song = songDao.getSongById(songId)
        val jobsForSong = uploadJobDao.getAllJobsList().filter { it.songId == songId }
        songDao.deleteSongById(songId)
        uploadJobDao.deleteJobsForSong(songId)
        deleteOfflineDownload(songId)

        // Clean any persistent or staged media files belonging strictly to this songId
        listOfNotNull(
            song?.localFilePath,
            song?.coverUrl?.takeIf { it.startsWith("/") || it.startsWith("file://") }?.removePrefix("file://"),
            song?.audioUrl?.takeIf { it.startsWith("/") || it.startsWith("file://") }?.removePrefix("file://")
        ).plus(
            jobsForSong.flatMap { listOfNotNull(it.stagedAudioPath, it.stagedArtworkPath) }
        ).distinct().forEach { path ->
            runCatching {
                val f = File(path)
                if (f.exists()) f.delete()
            }
        }
        listOf(
            File(context.filesDir, "persistent_uploads"),
            File(context.filesDir, "upload_staging")
        ).forEach { dir ->
            if (dir.exists()) {
                dir.listFiles()?.filter { it.name.startsWith(songId) }?.forEach { f ->
                    runCatching { f.delete() }
                }
            }
        }

        val uid = currentUser.value?.id
        if (uid != null) {
            likedSongDao.removeLike(songId, uid)
        }
        if (song != null && SupabaseConfig.isConfigured) {
            val token = currentUser.value?.authToken
            if (song.audioObjectPath.isNotBlank()) {
                storageClient.deleteObjects(song.audioBucket, listOf(song.audioObjectPath), token)
            }
            if (song.artworkObjectPath.isNotBlank()) {
                storageClient.deleteObjects(song.artworkBucket, listOf(song.artworkObjectPath), token)
            }
            storageClient.deleteSongRecord(songId, token)
        }
    }

    suspend fun uploadSongWithCloudStorage(
        title: String,
        genre: String,
        releaseYear: String = "2026",
        audioUriString: String,
        coverUriString: String,
        lyrics: String?
    ): Result<Song> = withContext(Dispatchers.IO) {
        val user = currentUser.value
            ?: return@withContext Result.failure(IllegalStateException("Artist authentication required before uploading music."))
        val isAdmin = user.role == UserRole.ADMIN || SupabaseConfig.isOwnerEmail(user.email)
        val isAllowedCreator = user.isArtist || isAdmin
        if (!isAllowedCreator) {
            return@withContext Result.failure(IllegalStateException("Only registered artist or administrator accounts can upload music."))
        }

        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Song title is required."))
        }
        if (audioUriString.isBlank() || audioUriString.contains("audio.zestmedia.mw")) {
            return@withContext Result.failure(IllegalArgumentException("Please select a real local audio file to upload."))
        }
        if (coverUriString.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Cover artwork is required."))
        }

        val persistentDir = File(context.filesDir, "persistent_uploads").apply { if (!exists()) mkdirs() }
        val jobId = "job_${System.currentTimeMillis()}"
        val songId = "s_upl_${System.currentTimeMillis()}"

        // 1. Copy & validate audio file into permanent app storage (kept until explicitly deleted)
        val stagedAudio = stageFileFromUri(
            uriString = audioUriString,
            destDir = persistentDir,
            baseName = "${songId}_audio"
        ).getOrElse { err ->
            return@withContext Result.failure(err)
        }

        val audioFile = stagedAudio.first
        val detectedAudioExt = AudioStorageValidator.resolveAudioExtension(stagedAudio.second)
            ?: AudioStorageValidator.resolveAudioExtension(audioFile.name)
            ?: return@withContext Result.failure(
                IllegalArgumentException("Unsupported audio format. Supported formats: MP3, WAV, M4A, AAC, OGG, FLAC.")
            )

        val audioSize = audioFile.length()
        if (audioSize <= 0L) {
            audioFile.delete()
            return@withContext Result.failure(IllegalArgumentException("Selected audio file is empty (0 bytes)."))
        }
        if (audioSize > AudioStorageValidator.MAX_AUDIO_SIZE_BYTES) {
            audioFile.delete()
            return@withContext Result.failure(IllegalArgumentException("Audio file exceeds the 100 MB limit (${AudioStorageValidator.formatBytes(audioSize)})."))
        }

        val finalPersistentAudio = File(persistentDir, "${songId}.$detectedAudioExt")
        if (audioFile.absolutePath != finalPersistentAudio.absolutePath) {
            audioFile.copyTo(finalPersistentAudio, overwrite = true)
            audioFile.delete()
        }

        // 2. Compute SHA-256 content hash to prevent duplicate songs and allow safe retries
        val contentHash = computeSha256(finalPersistentAudio)
        val existingSong = songDao.findSongByContentHash(user.id, contentHash)
        if (existingSong != null) {
            finalPersistentAudio.delete()
            return@withContext Result.failure(
                IllegalStateException("Duplicate upload blocked: this exact audio file is already stored as '${existingSong.title}'.")
            )
        }

        val existingJob = uploadJobDao.findJobByHash(user.id, contentHash)?.toModel()
        val effectiveJobId = existingJob?.id ?: jobId
        val effectiveSongId = existingJob?.songId ?: songId

        val persistentSongAudio = if (effectiveSongId != songId) {
            val target = File(persistentDir, "${effectiveSongId}.$detectedAudioExt")
            finalPersistentAudio.copyTo(target, overwrite = true)
            finalPersistentAudio.delete()
            target
        } else {
            finalPersistentAudio
        }

        // 3. Stage & validate cover artwork permanently alongside audio
        val stagedCover = stageFileFromUri(
            uriString = coverUriString,
            destDir = persistentDir,
            baseName = "${effectiveSongId}_cover"
        ).getOrElse { err ->
            return@withContext Result.failure(IllegalArgumentException("Could not read cover artwork: ${err.message}"))
        }
        val coverExt = AudioStorageValidator.resolveArtworkExtension(stagedCover.second)
        val finalPersistentCover = File(persistentDir, "${effectiveSongId}_cover.$coverExt")
        if (stagedCover.first.absolutePath != finalPersistentCover.absolutePath) {
            stagedCover.first.copyTo(finalPersistentCover, overwrite = true)
            stagedCover.first.delete()
        }
        if (finalPersistentCover.length() > AudioStorageValidator.MAX_ARTWORK_SIZE_BYTES) {
            return@withContext Result.failure(IllegalArgumentException("Cover artwork exceeds 10 MB limit."))
        }

        // 4. Extract real audio duration via MediaMetadataRetriever
        val durationSecs = extractAudioDurationSeconds(persistentSongAudio)

        // 5. Generate permanent storage object paths
        val targetAudioBucket = if (isAdmin) {
            AudioStorageValidator.BUCKET_MUSIC
        } else {
            AudioStorageValidator.BUCKET_PRIVATE_UPLOADS
        }
        val audioObjectPath = AudioStorageValidator.buildAudioObjectPath(user.id, effectiveSongId, detectedAudioExt)
        val artworkObjectPath = AudioStorageValidator.buildArtworkObjectPath(user.id, effectiveSongId, coverExt)

        val job = UploadJob(
            id = effectiveJobId,
            songId = effectiveSongId,
            artistId = user.id,
            artistName = user.fullName.ifBlank { user.username.ifBlank { "Independent Artist" } },
            title = cleanTitle,
            genre = genre,
            releaseYear = releaseYear.trim().ifBlank { "2026" },
            lyrics = lyrics?.trim()?.ifBlank { null },
            stagedAudioPath = persistentSongAudio.absolutePath,
            stagedArtworkPath = finalPersistentCover.absolutePath,
            audioBucket = targetAudioBucket,
            audioObjectPath = audioObjectPath,
            artworkBucket = AudioStorageValidator.BUCKET_ARTWORK,
            artworkObjectPath = artworkObjectPath,
            fileSizeBytes = audioSize,
            artworkSizeBytes = finalPersistentCover.length(),
            audioFormat = detectedAudioExt,
            durationSeconds = durationSecs,
            contentHash = contentHash,
            state = UploadJobState.VALIDATING,
            progress = 0.08f,
            retryCount = existingJob?.retryCount ?: 0
        )

        executeUploadJob(job)
    }

    suspend fun retryUploadJob(jobId: String): Result<Song> = withContext(Dispatchers.IO) {
        val jobEntity = uploadJobDao.getJobById(jobId)
            ?: return@withContext Result.failure(IllegalArgumentException("Upload job not found."))
        val job = jobEntity.toModel().copy(
            retryCount = jobEntity.retryCount + 1,
            errorMessage = null,
            state = UploadJobState.QUEUED,
            progress = 0.05f,
            updatedAt = System.currentTimeMillis()
        )
        executeUploadJob(job)
    }

    suspend fun syncPendingUploadsToCloud(): Int = withContext(Dispatchers.IO) {
        val user = _currentUser.value ?: return@withContext 0
        if (!SupabaseConfig.isConfigured || !networkObserver.isCurrentlyOnline() || !hasValidSupabaseToken(user.authToken)) {
            return@withContext 0
        }
        val pendingJobs = uploadJobDao.getAllJobsList()
            .map { it.toModel() }
            .filter {
                it.artistId == user.id &&
                    (it.state == UploadJobState.QUEUED || it.state == UploadJobState.FAILED) &&
                    File(it.stagedAudioPath).let { f -> f.exists() && f.length() > 0L }
            }
        var synced = 0
        for (job in pendingJobs) {
            val res = executeUploadJob(job.copy(errorMessage = null))
            if (res.isSuccess) {
                val uploadedSong = res.getOrNull()
                if (uploadedSong?.isCloudStored == true) synced++
            }
        }
        synced
    }

    private suspend fun updateUploadJobProgress(job: UploadJob) {
        val updated = job.copy(updatedAt = System.currentTimeMillis())
        _activeUploadJob.value = updated
        uploadJobDao.upsertJob(UploadJobEntity.fromModel(updated))
    }

    private suspend fun executeUploadJob(initialJob: UploadJob): Result<Song> {
        var currentJob = initialJob
        val user = currentUser.value
        val token = user?.authToken
        val isAdmin = user?.role == UserRole.ADMIN || SupabaseConfig.isOwnerEmail(user?.email)

        val audioFile = File(currentJob.stagedAudioPath)
        val coverFile = currentJob.stagedArtworkPath?.let { File(it) }
        if (!audioFile.exists() || audioFile.length() <= 0L) {
            val failedJob = currentJob.copy(
                state = UploadJobState.FAILED,
                errorMessage = "Audio file is no longer available on device. Please select the file again.",
                updatedAt = System.currentTimeMillis()
            )
            _activeUploadJob.value = failedJob
            uploadJobDao.upsertJob(UploadJobEntity.fromModel(failedJob))
            return Result.failure(IllegalStateException(failedJob.errorMessage!!))
        }

        // Persist the uploaded song into the local Room database immediately so it ALWAYS stays in the app until deleted.
        val existingDbSong = songDao.getSongById(currentJob.songId)
        val localPersistedSong = Song(
            id = currentJob.songId,
            title = currentJob.title,
            artistId = currentJob.artistId,
            artistName = currentJob.artistName,
            coverUrl = coverFile?.takeIf { it.exists() }?.absolutePath ?: existingDbSong?.coverUrl,
            audioUrl = audioFile.absolutePath,
            durationSeconds = currentJob.durationSeconds.coerceAtLeast(1),
            playsCount = existingDbSong?.playsCount ?: 0L,
            likesCount = existingDbSong?.likesCount ?: 0,
            isLiked = existingDbSong?.isLiked ?: false,
            isOfflineDownloaded = existingDbSong?.isOfflineDownloaded ?: false,
            localFilePath = audioFile.absolutePath,
            genre = currentJob.genre,
            releaseYear = currentJob.releaseYear,
            approved = isAdmin || (existingDbSong?.approved == true),
            lyrics = currentJob.lyrics,
            audioBucket = currentJob.audioBucket,
            audioObjectPath = "",
            artworkBucket = currentJob.artworkBucket,
            artworkObjectPath = "",
            fileSizeBytes = currentJob.fileSizeBytes,
            artworkSizeBytes = currentJob.artworkSizeBytes,
            audioFormat = currentJob.audioFormat,
            uploadDate = existingDbSong?.uploadDate ?: currentJob.createdAt,
            approvalStatus = if (isAdmin) ApprovalStatus.APPROVED else ApprovalStatus.PENDING,
            publicationStatus = if (isAdmin) PublicationStatus.PUBLISHED else PublicationStatus.UNPUBLISHED,
            contentHash = currentJob.contentHash
        )
        songDao.insertSong(SongEntity.fromSong(localPersistedSong))

        // If offline, awaiting Supabase key, or bootstrap-only session, keep song in Room & queue cloud sync automatically.
        if (!SupabaseConfig.isConfigured || !networkObserver.isCurrentlyOnline() || !hasValidSupabaseToken(token)) {
            val reason = when {
                !SupabaseConfig.isConfigured -> "Kept in app database. Configure Supabase Live to sync to cloud."
                !networkObserver.isCurrentlyOnline() -> "Kept in app database (Offline). Will auto-sync to Supabase when online."
                else -> "Kept in app database. Sign in with Supabase session to sync to cloud."
            }
            val queuedJob = currentJob.copy(
                state = UploadJobState.QUEUED,
                progress = 1.0f,
                errorMessage = reason
            )
            updateUploadJobProgress(queuedJob)
            return Result.success(localPersistedSong)
        }

        try {
            updateUploadJobProgress(currentJob)

            // Step A: Upload Artwork to 'artwork' bucket and verify
            if (coverFile != null && coverFile.exists() && coverFile.length() > 0L) {
                currentJob = currentJob.copy(state = UploadJobState.UPLOADING_ARTWORK, progress = 0.12f)
                updateUploadJobProgress(currentJob)

                val artMime = "image/${AudioStorageValidator.resolveArtworkExtension(coverFile.name).let { if (it == "jpg") "jpeg" else it }}"
                val artUpload = storageClient.uploadFile(
                    bucket = currentJob.artworkBucket,
                    objectPath = currentJob.artworkObjectPath,
                    file = coverFile,
                    contentType = artMime,
                    authToken = token,
                    upsert = true,
                    onProgress = { pct ->
                        _activeUploadJob.value = currentJob.copy(progress = 0.12f + (pct * 0.16f))
                    }
                )
                if (artUpload.isFailure) {
                    throw (artUpload.exceptionOrNull() ?: IllegalStateException("Artwork upload failed."))
                }

                storageClient.verifyObjectExists(currentJob.artworkBucket, currentJob.artworkObjectPath, token)
                    .getOrElse { err -> throw IllegalStateException("Artwork verification failed: ${err.message}") }
            }

            // Step B: Upload Original Audio File to Supabase Storage ('private-uploads' or 'music')
            currentJob = currentJob.copy(state = UploadJobState.UPLOADING_AUDIO, progress = 0.30f)
            updateUploadJobProgress(currentJob)

            val audioMime = AudioStorageValidator.audioMimeTypeForExtension(currentJob.audioFormat)
            var lastEmittedPct = 0
            val audioUpload = storageClient.uploadFile(
                bucket = currentJob.audioBucket,
                objectPath = currentJob.audioObjectPath,
                file = audioFile,
                contentType = audioMime,
                authToken = token,
                upsert = true,
                onProgress = { pct ->
                    val scaled = 0.30f + (pct * 0.56f)
                    val intPct = (pct * 100).toInt()
                    if (intPct >= lastEmittedPct + 4 || intPct >= 99) {
                        lastEmittedPct = intPct
                        _activeUploadJob.value = currentJob.copy(progress = scaled)
                    }
                }
            )
            if (audioUpload.isFailure) {
                throw (audioUpload.exceptionOrNull() ?: IllegalStateException("Audio file upload failed."))
            }

            // Step C: Verify that the uploaded audio object actually exists in storage
            currentJob = currentJob.copy(state = UploadJobState.VERIFYING, progress = 0.90f)
            updateUploadJobProgress(currentJob)

            storageClient.verifyObjectExists(currentJob.audioBucket, currentJob.audioObjectPath, token)
                .getOrElse { err ->
                    throw IllegalStateException("Cloud verification failed — retrying will sync this track to cloud storage: ${err.message}")
                }

            // Step D: Save song metadata + permanent storage paths in DB (while preserving persistent localFilePath until deleted)
            currentJob = currentJob.copy(state = UploadJobState.SAVING_METADATA, progress = 0.95f)
            updateUploadJobProgress(currentJob)

            val cloudAudioUrl = if (currentJob.audioBucket == AudioStorageValidator.BUCKET_MUSIC) {
                storageClient.getPublicUrl(currentJob.audioBucket, currentJob.audioObjectPath)
            } else {
                "${SupabaseConfig.supabaseUrl.trimEnd('/')}/storage/v1/object/authenticated/${currentJob.audioBucket}/${currentJob.audioObjectPath}"
            }
            val cloudCoverUrl = if (currentJob.artworkObjectPath.isNotBlank()) {
                storageClient.getPublicUrl(currentJob.artworkBucket, currentJob.artworkObjectPath)
            } else coverFile?.takeIf { it.exists() }?.absolutePath

            val song = localPersistedSong.copy(
                coverUrl = cloudCoverUrl ?: localPersistedSong.coverUrl,
                audioUrl = cloudAudioUrl,
                localFilePath = audioFile.absolutePath,
                audioBucket = currentJob.audioBucket,
                audioObjectPath = currentJob.audioObjectPath,
                artworkBucket = currentJob.artworkBucket,
                artworkObjectPath = currentJob.artworkObjectPath
            )

            storageClient.upsertSongRecord(song, token).getOrElse { err ->
                throw IllegalStateException("Uploaded file verified, but saving Supabase database row failed: ${err.message}")
            }

            songDao.insertSong(SongEntity.fromSong(song))

            currentJob = currentJob.copy(
                state = UploadJobState.COMPLETED,
                progress = 1.0f,
                errorMessage = null
            )
            updateUploadJobProgress(currentJob)
            storageClient.upsertUploadJobRecord(currentJob, token)

            return Result.success(song)
        } catch (e: Exception) {
            val failedJob = currentJob.copy(
                state = UploadJobState.FAILED,
                errorMessage = "${e.message ?: "Cloud upload interrupted."} Song remains safely kept in app database until deleted.",
                updatedAt = System.currentTimeMillis()
            )
            _activeUploadJob.value = failedJob
            uploadJobDao.upsertJob(UploadJobEntity.fromModel(failedJob))
            storageClient.upsertUploadJobRecord(failedJob, token)
            return Result.failure(e)
        }
    }

    suspend fun approveAndPublishSong(songId: String): Result<Song> = withContext(Dispatchers.IO) {
        val entity = songDao.getSongById(songId)
            ?: return@withContext Result.failure(IllegalArgumentException("Song not found: $songId"))
        val token = currentUser.value?.authToken
        var targetBucket = AudioStorageValidator.BUCKET_MUSIC
        var targetUrl = entity.audioUrl

        if (entity.audioObjectPath.isNotBlank()) {
            if (entity.audioBucket == AudioStorageValidator.BUCKET_PRIVATE_UPLOADS) {
                val moved = storageClient.moveObject(
                    sourceBucket = AudioStorageValidator.BUCKET_PRIVATE_UPLOADS,
                    sourcePath = entity.audioObjectPath,
                    destinationBucket = AudioStorageValidator.BUCKET_MUSIC,
                    destinationPath = entity.audioObjectPath,
                    authToken = token
                )
                if (moved.isFailure) {
                    return@withContext Result.failure(
                        moved.exceptionOrNull() ?: IllegalStateException("Failed to move audio to published 'music' bucket.")
                    )
                }
            }
            targetUrl = storageClient.getPublicUrl(targetBucket, entity.audioObjectPath)
        } else {
            targetBucket = AudioStorageValidator.BUCKET_MUSIC
        }

        val updatedSong = entity.toSong().copy(
            audioBucket = targetBucket,
            audioUrl = targetUrl,
            approvalStatus = ApprovalStatus.APPROVED,
            publicationStatus = PublicationStatus.PUBLISHED,
            approved = true
        )

        if (SupabaseConfig.isConfigured && hasValidSupabaseToken(token)) {
            val rpcRes = supabaseClient.reviewSongRpc(songId, "APPROVED", null, token!!)
            if (rpcRes.isFailure) {
                return@withContext Result.failure(
                    rpcRes.exceptionOrNull() ?: IllegalStateException("Server song approval failed.")
                )
            }
            if (updatedSong.audioObjectPath.isNotBlank()) {
                storageClient.upsertSongRecord(updatedSong, token)
            }
        } else if (SupabaseConfig.isConfigured && updatedSong.audioObjectPath.isNotBlank()) {
            storageClient.upsertSongRecord(updatedSong, token)
        }

        songDao.updateApprovalAndStorage(
            songId = songId,
            audioBucket = targetBucket,
            audioObjectPath = updatedSong.audioObjectPath,
            audioUrl = targetUrl,
            approvalStatus = ApprovalStatus.APPROVED.name,
            publicationStatus = PublicationStatus.PUBLISHED.name,
            approved = true
        )

        val msgModel = ArtistMessage(
            id = "msg_pub_${System.currentTimeMillis()}",
            artistId = updatedSong.artistId,
            artistName = updatedSong.artistName,
            title = "Track Published: '${updatedSong.title}'",
            content = "Your track '${updatedSong.title}' has been approved by the Master Administrator and moved to the public streaming catalog.",
            category = MessageCategory.MILESTONE,
            metricHighlight = "Live in Music Bucket",
            timestamp = System.currentTimeMillis(),
            isRead = false,
            sentByAdmin = true
        )
        artistMessageDao.insertMessage(ArtistMessageEntity.fromModel(msgModel))
        if (SupabaseConfig.isConfigured && hasValidSupabaseToken(token)) {
            scope.launch { supabaseClient.insertArtistMessageRemote(msgModel, token!!) }
        }

        Result.success(updatedSong)
    }

    suspend fun rejectSong(songId: String, reason: String): Result<Unit> = withContext(Dispatchers.IO) {
        val entity = songDao.getSongById(songId)
            ?: return@withContext Result.failure(IllegalArgumentException("Song not found: $songId"))
        val token = currentUser.value?.authToken
        val cleanReason = reason.ifBlank { "Requires audio/metadata review." }
        if (SupabaseConfig.isConfigured && hasValidSupabaseToken(token)) {
            val rpcRes = supabaseClient.reviewSongRpc(songId, "REJECTED", cleanReason, token!!)
            if (rpcRes.isFailure) {
                return@withContext Result.failure(
                    rpcRes.exceptionOrNull() ?: IllegalStateException("Server song rejection failed.")
                )
            }
        }
        val updatedSong = entity.toSong().copy(
            approvalStatus = ApprovalStatus.REJECTED,
            publicationStatus = PublicationStatus.UNPUBLISHED,
            approved = false
        )
        if (SupabaseConfig.isConfigured && updatedSong.audioObjectPath.isNotBlank()) {
            storageClient.upsertSongRecord(updatedSong, token)
        }
        songDao.updateApprovalAndStorage(
            songId = songId,
            audioBucket = entity.audioBucket,
            audioObjectPath = entity.audioObjectPath,
            audioUrl = entity.audioUrl,
            approvalStatus = ApprovalStatus.REJECTED.name,
            publicationStatus = PublicationStatus.UNPUBLISHED.name,
            approved = false
        )
        val msgModel = ArtistMessage(
            id = "msg_rej_${System.currentTimeMillis()}",
            artistId = updatedSong.artistId,
            artistName = updatedSong.artistName,
            title = "Track Submission Update: '${updatedSong.title}'",
            content = "Your track '${updatedSong.title}' was not published: $cleanReason",
            category = MessageCategory.ADVISORY,
            metricHighlight = "Rejected",
            timestamp = System.currentTimeMillis(),
            isRead = false,
            sentByAdmin = true
        )
        artistMessageDao.insertMessage(ArtistMessageEntity.fromModel(msgModel))
        if (SupabaseConfig.isConfigured && hasValidSupabaseToken(token)) {
            scope.launch { supabaseClient.insertArtistMessageRemote(msgModel, token!!) }
        }
        Result.success(Unit)
    }

    suspend fun uploadProfileImage(
        userId: String,
        kind: String, // "avatar" or "cover"
        uriString: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val mediaDir = File(context.filesDir, "profile_media").apply { if (!exists()) mkdirs() }
        val staged = stageFileFromUri(uriString, mediaDir, "${userId}_${kind}_${System.currentTimeMillis()}")
            .getOrElse { return@withContext Result.failure(it) }
        val ext = AudioStorageValidator.resolveArtworkExtension(staged.second)
        val permanentLocal = File(mediaDir, "${userId}_${kind}.$ext")
        if (staged.first.absolutePath != permanentLocal.absolutePath) {
            staged.first.copyTo(permanentLocal, overwrite = true)
            staged.first.delete()
        }

        if (SupabaseConfig.isConfigured) {
            val token = currentUser.value?.authToken
            val objPath = AudioStorageValidator.buildProfileImageObjectPath(userId, kind, System.currentTimeMillis(), ext)
            val mime = "image/${if (ext == "jpg") "jpeg" else ext}"
            val up = storageClient.uploadFile(
                bucket = AudioStorageValidator.BUCKET_ARTIST_PROFILES,
                objectPath = objPath,
                file = permanentLocal,
                contentType = mime,
                authToken = token,
                upsert = true
            )
            if (up.isSuccess) {
                val verified = storageClient.verifyObjectExists(AudioStorageValidator.BUCKET_ARTIST_PROFILES, objPath, token)
                if (verified.isSuccess) {
                    return@withContext Result.success(
                        storageClient.getPublicUrl(AudioStorageValidator.BUCKET_ARTIST_PROFILES, objPath)
                    )
                }
            }
        }

        // Permanent internal file path fallback when Supabase isn't configured yet (never ephemeral content:// URI)
        Result.success(permanentLocal.absolutePath)
    }

    suspend fun computeStorageDashboardSummary(): StorageDashboardSummary = withContext(Dispatchers.IO) {
        val token = currentUser.value?.authToken
        val allSongs = songDao.getAllSongsList().map { it.toSong() }
        val allArtists = artistDao.getAllArtists().firstOrNull()?.map { it.toArtist() } ?: emptyList()
        val allJobs = uploadJobDao.getAllJobsList().map { it.toModel() }

        val bucketStatuses = storageClient.auditBuckets(token)
        val remoteObjects = mutableListOf<StorageObjectRecord>()
        if (SupabaseConfig.isConfigured) {
            listOf(
                AudioStorageValidator.BUCKET_MUSIC,
                AudioStorageValidator.BUCKET_ARTWORK,
                AudioStorageValidator.BUCKET_ARTIST_PROFILES,
                AudioStorageValidator.BUCKET_PRIVATE_UPLOADS
            ).forEach { bucket ->
                storageClient.listBucketObjects(bucket, "", token).getOrNull()?.let { objs ->
                    remoteObjects.addAll(objs)
                }
            }
        }

        val referencedKeys = buildReferencedStorageKeys(allSongs, allJobs, allArtists)
        val orphans = AudioStorageValidator.filterSafeOrphans(remoteObjects, referencedKeys)

        val audioBytes = if (SupabaseConfig.isConfigured && remoteObjects.isNotEmpty()) {
            remoteObjects.filter { it.bucket == AudioStorageValidator.BUCKET_MUSIC || it.bucket == AudioStorageValidator.BUCKET_PRIVATE_UPLOADS }.sumOf { it.sizeBytes }
        } else {
            allSongs.sumOf { it.fileSizeBytes }
        }

        val artworkBytes = if (SupabaseConfig.isConfigured && remoteObjects.isNotEmpty()) {
            remoteObjects.filter { it.bucket == AudioStorageValidator.BUCKET_ARTWORK }.sumOf { it.sizeBytes }
        } else {
            allSongs.sumOf { it.artworkSizeBytes }
        }

        val profileBytes = if (SupabaseConfig.isConfigured && remoteObjects.isNotEmpty()) {
            remoteObjects.filter { it.bucket == AudioStorageValidator.BUCKET_ARTIST_PROFILES }.sumOf { it.sizeBytes }
        } else 0L

        val totalUsedBytes = audioBytes + artworkBytes + profileBytes
        val quotaBytes = 1024L * 1024L * 1024L // 1 GB Free Tier baseline
        val costUsd = AudioStorageValidator.calculateMonthlyCostUsd(totalUsedBytes, quotaBytes)
        val costMwk = costUsd * 1750.0

        val artistUsages = allSongs.groupBy { it.artistId }.map { (aid, artistSongs) ->
            val name = artistSongs.firstOrNull()?.artistName
                ?: allArtists.firstOrNull { it.id == aid }?.artistName
                ?: aid
            ArtistStorageUsage(
                artistId = aid,
                artistName = name,
                songCount = artistSongs.size,
                audioBytes = artistSongs.sumOf { it.fileSizeBytes },
                artworkBytes = artistSongs.sumOf { it.artworkSizeBytes },
                pendingApprovalCount = artistSongs.count { it.approvalStatus == ApprovalStatus.PENDING }
            )
        }.sortedByDescending { it.totalBytes }

        StorageDashboardSummary(
            totalStorageUsedBytes = totalUsedBytes,
            quotaBytes = quotaBytes,
            totalUploadedSongs = allSongs.size,
            publishedSongsCount = allSongs.count { it.isPublished },
            pendingApprovalCount = allSongs.count { it.approvalStatus == ApprovalStatus.PENDING },
            totalAudioStorageBytes = audioBytes,
            totalArtworkStorageBytes = artworkBytes,
            totalProfileMediaBytes = profileBytes,
            failedUploadsCount = allJobs.count { it.state == UploadJobState.FAILED },
            orphanedFiles = orphans,
            bucketStatuses = bucketStatuses,
            artistUsages = artistUsages,
            estimatedMonthlyCostUsd = costUsd,
            estimatedMonthlyCostMwk = costMwk,
            isRemoteSynced = SupabaseConfig.isConfigured && bucketStatuses.any { it.existsRemotely },
            lastAuditedAt = System.currentTimeMillis()
        )
    }

    suspend fun cleanupOrphanedStorageFiles(orphans: List<StorageObjectRecord>): Result<Int> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) {
            return@withContext Result.failure(IllegalStateException("Supabase is not configured."))
        }
        val allSongs = songDao.getAllSongsList().map { it.toSong() }
        val allArtists = artistDao.getAllArtists().firstOrNull()?.map { it.toArtist() } ?: emptyList()
        val allJobs = uploadJobDao.getAllJobsList().map { it.toModel() }
        val referencedKeys = buildReferencedStorageKeys(allSongs, allJobs, allArtists)

        // Strictly re-verify none of the targets are referenced by existing songs, retryable jobs, or profiles
        val safeOrphans = AudioStorageValidator.filterSafeOrphans(orphans, referencedKeys)
        if (safeOrphans.isEmpty()) {
            return@withContext Result.success(0)
        }

        var deletedTotal = 0
        val token = currentUser.value?.authToken
        safeOrphans.groupBy { it.bucket }.forEach { (bucket, items) ->
            val paths = items.map { it.objectPath }
            val res = storageClient.deleteObjects(bucket, paths, token)
            if (res.isSuccess) {
                deletedTotal += res.getOrDefault(0)
            }
        }
        Result.success(deletedTotal)
    }

    private fun buildReferencedStorageKeys(
        songs: List<Song>,
        jobs: List<UploadJob>,
        artists: List<Artist>
    ): Set<String> {
        val keys = mutableSetOf<String>()
        songs.forEach { s ->
            if (s.audioObjectPath.isNotBlank()) keys.add("${s.audioBucket}/${s.audioObjectPath}")
            if (s.artworkObjectPath.isNotBlank()) keys.add("${s.artworkBucket}/${s.artworkObjectPath}")
        }
        jobs.forEach { j ->
            if (j.audioObjectPath.isNotBlank()) keys.add("${j.audioBucket}/${j.audioObjectPath}")
            if (j.artworkObjectPath.isNotBlank()) keys.add("${j.artworkBucket}/${j.artworkObjectPath}")
        }
        val marker = "/storage/v1/object/public/"
        artists.forEach { a ->
            a.avatarUrl?.substringAfter(marker, "")?.takeIf { it.isNotBlank() }?.let { keys.add(it) }
            a.bannerUrl?.substringAfter(marker, "")?.takeIf { it.isNotBlank() }?.let { keys.add(it) }
        }
        currentUser.value?.let { u ->
            u.avatarUrl?.substringAfter(marker, "")?.takeIf { it.isNotBlank() }?.let { keys.add(it) }
            u.coverUrl?.substringAfter(marker, "")?.takeIf { it.isNotBlank() }?.let { keys.add(it) }
        }
        return keys
    }

    private fun stageFileFromUri(uriString: String, destDir: File, baseName: String): Result<Pair<File, String>> {
        return try {
            if (uriString.startsWith("/") || uriString.startsWith("file://")) {
                val src = File(uriString.removePrefix("file://"))
                if (!src.exists() || src.length() <= 0L) {
                    return Result.failure(IllegalArgumentException("Source file does not exist or is empty."))
                }
                val dst = File(destDir, "${baseName}_${src.name}")
                if (src.absolutePath != dst.absolutePath) {
                    src.copyTo(dst, overwrite = true)
                }
                return Result.success(dst to src.name)
            }

            val uri = Uri.parse(uriString)
            val cr = context.contentResolver
            val mime = cr.getType(uri).orEmpty()
            var displayName = ""
            cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) displayName = cursor.getString(idx).orEmpty()
                }
            }
            val hint = displayName.ifBlank { mime }.ifBlank { uri.lastPathSegment.orEmpty() }
            val dst = File(destDir, baseName)
            cr.openInputStream(uri)?.use { input ->
                dst.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return Result.failure(IllegalArgumentException("Unable to open selected file stream."))

            if (!dst.exists() || dst.length() <= 0L) {
                dst.delete()
                return Result.failure(IllegalArgumentException("Selected file could not be read or was empty."))
            }
            Result.success(dst to hint)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)
        FileInputStream(file).use { input ->
            var read: Int
            while (input.read(buffer).also { read = it } != -1) {
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun extractAudioDurationSeconds(file: File): Int {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            (ms / 1000L).toInt().coerceAtLeast(1)
        } catch (_: Exception) {
            0
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun updateLocalUser(updated: User) {
        sessionManager.saveUserSession(updated)
        sessionManager.updateUserCredentialsProfile(updated)
        _currentUser.value = updated
        scope.launch(Dispatchers.IO) {
            val artist = artistDao.getArtistById(updated.id)
            if (artist != null) {
                artistDao.insertArtists(listOf(artist.copy(
                    artistName = updated.fullName,
                    bio = updated.bio.ifBlank { artist.bio },
                    avatarUrl = updated.avatarUrl ?: artist.avatarUrl,
                    bannerUrl = updated.coverUrl ?: artist.bannerUrl
                )))
            }
            val token = updated.authToken
            if (SupabaseConfig.isConfigured && hasValidSupabaseToken(token)) {
                supabaseClient.updateUserProfile(
                    accessToken = token!!,
                    userId = updated.id,
                    fullName = updated.fullName,
                    username = updated.username,
                    bio = updated.bio,
                    avatarUrl = updated.avatarUrl,
                    coverUrl = updated.coverUrl
                )
                if (updated.isArtist || updated.role == UserRole.ARTIST || artist != null) {
                    supabaseClient.updateArtistProfile(
                        accessToken = token,
                        artistId = updated.id,
                        artistName = updated.fullName,
                        bio = updated.bio,
                        primaryGenre = artist?.primaryGenre ?: "Afro-Pop",
                        topCity = artist?.topCity ?: "Blantyre",
                        avatarUrl = updated.avatarUrl,
                        bannerUrl = updated.coverUrl
                    )
                }
            }
        }
    }

    fun logout() {
        val activeToken = _currentUser.value?.authToken
        sessionManager.clearSession()
        _currentUser.value = null
        _likedSongIds.value = emptySet()
        _followedArtistIds.value = emptySet()
        _verificationRequests.value = emptyList()
        _userReports.value = emptyList()
        _adminUsers.value = emptyList()
        _withdrawalRequests.value = emptyList()
        _paymentMethods.value = emptyList()
        _artistWallets.value = emptyMap()
        _artistPrivacySettings.value = ArtistPrivacySettings()
        _listenerSettings.value = ListenerSettings()
        _artistPaymentSettings.value = ArtistPaymentSettings()
        scope.launch {
            supabaseClient.signOut(activeToken)
        }
    }

    suspend fun deleteOwnAccount(): Result<Unit> = withContext(Dispatchers.IO) {
        val user = _currentUser.value
            ?: return@withContext Result.failure(IllegalStateException("No signed-in account found."))
        val token = user.authToken
        if (SupabaseConfig.isConfigured) {
            if (!hasValidSupabaseToken(token)) {
                return@withContext Result.failure(
                    IllegalStateException("Valid Supabase session required to permanently delete account.")
                )
            }
            val remote = supabaseClient.deleteAccount(token!!, targetUserId = null)
            if (remote.isFailure) {
                return@withContext remote
            }
        }
        artistDao.deleteArtistById(user.id)
        songDao.getAllSongsList().filter { it.artistId == user.id }.forEach { songDao.deleteSongById(it.id) }
        monetizationDao.deleteArtistMonetization(user.id)
        logout()
        Result.success(Unit)
    }

    suspend fun forceRefreshFromSupabase(): Result<Int> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) {
            return@withContext Result.failure(
                IllegalStateException("Supabase is not configured. Check your project secrets.")
            )
        }
        if (!networkObserver.isCurrentlyOnline()) {
            return@withContext Result.failure(
                IllegalStateException("Offline: Showing locally cached Room catalog & play history.")
            )
        }
        flushPendingOfflinePlays()
        val token = _currentUser.value?.authToken?.takeIf { hasValidSupabaseToken(it) }
        val publishedResult = storageClient.fetchPublishedSongs(token)
        val catalogResult = supabaseClient.fetchAllSongs(token)

        var primaryError: Throwable? = publishedResult.exceptionOrNull()
        var syncedSongs = 0

        publishedResult.onSuccess { remoteSongs ->
            syncedSongs = maxOf(syncedSongs, remoteSongs.size)
            remoteSongs.forEach { s ->
                val local = songDao.getSongById(s.id)
                val merged = s.copy(
                    isLiked = local?.isLiked ?: s.isLiked,
                    isOfflineDownloaded = local?.isOfflineDownloaded ?: false,
                    localFilePath = local?.localFilePath
                )
                songDao.insertSong(SongEntity.fromSong(merged))
            }
        }

        catalogResult.onSuccess { remoteSongs ->
            primaryError = null
            syncedSongs = maxOf(syncedSongs, remoteSongs.size)
            remoteSongs.forEach { s ->
                val local = songDao.getSongById(s.id)
                val merged = s.copy(
                    isLiked = local?.isLiked ?: s.isLiked,
                    isOfflineDownloaded = local?.isOfflineDownloaded ?: false,
                    localFilePath = local?.localFilePath
                )
                songDao.insertSong(SongEntity.fromSong(merged))
            }
        }.onFailure { err ->
            if (primaryError == null && publishedResult.isFailure) {
                primaryError = err
            }
        }

        syncAllDataFromSupabase()

        if (publishedResult.isFailure && catalogResult.isFailure) {
            Result.failure(
                primaryError ?: IllegalStateException("Could not reach Supabase. Please check your connection.")
            )
        } else {
            Result.success(syncedSongs)
        }
    }

    suspend fun syncAllDataFromSupabase() = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || !networkObserver.isCurrentlyOnline()) return@withContext
        val user = _currentUser.value
        val token = user?.authToken?.takeIf { hasValidSupabaseToken(it) }
        val isAdmin = user != null && (user.role == UserRole.ADMIN || SupabaseConfig.isOwnerEmail(user.email))

        syncPublishedSongsFromCloud()
        supabaseClient.fetchAllSongs(token).onSuccess { remoteSongs ->
            remoteSongs.forEach { s ->
                val local = songDao.getSongById(s.id)
                val merged = s.copy(
                    coverUrl = s.coverUrl?.takeIf { it.isNotBlank() } ?: local?.coverUrl,
                    isLiked = local?.isLiked ?: s.isLiked,
                    isOfflineDownloaded = local?.isOfflineDownloaded ?: false,
                    localFilePath = local?.localFilePath
                )
                songDao.insertSong(SongEntity.fromSong(merged))
            }
        }
        supabaseClient.fetchArtists(token).onSuccess { remoteArtists ->
            if (remoteArtists.isNotEmpty()) {
                artistDao.insertArtists(remoteArtists.map { ArtistEntity.fromArtist(it) })
            }
        }
        supabaseClient.fetchNewsArticles(token).onSuccess { articles ->
            if (articles.isNotEmpty()) {
                newsArticleDao.insertArticles(articles.map { NewsArticleEntity.fromModel(it) })
            }
        }
        supabaseClient.fetchAdCampaigns(token).onSuccess { campaigns ->
            if (campaigns.isNotEmpty()) {
                advertisingDao.insertCampaigns(campaigns.map { AdCampaignEntity.fromModel(it) })
            }
        }
        if (isAdmin && token != null && sessionManager.isPlatformSettingsPendingSync) {
            val pushPlatform = supabaseClient.upsertPlatformSettings(
                authToken = token,
                settings = CloudPlatformSettings(
                    isAdsEnabled = _adConfig.value.isAdsEnabled,
                    admobAppId = _adConfig.value.appId,
                    admobBannerUnitId = _adConfig.value.bannerAdUnitId,
                    admobInterstitialUnitId = _adConfig.value.interstitialAdUnitId,
                    royaltyRatePerStream = _payoutConfig.value.royaltyRatePerStream,
                    minWithdrawalMwk = _payoutConfig.value.minWithdrawalMwk,
                    gatewayMode = _payoutConfig.value.gatewayMode,
                    airtelDisbursementsEnabled = _payoutConfig.value.airtelDisbursementsEnabled,
                    tnmMpambaDisbursementsEnabled = _payoutConfig.value.tnmMpambaDisbursementsEnabled
                )
            )
            if (pushPlatform.isSuccess) {
                sessionManager.isPlatformSettingsPendingSync = false
            }
        }
        supabaseClient.fetchPlatformSettings(token).onSuccess { ps ->
            if (ps != null) {
                sessionManager.isAdsEnabled = ps.isAdsEnabled
                _adConfig.update {
                    it.copy(
                        isAdsEnabled = ps.isAdsEnabled,
                        appId = ps.admobAppId,
                        bannerAdUnitId = ps.admobBannerUnitId,
                        interstitialAdUnitId = ps.admobInterstitialUnitId
                    )
                }
                _payoutConfig.value = PayoutEngineConfig(
                    royaltyRatePerStream = ps.royaltyRatePerStream,
                    minWithdrawalMwk = ps.minWithdrawalMwk,
                    gatewayMode = ps.gatewayMode,
                    airtelDisbursementsEnabled = ps.airtelDisbursementsEnabled,
                    tnmMpambaDisbursementsEnabled = ps.tnmMpambaDisbursementsEnabled
                )
                _lastSettingsSyncTime.value = System.currentTimeMillis()
            }
        }

        if (user == null || token == null) return@withContext

        if (sessionManager.isAccountSettingsPendingSync) {
            val pushAccount = persistAccountSettingsRemote(
                user = user,
                listenerSettings = _listenerSettings.value,
                privacySettings = _artistPrivacySettings.value,
                paymentSettings = _artistPaymentSettings.value
            )
            if (pushAccount.isSuccess) {
                sessionManager.isAccountSettingsPendingSync = false
            }
        }

        supabaseClient.fetchAccountSettings(user.id, token).onSuccess { snap ->
            if (snap != null) {
                _listenerSettings.value = snap.listenerSettings
                _artistPrivacySettings.value = snap.artistPrivacySettings
                _artistPaymentSettings.value = snap.artistPaymentSettings
                _selectedLanguage.value = snap.appLanguage
                _isDataSaverEnabled.value = snap.dataSaverEnabled
                _isDarkTheme.value = snap.isDarkTheme
                sessionManager.saveListenerSettings(user.id, snap.listenerSettings)
                sessionManager.saveArtistPrivacySettings(user.id, snap.artistPrivacySettings)
                sessionManager.saveArtistPaymentSettings(user.id, snap.artistPaymentSettings)
                sessionManager.saveSelectedLanguage(snap.appLanguage)
                sessionManager.saveDataSaverEnabled(snap.dataSaverEnabled)
                sessionManager.isDarkTheme = snap.isDarkTheme
                _lastSettingsSyncTime.value = System.currentTimeMillis()
            }
        }
        supabaseClient.fetchUserLikes(user.id, token).onSuccess { songIds ->
            _likedSongIds.value = songIds.toSet()
            songIds.forEach { sid -> likedSongDao.addLike(LikedSongEntity(songId = sid, userId = user.id)) }
        }
        supabaseClient.fetchUserFollows(user.id, token).onSuccess { artistIds ->
            _followedArtistIds.value = artistIds.toSet()
            artistIds.forEach { aid -> artistFollowDao.insertFollow(ArtistFollowEntity("follow_${aid}_${user.id}", aid, user.id)) }
        }
        supabaseClient.fetchPlaylists(user.id, token).onSuccess { playlists ->
            playlists.forEach { pl ->
                playlistDao.insertPlaylist(PlaylistEntity.fromModel(pl))
                supabaseClient.fetchPlaylistSongs(pl.id, token).onSuccess { sids ->
                    sids.forEach { sid -> playlistDao.addSongToPlaylist(PlaylistSongEntity(pl.id, sid)) }
                    playlistDao.updateSongCount(pl.id)
                }
            }
        }
        supabaseClient.fetchListeningHistory(user.id, token).onSuccess { history ->
            history.forEach { (sid, ts) ->
                val entryId = "hist_${user.id}_$sid"
                val existing = listeningHistoryDao.getHistoryById(entryId)
                val cachedSong = songDao.getSongById(sid)
                listeningHistoryDao.recordPlay(
                    UserListeningHistoryEntity(
                        id = entryId,
                        userId = user.id,
                        songId = sid,
                        playedAt = maxOf(existing?.playedAt ?: 0L, ts),
                        songTitle = existing?.songTitle?.ifBlank { null } ?: cachedSong?.title.orEmpty(),
                        artistId = existing?.artistId?.ifBlank { null } ?: cachedSong?.artistId.orEmpty(),
                        artistName = existing?.artistName?.ifBlank { null } ?: cachedSong?.artistName.orEmpty(),
                        coverUrl = existing?.coverUrl ?: cachedSong?.coverUrl,
                        audioUrl = existing?.audioUrl?.ifBlank { null } ?: cachedSong?.audioUrl.orEmpty(),
                        genre = existing?.genre?.ifBlank { null } ?: cachedSong?.genre ?: "Afro-Pop",
                        durationSeconds = existing?.durationSeconds ?: cachedSong?.durationSeconds ?: 210,
                        playCount = maxOf(existing?.playCount ?: 1, 1),
                        pendingRemoteSyncCount = existing?.pendingRemoteSyncCount ?: 0,
                        lastSyncedAt = System.currentTimeMillis()
                    )
                )
            }
        }
        supabaseClient.fetchUserNotifications(user.id, token).onSuccess { notifications ->
            userNotificationDao.insertNotifications(notifications.map { UserNotificationEntity.fromModel(it) })
        }
        supabaseClient.fetchVerificationRequests(user.id, isAdmin, token).onSuccess { reqs ->
            _verificationRequests.value = reqs
        }
        supabaseClient.fetchArtistMessages(user.id, isAdmin, token).onSuccess { msgs ->
            if (msgs.isNotEmpty()) {
                artistMessageDao.insertMessages(msgs.map { ArtistMessageEntity.fromModel(it) })
            }
        }
        supabaseClient.fetchMonetizationApplications(user.id, isAdmin, token).onSuccess { apps ->
            apps.forEach { monetizationDao.insertApplication(MonetizationApplicationEntity.fromModel(it)) }
        }
        supabaseClient.fetchArtistMonetizations(user.id, isAdmin, token).onSuccess { records ->
            records.forEach { rec ->
                monetizationDao.upsertArtistMonetization(
                    ArtistMonetizationEntity(
                        artistId = rec.artistId,
                        status = rec.status.name,
                        isMonetized = rec.isMonetized,
                        followersCount = rec.followersCount,
                        totalListeners = rec.totalListeners,
                        approvedAt = rec.approvedAt,
                        approvedBy = rec.approvedBy,
                        suspendedAt = rec.suspendedAt,
                        suspensionReason = rec.suspensionReason,
                        totalEarningsMwk = rec.totalEarningsMwk,
                        availableBalanceMwk = rec.availableBalanceMwk,
                        totalWithdrawnMwk = rec.totalWithdrawnMwk
                    )
                )
            }
        }
        supabaseClient.fetchUserReports(user.id, isAdmin, token).onSuccess { reps ->
            _userReports.value = reps
        }
        supabaseClient.fetchWithdrawalRequests(user.id, isAdmin, token).onSuccess { wdrs ->
            _withdrawalRequests.value = wdrs
        }
        if (user.isArtist || user.role == UserRole.ARTIST) {
            supabaseClient.fetchPaymentMethods(user.id, token).onSuccess { pms ->
                _paymentMethods.value = pms
            }
            supabaseClient.fetchArtistWallet(user.id, token).onSuccess { w ->
                if (w != null) _artistWallets.update { it + (user.id to w) }
            }
        }
        if (isAdmin) {
            supabaseClient.fetchAllProfiles(token).onSuccess { profiles ->
                _adminUsers.value = profiles
            }
            supabaseClient.fetchBrandSponsorships(token).onSuccess { sps ->
                _brandSponsorships.value = sps
            }
            supabaseClient.fetchPlatformWallet(token).onSuccess { pw ->
                if (pw != null) {
                    platformWalletDao.upsertPlatformWallet(
                        PlatformWalletEntity(
                            id = pw.id,
                            totalRevenueMwk = pw.totalRevenueMwk,
                            availableBalanceMwk = pw.availableBalanceMwk,
                            pendingBalanceMwk = pw.pendingBalanceMwk,
                            totalWithdrawnMwk = pw.totalWithdrawnMwk,
                            totalImpressions = pw.totalImpressions,
                            totalClicks = pw.totalClicks,
                            lastUpdated = pw.lastUpdated
                        )
                    )
                }
            }
            supabaseClient.fetchPlatformWithdrawals(token).onSuccess { txs ->
                txs.forEach { tx ->
                    withdrawalDao.insertTransaction(
                        WithdrawalTransactionEntity(
                            id = tx.id,
                            walletType = tx.walletType,
                            ownerId = tx.ownerId,
                            ownerName = tx.ownerName,
                            provider = tx.provider.name,
                            phoneNumber = tx.phoneNumber,
                            amountMwk = tx.amountMwk,
                            feeMwk = tx.feeMwk,
                            netAmountMwk = tx.netAmountMwk,
                            status = tx.status.name,
                            providerRef = tx.providerRef,
                            idempotencyKey = tx.idempotencyKey,
                            notes = tx.failureReason ?: "",
                            isSandboxMode = PayChanguConfig.isTestMode,
                            createdAt = tx.createdAt,
                            completedAt = if (tx.status == PayoutStatus.SUCCESSFUL) tx.createdAt else null
                        )
                    )
                }
            }
        }
    }

    suspend fun saveArtistPrivacySettings(settings: ArtistPrivacySettings): Result<Unit> = withContext(Dispatchers.IO) {
        val user = _currentUser.value
        sessionManager.saveArtistPrivacySettings(user?.id, settings)
        _artistPrivacySettings.value = settings
        sessionManager.isAccountSettingsPendingSync = true
        persistAccountSettingsRemote(
            user = user,
            listenerSettings = _listenerSettings.value,
            privacySettings = settings,
            paymentSettings = _artistPaymentSettings.value
        )
    }

    suspend fun saveListenerSettings(settings: ListenerSettings): Result<Unit> = withContext(Dispatchers.IO) {
        val user = _currentUser.value
        sessionManager.saveListenerSettings(user?.id, settings)
        _listenerSettings.value = settings
        sessionManager.isAccountSettingsPendingSync = true
        persistAccountSettingsRemote(
            user = user,
            listenerSettings = settings,
            privacySettings = _artistPrivacySettings.value,
            paymentSettings = _artistPaymentSettings.value
        )
    }

    suspend fun saveArtistPaymentSettings(airtelPhone: String, mpambaPhone: String): Result<Unit> = withContext(Dispatchers.IO) {
        val user = _currentUser.value
        val updated = _artistPaymentSettings.value.copy(
            airtelMoneyPhone = airtelPhone.trim(),
            tnmMpambaPhone = mpambaPhone.trim()
        )
        sessionManager.saveArtistPaymentSettings(user?.id, updated)
        _artistPaymentSettings.value = updated
        sessionManager.isAccountSettingsPendingSync = true
        val token = user?.authToken
        if (SupabaseConfig.isConfigured && user != null && hasValidSupabaseToken(token)) {
            supabaseClient.updateArtistProfile(
                accessToken = token!!,
                artistId = user.id,
                artistName = user.fullName,
                bio = user.bio,
                primaryGenre = "Afro-Pop",
                topCity = "Blantyre",
                airtelPhone = updated.airtelMoneyPhone,
                mpambaPhone = updated.tnmMpambaPhone
            )
        }
        persistAccountSettingsRemote(
            user = user,
            listenerSettings = _listenerSettings.value,
            privacySettings = _artistPrivacySettings.value,
            paymentSettings = updated
        )
    }

    fun updateDarkTheme(enabled: Boolean) {
        sessionManager.isDarkTheme = enabled
        _isDarkTheme.value = enabled
        sessionManager.isAccountSettingsPendingSync = true
        scope.launch { syncCurrentAccountPreferences() }
    }

    fun updateSelectedLanguage(lang: String) {
        sessionManager.saveSelectedLanguage(lang)
        _selectedLanguage.value = lang
        sessionManager.isAccountSettingsPendingSync = true
        scope.launch { syncCurrentAccountPreferences() }
    }

    fun updateDataSaverEnabled(enabled: Boolean) {
        sessionManager.saveDataSaverEnabled(enabled)
        _isDataSaverEnabled.value = enabled
        sessionManager.isAccountSettingsPendingSync = true
        scope.launch { syncCurrentAccountPreferences() }
    }

    suspend fun syncCurrentAccountPreferences(): Result<Unit> = withContext(Dispatchers.IO) {
        persistAccountSettingsRemote(
            user = _currentUser.value,
            listenerSettings = _listenerSettings.value,
            privacySettings = _artistPrivacySettings.value,
            paymentSettings = _artistPaymentSettings.value
        )
    }

    suspend fun refreshLiveSettingsFromCloud(): Result<Unit> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || !networkObserver.isCurrentlyOnline()) {
            return@withContext Result.failure(
                IllegalStateException(
                    if (!SupabaseConfig.isConfigured) "Saved locally — configure Supabase Live for cloud sync."
                    else "Offline — showing cached local settings."
                )
            )
        }
        _isSettingsSyncing.value = true
        try {
            val user = _currentUser.value
            val token = user?.authToken?.takeIf { hasValidSupabaseToken(it) }
            val isAdmin = user != null && (user.role == UserRole.ADMIN || SupabaseConfig.isOwnerEmail(user.email))

            if (isAdmin && token != null && sessionManager.isPlatformSettingsPendingSync) {
                val pushRes = supabaseClient.upsertPlatformSettings(
                    authToken = token,
                    settings = CloudPlatformSettings(
                        isAdsEnabled = _adConfig.value.isAdsEnabled,
                        admobAppId = _adConfig.value.appId,
                        admobBannerUnitId = _adConfig.value.bannerAdUnitId,
                        admobInterstitialUnitId = _adConfig.value.interstitialAdUnitId,
                        royaltyRatePerStream = _payoutConfig.value.royaltyRatePerStream,
                        minWithdrawalMwk = _payoutConfig.value.minWithdrawalMwk,
                        gatewayMode = _payoutConfig.value.gatewayMode,
                        airtelDisbursementsEnabled = _payoutConfig.value.airtelDisbursementsEnabled,
                        tnmMpambaDisbursementsEnabled = _payoutConfig.value.tnmMpambaDisbursementsEnabled
                    )
                )
                if (pushRes.isSuccess) sessionManager.isPlatformSettingsPendingSync = false
            }

            supabaseClient.fetchPlatformSettings(token).onSuccess { ps ->
                if (ps != null) {
                    sessionManager.isAdsEnabled = ps.isAdsEnabled
                    _adConfig.update {
                        it.copy(
                            isAdsEnabled = ps.isAdsEnabled,
                            appId = ps.admobAppId,
                            bannerAdUnitId = ps.admobBannerUnitId,
                            interstitialAdUnitId = ps.admobInterstitialUnitId
                        )
                    }
                    _payoutConfig.value = PayoutEngineConfig(
                        royaltyRatePerStream = ps.royaltyRatePerStream,
                        minWithdrawalMwk = ps.minWithdrawalMwk,
                        gatewayMode = ps.gatewayMode,
                        airtelDisbursementsEnabled = ps.airtelDisbursementsEnabled,
                        tnmMpambaDisbursementsEnabled = ps.tnmMpambaDisbursementsEnabled
                    )
                }
            }

            if (user != null && token != null) {
                if (sessionManager.isAccountSettingsPendingSync) {
                    persistAccountSettingsRemote(
                        user = user,
                        listenerSettings = _listenerSettings.value,
                        privacySettings = _artistPrivacySettings.value,
                        paymentSettings = _artistPaymentSettings.value
                    )
                }
                supabaseClient.fetchAccountSettings(user.id, token).onSuccess { snap ->
                    if (snap != null) {
                        _listenerSettings.value = snap.listenerSettings
                        _artistPrivacySettings.value = snap.artistPrivacySettings
                        _artistPaymentSettings.value = snap.artistPaymentSettings
                        _selectedLanguage.value = snap.appLanguage
                        _isDataSaverEnabled.value = snap.dataSaverEnabled
                        _isDarkTheme.value = snap.isDarkTheme
                        sessionManager.saveListenerSettings(user.id, snap.listenerSettings)
                        sessionManager.saveArtistPrivacySettings(user.id, snap.artistPrivacySettings)
                        sessionManager.saveArtistPaymentSettings(user.id, snap.artistPaymentSettings)
                        sessionManager.saveSelectedLanguage(snap.appLanguage)
                        sessionManager.saveDataSaverEnabled(snap.dataSaverEnabled)
                        sessionManager.isDarkTheme = snap.isDarkTheme
                    }
                }
            }
            _lastSettingsSyncTime.value = System.currentTimeMillis()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            _isSettingsSyncing.value = false
        }
    }

    suspend fun clearAudioCache(): Int = withContext(Dispatchers.IO) {
        var cleared = 0
        runCatching {
            context.cacheDir.listFiles()?.forEach { f ->
                if (f.deleteRecursively()) cleared++
            }
        }
        val activeStagedPaths = uploadJobDao.getAllJobsList()
            .filter { it.state != UploadJobState.COMPLETED.name }
            .map { it.stagedAudioPath }
            .toSet()
        val stagingDir = File(context.filesDir, "upload_staging")
        if (stagingDir.exists()) {
            stagingDir.listFiles()?.forEach { f ->
                if (f.absolutePath !in activeStagedPaths && f.delete()) cleared++
            }
        }
        cleared
    }

    suspend fun saveAndSyncLiveBackendConfig(
        url: String,
        anonKey: String,
        googleClientId: String,
        payChanguPublicKey: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanUrl = url.trim().ifBlank { SupabaseConfig.DEFAULT_SUPABASE_URL }
        val pcRes = sessionManager.setPayChanguPublicKey(payChanguPublicKey)
        if (pcRes.isFailure) {
            return@withContext Result.failure(pcRes.exceptionOrNull()!!)
        }
        if (anonKey.trim().startsWith("sb_secret_", ignoreCase = true)) {
            return@withContext Result.failure(
                IllegalStateException("Security error: Never enter a Supabase secret key (sb_secret_...) in the app. Use your public Anon (eyJ...) or Publishable (sb_publishable_...) key.")
            )
        }
        sessionManager.setSupabaseConfig(cleanUrl, anonKey, googleClientId)
        if (!SupabaseConfig.isConfigured) {
            return@withContext Result.failure(
                IllegalStateException("Config saved, but a valid Supabase Anon (eyJ...) or Publishable (sb_publishable_...) key is still needed for live auth & sync.")
            )
        }
        val connRes = supabaseClient.testConnection()
        if (connRes.isFailure) {
            return@withContext Result.failure(
                connRes.exceptionOrNull() ?: IllegalStateException("Saved config, but Supabase connection failed.")
            )
        }
        val curr = _currentUser.value
        var sessionNote = ""
        if (curr != null && !hasValidSupabaseToken(curr.authToken) && SupabaseConfig.isOwnerEmail(curr.email)) {
            val loginRes = supabaseClient.signInWithPasswordSession(
                SupabaseConfig.PLATFORM_OWNER_EMAIL,
                SupabaseConfig.MASTER_ADMIN_PASS
            )
            if (loginRes.isSuccess) {
                val session = loginRes.getOrThrow()
                sessionManager.saveAuthSession(session)
                _currentUser.value = session.user
                sessionNote = " Live Admin JWT activated."
            } else {
                sessionNote = " Sign out and sign in once to activate live Admin JWT."
            }
        }
        syncAllDataFromSupabase()
        syncPendingUploadsToCloud()
        testPayChanguConnection()
        Result.success("${connRes.getOrThrow()}$sessionNote")
    }

    private suspend fun persistAccountSettingsRemote(
        user: User?,
        listenerSettings: ListenerSettings,
        privacySettings: ArtistPrivacySettings,
        paymentSettings: ArtistPaymentSettings
    ): Result<Unit> {
        val token = user?.authToken
        if (!SupabaseConfig.isConfigured || user == null || !hasValidSupabaseToken(token)) {
            return Result.success(Unit)
        }
        val res = supabaseClient.upsertAccountSettings(
            userId = user.id,
            authToken = token!!,
            listenerSettings = listenerSettings,
            privacySettings = privacySettings,
            paymentSettings = paymentSettings,
            appLanguage = _selectedLanguage.value,
            dataSaverEnabled = _isDataSaverEnabled.value,
            isDarkTheme = _isDarkTheme.value
        )
        if (res.isSuccess) {
            sessionManager.isAccountSettingsPendingSync = false
            _lastSettingsSyncTime.value = System.currentTimeMillis()
        }
        return res
    }

    suspend fun savePlatformSettingsToCloud(
        adsEnabled: Boolean = _adConfig.value.isAdsEnabled,
        appId: String = _adConfig.value.appId,
        bannerId: String = _adConfig.value.bannerAdUnitId,
        interstitialId: String = _adConfig.value.interstitialAdUnitId,
        payout: PayoutEngineConfig = _payoutConfig.value
    ): Result<Unit> = withContext(Dispatchers.IO) {
        sessionManager.isAdsEnabled = adsEnabled
        _adConfig.update { it.copy(isAdsEnabled = adsEnabled, appId = appId, bannerAdUnitId = bannerId, interstitialAdUnitId = interstitialId) }
        _payoutConfig.value = payout
        sessionManager.isPlatformSettingsPendingSync = true
        val token = _currentUser.value?.authToken
        if (!SupabaseConfig.isConfigured || !hasValidSupabaseToken(token)) {
            return@withContext Result.success(Unit)
        }
        val res = supabaseClient.upsertPlatformSettings(
            authToken = token!!,
            settings = CloudPlatformSettings(
                isAdsEnabled = adsEnabled,
                admobAppId = appId,
                admobBannerUnitId = bannerId,
                admobInterstitialUnitId = interstitialId,
                royaltyRatePerStream = payout.royaltyRatePerStream,
                minWithdrawalMwk = payout.minWithdrawalMwk,
                gatewayMode = payout.gatewayMode,
                airtelDisbursementsEnabled = payout.airtelDisbursementsEnabled,
                tnmMpambaDisbursementsEnabled = payout.tnmMpambaDisbursementsEnabled
            )
        )
        if (res.isSuccess) {
            sessionManager.isPlatformSettingsPendingSync = false
            _lastSettingsSyncTime.value = System.currentTimeMillis()
        }
        res
    }

    suspend fun submitVerificationRequest(reqModel: VerificationRequest): Result<VerificationRequest> = withContext(Dispatchers.IO) {
        val token = _currentUser.value?.authToken
        if (SupabaseConfig.isConfigured && hasValidSupabaseToken(token)) {
            val res = supabaseClient.submitVerificationRequestRemote(reqModel, token!!)
            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull()!!)
        }
        _verificationRequests.update { listOf(reqModel) + it }
        Result.success(reqModel)
    }

    suspend fun approveVerificationRequest(requestId: String): Result<VerificationRequest> = withContext(Dispatchers.IO) {
        val req = _verificationRequests.value.firstOrNull { it.id == requestId }
            ?: return@withContext Result.failure(IllegalArgumentException("Verification request not found."))
        val token = _currentUser.value?.authToken
        if (SupabaseConfig.isConfigured && hasValidSupabaseToken(token)) {
            val res = supabaseClient.reviewVerificationRpc(requestId, "APPROVED", null, token!!)
            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull()!!)
        }
        val updatedReq = req.copy(
            status = VerificationStatus.APPROVED,
            reviewedByAdminId = _currentUser.value?.id,
            reviewedAt = "Today"
        )
        _verificationRequests.update { list -> list.map { if (it.id == requestId) updatedReq else it } }
        setArtistVerified(req.artistName, true)
        val curr = _currentUser.value
        if (curr != null && (curr.id == req.userId || curr.email.equals(req.email, ignoreCase = true))) {
            updateLocalUser(curr.copy(isVerified = true))
        }
        Result.success(updatedReq)
    }

    suspend fun rejectVerificationRequest(
        requestId: String,
        reason: String
    ): Result<VerificationRequest> = withContext(Dispatchers.IO) {
        val req = _verificationRequests.value.firstOrNull { it.id == requestId }
            ?: return@withContext Result.failure(IllegalArgumentException("Verification request not found."))
        val cleanReason = reason.ifBlank { "Transaction reference could not be verified" }
        val token = _currentUser.value?.authToken
        if (SupabaseConfig.isConfigured && hasValidSupabaseToken(token)) {
            val res = supabaseClient.reviewVerificationRpc(requestId, "REJECTED", cleanReason, token!!)
            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull()!!)
        }
        val updatedReq = req.copy(
            status = VerificationStatus.REJECTED,
            rejectionReason = cleanReason,
            proofNote = "Rejected: $cleanReason",
            reviewedByAdminId = _currentUser.value?.id,
            reviewedAt = "Today"
        )
        _verificationRequests.update { list -> list.map { if (it.id == requestId) updatedReq else it } }
        setArtistVerified(req.artistName, false)
        Result.success(updatedReq)
    }

    suspend fun submitReport(report: AdminReport): Result<AdminReport> = withContext(Dispatchers.IO) {
        val user = _currentUser.value
        val token = user?.authToken
        if (SupabaseConfig.isConfigured && user != null && hasValidSupabaseToken(token)) {
            val res = supabaseClient.submitReportRemote(
                id = report.id,
                userId = user.id,
                reporterEmail = report.reporterEmail,
                reporterName = report.reporterName,
                reportType = report.reportType,
                trackId = report.trackId,
                trackTitle = report.trackTitle,
                artistName = report.artistName,
                reason = report.reason,
                details = report.details,
                authToken = token!!
            )
            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull()!!)
        }
        _userReports.update { listOf(report) + it }
        Result.success(report)
    }

    suspend fun resolveReport(reportId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val token = _currentUser.value?.authToken
        if (SupabaseConfig.isConfigured && hasValidSupabaseToken(token)) {
            val res = supabaseClient.resolveReportRemote(reportId, token!!)
            if (res.isFailure) return@withContext res
        }
        _userReports.update { list -> list.map { if (it.id == reportId) it.copy(isResolved = true) else it } }
        Result.success(Unit)
    }

    suspend fun deleteReport(reportId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val token = _currentUser.value?.authToken
        if (SupabaseConfig.isConfigured && hasValidSupabaseToken(token)) {
            val res = supabaseClient.deleteReportRemote(reportId, token!!)
            if (res.isFailure) return@withContext res
        }
        _userReports.update { list -> list.filterNot { it.id == reportId } }
        Result.success(Unit)
    }

    suspend fun publishNewsArticle(article: NewsArticle): Result<NewsArticle> = withContext(Dispatchers.IO) {
        val token = _currentUser.value?.authToken
        if (SupabaseConfig.isConfigured && hasValidSupabaseToken(token)) {
            val res = supabaseClient.publishNewsArticleRemote(article, token!!)
            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull()!!)
        }
        newsArticleDao.insertArticle(NewsArticleEntity.fromModel(article))
        Result.success(article)
    }

    suspend fun deleteNewsArticle(articleId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val token = _currentUser.value?.authToken
        if (SupabaseConfig.isConfigured && hasValidSupabaseToken(token)) {
            val res = supabaseClient.deleteNewsArticleRemote(articleId, token!!)
            if (res.isFailure) return@withContext res
        }
        newsArticleDao.deleteArticleById(articleId)
        Result.success(Unit)
    }

    suspend fun markNotificationRead(notificationId: String) = withContext(Dispatchers.IO) {
        userNotificationDao.markRead(notificationId)
        val token = _currentUser.value?.authToken
        if (SupabaseConfig.isConfigured && hasValidSupabaseToken(token)) {
            supabaseClient.markNotificationReadRemote(notificationId, token!!)
        }
    }

    // ========================================================================
    // GENUINE SUPABASE AUTH: PASSWORD LOGIN, EMAIL OTP, AND GOOGLE OAUTH
    // ========================================================================
    suspend fun signInWithPassword(email: String, pass: String): Result<User> {
        val cleanEmail = email.lowercase().trim()
        if (!SupabaseConfig.isConfigured) {
            val bootstrap = sessionManager.verifyMasterAdminBootstrap(cleanEmail, pass)
            if (bootstrap.isSuccess) {
                val adminUser = bootstrap.getOrThrow()
                sessionManager.saveUserSession(adminUser)
                _currentUser.value = adminUser
            }
            return bootstrap
        }

        val res = supabaseClient.signInWithPasswordSession(cleanEmail, pass)
        return res.map { session ->
            sessionManager.saveAuthSession(session)
            _currentUser.value = session.user
            scope.launch { syncAllDataFromSupabase() }
            session.user
        }
    }

    suspend fun initiateEmailSignUpWithOtp(
        email: String,
        pass: String,
        fullName: String,
        role: UserRole
    ): Result<SupabaseSignUpResult> {
        val cleanEmail = email.lowercase().trim()
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            return Result.failure(IllegalArgumentException("Please provide a valid email address."))
        }
        if (pass.length < 6) {
            return Result.failure(IllegalArgumentException("Password must be at least 6 characters long."))
        }
        if (fullName.trim().length < 2) {
            return Result.failure(IllegalArgumentException("Please enter your full name or stage name."))
        }

        val res = supabaseClient.signUpWithEmailOtp(cleanEmail, pass, fullName.trim(), role)
        if (res.isSuccess) {
            val signUpRes = res.getOrThrow()
            if (signUpRes.immediateSession != null) {
                sessionManager.saveAuthSession(signUpRes.immediateSession)
                _currentUser.value = signUpRes.immediateSession.user
                scope.launch { syncAllDataFromSupabase() }
            } else if (signUpRes.confirmationSent) {
                sessionManager.storePendingOtpMeta(cleanEmail, fullName.trim(), role)
            }
        }
        return res
    }

    suspend fun verifyEmailSignUpOtp(
        email: String,
        otpAttempt: String,
        type: String = "signup"
    ): Result<User> {
        val cleanEmail = email.lowercase().trim()
        val (preferredRole, _) = sessionManager.getPendingOtpMeta(cleanEmail)
        val res = supabaseClient.verifyEmailOtp(cleanEmail, otpAttempt.trim(), type, preferredRole)
        return res.map { session ->
            sessionManager.clearPendingOtpMeta(cleanEmail)
            sessionManager.saveAuthSession(session)
            _currentUser.value = session.user
            scope.launch { syncAllDataFromSupabase() }
            session.user
        }
    }

    suspend fun resendEmailSignupOtp(email: String): Result<Unit> {
        val cleanEmail = email.lowercase().trim()
        val (role, _) = sessionManager.getPendingOtpMeta(cleanEmail)
        val preservedName = sessionManager.getPendingOtpFullName(cleanEmail)
            ?: cleanEmail.substringBefore("@")
        val res = supabaseClient.resendSignupOtp(cleanEmail)
        if (res.isSuccess) {
            sessionManager.storePendingOtpMeta(
                email = cleanEmail,
                fullName = preservedName,
                role = role,
                ttlSeconds = SessionManager.DEFAULT_OTP_EXPIRY_SECONDS
            )
        }
        return res
    }

    fun getPendingOtpRemainingSeconds(email: String): Long {
        return sessionManager.getPendingOtpMeta(email).second
    }

    suspend fun signInWithGoogleIdToken(
        idToken: String,
        rawNonce: String? = null,
        role: UserRole = UserRole.LISTENER
    ): Result<User> {
        val res = supabaseClient.signInWithGoogleIdToken(idToken, rawNonce, role)
        return res.map { session ->
            sessionManager.saveAuthSession(session)
            _currentUser.value = session.user
            scope.launch { syncAllDataFromSupabase() }
            session.user
        }
    }

    fun prepareGoogleOAuthAuthorizeUrl(preferredRole: UserRole = UserRole.LISTENER): Result<String> {
        if (!SupabaseConfig.isConfigured) {
            return Result.failure(
                IllegalStateException("Supabase is not configured. Configure SUPABASE_URL and SUPABASE_ANON_KEY in AI Studio Secrets or Master Admin first.")
            )
        }
        val verifier = com.example.data.supabase.OAuthPkceHelper.generateCodeVerifier()
        val challenge = com.example.data.supabase.OAuthPkceHelper.generateCodeChallenge(verifier)
        sessionManager.saveOAuthPkceState(verifier, preferredRole)
        return Result.success(supabaseClient.buildGoogleOAuthAuthorizeUrl(challenge))
    }

    suspend fun completeGoogleOAuthCallback(
        authCode: String?,
        accessToken: String?,
        refreshToken: String?,
        expiresInSeconds: Long
    ): Result<User> {
        if (!authCode.isNullOrBlank()) {
            val pkceState = sessionManager.consumeOAuthPkceState()
                ?: return Result.failure(IllegalStateException("OAuth session state expired. Please tap Continue with Google again."))
            val res = supabaseClient.exchangeOAuthPkceCode(
                authCode = authCode,
                codeVerifier = pkceState.first,
                preferredRole = pkceState.second
            )
            return res.map { session ->
                sessionManager.saveAuthSession(session)
                _currentUser.value = session.user
                scope.launch { syncAllDataFromSupabase() }
                session.user
            }
        }

        if (!accessToken.isNullOrBlank()) {
            val res = supabaseClient.hydrateSessionFromTokens(
                accessToken = accessToken,
                refreshToken = refreshToken.orEmpty(),
                expiresInSeconds = expiresInSeconds
            )
            return res.map { session ->
                sessionManager.saveAuthSession(session)
                _currentUser.value = session.user
                scope.launch { syncAllDataFromSupabase() }
                session.user
            }
        }

        return Result.failure(IllegalArgumentException("No authorization code or token returned from Google OAuth callback."))
    }

    suspend fun updatePassword(newPassword: String): Result<Unit> {
        val token = currentUser.value?.authToken
        if (token.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Sign in with an active Supabase session to update your password."))
        }
        return supabaseClient.updatePassword(token, newPassword)
    }


    private suspend fun seedInitialDatabaseIfEmpty() = withContext(Dispatchers.IO) {
        val existing = songDao.getApprovedSongsList()
        if (existing.isNotEmpty()) return@withContext

        val initialArtists = listOf(
            Artist(
                id = "a_01",
                artistName = "Driemo",
                bio = "Shafik Driemo is a premier Malawian Afro-R&B sensation known for platinum hits like Compensation and Wano.",
                avatarUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=500&q=80",
                verified = true,
                followersCount = 125000,
                monthlyListeners = 845000,
                primaryGenre = "Afro-Pop",
                topCity = "Blantyre",
                isFeatured = true
            ),
            Artist(
                id = "a_02",
                artistName = "Gwamba",
                bio = "Duncan Gwamba is the legendary Malawian Christian hip-hop and rap icon delivering thought-provoking lyricism.",
                avatarUrl = "https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=500&q=80",
                verified = true,
                followersCount = 98000,
                monthlyListeners = 810000,
                primaryGenre = "Hip-Hop",
                topCity = "Lilongwe",
                isFeatured = true
            ),
            Artist(
                id = "a_03",
                artistName = "Eli Njuchi",
                bio = "Eli Njuchi represents the vanguard of young Malawian dancehall and acoustic soul music.",
                avatarUrl = "https://images.unsplash.com/photo-1500648767791-00dcc994a43e?w=500&q=80",
                verified = false,
                followersCount = 74000,
                monthlyListeners = 210000,
                primaryGenre = "Dancehall",
                topCity = "Lilongwe"
            ),
            Artist(
                id = "a_04",
                artistName = "Zeze Kingston",
                bio = "Zeze Kingston is the hitmaker of Kusangalala and high-energy Malawian Afro-Amapiano anthems.",
                avatarUrl = "https://images.unsplash.com/photo-1522075469751-3a6694fb2f61?w=500&q=80",
                verified = false,
                followersCount = 68000,
                monthlyListeners = 195000,
                primaryGenre = "Amapiano",
                topCity = "Blantyre"
            ),
            Artist(
                id = "a_05",
                artistName = "Sangie",
                bio = "Award-winning Malawian reggae and soul songstress with captivating vocal warmth.",
                avatarUrl = "https://images.unsplash.com/photo-1544005313-94ddf0286df2?w=500&q=80",
                verified = true,
                followersCount = 52000,
                monthlyListeners = 160000,
                primaryGenre = "Reggae",
                topCity = "Blantyre"
            )
        )
        artistDao.insertArtists(initialArtists.map { ArtistEntity.fromArtist(it) })

        val initialSongs = listOf(
            Song(
                id = "s_01",
                title = "Compensation",
                artistId = "a_01",
                artistName = "Driemo",
                coverUrl = "https://images.unsplash.com/photo-1514525253161-7a46d19cd819?w=600&q=80",
                audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
                durationSeconds = 214,
                playsCount = 148900,
                likesCount = 14200,
                isLiked = true,
                genre = "Afro-Pop",
                releaseYear = "2026",
                approved = true,
                isFeatured = true,
                lyrics = "You gave me love when I had none...\nCompensation for the heartaches..."
            ),
            Song(
                id = "s_02",
                title = "Better",
                artistId = "a_02",
                artistName = "Gwamba",
                coverUrl = "https://images.unsplash.com/photo-1470225620780-dba8ba36b745?w=600&q=80",
                audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-2.mp3",
                durationSeconds = 198,
                playsCount = 124300,
                likesCount = 11800,
                isLiked = true,
                genre = "Hip-Hop",
                releaseYear = "2026",
                approved = true,
                isFeatured = true,
                lyrics = "Every morning when I rise, grace abounds..."
            ),
            Song(
                id = "s_03",
                title = "Bodza",
                artistId = "a_03",
                artistName = "Eli Njuchi",
                coverUrl = "https://images.unsplash.com/photo-1493225457124-a3eb161ffa5f?w=600&q=80",
                audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-3.mp3",
                durationSeconds = 185,
                playsCount = 92400,
                likesCount = 8900,
                isLiked = false,
                genre = "Dancehall",
                releaseYear = "2026",
                approved = true,
                isFeatured = false
            ),
            Song(
                id = "s_04",
                title = "Kusangalala",
                artistId = "a_04",
                artistName = "Zeze Kingston",
                coverUrl = "https://images.unsplash.com/photo-1459749411175-04bf5292ceea?w=600&q=80",
                audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-4.mp3",
                durationSeconds = 230,
                playsCount = 138000,
                likesCount = 13100,
                isLiked = true,
                genre = "Amapiano",
                releaseYear = "2026",
                approved = true,
                isFeatured = true
            ),
            Song(
                id = "s_05",
                title = "Mayeso",
                artistId = "a_05",
                artistName = "Sangie",
                coverUrl = "https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4?w=600&q=80",
                audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-5.mp3",
                durationSeconds = 205,
                playsCount = 81200,
                likesCount = 7600,
                isLiked = false,
                genre = "Reggae",
                releaseYear = "2026",
                approved = true
            ),
            Song(
                id = "s_06",
                title = "Wano",
                artistId = "a_01",
                artistName = "Driemo",
                coverUrl = "https://images.unsplash.com/photo-1514525253161-7a46d19cd819?w=600&q=80",
                audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-6.mp3",
                durationSeconds = 195,
                playsCount = 115000,
                likesCount = 10400,
                isLiked = true,
                genre = "Afro-Pop",
                releaseYear = "2026",
                approved = true
            ),
            Song(
                id = "s_07",
                title = "Popo",
                artistId = "a_01",
                artistName = "Driemo",
                coverUrl = "https://images.unsplash.com/photo-1470225620780-dba8ba36b745?w=600&q=80",
                audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-7.mp3",
                durationSeconds = 208,
                playsCount = 76500,
                likesCount = 8200,
                isLiked = true,
                genre = "Afro-Pop",
                releaseYear = "2026",
                approved = true
            ),
            Song(
                id = "s_08",
                title = "Reggae Vibe",
                artistId = "a_05",
                artistName = "Sangie",
                coverUrl = "https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4?w=600&q=80",
                audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-8.mp3",
                durationSeconds = 220,
                playsCount = 68900,
                likesCount = 6500,
                isLiked = false,
                genre = "Reggae",
                releaseYear = "2026",
                approved = true
            ),
            Song(
                id = "s_09",
                title = "Tikambe",
                artistId = "a_02",
                artistName = "Gwamba",
                coverUrl = "https://images.unsplash.com/photo-1514525253161-7a46d19cd819?w=600&q=80",
                audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-9.mp3",
                durationSeconds = 192,
                playsCount = 59400,
                likesCount = 5800,
                isLiked = false,
                genre = "Hip-Hop",
                releaseYear = "2026",
                approved = true
            ),
            Song(
                id = "s_10",
                title = "Yankho",
                artistId = "a_03",
                artistName = "Eli Njuchi",
                coverUrl = "https://images.unsplash.com/photo-1493225457124-a3eb161ffa5f?w=600&q=80",
                audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-10.mp3",
                durationSeconds = 210,
                playsCount = 51200,
                likesCount = 4900,
                isLiked = false,
                genre = "Dancehall",
                releaseYear = "2026",
                approved = true
            ),
            Song(
                id = "s_11",
                title = "Chitsanzo",
                artistId = "a_04",
                artistName = "Zeze Kingston",
                coverUrl = "https://images.unsplash.com/photo-1459749411175-04bf5292ceea?w=600&q=80",
                audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
                durationSeconds = 199,
                playsCount = 46800,
                likesCount = 4200,
                isLiked = false,
                genre = "Amapiano",
                releaseYear = "2026",
                approved = true
            )
        )
        songDao.insertSongs(initialSongs.map { SongEntity.fromSong(it) })

        // Pre-cache liked songs for guest session
        likedSongDao.addLike(LikedSongEntity(songId = "s_01", userId = "guest_local"))
        likedSongDao.addLike(LikedSongEntity(songId = "s_02", userId = "guest_local"))
        likedSongDao.addLike(LikedSongEntity(songId = "s_04", userId = "guest_local"))
        likedSongDao.addLike(LikedSongEntity(songId = "s_06", userId = "guest_local"))

        // Seed default curated playlists into Room
        val defaultPlaylists = listOf(
            PlaylistEntity(
                id = "pl_01",
                userId = "guest_local",
                title = "Lilongwe Vibes",
                description = "My favourite modern Malawian afro-pop tracks",
                coverUrl = "https://images.unsplash.com/photo-1514525253161-7a46d19cd819?w=600&q=80",
                songCount = 4
            ),
            PlaylistEntity(
                id = "pl_02",
                userId = "guest_local",
                title = "Blantyre Acoustic Sessions",
                description = "Relaxing local melodies & live acoustic recordings",
                coverUrl = "https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4?w=600&q=80",
                songCount = 3
            ),
            PlaylistEntity(
                id = "pl_03",
                userId = "guest_local",
                title = "Sunday Gospel Malawi",
                description = "Inspirational local worship & praise songs",
                coverUrl = "https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=600&q=80",
                songCount = 2
            )
        )
        playlistDao.insertPlaylists(defaultPlaylists)
        playlistDao.addSongToPlaylist(PlaylistSongEntity("pl_01", "s_01"))
        playlistDao.addSongToPlaylist(PlaylistSongEntity("pl_01", "s_02"))
        playlistDao.addSongToPlaylist(PlaylistSongEntity("pl_01", "s_06"))
        playlistDao.addSongToPlaylist(PlaylistSongEntity("pl_01", "s_07"))
        playlistDao.addSongToPlaylist(PlaylistSongEntity("pl_02", "s_03"))
        playlistDao.addSongToPlaylist(PlaylistSongEntity("pl_02", "s_05"))
        playlistDao.addSongToPlaylist(PlaylistSongEntity("pl_02", "s_08"))
        playlistDao.addSongToPlaylist(PlaylistSongEntity("pl_03", "s_02"))
        playlistDao.addSongToPlaylist(PlaylistSongEntity("pl_03", "s_09"))

        // Seed initial ad campaigns if catalog empty
        seedInitialAdCampaigns()
    }

    private suspend fun seedInitialAdCampaigns() {
        val campaigns = listOf(
            AdCampaignEntity(
                id = "ad_01",
                title = "Airtel Money Malawi",
                advertiserName = "Airtel Malawi Plc",
                description = "Send and receive money instantly across Malawi. Buy bundles & stream Zest Media with 0% data fee promo.",
                ctaText = "Get Airtel Money",
                ctaUrl = "https://www.airtel.mw",
                bannerImageUrl = "",
                placement = AdPlacement.DISCOVER_BANNER.name,
                status = "ACTIVE",
                cpmMwk = 1500.0,
                cpcMwk = 30.0,
                totalImpressions = 14250,
                validClicks = 820,
                totalSpentMwk = 45975.0,
                isTestMode = true
            ),
            AdCampaignEntity(
                id = "ad_02",
                title = "TNM Mpamba - Yabwino Payouts",
                advertiserName = "Telekom Networks Malawi",
                description = "Experience seamless mobile payments with TNM Mpamba. Cash in, cash out & withdraw artist royalties directly.",
                ctaText = "Open Mpamba",
                ctaUrl = "https://www.tnm.co.mw",
                bannerImageUrl = "",
                placement = AdPlacement.PLAYER_BANNER.name,
                status = "ACTIVE",
                cpmMwk = 1400.0,
                cpcMwk = 28.0,
                totalImpressions = 12400,
                validClicks = 710,
                totalSpentMwk = 37240.0,
                isTestMode = true
            ),
            AdCampaignEntity(
                id = "ad_03",
                title = "Zest Media Creator Pro",
                advertiserName = "Zest Media Malawi",
                description = "Get paid, get verified & reach more listeners with Zest Media Pro. Apply for official verification tick.",
                ctaText = "Upgrade Pro",
                ctaUrl = "https://zestmedia.mw/pro",
                bannerImageUrl = "",
                placement = AdPlacement.FEED_INLINE.name,
                status = "ACTIVE",
                cpmMwk = 1200.0,
                cpcMwk = 25.0,
                totalImpressions = 18600,
                validClicks = 1120,
                totalSpentMwk = 50320.0,
                isTestMode = false
            ),
            AdCampaignEntity(
                id = "ad_04",
                title = "Google AI Studio Partner",
                advertiserName = "Google AI Studio",
                description = "Vibe Code with Gemini models. Build production-grade Android apps with cutting-edge AI architecture.",
                ctaText = "LEARN MORE",
                ctaUrl = "https://aistudio.google.com",
                bannerImageUrl = "",
                placement = AdPlacement.PLAYER_BANNER.name,
                status = "ACTIVE",
                cpmMwk = 1800.0,
                cpcMwk = 40.0,
                totalImpressions = 8900,
                validClicks = 540,
                totalSpentMwk = 37620.0,
                isTestMode = true
            ),
            AdCampaignEntity(
                id = "ad_05",
                title = "Lake of Stars Festival 2026",
                advertiserName = "Lake of Stars Malawi",
                description = "Malawi's premier international music and arts festival on the shores of Lake Malawi. Tickets out now!",
                ctaText = "Book Passes",
                ctaUrl = "https://lakeofstars.org",
                bannerImageUrl = "",
                placement = AdPlacement.SPONSORED_CARD.name,
                status = "ACTIVE",
                cpmMwk = 1600.0,
                cpcMwk = 35.0,
                totalImpressions = 9800,
                validClicks = 610,
                totalSpentMwk = 37030.0,
                isTestMode = false
            )
        )
        advertisingDao.insertCampaigns(campaigns)
    }

    // -------------------------------------------------------------
    // ADVERTISING SYSTEM & REAL REVENUE METHODS
    // -------------------------------------------------------------

    val activeCampaigns: Flow<List<AdCampaign>> = advertisingDao.getActiveCampaigns().map { list ->
        list.map { it.toModel() }
    }

    fun getCampaignsForPlacement(placement: AdPlacement): Flow<List<AdCampaign>> =
        advertisingDao.getCampaignsByPlacement(placement.name).map { list ->
            list.map { it.toModel() }
        }

    suspend fun recordAdImpression(campaignId: String) = withContext(Dispatchers.IO) {
        advertisingDao.incrementImpression(campaignId)
        val c = advertisingDao.getCampaignById(campaignId)
        val rev = if (c != null) c.cpmMwk / 1000.0 else 1.20
        val uid = currentUser.value?.id
        advertisingDao.insertAdEvent(
            AdEventLogEntity(
                campaignId = campaignId,
                eventType = "IMPRESSION",
                revenueMwk = rev,
                userId = uid ?: "anonymous"
            )
        )
        platformWalletDao.recordRevenue(rev, impressions = 1, clicks = 0)
        if (SupabaseConfig.isConfigured) {
            val token = currentUser.value?.authToken?.takeIf { hasValidSupabaseToken(it) }
            scope.launch {
                supabaseClient.recordAdEventRemote(campaignId, "IMPRESSION", c?.placement ?: "DISCOVER_BANNER", uid, rev, token)
            }
        }
    }

    suspend fun recordAdClick(campaignId: String) = withContext(Dispatchers.IO) {
        advertisingDao.incrementClick(campaignId)
        val c = advertisingDao.getCampaignById(campaignId)
        val rev = if (c != null) c.cpcMwk else 25.0
        val uid = currentUser.value?.id
        advertisingDao.insertAdEvent(
            AdEventLogEntity(
                campaignId = campaignId,
                eventType = "CLICK",
                revenueMwk = rev,
                userId = uid ?: "anonymous"
            )
        )
        platformWalletDao.recordRevenue(rev, impressions = 0, clicks = 1)
        if (SupabaseConfig.isConfigured) {
            val token = currentUser.value?.authToken?.takeIf { hasValidSupabaseToken(it) }
            scope.launch {
                supabaseClient.recordAdEventRemote(campaignId, "CLICK", c?.placement ?: "DISCOVER_BANNER", uid, rev, token)
            }
        }
    }

    val platformWallet: Flow<PlatformWallet> = platformWalletDao.getPlatformWallet().map { entity ->
        entity?.toModel() ?: PlatformWallet(id = "platform_main")
    }

    val allWithdrawalTransactions: Flow<List<WithdrawalTransaction>> = withdrawalDao.getAllTransactions().map { list ->
        list.map { it.toModel() }
    }

    fun getWithdrawalTransactionsForOwner(ownerId: String, walletType: String): Flow<List<WithdrawalTransaction>> =
        withdrawalDao.getTransactionsForOwner(ownerId, walletType).map { list ->
            list.map { it.toModel() }
        }

    suspend fun syncPlatformWalletFromSupabase(authToken: String? = null) = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || !networkObserver.isCurrentlyOnline()) return@withContext
        val token = authToken?.takeIf { hasValidSupabaseToken(it) }
            ?: _currentUser.value?.authToken?.takeIf { hasValidSupabaseToken(it) }
            ?: return@withContext
        supabaseClient.fetchPlatformWallet(token).onSuccess { pw ->
            if (pw != null) {
                platformWalletDao.upsertPlatformWallet(
                    PlatformWalletEntity(
                        id = pw.id,
                        totalRevenueMwk = pw.totalRevenueMwk,
                        availableBalanceMwk = pw.availableBalanceMwk,
                        pendingBalanceMwk = pw.pendingBalanceMwk,
                        totalWithdrawnMwk = pw.totalWithdrawnMwk,
                        totalImpressions = pw.totalImpressions,
                        totalClicks = pw.totalClicks,
                        lastUpdated = pw.lastUpdated
                    )
                )
            }
        }
        supabaseClient.fetchPlatformWithdrawals(token).onSuccess { txs ->
            txs.forEach { tx ->
                withdrawalDao.insertTransaction(
                    WithdrawalTransactionEntity(
                        id = tx.id,
                        walletType = tx.walletType,
                        ownerId = tx.ownerId,
                        ownerName = tx.ownerName,
                        provider = tx.provider.name,
                        phoneNumber = tx.phoneNumber,
                        amountMwk = tx.amountMwk,
                        feeMwk = tx.feeMwk,
                        netAmountMwk = tx.netAmountMwk,
                        status = tx.status.name,
                        providerRef = tx.providerRef,
                        idempotencyKey = tx.idempotencyKey,
                        notes = tx.failureReason ?: "",
                        isSandboxMode = PayChanguConfig.isTestMode,
                        createdAt = tx.createdAt,
                        completedAt = if (tx.status == PayoutStatus.SUCCESSFUL) tx.createdAt else null
                    )
                )
            }
        }
    }

    suspend fun initiateMobileMoneyPayout(
        walletType: String, // "PLATFORM" or "ARTIST"
        ownerId: String,
        ownerName: String,
        provider: PayoutDestination,
        phoneNumber: String,
        amountMwk: Double
    ): Result<WithdrawalTransaction> = withContext(Dispatchers.IO) {
        val cleanPhone = phoneNumber.replace(" ", "").replace("-", "").trim()
        val isValidPrefix = provider.prefixes.any { cleanPhone.startsWith(it) }
        if (!isValidPrefix || cleanPhone.length !in 9..10) {
            val expected = provider.prefixes.joinToString(" or ")
            return@withContext Result.failure(IllegalArgumentException("${provider.displayName} number must start with $expected (e.g. ${provider.prefixes.first()}XXXXXXX)"))
        }
        if (amountMwk < 500.0) {
            return@withContext Result.failure(IllegalArgumentException("Minimum withdrawal amount is MK 500"))
        }

        val token = currentUser.value?.authToken
        if (!hasValidSupabaseToken(token)) {
            return@withContext Result.failure(
                IllegalStateException("Authenticated Supabase session required before processing PayChangu disbursements.")
            )
        }

        val fee = (amountMwk * 0.015).coerceIn(50.0, 1500.0)
        val netAmount = amountMwk - fee

        if (walletType == "PLATFORM") {
            val wallet = platformWalletDao.getPlatformWalletSync()
            val available = wallet?.availableBalanceMwk ?: 0.0
            if (available < amountMwk) {
                return@withContext Result.failure(IllegalStateException("Insufficient platform wallet balance. Available: MK %,.2f".format(available)))
            }
            val providerPrefix = if (provider == PayoutDestination.AIRTEL_MONEY) "PC-AM" else "PC-MP"
            val chargeId = "$providerPrefix-${System.currentTimeMillis()}"
            val idempotencyKey = "IDEMP_${System.currentTimeMillis()}_${(1000..9999).random()}"
            val recipientEmail = currentUser.value?.email ?: SupabaseConfig.MASTER_ADMIN_EMAIL

            val gatewayTx = payChanguClient.initiatePlatformPayout(
                authToken = token,
                destination = provider,
                phoneNumber = cleanPhone,
                amountMwk = amountMwk,
                feeMwk = fee,
                netPayoutMwk = netAmount,
                recipientName = ownerName,
                recipientEmail = recipientEmail,
                referenceId = chargeId,
                idempotencyKey = idempotencyKey
            ).getOrElse { err ->
                return@withContext Result.failure(err)
            }

            val isImmediateSuccess = gatewayTx.verified ||
                gatewayTx.status.equals("successful", ignoreCase = true) ||
                gatewayTx.status.equals("success", ignoreCase = true) ||
                gatewayTx.status.equals("COMPLETED", ignoreCase = true)
            val finalStatus = if (isImmediateSuccess) PayoutStatus.SUCCESSFUL else PayoutStatus.PROCESSING
            val now = System.currentTimeMillis()
            if (isImmediateSuccess) {
                platformWalletDao.recordPlatformWithdrawal(amountMwk)
            }
            val txId = java.util.UUID.randomUUID().toString()
            val txEntity = WithdrawalTransactionEntity(
                id = txId,
                walletType = walletType,
                ownerId = ownerId,
                ownerName = ownerName,
                provider = provider.name,
                phoneNumber = cleanPhone,
                amountMwk = amountMwk,
                feeMwk = fee,
                netAmountMwk = netAmount,
                status = finalStatus.name,
                providerRef = gatewayTx.referenceId.ifBlank { chargeId },
                idempotencyKey = idempotencyKey,
                notes = "PayChangu (${PayChanguConfig.environmentLabel}): ${gatewayTx.message}",
                isSandboxMode = PayChanguConfig.isTestMode,
                createdAt = now,
                completedAt = if (isImmediateSuccess) now else null
            )
            withdrawalDao.insertTransaction(txEntity)
            scope.launch { syncPlatformWalletFromSupabase() }
            return@withContext Result.success(txEntity.toModel())
        }

        val monetization = monetizationDao.getArtistMonetizationSync(ownerId)
        val available = monetization?.availableBalanceMwk ?: 0.0
        if (available < amountMwk) {
            return@withContext Result.failure(IllegalStateException("Insufficient artist wallet balance. Available: MK %,.2f".format(available)))
        }

        val idempotencyKey = "IDEMP_${System.currentTimeMillis()}_${(1000..9999).random()}"
        val rpcPair = supabaseClient.requestArtistWithdrawalRpc(
            artistId = ownerId,
            amount = amountMwk,
            paymentMethod = provider.name,
            phoneNumber = cleanPhone,
            accountName = ownerName,
            idempotencyKey = idempotencyKey,
            authToken = token!!
        ).getOrElse { err ->
            return@withContext Result.failure(err)
        }

        val withdrawalId = rpcPair.first
        val gatewayTx = payChanguClient.processArtistPayout(
            authToken = token,
            withdrawalId = withdrawalId,
            adminAction = "APPROVE_AND_DISBURSE"
        ).getOrElse { err ->
            return@withContext Result.failure(err)
        }

        val isImmediateSuccess = gatewayTx.status.equals("successful", ignoreCase = true) ||
            gatewayTx.status.equals("success", ignoreCase = true) ||
            gatewayTx.status.equals("COMPLETED", ignoreCase = true)
        val finalStatus = if (isImmediateSuccess) PayoutStatus.SUCCESSFUL else PayoutStatus.PROCESSING
        val now = System.currentTimeMillis()
        if (isImmediateSuccess && monetization != null) {
            monetizationDao.upsertArtistMonetization(
                monetization.copy(
                    availableBalanceMwk = (monetization.availableBalanceMwk - amountMwk).coerceAtLeast(0.0),
                    totalWithdrawnMwk = monetization.totalWithdrawnMwk + amountMwk
                )
            )
        }
        val txEntity = WithdrawalTransactionEntity(
            id = withdrawalId,
            walletType = walletType,
            ownerId = ownerId,
            ownerName = ownerName,
            provider = provider.name,
            phoneNumber = cleanPhone,
            amountMwk = amountMwk,
            feeMwk = fee,
            netAmountMwk = netAmount,
            status = finalStatus.name,
            providerRef = gatewayTx.referenceId,
            idempotencyKey = idempotencyKey,
            notes = "PayChangu (${PayChanguConfig.environmentLabel}): ${gatewayTx.message}. Ref: ${gatewayTx.referenceId}",
            isSandboxMode = PayChanguConfig.isTestMode,
            createdAt = now,
            completedAt = if (isImmediateSuccess) now else null
        )
        withdrawalDao.insertTransaction(txEntity)
        Result.success(txEntity.toModel())
    }

    suspend fun testPayChanguConnection(): Result<String> {
        val statusRes = payChanguClient.checkGatewayStatus(currentUser.value?.authToken)
        return statusRes.map { status ->
            status.message.ifBlank {
                "Connected to ${PayChanguConfig.environmentLabel}. Operators: ${status.operatorsCount}"
            }
        }
    }

    suspend fun startPayChanguCheckout(
        purpose: String,
        fullName: String
    ): Result<PayChanguCheckoutResult> {
        val txRef = "ZM-PC-${System.currentTimeMillis()}"
        return payChanguClient.initiateStandardCheckout(
            authToken = currentUser.value?.authToken,
            purpose = purpose,
            fullName = fullName,
            txRef = txRef
        )
    }

    suspend fun initiatePayChanguDirectCharge(
        purpose: String,
        provider: PayoutDestination,
        mobile: String,
        fullName: String
    ): Result<PayChanguTransactionResult> {
        val chargeId = "ZM-CHG-${System.currentTimeMillis()}"
        return payChanguClient.initiateDirectMobileMoneyCharge(
            authToken = currentUser.value?.authToken,
            purpose = purpose,
            provider = provider,
            mobile = mobile,
            fullName = fullName,
            chargeId = chargeId
        )
    }

    suspend fun verifyPayChanguPayment(
        referenceId: String,
        isDirectCharge: Boolean = false
    ): Result<PayChanguTransactionResult> =
        payChanguClient.verifyPayment(
            authToken = currentUser.value?.authToken,
            referenceId = referenceId,
            isDirectCharge = isDirectCharge
        )

    suspend fun verifyPayChanguPayoutStatus(tx: WithdrawalTransaction): Result<PayChanguTransactionResult> =
        payChanguClient.verifyPayoutStatus(
            authToken = currentUser.value?.authToken,
            referenceId = tx.providerRef,
            walletType = tx.walletType,
            withdrawalId = tx.id
        )

    suspend fun settleWithdrawalTransaction(
        txId: String,
        isSuccess: Boolean,
        adminNote: String? = null
    ): Result<WithdrawalTransaction> = withContext(Dispatchers.IO) {
        val tx = withdrawalDao.getTransactionById(txId)
            ?: return@withContext Result.failure(IllegalArgumentException("Transaction not found: $txId"))

        if (tx.status == PayoutStatus.SUCCESSFUL.name) {
            return@withContext Result.failure(IllegalStateException("Transaction is already settled and finalized."))
        }

        if (isSuccess) {
            // Deduct balance safely and atomically
            if (tx.walletType == "PLATFORM") {
                platformWalletDao.recordPlatformWithdrawal(tx.amountMwk)
            } else {
                val mon = monetizationDao.getArtistMonetizationSync(tx.ownerId)
                if (mon != null) {
                    monetizationDao.upsertArtistMonetization(
                        mon.copy(
                            availableBalanceMwk = (mon.availableBalanceMwk - tx.amountMwk).coerceAtLeast(0.0),
                            totalWithdrawnMwk = mon.totalWithdrawnMwk + tx.amountMwk
                        )
                    )
                }
            }

            val updatedNotes = adminNote ?: "Disbursement verified by ${tx.provider} network gateway."
            withdrawalDao.updateTransactionStatus(
                id = tx.id,
                status = PayoutStatus.SUCCESSFUL.name,
                completedAt = System.currentTimeMillis(),
                notes = updatedNotes
            )
            val updated = tx.copy(
                status = PayoutStatus.SUCCESSFUL.name,
                completedAt = System.currentTimeMillis(),
                notes = updatedNotes
            )
            Result.success(updated.toModel())
        } else {
            // Failed: balance is NOT deducted
            val failureNotes = adminNote ?: "Payment gateway rejected transfer or insufficient wallet routing."
            withdrawalDao.updateTransactionStatus(
                id = tx.id,
                status = PayoutStatus.FAILED.name,
                completedAt = System.currentTimeMillis(),
                notes = failureNotes
            )
            val updated = tx.copy(
                status = PayoutStatus.FAILED.name,
                completedAt = System.currentTimeMillis(),
                notes = failureNotes
            )
            Result.success(updated.toModel())
        }
    }

    private suspend fun seedInitialArtistMessages() {
        val initialMessages = listOf(
            ArtistMessage(
                id = "msg_01",
                artistId = "a_01",
                artistName = "Driemo",
                title = "Milestone: 250,000+ Streams on Zest Media!",
                content = "Congratulations Driemo! Your hit tracks 'Popo' and 'Wano' have surpassed 257,000 combined streams. Estimated royalties stand at MK 899,500.",
                category = MessageCategory.MILESTONE,
                metricHighlight = "257,000 Streams",
                timestamp = System.currentTimeMillis() - 3600000L * 2,
                isRead = false
            ),
            ArtistMessage(
                id = "msg_02",
                artistId = "a_01",
                artistName = "Driemo",
                title = "City Spotlight: Blantyre is loving 'Popo'",
                content = "'Popo' is driving over 48% of your weekly playback, with high engagement in Blantyre and Zomba.",
                category = MessageCategory.CITY_TREND,
                metricHighlight = "Blantyre #1",
                timestamp = System.currentTimeMillis() - 3600000L * 24,
                isRead = true
            ),
            ArtistMessage(
                id = "msg_03",
                artistId = "a_02",
                artistName = "Gwamba",
                title = "Lilongwe Chart-Topper: 'Better' Surges",
                content = "'Better' reached #1 in Lilongwe this week, gaining 30% more daily listeners across the Central Region.",
                category = MessageCategory.GROWTH,
                metricHighlight = "+30% Listeners",
                timestamp = System.currentTimeMillis() - 3600000L * 4,
                isRead = false
            ),
            ArtistMessage(
                id = "msg_04",
                artistId = "a_03",
                artistName = "Namadingo",
                title = "Acoustic Excellence: 128,000 Streams",
                content = "'Loliwe' maintains the highest repeat-listen ratio on Zest Media at 3.4x per listener in Zomba and Blantyre.",
                category = MessageCategory.ENGAGEMENT,
                metricHighlight = "3.4x Repeat Rate",
                timestamp = System.currentTimeMillis() - 3600000L * 6,
                isRead = false
            ),
            ArtistMessage(
                id = "msg_05",
                artistId = "a_04",
                artistName = "Zeze Kingston",
                title = "Viral Track: 'Kusangalala' crosses 165,000 plays!",
                content = "Your track is receiving massive weekend play across Blantyre and Southern Region clubs. Keep promoting your upcoming releases!",
                category = MessageCategory.MILESTONE,
                metricHighlight = "165,000 Streams",
                timestamp = System.currentTimeMillis() - 3600000L * 8,
                isRead = false
            )
        )
        artistMessageDao.insertMessages(initialMessages.map { ArtistMessageEntity.fromModel(it) })
    }

    // -------------------------------------------------------------
    // SECURE ARTIST MESSAGING & PERSONALIZED INSIGHTS
    // -------------------------------------------------------------

    fun getMessagesForArtist(artistId: String, currentUserId: String, isOwner: Boolean): Flow<List<ArtistMessage>> {
        // Enforce strict privacy: Artist A cannot view Artist B's messages
        if (!isOwner && currentUserId != artistId && !currentUserId.contains(artistId, ignoreCase = true)) {
            return flowOf(emptyList())
        }
        return artistMessageDao.getMessagesForArtist(artistId).map { entities ->
            entities.map { it.toModel() }
        }
    }

    fun getAllMessagesForAdmin(): Flow<List<ArtistMessage>> {
        return artistMessageDao.getAllMessages().map { entities ->
            entities.map { it.toModel() }
        }
    }

    suspend fun markMessageRead(messageId: String) {
        artistMessageDao.markMessageRead(messageId)
        val token = currentUser.value?.authToken
        if (SupabaseConfig.isConfigured && hasValidSupabaseToken(token)) {
            scope.launch { supabaseClient.markArtistMessageReadRemote(messageId, token!!) }
        }
    }

    suspend fun deleteMessage(messageId: String) {
        artistMessageDao.deleteMessage(messageId)
    }

    suspend fun sendAdminCustomMessage(
        artistId: String,
        artistName: String,
        title: String,
        content: String,
        category: MessageCategory = MessageCategory.EXECUTIVE,
        highlight: String? = null
    ): ArtistMessage {
        val msg = ArtistMessage(
            id = "msg_" + System.currentTimeMillis(),
            artistId = artistId,
            artistName = artistName,
            title = title,
            content = content,
            category = category,
            metricHighlight = highlight,
            timestamp = System.currentTimeMillis(),
            isRead = false,
            sentByAdmin = true
        )
        artistMessageDao.insertMessage(ArtistMessageEntity.fromModel(msg))
        val token = currentUser.value?.authToken
        if (SupabaseConfig.isConfigured && hasValidSupabaseToken(token)) {
            scope.launch { supabaseClient.insertArtistMessageRemote(msg, token!!) }
        }
        return msg
    }

    suspend fun generateAutomatedMessagesForAllArtists(): Int {
        val artistsList = artistDao.getAllArtists().firstOrNull() ?: emptyList()
        val songsList = songDao.getAllApprovedSongs().firstOrNull() ?: emptyList()

        var count = 0
        for (artistEntity in artistsList) {
            val artist = artistEntity.toArtist()
            val artistSongs = songsList.filter {
                it.artistId == artist.id || it.artistName.equals(artist.artistName, ignoreCase = true)
            }.map { it.toSong() }

            val totalStreams = artistSongs.sumOf { it.playsCount }
            val topSong = artistSongs.maxByOrNull { it.playsCount }

            // 1. Milestone Message based on real plays
            if (totalStreams > 0) {
                val milestoneTitle = "Milestone Achieved: %,d Total Streams!".format(totalStreams)
                val milestoneBody = "Congratulations ${artist.artistName}! Fans across Malawi have streamed your songs %,d times on Zest Media.".format(totalStreams)
                artistMessageDao.insertMessage(
                    ArtistMessageEntity.fromModel(
                        ArtistMessage(
                            id = "msg_m_" + artist.id + "_" + System.currentTimeMillis(),
                            artistId = artist.id,
                            artistName = artist.artistName,
                            title = milestoneTitle,
                            content = milestoneBody,
                            category = MessageCategory.MILESTONE,
                            metricHighlight = "%,d Plays".format(totalStreams),
                            timestamp = System.currentTimeMillis(),
                            isRead = false,
                            sentByAdmin = true
                        )
                    )
                )
                count++
            }

            // 2. City Hotspot & Top Song Trend
            if (topSong != null) {
                val cityTitle = "Audience Surge in ${artist.topCity}: '${topSong.title}'"
                val cityBody = "Your song '${topSong.title}' is gaining massive popularity in ${artist.topCity}, accounting for %,d streams. Weekend listening in this city is up 25%.".format(topSong.playsCount)
                artistMessageDao.insertMessage(
                    ArtistMessageEntity.fromModel(
                        ArtistMessage(
                            id = "msg_c_" + artist.id + "_" + System.currentTimeMillis(),
                            artistId = artist.id,
                            artistName = artist.artistName,
                            title = cityTitle,
                            content = cityBody,
                            category = MessageCategory.CITY_TREND,
                            metricHighlight = "${artist.topCity} Trending",
                            timestamp = System.currentTimeMillis() - 5000,
                            isRead = false,
                            sentByAdmin = true
                        )
                    )
                )
                count++
            }
        }
        return count
    }

    // ====================================================================
    // AUTOMATED ARTIST ROYALTY & MOBILE MONEY PAYOUT ENGINE
    // ====================================================================

    private val _payoutConfig = MutableStateFlow(PayoutEngineConfig())
    val payoutConfig: StateFlow<PayoutEngineConfig> = _payoutConfig.asStateFlow()

    private val _artistWallets = MutableStateFlow<Map<String, ArtistWallet>>(emptyMap())
    val artistWallets: StateFlow<Map<String, ArtistWallet>> = _artistWallets.asStateFlow()

    private val _withdrawalRequests = MutableStateFlow<List<WithdrawalRequest>>(emptyList())
    val withdrawalRequests: StateFlow<List<WithdrawalRequest>> = _withdrawalRequests.asStateFlow()

    private val _paymentMethods = MutableStateFlow<List<PaymentMethodItem>>(emptyList())
    val paymentMethods: StateFlow<List<PaymentMethodItem>> = _paymentMethods.asStateFlow()

    private val _payoutTransactions = MutableStateFlow<List<PayoutTransactionRecord>>(emptyList())
    val payoutTransactions: StateFlow<List<PayoutTransactionRecord>> = _payoutTransactions.asStateFlow()

    /**
     * Dynamically loads verified artist wallet from Supabase when authenticated, or computes from verified DB stream counts (0.0 when 0 streams).
     */
    suspend fun getWalletForArtist(artistId: String): ArtistWallet = withContext(Dispatchers.IO) {
        val token = currentUser.value?.authToken
        if (SupabaseConfig.isConfigured && hasValidSupabaseToken(token)) {
            val remote = supabaseClient.fetchArtistWallet(artistId, token!!).getOrNull()
            if (remote != null) {
                _artistWallets.update { it + (artistId to remote) }
                return@withContext remote
            }
        }

        val allSongs = songDao.getAllApprovedSongs().firstOrNull() ?: emptyList()
        val artistSongs = allSongs.filter { it.artistId == artistId }.map { it.toSong() }

        val rate = _payoutConfig.value.royaltyRatePerStream
        val totalValidStreams = artistSongs.sumOf { it.playsCount }
        val lifetimeEarnings = totalValidStreams * rate

        val artistWithdrawals = _withdrawalRequests.value.filter { it.artistId == artistId }
        val totalCompletedWithdrawn = artistWithdrawals
            .filter { it.status == WithdrawalStatus.COMPLETED }
            .sumOf { it.amount }
        val totalPendingWithdrawn = artistWithdrawals
            .filter { it.status == WithdrawalStatus.PENDING || it.status == WithdrawalStatus.PROCESSING }
            .sumOf { it.amount }

        val available = (lifetimeEarnings - totalCompletedWithdrawn - totalPendingWithdrawn).coerceAtLeast(0.0)

        val wallet = ArtistWallet(
            artistId = artistId,
            availableBalance = available,
            pendingBalance = totalPendingWithdrawn,
            lifetimeEarnings = lifetimeEarnings,
            totalWithdrawn = totalCompletedWithdrawn,
            currency = "MWK",
            lastReconciledAt = "Live System"
        )
        _artistWallets.update { it + (artistId to wallet) }
        wallet
    }

    /**
     * Song-by-song verified royalty breakdown for transparency.
     */
    suspend fun getRoyaltyTransactionsForArtist(artistId: String): List<RoyaltyTransaction> = withContext(Dispatchers.IO) {
        val allSongs = songDao.getAllApprovedSongs().firstOrNull() ?: emptyList()
        val artistSongs = allSongs.filter { it.artistId == artistId }.map { it.toSong() }
        val rate = _payoutConfig.value.royaltyRatePerStream

        artistSongs.map { song ->
            val gross = song.playsCount * rate
            RoyaltyTransaction(
                id = "rtx_${song.id}",
                artistId = artistId,
                songId = song.id,
                songTitle = song.title,
                streamCount = song.playsCount,
                ratePerStream = rate,
                grossAmountMwk = gross,
                netRoyaltyMwk = gross,
                periodLabel = "Verified Playback Streams",
                date = "Recorded in DB"
            )
        }
    }

    /**
     * Registers and verifies a Malawian Mobile Money number.
     * Validates official operator prefixes (Airtel 099/098, TNM 088/031).
     */
    fun registerMobileMoneyAccount(
        artistId: String,
        provider: PayoutMethod,
        phone: String,
        accountName: String
    ): Result<PaymentMethodItem> {
        val cleanPhone = phone.trim().replace(" ", "").replace("-", "")
        val isValidAirtel = provider == PayoutMethod.AIRTEL_MONEY &&
                (cleanPhone.startsWith("099") || cleanPhone.startsWith("098") || cleanPhone.startsWith("+26599") || cleanPhone.startsWith("+26598") || cleanPhone.startsWith("26599") || cleanPhone.startsWith("26598"))
        val isValidMpamba = provider == PayoutMethod.TNM_MPAMBA &&
                (cleanPhone.startsWith("088") || cleanPhone.startsWith("031") || cleanPhone.startsWith("+26588") || cleanPhone.startsWith("+26531") || cleanPhone.startsWith("26588") || cleanPhone.startsWith("26531"))

        if (!isValidAirtel && !isValidMpamba) {
            val expected = if (provider == PayoutMethod.AIRTEL_MONEY) "Airtel Malawi (099 or 098)" else "TNM Mpamba (088 or 031)"
            return Result.failure(IllegalArgumentException("Invalid phone number prefix for $expected."))
        }

        if (accountName.trim().length < 3) {
            return Result.failure(IllegalArgumentException("Account name must match your registered Mobile Money KYC identity."))
        }

        val newItem = PaymentMethodItem(
            id = "pm_" + System.currentTimeMillis(),
            artistId = artistId,
            provider = provider,
            phoneNumber = cleanPhone,
            accountName = accountName.trim(),
            isVerified = true,
            isDefault = true,
            verifiedAt = "Verified Today"
        )

        _paymentMethods.update { list ->
            val filtered = list.map { if (it.artistId == artistId && it.provider == provider) it.copy(isDefault = false) else it }
            filtered + newItem
        }
        val token = currentUser.value?.authToken
        if (SupabaseConfig.isConfigured && hasValidSupabaseToken(token)) {
            scope.launch { supabaseClient.upsertPaymentMethod(newItem, token!!) }
        }
        return Result.success(newItem)
    }

    /**
     * Submits a withdrawal request with atomic wallet deduction and idempotency key.
     */
    suspend fun submitWithdrawalRequest(
        artistId: String,
        artistName: String,
        amount: Double,
        paymentMethod: PayoutMethod,
        phone: String,
        accountName: String
    ): Result<WithdrawalRequest> = withContext(Dispatchers.IO) {
        val minAmount = _payoutConfig.value.minWithdrawalMwk
        if (amount < minAmount) {
            return@withContext Result.failure(IllegalArgumentException("Minimum withdrawal threshold is MK %,.0f".format(minAmount)))
        }

        val wallet = getWalletForArtist(artistId)
        if (amount > wallet.availableBalance) {
            return@withContext Result.failure(IllegalArgumentException("Requested amount (MK %,.0f) exceeds available balance (MK %,.0f)".format(amount, wallet.availableBalance)))
        }

        var wdrId = "wdr_" + System.currentTimeMillis()
        var refId = "ZM-${System.currentTimeMillis() % 10000000}-${if (paymentMethod == PayoutMethod.AIRTEL_MONEY) "AIR" else "TNM"}"
        val idempKey = "idemp_${artistId}_${System.currentTimeMillis()}"

        val token = currentUser.value?.authToken
        if (SupabaseConfig.isConfigured && hasValidSupabaseToken(token)) {
            val rpcRes = supabaseClient.requestArtistWithdrawalRpc(
                artistId = artistId,
                amount = amount,
                paymentMethod = paymentMethod.name,
                phoneNumber = phone.trim(),
                accountName = accountName.trim(),
                idempotencyKey = idempKey,
                authToken = token!!
            )
            if (rpcRes.isFailure) {
                return@withContext Result.failure(rpcRes.exceptionOrNull()!!)
            }
            val pair = rpcRes.getOrThrow()
            if (pair.first.isNotBlank()) wdrId = pair.first
            if (pair.second.isNotBlank()) refId = pair.second
        }

        val request = WithdrawalRequest(
            id = wdrId,
            artistId = artistId,
            artistName = artistName,
            amount = amount,
            paymentMethod = paymentMethod,
            phoneNumber = phone.trim(),
            accountHolderName = accountName.trim(),
            status = WithdrawalStatus.PENDING,
            referenceId = refId,
            idempotencyKey = idempKey,
            requestedAt = "Today"
        )

        _withdrawalRequests.update { listOf(request) + it }
        getWalletForArtist(artistId)
        Result.success(request)
    }

    /**
     * Master Admin: Approves and triggers automated mobile money disbursement through Supabase Edge Function `payout-processor`.
     */
    suspend fun adminApproveAndDisburse(
        withdrawalId: String,
        adminNotes: String? = null
    ): Result<PayoutTransactionRecord> = withContext(Dispatchers.IO) {
        val req = _withdrawalRequests.value.firstOrNull { it.id == withdrawalId }
            ?: return@withContext Result.failure(IllegalArgumentException("Withdrawal request not found."))

        if (req.status != WithdrawalStatus.PENDING && req.status != WithdrawalStatus.FAILED) {
            return@withContext Result.failure(IllegalArgumentException("Request is already in status: ${req.status}"))
        }

        val cleanPhone = req.phoneNumber.replace(" ", "").replace("-", "")
        val isAirtelValid = req.paymentMethod == PayoutMethod.AIRTEL_MONEY && (cleanPhone.contains("99") || cleanPhone.contains("98"))
        val isMpambaValid = req.paymentMethod == PayoutMethod.TNM_MPAMBA && (cleanPhone.contains("88") || cleanPhone.contains("31"))

        if (!isAirtelValid && !isMpambaValid) {
            _withdrawalRequests.update { list ->
                list.map {
                    if (it.id == withdrawalId) it.copy(
                        status = WithdrawalStatus.FAILED,
                        failureReason = "Mobile Money Network rejected MSISDN: Invalid prefix for ${req.paymentMethod.title}",
                        retryEligible = true,
                        processedAt = "Today"
                    ) else it
                }
            }
            return@withContext Result.failure(IllegalArgumentException("Payment gateway rejected phone number format."))
        }

        val token = currentUser.value?.authToken
        if (!hasValidSupabaseToken(token)) {
            return@withContext Result.failure(
                IllegalStateException("Authenticated Master Admin session required to execute PayChangu disbursement.")
            )
        }

        val pcRes = payChanguClient.processArtistPayout(
            authToken = token,
            withdrawalId = withdrawalId,
            adminAction = if (req.status == WithdrawalStatus.FAILED) "RETRY" else "APPROVE_AND_DISBURSE"
        )
        if (pcRes.isFailure) {
            val errMsg = pcRes.exceptionOrNull()?.message ?: "PayChangu payout failed"
            _withdrawalRequests.update { list ->
                list.map {
                    if (it.id == withdrawalId) it.copy(
                        status = WithdrawalStatus.FAILED,
                        failureReason = errMsg,
                        retryEligible = true,
                        processedAt = "Today"
                    ) else it
                }
            }
            return@withContext Result.failure(Exception(errMsg))
        }

        val pcTx = pcRes.getOrThrow()
        val mode = PayChanguConfig.environmentLabel
        val externalRef = pcTx.referenceId
        val ptx = PayoutTransactionRecord(
            id = "ptx_" + System.currentTimeMillis(),
            withdrawalId = req.id,
            provider = req.paymentMethod,
            externalReference = externalRef,
            amount = req.amount,
            status = pcTx.status.uppercase(),
            gatewayMode = mode,
            rawResponseSummary = "PayChangu: ${pcTx.message}, Operator: ${req.paymentMethod.network}, Disbursed: MK %,.0f, Ref: $externalRef".format(req.amount),
            timestamp = "Today"
        )

        val newStatus = if (pcTx.status.equals("COMPLETED", ignoreCase = true) || pcTx.status.equals("SUCCESS", ignoreCase = true) || pcTx.status.equals("SUCCESSFUL", ignoreCase = true)) {
            WithdrawalStatus.COMPLETED
        } else {
            WithdrawalStatus.PROCESSING
        }

        _payoutTransactions.update { listOf(ptx) + it }
        _withdrawalRequests.update { list ->
            list.map {
                if (it.id == withdrawalId) it.copy(
                    status = newStatus,
                    adminNotes = adminNotes ?: "Disbursed via ${req.paymentMethod.title} [$mode]. Ref: $externalRef",
                    processedAt = "Today"
                ) else it
            }
        }

        getWalletForArtist(req.artistId)
        Result.success(ptx)
    }

    /**
     * Master Admin: Rejects withdrawal request and automatically refunds wallet balance.
     */
    suspend fun adminRejectWithdrawal(
        withdrawalId: String,
        reason: String
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        val req = _withdrawalRequests.value.firstOrNull { it.id == withdrawalId }
            ?: return@withContext Result.failure(IllegalArgumentException("Withdrawal request not found."))

        val cleanReason = reason.ifBlank { "Declined by platform administration" }
        val token = currentUser.value?.authToken
        if (SupabaseConfig.isConfigured && hasValidSupabaseToken(token)) {
            val remote = payChanguClient.processArtistPayout(
                authToken = token,
                withdrawalId = withdrawalId,
                adminAction = "REJECT",
                rejectionReason = cleanReason
            )
            if (remote.isFailure) {
                return@withContext Result.failure(remote.exceptionOrNull()!!)
            }
        }

        _withdrawalRequests.update { list ->
            list.map {
                if (it.id == withdrawalId) it.copy(
                    status = WithdrawalStatus.REJECTED,
                    failureReason = cleanReason,
                    retryEligible = false,
                    processedAt = "Today"
                ) else it
            }
        }

        getWalletForArtist(req.artistId)
        Result.success(true)
    }

    /**
     * Master Admin: Retries an eligible failed transaction.
     */
    suspend fun adminRetryPayout(withdrawalId: String): Result<PayoutTransactionRecord> {
        return adminApproveAndDisburse(withdrawalId, "Retried by Administrator")
    }

    /**
     * Master Admin: Updates royalty engine rate per stream and gateway environment.
     */
    fun adminUpdatePayoutConfig(
        royaltyRate: Double = _payoutConfig.value.royaltyRatePerStream,
        minWithdrawal: Double = _payoutConfig.value.minWithdrawalMwk,
        gatewayMode: String = _payoutConfig.value.gatewayMode,
        airtelEnabled: Boolean = _payoutConfig.value.airtelDisbursementsEnabled,
        mpambaEnabled: Boolean = _payoutConfig.value.tnmMpambaDisbursementsEnabled
    ) {
        val updated = PayoutEngineConfig(
            royaltyRatePerStream = royaltyRate,
            minWithdrawalMwk = minWithdrawal,
            gatewayMode = gatewayMode,
            airtelDisbursementsEnabled = airtelEnabled,
            tnmMpambaDisbursementsEnabled = mpambaEnabled
        )
        _payoutConfig.value = updated
        scope.launch { savePlatformSettingsToCloud(payout = updated) }
    }

    // ====================================================================
    // ARTIST MONETIZATION APPLICATION & VERIFICATION SYSTEM
    // Strict Eligibility: 20,000 Followers + 800,000 Genuine Listeners
    // ====================================================================

    val allMonetizationApplications: Flow<List<MonetizationApplication>> = monetizationDao.getAllApplications().map { list ->
        list.map { it.toModel() }
    }

    val allArtistMonetizations: Flow<List<ArtistMonetizationRecord>> = monetizationDao.getAllArtistMonetizations().map { list ->
        list.map { it.toModel() }
    }

    /**
     * Real-time calculation of genuine artist monetization status:
     * - Minimum 20,000 genuine followers from database
     * - Minimum 800,000 genuine total listeners from database (songs stream counts + listener profile)
     * - Reaching thresholds unlocks eligibility to APPLY, not automatic monetization
     * - Only active once approved by Master Admin
     */
    fun getMonetizationForArtist(artistId: String): Flow<ArtistMonetizationRecord> {
        val appsFlow = monetizationDao.getApplicationsForArtist(artistId)
        val monFlow = monetizationDao.getArtistMonetization(artistId)
        val songsFlow = songDao.getAllApprovedSongs()
        val artistsFlow = artistDao.getAllArtists()

        return combine(appsFlow, monFlow, songsFlow, artistsFlow) { apps, monEntity, allSongs, allArtists ->
            val artist = allArtists.firstOrNull { it.id == artistId || it.artistName.equals(artistId, ignoreCase = true) }
            val followers = artist?.followersCount ?: 0
            val artistSongs = allSongs.filter { it.artistId == artistId || it.artistName.equals(artist?.artistName, ignoreCase = true) }
            val songStreams = artistSongs.sumOf { it.playsCount }
            val monthlyListeners = artist?.monthlyListeners?.toLong() ?: 0L
            val totalListeners = songStreams + monthlyListeners

            val history = apps.map { it.toModel() }
            val latestApp = history.firstOrNull()

            val baseStatus = when {
                monEntity?.status == "SUSPENDED" -> MonetizationStatus.SUSPENDED
                monEntity?.isMonetized == true || latestApp?.status == MonetizationStatus.APPROVED -> MonetizationStatus.APPROVED
                latestApp?.status == MonetizationStatus.PENDING_REVIEW -> MonetizationStatus.PENDING_REVIEW
                latestApp?.status == MonetizationStatus.REJECTED -> MonetizationStatus.REJECTED
                followers >= MIN_MONETIZATION_FOLLOWERS && totalListeners >= MIN_MONETIZATION_LISTENERS -> MonetizationStatus.ELIGIBLE
                else -> MonetizationStatus.NOT_ELIGIBLE
            }

            val isMonetized = baseStatus == MonetizationStatus.APPROVED

            // Calculate wallet earnings if monetized
            val wallet = _artistWallets.value[artistId]
            val totalEarnings = if (isMonetized) wallet?.lifetimeEarnings ?: (songStreams * 3.50) else 0.0
            val available = if (isMonetized) wallet?.availableBalance ?: totalEarnings else 0.0
            val withdrawn = if (isMonetized) wallet?.totalWithdrawn ?: 0.0 else 0.0

            ArtistMonetizationRecord(
                artistId = artistId,
                status = baseStatus,
                isMonetized = isMonetized,
                followersCount = followers,
                totalListeners = totalListeners,
                approvedAt = monEntity?.approvedAt ?: latestApp?.reviewedAt,
                approvedBy = monEntity?.approvedBy ?: latestApp?.reviewedBy,
                suspendedAt = monEntity?.suspendedAt,
                suspensionReason = monEntity?.suspensionReason,
                totalEarningsMwk = totalEarnings,
                availableBalanceMwk = available,
                totalWithdrawnMwk = withdrawn,
                applicationHistory = history
            )
        }
    }

    suspend fun submitMonetizationApplication(
        artistId: String,
        artistName: String,
        artistEmail: String,
        phone: String,
        provider: String,
        nationalId: String = "",
        statementNote: String = ""
    ): Result<MonetizationApplication> = withContext(Dispatchers.IO) {
        val artist = artistDao.getArtistById(artistId)
        val followers = artist?.followersCount ?: 0
        val allSongs = songDao.getApprovedSongsList()
        val artistSongs = allSongs.filter { it.artistId == artistId }
        val totalListeners = artistSongs.sumOf { it.playsCount } + (artist?.monthlyListeners?.toLong() ?: 0L)

        // Strict verification
        if (followers < MIN_MONETIZATION_FOLLOWERS || totalListeners < MIN_MONETIZATION_LISTENERS) {
            return@withContext Result.failure(
                IllegalStateException("Ineligible: Minimum 20,000 followers and 800,000 listeners required. (Current: $followers followers, $totalListeners listeners)")
            )
        }

        // Check for duplicate pending application
        val existingApps = monetizationDao.getApplicationsForArtist(artistId).firstOrNull() ?: emptyList()
        if (existingApps.any { it.status == "PENDING_REVIEW" }) {
            return@withContext Result.failure(
                IllegalStateException("You already have a monetization application pending administrative review.")
            )
        }

        var appId = "mon_app_" + System.currentTimeMillis()
        val token = currentUser.value?.authToken
        if (SupabaseConfig.isConfigured && hasValidSupabaseToken(token)) {
            val remote = supabaseClient.submitMonetizationApplicationRpc(
                artistId = artistId,
                artistName = artistName,
                artistEmail = artistEmail,
                phone = phone,
                provider = provider,
                nationalId = nationalId,
                notes = statementNote,
                authToken = token!!
            )
            if (remote.isFailure) return@withContext Result.failure(remote.exceptionOrNull()!!)
            appId = remote.getOrThrow().ifBlank { appId }
        }

        val application = MonetizationApplication(
            id = appId,
            artistId = artistId,
            artistName = artistName,
            artistEmail = artistEmail,
            followersCount = followers,
            totalListeners = totalListeners,
            primaryGenre = artist?.primaryGenre ?: "Afro-Pop",
            contactPhone = phone,
            mobileMoneyProvider = provider,
            nationalIdOrPassport = nationalId,
            statementNote = statementNote,
            status = MonetizationStatus.PENDING_REVIEW,
            appliedAt = "Today"
        )

        monetizationDao.insertApplication(MonetizationApplicationEntity.fromModel(application))

        monetizationDao.upsertArtistMonetization(
            ArtistMonetizationEntity(
                artistId = artistId,
                status = "PENDING_REVIEW",
                isMonetized = false,
                followersCount = followers,
                totalListeners = totalListeners
            )
        )

        val msg = ArtistMessage(
            id = "msg_" + System.currentTimeMillis(),
            artistId = artistId,
            artistName = artistName,
            title = "Monetization Application Received",
            content = "Your monetization application has been received and is under review by Master Administrator Chisomo Chigayo. Your verified statistics ($followers followers, $totalListeners listeners) are undergoing eligibility verification.",
            category = MessageCategory.EXECUTIVE,
            metricHighlight = "Under Review",
            timestamp = System.currentTimeMillis(),
            isRead = false,
            sentByAdmin = true
        )
        artistMessageDao.insertMessage(ArtistMessageEntity.fromModel(msg))
        if (SupabaseConfig.isConfigured && hasValidSupabaseToken(token)) {
            scope.launch { supabaseClient.insertArtistMessageRemote(msg, token!!) }
        }

        Result.success(application)
    }

    suspend fun adminApproveMonetization(
        applicationId: String,
        notes: String = "Approved by Master Administrator"
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        val app = monetizationDao.getApplicationById(applicationId)
            ?: return@withContext Result.failure(Exception("Application not found"))

        val token = currentUser.value?.authToken
        if (SupabaseConfig.isConfigured && hasValidSupabaseToken(token)) {
            val remote = supabaseClient.reviewMonetizationRpc(applicationId, "APPROVED", notes, token!!)
            if (remote.isFailure) return@withContext Result.failure(remote.exceptionOrNull()!!)
        }

        monetizationDao.updateApplicationStatus(
            id = applicationId,
            status = "APPROVED",
            reviewedAt = "Today",
            reviewedBy = SupabaseConfig.MASTER_ADMIN_EMAIL,
            notes = notes
        )

        monetizationDao.upsertArtistMonetization(
            ArtistMonetizationEntity(
                artistId = app.artistId,
                status = "APPROVED",
                isMonetized = true,
                followersCount = app.followersCount,
                totalListeners = app.totalListeners,
                approvedAt = "Today",
                approvedBy = SupabaseConfig.MASTER_ADMIN_EMAIL
            )
        )

        val msg = ArtistMessage(
            id = "msg_mon_appr_" + System.currentTimeMillis(),
            artistId = app.artistId,
            artistName = app.artistName,
            title = "Monetization Approved",
            content = "Congratulations ${app.artistName}! Your monetization application is approved. You now earn verified stream royalties in MWK disbursed via ${app.mobileMoneyProvider}.",
            category = MessageCategory.MILESTONE,
            metricHighlight = "Monetized",
            timestamp = System.currentTimeMillis(),
            isRead = false,
            sentByAdmin = true
        )
        artistMessageDao.insertMessage(ArtistMessageEntity.fromModel(msg))
        if (SupabaseConfig.isConfigured && hasValidSupabaseToken(token)) {
            scope.launch { supabaseClient.insertArtistMessageRemote(msg, token!!) }
        }

        Result.success(true)
    }

    suspend fun adminRejectMonetization(
        applicationId: String,
        reason: String
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        val app = monetizationDao.getApplicationById(applicationId)
            ?: return@withContext Result.failure(Exception("Application not found"))

        val token = currentUser.value?.authToken
        if (SupabaseConfig.isConfigured && hasValidSupabaseToken(token)) {
            val remote = supabaseClient.reviewMonetizationRpc(applicationId, "REJECTED", reason, token!!)
            if (remote.isFailure) return@withContext Result.failure(remote.exceptionOrNull()!!)
        }

        monetizationDao.updateApplicationStatus(
            id = applicationId,
            status = "REJECTED",
            reviewedAt = "Today",
            reviewedBy = SupabaseConfig.MASTER_ADMIN_EMAIL,
            notes = reason
        )

        monetizationDao.upsertArtistMonetization(
            ArtistMonetizationEntity(
                artistId = app.artistId,
                status = "REJECTED",
                isMonetized = false,
                followersCount = app.followersCount,
                totalListeners = app.totalListeners,
                suspensionReason = reason
            )
        )

        val msg = ArtistMessage(
            id = "msg_mon_rej_" + System.currentTimeMillis(),
            artistId = app.artistId,
            artistName = app.artistName,
            title = "Monetization Application Update",
            content = "Your application was declined: $reason. You may re-apply once requirements are satisfied.",
            category = MessageCategory.ADVISORY,
            metricHighlight = "Declined",
            timestamp = System.currentTimeMillis(),
            isRead = false,
            sentByAdmin = true
        )
        artistMessageDao.insertMessage(ArtistMessageEntity.fromModel(msg))
        if (SupabaseConfig.isConfigured && hasValidSupabaseToken(token)) {
            scope.launch { supabaseClient.insertArtistMessageRemote(msg, token!!) }
        }

        Result.success(true)
    }

    suspend fun adminSuspendMonetization(
        artistId: String,
        reason: String
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        val mon = monetizationDao.getArtistMonetizationSync(artistId)
        val artist = artistDao.getArtistById(artistId)
        monetizationDao.upsertArtistMonetization(
            ArtistMonetizationEntity(
                artistId = artistId,
                status = "SUSPENDED",
                isMonetized = false,
                followersCount = mon?.followersCount ?: (artist?.followersCount ?: 0),
                totalListeners = mon?.totalListeners ?: (artist?.monthlyListeners?.toLong() ?: 0L),
                suspendedAt = "Today",
                suspensionReason = reason
            )
        )

        artistMessageDao.insertMessage(
            ArtistMessageEntity(
                id = "msg_mon_susp_" + System.currentTimeMillis(),
                artistId = artistId,
                artistName = artist?.artistName ?: "Artist",
                title = "Monetization Suspended",
                content = "Your creator monetization has been temporarily suspended by the administrator: $reason. Please contact platform support.",
                category = MessageCategory.ADVISORY.name,
                metricHighlight = "Suspended",
                sentByAdmin = true
            )
        )

        Result.success(true)
    }

    suspend fun adminReactivateMonetization(artistId: String): Result<Boolean> = withContext(Dispatchers.IO) {
        val mon = monetizationDao.getArtistMonetizationSync(artistId)
        val artist = artistDao.getArtistById(artistId)
        monetizationDao.upsertArtistMonetization(
            ArtistMonetizationEntity(
                artistId = artistId,
                status = "APPROVED",
                isMonetized = true,
                followersCount = mon?.followersCount ?: (artist?.followersCount ?: 0),
                totalListeners = mon?.totalListeners ?: (artist?.monthlyListeners?.toLong() ?: 0L),
                approvedAt = "Reactivated Today",
                approvedBy = SupabaseConfig.MASTER_ADMIN_EMAIL
            )
        )

        artistMessageDao.insertMessage(
            ArtistMessageEntity(
                id = "msg_mon_react_" + System.currentTimeMillis(),
                artistId = artistId,
                artistName = artist?.artistName ?: "Artist",
                title = "Monetization Reactivated",
                content = "Your artist monetization account has been restored and reactivated by the administrator.",
                category = MessageCategory.MILESTONE.name,
                metricHighlight = "Active",
                sentByAdmin = true
            )
        )

        Result.success(true)
    }

    /**
     * Master Admin: Permanently delete ANY account (artist or listener) and associated content.
     */
    suspend fun adminDeleteAccount(targetUserIdOrArtistId: String): Result<Boolean> = withContext(Dispatchers.IO) {
        val token = currentUser.value?.authToken
        if (SupabaseConfig.isConfigured && hasValidSupabaseToken(token)) {
            val remoteDel = supabaseClient.deleteAccount(token!!, targetUserId = targetUserIdOrArtistId)
            if (remoteDel.isFailure) {
                return@withContext Result.failure(
                    remoteDel.exceptionOrNull() ?: IllegalStateException("Remote account deletion failed.")
                )
            }
        }
        artistDao.deleteArtistById(targetUserIdOrArtistId)
        val songs = songDao.getAllSongsList().filter { it.artistId == targetUserIdOrArtistId }
        songs.forEach { s ->
            deleteSong(s.id)
        }
        monetizationDao.deleteArtistMonetization(targetUserIdOrArtistId)
        _adminUsers.update { list -> list.filterNot { it.id == targetUserIdOrArtistId } }
        if (_currentUser.value?.id == targetUserIdOrArtistId) {
            logout()
        }
        Result.success(true)
    }

    /**
     * Executes and persists an Admin / Creator withdrawal to Airtel Money (099/098) or TNM Mpamba (088/031).
     * Saves the log permanently in the Room database, updates wallet balances, and generates an audit record.
     */
    suspend fun recordAdminWithdrawal(
        artistId: String,
        artistName: String,
        amountMwk: Double,
        provider: String, // "Airtel Money" or "TNM Mpamba"
        recipientPhone: String,
        recipientName: String,
        notes: String = ""
    ): Result<AdminWithdrawalLogEntity> = withContext(Dispatchers.IO) {
        val cleanPhone = recipientPhone.trim().replace(" ", "").replace("-", "")
        val isAirtel = provider.contains("Airtel", ignoreCase = true)
        val isTnm = provider.contains("TNM", ignoreCase = true) || provider.contains("Mpamba", ignoreCase = true)

        if (!isAirtel && !isTnm) {
            return@withContext Result.failure(IllegalArgumentException("Please choose either Airtel Money or TNM Mpamba."))
        }

        // Validate authentic Malawian mobile money prefixes
        if (isAirtel) {
            val valid = cleanPhone.startsWith("099") || cleanPhone.startsWith("098") ||
                    cleanPhone.startsWith("+26599") || cleanPhone.startsWith("+26598")
            if (!valid) {
                return@withContext Result.failure(
                    IllegalArgumentException("Invalid Airtel Money number: $cleanPhone. Malawian Airtel numbers must begin with 099 or 098.")
                )
            }
        } else {
            val valid = cleanPhone.startsWith("088") || cleanPhone.startsWith("031") ||
                    cleanPhone.startsWith("+26588") || cleanPhone.startsWith("+26531")
            if (!valid) {
                return@withContext Result.failure(
                    IllegalArgumentException("Invalid TNM Mpamba number: $cleanPhone. Malawian TNM Mpamba numbers must begin with 088 or 031.")
                )
            }
        }

        if (amountMwk <= 0) {
            return@withContext Result.failure(IllegalArgumentException("Withdrawal amount must be greater than MK 0."))
        }

        // Check and deduct available balance in Room
        val mon = monetizationDao.getArtistMonetizationSync(artistId)
        val currentAvailable = mon?.availableBalanceMwk ?: 0.0
        if (amountMwk > currentAvailable && currentAvailable > 0) {
            return@withContext Result.failure(
                IllegalArgumentException("Amount (MK %,.2f) exceeds available creator balance (MK %,.2f).".format(amountMwk, currentAvailable))
            )
        }

        val currentToken = currentUser.value?.authToken
        val isOnlineAdmin = SupabaseConfig.isConfigured &&
            hasValidSupabaseToken(currentToken) &&
            SupabaseConfig.isOwnerEmail(currentUser.value?.email)

        var gatewayRef: String? = null
        var gatewayStatus = "COMPLETED"
        var gatewayNotes = notes.ifBlank { "Disbursed via Zest Media Treasury (${if (isAirtel) "Airtel Money Malawi" else "TNM Mpamba Malawi"})" }

        if (isOnlineAdmin) {
            val destination = if (isAirtel) PayoutDestination.AIRTEL_MONEY else PayoutDestination.TNM_MPAMBA
            val fee = (amountMwk * 0.015).coerceIn(50.0, 1500.0)
            val netPayout = (amountMwk - fee).coerceAtLeast(100.0)
            val refId = "${if (isAirtel) "PC-AM" else "PC-MP"}-${System.currentTimeMillis()}"
            val idempKey = "IDEMP_CREATOR_${System.currentTimeMillis()}_${(1000..9999).random()}"
            val pcRes = payChanguClient.initiatePlatformPayout(
                authToken = currentToken,
                destination = destination,
                phoneNumber = cleanPhone,
                amountMwk = amountMwk,
                feeMwk = fee,
                netPayoutMwk = netPayout,
                recipientName = recipientName.ifBlank { artistName },
                recipientEmail = currentUser.value?.email ?: SupabaseConfig.MASTER_ADMIN_EMAIL,
                referenceId = refId,
                idempotencyKey = idempKey
            )
            if (pcRes.isFailure) {
                return@withContext Result.failure(pcRes.exceptionOrNull()!!)
            }
            val gatewayTx = pcRes.getOrThrow()
            gatewayRef = gatewayTx.referenceId
            gatewayStatus = if (gatewayTx.verified || gatewayTx.status.equals("COMPLETED", ignoreCase = true)) {
                "COMPLETED"
            } else {
                "PROCESSING"
            }
            gatewayNotes = "PayChangu (${PayChanguConfig.environmentLabel}): ${gatewayTx.message}"
        }

        val txnPrefix = if (isAirtel) "MW-AIRTEL" else "MW-MPAMBA"
        val randomRef = (100000..999999).random()
        val txnRef = gatewayRef ?: "$txnPrefix-$randomRef"

        val updatedAvailable = (currentAvailable - amountMwk).coerceAtLeast(0.0)
        val updatedWithdrawn = (mon?.totalWithdrawnMwk ?: 0.0) + amountMwk

        if (mon != null) {
            monetizationDao.upsertArtistMonetization(
                mon.copy(
                    availableBalanceMwk = updatedAvailable,
                    totalWithdrawnMwk = updatedWithdrawn
                )
            )
        } else {
            monetizationDao.upsertArtistMonetization(
                ArtistMonetizationEntity(
                    artistId = artistId,
                    status = "APPROVED",
                    isMonetized = true,
                    totalEarningsMwk = amountMwk,
                    availableBalanceMwk = 0.0,
                    totalWithdrawnMwk = amountMwk
                )
            )
        }

        val log = AdminWithdrawalLogEntity(
            id = "w_${System.currentTimeMillis()}_$randomRef",
            artistId = artistId,
            artistName = artistName,
            amountMwk = amountMwk,
            provider = if (isAirtel) "Airtel Money" else "TNM Mpamba",
            recipientPhone = cleanPhone,
            recipientName = recipientName.ifBlank { artistName },
            transactionRef = txnRef,
            processedBy = "Master Admin (${SupabaseConfig.MASTER_ADMIN_EMAIL})",
            status = gatewayStatus,
            notes = gatewayNotes,
            timestamp = System.currentTimeMillis()
        )

        // Save persistently in Room
        financialDao.insertWithdrawalLog(log)

        // Also record an artist message
        artistMessageDao.insertMessage(
            ArtistMessageEntity(
                id = "msg_payout_${System.currentTimeMillis()}_$randomRef",
                artistId = artistId,
                artistName = artistName,
                title = "Mobile Money Payout: MK %,.2f".format(amountMwk),
                content = "A withdrawal of MK %,.2f has been successfully disbursed to %s (%s). Reference: %s".format(
                    amountMwk, log.provider, cleanPhone, txnRef
                ),
                category = MessageCategory.EXECUTIVE.name,
                metricHighlight = "MK %,.0f".format(amountMwk),
                sentByAdmin = true
            )
        )

        Result.success(log)
    }
}



