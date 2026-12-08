package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AdPlacement
import com.example.data.model.NewsArticle
import com.example.data.model.Song
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.Screen
import com.example.viewmodel.ZestViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    val songs by viewModel.approvedSongs.collectAsState()
    val artists by viewModel.artists.collectAsState()
    val newsArticles by viewModel.newsArticles.collectAsState()
    val likedSongIds by viewModel.likedSongIds.collectAsState()
    val followedArtistIds by viewModel.followedArtistIds.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val isOwner = viewModel.isPlatformOwner(currentUser)
    val currentSong by viewModel.currentSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val isBannerDismissed by viewModel.isBannerDismissed.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val activeAds by viewModel.activeAds.collectAsState()
    val adConfig by viewModel.adConfig.collectAsState()
    val listenerSettings by viewModel.listenerSettings.collectAsState()
    val selectedLanguage by viewModel.selectedLanguage.collectAsState()
    val userNotifications by viewModel.userNotifications.collectAsState()
    val isDarkTheme by viewModel.isDarkTheme.collectAsState()
    val isFeedRefreshing by viewModel.isFeedRefreshing.collectAsState()
    val recentlyPlayedSongs by viewModel.recentlyPlayedSongs.collectAsState()
    val pullToRefreshState = rememberPullToRefreshState()

    val unreadNotificationsCount = remember(userNotifications) {
        userNotifications.count { !it.isRead }
    }

    val bgColor = MaterialTheme.colorScheme.background
    val cardColor = MaterialTheme.colorScheme.surfaceVariant
    val primaryTextColor = MaterialTheme.colorScheme.onBackground
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = MaterialTheme.colorScheme.outline

    val localizedBrandSub = remember(selectedLanguage) {
        when (selectedLanguage) {
            "Chichewa" -> "NYIMBO ZA MALAWI"
            "Tumbuka" -> "SUMU ZA MALAWI"
            else -> "MALAWI"
        }
    }
    val trendingTitle = remember(selectedLanguage) {
        when (selectedLanguage) {
            "Chichewa" -> "Nyimbo Zotchuka"
            "Tumbuka" -> "Sumu Zakumanyikwa"
            else -> "Trending Songs & Albums"
        }
    }
    val recommendedTitle = remember(selectedLanguage) {
        when (selectedLanguage) {
            "Chichewa" -> "Zokondedwa Kwa Inu"
            "Tumbuka" -> "Ivyo Mungatemwa"
            else -> "Recommended Music"
        }
    }
    val popularArtistsTitle = remember(selectedLanguage) {
        when (selectedLanguage) {
            "Chichewa" -> "Oimba Otchuka"
            "Tumbuka" -> "Bakwimba Bakutchuka"
            else -> "Popular Artists"
        }
    }
    val newReleasesTitle = remember(selectedLanguage) {
        when (selectedLanguage) {
            "Chichewa" -> "Nyimbo Zatsopano"
            "Tumbuka" -> "Sumu Zasono"
            else -> "New Releases"
        }
    }

    var quickSearchQuery by remember { mutableStateOf("") }
    var showAddHomePostDialog by remember { mutableStateOf(false) }
    var selectedArticleForReading by remember { mutableStateOf<NewsArticle?>(null) }
    var selectedSongForMenu by remember { mutableStateOf<Song?>(null) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var showVipUpgradeDialog by remember { mutableStateOf(false) }

    val categories = remember {
        listOf("All", "Afro-Pop", "Hip-Hop", "Amapiano", "Gospel", "Dancehall", "Reggae", "Traditional", "Acoustic")
    }

    val filteredSongs = remember(songs, selectedCategory, quickSearchQuery) {
        val q = quickSearchQuery.trim()
        songs.filter { song ->
            val matchesCategory = selectedCategory == "All" ||
                song.genre.equals(selectedCategory, ignoreCase = true) ||
                song.tags.any { tag -> tag.contains(selectedCategory, ignoreCase = true) }
            val matchesQuery = q.isEmpty() ||
                song.title.contains(q, ignoreCase = true) ||
                song.artistName.contains(q, ignoreCase = true) ||
                song.genre.contains(q, ignoreCase = true)
            matchesCategory && matchesQuery
        }
    }

    val trendingSongs = remember(filteredSongs) {
        filteredSongs.sortedByDescending { it.playsCount }.take(10)
    }

    val recommendedSongs = remember(filteredSongs) {
        filteredSongs.sortedByDescending { it.likesCount }.take(6)
    }

    val newReleases = remember(filteredSongs) {
        filteredSongs.sortedByDescending { it.createdAt }.take(10)
    }

    val discoverAdCampaign = remember(activeAds, adConfig, listenerSettings) {
        if (!adConfig.isAdsEnabled || listenerSettings.isVipSubscriptionActive) null
        else activeAds.firstOrNull { it.placement == AdPlacement.DISCOVER_BANNER && it.isActive }
            ?: activeAds.firstOrNull { it.isActive }
    }

    LaunchedEffect(discoverAdCampaign) {
        discoverAdCampaign?.let { viewModel.recordAdImpression(it.id) }
    }

    PullToRefreshBox(
        isRefreshing = isFeedRefreshing,
        onRefresh = { viewModel.refreshMusicFeed() },
        state = pullToRefreshState,
        indicator = {
            PullToRefreshDefaults.Indicator(
                modifier = Modifier.align(Alignment.TopCenter),
                isRefreshing = isFeedRefreshing,
                state = pullToRefreshState,
                containerColor = cardColor,
                color = ZestBluePrimary
            )
        },
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .statusBarsPadding()
            .testTag("home_pull_to_refresh")
    ) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentPadding = PaddingValues(bottom = 140.dp)
    ) {
        // ====================================================================
        // 1. SPOTIFY/AUDIOMACK DARK HEADER WITH OFFICIAL ZEST MEDIA BRANDING
        // ====================================================================
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                if (isDarkTheme) ZestBlueDeep.copy(alpha = 0.65f) else ZestBluePrimary.copy(alpha = 0.14f),
                                bgColor
                            )
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            ZestHeaderBrandLockup(subtitle = localizedBrandSub)
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = when {
                                    isOwner -> ZestCyan.copy(alpha = 0.18f)
                                    listenerSettings.isVipSubscriptionActive -> ZestGreen.copy(alpha = 0.18f)
                                    else -> ZestBluePrimary.copy(alpha = 0.2f)
                                },
                                border = BorderStroke(
                                    0.8.dp,
                                    when {
                                        isOwner -> ZestCyan.copy(alpha = 0.55f)
                                        listenerSettings.isVipSubscriptionActive -> ZestGreen.copy(alpha = 0.55f)
                                        else -> ZestBluePrimary.copy(alpha = 0.55f)
                                    }
                                ),
                                modifier = Modifier
                                    .testTag("home_vip_pill")
                                    .clickable {
                                        when {
                                            isOwner -> viewModel.navigateTo(Screen.PlatformRevenue)
                                            listenerSettings.isVipSubscriptionActive -> viewModel.navigateTo(Screen.Settings)
                                            currentUser == null -> viewModel.navigateTo(Screen.Login)
                                            else -> showVipUpgradeDialog = true
                                        }
                                    }
                            ) {
                                Text(
                                    text = when {
                                        isOwner -> "Revenue"
                                        listenerSettings.isVipSubscriptionActive -> "VIP"
                                        else -> "Get VIP +"
                                    },
                                    color = when {
                                        isOwner -> ZestCyan
                                        listenerSettings.isVipSubscriptionActive -> ZestGreen
                                        else -> primaryTextColor
                                    },
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    maxLines = 1
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val isArtistOrAdmin = currentUser?.isArtist == true || isOwner
                            if (isArtistOrAdmin) {
                                IconButton(
                                    onClick = { viewModel.navigateTo(Screen.UploadMusic) },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Upload,
                                        contentDescription = "Upload Music",
                                        tint = primaryTextColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            if (isOwner) {
                                IconButton(
                                    onClick = { viewModel.navigateTo(Screen.AdminDashboard) },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AdminPanelSettings,
                                        contentDescription = "Admin Dashboard",
                                        tint = ZestCyan,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = { showNotificationsDialog = true },
                                modifier = Modifier
                                    .size(38.dp)
                                    .testTag("home_notifications_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (unreadNotificationsCount > 0) {
                                            Badge(containerColor = ZestBluePrimary) {
                                                Text(
                                                    text = if (unreadNotificationsCount > 9) "9+" else unreadNotificationsCount.toString(),
                                                    color = ZestWhite,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Notifications,
                                        contentDescription = "Notifications",
                                        tint = if (unreadNotificationsCount > 0) ZestCyan else secondaryTextColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = { viewModel.navigateTo(Screen.Settings) },
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "Settings",
                                    tint = secondaryTextColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            IconButton(
                                onClick = { viewModel.navigateTo(Screen.Profile) },
                                modifier = Modifier.size(38.dp)
                            ) {
                                ArtistAvatar(
                                    name = currentUser?.fullName ?: "Z",
                                    avatarUrl = currentUser?.avatarUrl,
                                    size = 30.dp,
                                    borderColor = ZestBluePrimary
                                )
                            }
                        }
                    }

                    // Discover Search Bar
                    Surface(
                        color = cardColor,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.8.dp, borderColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("discover_search_bar")
                    ) {
                        OutlinedTextField(
                            value = quickSearchQuery,
                            onValueChange = { quickSearchQuery = it },
                            placeholder = {
                                Text(
                                    text = "Search songs, artists, albums, or genres",
                                    color = secondaryTextColor,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Search",
                                    tint = ZestBluePrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            trailingIcon = {
                                if (quickSearchQuery.isNotEmpty()) {
                                    IconButton(onClick = { quickSearchQuery = "" }) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Clear Search",
                                            tint = secondaryTextColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else {
                                    IconButton(onClick = { viewModel.navigateTo(Screen.Search) }) {
                                        Icon(
                                            imageVector = Icons.Default.Tune,
                                            contentDescription = "Advanced Search",
                                            tint = secondaryTextColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ZestBluePrimary,
                                unfocusedBorderColor = Color.Transparent,
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedTextColor = primaryTextColor,
                                unfocusedTextColor = primaryTextColor
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // ====================================================================
        // 2. MUSIC GENRES HORIZONTAL PILLS
        // ====================================================================
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(categories) { category ->
                    val isSelected = category.equals(selectedCategory, ignoreCase = true)
                    Surface(
                        color = if (isSelected) ZestBluePrimary else ZestCharcoalCard,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(
                            width = 0.8.dp,
                            color = if (isSelected) ZestBluePrimary else ZestBorderSubtle
                        ),
                        modifier = Modifier.clickable { viewModel.selectCategory(category) }
                    ) {
                        Text(
                            text = category,
                            color = if (isSelected) ZestWhite else ZestTextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        // ====================================================================
        // 3. SUBTLE DISMISSIBLE CREATOR PRO BANNER (NO EMOJIS)
        // ====================================================================
        if (!isBannerDismissed) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ZestCharcoalCard,
                    border = BorderStroke(0.8.dp, ZestBluePrimary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clickable {
                            if (isOwner) viewModel.navigateTo(Screen.PlatformRevenue)
                            else viewModel.navigateTo(Screen.CreatorEarnings())
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = null,
                                tint = ZestBluePrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Get paid, get verified & grow your listeners on Zest Media Pro",
                                color = ZestWhite,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = { viewModel.dismissPromoBanner() },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss",
                                tint = ZestTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // ====================================================================
        // 4. TRENDING SONGS & ALBUMS (HORIZONTAL SCROLLING CARDS)
        // ====================================================================
        item {
            Column(modifier = Modifier.padding(top = 10.dp, bottom = 6.dp)) {
                SectionHeaderRow(
                    title = trendingTitle,
                    actionText = "Charts",
                    onActionClick = { viewModel.navigateTo(Screen.Charts) }
                )

                if (trendingSongs.isEmpty()) {
                    Text(
                        text = "No matching tracks found.",
                        color = secondaryTextColor,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(trendingSongs, key = { "trend_${it.id}" }) { song ->
                            HorizontalMusicCard(
                                song = song,
                                isPlayingCurrent = currentSong?.id == song.id && isPlaying,
                                onPlay = { viewModel.playSong(song, trendingSongs) },
                                onMenuClick = { selectedSongForMenu = song }
                            )
                        }
                    }
                }
            }
        }

        // ====================================================================
        // 4B. RECENTLY PLAYED (LOCALLY CACHED IN ROOM FOR OFFLINE ACCESS)
        // ====================================================================
        if (recentlyPlayedSongs.isNotEmpty()) {
            item {
                Column(modifier = Modifier.padding(top = 8.dp, bottom = 6.dp)) {
                    SectionHeaderRow(
                        title = "Recently Played",
                        actionText = "Library",
                        onActionClick = { viewModel.navigateTo(Screen.Library) }
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.testTag("home_recently_played_row")
                    ) {
                        items(recentlyPlayedSongs.take(10), key = { "recent_${it.id}" }) { song ->
                            HorizontalMusicCard(
                                song = song,
                                isPlayingCurrent = currentSong?.id == song.id && isPlaying,
                                onPlay = { viewModel.playSong(song, recentlyPlayedSongs) },
                                onMenuClick = { selectedSongForMenu = song }
                            )
                        }
                    }
                }
            }
        }

        // ====================================================================
        // 5. RECOMMENDED MUSIC (SPOTIFY-STYLE CLEAN ROWS)
        // ====================================================================
        item {
            Column(modifier = Modifier.padding(top = 12.dp, bottom = 6.dp)) {
                SectionHeaderRow(
                    title = recommendedTitle,
                    actionText = "Explore",
                    onActionClick = { viewModel.navigateTo(Screen.Search) }
                )

                recommendedSongs.take(4).forEach { song ->
                    val isCurrent = currentSong?.id == song.id
                    val isLiked = likedSongIds.contains(song.id) || song.isLiked
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.playSong(song, recommendedSongs) }
                            .background(if (isCurrent) ZestCharcoalCard else Color.Transparent)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CoverArtwork(
                            title = song.title,
                            coverUrl = song.coverUrl,
                            size = 52.dp,
                            cornerRadius = 6.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.title,
                                color = if (isCurrent) ZestCyan else ZestWhite,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${song.artistName} • ${song.genre}",
                                color = ZestTextSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = { viewModel.toggleLike(song) },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = "Like",
                                tint = if (isLiked) ZestBluePrimary else ZestTextSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        IconButton(
                            onClick = { selectedSongForMenu = song },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Options",
                                tint = ZestTextSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }

        // ====================================================================
        // 6. POPULAR ARTISTS (HORIZONTAL CIRCULAR CARDS WITH FOLLOW / FOLLOWING)
        // ====================================================================
        item {
            Column(modifier = Modifier.padding(top = 12.dp, bottom = 6.dp)) {
                SectionHeaderRow(
                    title = popularArtistsTitle,
                    actionText = "See All",
                    onActionClick = { viewModel.navigateTo(Screen.Search) }
                )

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(artists, key = { it.id }) { artist ->
                        val isFollowing = followedArtistIds.contains(artist.id)

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ZestCharcoalCard,
                            border = BorderStroke(0.8.dp, ZestBorderSubtle),
                            modifier = Modifier
                                .width(126.dp)
                                .clickable { viewModel.navigateTo(Screen.ArtistDetail(artist.id)) }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                ArtistAvatar(
                                    name = artist.artistName,
                                    avatarUrl = artist.avatarUrl,
                                    size = 68.dp,
                                    borderColor = if (artist.verified) ZestBluePrimary else ZestBorderSubtle
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = artist.artistName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = ZestWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (artist.verified) {
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Icon(
                                            imageVector = Icons.Default.Verified,
                                            contentDescription = "Verified",
                                            tint = ZestBluePrimary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = "%,d followers".format(artist.followersCount),
                                    color = ZestTextSecondary,
                                    fontSize = 10.sp,
                                    maxLines = 1
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                Surface(
                                    color = if (isFollowing) Color.Transparent else ZestBluePrimary,
                                    shape = RoundedCornerShape(16.dp),
                                    border = if (isFollowing) BorderStroke(1.dp, ZestBorderSubtle) else null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.toggleFollowArtist(artist.id) }
                                ) {
                                    Text(
                                        text = if (isFollowing) "Following" else "Follow",
                                        color = if (isFollowing) ZestTextSecondary else ZestWhite,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(vertical = 5.dp),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ====================================================================
        // 7. NEW RELEASES (HORIZONTAL SCROLLING MUSIC CARDS)
        // ====================================================================
        if (newReleases.isNotEmpty()) {
            item {
                Column(modifier = Modifier.padding(top = 14.dp, bottom = 6.dp)) {
                    SectionHeaderRow(
                        title = newReleasesTitle,
                        actionText = "Feed",
                        onActionClick = { viewModel.navigateTo(Screen.Feed) }
                    )

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(newReleases, key = { "new_${it.id}" }) { song ->
                            HorizontalMusicCard(
                                song = song,
                                isPlayingCurrent = currentSong?.id == song.id && isPlaying,
                                onPlay = { viewModel.playSong(song, newReleases) },
                                onMenuClick = { selectedSongForMenu = song }
                            )
                        }
                    }
                }
            }
        }

        // ====================================================================
        // 8. TOP 5 MALAWI CHARTS SNAPSHOT (CLEAN NUMBERED ROWS, NO EMOJIS)
        // ====================================================================
        item {
            SectionHeaderRow(
                title = "Top Charts Malawi",
                actionText = "Full Chart",
                onActionClick = { viewModel.navigateTo(Screen.Charts) },
                modifier = Modifier.padding(top = 12.dp)
            )
        }

        itemsIndexed(trendingSongs.take(5), key = { _, song -> "chart_${song.id}" }) { index, song ->
            val rank = index + 1
            val isCurrent = currentSong?.id == song.id
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { viewModel.playSong(song, trendingSongs) }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$rank",
                    color = if (rank <= 3) ZestBluePrimary else ZestTextSecondary,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    modifier = Modifier.width(26.dp)
                )
                CoverArtwork(
                    title = song.title,
                    coverUrl = song.coverUrl,
                    size = 46.dp,
                    cornerRadius = 6.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        color = if (isCurrent) ZestCyan else ZestWhite,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${song.artistName} • %,d plays".format(song.playsCount),
                        color = ZestTextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = {
                        if (isCurrent) viewModel.togglePlayPause() else viewModel.playSong(song, trendingSongs)
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = if (isCurrent && isPlaying) Icons.Default.PauseCircle else Icons.Default.PlayCircleOutline,
                        contentDescription = "Play",
                        tint = if (isCurrent) ZestBluePrimary else ZestWhite,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        // ====================================================================
        // 9. CLEAN SPONSORED PARTNER PLACEMENT
        // ====================================================================
        item {
            discoverAdCampaign?.let { ad ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ZestCharcoalCard,
                    border = BorderStroke(0.8.dp, ZestBorderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .clickable { viewModel.recordAdClick(ad.id) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                color = ZestBluePrimary.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Campaign,
                                        contentDescription = null,
                                        tint = ZestBluePrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "SPONSORED • ${ad.title}",
                                    color = ZestCyan,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = ad.description,
                                    color = ZestTextSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { viewModel.recordAdClick(ad.id) },
                            colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary),
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text(ad.actionLabel, color = ZestWhite, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // ====================================================================
        // 10. NEWS & UPDATES (NO EMOJIS)
        // ====================================================================
        if (newsArticles.isNotEmpty() || isOwner) {
            item {
                Column(modifier = Modifier.padding(top = 6.dp, bottom = 12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Updates & Broadcasts",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = ZestWhite
                        )
                        if (isOwner) {
                            TextButton(onClick = { showAddHomePostDialog = true }) {
                                Text("+ Add Post", fontSize = 12.sp, color = ZestBluePrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(newsArticles) { article ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ZestCharcoalCard,
                                border = BorderStroke(0.8.dp, ZestBorderSubtle),
                                modifier = Modifier
                                    .width(240.dp)
                                    .clickable { selectedArticleForReading = article }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Surface(
                                        color = if (article.isLiveNews) ZestRed.copy(alpha = 0.2f) else ZestBluePrimary.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = if (article.isLiveNews) "LIVE" else "SPONSORED",
                                            color = if (article.isLiveNews) ZestRed else ZestCyan,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = article.title,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = ZestWhite,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = article.summary,
                                        fontSize = 11.sp,
                                        color = ZestTextSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }

    // ====================================================================
    // PRESERVED DIALOGS (WITH CLEAN DARK & BLUE DESIGN, ZERO EMOJIS)
    // ====================================================================
    if (selectedSongForMenu != null) {
        val song = selectedSongForMenu!!
        val isLiked = likedSongIds.contains(song.id) || song.isLiked
        AlertDialog(
            onDismissRequest = { selectedSongForMenu = null },
            containerColor = ZestCharcoalCard,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CoverArtwork(title = song.title, coverUrl = song.coverUrl, size = 40.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(song.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ZestWhite)
                        Text(song.artistName, fontSize = 11.sp, color = ZestCyan)
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            viewModel.playSong(song)
                            selectedSongForMenu = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.PlayArrow, null, tint = ZestBluePrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Play Track", color = ZestWhite)
                    }
                    TextButton(
                        onClick = {
                            viewModel.toggleLike(song)
                            selectedSongForMenu = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null, tint = if (isLiked) ZestBluePrimary else ZestWhite)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isLiked) "Unlike Song" else "Like Song", color = ZestWhite)
                    }
                    TextButton(
                        onClick = {
                            viewModel.downloadSong(song)
                            selectedSongForMenu = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Download, null, tint = ZestCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (song.isOfflineDownloaded) "Downloaded Offline" else "Download Offline", color = ZestWhite)
                    }
                    TextButton(
                        onClick = {
                            viewModel.showToast("Shared ${song.title}")
                            selectedSongForMenu = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Share, null, tint = ZestTextSecondary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Share Song", color = ZestWhite)
                    }
                    if (song.artistId.isNotBlank()) {
                        TextButton(
                            onClick = {
                                viewModel.navigateTo(Screen.ArtistDetail(song.artistId))
                                selectedSongForMenu = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Person, null, tint = ZestBluePrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("View Artist Profile", color = ZestWhite)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedSongForMenu = null }) {
                    Text("Close", color = ZestCyan)
                }
            }
        )
    }

    if (showVipUpgradeDialog) {
        VerificationSubscriptionDialog(
            viewModel = viewModel,
            onDismiss = { showVipUpgradeDialog = false },
            purpose = "VIP_PASS",
            amountMwk = 2500,
            dialogTitle = "Zest VIP Ad-Free Pass",
            subtitleText = "Pay MK 2,500 via PayChangu (Airtel Money, TNM Mpamba, or Card) to remove all ads.",
            verifyButtonLabel = "Verify Payment & Activate VIP"
        )
    }

    if (showNotificationsDialog) {
        AlertDialog(
            onDismissRequest = { showNotificationsDialog = false },
            containerColor = cardColor,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Notifications, contentDescription = null, tint = ZestBluePrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Notifications", fontWeight = FontWeight.Bold, color = primaryTextColor)
                    }
                    if (unreadNotificationsCount > 0) {
                        Text("$unreadNotificationsCount unread", fontSize = 11.sp, color = ZestCyan, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            text = {
                if (userNotifications.isEmpty()) {
                    Text(
                        text = if (currentUser == null) "Sign in to receive track approval, verification, and payout notifications."
                        else "No notifications yet. Admin decisions and royalty payout alerts appear here.",
                        fontSize = 13.sp,
                        color = secondaryTextColor
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 340.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        userNotifications.forEach { notif ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (notif.isRead) bgColor.copy(alpha = 0.55f) else ZestBluePrimary.copy(alpha = 0.14f),
                                border = BorderStroke(0.8.dp, if (notif.isRead) borderColor else ZestBluePrimary.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.markNotificationRead(notif.id) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (!notif.isRead) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 5.dp)
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(ZestBluePrimary)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = notif.title,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = primaryTextColor
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = notif.message,
                                            fontSize = 11.sp,
                                            color = secondaryTextColor,
                                            lineHeight = 15.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showNotificationsDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary)
                ) {
                    Text("Close", fontWeight = FontWeight.Bold, color = ZestWhite)
                }
            }
        )
    }

    if (selectedArticleForReading != null) {
        val article = selectedArticleForReading!!
        AlertDialog(
            onDismissRequest = { selectedArticleForReading = null },
            containerColor = ZestCharcoalCard,
            title = {
                Column {
                    Surface(
                        color = if (article.isLiveNews) ZestRed.copy(alpha = 0.2f) else ZestBluePrimary.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = if (article.isLiveNews) "LIVE BROADCAST" else "OFFICIAL SPONSOR",
                            color = if (article.isLiveNews) ZestRed else ZestCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(article.title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ZestWhite)
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("By ${article.author} • ${article.date}", fontSize = 11.sp, color = ZestTextTertiary)
                    Text(article.content, fontSize = 13.sp, color = ZestTextSecondary, lineHeight = 20.sp)
                }
            },
            confirmButton = {
                Button(
                    onClick = { selectedArticleForReading = null },
                    colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary)
                ) {
                    Text("Close")
                }
            }
        )
    }

    if (showAddHomePostDialog) {
        var postTitle by remember { mutableStateOf("") }
        var postSummary by remember { mutableStateOf("") }
        var postContent by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddHomePostDialog = false },
            containerColor = ZestCharcoalCard,
            title = { Text("Publish Update", fontWeight = FontWeight.Bold, color = ZestWhite) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = postTitle,
                        onValueChange = { postTitle = it },
                        label = { Text("Title / Headline") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = postSummary,
                        onValueChange = { postSummary = it },
                        label = { Text("Short Summary") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = postContent,
                        onValueChange = { postContent = it },
                        label = { Text("Full Content") },
                        modifier = Modifier.fillMaxWidth().height(90.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (postTitle.isNotBlank()) {
                            viewModel.publishHomeFeedItem(
                                title = postTitle.trim(),
                                summary = postSummary.trim(),
                                content = postContent.trim(),
                                category = "Live News",
                                isLiveNews = true
                            )
                            showAddHomePostDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary)
                ) {
                    Text("Publish", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddHomePostDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    actionText: String,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = MaterialTheme.colorScheme.onBackground,
            letterSpacing = (-0.2).sp
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onActionClick)
                .padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            Text(
                text = actionText,
                color = ZestCyan,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.width(3.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = actionText,
                tint = ZestCyan,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun HorizontalMusicCard(
    song: Song,
    isPlayingCurrent: Boolean,
    onPlay: () -> Unit,
    onMenuClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(146.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onPlay)
    ) {
        Box {
            CoverArtwork(
                title = song.title,
                coverUrl = song.coverUrl,
                size = 146.dp,
                cornerRadius = 10.dp
            )
            Surface(
                color = if (isPlayingCurrent) ZestBluePrimary else ZestBlack.copy(alpha = 0.72f),
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPlayingCurrent) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Play",
                        tint = ZestWhite,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            IconButton(
                onClick = onMenuClick,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp)
                    .size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "More",
                    tint = ZestWhite,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(7.dp))
        Text(
            text = song.title,
            color = if (isPlayingCurrent) ZestCyan else MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = song.artistName,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
