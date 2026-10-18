package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Song
import com.example.ui.components.CoverArtwork
import com.example.ui.components.GlassBox
import com.example.ui.components.SongRowItem
import com.example.ui.theme.*
import com.example.viewmodel.ZestViewModel

@Composable
fun SongDetailScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    BackHandler {
        viewModel.navigateBack()
    }

    val selectedSong by viewModel.selectedSong.collectAsState()
    val songs by viewModel.songs.collectAsState()
    val currentPlayingSong by viewModel.currentPlayingSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()

    val song = selectedSong ?: return

    val isCurrentSongPlaying = currentPlayingSong?.id == song.id && isPlaying
    val relatedSongs = remember(song, songs) {
        songs.filter { it.id != song.id && (it.artistId == song.artistId || it.genre == song.genre) }.take(4)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF0F254B),
                        ZestNavySurface,
                        ZestNavyDark
                    )
                )
            )
            .statusBarsPadding()
            .testTag("song_detail_screen")
    ) {
        // App bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = { viewModel.navigateBack() }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = ZestWhite
                )
            }
            Text(
                text = "Song Details",
                color = ZestWhite,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
            IconButton(onClick = { viewModel.setFullScreenPlayer(true) }) {
                Icon(
                    imageVector = Icons.Default.OpenInFull,
                    contentDescription = "Full Player",
                    tint = ZestCyan
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 120.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Big artwork
            Box(
                modifier = Modifier
                    .size(240.dp)
                    .clip(RoundedCornerShape(20.dp))
            ) {
                CoverArtwork(
                    coverUrl = song.coverUrl,
                    title = song.title,
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(20.dp)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = song.title,
                color = ZestWhite,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable { viewModel.openArtistByName(song.artistName) }
            ) {
                Text(
                    text = song.artistName,
                    color = ZestCyan,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Default.Verified,
                    contentDescription = "Verified",
                    tint = ZestBlueLighter,
                    modifier = Modifier.size(16.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Action row (Play, Like, Download)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledIconButton(
                    onClick = {
                        if (isCurrentSongPlaying) viewModel.togglePlayPause() else viewModel.playSong(song)
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = ZestBluePrimary,
                        contentColor = ZestWhite
                    ),
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(
                        imageVector = if (isCurrentSongPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Play",
                        modifier = Modifier.size(32.dp)
                    )
                }

                Spacer(modifier = Modifier.width(20.dp))

                IconButton(
                    onClick = { viewModel.toggleLike(song) },
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(ZestNavySurfaceCard)
                ) {
                    Icon(
                        imageVector = if (song.isLiked) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Like",
                        tint = if (song.isLiked) Color(0xFFEF4444) else ZestWhite
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                IconButton(
                    onClick = { viewModel.downloadSong(song) },
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(ZestNavySurfaceCard)
                ) {
                    Icon(
                        imageVector = if (song.isDownloaded) Icons.Default.DownloadDone else Icons.Default.Download,
                        contentDescription = "Download",
                        tint = if (song.isDownloaded) ZestGreen else ZestCyan
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Metadata card
            GlassBox(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Track Information",
                        color = ZestBlueLighter,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    DetailRow(label = "Genre", value = song.genre)
                    DetailRow(label = "Release Year", value = song.releaseDate)
                    DetailRow(label = "Streams", value = "${song.playCount.toString().reversed().chunked(3).joinToString(",").reversed()} plays")
                    DetailRow(label = "Likes", value = "${song.likesCount + if (song.isLiked) 1 else 0} fans")
                    DetailRow(label = "Offline Status", value = if (song.isDownloaded) "Downloaded on device (${song.fileSizeMb} MB)" else "Stream Only")
                    DetailRow(label = "Origin", value = "Malawi 🇲🇼")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Lyrics Box
            GlassBox(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Lyrics Preview",
                            color = ZestCyan,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(Icons.Default.Mic, contentDescription = null, tint = ZestBlueLighter, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = song.lyrics ?: "Lyrics for this Malawian single will appear here soon.",
                        color = ZestTextPrimary,
                        fontSize = 13.sp,
                        lineHeight = 22.sp
                    )
                }
            }

            // Related Songs
            if (relatedSongs.isNotEmpty()) {
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "More from ${song.genre}",
                        color = ZestWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                relatedSongs.forEach { related ->
                    val isRelatedPlaying = currentPlayingSong?.id == related.id && isPlaying
                    SongRowItem(
                        song = related,
                        isPlaying = isRelatedPlaying,
                        onSongClick = { viewModel.openSongDetails(related) },
                        onPlayClick = {
                            if (isRelatedPlaying) viewModel.togglePlayPause() else viewModel.playSong(related, songs)
                        },
                        onLikeClick = { viewModel.toggleLike(related) },
                        onMoreClick = { viewModel.openSongDetails(related) }
                    )
                }
            }
        }
    }
}

@Composable
fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = ZestTextSecondary, fontSize = 12.sp)
        Text(text = value, color = ZestWhite, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}
