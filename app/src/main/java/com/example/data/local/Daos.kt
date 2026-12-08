package com.example.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface SongDao {
    @Query("SELECT * FROM cached_songs WHERE approved = 1 AND publicationStatus = 'PUBLISHED' ORDER BY playsCount DESC")
    fun getAllApprovedSongs(): Flow<List<SongEntity>>

    @Query("SELECT * FROM cached_songs WHERE approved = 1 AND publicationStatus = 'PUBLISHED' ORDER BY playsCount DESC")
    suspend fun getApprovedSongsList(): List<SongEntity>

    @Query("SELECT * FROM cached_songs ORDER BY uploadDate DESC")
    fun getAllSongsForAdmin(): Flow<List<SongEntity>>

    @Query("SELECT * FROM cached_songs ORDER BY uploadDate DESC")
    suspend fun getAllSongsList(): List<SongEntity>

    @Query("SELECT * FROM cached_songs WHERE approvalStatus = 'PENDING' ORDER BY uploadDate DESC")
    fun getPendingApprovalSongs(): Flow<List<SongEntity>>

    @Query("SELECT * FROM cached_songs WHERE artistId = :artistId ORDER BY uploadDate DESC")
    fun getSongsForArtist(artistId: String): Flow<List<SongEntity>>

    @Query("SELECT * FROM cached_songs WHERE artistId = :artistId AND contentHash = :contentHash AND contentHash != '' LIMIT 1")
    suspend fun findSongByContentHash(artistId: String, contentHash: String): SongEntity?

    @Query("SELECT * FROM cached_songs WHERE id = :songId LIMIT 1")
    suspend fun getSongById(songId: String): SongEntity?

    @Query("SELECT * FROM cached_songs WHERE isLiked = 1 ORDER BY cachedAt DESC")
    fun getAllLikedSongs(): Flow<List<SongEntity>>

    @Query("""
        SELECT s.* FROM cached_songs s
        INNER JOIN liked_songs l ON s.id = l.songId
        WHERE l.userId = :userId
        ORDER BY l.addedAt DESC
    """)
    fun getLikedSongsForUser(userId: String): Flow<List<SongEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSong(song: SongEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSongs(songs: List<SongEntity>)

    @Query("UPDATE cached_songs SET isLiked = :isLiked WHERE id = :songId")
    suspend fun updateLikeStatus(songId: String, isLiked: Boolean)

    @Query("UPDATE cached_songs SET playsCount = playsCount + 1 WHERE id = :songId")
    suspend fun incrementPlayCount(songId: String)

    @Query("UPDATE cached_songs SET isOfflineDownloaded = :isDownloaded, localFilePath = :filePath WHERE id = :songId")
    suspend fun updateDownloadStatus(songId: String, isDownloaded: Boolean, filePath: String?)

    @Query("""
        UPDATE cached_songs
        SET audioBucket = :audioBucket,
            audioObjectPath = :audioObjectPath,
            audioUrl = :audioUrl,
            approvalStatus = :approvalStatus,
            publicationStatus = :publicationStatus,
            approved = :approved
        WHERE id = :songId
    """)
    suspend fun updateApprovalAndStorage(
        songId: String,
        audioBucket: String,
        audioObjectPath: String,
        audioUrl: String,
        approvalStatus: String,
        publicationStatus: String,
        approved: Boolean
    )

    @Query("SELECT * FROM cached_songs WHERE (approved = 1 AND publicationStatus = 'PUBLISHED') AND (title LIKE '%' || :query || '%' OR artistName LIKE '%' || :query || '%' OR genre LIKE '%' || :query || '%')")
    fun searchSongs(query: String): Flow<List<SongEntity>>

    @Query("SELECT COUNT(*) FROM cached_songs WHERE approved = 1 AND publicationStatus = 'PUBLISHED'")
    fun getCachedApprovedSongsCount(): Flow<Int>

    @Query("SELECT MAX(cachedAt) FROM cached_songs")
    fun getLastCachedTimestamp(): Flow<Long?>

    @Query("DELETE FROM cached_songs WHERE id = :songId")
    suspend fun deleteSongById(songId: String)
}

@Dao
interface LikedSongDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addLike(like: LikedSongEntity)

    @Query("DELETE FROM liked_songs WHERE songId = :songId AND userId = :userId")
    suspend fun removeLike(songId: String, userId: String)

    @Query("SELECT EXISTS(SELECT 1 FROM liked_songs WHERE songId = :songId AND userId = :userId)")
    suspend fun isSongLiked(songId: String, userId: String): Boolean

    @Query("SELECT songId FROM liked_songs WHERE userId = :userId")
    fun getLikedSongIds(userId: String): Flow<List<String>>

    @Query("SELECT songId FROM liked_songs WHERE userId = :userId")
    suspend fun getLikedSongIdsList(userId: String): List<String>

    @Query("DELETE FROM liked_songs WHERE userId = :userId")
    suspend fun clearUserLikes(userId: String)
}

