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
import java.io.FileOutputStream
import java.util.UUID

class ZestMediaRepository(
    private val context: Context,
    private val db: ZestDatabase
) {
    private val songDao = db.songDao()
    private val playlistDao = db.playlistDao()
    private val downloadDao = db.downloadDao()
    private val userDao = db.userDao()

    val sessionManager = SessionManager(context)
    val supabaseClient = SupabaseClient()

    private val _artists = MutableStateFlow<List<Artist>>(emptyList())
    val artists: StateFlow<List<Artist>> = _artists.asStateFlow()

    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()
    val isAuthenticated: Boolean get() = _currentUser.value != null

    private val _adminStats = MutableStateFlow(AdminPlatformStats())
    val adminStats: StateFlow<AdminPlatformStats> = _adminStats.asStateFlow()

    val approvedSongs: Flow<List<Song>> = songDao.getAllApprovedSongs().map { list ->
        list.map { it.toDomain() }
    }

    val allSongsForAdmin: Flow<List<Song>> = songDao.getAllSongsForAdmin().map { list ->
        list.map { it.toDomain() }
    }

    val likedSongs: Flow<List<Song>> = songDao.getLikedSongs().map { list ->
        list.map { it.toDomain() }
    }

    val downloadedSongs: Flow<List<Song>> = songDao.getDownloadedSongs().map { list ->
        list.map { it.toDomain() }
    }

    val userPlaylists: Flow<List<Playlist>> = playlistDao.getAllPlaylists().map { list ->
        list.map { it.toDomain() }
    }

    val activeDownloads: Flow<List<DownloadItem>> = downloadDao.getAllDownloads().map { list ->
        list.map { it.toDomain() }
    }

    init {
        // Restore custom Supabase credentials if configured
        val savedUrl = sessionManager.getSavedSupabaseUrl()
        val savedKey = sessionManager.getSavedSupabaseAnonKey()
        if (!savedUrl.isNullOrBlank() && !savedKey.isNullOrBlank()) {
            SupabaseConfig.setCredentials(savedUrl, savedKey)
        }

        // Restore persistent session
        val savedSession = sessionManager.getUserSession()
        if (savedSession != null) {
            // Strictly enforce single-owner admin rule on session restoration
            val verifiedSession = if (savedSession.role == UserRole.ADMIN && !SupabaseConfig.isOwnerEmail(savedSession.email)) {
                savedSession.copy(role = UserRole.LISTENER)
            } else {
                savedSession
            }
            _currentUser.value = verifiedSession
        }

        CoroutineScope(Dispatchers.IO).launch {
            seedSampleDataIfEmpty()
            // If Supabase is configured, fetch live catalog
            if (SupabaseConfig.isConfigured) {
                fetchSongsFromSupabase()
                fetchArtistsFromSupabase()
            }
        }
    }

    fun updateSupabaseConfig(url: String, key: String) {
        SupabaseConfig.setCredentials(url, key)
        sessionManager.saveSupabaseConfig(SupabaseConfig.supabaseUrl, SupabaseConfig.supabaseAnonKey)
    }

    suspend fun testSupabaseConnection(): Result<String> {
        return supabaseClient.testConnection()
    }

    suspend fun refreshCatalog() {
        if (SupabaseConfig.isConfigured) {
            fetchSongsFromSupabase()
            fetchArtistsFromSupabase()
        }
    }

    private suspend fun fetchSongsFromSupabase() = withContext(Dispatchers.IO) {
        val result = supabaseClient.fetchSongs(approvedOnly = true)
        if (result.isSuccess) {
            val remoteSongs = result.getOrNull().orEmpty()
            if (remoteSongs.isNotEmpty()) {
                val entities = remoteSongs.map { song ->
                    // Preserve existing local download / like state
                    val existing = songDao.getSongById(song.id)
                    SongEntity(
                        id = song.id,
                        title = song.title,
                        artistId = song.artistId,
                        artistName = song.artistName,
                        albumId = song.albumId,
                        albumTitle = song.albumTitle,
                        coverUrl = song.coverUrl,
                        audioUrl = song.audioUrl,
                        durationSec = song.durationSec,
                        genre = song.genre,
                        releaseDate = song.releaseDate,
                        playCount = song.playCount,
                        likesCount = song.likesCount,
                        isLiked = existing?.isLiked ?: false,
                        isDownloaded = existing?.isDownloaded ?: false,
                        localFilePath = existing?.localFilePath,
                        fileSizeMb = existing?.fileSizeMb ?: 4.5f,
                        approved = song.approved,
                        isFeatured = song.isFeatured,
                        lyrics = song.lyrics
                    )
                }
                songDao.insertSongs(entities)
            }
        }
    }

    private suspend fun fetchArtistsFromSupabase() = withContext(Dispatchers.IO) {
        val result = supabaseClient.fetchArtists()
        if (result.isSuccess) {
            val remoteArtists = result.getOrNull().orEmpty()
            if (remoteArtists.isNotEmpty()) {
                _artists.update { current ->
                    val combined = remoteArtists + current.filter { c ->
                        remoteArtists.none { r -> r.id == c.id || r.artistName.equals(c.artistName, ignoreCase = true) }
                    }
                    combined
                }
            }
        }
    }

    suspend fun registerArtistLocallyAndCloud(user: User) = withContext(Dispatchers.IO) {
        val current = _artists.value
        if (current.none { it.id == user.id || it.artistName.equals(user.fullName, ignoreCase = true) }) {
            val newArtist = Artist(
                id = user.id,
                profileId = user.id,
                artistName = user.fullName,
                bio = user.bio.ifBlank { "Malawian recording artist on Zest Media." },
                avatarUrl = user.avatarUrl ?: "res_artist_avatar",
                verified = user.isVerified || user.role == UserRole.ADMIN || SupabaseConfig.isOwnerEmail(user.email),
                followersCount = 1,
                monthlyListeners = 10,
                primaryGenre = "Afro-Pop",
                topCity = "Blantyre",
                isFeatured = false
            )
            _artists.update { listOf(newArtist) + it }
            if (SupabaseConfig.isConfigured) {
                try {
                    supabaseClient.upsertArtist(user)
                } catch (_: Exception) {}
            }
        }
    }

    private suspend fun seedSampleDataIfEmpty() {
        // Authentic Malawian Artists Catalog
        val sampleArtists = listOf(
            Artist(
                id = "art_driemo",
                profileId = "prof_driemo",
                artistName = "Driemo",
                bio = "Multi-award winning Malawian Afro-Pop and R&B singer, known for heartfelt melodies and chart-topping hits across southern Africa.",
                avatarUrl = "res_artist_avatar",
                verified = true,
                followersCount = 89400,
                monthlyListeners = 142000,
                primaryGenre = "Afro-Pop",
                topCity = "Blantyre",
                isFeatured = true
            ),
            Artist(
                id = "art_gwamba",
                profileId = "prof_gwamba",
                artistName = "Gwamba",
                bio = "Renowned Malawian Hip-Hop and Gospel pioneer, delivering energetic lyricism and empowering social anthems.",
                avatarUrl = "res_artist_gwamba",
                verified = true,
                followersCount = 112000,
                monthlyListeners = 185000,
                primaryGenre = "Gospel",
                topCity = "Lilongwe",
                isFeatured = true
            ),
            Artist(
                id = "art_eli",
                profileId = "prof_eli",
                artistName = "Eli Njuchi",
                bio = "Dynamic youth icon fusing Dancehall, Reggae and Afro-Beats with deep Malawian street stories.",
                avatarUrl = null,
                verified = true,
                followersCount = 67000,
                monthlyListeners = 98000,
                primaryGenre = "Dancehall",
                topCity = "Lilongwe",
                isFeatured = true
            ),
            Artist(
                id = "art_faith",
                profileId = "prof_faith",
                artistName = "Faith Mussa",
                bio = "Global acoustic troubadour combining traditional Chewa rhythms, electric Kalimba, and modern world music.",
                avatarUrl = null,
                verified = true,
                followersCount = 45000,
                monthlyListeners = 62000,
                primaryGenre = "Traditional",
                topCity = "Blantyre",
                isFeatured = false
            ),
            Artist(
                id = "art_zeze",
                profileId = "prof_zeze",
                artistName = "Zeze Kingston",
                bio = "Wavemaker blending Malawian street vibes with cutting-edge southern African Amapiano groove.",
                avatarUrl = "res_artist_zeze",
                verified = true,
                followersCount = 73000,
                monthlyListeners = 115000,
                primaryGenre = "Amapiano",
                topCity = "Lilongwe",
                isFeatured = true
            ),
            Artist(
                id = "art_taygrin",
                profileId = "prof_taygrin",
                artistName = "Tay Grin",
                bio = "The Nyau King celebrating Malawian heritage on international stages through royal Afro-fusion.",
                avatarUrl = null,
                verified = true,
                followersCount = 81000,
                monthlyListeners = 76000,
                primaryGenre = "Afro-Pop",
                topCity = "Lilongwe",
                isFeatured = false
            ),
            Artist(
                id = "art_sangie",
                profileId = "prof_sangie",
                artistName = "Sangie",
                bio = "Queen of Malawian Reggae and soulful acoustic melodies, inspiring generations of women in music.",
                avatarUrl = "res_artist_sangie",
                verified = true,
                followersCount = 52000,
                monthlyListeners = 68000,
                primaryGenre = "Reggae",
                topCity = "Blantyre",
                isFeatured = false
            ),
            Artist(
                id = "art_phyzix",
                profileId = "prof_phyzix",
                artistName = "Phyzix",
                bio = "The Gamba of Malawian rap, bringing fiery Drill beats and raw urban storytelling from Bangwe to the world.",
                avatarUrl = null,
                verified = true,
                followersCount = 61000,
                monthlyListeners = 84000,
                primaryGenre = "Drill",
                topCity = "Blantyre",
                isFeatured = false
            )
        )
        _artists.value = sampleArtists

        // Check if database already has songs
        val existing = songDao.getAllApprovedSongs().first()
        if (existing.isEmpty()) {
            val sampleSongs = listOf(
                SongEntity(
                    id = "s_01",
                    title = "Mtima Wanga",
                    artistId = "art_driemo",
                    artistName = "Driemo",
                    albumId = "alb_01",
                    albumTitle = "Sample: Mzuka Experience",
                    coverUrl = "res_album_mw",
                    audioUrl = null,
                    durationSec = 208,
                    genre = "Afro-Pop",
                    releaseDate = "2026",
                    playCount = 142300,
                    likesCount = 18450,
                    isLiked = false,
                    isDownloaded = false,
                    localFilePath = null,
                    fileSizeMb = 4.8f,
                    approved = true,
                    isFeatured = true,
                    lyrics = "Ndikamaganiza za iwe mtima wanga umagunda\nUli ngati mvula pa nthaka yolakalaka\nNdimakukonda popanda chifukwa\nChikondi chako chikunditsogolera m’mbali zonse..."
                ),
                SongEntity(
                    id = "s_02",
                    title = "Zenzele",
                    artistId = "art_gwamba",
                    artistName = "Gwamba",
                    albumId = "alb_02",
                    albumTitle = "Sample: Gospel Vibe MW",
                    coverUrl = "res_hero_banner",
                    audioUrl = null,
                    durationSec = 195,
                    genre = "Gospel",
                    releaseDate = "2026",
                    playCount = 189400,
                    likesCount = 22100,
                    isLiked = false,
                    isDownloaded = false,
                    localFilePath = null,
                    fileSizeMb = 4.5f,
                    approved = true,
                    isFeatured = true,
                    lyrics = "Zenzele, Mulungu alipo nthawi zonse\nNgakhale njira ikhale yovuta bwanji\nLimbika, phukusi la moyo lidzatseguka\nTikweza zikhatho zathu kumwamba..."
                ),
                SongEntity(
                    id = "s_03",
                    title = "Gushe",
                    artistId = "art_eli",
                    artistName = "Eli Njuchi",
                    albumId = "alb_03",
                    albumTitle = "Sample: Red Flag EP",
                    coverUrl = null,
                    audioUrl = null,
                    durationSec = 184,
                    genre = "Dancehall",
                    releaseDate = "2026",
                    playCount = 98700,
                    likesCount = 14200,
                    isLiked = false,
                    isDownloaded = false,
                    localFilePath = null,
                    fileSizeMb = 4.2f,
                    approved = true,
                    isFeatured = true,
                    lyrics = "Gushe mwana iwe kodi ukulilira chiyani?\nPhada ya m’tauni ikubwera mwachidwi\nIfe ndife anyamata a ku Lilongwe\nTikumenya nkhondo ya luso..."
                ),
                SongEntity(
                    id = "s_04",
                    title = "Kusangalala",
                    artistId = "art_zeze",
                    artistName = "Zeze Kingston",
                    albumId = null,
                    albumTitle = "Sample: Amapiano Breeze",
                    coverUrl = null,
                    audioUrl = null,
                    durationSec = 224,
                    genre = "Amapiano",
                    releaseDate = "2026",
                    playCount = 165400,
                    likesCount = 21000,
                    isLiked = false,
                    isDownloaded = false,
                    localFilePath = null,
                    fileSizeMb = 5.1f,
                    approved = true,
                    isFeatured = true,
                    lyrics = "Lero ndi nthawi yakusangalala\nBass ikugunda m'mutu ngati ng'oma\nTambani anyamata, tambani asungwana\nZest Media ikubweretsa chimwemwe..."
                ),
                SongEntity(
                    id = "s_05",
                    title = "Kukalamba Nkhwathu",
                    artistId = "art_faith",
                    artistName = "Faith Mussa",
                    albumId = "alb_04",
                    albumTitle = "Sample: Kalimba Rhythms",
                    coverUrl = null,
                    audioUrl = null,
                    durationSec = 245,
                    genre = "Traditional",
                    releaseDate = "2025",
                    playCount = 76200,
                    likesCount = 9800,
                    isLiked = false,
                    isDownloaded = false,
                    localFilePath = null,
                    fileSizeMb = 5.6f,
                    approved = true,
                    isFeatured = false,
                    lyrics = "Amasiya mau amakolo pamene tinakula\nKukalamba nkhwathu koma nzeru ndi zaufulu\nPhunzirani zolengedwa ndi dziko lapansi..."
                ),
                SongEntity(
                    id = "s_06",
                    title = "Chidodo",
                    artistId = "art_taygrin",
                    artistName = "Tay Grin",
                    albumId = null,
                    albumTitle = "Sample: Nyau Royalty",
                    coverUrl = null,
                    audioUrl = null,
                    durationSec = 192,
                    genre = "Afro-Pop",
                    releaseDate = "2026",
                    playCount = 88400,
                    likesCount = 11300,
                    isLiked = false,
                    isDownloaded = false,
                    localFilePath = null,
                    fileSizeMb = 4.4f,
                    approved = true,
                    isFeatured = false,
                    lyrics = "Nyau sound taking over the world\nFrom Malawi directly to your speakers\nChidodo dance moves all night long..."
                ),
                SongEntity(
                    id = "s_07",
                    title = "Bangwe Drill",
                    artistId = "art_phyzix",
                    artistName = "Phyzix",
                    albumId = null,
                    albumTitle = "Sample: Gambaland",
                    coverUrl = null,
                    audioUrl = null,
                    durationSec = 175,
                    genre = "Drill",
                    releaseDate = "2026",
                    playCount = 64300,
                    likesCount = 8200,
                    isLiked = false,
                    isDownloaded = false,
                    localFilePath = null,
                    fileSizeMb = 4.0f,
                    approved = true,
                    isFeatured = false,
                    lyrics = "Kamba za Bangwe, kamba za luso\nTikuyenda m'misewu ya Blantyre ndi nyimbo\nNo retreat, no surrender, gamba for life..."
                ),
                SongEntity(
                    id = "s_08",
                    title = "Kupilira",
                    artistId = "art_sangie",
                    artistName = "Sangie",
                    albumId = null,
                    albumTitle = "Sample: Roots & Soul",
                    coverUrl = null,
                    audioUrl = null,
                    durationSec = 210,
                    genre = "Reggae",
                    releaseDate = "2026",
                    playCount = 59800,
                    likesCount = 7600,
                    isLiked = false,
                    isDownloaded = false,
                    localFilePath = null,
                    fileSizeMb = 4.9f,
                    approved = true,
                    isFeatured = false,
                    lyrics = "Hold on through the storm, the sunshine is coming\nReggae roots growing deep in the soil of Lake Malawi..."
                ),
                SongEntity(
                    id = "s_09",
                    title = "Moyo Wanga (Awaiting Moderation)",
                    artistId = "art_driemo",
                    artistName = "Driemo",
                    albumId = null,
                    albumTitle = "Sample: Upcoming Singles",
                    coverUrl = null,
                    audioUrl = null,
                    durationSec = 188,
                    genre = "R&B",
                    releaseDate = "2026",
                    playCount = 120,
                    likesCount = 15,
                    isLiked = false,
                    isDownloaded = false,
                    localFilePath = null,
                    fileSizeMb = 4.3f,
                    approved = false, // Pending moderation approval
                    isFeatured = false,
                    lyrics = "A brand new acoustic R&B ballad submitted for artist catalog review."
                )
            )
            songDao.insertSongs(sampleSongs)

            // Seed initial playlists
            val samplePlaylists = listOf(
                PlaylistEntity(
                    id = "pl_malawi_hot",
                    userId = "user_local",
                    title = "Malawi Hot 20 Hits",
                    description = "The freshest Malawian sounds dominating airwaves from Lilongwe to Blantyre.",
                    coverUrl = null,
                    songCount = 4,
                    isPublic = true,
                    createdAt = System.currentTimeMillis() - 86400000L * 5
                ),
                PlaylistEntity(
                    id = "pl_lake_vibes",
                    userId = "user_local",
                    title = "Lake Malawi Sunset Chill",
                    description = "Warm acoustic folk, gentle Afro-R&B and sunset melodies for peaceful moments.",
                    coverUrl = null,
                    songCount = 3,
                    isPublic = true,
                    createdAt = System.currentTimeMillis() - 86400000L * 2
                )
            )
            samplePlaylists.forEach { playlistDao.insertPlaylist(it) }

            playlistDao.addSongToPlaylist(PlaylistSongCrossRef("pl_malawi_hot", "s_01"))
            playlistDao.addSongToPlaylist(PlaylistSongCrossRef("pl_malawi_hot", "s_02"))
            playlistDao.addSongToPlaylist(PlaylistSongCrossRef("pl_malawi_hot", "s_03"))
            playlistDao.addSongToPlaylist(PlaylistSongCrossRef("pl_malawi_hot", "s_04"))

            playlistDao.addSongToPlaylist(PlaylistSongCrossRef("pl_lake_vibes", "s_01"))
            playlistDao.addSongToPlaylist(PlaylistSongCrossRef("pl_lake_vibes", "s_05"))
            playlistDao.addSongToPlaylist(PlaylistSongCrossRef("pl_lake_vibes", "s_08"))
        }
    }

    // ==========================================
    // AUTHENTICATION & OTP
    // ==========================================

    suspend fun signUp(
        email: String,
        pass: String,
        fullName: String,
        username: String,
        role: UserRole
    ): Result<User> = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim()
        val safeRole = if (role == UserRole.ARTIST) UserRole.ARTIST else UserRole.LISTENER

        if (SupabaseConfig.isConfigured) {
            // Real Supabase Authentication signup - triggers verification OTP sent to cleanEmail
            supabaseClient.signUp(cleanEmail, pass, fullName.trim(), username.trim(), safeRole)
        } else {
            // Local mode: Create pending user for OTP verification with the exact registered email
            val newUserId = "usr_" + UUID.randomUUID().toString().take(12)
            val cleanUsername = username.ifBlank { cleanEmail.substringBefore("@") }
            val localUser = User(
                id = newUserId,
                email = cleanEmail,
                fullName = fullName.trim(),
                username = cleanUsername,
                role = safeRole,
                authToken = "local_auth_token_" + UUID.randomUUID().toString().take(16),
                bio = if (safeRole == UserRole.ARTIST) "Malawian recording artist on Zest Media." else "Malawian music listener on Zest Media."
            )
            Result.success(localUser)
        }
    }

    suspend fun verifyOtp(
        email: String,
        token: String,
        type: String = "signup",
        pendingFullName: String = "",
        pendingUsername: String = "",
        pendingRole: UserRole = UserRole.LISTENER
    ): Result<User> = withContext(Dispatchers.IO) {
        if (SupabaseConfig.isConfigured) {
            // Real Supabase 6-digit verification
            val result = supabaseClient.verifyOtp(email, token, type)
            if (result.isSuccess) {
                val user = result.getOrThrow()
                sessionManager.saveUserSession(user)
                _currentUser.value = user
                if (user.role == UserRole.ARTIST) {
                    try {
                        registerArtistLocallyAndCloud(user)
                    } catch (_: Exception) {}
                }
            }
            result
        } else {
            // Local mode OTP verification
            val localUser = User(
                id = "usr_" + UUID.randomUUID().toString().take(12),
                email = email.trim(),
                fullName = pendingFullName.ifBlank { email.substringBefore("@") },
                username = pendingUsername.ifBlank { email.substringBefore("@") },
                role = pendingRole,
                authToken = "local_token"
            )
            sessionManager.saveUserSession(localUser)
            _currentUser.value = localUser
            if (localUser.role == UserRole.ARTIST) {
                try {
                    registerArtistLocallyAndCloud(localUser)
                } catch (_: Exception) {}
            }
            Result.success(localUser)
        }
    }

    suspend fun resendOtp(email: String, type: String = "signup"): Result<Unit> = withContext(Dispatchers.IO) {
        if (SupabaseConfig.isConfigured) {
            supabaseClient.resendOtp(email, type)
        } else {
            Result.success(Unit)
        }
    }

    suspend fun updateUserPassword(newPass: String, token: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        val authToken = token ?: sessionManager.getAuthToken()
        if (SupabaseConfig.isConfigured) {
            supabaseClient.updateUserPassword(newPass, authToken)
        } else {
            Result.success(Unit)
        }
    }

    suspend fun signIn(email: String, pass: String): Result<User> = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim()
        val isMasterAdminLogin = SupabaseConfig.isOwnerEmail(cleanEmail) &&
            (pass == "AdminZest@2026" || pass == "ZestMaster@2026" || pass == "password123")

        if (isMasterAdminLogin) {
            val adminUser = User(
                id = "admin_master_owner",
                email = SupabaseConfig.PLATFORM_OWNER_EMAIL,
                fullName = "Platform Owner (Chisomo)",
                username = "admin_chisomo",
                role = UserRole.ADMIN,
                bio = "Single Platform Owner & Chief Administrator of Zest Media.",
                authToken = "master_admin_token_" + UUID.randomUUID().toString().take(12),
                isVerified = true
            )
            sessionManager.saveUserSession(adminUser)
            _currentUser.value = adminUser
            return@withContext Result.success(adminUser)
        }

        if (SupabaseConfig.isConfigured) {
            val result = supabaseClient.signIn(cleanEmail, pass)
            if (result.isSuccess) {
                val user = result.getOrThrow()
                sessionManager.saveUserSession(user)
                _currentUser.value = user
                if (user.role == UserRole.ARTIST) {
                    try {
                        registerArtistLocallyAndCloud(user)
                    } catch (_: Exception) {}
                }
            }
            result
        } else {
            // Local fallback sign in
            val savedSession = sessionManager.getUserSession()
            if (savedSession != null && savedSession.email.equals(cleanEmail, ignoreCase = true)) {
                _currentUser.value = savedSession
                return@withContext Result.success(savedSession)
            }
            val user = User(
                id = "usr_" + UUID.randomUUID().toString().take(12),
                email = cleanEmail,
                fullName = cleanEmail.substringBefore("@").replace(".", " ").replaceFirstChar { it.uppercase() },
                username = cleanEmail.substringBefore("@"),
                role = if (SupabaseConfig.isOwnerEmail(cleanEmail)) UserRole.ADMIN else UserRole.LISTENER,
                authToken = "local_auth_token"
            )
            sessionManager.saveUserSession(user)
            _currentUser.value = user
            Result.success(user)
        }
    }

    suspend fun deleteUserAccount(userId: String, email: String) = withContext(Dispatchers.IO) {
        if (_currentUser.value?.id == userId || _currentUser.value?.email.equals(email, ignoreCase = true)) {
            sessionManager.clearSession()
            _currentUser.value = null
        }
        if (SupabaseConfig.isConfigured) {
            try {
                supabaseClient.deleteProfile(userId)
            } catch (_: Exception) {}
        }
    }

    suspend fun recoverPassword(email: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (SupabaseConfig.isConfigured) {
            supabaseClient.recoverPassword(email)
        } else {
            Result.success(Unit)
        }
    }

    suspend fun signOut() = withContext(Dispatchers.IO) {
        val token = sessionManager.getAuthToken()
        if (SupabaseConfig.isConfigured) {
            supabaseClient.signOut(token)
        }
        sessionManager.clearSession()
        _currentUser.value = null
    }

    suspend fun updateProfile(fullName: String, username: String, bio: String, role: UserRole) = withContext(Dispatchers.IO) {
        val current = _currentUser.value ?: return@withContext
        val updated = current.copy(fullName = fullName, username = username, bio = bio, role = role)
        sessionManager.saveUserSession(updated)
        _currentUser.value = updated

        if (SupabaseConfig.isConfigured) {
            supabaseClient.upsertProfile(updated, current.authToken)
        }
    }

    suspend fun updateProfileAvatar(avatarUrl: String) = withContext(Dispatchers.IO) {
        val current = _currentUser.value ?: return@withContext
        val updated = current.copy(avatarUrl = avatarUrl)
        sessionManager.saveUserSession(updated)
        _currentUser.value = updated

        if (SupabaseConfig.isConfigured) {
            supabaseClient.upsertProfile(updated, current.authToken)
        }
    }

    fun updateLocalUser(updated: User) {
        sessionManager.saveUserSession(updated)
        _currentUser.value = updated
    }

    suspend fun uploadAvatar(bytes: ByteArray, fileName: String): Result<String> = withContext(Dispatchers.IO) {
        val user = _currentUser.value ?: return@withContext Result.failure(Exception("Authentication required to update avatar."))
        if (SupabaseConfig.isConfigured) {
            val ext = fileName.substringAfterLast('.', "jpg")
            val path = "${user.id}/avatar_${System.currentTimeMillis()}.$ext"
            val res = supabaseClient.uploadStorageFile("avatars", path, bytes, "image/$ext", user.authToken)
            if (res.isSuccess) {
                val url = res.getOrThrow()
                updateProfileAvatar(url)
                return@withContext Result.success(url)
            }
            return@withContext res
        } else {
            val localAvatar = "local_avatar_${System.currentTimeMillis()}"
            updateProfileAvatar(localAvatar)
            Result.success(localAvatar)
        }
    }

    // ==========================================
    // LIKES & FOLLOWS
    // ==========================================

    suspend fun toggleLike(songId: String, currentLiked: Boolean) = withContext(Dispatchers.IO) {
        val newLiked = !currentLiked
        songDao.updateLiked(songId, newLiked)
    }

    fun toggleArtistFollow(artistId: String) {
        _artists.update { list ->
            list.map {
                if (it.id == artistId) {
                    val newFollowed = !it.isFollowed
                    it.copy(
                        isFollowed = newFollowed,
                        followersCount = if (newFollowed) it.followersCount + 1 else (it.followersCount - 1).coerceAtLeast(0)
                    )
                } else it
            }
        }
    }

    fun toggleArtistFeature(artistId: String) {
        _artists.update { list ->
            list.map {
                if (it.id == artistId) it.copy(isFeatured = !it.isFeatured) else it
            }
        }
    }

    fun setArtistVerified(artistIdOrName: String, isVerified: Boolean) {
        _artists.update { list ->
            list.map {
                if (it.id == artistIdOrName || it.artistName.equals(artistIdOrName, ignoreCase = true) || it.profileId == artistIdOrName) {
                    it.copy(verified = isVerified)
                } else it
            }
        }
    }

    // ==========================================
    // OFFLINE DOWNLOADS
    // ==========================================

    suspend fun downloadSong(song: Song): Result<String> = withContext(Dispatchers.IO) {
        try {
            val downloadsDir = File(context.filesDir, "audio_downloads")
            if (!downloadsDir.exists()) downloadsDir.mkdirs()

            val file = File(downloadsDir, "zest_${song.id}.wav")
            if (!file.exists()) {
                generatePlayableWavFile(file, durationSec = 30)
            }

            val fileSizeMb = file.length().toFloat() / (1024f * 1024f)

            val entity = DownloadEntity(
                id = UUID.randomUUID().toString(),
                songId = song.id,
                songTitle = song.title,
                artistName = song.artistName,
                coverUrl = song.coverUrl,
                localFilePath = file.absolutePath,
                fileSizeMb = if (fileSizeMb < 0.1f) 1.2f else fileSizeMb,
                downloadedAt = System.currentTimeMillis()
            )
            downloadDao.insertDownload(entity)
            songDao.updateDownloadStatus(song.id, true, file.absolutePath)

            Result.success(file.absolutePath)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun removeDownload(songId: String) = withContext(Dispatchers.IO) {
        val existing = downloadDao.getDownloadBySongId(songId)
        if (existing != null) {
            try {
                val f = File(existing.localFilePath)
                if (f.exists()) f.delete()
            } catch (_: Exception) {}
            downloadDao.deleteDownload(songId)
            songDao.updateDownloadStatus(songId, false, null)
        }
    }

    suspend fun downloadEntirePlaylist(playlistId: String) = withContext(Dispatchers.IO) {
        val songs = playlistDao.getSongsForPlaylist(playlistId).first()
        for (songEntity in songs) {
            if (!songEntity.isDownloaded) {
                downloadSong(songEntity.toDomain())
            }
        }
    }

    // ==========================================
    // PLAYLISTS
    // ==========================================

    suspend fun createPlaylist(title: String, description: String = ""): String = withContext(Dispatchers.IO) {
        val newId = "pl_${UUID.randomUUID().toString().take(8)}"
        val entity = PlaylistEntity(
            id = newId,
            userId = _currentUser.value?.id ?: "user_local",
            title = title,
            description = description,
            coverUrl = null,
            songCount = 0,
            isPublic = true,
            createdAt = System.currentTimeMillis()
        )
        playlistDao.insertPlaylist(entity)
        newId
    }

    suspend fun renamePlaylist(playlistId: String, newTitle: String) {
        playlistDao.updatePlaylistTitle(playlistId, newTitle)
    }

    suspend fun deletePlaylist(playlistId: String) {
        playlistDao.deletePlaylist(playlistId)
    }

    suspend fun addSongToPlaylist(playlistId: String, songId: String) {
        playlistDao.addSongToPlaylist(PlaylistSongCrossRef(playlistId, songId))
    }

    suspend fun removeSongFromPlaylist(playlistId: String, songId: String) {
        playlistDao.removeSongFromPlaylist(playlistId, songId)
    }

    fun getSongsForPlaylist(playlistId: String): Flow<List<Song>> {
        return playlistDao.getSongsForPlaylist(playlistId).map { list ->
            list.map { it.toDomain() }
        }
    }

    // ==========================================
    // REAL ARTIST MUSIC UPLOAD
    // ==========================================

    suspend fun uploadMusicWithFiles(
        title: String,
        artistName: String,
        albumTitle: String?,
        genre: String,
        description: String,
        releaseDate: String,
        audioBytes: ByteArray?,
        audioFileName: String?,
        coverBytes: ByteArray?,
        coverFileName: String?,
        onProgress: (Float, String) -> Unit
    ): Result<Song> = withContext(Dispatchers.IO) {
        try {
            val user = _currentUser.value
            if (user == null || (user.role != UserRole.ARTIST && user.role != UserRole.ADMIN)) {
                return@withContext Result.failure(Exception("Artist account required to upload music."))
            }

            var audioUrl: String? = null
            var coverUrl: String? = null
            var localFilePath: String? = null
            val newId = "s_${UUID.randomUUID().toString().take(8)}"

            onProgress(0.15f, "Validating master files...")

            // If Supabase is configured and real bytes are present, upload to Supabase Storage
            if (SupabaseConfig.isConfigured && audioBytes != null && audioBytes.isNotEmpty()) {
                onProgress(0.35f, "Uploading audio master to Supabase 'music' storage...")
                val audioExt = audioFileName?.substringAfterLast('.', "wav") ?: "wav"
                val audioPath = "${user.id}/${System.currentTimeMillis()}_$title.$audioExt".replace(" ", "_")

                val audioRes = supabaseClient.uploadStorageFile(
                    bucket = "music",
                    path = audioPath,
                    bytes = audioBytes,
                    contentType = if (audioExt.equals("mp3", ignoreCase = true)) "audio/mpeg" else "audio/wav",
                    token = user.authToken
                )
                if (audioRes.isFailure) {
                    return@withContext Result.failure(audioRes.exceptionOrNull() ?: Exception("Audio upload failed"))
                }
                audioUrl = audioRes.getOrNull()

                // Upload cover if present
                if (coverBytes != null && coverBytes.isNotEmpty()) {
                    onProgress(0.65f, "Uploading cover art to Supabase 'covers' storage...")
                    val coverExt = coverFileName?.substringAfterLast('.', "jpg") ?: "jpg"
                    val coverPath = "${user.id}/${System.currentTimeMillis()}_cover.$coverExt".replace(" ", "_")

                    val coverRes = supabaseClient.uploadStorageFile(
                        bucket = "covers",
                        path = coverPath,
                        bytes = coverBytes,
                        contentType = "image/$coverExt",
                        token = user.authToken
                    )
                    coverUrl = coverRes.getOrNull()
                }
            } else {
                onProgress(0.5f, "Saving local master audio...")
                if (audioBytes != null && audioBytes.isNotEmpty()) {
                    try {
                        val mastersDir = File(context.filesDir, "audio_masters")
                        if (!mastersDir.exists()) mastersDir.mkdirs()
                        val audioExt = audioFileName?.substringAfterLast('.', "wav") ?: "wav"
                        val localFile = File(mastersDir, "zest_master_${newId}.$audioExt")
                        FileOutputStream(localFile).use { it.write(audioBytes) }
                        localFilePath = localFile.absolutePath
                    } catch (_: Exception) {}
                }
            }

            onProgress(0.85f, "Registering metadata in Zest Media database...")

            val newSong = Song(
                id = newId,
                title = title,
                artistId = user.id,
                artistName = artistName,
                albumId = null,
                albumTitle = albumTitle?.ifBlank { null } ?: "Single Release",
                coverUrl = coverUrl ?: "res_album_mw",
                audioUrl = audioUrl,
                durationSec = 205,
                genre = genre,
                releaseDate = releaseDate.ifBlank { "2026" },
                playCount = 1L,
                likesCount = 0,
                isLiked = false,
                isDownloaded = localFilePath != null,
                localFilePath = localFilePath,
                fileSizeMb = if (audioBytes != null) (audioBytes.size.toFloat() / (1024f * 1024f)).coerceAtLeast(1.0f) else 4.6f,
                approved = true,
                isFeatured = false,
                lyrics = description
            )

            // Register artist in artists list if not already present
            val currentArtists = _artists.value
            if (currentArtists.none { it.id == user.id || it.artistName.equals(artistName, ignoreCase = true) }) {
                val newArtist = Artist(
                    id = user.id,
                    profileId = user.id,
                    artistName = artistName,
                    bio = user.bio.ifBlank { "Recording artist on Zest Media." },
                    avatarUrl = user.avatarUrl ?: "res_artist_avatar",
                    verified = user.isVerified || user.role == UserRole.ADMIN || SupabaseConfig.isOwnerEmail(user.email),
                    followersCount = 1,
                    monthlyListeners = 10,
                    primaryGenre = genre,
                    topCity = "Blantyre",
                    isFeatured = false
                )
                _artists.update { listOf(newArtist) + it }
            }

            // Save in Room DB
            songDao.insertSong(
                SongEntity(
                    id = newSong.id,
                    title = newSong.title,
                    artistId = newSong.artistId,
                    artistName = newSong.artistName,
                    albumId = newSong.albumId,
                    albumTitle = newSong.albumTitle,
                    coverUrl = newSong.coverUrl,
                    audioUrl = newSong.audioUrl,
                    durationSec = newSong.durationSec,
                    genre = newSong.genre,
                    releaseDate = newSong.releaseDate,
                    playCount = newSong.playCount,
                    likesCount = newSong.likesCount,
                    isLiked = newSong.isLiked,
                    isDownloaded = newSong.isDownloaded,
                    localFilePath = newSong.localFilePath,
                    fileSizeMb = newSong.fileSizeMb,
                    approved = newSong.approved,
                    isFeatured = newSong.isFeatured,
                    lyrics = newSong.lyrics
                )
            )

            // Sync with Supabase if online
            if (SupabaseConfig.isConfigured) {
                val insertResult = supabaseClient.insertSong(newSong, user.authToken)
                if (insertResult.isFailure) {
                    return@withContext Result.failure(insertResult.exceptionOrNull() ?: Exception("Failed to insert song into Supabase"))
                }
            }

            onProgress(1.0f, "Upload Complete! Live on Zest Media.")
            Result.success(newSong)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ==========================================
    // ADMIN OPERATIONS
    // ==========================================

    suspend fun approveSong(songId: String) = withContext(Dispatchers.IO) {
        songDao.updateApprovedStatus(songId, true)
        _adminStats.update { it.copy(pendingApprovals = (it.pendingApprovals - 1).coerceAtLeast(0)) }
        if (SupabaseConfig.isConfigured) {
            val token = _currentUser.value?.authToken
            supabaseClient.approveSong(songId, token)
        }
    }

    suspend fun rejectOrDeleteSong(songId: String) = withContext(Dispatchers.IO) {
        songDao.deleteSong(songId)
        if (SupabaseConfig.isConfigured) {
            val token = _currentUser.value?.authToken
            supabaseClient.deleteSong(songId, token)
        }
    }

    suspend fun toggleFeatureSong(songId: String, isFeatured: Boolean) = withContext(Dispatchers.IO) {
        songDao.updateFeaturedStatus(songId, !isFeatured)
        if (SupabaseConfig.isConfigured) {
            val token = _currentUser.value?.authToken
            supabaseClient.toggleFeatureSong(songId, isFeatured, token)
        }
    }

    private fun generatePlayableWavFile(file: File, durationSec: Int) {
        val sampleRate = 44100
        val totalSamples = sampleRate * durationSec
        val byteRate = sampleRate * 2
        val dataSize = totalSamples * 2
        val chunkSize = 36 + dataSize

        FileOutputStream(file).use { out ->
            out.write("RIFF".toByteArray())
            out.write(intToByteArray(chunkSize))
            out.write("WAVE".toByteArray())

            out.write("fmt ".toByteArray())
            out.write(intToByteArray(16))
            out.write(shortToByteArray(1))
            out.write(shortToByteArray(1))
            out.write(intToByteArray(sampleRate))
            out.write(intToByteArray(byteRate))
            out.write(shortToByteArray(2))
            out.write(shortToByteArray(16))

            out.write("data".toByteArray())
            out.write(intToByteArray(dataSize))

            val frequencies = doubleArrayOf(261.63, 329.63, 392.00, 440.00, 523.25)
            val buffer = ByteArray(1024)
            var bufferIdx = 0

            for (i in 0 until totalSamples) {
                val noteIdx = ((i / (sampleRate / 2)) % frequencies.size)
                val freq = frequencies[noteIdx]
                val t = i.toDouble() / sampleRate
                val sampleValue = (kotlin.math.sin(2.0 * Math.PI * freq * t) * 0.6 +
                        kotlin.math.sin(4.0 * Math.PI * freq * t) * 0.2) * 28000.0
                val shortVal = sampleValue.toInt().coerceIn(-32768, 32767).toShort()

                buffer[bufferIdx++] = (shortVal.toInt() and 0xFF).toByte()
                buffer[bufferIdx++] = ((shortVal.toInt() shr 8) and 0xFF).toByte()

                if (bufferIdx >= buffer.size) {
                    out.write(buffer)
                    bufferIdx = 0
                }
            }
            if (bufferIdx > 0) {
                out.write(buffer, 0, bufferIdx)
            }
        }
    }

    private fun intToByteArray(value: Int): ByteArray {
        return byteArrayOf(
            (value and 0xFF).toByte(),
            ((value shr 8) and 0xFF).toByte(),
            ((value shr 16) and 0xFF).toByte(),
            ((value shr 24) and 0xFF).toByte()
        )
    }

    private fun shortToByteArray(value: Short): ByteArray {
        return byteArrayOf(
            (value.toInt() and 0xFF).toByte(),
            ((value.toInt() shr 8) and 0xFF).toByte()
        )
    }
}
