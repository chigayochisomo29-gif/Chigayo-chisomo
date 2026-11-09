package com.example.ui.screens

import androidx.compose.animation.*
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
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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

@Composable
fun HomeScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    val songs by viewModel.approvedSongs.collectAsState()
    val artists by viewModel.artists.collectAsState()
    val newsArticles by viewModel.newsArticles.collectAsState()
    val isDark by viewModel.isDarkTheme.collectAsState()
    val likedSongIds by viewModel.likedSongIds.collectAsState()
    val followedArtistIds by viewModel.followedArtistIds.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val isOwner = viewModel.isPlatformOwner(currentUser)
    val currentSong by viewModel.currentSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val isBannerDismissed by viewModel.isBannerDismissed.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val activeAds by viewModel.activeAds.collectAsState()

    var showAddHomePostDialog by remember { mutableStateOf(false) }
    var selectedArticleForReading by remember { mutableStateOf<NewsArticle?>(null) }
    var selectedSongForMenu by remember { mutableStateOf<Song?>(null) }
    var showGiftRewardDialog by remember { mutableStateOf(false) }

    // Categories matching Audiomack Discover navigation
    val categories = remember {
        listOf("All", "Afro-Pop", "Hip-Hop", "Amapiano", "Dancehall", "Reggae", "Gospel", "Acoustic")
    }

    // Filter songs by selected category
    val filteredSongs = remember(songs, selectedCategory) {
        if (selectedCategory == "All") songs
        else songs.filter { it.genre.equals(selectedCategory, ignoreCase = true) || it.tags.any { tag -> tag.contains(selectedCategory, ignoreCase = true) } }
    }

    val top10Hits = remember(songs) {
        songs.sortedByDescending { it.playsCount }.take(10)
    }

    val findSomethingNewSongs = remember(songs) {
        songs.shuffled().take(4)
    }

    val newReleases = remember(songs) {
        songs.sortedByDescending { it.createdAt }.take(8)
    }

    val discoverAdCampaign = remember(activeAds) {
        activeAds.firstOrNull { it.placement == AdPlacement.DISCOVER_BANNER && it.isActive }
            ?: activeAds.firstOrNull { it.isActive }
    }

    LaunchedEffect(discoverAdCampaign) {
        discoverAdCampaign?.let { viewModel.recordAdImpression(it.id) }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("home_screen"),
        contentPadding = PaddingValues(bottom = 120.dp)
    ) {
        // ====================================================================
        // 1. TOP HEADER (AUDIOMACK-STYLE WITH ZEST BRANDING)
        // Waveform Logo + "Get Plus +" Pill + Action Icons (Gift, Upload, Bell, Settings)
        // ====================================================================
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left: Zest Waveform Logo + Get Plus+ Pill
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Stylized Audiomack-like Audio Waveform Brand Icon
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = "Zest Media",
                        tint = ZestOrange,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))

                    // "Get Plus +" Pill Button
                    Surface(
                        color = Color(0xFF1E293B),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, ZestOrange.copy(alpha = 0.5f)),
                        modifier = Modifier.clickable {
                            if (isOwner) {
                                viewModel.navigateTo(Screen.PlatformRevenue)
                            } else {
                                viewModel.navigateTo(Screen.CreatorEarnings())
                            }
                        }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (isOwner) "Admin Revenue ★" else "Get Plus +",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Right Action Icons (Gift, Upload, Notifications, Settings)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Gift Icon with notification dot
                    Box(modifier = Modifier.padding(end = 4.dp)) {
                        IconButton(onClick = { showGiftRewardDialog = true }) {
                            Icon(
                                imageVector = Icons.Default.CardGiftcard,
                                contentDescription = "Daily Reward",
                                tint = ZestAmber,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Surface(
                            color = ZestOrange,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(8.dp)
                                .align(Alignment.TopEnd)
                        ) {}
                    }

                    // Upload Music Icon (Artist/Admin)
                    val isArtistOrAdmin = currentUser?.isArtist == true || isOwner
                    if (isArtistOrAdmin) {
                        IconButton(onClick = { viewModel.navigateTo(Screen.UploadMusic) }) {
                            Icon(
                                imageVector = Icons.Default.Upload,
                                contentDescription = "Upload Music",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // Notification Bell
                    IconButton(onClick = { viewModel.showToast("No new notifications") }) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = "Notifications",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    // Settings Gear Icon
                    IconButton(onClick = { viewModel.navigateTo(Screen.Settings) }) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // ====================================================================
        // 2. DISMISSIBLE TOP PROMO BANNER (MATCHING SCREENSHOT)
        // "★ Get paid, get verified & reach more listeners with Zest Media Pro 🚀  [X]"
        // ====================================================================
        if (!isBannerDismissed) {
            item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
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
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = ZestAmber,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Get paid, get verified & reach more listeners with Zest Media Pro 🚀",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = { viewModel.dismissPromoBanner() },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss",
                                tint = Color.LightGray,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // ====================================================================
        // 3. HORIZONTAL CATEGORY PILL CHIPS
        // All, Afro-Pop, Hip-Hop, Amapiano, Dancehall, Reggae, Gospel...
        // ====================================================================
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(categories) { category ->
                    val isSelected = category.equals(selectedCategory, ignoreCase = true)
                    Surface(
                        color = if (isSelected) ZestOrange else Color(0xFF1E293B),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) ZestOrange else Color(0xFF334155)
                        ),
                        modifier = Modifier.clickable { viewModel.selectCategory(category) }
                    ) {
                        Text(
                            text = category,
                            color = if (isSelected) Color.White else Color.LightGray,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        // ====================================================================
        // 4. FIND SOMETHING NEW (AUDIOMACK CAROUSEL SECTION)
        // Matching Screenshot: 4 horizontal items with cover, title, artist, 3 dots
        // ====================================================================
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    // Header with arrow
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.navigateTo(Screen.Search) },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "FIND SOMETHING NEW",
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            letterSpacing = 0.5.sp
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Explore",
                            tint = Color.LightGray,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // 4 Discovery Tracks
                    findSomethingNewSongs.forEach { song ->
                        val isCurrentPlaying = currentSong?.id == song.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                                .clickable { viewModel.playSong(song) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CoverArtwork(
                                title = song.title,
                                coverUrl = song.coverUrl,
                                size = 48.dp,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    color = if (isCurrentPlaying) ZestCyan else Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = song.artistName,
                                    color = Color.LightGray,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            IconButton(onClick = { selectedSongForMenu = song }) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "Options",
                                    tint = Color.LightGray,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Carousel Dots (Matching Screenshot)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Surface(
                            color = ZestOrange,
                            shape = CircleShape,
                            modifier = Modifier.size(6.dp)
                        ) {}
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = Color(0xFF475569),
                            shape = CircleShape,
                            modifier = Modifier.size(6.dp)
                        ) {}
                    }
                }
            }
        }

        // ====================================================================
        // 5. SPONSORED PROMOTIONAL BANNER (CLEAN ADVERTISING SYSTEM)
        // Matching Screenshot (like MEXC / TNM / Airtel banner)
        // ====================================================================
        item {
            discoverAdCampaign?.let { ad ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                    border = BorderStroke(1.dp, Color(0xFF334155)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clickable { viewModel.recordAdClick(ad.id) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                color = ZestBluePrimary,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Campaign,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        color = ZestOrange.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = "SPONSORED",
                                            color = ZestOrange,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = ad.title,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = ad.description,
                                    color = Color.LightGray,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Button(
                            onClick = { viewModel.recordAdClick(ad.id) },
                            colors = ButtonDefaults.buttonColors(containerColor = ZestOrange),
                            shape = RoundedCornerShape(20.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text(ad.actionLabel, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // ====================================================================
        // 6. POPULAR ARTISTS (WITH REAL PERSISTENT FOLLOW / FOLLOWING BUTTONS)
        // ====================================================================
        item {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "POPULAR ARTISTS",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        color = Color.White,
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        text = "See All",
                        color = ZestCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { viewModel.navigateTo(Screen.Search) }
                    )
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(artists) { artist ->
                        val isFollowing = followedArtistIds.contains(artist.id)

                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                            modifier = Modifier
                                .width(120.dp)
                                .clickable { viewModel.navigateTo(Screen.ArtistDetail(artist.id)) }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                // Circular Avatar with gradient
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(ZestBluePrimary, ZestCyan)
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = artist.artistName.take(1).uppercase(),
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 24.sp
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = artist.artistName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (artist.verified) {
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Verified",
                                            tint = ZestCyan,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = "%,d followers".format(artist.followersCount),
                                    color = Color.Gray,
                                    fontSize = 10.sp,
                                    maxLines = 1
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                // Direct Follow / Following Toggle Pill
                                Surface(
                                    color = if (isFollowing) Color(0xFF334155) else ZestOrange,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.toggleFollowArtist(artist.id) }
                                ) {
                                    Text(
                                        text = if (isFollowing) "Following" else "Follow",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(vertical = 4.dp),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ====================================================================
        // 7. TOP 10 HITS MALAWI (OFFICIAL PODIUM RANKING)
        // ====================================================================
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "🔥 TOP 10 MALAWI",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp,
                                color = Color.White,
                                letterSpacing = 0.5.sp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                color = ZestOrange,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = "OFFICIAL",
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "Ranked dynamically by verified stream counts",
                            fontSize = 11.sp,
                            color = Color.LightGray
                        )
                    }

                    if (top10Hits.isNotEmpty()) {
                        Button(
                            onClick = {
                                viewModel.playSong(top10Hits.first(), top10Hits)
                                viewModel.showToast("Playing Top 10 Malawi sequence")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ZestOrange),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Play Top 10", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Top 10 Tracks List
        itemsIndexed(top10Hits) { index, song ->
            val rank = index + 1
            val isLiked = likedSongIds.contains(song.id) || song.isLiked
            val isCurrentPlaying = currentSong?.id == song.id

            val rankBadgeColor = when (rank) {
                1 -> Color(0xFFFFD700) // Gold
                2 -> Color(0xFFC0C0C0) // Silver
                3 -> Color(0xFFCD7F32) // Bronze
                else -> Color(0xFF475569)
            }
            val rankBadgeText = when (rank) {
                1 -> "🥇 #1"
                2 -> "🥈 #2"
                3 -> "🥉 #3"
                else -> "#$rank"
            }

            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 3.dp)
                    .clickable { viewModel.playSong(song, top10Hits) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Rank badge
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = rankBadgeColor.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, rankBadgeColor),
                        modifier = Modifier
                            .width(40.dp)
                            .height(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = rankBadgeText,
                                color = rankBadgeColor,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = if (rank <= 3) 11.sp else 10.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    CoverArtwork(
                        title = song.title,
                        coverUrl = song.coverUrl,
                        size = 42.dp,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = if (isCurrentPlaying) ZestCyan else Color.White
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = song.artistName,
                                color = ZestCyan,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "• %,d plays".format(song.playsCount),
                                color = Color.Gray,
                                fontSize = 10.sp
                            )
                        }
                    }

                    // Like & Play buttons
                    IconButton(
                        onClick = { viewModel.toggleLike(song) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Like",
                            tint = if (isLiked) Color(0xFFEF4444) else Color.LightGray,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            if (isCurrentPlaying) viewModel.togglePlayPause()
                            else viewModel.playSong(song, top10Hits)
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (isCurrentPlaying && isPlaying) Icons.Default.PauseCircle else Icons.Default.PlayCircle,
                            contentDescription = "Play",
                            tint = ZestOrange,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }

        // ====================================================================
        // 8. NEW RELEASES (HORIZONTAL SCROLLING ARTWORK CARDS)
        // ====================================================================
        item {
            Column(modifier = Modifier.padding(vertical = 12.dp)) {
                Text(
                    text = "NEW RELEASES",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    color = Color.White,
                    letterSpacing = 0.5.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(newReleases) { song ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                            modifier = Modifier
                                .width(130.dp)
                                .clickable { viewModel.playSong(song) }
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                CoverArtwork(
                                    title = song.title,
                                    coverUrl = song.coverUrl,
                                    size = 114.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(114.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = song.title,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = song.artistName,
                                    color = Color.LightGray,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // ====================================================================
        // 9. LIVE NEWS & SPONSOR UPDATES
        // ====================================================================
        if (newsArticles.isNotEmpty() || isOwner) {
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "UPDATES & SPONSORS",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            color = Color.White,
                            letterSpacing = 0.5.sp
                        )

                        if (isOwner) {
                            TextButton(onClick = { showAddHomePostDialog = true }) {
                                Text("+ Add Post", fontSize = 11.sp, color = ZestOrange, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(newsArticles) { article ->
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                                modifier = Modifier
                                    .width(240.dp)
                                    .clickable { selectedArticleForReading = article }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Surface(
                                        color = if (article.isLiveNews) Color(0xFFEF4444) else ZestAmber,
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = if (article.isLiveNews) "🔴 LIVE" else "⭐ SPONSOR",
                                            color = Color.White,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = article.title,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = article.summary,
                                        fontSize = 10.sp,
                                        color = Color.LightGray,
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

    // ====================================================================
    // DIALOGS & POPUPS
    // ====================================================================

    // Song 3-Dots Options Menu
    if (selectedSongForMenu != null) {
        val song = selectedSongForMenu!!
        val isLiked = likedSongIds.contains(song.id) || song.isLiked
        AlertDialog(
            onDismissRequest = { selectedSongForMenu = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CoverArtwork(title = song.title, coverUrl = song.coverUrl, size = 40.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(song.title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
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
                        Icon(Icons.Default.PlayArrow, null, tint = ZestOrange)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Play Track", color = Color.White)
                    }

                    TextButton(
                        onClick = {
                            viewModel.toggleLike(song)
                            selectedSongForMenu = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null, tint = if (isLiked) Color.Red else Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isLiked) "Unlike Song" else "Like Song", color = Color.White)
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
                        Text(if (song.isOfflineDownloaded) "Downloaded Offline" else "Download Offline", color = Color.White)
                    }

                    TextButton(
                        onClick = {
                            viewModel.showToast("Shared ${song.title} to WhatsApp / Messages")
                            selectedSongForMenu = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Share, null, tint = Color.LightGray)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Share Song", color = Color.White)
                    }

                    if (song.artistId.isNotBlank()) {
                        TextButton(
                            onClick = {
                                viewModel.navigateTo(Screen.ArtistDetail(song.artistId))
                                selectedSongForMenu = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Person, null, tint = ZestOrange)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("View Artist Profile", color = Color.White)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedSongForMenu = null }) {
                    Text("Close")
                }
            }
        )
    }

    // Daily Gift Reward Dialog
    if (showGiftRewardDialog) {
        AlertDialog(
            onDismissRequest = { showGiftRewardDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = ZestAmber)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Zest Daily Bonus 🎁", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Text(
                    "You've claimed your daily stream boost! Enjoy ad-free listening credits and support local Malawian artists with every stream.",
                    fontSize = 13.sp,
                    color = Color.LightGray
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.showToast("Claimed 50 Zest Stream Credits!")
                        showGiftRewardDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ZestOrange)
                ) {
                    Text("Claim Credits", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // Article Reader Dialog
    if (selectedArticleForReading != null) {
        val article = selectedArticleForReading!!
        AlertDialog(
            onDismissRequest = { selectedArticleForReading = null },
            title = {
                Column {
                    Surface(
                        color = if (article.isLiveNews) Color(0xFFEF4444) else ZestAmber,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = if (article.isLiveNews) "🔴 LIVE BROADCAST" else "⭐ OFFICIAL SPONSOR",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(article.title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("By ${article.author} • ${article.date}", fontSize = 11.sp, color = Color.Gray)
                    Text(article.content, fontSize = 13.sp, color = Color.White, lineHeight = 20.sp)
                }
            },
            confirmButton = {
                Button(onClick = { selectedArticleForReading = null }) {
                    Text("Close")
                }
            }
        )
    }

    // Admin Quick-Publish Live News & Sponsor News Dialog
    if (showAddHomePostDialog) {
        var postTitle by remember { mutableStateOf("") }
        var postSummary by remember { mutableStateOf("") }
        var postContent by remember { mutableStateOf("") }
        var postType by remember { mutableStateOf("Live News") }
        var sponsorName by remember { mutableStateOf("") }
        var actionLabel by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddHomePostDialog = false },
            title = { Text("Publish to Home Feed", fontWeight = FontWeight.Bold) },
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
                        label = { Text("Full Announcement Content") },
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
                                category = postType,
                                isLiveNews = postType == "Live News",
                                isSponsored = postType == "Sponsor News",
                                sponsorName = if (postType == "Sponsor News") sponsorName.trim().ifBlank { "Official Sponsor" } else null,
                                sponsorActionLabel = actionLabel.trim().ifBlank { null }
                            )
                            showAddHomePostDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ZestOrange)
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