@Dao
interface OfflineDownloadDao {
    @Query("SELECT * FROM offline_downloads ORDER BY downloadedAt DESC")
    fun getAllDownloads(): Flow<List<OfflineDownloadEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDownload(download: OfflineDownloadEntity)

    @Query("DELETE FROM offline_downloads WHERE songId = :songId")
    suspend fun deleteDownload(songId: String)

    @Query("SELECT * FROM offline_downloads WHERE songId = :songId LIMIT 1")
    suspend fun getDownload(songId: String): OfflineDownloadEntity?
}

@Dao
interface ArtistDao {
    @Query("SELECT * FROM cached_artists ORDER BY followersCount DESC")
    fun getAllArtists(): Flow<List<ArtistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertArtists(artists: List<ArtistEntity>)

    @Query("UPDATE cached_artists SET verified = :verified WHERE id = :artistId OR artistName = :artistId")
    suspend fun updateArtistVerified(artistId: String, verified: Boolean)

    @Query("SELECT * FROM cached_artists WHERE id = :artistId LIMIT 1")
    suspend fun getArtistById(artistId: String): ArtistEntity?

    @Query("UPDATE cached_artists SET followersCount = CASE WHEN (followersCount + :delta) < 0 THEN 0 ELSE (followersCount + :delta) END WHERE id = :artistId")
    suspend fun updateFollowersCount(artistId: String, delta: Int)

    @Query("DELETE FROM cached_artists WHERE id = :artistId")
    suspend fun deleteArtistById(artistId: String)
}

@Dao
interface VerificationDao {
    @Query("SELECT * FROM verification_requests ORDER BY submittedAt DESC")
    fun getAllRequests(): Flow<List<VerificationRequestEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRequest(request: VerificationRequestEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRequests(requests: List<VerificationRequestEntity>)

    @Query("UPDATE verification_requests SET status = :status WHERE id = :requestId")
    suspend fun updateRequestStatus(requestId: String, status: String)

    @Query("UPDATE verification_requests SET status = :status, rejectionReason = :rejectionReason, reviewedByAdminId = :reviewedByAdminId, reviewedAt = :reviewedAt WHERE id = :requestId")
    suspend fun updateRequestDecision(
        requestId: String,
        status: String,
        rejectionReason: String?,
        reviewedByAdminId: String?,
        reviewedAt: String?
    )

    @Query("SELECT * FROM verification_requests WHERE userId = :userId LIMIT 1")
    suspend fun getRequestByUserId(userId: String): VerificationRequestEntity?

    @Query("SELECT * FROM verification_requests WHERE id = :requestId LIMIT 1")
    suspend fun getRequestById(requestId: String): VerificationRequestEntity?
}

@Dao
interface ArtistMessageDao {
    @Query("SELECT * FROM artist_messages WHERE artistId = :artistId ORDER BY timestamp DESC")
    fun getMessagesForArtist(artistId: String): Flow<List<ArtistMessageEntity>>

    @Query("SELECT * FROM artist_messages ORDER BY timestamp DESC")
    fun getAllMessages(): Flow<List<ArtistMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ArtistMessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessages(messages: List<ArtistMessageEntity>)

    @Query("UPDATE artist_messages SET isRead = 1 WHERE id = :messageId")
    suspend fun markMessageRead(messageId: String)

    @Query("DELETE FROM artist_messages WHERE id = :messageId")
    suspend fun deleteMessage(messageId: String)

    @Query("SELECT COUNT(*) FROM artist_messages WHERE artistId = :artistId AND isRead = 0")
    fun getUnreadCount(artistId: String): Flow<Int>
}

@Dao
interface MonetizationDao {
    @Query("SELECT * FROM monetization_applications ORDER BY appliedAt DESC")
    fun getAllApplications(): Flow<List<MonetizationApplicationEntity>>

    @Query("SELECT * FROM monetization_applications WHERE artistId = :artistId ORDER BY appliedAt DESC")
    fun getApplicationsForArtist(artistId: String): Flow<List<MonetizationApplicationEntity>>

