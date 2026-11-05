package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.SleepTimerDuration
import com.example.data.model.Song
import com.example.ui.theme.*
import com.example.viewmodel.ZestViewModel

@Composable
fun PersistentBottomSheetPlayer(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    val currentSong by viewModel.currentSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val positionMs by viewModel.currentPositionMs.collectAsState()
    val durationMs by viewModel.durationMs.collectAsState()
    val isShuffle by viewModel.isShuffle.collectAsState()
    val isRepeat by viewModel.isRepeat.collectAsState()
    val likedSongIds by viewModel.likedSongIds.collectAsState()

    val sleepTimerPreset by viewModel.sleepTimerPreset.collectAsState()
    val sleepTimerSecs by viewModel.sleepTimerRemainingSeconds.collectAsState()
    var showSleepTimerModal by remember { mutableStateOf(false) }

    var isExpanded by remember { mutableStateOf(false) }

    if (currentSong == null) return
    val song = currentSong!!
    val isLiked = likedSongIds.contains(song.id) || song.isLiked

    if (showSleepTimerModal) {
        SleepTimerDialog(
            viewModel = viewModel,
            onDismiss = { showSleepTimerModal = false }
        )
    }

    if (isExpanded) {
        // Fullscreen Expanded Player
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF0F172A),
                            Color(0xFF1E293B),
                            Color(0xFF020617)
                        )
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("expanded_player")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { isExpanded = false }) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Collapse Player", tint = ZestWhite)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "PLAYING FROM MALAWI CATALOGUE",
                            color = ZestCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = song.genre,
                            color = ZestTextSecondary,
                            fontSize = 11.sp
                        )
                    }

                    // Sleep Timer Quick Button in Header
                    Surface(
                        color = if (sleepTimerPreset != SleepTimerDuration.OFF) ZestCyan.copy(alpha = 0.2f) else Color.Transparent,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.clickable { showSleepTimerModal = true }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bedtime,
                                contentDescription = "Sleep Timer",
                                tint = if (sleepTimerPreset != SleepTimerDuration.OFF) ZestCyan else ZestWhite,
                                modifier = Modifier.size(18.dp)
                            )
                            if (sleepTimerSecs != null && sleepTimerSecs!! > 0) {
                                Spacer(modifier = Modifier.width(4.dp))
                                val m = sleepTimerSecs!! / 60
                                val s = sleepTimerSecs!! % 60
                                Text(
                                    text = "%02d:%02d".format(m, s),
                                    color = ZestCyan,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Large Artwork
                CoverArtwork(
                    title = song.title,
                    coverUrl = song.coverUrl,
                    size = 280.dp,
                    modifier = Modifier
                        .size(280.dp)
                        .clip(RoundedCornerShape(24.dp))
                )

                Spacer(modifier = Modifier.height(28.dp))

                // Title and Artist Info Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            color = ZestWhite,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = song.artistName,
                                color = ZestCyan,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            VerifiedBadge(
                                isVerified = true,
                                artistName = song.artistName,
                                viewModel = viewModel,
                                size = 16.dp
                            )
                        }
                    }

                    IconButton(onClick = { viewModel.toggleLike(song) }) {
                        Icon(
                            imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Like Song",
                            tint = if (isLiked) Color(0xFFEF4444) else ZestWhite,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Progress Scrubber
                val progress = if (durationMs > 0) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                Slider(
                    value = progress,
                    onValueChange = { frac ->
                        viewModel.seekTo((frac * durationMs).toLong())
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = ZestCyan,
                        activeTrackColor = ZestCyan,
                        inactiveTrackColor = ZestNavySurfaceElevated
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val currSecs = positionMs / 1000
                    val totalSecs = (durationMs / 1000).coerceAtLeast(1)
                    Text(
                        text = "%02d:%02d".format(currSecs / 60, currSecs % 60),
                        color = ZestTextSecondary,
                        fontSize = 11.sp
                    )
                    Text(
                        text = "%02d:%02d".format(totalSecs / 60, totalSecs % 60),
                        color = ZestTextSecondary,
                        fontSize = 11.sp
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Animated live sound wave line indicator
                AnimatedAudioLineWave(
                    isPlaying = isPlaying,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp),
                    color = ZestCyan
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Playback Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { viewModel.toggleShuffle() }) {
                        Icon(
                            imageVector = Icons.Default.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (isShuffle) ZestCyan else ZestTextSecondary
                        )
                    }

                    IconButton(onClick = { viewModel.playPrevious() }) {
                        Icon(
                            imageVector = Icons.Default.SkipPrevious,
                            contentDescription = "Previous",
                            tint = ZestWhite,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    Surface(
                        color = ZestBluePrimary,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(64.dp)
                            .clickable { viewModel.togglePlayPause() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = ZestWhite,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }

                    IconButton(onClick = { viewModel.playNext() }) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = "Next",
                            tint = ZestWhite,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    IconButton(onClick = { viewModel.toggleRepeat() }) {
                        Icon(
                            imageVector = Icons.Default.Repeat,
                            contentDescription = "Repeat",
                            tint = if (isRepeat) ZestCyan else ZestTextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Bottom actions: Download & Sleep Timer trigger
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { viewModel.downloadSong(song) },
                        colors = ButtonDefaults.buttonColors(containerColor = ZestNavySurfaceElevated),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Icon(Icons.Default.Download, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (song.isOfflineDownloaded) "Downloaded" else "Save Offline", fontSize = 12.sp)
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Button(
                        onClick = { showSleepTimerModal = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (sleepTimerPreset != SleepTimerDuration.OFF) ZestCyan.copy(alpha = 0.25f) else ZestNavySurfaceElevated
                        ),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Icon(Icons.Default.Bedtime, null, tint = if (sleepTimerPreset != SleepTimerDuration.OFF) ZestCyan else ZestWhite, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (sleepTimerPreset != SleepTimerDuration.OFF) "Timer Active" else "Sleep Timer",
                            fontSize = 12.sp,
                            color = if (sleepTimerPreset != SleepTimerDuration.OFF) ZestCyan else ZestWhite
                        )
                    }
                }
            }
        }
    } else {
        // Collapsed Mini Player Floating Card
        Surface(
            color = Color(0xFF0F172A).copy(alpha = 0.96f),
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            border = BorderStroke(1.dp, ZestBorderGlass),
            modifier = modifier
                .fillMaxWidth()
                .clickable { isExpanded = true }
                .testTag("mini_player")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Mini progress line
                val frac = if (durationMs > 0) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                LinearProgressIndicator(
                    progress = { frac },
                    color = ZestCyan,
                    trackColor = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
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
                            size = 40.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = song.title,
                                    color = ZestWhite,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                AnimatedAudioWaveIndicator(
                                    isPlaying = isPlaying,
                                    color = ZestCyan,
                                    maxHeight = 13.dp,
                                    barWidth = 2.5.dp
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = song.artistName,
                                    color = ZestCyan,
                                    fontSize = 11.sp
                                )
                                if (sleepTimerSecs != null && sleepTimerSecs!! > 0) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "• ⏱ %02d:%02d".format(sleepTimerSecs!! / 60, sleepTimerSecs!! % 60),
                                        color = ZestAmber,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Quick Sleep Timer Icon
                        IconButton(
                            onClick = { showSleepTimerModal = true },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bedtime,
                                contentDescription = "Sleep Timer",
                                tint = if (sleepTimerPreset != SleepTimerDuration.OFF) ZestCyan else ZestTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // Play/Pause
                        IconButton(
                            onClick = { viewModel.togglePlayPause() },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.PauseCircleFilled else Icons.Default.PlayCircleFilled,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = ZestCyan,
                                modifier = Modifier.size(34.dp)
                            )
                        }

                        // Next
                        IconButton(
                            onClick = { viewModel.playNext() },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SkipNext,
                                contentDescription = "Next",
                                tint = ZestWhite,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
