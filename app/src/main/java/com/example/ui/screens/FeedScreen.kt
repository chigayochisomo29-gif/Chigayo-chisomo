package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.NewsArticle
import com.example.ui.components.ArtistAvatar
import com.example.ui.components.CoverArtwork
import com.example.ui.theme.*
import com.example.viewmodel.Screen
import com.example.viewmodel.ZestViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    val songs by viewModel.approvedSongs.collectAsState()
    val artists by viewModel.artists.collectAsState()
    val followedArtistIds by viewModel.followedArtistIds.collectAsState()
    val likedSongIds by viewModel.likedSongIds.collectAsState()
    val newsArticles by viewModel.newsArticles.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val currentSong by viewModel.currentSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()

    val isOwner = viewModel.isPlatformOwner(currentUser)
    var selectedTab by remember { mutableStateOf("All") }
    var selectedArticleForReading by remember { mutableStateOf<NewsArticle?>(null) }
    var showAddPostDialog by remember { mutableStateOf(false) }

    val feedSongs = remember(songs, followedArtistIds, selectedTab) {
        val recent = songs.sortedByDescending { it.createdAt }
        if (selectedTab == "Following") {
            recent.filter { it.artistId in followedArtistIds }
        } else {
            recent
        }
    }

    val isDarkTheme by viewModel.isDarkTheme.collectAsState()
    val isFeedRefreshing by viewModel.isFeedRefreshing.collectAsState()
    val pullToRefreshState = rememberPullToRefreshState()
    val bgColor = MaterialTheme.colorScheme.background
    val cardColor = MaterialTheme.colorScheme.surfaceVariant
    val primaryTextColor = MaterialTheme.colorScheme.onBackground
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant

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
            .testTag("feed_pull_to_refresh")
    ) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("feed_screen"),
        contentPadding = PaddingValues(bottom = 140.dp)
    ) {
        // Header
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
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "MUSIC FEED",
                            color = ZestCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "What's New",
                            color = primaryTextColor,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 24.sp,
                            letterSpacing = (-0.4).sp
                        )
                        Text(
                            text = "Fresh releases & platform announcements",
                            color = secondaryTextColor,
                            fontSize = 12.sp
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isOwner) {
                            OutlinedButton(
                                onClick = { showAddPostDialog = true },
                                border = BorderStroke(1.dp, ZestBluePrimary),
                                shape = RoundedCornerShape(20.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = ZestCyan, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Post", color = ZestWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        IconButton(onClick = { viewModel.navigateTo(Screen.Profile) }) {
                            ArtistAvatar(
                                name = currentUser?.fullName ?: "Z",
                                avatarUrl = currentUser?.avatarUrl,
                                size = 34.dp,
                                borderColor = ZestBluePrimary
                            )
                        }
                    }
                }
            }
        }

        // Filter Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("All", "Following", "Updates").forEach { tab ->
                    val selected = selectedTab == tab
                    Surface(
                        color = if (selected) ZestBluePrimary else ZestCharcoalCard,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, if (selected) ZestBluePrimary else ZestBorderSubtle),
                        modifier = Modifier.clickable { selectedTab = tab }
                    ) {
                        Text(
                            text = tab,
                            color = if (selected) ZestWhite else ZestTextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        // Platform & Live Updates Section
        if ((selectedTab == "All" || selectedTab == "Updates") && newsArticles.isNotEmpty()) {
            item {
                Text(
                    text = "Platform & Industry Updates",
                    color = ZestWhite,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }

            items(newsArticles, key = { it.id }) { article ->
                Surface(
                    color = ZestCharcoalCard,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.8.dp, ZestBorderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 5.dp)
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
                                    article.isLiveNews -> ZestRed.copy(alpha = 0.18f)
                                    article.isSponsored -> ZestBluePrimary.copy(alpha = 0.2f)
                                    else -> ZestCharcoalElevated
                                },
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Icon(
                                        imageVector = when {
                                            article.isLiveNews -> Icons.Default.Sensors
                                            article.isSponsored -> Icons.Default.Campaign
                                            else -> Icons.Default.Newspaper
                                        },
                                        contentDescription = null,
                                        tint = when {
                                            article.isLiveNews -> ZestRed
                                            article.isSponsored -> ZestCyan
                                            else -> ZestTextSecondary
                                        },
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = when {
                                            article.isLiveNews -> "LIVE"
                                            article.isSponsored -> "SPONSORED"
                                            else -> article.category.uppercase()
                                        },
                                        color = when {
                                            article.isLiveNews -> ZestRed
                                            article.isSponsored -> ZestCyan
                                            else -> ZestTextSecondary
                                        },
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Text(text = article.date, color = ZestTextTertiary, fontSize = 11.sp)
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = article.title,
                            color = ZestWhite,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = article.summary,
                            color = ZestTextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // New Drops & Releases Feed
        if (selectedTab != "Updates") {
            item {
                Text(
                    text = if (selectedTab == "Following") "From Artists You Follow" else "Latest Releases",
                    color = ZestWhite,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }

            if (feedSongs.isEmpty()) {
                item {
                    Surface(
                        color = ZestCharcoalCard,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(0.8.dp, ZestBorderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.PersonAddAlt, contentDescription = null, tint = ZestBluePrimary, modifier = Modifier.size(36.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Follow artists to personalize your feed", color = ZestWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Explore Discover or Search to follow Malawian artists and catch new drops here.",
                                color = ZestTextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            } else {
                items(feedSongs, key = { it.id }) { song ->
                    val artistObj = artists.firstOrNull { it.id == song.artistId || it.artistName.equals(song.artistName, ignoreCase = true) }
                    val isCurrent = currentSong?.id == song.id
                    val isLiked = likedSongIds.contains(song.id) || song.isLiked

                    Surface(
                        color = ZestCharcoalCard,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(0.8.dp, ZestBorderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .clickable { viewModel.playSong(song, feedSongs) }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            // Artist Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            if (artistObj != null) viewModel.navigateTo(Screen.ArtistDetail(artistObj.id))
                                        }
                                ) {
                                    ArtistAvatar(
                                        name = song.artistName,
                                        avatarUrl = artistObj?.avatarUrl,
                                        size = 34.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = song.artistName,
                                                color = ZestWhite,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp
                                            )
                                            if (artistObj?.verified == true) {
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Icon(
                                                    imageVector = Icons.Default.Verified,
                                                    contentDescription = "Verified",
                                                    tint = ZestBluePrimary,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "Released in ${song.genre} • ${song.releaseYear}",
                                            color = ZestTextSecondary,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                                Surface(
                                    color = ZestCharcoalElevated,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "NEW DROP",
                                        color = ZestCyan,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Track Artwork + Controls
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CoverArtwork(
                                    title = song.title,
                                    coverUrl = song.coverUrl,
                                    size = 64.dp,
                                    cornerRadius = 8.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = song.title,
                                        color = if (isCurrent) ZestCyan else ZestWhite,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "%,d plays • %,d likes".format(song.playsCount, song.likesCount),
                                        color = ZestTextSecondary,
                                        fontSize = 12.sp
                                    )
                                }
                                Surface(
                                    color = ZestBluePrimary,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clickable {
                                            if (isCurrent) viewModel.togglePlayPause() else viewModel.playSong(song, feedSongs)
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isCurrent && isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = "Play",
                                            tint = ZestWhite,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = ZestBorderSubtle.copy(alpha = 0.6f))
                            Spacer(modifier = Modifier.height(6.dp))

                            // Quick Social Bar
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = { viewModel.toggleLike(song) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = "Like",
                                        tint = if (isLiked) ZestBluePrimary else ZestTextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (isLiked) "Liked" else "Like",
                                        color = if (isLiked) ZestBluePrimary else ZestTextSecondary,
                                        fontSize = 12.sp
                                    )
                                }

                                TextButton(
                                    onClick = { viewModel.downloadSong(song) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = if (song.isOfflineDownloaded) Icons.Default.CheckCircle else Icons.Default.Download,
                                        contentDescription = "Download",
                                        tint = if (song.isOfflineDownloaded) ZestGreen else ZestTextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (song.isOfflineDownloaded) "Saved" else "Download",
                                        color = if (song.isOfflineDownloaded) ZestGreen else ZestTextSecondary,
                                        fontSize = 12.sp
                                    )
                                }

                                TextButton(
                                    onClick = { viewModel.showToast("Share link ready for ${song.title}") },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = "Share",
                                        tint = ZestTextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Share", color = ZestTextSecondary, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }

    if (selectedArticleForReading != null) {
        val article = selectedArticleForReading!!
        AlertDialog(
            onDismissRequest = { selectedArticleForReading = null },
            containerColor = ZestCharcoalCard,
            title = {
                Column {
                    Text(
                        text = if (article.isLiveNews) "LIVE BROADCAST" else if (article.isSponsored) "OFFICIAL SPONSOR" else article.category.uppercase(),
                        color = if (article.isLiveNews) ZestRed else ZestCyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(article.title, color = ZestWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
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

    if (showAddPostDialog) {
        var postTitle by remember { mutableStateOf("") }
        var postSummary by remember { mutableStateOf("") }
        var postContent by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddPostDialog = false },
            containerColor = ZestCharcoalCard,
            title = { Text("Publish Feed Update", color = ZestWhite, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = postTitle,
                        onValueChange = { postTitle = it },
                        label = { Text("Headline") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = postSummary,
                        onValueChange = { postSummary = it },
                        label = { Text("Summary") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = postContent,
                        onValueChange = { postContent = it },
                        label = { Text("Full Update") },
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
                            showAddPostDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary)
                ) {
                    Text("Publish")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddPostDialog = false }) { Text("Cancel") }
            }
        )
    }
}