    @Query("SELECT * FROM monetization_applications WHERE id = :id LIMIT 1")
    suspend fun getApplicationById(id: String): MonetizationApplicationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertApplication(app: MonetizationApplicationEntity)

    @Query("UPDATE monetization_applications SET status = :status, reviewedAt = :reviewedAt, reviewedBy = :reviewedBy, adminNotes = :notes WHERE id = :id")
    suspend fun updateApplicationStatus(id: String, status: String, reviewedAt: String, reviewedBy: String, notes: String?)

    @Query("DELETE FROM monetization_applications WHERE id = :id")
    suspend fun deleteApplication(id: String)

    @Query("SELECT * FROM artist_monetization WHERE artistId = :artistId LIMIT 1")
    fun getArtistMonetization(artistId: String): Flow<ArtistMonetizationEntity?>

    @Query("SELECT * FROM artist_monetization WHERE artistId = :artistId LIMIT 1")
    suspend fun getArtistMonetizationSync(artistId: String): ArtistMonetizationEntity?

    @Query("SELECT * FROM artist_monetization")
    fun getAllArtistMonetizations(): Flow<List<ArtistMonetizationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertArtistMonetization(record: ArtistMonetizationEntity)

    @Query("DELETE FROM artist_monetization WHERE artistId = :artistId")
    suspend fun deleteArtistMonetization(artistId: String)
}

@Dao
interface FinancialDao {
    @Query("SELECT * FROM creator_financial_records WHERE artistId = :artistId ORDER BY timestamp ASC")
    fun getFinancialRecordsForArtist(artistId: String): Flow<List<CreatorFinancialRecordEntity>>

    @Query("SELECT * FROM creator_financial_records ORDER BY timestamp ASC")
    fun getAllFinancialRecords(): Flow<List<CreatorFinancialRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFinancialRecord(record: CreatorFinancialRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFinancialRecords(records: List<CreatorFinancialRecordEntity>)

    @Query("SELECT * FROM admin_withdrawal_logs ORDER BY timestamp DESC")
    fun getAllWithdrawalLogs(): Flow<List<AdminWithdrawalLogEntity>>

    @Query("SELECT * FROM admin_withdrawal_logs WHERE artistId = :artistId ORDER BY timestamp DESC")
    fun getWithdrawalLogsForArtist(artistId: String): Flow<List<AdminWithdrawalLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWithdrawalLog(log: AdminWithdrawalLogEntity)

    @Query("SELECT SUM(amountMwk) FROM admin_withdrawal_logs WHERE artistId = :artistId AND status = 'COMPLETED'")
    fun getTotalWithdrawnForArtist(artistId: String): Flow<Double?>

    @Query("SELECT SUM(amountMwk) FROM admin_withdrawal_logs WHERE status = 'COMPLETED'")
    fun getTotalPlatformWithdrawn(): Flow<Double?>
}

@Dao
interface ArtistFollowDao {
    @Query("SELECT EXISTS(SELECT 1 FROM artist_follows WHERE artistId = :artistId AND userId = :userId)")
    suspend fun isFollowing(artistId: String, userId: String): Boolean

    @Query("SELECT COUNT(*) FROM artist_follows WHERE artistId = :artistId")
    fun getFollowersCount(artistId: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM artist_follows WHERE artistId = :artistId")
    suspend fun getFollowersCountSync(artistId: String): Int

    @Query("SELECT artistId FROM artist_follows WHERE userId = :userId")
    fun getFollowedArtistIds(userId: String): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFollow(follow: ArtistFollowEntity)

    @Query("DELETE FROM artist_follows WHERE artistId = :artistId AND userId = :userId")
    suspend fun deleteFollow(artistId: String, userId: String)

    @Query("DELETE FROM artist_follows WHERE userId = :userId")
    suspend fun clearUserFollows(userId: String)
}

@Dao
interface AdvertisingDao {
    @Query("SELECT * FROM ad_campaigns WHERE status = 'ACTIVE' ORDER BY createdAt DESC")
    fun getActiveCampaigns(): Flow<List<AdCampaignEntity>>

    @Query("SELECT * FROM ad_campaigns WHERE placement = :placement AND status = 'ACTIVE'")
    fun getCampaignsByPlacement(placement: String): Flow<List<AdCampaignEntity>>

