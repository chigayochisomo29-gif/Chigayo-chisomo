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
    val currentUser by viewModel.currentUser.collectAsState()
    val isOwner = viewModel.isPlatformOwner(currentUser)
    val currentSong by viewModel.currentSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()

    var showAddHomePostDialog by remember { mutableStateOf(false) }
    var selectedArticleForReading by remember { mutableStateOf<NewsArticle?>(null) }

    val top10Hits = remember(songs) {
        songs.sortedByDescending { it.playsCount }.take(10)
    }
    val remainingSongs = remember(songs, top10Hits) {
        songs.filterNot { s -> top10Hits.any { it.id == s.id } }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("home_screen"),
        contentPadding = PaddingValues(bottom = 120.dp)
    ) {
        // Top Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ZestBrandLogo(size = 38.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Zest Media",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 20.sp,
                            letterSpacing = 0.5.sp
                        )
                        Text(
                            text = "Made in Malawi. Heard Everywhere.",
                            color = ZestCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    val isArtistOrAdmin = currentUser?.isArtist == true || isOwner
                    if (isArtistOrAdmin) {
                        Button(
                            onClick = { viewModel.navigateTo(Screen.UploadMusic) },
                            colors = ButtonDefaults.buttonColors(containerColor = ZestOrange),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .height(34.dp)
                                .testTag("home_upload_button")
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Upload", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }

                    // Theme Toggle
                    IconButton(onClick = { viewModel.toggleTheme() }) {
                        Icon(
                            imageVector = if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Toggle Theme",
                            tint = if (isDark) ZestAmber else ZestBluePrimary
                        )
                    }

                    // Search shortcut
                    IconButton(onClick = { viewModel.navigateTo(Screen.Search) }) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }

        // Sponsored Ad Banner (AdSense / AdMob)
        item {
            SponsoredAdBannerCard(
                viewModel = viewModel,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
        }

        // Live News & Brand Sponsorships Carousel (Home Feed)
        if (newsArticles.isNotEmpty() || isOwner) {
            item {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = Color(0xFFEF4444),
                                shape = CircleShape,
                                modifier = Modifier.size(8.dp)
                            ) {}
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Live News & Sponsor Updates",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }

                        if (isOwner) {
                            TextButton(
                                onClick = { showAddHomePostDialog = true },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Default.AddCircle, contentDescription = null, tint = ZestOrange, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("+ Add Post", fontSize = 12.sp, color = ZestOrange, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(newsArticles, key = { it.id }) { article ->
                            val isLive = article.isLiveNews
                            val isSponsor = article.isSponsored

                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = when {
                                        isLive -> Color(0xFFEF4444).copy(alpha = 0.15f)
                                        isSponsor -> ZestAmber.copy(alpha = 0.15f)
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    }
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        isLive -> Color(0xFFEF4444)
                                        isSponsor -> ZestAmber
                                        else -> Color.Transparent
                                    }
                                ),
                                modifier = Modifier
                                    .width(260.dp)
                                    .clickable { selectedArticleForReading = article }
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            color = when {
                                                isLive -> Color(0xFFEF4444)
                                                isSponsor -> ZestAmber
                                                else -> ZestBluePrimary
                                            },
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(
                                                text = when {
                                                    isLive -> "🔴 LIVE NOW"
                                                    isSponsor -> "⭐ SPONSOR"
                                                    else -> article.category.uppercase()
                                                },
                                                color = Color.White,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }

                                        Text(
                                            text = article.date,
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    Text(
                                        text = article.title,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        lineHeight = 17.sp
                                    )

                                    Spacer(modifier = Modifier.height(4.dp))

                                    Text(
                                        text = article.summary,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        lineHeight = 15.sp
                                    )

                                    if (article.sponsorActionLabel != null) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Button(
                                            onClick = {
                                                if (article.sponsorActionUrl != null) {
                                                    viewModel.showToast("Opening: ${article.sponsorActionLabel}")
                                                } else {
                                                    selectedArticleForReading = article
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (isLive) Color(0xFFEF4444) else ZestOrange
                                            ),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                            modifier = Modifier.height(28.dp)
                                        ) {
                                            Text(article.sponsorActionLabel, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Featured Songs Hero Section
        item {
            Column(modifier = Modifier.padding(vertical = 12.dp)) {
                Text(
                    text = "Featured Releases",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                )

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(songs.take(5)) { song ->
                        GlassBox(
                            modifier = Modifier
                                .width(160.dp)
                                .clickable { viewModel.playSong(song) }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                CoverArtwork(
                                    title = song.title,
                                    coverUrl = song.coverUrl,
                                    size = 140.dp,
                                    modifier = Modifier.fillMaxWidth().height(130.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = song.title,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = song.artistName,
                                        color = ZestCyan,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    VerifiedBadge(
                                        isVerified = true,
                                        artistName = song.artistName,
                                        viewModel = viewModel,
                                        size = 14.dp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Trending Malawian Artists
        item {
            Column(modifier = Modifier.padding(vertical = 12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Verified Artists",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                    Text(
                        text = "Subscribe for Badge",
                        color = ZestCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable {
                            viewModel.navigateTo(Screen.Profile)
                        }
                    )
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(artists) { artist ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(90.dp)
                                .clickable { viewModel.navigateTo(Screen.ArtistDetail(artist.id)) }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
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
                                    color = ZestWhite,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 26.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = artist.artistName,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                VerifiedBadge(
                                    isVerified = artist.verified,
                                    artistName = artist.artistName,
                                    viewModel = viewModel,
                                    size = 13.dp
                                )
                            }
                            Text(
                                text = artist.primaryGenre,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        }



        // ====================================================================
        // TOP 10 HITS MALAWI 🇲🇼 (Strictly Ranked by Stream Volume)
        // ====================================================================


        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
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
                                text = "🔥 Top 10 Hits Malawi",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                color = ZestOrange,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = "OFFICIAL",
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "Ranked dynamically by verified stream counts",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (top10Hits.isNotEmpty()) {
                        Button(
                            onClick = {
                                viewModel.playSong(top10Hits.first())
                                viewModel.showToast("Playing #1 Hit: ${top10Hits.first().title}")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ZestOrange),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Play Top 10", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        itemsIndexed(top10Hits) { index, song ->
            val rank = index + 1
            val isLiked = likedSongIds.contains(song.id) || song.isLiked
            val isCurrentPlaying = currentSong?.id == song.id

            // Distinctive styling for Top 3 Podiums
            val rankBadgeColor = when (rank) {
                1 -> Color(0xFFFFD700) // Gold
                2 -> Color(0xFFC0C0C0) // Silver
                3 -> Color(0xFFCD7F32) // Bronze
                else -> ZestBluePrimary.copy(alpha = 0.7f)
            }
            val rankBadgeText = when (rank) {
                1 -> "🥇 #1"
                2 -> "🥈 #2"
                3 -> "🥉 #3"
                else -> "#$rank"
            }

            GlassBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
                    .clickable { viewModel.playSong(song) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        // Rank Position Indicator
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = rankBadgeColor.copy(alpha = if (rank <= 3) 0.25f else 0.15f),
                            border = BorderStroke(
                                1.dp,
                                if (rank <= 3) rankBadgeColor else Color.Transparent
                            ),
                            modifier = Modifier
                                .width(46.dp)
                                .height(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = rankBadgeText,
                                    color = if (rank <= 3) rankBadgeColor else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = if (rank <= 3) 12.sp else 11.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        CoverArtwork(
                            title = song.title,
                            coverUrl = song.coverUrl,
                            size = 46.dp
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = song.title,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (isCurrentPlaying) ZestCyan else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isCurrentPlaying) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    AnimatedAudioWaveIndicator(
                                        isPlaying = isPlaying,
                                        color = ZestCyan,
                                        maxHeight = 13.dp
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = song.artistName,
                                    color = ZestCyan,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                VerifiedBadge(
                                    isVerified = true,
                                    artistName = song.artistName,
                                    viewModel = viewModel,
                                    size = 12.dp
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "•",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 10.sp
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "🔥 %,d streams".format(song.playsCount),
                                    color = if (rank <= 3) ZestOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp,
                                    fontWeight = if (rank <= 3) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { viewModel.toggleLike(song) }) {
                            Icon(
                                imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = "Like",
                                tint = if (isLiked) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(onClick = { viewModel.downloadSong(song) }) {
                            Icon(
                                imageVector = if (song.isOfflineDownloaded) Icons.Default.CloudDone else Icons.Default.CloudDownload,
                                contentDescription = "Download Offline",
                                tint = if (song.isOfflineDownloaded) ZestGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // ====================================================================
        // MORE MALAWIAN TRACKS & FRESH RELEASES
        // ====================================================================
        if (remainingSongs.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "More Malawian Music Releases (${remainingSongs.size})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
            }

            items(remainingSongs) { song ->
                val isLiked = likedSongIds.contains(song.id) || song.isLiked
                val isCurrentPlaying = currentSong?.id == song.id
                GlassBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                        .clickable { viewModel.playSong(song) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            CoverArtwork(
                                title = song.title,
                                coverUrl = song.coverUrl,
                                size = 44.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = song.title,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isCurrentPlaying) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        AnimatedAudioWaveIndicator(
                                            isPlaying = isPlaying,
                                            color = ZestCyan,
                                            maxHeight = 13.dp
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = song.artistName,
                                        color = ZestCyan,
                                        fontSize = 12.sp
                                    )
                                    VerifiedBadge(
                                        isVerified = true,
                                        artistName = song.artistName,
                                        viewModel = viewModel,
                                        size = 12.dp
                                    )
                                    Text(
                                        text = " • %,d plays".format(song.playsCount),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { viewModel.toggleLike(song) }) {
                                Icon(
                                    imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = "Like",
                                    tint = if (isLiked) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            IconButton(onClick = { viewModel.downloadSong(song) }) {
                                Icon(
                                    imageVector = if (song.isOfflineDownloaded) Icons.Default.CloudDone else Icons.Default.CloudDownload,
                                    contentDescription = "Download Offline",
                                    tint = if (song.isOfflineDownloaded) ZestGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Full Article / Broadcast Reader Dialog
    if (selectedArticleForReading != null) {
        val article = selectedArticleForReading!!
        AlertDialog(
            onDismissRequest = { selectedArticleForReading = null },
            title = {
                Column {
                    Surface(
                        color = if (article.isLiveNews) Color(0xFFEF4444) else if (article.isSponsored) ZestAmber else ZestBluePrimary,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = if (article.isLiveNews) "🔴 LIVE BROADCAST" else if (article.isSponsored) "⭐ OFFICIAL SPONSORSHIP" else article.category.uppercase(),
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(article.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Published by: ${article.author} • ${article.date}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = article.content,
                        style = MaterialTheme.typography.bodyMedium,
                        lineHeight = 22.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (article.isSponsored && article.sponsorName != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "🛡️ Verified Safe Brand Partner: ${article.sponsorName}. Family-safe verified advertising compliant.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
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
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Select Post Type:", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Live News", "Sponsor News", "Music Update").forEach { type ->
                            FilterChip(
                                selected = postType == type,
                                onClick = { postType = type },
                                label = { Text(type, fontSize = 11.sp) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = postTitle,
                        onValueChange = { postTitle = it },
                        label = { Text("Title / Headline") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    if (postType == "Sponsor News") {
                        OutlinedTextField(
                            value = sponsorName,
                            onValueChange = { sponsorName = it },
                            label = { Text("Sponsor Name (e.g. TNM, Airtel)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }

                    OutlinedTextField(
                        value = actionLabel,
                        onValueChange = { actionLabel = it },
                        label = { Text("Action Button Label (e.g. Dial *200#, Vote)") },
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
                        label = { Text("Full Announcement / Story Content") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp)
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
                    Text("Publish to Home", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddHomePostDialog = false }) { Text("Cancel") }
            }
        )
    }
}
