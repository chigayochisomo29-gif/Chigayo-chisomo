package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.Screen
import com.example.viewmodel.ZestViewModel
import java.util.Calendar

@Composable
fun HomeScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    val songs by viewModel.songs.collectAsState()
    val artists by viewModel.artists.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val currentPlayingSong by viewModel.currentPlayingSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val playlists by viewModel.userPlaylists.collectAsState()
    val newsArticles by viewModel.newsArticles.collectAsState()

    var songToAddToPlaylist by remember { mutableStateOf<Song?>(null) }
    var showCreatePlaylistInModal by remember { mutableStateOf(false) }
    var newPlaylistTitle by remember { mutableStateOf("") }
    var selectedFeedFilter by remember { mutableStateOf("All Highlights") }
    var viewingNewsArticle by remember { mutableStateOf<NewsArticle?>(null) }

    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when (hour) {
            in 5..11 -> "Mwadzuka bwanji" // Chewa for Good morning
            in 12..16 -> "Mwaswela bwanji" // Chewa for Good afternoon
            else -> "Muli bwanji" // Chewa for Welcome / How are you
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentPadding = PaddingValues(bottom = 120.dp)
    ) {
        // Top Bar & Greeting
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ZestBrandLogo(
                        size = 40.dp,
                        showCircularBadge = true,
                        modifier = Modifier.padding(end = 10.dp)
                    )
                    Column {
                        val displayName = currentUser?.fullName?.split(" ")?.firstOrNull() ?: "Listener"
                        Text(
                            text = "$greeting, $displayName 👋",
                            color = ZestTextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Zest Media Malawi",
                            color = ZestWhite,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { viewModel.navigateTo(Screen.Insights) },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Insights,
                            contentDescription = "Insights",
                            tint = ZestCyan
                        )
                    }

                    IconButton(
                        onClick = { viewModel.navigateTo(Screen.Settings) },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Settings",
                            tint = ZestTextSecondary
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(ZestBluePrimary)
                            .clickable { viewModel.navigateTo(Screen.UserProfile) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = currentUser?.fullName?.take(1)?.uppercase() ?: "Z",
                            color = ZestWhite,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }

        // Search shortcut bar
        item {
            GlassBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
                    .clickable { viewModel.navigateTo(Screen.Search) }
                    .testTag("home_search_bar")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = ZestBlueLighter
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Search Malawian artists, tracks, genres...",
                        color = ZestTextTertiary,
                        fontSize = 13.sp
                    )
                }
            }
        }

        // Featured Music Banner
        item {
            Spacer(modifier = Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(180.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable {
                        songs.firstOrNull { it.isFeatured }?.let { viewModel.playSong(it, songs) }
                    }
                    .testTag("featured_banner")
            ) {
                Image(
                    painter = painterResource(id = R.drawable.hero_banner_1790860401082),
                    contentDescription = "Featured Malawi Music",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Dark gradient overlay for text legibility
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, ZestNavyDark.copy(alpha = 0.95f))
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Surface(
                        color = ZestBluePrimary,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "FEATURED SPOTLIGHT",
                            color = ZestWhite,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Malawi Soundwaves 2026",
                        color = ZestWhite,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Driemo, Gwamba, Eli Njuchi & more",
                        color = ZestBlueLighter,
                        fontSize = 12.sp
                    )
                }

                FilledIconButton(
                    onClick = {
                        songs.firstOrNull { it.isFeatured }?.let { viewModel.playSong(it, songs) }
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = ZestCyan,
                        contentColor = ZestNavyDark
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp)
                        .size(44.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Play Featured")
                }
            }
        }

        // Music Genres Chips
        item {
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "Music Genres",
                color = ZestWhite,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))

            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(viewModel.genres) { genre ->
                    Surface(
                        color = Color(genre.accentHex).copy(alpha = 0.18f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(genre.accentHex).copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.clickable {
                            viewModel.updateSearchFilter("Genres")
                            viewModel.updateSearchQuery(genre.name)
                            viewModel.navigateTo(Screen.Search)
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(genre.accentHex))
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = genre.name,
                                color = ZestWhite,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // Feed Filter Tabs: All Highlights, Featured Malawian Artists, Trending Tracks, Music News
        item {
            Spacer(modifier = Modifier.height(20.dp))
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(listOf("All Highlights", "Featured Malawian Artists", "Trending Tracks", "Music News")) { filter ->
                    val isSelected = selectedFeedFilter == filter
                    Surface(
                        color = if (isSelected) ZestBluePrimary else ZestNavySurfaceCard,
                        shape = RoundedCornerShape(20.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (isSelected) ZestCyan else ZestBorderGlass
                        ),
                        modifier = Modifier
                            .clickable { selectedFeedFilter = filter }
                            .testTag("feed_filter_${filter.replace(" ", "_").lowercase()}")
                    ) {
                        Text(
                            text = filter,
                            color = if (isSelected) ZestWhite else ZestTextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        // Section: Featured Malawian Artists (Vertical Scrollable List)
        if (selectedFeedFilter == "All Highlights" || selectedFeedFilter == "Featured Malawian Artists") {
            item {
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Featured Malawian Artists",
                                color = ZestWhite,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = "🇲🇼", fontSize = 15.sp)
                        }
                        Text(
                            text = "Top vocalists, icons & hitmakers from Malawi",
                            color = ZestTextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Text(
                        text = "Grid View",
                        color = ZestCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clickable { viewModel.navigateTo(Screen.ArtistDiscovery) }
                            .testTag("featured_artists_grid_view_button")
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            val featuredList = if (selectedFeedFilter == "Featured Malawian Artists") artists else artists.take(4)
            items(featuredList, key = { "feat_artist_${it.id}" }) { artist ->
                FeaturedArtistVerticalCard(
                    artist = artist,
                    onArtistClick = { viewModel.openArtistProfile(artist) },
                    onFollowClick = { viewModel.toggleArtistFollow(artist.id) },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 5.dp)
                )
            }

            if (selectedFeedFilter == "All Highlights" && artists.size > 4) {
                item {
                    TextButton(
                        onClick = { selectedFeedFilter = "Featured Malawian Artists" },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "View all ${artists.size} Malawian Artists ↓",
                            color = ZestCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Section: Trending Tracks (Vertical Scrollable List)
        if (selectedFeedFilter == "All Highlights" || selectedFeedFilter == "Trending Tracks") {
            item {
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Trending Tracks",
                                color = ZestWhite,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = "🔥", fontSize = 15.sp)
                        }
                        Text(
                            text = "Most streamed songs across Malawi right now",
                            color = ZestTextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Text(
                        text = "Play All",
                        color = ZestCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clickable {
                                songs.firstOrNull()?.let { viewModel.playSong(it, songs) }
                            }
                            .testTag("trending_tracks_play_all")
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            val trendingList = if (selectedFeedFilter == "Trending Tracks") songs else songs.take(6)
            itemsIndexed(trendingList, key = { index, song -> "trending_song_${song.id}" }) { index, song ->
                val isSongPlaying = currentPlayingSong?.id == song.id && isPlaying
                TrendingTrackVerticalCard(
                    song = song,
                    rank = index + 1,
                    isPlaying = isSongPlaying,
                    onPlayClick = {
                        if (isSongPlaying) viewModel.togglePlayPause() else viewModel.playSong(song, songs)
                    },
                    onSongClick = { viewModel.openSongDetails(song) },
                    onLikeClick = { viewModel.toggleLike(song) },
                    onMoreClick = { songToAddToPlaylist = song },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                )
            }

            if (selectedFeedFilter == "All Highlights" && songs.size > 6) {
                item {
                    TextButton(
                        onClick = { selectedFeedFilter = "Trending Tracks" },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "View all ${songs.size} Trending Tracks ↓",
                            color = ZestCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Section: Malawi Music News & Updates
        if (selectedFeedFilter == "All Highlights" || selectedFeedFilter == "Music News") {
            item {
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Malawi Music News",
                                color = ZestWhite,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = "📰", fontSize = 15.sp)
                        }
                        Text(
                            text = "Latest announcements, tours & headlines from artists",
                            color = ZestTextSecondary,
                            fontSize = 12.sp
                        )
                    }

                    if (selectedFeedFilter == "All Highlights" && newsArticles.size > 2) {
                        Text(
                            text = "View All",
                            color = ZestCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clickable { selectedFeedFilter = "Music News" }
                                .padding(4.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            val newsToShow = if (selectedFeedFilter == "Music News") newsArticles else newsArticles.take(2)
            items(newsToShow) { article ->
                GlassBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 5.dp)
                        .clickable { viewingNewsArticle = article }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = ZestCyan.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = article.category.uppercase(),
                                    color = ZestCyan,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                            Text(article.date, color = ZestTextTertiary, fontSize = 11.sp)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(article.title, color = ZestWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = article.summary,
                            color = ZestTextSecondary,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("By ${article.author}", color = ZestTextTertiary, fontSize = 11.sp)
                            Text("Read Story →", color = ZestCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // New Releases
        item {
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "New Releases",
                color = ZestWhite,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        val newReleases = songs.reversed().take(5)
        items(newReleases) { song ->
            val isSongPlaying = currentPlayingSong?.id == song.id && isPlaying
            SongRowItem(
                song = song,
                isPlaying = isSongPlaying,
                onSongClick = { viewModel.openSongDetails(song) },
                onPlayClick = {
                    if (isSongPlaying) viewModel.togglePlayPause() else viewModel.playSong(song, songs)
                },
                onLikeClick = { viewModel.toggleLike(song) },
                onMoreClick = { songToAddToPlaylist = song },
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }

        // Recommended For You
        item {
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "Recommended For You",
                color = ZestWhite,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        val recommended = songs.shuffled().take(4)
        items(recommended) { song ->
            val isSongPlaying = currentPlayingSong?.id == song.id && isPlaying
            SongRowItem(
                song = song,
                isPlaying = isSongPlaying,
                onSongClick = { viewModel.openSongDetails(song) },
                onPlayClick = {
                    if (isSongPlaying) viewModel.togglePlayPause() else viewModel.playSong(song, songs)
                },
                onLikeClick = { viewModel.toggleLike(song) },
                onMoreClick = { songToAddToPlaylist = song },
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }
    }

    // Modal to add song to playlist
    if (songToAddToPlaylist != null) {
        val targetSong = songToAddToPlaylist!!
        AlertDialog(
            onDismissRequest = { songToAddToPlaylist = null },
            title = { Text("Add to Playlist", color = ZestWhite) },
            text = {
                Column {
                    Text("Select playlist for '${targetSong.title}':", color = ZestTextSecondary, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(12.dp))

                    if (playlists.isEmpty()) {
                        Text("No playlists created yet.", color = ZestTextTertiary, fontSize = 12.sp)
                    } else {
                        playlists.forEach { pl ->
                            Surface(
                                color = ZestNavySurfaceElevated,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clickable {
                                        viewModel.addSongToPlaylist(pl.id, targetSong.id)
                                        songToAddToPlaylist = null
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.PlaylistAdd, null, tint = ZestCyan)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(pl.title, color = ZestWhite, fontSize = 14.sp)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (showCreatePlaylistInModal) {
                        OutlinedTextField(
                            value = newPlaylistTitle,
                            onValueChange = { newPlaylistTitle = it },
                            placeholder = { Text("Playlist name...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(
                            onClick = {
                                if (newPlaylistTitle.isNotBlank()) {
                                    viewModel.createPlaylist(newPlaylistTitle)
                                    newPlaylistTitle = ""
                                    showCreatePlaylistInModal = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Create & Save")
                        }
                    } else {
                        OutlinedButton(
                            onClick = { showCreatePlaylistInModal = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Add, null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("New Playlist")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { songToAddToPlaylist = null }) {
                    Text("Close", color = ZestCyan)
                }
            },
            containerColor = ZestNavySurfaceCard
        )
    }

    // View Full News Story Dialog
    if (viewingNewsArticle != null) {
        AlertDialog(
            onDismissRequest = { viewingNewsArticle = null },
            title = {
                Column {
                    Surface(
                        color = ZestCyan.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = viewingNewsArticle?.category ?: "NEWS",
                            color = ZestCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(viewingNewsArticle?.title ?: "", color = ZestWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            },
            text = {
                Column {
                    Text("By ${viewingNewsArticle?.author} • ${viewingNewsArticle?.date}", color = ZestTextTertiary, fontSize = 11.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = viewingNewsArticle?.content ?: "",
                        color = ZestTextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewingNewsArticle = null },
                    colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary)
                ) {
                    Text("Close")
                }
            },
            containerColor = ZestNavySurfaceCard
        )
    }
}