    @Query("SELECT * FROM ad_campaigns ORDER BY createdAt DESC")
    fun getAllCampaigns(): Flow<List<AdCampaignEntity>>

    @Query("SELECT * FROM ad_campaigns WHERE id = :id LIMIT 1")
    suspend fun getCampaignById(id: String): AdCampaignEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCampaign(campaign: AdCampaignEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCampaigns(campaigns: List<AdCampaignEntity>)

    @Query("UPDATE ad_campaigns SET totalImpressions = totalImpressions + 1, totalSpentMwk = totalSpentMwk + (cpmMwk / 1000.0) WHERE id = :campaignId")
    suspend fun incrementImpression(campaignId: String)

    @Query("UPDATE ad_campaigns SET validClicks = validClicks + 1, totalSpentMwk = totalSpentMwk + cpcMwk WHERE id = :campaignId")
    suspend fun incrementClick(campaignId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAdEvent(event: AdEventLogEntity)

    @Query("SELECT * FROM ad_event_logs ORDER BY timestamp DESC LIMIT 100")
    fun getRecentAdEvents(): Flow<List<AdEventLogEntity>>

    @Query("SELECT SUM(revenueMwk) FROM ad_event_logs")
    fun getTotalAdRevenue(): Flow<Double?>
}

@Dao
interface PlatformWalletDao {
    @Query("SELECT * FROM platform_wallet WHERE id = 'platform_main' LIMIT 1")
    fun getPlatformWallet(): Flow<PlatformWalletEntity?>

    @Query("SELECT * FROM platform_wallet WHERE id = 'platform_main' LIMIT 1")
    suspend fun getPlatformWalletSync(): PlatformWalletEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlatformWallet(wallet: PlatformWalletEntity)

    @Query("UPDATE platform_wallet SET totalRevenueMwk = totalRevenueMwk + :amount, availableBalanceMwk = availableBalanceMwk + :amount, totalImpressions = totalImpressions + :impressions, totalClicks = totalClicks + :clicks, lastUpdated = :timestamp WHERE id = 'platform_main'")
    suspend fun recordRevenue(amount: Double, impressions: Long, clicks: Long, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE platform_wallet SET availableBalanceMwk = availableBalanceMwk - :amount, totalWithdrawnMwk = totalWithdrawnMwk + :amount, lastUpdated = :timestamp WHERE id = 'platform_main'")
    suspend fun recordPlatformWithdrawal(amount: Double, timestamp: Long = System.currentTimeMillis())
}

@Dao
interface WithdrawalDao {
    @Query("SELECT * FROM withdrawal_transactions ORDER BY createdAt DESC")
    fun getAllTransactions(): Flow<List<WithdrawalTransactionEntity>>

    @Query("SELECT * FROM withdrawal_transactions WHERE ownerId = :ownerId AND walletType = :walletType ORDER BY createdAt DESC")
    fun getTransactionsForOwner(ownerId: String, walletType: String): Flow<List<WithdrawalTransactionEntity>>

    @Query("SELECT * FROM withdrawal_transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: String): WithdrawalTransactionEntity?

    @Query("SELECT * FROM withdrawal_transactions WHERE idempotencyKey = :key LIMIT 1")
    suspend fun getTransactionByIdempotencyKey(key: String): WithdrawalTransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(tx: WithdrawalTransactionEntity)

    @Query("UPDATE withdrawal_transactions SET status = :status, completedAt = :completedAt, notes = :notes WHERE id = :id")
    suspend fun updateTransactionStatus(id: String, status: String, completedAt: Long?, notes: String)
}

@Dao
interface SongCommentDao {
    @Query("SELECT * FROM song_comments WHERE songId = :songId ORDER BY createdAt DESC")
    fun getCommentsForSong(songId: String): Flow<List<SongCommentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertComment(comment: SongCommentEntity)

    @Query("DELETE FROM song_comments WHERE id = :commentId")
    suspend fun deleteComment(commentId: String)
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM user_playlists WHERE userId = :userId ORDER BY createdAt DESC")
    fun getPlaylistsForUser(userId: String): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM user_playlists ORDER BY createdAt DESC")
    fun getAllPlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM user_playlists WHERE id = :playlistId LIMIT 1")
    suspend fun getPlaylistById(playlistId: String): PlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylists(playlists: List<PlaylistEntity>)

    @Query("DELETE FROM user_playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addSongToPlaylist(link: PlaylistSongEntity)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun removeSongFromPlaylist(playlistId: String, songId: String)

    @Query("SELECT EXISTS(SELECT 1 FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId)")
    suspend fun isSongInPlaylist(playlistId: String, songId: String): Boolean

    @Query("UPDATE user_playlists SET songCount = (SELECT COUNT(*) FROM playlist_songs WHERE playlistId = :playlistId) WHERE id = :playlistId")
    suspend fun updateSongCount(playlistId: String)

    @Query("""
        SELECT s.* FROM cached_songs s
        INNER JOIN playlist_songs ps ON s.id = ps.songId
        WHERE ps.playlistId = :playlistId
        ORDER BY ps.addedAt DESC
    """)
    fun getSongsInPlaylist(playlistId: String): Flow<List<SongEntity>>
}

@Dao
interface ListeningHistoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun recordPlay(entry: UserListeningHistoryEntity)

    @Query("SELECT * FROM user_listening_history WHERE id = :id LIMIT 1")
    suspend fun getHistoryById(id: String): UserListeningHistoryEntity?

    @Query("""
        SELECT * FROM user_listening_history
        WHERE userId = :userId
        ORDER BY playedAt DESC
        LIMIT 30
    """)
    fun getHistoryEntries(userId: String): Flow<List<UserListeningHistoryEntity>>

    @Query("SELECT * FROM user_listening_history WHERE pendingRemoteSyncCount > 0 ORDER BY playedAt ASC")
    suspend fun getPendingSyncEntries(): List<UserListeningHistoryEntity>

    @Query("UPDATE user_listening_history SET pendingRemoteSyncCount = 0, lastSyncedAt = :syncedAt WHERE id = :id")
    suspend fun markEntrySynced(id: String, syncedAt: Long)

    @Query("DELETE FROM user_listening_history WHERE userId = :userId")
    suspend fun clearHistoryForUser(userId: String)

    @Query("DELETE FROM user_listening_history WHERE id = :id")
    suspend fun deleteHistoryEntry(id: String)

    @Query("""
        SELECT s.* FROM cached_songs s
        INNER JOIN user_listening_history h ON s.id = h.songId
        WHERE h.userId = :userId
        ORDER BY h.playedAt DESC
        LIMIT 20
    """)
    fun getRecentlyPlayedSongs(userId: String): Flow<List<SongEntity>>
}

@Dao
interface UploadJobDao {
    @Query("SELECT * FROM upload_jobs ORDER BY updatedAt DESC")
    fun getAllJobs(): Flow<List<UploadJobEntity>>

    @Query("SELECT * FROM upload_jobs ORDER BY updatedAt DESC")
    suspend fun getAllJobsList(): List<UploadJobEntity>

    @Query("SELECT * FROM upload_jobs WHERE artistId = :artistId ORDER BY updatedAt DESC")
    fun getJobsForArtist(artistId: String): Flow<List<UploadJobEntity>>

    @Query("SELECT * FROM upload_jobs WHERE id = :jobId LIMIT 1")
    suspend fun getJobById(jobId: String): UploadJobEntity?

    @Query("SELECT * FROM upload_jobs WHERE artistId = :artistId AND contentHash = :contentHash AND contentHash != '' LIMIT 1")
    suspend fun findJobByHash(artistId: String, contentHash: String): UploadJobEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertJob(job: UploadJobEntity)

    @Query("DELETE FROM upload_jobs WHERE id = :jobId")
    suspend fun deleteJob(jobId: String)

    @Query("DELETE FROM upload_jobs WHERE songId = :songId")
    suspend fun deleteJobsForSong(songId: String)
}

@Dao
interface UserNotificationDao {
    @Query("SELECT * FROM user_notifications WHERE userId = :userId ORDER BY createdAt DESC")
    fun getNotificationsForUser(userId: String): Flow<List<UserNotificationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: UserNotificationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotifications(notifications: List<UserNotificationEntity>)

    @Query("UPDATE user_notifications SET isRead = 1 WHERE id = :id")
    suspend fun markRead(id: String)

    @Query("DELETE FROM user_notifications WHERE userId = :userId")
    suspend fun clearForUser(userId: String)
}

@Dao
interface NewsArticleDao {
    @Query("SELECT * FROM cached_news_articles ORDER BY cachedAt DESC")
    fun getAllArticles(): Flow<List<NewsArticleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertArticles(articles: List<NewsArticleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertArticle(article: NewsArticleEntity)

    @Query("DELETE FROM cached_news_articles WHERE id = :id")
    suspend fun deleteArticleById(id: String)
}

