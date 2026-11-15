package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.TrendingUp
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
import com.example.data.model.UserRole
import com.example.ui.components.ArtistAvatar
import com.example.ui.components.CoverArtwork
import com.example.ui.theme.*
import com.example.viewmodel.Screen
import com.example.viewmodel.ZestViewModel

@Composable
fun ChartsScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    val songs by viewModel.approvedSongs.collectAsState()
    val artists by viewModel.artists.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val currentSong by viewModel.currentSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val likedSongIds by viewModel.likedSongIds.collectAsState()

    val isOwner = viewModel.isPlatformOwner(currentUser)
    val isArtist = currentUser != null && (currentUser?.isArtist == true || currentUser?.role == UserRole.ARTIST) && !isOwner

    var selectedGenre by remember { mutableStateOf("All") }
    val genres = remember { listOf("All", "Afro-Pop", "Hip-Hop", "Amapiano", "Gospel", "Dancehall", "Reggae") }

    val chartSongs = remember(songs, selectedGenre) {
        val base = if (selectedGenre == "All") songs else songs.filter { it.genre.equals(selectedGenre, ignoreCase = true) }
        base.sortedByDescending { it.playsCount }.take(25)
    }

    val topArtistCollections = remember(artists, songs) {
        artists.mapNotNull { artist ->
            val tracks = songs.filter { it.artistId == artist.id || it.artistName.equals(artist.artistName, ignoreCase = true) }
            if (tracks.isEmpty()) null else Triple(artist, tracks.first(), tracks.size)
        }
    }

    val isDarkTheme by viewModel.isDarkTheme.collectAsState()
    val bgColor = MaterialTheme.colorScheme.background
    val primaryTextColor = MaterialTheme.colorScheme.onBackground
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .statusBarsPadding()
            .testTag("charts_screen"),
        contentPadding = PaddingValues(bottom = 140.dp)
    ) {
        // Subtle Blue Atmospheric Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                if (isDarkTheme) ZestBlueDeep.copy(alpha = 0.7f) else ZestBluePrimary.copy(alpha = 0.14f),
                                bgColor
                            )
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                                    contentDescription = null,
                                    tint = ZestBluePrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "ZEST CHARTS",
                                    color = ZestCyan,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.4.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Malawi Top Charts",
                                color = primaryTextColor,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 24.sp,
                                letterSpacing = (-0.4).sp
                            )
                            Text(
                                text = "Most streamed tracks updated from live plays",
                                color = secondaryTextColor,
                                fontSize = 12.sp
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (isOwner || isArtist) {
                                OutlinedButton(
                                    onClick = { viewModel.navigateTo(Screen.Insights) },
                                    border = BorderStroke(1.dp, ZestBluePrimary.copy(alpha = 0.6f)),
                                    shape = RoundedCornerShape(20.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Icon(Icons.Default.Analytics, contentDescription = "Insights", tint = ZestCyan, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Insights", color = ZestWhite, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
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

                    Spacer(modifier = Modifier.height(14.dp))

                    // Number 1 Spotlight Card
                    chartSongs.firstOrNull()?.let { numberOne ->
                        Surface(
                            color = ZestCharcoalCard,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, ZestBorderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.playSong(numberOne, chartSongs) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CoverArtwork(
                                    title = numberOne.title,
                                    coverUrl = numberOne.coverUrl,
                                    size = 68.dp,
                                    cornerRadius = 10.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Surface(
                                        color = ZestBluePrimary.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "#1 IN MALAWI",
                                            color = ZestCyan,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 0.8.sp,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = numberOne.title,
                                        color = ZestWhite,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${numberOne.artistName} • %,d plays".format(numberOne.playsCount),
                                        color = ZestTextSecondary,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    color = ZestBluePrimary,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clickable {
                                            if (currentSong?.id == numberOne.id) viewModel.togglePlayPause()
                                            else viewModel.playSong(numberOne, chartSongs)
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (currentSong?.id == numberOne.id && isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = "Play #1",
                                            tint = ZestWhite,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Genre Filter Chips
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(genres) { genre ->
                    val selected = selectedGenre.equals(genre, ignoreCase = true)
                    Surface(
                        color = if (selected) ZestBluePrimary else ZestCharcoalCard,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, if (selected) ZestBluePrimary else ZestBorderSubtle),
                        modifier = Modifier.clickable { selectedGenre = genre }
                    ) {
                        Text(
                            text = genre,
                            color = if (selected) ZestWhite else ZestTextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        // Trending Artist Collections / Albums
        if (topArtistCollections.isNotEmpty()) {
            item {
                Column(modifier = Modifier.padding(top = 8.dp, bottom = 12.dp)) {
                    Text(
                        text = "Top Artist Collections",
                        color = ZestWhite,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(topArtistCollections) { (artist, leadSong, trackCount) ->
                            Column(
                                modifier = Modifier
                                    .width(136.dp)
                                    .clickable { viewModel.navigateTo(Screen.ArtistDetail(artist.id)) }
                            ) {
                                CoverArtwork(
                                    title = artist.artistName,
                                    coverUrl = leadSong.coverUrl ?: artist.avatarUrl,
                                    size = 136.dp,
                                    cornerRadius = 10.dp
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "${artist.artistName} Essentials",
                                        color = ZestWhite,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (artist.verified) {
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
                                    text = "$trackCount tracks • ${artist.primaryGenre}",
                                    color = ZestTextSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Chart Ranking Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (selectedGenre == "All") "Top Tracks" else "Top $selectedGenre",
                    color = ZestWhite,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
                if (chartSongs.isNotEmpty()) {
                    TextButton(
                        onClick = { viewModel.playSong(chartSongs.first(), chartSongs) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = ZestCyan, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Play All", color = ZestCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (chartSongs.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.MusicOff, contentDescription = null, tint = ZestTextTertiary, modifier = Modifier.size(40.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("No tracks ranked in $selectedGenre yet", color = ZestTextSecondary, fontSize = 13.sp)
                }
            }
        } else {
            itemsIndexed(chartSongs, key = { _, song -> song.id }) { idx, song ->
                val rank = idx + 1
                val isCurrent = currentSong?.id == song.id
                val isLiked = likedSongIds.contains(song.id) || song.isLiked
                val artistObj = artists.firstOrNull { it.id == song.artistId || it.artistName.equals(song.artistName, ignoreCase = true) }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.playSong(song, chartSongs) }
                        .background(if (isCurrent) ZestCharcoalCard else Color.Transparent)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$rank",
                        color = if (rank <= 3) ZestBluePrimary else ZestTextSecondary,
                        fontWeight = if (rank <= 3) FontWeight.ExtraBold else FontWeight.SemiBold,
                        fontSize = 15.sp,
                        modifier = Modifier.width(28.dp)
                    )

                    CoverArtwork(
                        title = song.title,
                        coverUrl = song.coverUrl,
                        size = 48.dp,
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = song.artistName,
                                color = ZestTextSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable {
                                    if (artistObj != null) viewModel.navigateTo(Screen.ArtistDetail(artistObj.id))
                                }
                            )
                            if (artistObj?.verified == true) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Default.Verified,
                                    contentDescription = "Verified",
                                    tint = ZestBluePrimary,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            Text(
                                text = " • %,d".format(song.playsCount),
                                color = ZestTextTertiary,
                                fontSize = 11.sp
                            )
                        }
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
                        onClick = { viewModel.downloadSong(song) },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = if (song.isOfflineDownloaded) Icons.Default.CheckCircle else Icons.Default.Download,
                            contentDescription = "Download",
                            tint = if (song.isOfflineDownloaded) ZestGreen else ZestTextSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            if (isCurrent) viewModel.togglePlayPause() else viewModel.playSong(song, chartSongs)
                        },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = if (isCurrent && isPlaying) Icons.Default.PauseCircle else Icons.Default.PlayCircleOutline,
                            contentDescription = if (isCurrent && isPlaying) "Pause" else "Play",
                            tint = if (isCurrent) ZestBluePrimary else ZestWhite,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }
}
