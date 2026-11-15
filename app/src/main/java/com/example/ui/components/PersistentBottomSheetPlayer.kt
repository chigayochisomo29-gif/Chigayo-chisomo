package com.example.ui.components

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AdPlacement
import com.example.data.model.AudioModEffect
import com.example.data.model.Song
import com.example.ui.theme.*
import com.example.viewmodel.Screen
import com.example.viewmodel.ZestViewModel

@Composable
fun PersistentBottomSheetPlayer(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentSong by viewModel.currentSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val isBuffering by viewModel.isBuffering.collectAsState()
    val bufferPercent by viewModel.bufferPercent.collectAsState()
    val playbackError by viewModel.playbackError.collectAsState()
    val downloadProgressMap by viewModel.downloadProgressMap.collectAsState()
    val positionMs by viewModel.currentPositionMs.collectAsState()
    val durationMs by viewModel.durationMs.collectAsState()
    val isShuffle by viewModel.isShuffle.collectAsState()
    val isRepeat by viewModel.isRepeat.collectAsState()
    val likedSongIds by viewModel.likedSongIds.collectAsState()
    val followedArtistIds by viewModel.followedArtistIds.collectAsState()
    val userPlaylists by viewModel.userPlaylists.collectAsState()
    val activeAds by viewModel.activeAds.collectAsState()
    val adConfig by viewModel.adConfig.collectAsState()
    val listenerSettings by viewModel.listenerSettings.collectAsState()
    val audioModEffect by viewModel.audioModEffect.collectAsState()
    val playerVolume by viewModel.playerVolume.collectAsState()

    val sleepTimerSecs by viewModel.sleepTimerRemainingSeconds.collectAsState()
    var showSleepTimerModal by remember { mutableStateOf(false) }
    var showSongOptionsDialog by remember { mutableStateOf(false) }
    var showCommentsDialog by remember { mutableStateOf(false) }
    var showPlaylistPickerDialog by remember { mutableStateOf(false) }
    var isExpanded by remember { mutableStateOf(false) }
    var audiomodExpanded by remember { mutableStateOf(audioModEffect != AudioModEffect.NORMAL) }

    if (currentSong == null) return
    val song = currentSong!!
    val isLiked = likedSongIds.contains(song.id) || song.isLiked
    val isArtistFollowed = song.artistId.isNotBlank() && followedArtistIds.contains(song.artistId)
    val downloadProgress = downloadProgressMap[song.id]

    val playerAdCampaign = remember(activeAds, adConfig, listenerSettings) {
        if (!adConfig.isAdsEnabled || listenerSettings.isVipSubscriptionActive) null
        else activeAds.firstOrNull { it.placement == AdPlacement.PLAYER_BANNER && it.isActive }
            ?: activeAds.firstOrNull { it.isActive }
    }

    LaunchedEffect(playerAdCampaign, isExpanded) {
        if (isExpanded && playerAdCampaign != null) {
            viewModel.recordAdImpression(playerAdCampaign.id)
        }
    }

    fun shareTrack(targetSong: Song) {
        try {
            val shareText = "Listen to \"${targetSong.title}\" by ${targetSong.artistName} on Zest Media Malawi"
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "${targetSong.title} - ${targetSong.artistName}")
                putExtra(Intent.EXTRA_TEXT, shareText)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Share track via"))
        } catch (_: Exception) {
            viewModel.showToast("Share link ready for ${targetSong.title}")
        }
    }

    if (showSleepTimerModal) {
        SleepTimerDialog(
            viewModel = viewModel,
            onDismiss = { showSleepTimerModal = false }
        )
    }

    if (showPlaylistPickerDialog) {
        var newPlaylistName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPlaylistPickerDialog = false },
            containerColor = ZestCharcoalCard,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                        contentDescription = null,
                        tint = ZestBluePrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Add to Playlist", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = ZestWhite)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${song.title} • ${song.artistName}",
                        color = ZestTextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (userPlaylists.isEmpty()) {
                        Text(
                            text = "No playlists yet. Create one below to save this track.",
                            color = ZestTextTertiary,
                            fontSize = 12.sp
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(userPlaylists, key = { it.id }) { pl ->
                                Surface(
                                    color = ZestCharcoalElevated,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(0.8.dp, ZestBorderSubtle),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.addSongToPlaylist(pl.id, song.id)
                                            showPlaylistPickerDialog = false
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.LibraryMusic,
                                                contentDescription = null,
                                                tint = ZestBluePrimary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column {
                                                Text(pl.title, color = ZestWhite, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                                Text("${pl.songCount} tracks", color = ZestTextSecondary, fontSize = 11.sp)
                                            }
                                        }
                                        Icon(Icons.Default.Add, contentDescription = "Add", tint = ZestCyan, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = ZestBorderSubtle)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newPlaylistName,
                            onValueChange = { newPlaylistName = it },
                            placeholder = { Text("New playlist name", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (newPlaylistName.isNotBlank()) {
                                    viewModel.createPlaylist(newPlaylistName.trim(), "")
                                    newPlaylistName = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Create", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ZestWhite)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPlaylistPickerDialog = false }) {
                    Text("Done", color = ZestCyan)
                }
            }
        )
    }

    if (showSongOptionsDialog) {
        AlertDialog(
            onDismissRequest = { showSongOptionsDialog = false },
            containerColor = ZestCharcoalCard,
            title = {
                Column {
                    Text(song.title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ZestWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(song.artistName, fontSize = 12.sp, color = ZestTextSecondary)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PlayerMenuRow(
                        icon = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        iconTint = if (isLiked) ZestBluePrimary else ZestWhite,
                        label = if (isLiked) "Remove from Liked Songs" else "Like Track",
                        onClick = {
                            viewModel.toggleLike(song)
                            showSongOptionsDialog = false
                        }
                    )
                    PlayerMenuRow(
                        icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                        iconTint = ZestWhite,
                        label = "Add to Playlist",
                        onClick = {
                            showSongOptionsDialog = false
                            showPlaylistPickerDialog = true
                        }
                    )
                    PlayerMenuRow(
                        icon = if (song.isOfflineDownloaded) Icons.Default.DownloadDone else Icons.Default.Download,
                        iconTint = if (song.isOfflineDownloaded) ZestGreen else ZestCyan,
                        label = if (song.isOfflineDownloaded) "Saved Offline" else "Download Offline",
                        onClick = {
                            viewModel.downloadSong(song)
                            showSongOptionsDialog = false
                        }
                    )
                    PlayerMenuRow(
                        icon = Icons.Default.Share,
                        iconTint = ZestWhite,
                        label = "Share Track",
                        onClick = {
                            showSongOptionsDialog = false
                            shareTrack(song)
                        }
                    )
                    if (song.artistId.isNotBlank()) {
                        PlayerMenuRow(
                            icon = Icons.Default.Person,
                            iconTint = ZestCyan,
                            label = "View Artist Profile",
                            onClick = {
                                showSongOptionsDialog = false
                                isExpanded = false
                                viewModel.navigateTo(Screen.ArtistDetail(song.artistId))
                            }
                        )
                    }
                    PlayerMenuRow(
                        icon = Icons.Default.ChatBubbleOutline,
                        iconTint = ZestWhite,
                        label = "Track Comments",
                        onClick = {
                            showSongOptionsDialog = false
                            showCommentsDialog = true
                        }
                    )
                    PlayerMenuRow(
                        icon = Icons.Default.Bedtime,
                        iconTint = ZestAmber,
                        label = "Sleep Timer",
                        onClick = {
                            showSongOptionsDialog = false
                            showSleepTimerModal = true
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showSongOptionsDialog = false }) {
                    Text("Close", color = ZestTextSecondary)
                }
            }
        )
    }

    if (showCommentsDialog) {
        val comments by viewModel.getCommentsForSong(song.id).collectAsState(initial = emptyList())
        var newCommentText by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showCommentsDialog = false },
            containerColor = ZestCharcoalCard,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.ChatBubbleOutline, contentDescription = null, tint = ZestBluePrimary, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Comments (${comments.size})", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ZestWhite)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp)
                ) {
                    if (comments.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Be the first to comment on this track.", color = ZestTextSecondary, fontSize = 13.sp)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(comments, key = { it.id }) { c ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = ZestCharcoalElevated,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(c.userName, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZestCyan)
                                            Text("Listener", fontSize = 10.sp, color = ZestTextTertiary)
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(c.text, fontSize = 12.sp, color = ZestWhite)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newCommentText,
                            onValueChange = { newCommentText = it },
                            placeholder = { Text("Add a comment...", fontSize = 12.sp) },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                if (newCommentText.isNotBlank()) {
                                    viewModel.addSongComment(song.id, newCommentText)
                                    newCommentText = ""
                                }
                            }
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send Comment", tint = ZestBluePrimary)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCommentsDialog = false }) {
                    Text("Close", color = ZestCyan)
                }
            }
        )
    }

    if (isExpanded) {
        // ====================================================================
        // EXPANDED FULL-SCREEN MUSIC PLAYER (SPOTIFY + AUDIOMACK INSPIRED)
        // ====================================================================
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ZestBlueDeep.copy(alpha = 0.62f),
                            ZestCharcoal,
                            ZestBlack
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
                    .padding(horizontal = 22.dp, vertical = 8.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Header Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { isExpanded = false },
                        modifier = Modifier.testTag("collapse_player_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Collapse Player",
                            tint = ZestWhite,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "NOW PLAYING",
                            color = ZestTextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp
                        )
                        Text(
                            text = song.genre.ifBlank { "Malawi Music" },
                            color = ZestWhite,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { showSleepTimerModal = true }) {
                            Icon(
                                imageVector = Icons.Default.Bedtime,
                                contentDescription = "Sleep Timer",
                                tint = if (sleepTimerSecs != null && sleepTimerSecs!! > 0) ZestCyan else ZestTextSecondary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        IconButton(onClick = { showSongOptionsDialog = true }) {
                            Icon(
                                imageVector = Icons.Default.MoreHoriz,
                                contentDescription = "Track Options",
                                tint = ZestWhite,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Large Square Album Artwork
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ZestCharcoalCard,
                    border = BorderStroke(1.dp, ZestBorderSubtle),
                    shadowElevation = 18.dp
                ) {
                    CoverArtwork(
                        title = song.title,
                        coverUrl = song.coverUrl,
                        size = 280.dp,
                        cornerRadius = 16.dp
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Song Title, Artist Name, Follow Pill & Like Heart
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            color = ZestWhite,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = song.artistName,
                                color = ZestTextSecondary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable(enabled = song.artistId.isNotBlank()) {
                                    isExpanded = false
                                    viewModel.navigateTo(Screen.ArtistDetail(song.artistId))
                                }
                            )
                            if (song.artistId.isNotBlank()) {
                                Surface(
                                    color = if (isArtistFollowed) ZestCharcoalElevated else ZestBluePrimary,
                                    shape = RoundedCornerShape(50),
                                    border = if (isArtistFollowed) BorderStroke(1.dp, ZestBorderSubtle) else null,
                                    modifier = Modifier.clickable { viewModel.toggleFollowArtist(song.artistId) }
                                ) {
                                    Text(
                                        text = if (isArtistFollowed) "Following" else "Follow",
                                        color = ZestWhite,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { showCommentsDialog = true }) {
                            Icon(
                                imageVector = Icons.Default.ChatBubbleOutline,
                                contentDescription = "Comments",
                                tint = ZestTextSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(
                            onClick = { viewModel.toggleLike(song) },
                            modifier = Modifier.testTag("player_like_button")
                        ) {
                            Icon(
                                imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = if (isLiked) "Unlike" else "Like",
                                tint = if (isLiked) ZestBluePrimary else ZestWhite,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }

                // Playback Status / Buffering / Download Progress
                if (playbackError != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = ZestRed.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, ZestRed.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = ZestRed, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = playbackError ?: "Playback error",
                                color = ZestWhite,
                                fontSize = 11.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else if (isBuffering) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (bufferPercent in 1..99) "Buffering stream ($bufferPercent%)..." else "Buffering audio stream...",
                        color = ZestCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.align(Alignment.Start)
                    )
                } else if (downloadProgress != null) {
                    val dlPct = (downloadProgress * 100).toInt()
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Downloading offline ($dlPct%)...",
                        color = ZestCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.align(Alignment.Start)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Premium Interactive Waveform Progress Bar (Tap & Drag to Seek)
                val progress = if (durationMs > 0) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .pointerInput(durationMs) {
                                detectTapGestures { offset ->
                                    if (durationMs > 0) {
                                        val frac = (offset.x / size.width).coerceIn(0f, 1f)
                                        viewModel.seekTo((frac * durationMs).toLong())
                                    }
                                }
                            }
                            .pointerInput(durationMs) {
                                detectHorizontalDragGestures { change, _ ->
                                    change.consume()
                                    if (durationMs > 0) {
                                        val frac = (change.position.x / size.width).coerceIn(0f, 1f)
                                        viewModel.seekTo((frac * durationMs).toLong())
                                    }
                                }
                            }
                            .testTag("waveform_seek_bar")
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val barCount = 48
                            val barWidth = 3.5.dp.toPx()
                            val spacing = ((size.width - (barCount * barWidth)) / (barCount - 1).coerceAtLeast(1)).coerceAtLeast(1f)

                            val waveformHeights = floatArrayOf(
                                0.24f, 0.36f, 0.50f, 0.44f, 0.65f, 0.78f, 0.56f, 0.72f,
                                0.88f, 0.62f, 0.92f, 0.74f, 0.54f, 0.82f, 0.95f, 0.68f,
                                0.48f, 0.86f, 0.76f, 0.60f, 0.90f, 0.84f, 0.66f, 0.74f,
                                0.94f, 0.70f, 0.56f, 0.80f, 0.68f, 0.88f, 0.78f, 0.62f,
                                0.72f, 0.58f, 0.84f, 0.64f, 0.50f, 0.70f, 0.60f, 0.48f,
                                0.56f, 0.42f, 0.38f, 0.46f, 0.34f, 0.30f, 0.26f, 0.22f
                            )

                            val midY = size.height / 2f
                            for (i in 0 until barCount) {
                                val x = i * (barWidth + spacing)
                                val normalizedProgress = i.toFloat() / (barCount - 1).coerceAtLeast(1)
                                val isPlayed = normalizedProgress <= progress
                                val frac = waveformHeights.getOrElse(i) { 0.5f }
                                val barHeight = (size.height * frac).coerceAtLeast(6.dp.toPx())
                                val topY = midY - (barHeight / 2f)

                                drawRoundRect(
                                    color = if (isPlayed) ZestBluePrimary else Color(0xFF2E2E2E),
                                    topLeft = Offset(x, topY),
                                    size = Size(barWidth, barHeight),
                                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val currSecs = positionMs / 1000
                        val totalSecs = (durationMs / 1000).coerceAtLeast(0)
                        Text(
                            text = "%d:%02d".format(currSecs / 60, currSecs % 60),
                            color = ZestTextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                        if (sleepTimerSecs != null && sleepTimerSecs!! > 0) {
                            Text(
                                text = "Sleep timer %02d:%02d".format(sleepTimerSecs!! / 60, sleepTimerSecs!! % 60),
                                color = ZestCyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = "%d:%02d".format(totalSecs / 60, totalSecs % 60),
                            color = ZestTextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Main Transport Controls: Shuffle | Previous | Play/Pause | Next | Repeat
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { viewModel.toggleShuffle() },
                        modifier = Modifier.testTag("player_shuffle_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (isShuffle) ZestBluePrimary else ZestTextSecondary,
                            modifier = Modifier.size(23.dp)
                        )
                    }

                    IconButton(
                        onClick = { viewModel.playPrevious() },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("player_previous_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipPrevious,
                            contentDescription = "Previous Track",
                            tint = ZestWhite,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    Surface(
                        color = ZestWhite,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(64.dp)
                            .clickable { viewModel.togglePlayPause() }
                            .testTag("player_play_pause_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isBuffering) {
                                CircularProgressIndicator(
                                    color = ZestBluePrimary,
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(28.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = ZestBlack,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { viewModel.playNext() },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("player_next_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = "Next Track",
                            tint = ZestWhite,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    IconButton(
                        onClick = { viewModel.toggleRepeat() },
                        modifier = Modifier.testTag("player_repeat_button")
                    ) {
                        Icon(
                            imageVector = if (isRepeat) Icons.Default.RepeatOne else Icons.Default.Repeat,
                            contentDescription = "Repeat",
                            tint = if (isRepeat) ZestBluePrimary else ZestTextSecondary,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Action Pills: Download | Share | Boost | Playlist
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlayerActionPill(
                        icon = if (song.isOfflineDownloaded) Icons.Default.DownloadDone else Icons.Default.Download,
                        label = if (song.isOfflineDownloaded) "Saved" else "Download",
                        iconTint = if (song.isOfflineDownloaded) ZestGreen else ZestWhite,
                        onClick = { viewModel.downloadSong(song) },
                        modifier = Modifier.weight(1f)
                    )
                    PlayerActionPill(
                        icon = Icons.Default.Share,
                        label = "Share",
                        iconTint = ZestWhite,
                        onClick = { shareTrack(song) },
                        modifier = Modifier.weight(1f)
                    )
                    PlayerActionPill(
                        icon = Icons.Default.Bolt,
                        label = "Boost",
                        iconTint = ZestCyan,
                        onClick = {
                            viewModel.showToast("Boosted ${song.title} across Malawi charts")
                        },
                        modifier = Modifier.weight(1f)
                    )
                    PlayerActionPill(
                        icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                        label = "Playlist",
                        iconTint = ZestBluePrimary,
                        onClick = { showPlaylistPickerDialog = true },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Volume Slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { viewModel.setPlayerVolume(if (playerVolume > 0f) 0f else 1f) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (playerVolume > 0f) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                            contentDescription = "Volume",
                            tint = ZestTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Slider(
                        value = playerVolume,
                        onValueChange = { viewModel.setPlayerVolume(it) },
                        colors = SliderDefaults.colors(
                            thumbColor = ZestWhite,
                            activeTrackColor = ZestBluePrimary,
                            inactiveTrackColor = ZestCharcoalElevated
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Clean Collapsible Audiomod Card
                Surface(
                    color = ZestCharcoalCard,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.8.dp, ZestBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { audiomodExpanded = !audiomodExpanded },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Tune, contentDescription = null, tint = ZestCyan, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Audiomod",
                                    color = ZestWhite,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = audioModEffect.label,
                                    color = if (audioModEffect == AudioModEffect.NORMAL) ZestTextSecondary else ZestBluePrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Icon(
                                imageVector = if (audiomodExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "Toggle Audiomod",
                                tint = ZestTextSecondary
                            )
                        }

                        if (audiomodExpanded) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                AudioModEffect.entries.forEach { effect ->
                                    val isSelected = audioModEffect == effect
                                    Surface(
                                        color = if (isSelected) ZestBluePrimary else ZestCharcoalElevated,
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(0.8.dp, if (isSelected) ZestBluePrimary else ZestBorderSubtle),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { viewModel.setAudioModEffect(effect) }
                                    ) {
                                        Text(
                                            text = effect.label,
                                            color = if (isSelected) ZestWhite else ZestTextSecondary,
                                            fontSize = 10.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Clean Sponsor Strip Inside Player
                playerAdCampaign?.let { ad ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ZestCharcoalCard,
                        border = BorderStroke(0.8.dp, ZestBorderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.recordAdClick(ad.id) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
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
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Campaign,
                                            contentDescription = null,
                                            tint = ZestCyan,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ad.title,
                                        color = ZestWhite,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = ad.description,
                                        color = ZestTextSecondary,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = ZestBluePrimary,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = ad.actionLabel,
                                    color = ZestWhite,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    } else {
        // ====================================================================
        // CLEAN MINI-PLAYER DOCKED ABOVE BOTTOM NAVIGATION
        // ====================================================================
        Surface(
            color = Color(0xFF141414),
            shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
            border = BorderStroke(0.8.dp, ZestBorderSubtle),
            modifier = modifier
                .fillMaxWidth()
                .clickable { isExpanded = true }
                .testTag("mini_player")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                val frac = if (durationMs > 0) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                LinearProgressIndicator(
                    progress = { frac },
                    color = ZestBluePrimary,
                    trackColor = ZestCharcoalElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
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
                            size = 44.dp,
                            cornerRadius = 8.dp
                        )

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.title,
                                color = ZestWhite,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = when {
                                        playbackError != null -> "Stream unavailable"
                                        isBuffering -> "Buffering..."
                                        else -> song.artistName
                                    },
                                    color = when {
                                        playbackError != null -> ZestRed
                                        isBuffering -> ZestCyan
                                        else -> ZestTextSecondary
                                    },
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (sleepTimerSecs != null && sleepTimerSecs!! > 0) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Default.Bedtime,
                                        contentDescription = "Sleep Timer",
                                        tint = ZestCyan,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(
                                        text = "%02d:%02d".format(sleepTimerSecs!! / 60, sleepTimerSecs!! % 60),
                                        color = ZestCyan,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { viewModel.toggleLike(song) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = if (isLiked) "Unlike" else "Like",
                                tint = if (isLiked) ZestBluePrimary else ZestTextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        if (isBuffering) {
                            CircularProgressIndicator(
                                color = ZestBluePrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier
                                    .padding(horizontal = 6.dp)
                                    .size(22.dp)
                            )
                        } else {
                            IconButton(
                                onClick = { viewModel.togglePlayPause() },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = ZestWhite,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = { showSongOptionsDialog = true },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "More Options",
                                tint = ZestTextSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerActionPill(
    icon: ImageVector,
    label: String,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ZestCharcoalCard,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.8.dp, ZestBorderSubtle),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                color = ZestWhite,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PlayerMenuRow(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(text = label, color = ZestWhite, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}
