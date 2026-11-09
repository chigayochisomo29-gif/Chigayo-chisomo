package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AdPlacement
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
    val activeAds by viewModel.activeAds.collectAsState()

    val sleepTimerPreset by viewModel.sleepTimerPreset.collectAsState()
    val sleepTimerSecs by viewModel.sleepTimerRemainingSeconds.collectAsState()
    var showSleepTimerModal by remember { mutableStateOf(false) }
    var showSongOptionsDialog by remember { mutableStateOf(false) }
    var isExpanded by remember { mutableStateOf(false) }
    var audiomodActive by remember { mutableStateOf(true) }

    if (currentSong == null) return
    val song = currentSong!!
    val isLiked = likedSongIds.contains(song.id) || song.isLiked

    val playerAdCampaign = remember(activeAds) {
        activeAds.firstOrNull { it.placement == AdPlacement.PLAYER_BANNER && it.isActive }
            ?: activeAds.firstOrNull { it.isActive }
    }

    LaunchedEffect(playerAdCampaign, isExpanded) {
        if (isExpanded && playerAdCampaign != null) {
            viewModel.recordAdImpression(playerAdCampaign.id)
        }
    }

    if (showSleepTimerModal) {
        SleepTimerDialog(
            viewModel = viewModel,
            onDismiss = { showSleepTimerModal = false }
        )
    }

    if (showSongOptionsDialog) {
        AlertDialog(
            onDismissRequest = { showSongOptionsDialog = false },
            title = {
                Text(song.title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            viewModel.toggleLike(song)
                            showSongOptionsDialog = false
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
                            showSongOptionsDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Download, null, tint = ZestCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (song.isOfflineDownloaded) "Downloaded Offline" else "Save Offline", color = Color.White)
                    }

                    TextButton(
                        onClick = {
                            showSleepTimerModal = true
                            showSongOptionsDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Bedtime, null, tint = ZestAmber)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Set Sleep Timer", color = Color.White)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSongOptionsDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (isExpanded) {
        // ====================================================================
        // EXPANDED NOW PLAYING PLAYER (AUDIOMACK-STYLE FROM USER SCREENSHOT)
        // ====================================================================
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF0F172A),
                            Color(0xFF090D16),
                            Color(0xFF030712)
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
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { isExpanded = false }) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Collapse Player",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    IconButton(onClick = { showSongOptionsDialog = true }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                            contentDescription = "Queue / Playlist",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                // Square Artwork with smooth rounded corners
                CoverArtwork(
                    title = song.title,
                    coverUrl = song.coverUrl,
                    size = 250.dp,
                    modifier = Modifier
                        .size(250.dp)
                        .clip(RoundedCornerShape(16.dp))
                )

                // Artist and Song Title (Matching Audiomack Layout)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = song.artistName,
                        color = Color.LightGray,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = song.title,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Audiomack Action Pills Row: Boost | + Playlist | Downloaded | Share
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Boost Pill
                    Surface(
                        color = Color(0xFF1E293B),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.clickable {
                            viewModel.showToast("Boosted ${song.title}! Helping Malawian fans discover this track.")
                        }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = null, tint = ZestAmber, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Boost", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // + Playlist Pill
                    Surface(
                        color = Color(0xFF1E293B),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.clickable {
                            viewModel.toggleLike(song)
                        }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.PlaylistAdd, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("+ Playlist", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Downloaded Pill (with orange checkmark when downloaded)
                    Surface(
                        color = Color(0xFF1E293B),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.clickable {
                            viewModel.downloadSong(song)
                        }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = if (song.isOfflineDownloaded) Icons.Default.Check else Icons.Default.Download,
                                contentDescription = null,
                                tint = if (song.isOfflineDownloaded) ZestOrange else Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (song.isOfflineDownloaded) "Downloaded" else "Download",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Share Pill
                    Surface(
                        color = Color(0xFF1E293B),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.clickable {
                            viewModel.showToast("Shared ${song.title} to WhatsApp / Messages")
                        }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Share", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Audiomack Waveform Audio Scrub Bar with Timestamps
                val progress = if (durationMs > 0) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Waveform visualizer Canvas (Seekable on tap)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .pointerInput(durationMs) {
                                detectTapGestures { offset ->
                                    if (durationMs > 0) {
                                        val frac = (offset.x / size.width).coerceIn(0f, 1f)
                                        viewModel.seekTo((frac * durationMs).toLong())
                                    }
                                }
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val barCount = 46
                            val totalSpacing = size.width
                            val barWidth = 4.dp.toPx()
                            val spacing = (totalSpacing - (barCount * barWidth)) / (barCount - 1).coerceAtLeast(1)

                            // Synthetic acoustic frequencies waveform profile
                            val waveformHeights = floatArrayOf(
                                0.2f, 0.3f, 0.4f, 0.5f, 0.45f, 0.6f, 0.55f, 0.7f, 0.65f, 0.8f,
                                0.75f, 0.7f, 0.85f, 0.8f, 0.9f, 0.75f, 0.85f, 0.95f, 0.8f, 0.7f,
                                0.65f, 0.8f, 0.85f, 0.75f, 0.9f, 0.7f, 0.65f, 0.6f, 0.75f, 0.85f,
                                0.9f, 0.8f, 0.7f, 0.65f, 0.6f, 0.55f, 0.5f, 0.45f, 0.4f, 0.35f,
                                0.3f, 0.25f, 0.2f, 0.15f, 0.2f, 0.1f
                            )

                            for (i in 0 until barCount) {
                                val x = i * (barWidth + spacing)
                                val normalizedProgress = i.toFloat() / barCount
                                val isPlayed = normalizedProgress <= progress

                                val barHeightFraction = waveformHeights.getOrElse(i) { 0.5f }
                                val barHeight = size.height * barHeightFraction
                                val y = size.height - barHeight

                                drawRoundRect(
                                    color = if (isPlayed) Color(0xFFFF9900) else Color(0xFF334155),
                                    topLeft = Offset(x, y),
                                    size = Size(barWidth, barHeight),
                                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Timestamps: Elapsed on Left | Remaining on Right
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val currSecs = positionMs / 1000
                        val totalSecs = (durationMs / 1000).coerceAtLeast(1)
                        Text(
                            text = "%d:%02d".format(currSecs / 60, currSecs % 60),
                            color = Color.LightGray,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "%d:%02d".format(totalSecs / 60, totalSecs % 60),
                            color = Color.LightGray,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // Main Playback Controls: ... | |<< | Play/Pause (Large White Circle) | >>| | Shuffle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { showSongOptionsDialog = true }) {
                        Icon(Icons.Default.MoreHoriz, contentDescription = "More", tint = Color.LightGray, modifier = Modifier.size(24.dp))
                    }

                    IconButton(onClick = { viewModel.playPrevious() }) {
                        Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(34.dp))
                    }

                    // High Contrast Large White Play/Pause Button
                    Surface(
                        color = Color.White,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(62.dp)
                            .clickable { viewModel.togglePlayPause() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.Black,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }

                    IconButton(onClick = { viewModel.playNext() }) {
                        Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(34.dp))
                    }

                    IconButton(onClick = { viewModel.toggleShuffle() }) {
                        Icon(
                            imageVector = Icons.Default.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (isShuffle) ZestOrange else Color.LightGray,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                // Audiomod / Equalizer Row: "Audiomod" on Left, "Stay on" Switch on Right
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Audiomod",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Stay on",
                            color = Color.LightGray,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Switch(
                            checked = audiomodActive,
                            onCheckedChange = { audiomodActive = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = ZestOrange,
                                uncheckedThumbColor = Color.LightGray,
                                uncheckedTrackColor = Color(0xFF334155)
                            )
                        )
                    }
                }

                // Bottom AdMob-Style Banner Ad (Matching Screenshot)
                playerAdCampaign?.let { ad ->
                    Card(
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.recordAdClick(ad.id) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    color = Color(0xFFE2E8F0),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = ZestOrange,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ad.title,
                                        color = Color.Black,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = ad.description,
                                        color = Color.DarkGray,
                                        fontSize = 9.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Button(
                                onClick = { viewModel.recordAdClick(ad.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color.Black),
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text(ad.actionLabel, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    } else {
        // ====================================================================
        // COLLAPSED MINI PLAYER (Right above Bottom Navigation)
        // Matching Screenshot: Cover | Title, Artist | Play Button | 3 Dots
        // ====================================================================
        Surface(
            color = Color(0xFF0F172A).copy(alpha = 0.98f),
            shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
            border = BorderStroke(1.dp, Color(0xFF1E293B)),
            modifier = modifier
                .fillMaxWidth()
                .clickable { isExpanded = true }
                .testTag("mini_player")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Top Progress line
                val frac = if (durationMs > 0) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                LinearProgressIndicator(
                    progress = { frac },
                    color = ZestOrange,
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
                            size = 42.dp,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(6.dp))
                        )

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.title,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = song.artistName,
                                    color = ZestOrange,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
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

                    // Play/Pause Circle Button & 3-Dots Menu
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { viewModel.togglePlayPause() },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.PauseCircle else Icons.Default.PlayCircle,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        IconButton(
                            onClick = { showSongOptionsDialog = true },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "More Options",
                                tint = Color.LightGray,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
