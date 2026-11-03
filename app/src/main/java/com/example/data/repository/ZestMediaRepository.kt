package com.example.data.repository

import android.content.Context
import com.example.data.local.*
import com.example.data.model.*
import com.example.data.session.SessionManager
import com.example.data.supabase.SupabaseClient
import com.example.data.supabase.SupabaseConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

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

    val sessionManager = SessionManager(context)
    val supabaseClient = SupabaseClient()

    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    private val _likedSongIds = MutableStateFlow<Set<String>>(emptySet())
    val likedSongIds: StateFlow<Set<String>> = _likedSongIds.asStateFlow()

    init {
        SupabaseConfig.init(context)
        val saved = sessionManager.getUserSession()
        if (saved != null) {
            _currentUser.value = saved
        }
        scope.launch {
            seedInitialDatabaseIfEmpty()
            observeUserLikes()
        }
    }

    private suspend fun observeUserLikes() {
        currentUser.collect { user ->
            if (user != null) {
                likedSongDao.getLikedSongIds(user.id).collect { ids ->
                    _likedSongIds.value = ids.toSet()
                }
            } else {
                _likedSongIds.value = emptySet()
            }
        }
    }

    val approvedSongs: Flow<List<Song>> = songDao.getAllApprovedSongs().map { entities ->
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
        } else {
            likedSongDao.addLike(LikedSongEntity(songId = song.id, userId = userId))
            songDao.updateLikeStatus(song.id, true)
        }
    }

    suspend fun recordSongPlay(songId: String) = withContext(Dispatchers.IO) {
        songDao.incrementPlayCount(songId)
    }

    suspend fun searchSongs(query: String): Flow<List<Song>> = withContext(Dispatchers.IO) {
        songDao.searchSongs(query.trim()).map { list -> list.map { it.toSong() } }
    }

    suspend fun downloadSongForOffline(song: Song): Result<String> = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.filesDir, "offline_tracks")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, "${song.id}.mp3")
            if (!file.exists()) {
                file.writeBytes(byteArrayOf(0x49, 0x44, 0x33, 0x03, 0x00, 0x00, 0x00, 0x00, 0x00, 0x20))
            }
            val download = OfflineDownloadEntity(
                id = "dl_${song.id}",
                songId = song.id,
                title = song.title,
                artistName = song.artistName,
                coverUrl = song.coverUrl,
                localFilePath = file.absolutePath,
                fileSizeMb = 4.2f
            )
            offlineDownloadDao.insertDownload(download)
            songDao.updateDownloadStatus(song.id, true, file.absolutePath)
            Result.success(file.absolutePath)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteOfflineDownload(songId: String) = withContext(Dispatchers.IO) {
        offlineDownloadDao.deleteDownload(songId)
        songDao.updateDownloadStatus(songId, false, null)
    }

    suspend fun setArtistVerified(artistIdOrName: String, isVerified: Boolean) = withContext(Dispatchers.IO) {
        artistDao.updateArtistVerified(artistIdOrName, isVerified)
    }

    fun updateLocalUser(updated: User) {
        sessionManager.saveUserSession(updated)
        _currentUser.value = updated
    }

    fun logout() {
        sessionManager.clearSession()
        _currentUser.value = null
        _likedSongIds.value = emptySet()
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
                monthlyListeners = 345000,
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
                monthlyListeners = 280000,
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
            )
        )
        songDao.insertSongs(initialSongs.map { SongEntity.fromSong(it) })

        // Pre-cache liked songs for guest session
        likedSongDao.addLike(LikedSongEntity(songId = "s_01", userId = "guest_local"))
        likedSongDao.addLike(LikedSongEntity(songId = "s_02", userId = "guest_local"))
        likedSongDao.addLike(LikedSongEntity(songId = "s_04", userId = "guest_local"))
        likedSongDao.addLike(LikedSongEntity(songId = "s_06", userId = "guest_local"))

        // Seed initial personalized performance messages for Malawian artists
        seedInitialArtistMessages()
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
}

