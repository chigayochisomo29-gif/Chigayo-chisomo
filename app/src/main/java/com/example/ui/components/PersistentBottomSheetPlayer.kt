package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.Song
import com.example.ui.theme.*
import com.example.viewmodel.ZestViewModel

/**
 * Modes for the expanded bottom sheet player view
 */
enum class PlayerExpandedViewMode {
    ARTWORK,
    LYRICS,
    QUEUE
}

/**
 * ViewModel-driven Persistent Bottom Sheet Music Player.
 * Automatically synchronizes with ZestViewModel playback state.
 */
@Composable
fun PersistentBottomSheetPlayer(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    val currentSong by viewModel.currentPlayingSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val currentPosMs by viewModel.currentPositionMs.collectAsState()
    val durationMs by viewModel.durationMs.collectAsState()
    val volume by viewModel.volume.collectAsState()
    val isShuffling by viewModel.isShuffling.collectAsState()
    val isRepeating by viewModel.isRepeating.collectAsState()
    val isExpanded by viewModel.isFullScreenPlayerOpen.collectAsState()
    val queue by viewModel.playbackQueue.collectAsState()

    PersistentBottomSheetPlayer(
        song = currentSong,
        isPlaying = isPlaying,
        currentPosMs = currentPosMs,
        durationMs = durationMs,
        volume = volume,
        isShuffling = isShuffling,
        isRepeating = isRepeating,
        queue = queue,
        isExpanded = isExpanded,
        onExpandChange = { viewModel.setFullScreenPlayer(it) },
        onPlayPause = { viewModel.togglePlayPause() },
        onPrevious = { viewModel.skipPrevious() },
        onNext = { viewModel.skipNext() },
        onSeek = { viewModel.seekTo(it) },
        onVolumeChange = { viewModel.setVolume(it) },
        onToggleShuffle = { viewModel.toggleShuffle() },
        onToggleRepeat = { viewModel.toggleRepeat() },
        onLikeClick = { currentSong?.let { viewModel.toggleLike(it) } },
        onDownloadClick = { currentSong?.let { viewModel.downloadSong(it) } },
        onSongSelectFromQueue = { viewModel.playSong(it, queue) },
        modifier = modifier
    )
}

/**
 * Pure Persistent Bottom Sheet Music Player UI Component.
 * Supports collapsed (docked mini-player) and expanded (rich full-screen sheet) states.
 */
@Composable
fun PersistentBottomSheetPlayer(
    song: Song?,
    isPlaying: Boolean,
    currentPosMs: Long,
    durationMs: Long,
    volume: Float,
    isShuffling: Boolean,
    isRepeating: Boolean,
    queue: List<Song>,
    isExpanded: Boolean,
    onExpandChange: (Boolean) -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onLikeClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onSongSelectFromQueue: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    if (song == null) return

    val progress = (currentPosMs.toFloat() / durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)

    // Handle back button press when bottom sheet is expanded
    BackHandler(enabled = isExpanded) {
        onExpandChange(false)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag("persistent_bottom_sheet_player")
    ) {
        // Collapsed State: Persistent Mini Player
        AnimatedVisibility(
            visible = !isExpanded,
            enter = fadeIn(animationSpec = tween(200)) + slideInVertically(initialOffsetY = { it }),
            exit = fadeOut(animationSpec = tween(150)) + slideOutVertically(targetOffsetY = { it })
        ) {
            PersistentMiniPlayerView(
                song = song,
                isPlaying = isPlaying,
                currentPosMs = currentPosMs,
                durationMs = durationMs,
                progress = progress,
                onSeek = onSeek,
                onExpand = { onExpandChange(true) },
                onPlayPause = onPlayPause,
                onNext = onNext,
                onLike = onLikeClick
            )
        }

        // Expanded State: Bottom Sheet Music Player
        AnimatedVisibility(
            visible = isExpanded,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
            ) + fadeIn(),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(220)
            ) + fadeOut()
        ) {
            ExpandedPlayerBottomSheetContent(
                song = song,
                isPlaying = isPlaying,
                currentPosMs = currentPosMs,
                durationMs = durationMs,
                progress = progress,
                volume = volume,
                isShuffling = isShuffling,
                isRepeating = isRepeating,
                queue = queue,
                onCollapse = { onExpandChange(false) },
                onPlayPause = onPlayPause,
                onPrevious = onPrevious,
                onNext = onNext,
                onSeek = onSeek,
                onVolumeChange = onVolumeChange,
                onToggleShuffle = onToggleShuffle,
                onToggleRepeat = onToggleRepeat,
                onLikeClick = onLikeClick,
                onDownloadClick = onDownloadClick,
                onSongSelectFromQueue = onSongSelectFromQueue
            )
        }
    }
}

/**
 * Collapsed persistent mini-player layout with track info, seekable progress bar, animated equalizer, and controls.
 */
@Composable
private fun PersistentMiniPlayerView(
    song: Song,
    isPlaying: Boolean,
    currentPosMs: Long,
    durationMs: Long,
    progress: Float,
    onSeek: (Long) -> Unit,
    onExpand: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onLike: () -> Unit,
    modifier: Modifier = Modifier
) {
    var dragAccumulator by remember { mutableFloatStateOf(0f) }

    Surface(
        color = ZestNavySurfaceCard.copy(alpha = 0.96f),
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, ZestBorderGlass),
        shadowElevation = 12.dp,
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (dragAccumulator < -40f) {
                            onExpand()
                        }
                        dragAccumulator = 0f
                    },
                    onDragCancel = { dragAccumulator = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        dragAccumulator += dragAmount
                    }
                )
            }
            .clickable { onExpand() }
            .testTag("mini_player_container")
    ) {
        Column {
            // Seekable interactive progress bar updating based on current playback position
            SeekablePlayerProgressBar(
                currentPosMs = currentPosMs,
                durationMs = durationMs,
                onSeek = onSeek,
                barHeight = 3.5.dp,
                activeBarColor = ZestCyan,
                inactiveBarColor = ZestNavyDark,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mini_player_seekable_progress_bar")
            )

            // Centered grab handle pill indicating swipe-up capability
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(ZestTextTertiary.copy(alpha = 0.6f))
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Cover art thumbnail with subtle cyan glow
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .shadow(4.dp, RoundedCornerShape(10.dp))
                ) {
                    CoverArtwork(
                        coverUrl = song.coverUrl,
                        title = song.title,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(10.dp))
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Track Information
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = song.title,
                            color = ZestTextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isPlaying) {
                            Spacer(modifier = Modifier.width(6.dp))
                            AnimatedEqualizerIndicator(
                                isPlaying = true,
                                barColor = ZestCyan,
                                modifier = Modifier.height(12.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = "${song.artistName} • ${formatTime(currentPosMs)} / ${formatTime(durationMs)}",
                        color = ZestTextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Quick Playback Actions
                IconButton(
                    onClick = onLike,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("mini_player_like")
                ) {
                    Icon(
                        imageVector = if (song.isLiked) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = if (song.isLiked) "Unlike" else "Like",
                        tint = if (song.isLiked) Color(0xFFEF4444) else ZestTextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                FilledIconButton(
                    onClick = onPlayPause,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isPlaying) ZestCyan else ZestBluePrimary,
                        contentColor = ZestWhite
                    ),
                    modifier = Modifier
                        .size(42.dp)
                        .testTag("mini_player_play_pause")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        modifier = Modifier.size(24.dp)
                    )
                }

                IconButton(
                    onClick = onNext,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("mini_player_next")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Next Track",
                        tint = ZestTextPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

/**
 * Expanded full bottom sheet music player content.
 * Displays large artwork, detailed track info, seeker, controls, volume, lyrics, and queue.
 */
@Composable
private fun ExpandedPlayerBottomSheetContent(
    song: Song,
    isPlaying: Boolean,
    currentPosMs: Long,
    durationMs: Long,
    progress: Float,
    volume: Float,
    isShuffling: Boolean,
    isRepeating: Boolean,
    queue: List<Song>,
    onCollapse: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onLikeClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onSongSelectFromQueue: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    var viewMode by remember { mutableStateOf(PlayerExpandedViewMode.ARTWORK) }
    var userScrubbingPosition by remember { mutableStateOf<Float?>(null) }

    // Vinyl spinning rotation animation when playing
    val infiniteTransition = rememberInfiniteTransition(label = "vinyl_spin")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "vinyl_rotation"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF0A1832),
                        ZestNavySurface,
                        ZestNavyDark
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 22.dp, vertical = 12.dp)
            .testTag("expanded_player_sheet")
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Drag Handle Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(ZestBorderGlass)
                        .clickable { onCollapse() }
                )
            }

            // Top Header: Dismiss Chevron, Malawian Origin Badge, View Mode Switchers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onCollapse,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("player_collapse_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Collapse Player",
                        tint = ZestWhite,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_zest_logo),
                            contentDescription = "Zest Media Logo",
                            modifier = Modifier.size(16.dp).clip(CircleShape)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "PLAYING FROM MALAWI",
                            color = ZestCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp
                        )
                    }
                    Text(
                        text = "${song.genre} • Zest Audio Engine",
                        color = ZestTextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Lyrics Toggle
                    IconButton(
                        onClick = {
                            viewMode = if (viewMode == PlayerExpandedViewMode.LYRICS) {
                                PlayerExpandedViewMode.ARTWORK
                            } else {
                                PlayerExpandedViewMode.LYRICS
                            }
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("player_lyrics_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                            contentDescription = "Toggle Lyrics",
                            tint = if (viewMode == PlayerExpandedViewMode.LYRICS) ZestCyan else ZestTextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    // Up Next Queue Toggle
                    IconButton(
                        onClick = {
                            viewMode = if (viewMode == PlayerExpandedViewMode.QUEUE) {
                                PlayerExpandedViewMode.ARTWORK
                            } else {
                                PlayerExpandedViewMode.QUEUE
                            }
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("player_queue_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlaylistPlay,
                            contentDescription = "Up Next Queue",
                            tint = if (viewMode == PlayerExpandedViewMode.QUEUE) ZestCyan else ZestTextSecondary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Middle Section: Artwork / Lyrics / Queue View
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                when (viewMode) {
                    PlayerExpandedViewMode.ARTWORK -> {
                        // High-Fidelity Album Artwork View
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.88f)
                                .aspectRatio(1f)
                                .shadow(24.dp, RoundedCornerShape(24.dp), ambientColor = ZestCyan.copy(alpha = 0.3f))
                                .clip(RoundedCornerShape(24.dp))
                                .border(1.5.dp, ZestBorderGlass, RoundedCornerShape(24.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            CoverArtwork(
                                coverUrl = song.coverUrl,
                                title = song.title,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(if (isPlaying) Modifier.rotate(rotation * 0.05f) else Modifier),
                                shape = RoundedCornerShape(24.dp)
                            )

                            // Official Zest logo center badge
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF070D18))
                                    .border(1.5.dp, ZestCyan, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_zest_logo),
                                    contentDescription = "Zest Media Logo",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                )
                            }
                        }
                    }

                    PlayerExpandedViewMode.LYRICS -> {
                        // Scrollable Lyrics View
                        GlassBox(
                            modifier = Modifier.fillMaxSize(),
                            backgroundColor = ZestNavySurfaceCard.copy(alpha = 0.9f)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(20.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Official Lyrics",
                                        color = ZestCyan,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                    Text(
                                        text = "Malawi Acoustic Ver.",
                                        color = ZestTextTertiary,
                                        fontSize = 11.sp
                                    )
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                val defaultLyrics = """
                                    [Intro - Chichewa Melody]
                                    Zest Media beat dropped in Malawi
                                    Mverani nyimbo zokoma za m'dziko lathu...
                                    
                                    [Chorus]
                                    Tili pamodzi ndi nyimbo zabwino
                                    Mwezi wawala pa Nyanja ya Malawi
                                    Lowani mudzi, imbirani nyimbo
                                    Zest Media ikupereka chisangalalo!
                                    
                                    [Verse 1]
                                    Kachere kamveka mumtima
                                    Kanthu kena kosangalatsa
                                    Akapolo amakono amvetsere
                                    Zikomo kwambiri pamoyo wathu
                                    
                                    [Chorus]
                                    Tili pamodzi ndi nyimbo zabwino
                                    Mwezi wawala pa Nyanja ya Malawi
                                    Lowani mudzi, imbirani nyimbo
                                    Zest Media ikupereka chisangalalo!
                                """.trimIndent()

                                Text(
                                    text = song.lyrics ?: defaultLyrics,
                                    color = ZestTextPrimary,
                                    fontSize = 15.sp,
                                    lineHeight = 26.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    PlayerExpandedViewMode.QUEUE -> {
                        // Up Next Queue View
                        GlassBox(
                            modifier = Modifier.fillMaxSize(),
                            backgroundColor = ZestNavySurfaceCard.copy(alpha = 0.9f)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = "Up Next Queue (${queue.size} tracks)",
                                    color = ZestCyan,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )

                                Spacer(modifier = Modifier.height(10.dp))

                                if (queue.isEmpty()) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Queue is empty. Select songs from catalog.",
                                            color = ZestTextSecondary,
                                            fontSize = 13.sp
                                        )
                                    }
                                } else {
                                    LazyColumn(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        itemsIndexed(queue) { idx, qSong ->
                                            val isCurrentInQueue = qSong.id == song.id
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(
                                                        if (isCurrentInQueue) ZestBlueDark.copy(alpha = 0.5f) else Color.Transparent
                                                    )
                                                    .clickable { onSongSelectFromQueue(qSong) }
                                                    .padding(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "${idx + 1}",
                                                    color = if (isCurrentInQueue) ZestCyan else ZestTextTertiary,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.width(24.dp)
                                                )

                                                CoverArtwork(
                                                    coverUrl = qSong.coverUrl,
                                                    title = qSong.title,
                                                    modifier = Modifier
                                                        .size(36.dp)
                                                        .clip(RoundedCornerShape(6.dp))
                                                )

                                                Spacer(modifier = Modifier.width(10.dp))

                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = qSong.title,
                                                        color = if (isCurrentInQueue) ZestCyan else ZestTextPrimary,
                                                        fontSize = 13.sp,
                                                        fontWeight = if (isCurrentInQueue) FontWeight.Bold else FontWeight.Medium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = qSong.artistName,
                                                        color = ZestTextSecondary,
                                                        fontSize = 11.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }

                                                if (isCurrentInQueue) {
                                                    Icon(
                                                        imageVector = Icons.Default.GraphicEq,
                                                        contentDescription = "Currently Playing",
                                                        tint = ZestCyan,
                                                        modifier = Modifier.size(18.dp)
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
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Track Title, Artist, Malawian Verification Badge, & Actions Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        color = ZestWhite,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("player_expanded_title")
                    )

                    Spacer(modifier = Modifier.height(3.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = song.artistName,
                            color = ZestCyan,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Verified Malawian Artist",
                            tint = ZestCyan,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "• ${song.genre}",
                            color = ZestTextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Like Button
                    IconButton(
                        onClick = onLikeClick,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("player_like_button")
                    ) {
                        Icon(
                            imageVector = if (song.isLiked) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (song.isLiked) "Unlike" else "Like",
                            tint = if (song.isLiked) Color(0xFFEF4444) else ZestTextSecondary,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    // Download Button
                    IconButton(
                        onClick = onDownloadClick,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("player_download_button")
                    ) {
                        Icon(
                            imageVector = if (song.isDownloaded) Icons.Default.CheckCircle else Icons.Default.Download,
                            contentDescription = if (song.isDownloaded) "Downloaded" else "Download Offline",
                            tint = if (song.isDownloaded) ZestGreen else ZestTextSecondary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Time Scrubber & Position Display
            Column(modifier = Modifier.fillMaxWidth()) {
                val effectiveProgress = userScrubbingPosition ?: progress

                Slider(
                    value = effectiveProgress,
                    onValueChange = { userScrubbingPosition = it },
                    onValueChangeFinished = {
                        userScrubbingPosition?.let { scrubPos ->
                            val targetMs = (scrubPos * durationMs).toLong()
                            onSeek(targetMs)
                            userScrubbingPosition = null
                        }
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = ZestCyan,
                        activeTrackColor = ZestCyan,
                        inactiveTrackColor = ZestNavySurfaceElevated
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .testTag("player_seek_slider")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val displayPosMs = if (userScrubbingPosition != null) {
                        (userScrubbingPosition!! * durationMs).toLong()
                    } else {
                        currentPosMs
                    }

                    Text(
                        text = formatTime(displayPosMs),
                        color = ZestTextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )

                    Text(
                        text = formatTime(durationMs),
                        color = ZestTextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Primary Playback Controls: Shuffle, Previous, Big Play/Pause, Next, Repeat
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Shuffle Button
                IconButton(
                    onClick = onToggleShuffle,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("player_shuffle_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (isShuffling) ZestCyan else ZestTextSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Previous Track Button
                IconButton(
                    onClick = onPrevious,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("player_prev_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = "Previous Track",
                        tint = ZestWhite,
                        modifier = Modifier.size(32.dp)
                    )
                }

                // Prominent Play/Pause Button
                FilledIconButton(
                    onClick = onPlayPause,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = ZestBluePrimary,
                        contentColor = ZestWhite
                    ),
                    modifier = Modifier
                        .size(68.dp)
                        .shadow(12.dp, CircleShape, ambientColor = ZestCyan.copy(alpha = 0.4f))
                        .border(2.dp, ZestCyan, CircleShape)
                        .testTag("player_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        modifier = Modifier.size(36.dp)
                    )
                }

                // Next Track Button
                IconButton(
                    onClick = onNext,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("player_next_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Next Track",
                        tint = ZestWhite,
                        modifier = Modifier.size(32.dp)
                    )
                }

                // Repeat Mode Button
                IconButton(
                    onClick = onToggleRepeat,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("player_repeat_button")
                ) {
                    Icon(
                        imageVector = if (isRepeating) Icons.Default.RepeatOne else Icons.Default.Repeat,
                        contentDescription = "Repeat",
                        tint = if (isRepeating) ZestCyan else ZestTextSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Volume Control & Audio Quality Badge Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (volume > 0f) onVolumeChange(0f) else onVolumeChange(0.8f)
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (volume <= 0.05f) Icons.Default.VolumeOff else if (volume < 0.5f) Icons.Default.VolumeDown else Icons.Default.VolumeUp,
                        contentDescription = "Mute / Unmute",
                        tint = ZestTextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Slider(
                    value = volume,
                    onValueChange = onVolumeChange,
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = ZestCyan,
                        activeTrackColor = ZestCyan,
                        inactiveTrackColor = ZestNavySurfaceElevated
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(20.dp)
                        .testTag("player_volume_slider")
                )

                Spacer(modifier = Modifier.width(10.dp))

                // High-Res Audio Badge
                Surface(
                    color = ZestNavySurfaceElevated,
                    shape = RoundedCornerShape(6.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ZestBorderGlass)
                ) {
                    Text(
                        text = "320 KBPS HI-FI",
                        color = ZestCyan,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

/**
 * Animated Equalizer Indicator featuring oscillating vertical bars.
 */
@Composable
fun AnimatedEqualizerIndicator(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    barColor: Color = ZestCyan
) {
    val infiniteTransition = rememberInfiniteTransition(label = "equalizer")

    val bar1Height by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bar1"
    )

    val bar2Height by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bar2"
    )

    val bar3Height by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bar3"
    )

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        val h1 = if (isPlaying) bar1Height else 0.4f
        val h2 = if (isPlaying) bar2Height else 0.7f
        val h3 = if (isPlaying) bar3Height else 0.3f

        Box(
            modifier = Modifier
                .width(2.5.dp)
                .fillMaxHeight(h1)
                .clip(CircleShape)
                .background(barColor)
        )
        Box(
            modifier = Modifier
                .width(2.5.dp)
                .fillMaxHeight(h2)
                .clip(CircleShape)
                .background(barColor)
        )
        Box(
            modifier = Modifier
                .width(2.5.dp)
                .fillMaxHeight(h3)
                .clip(CircleShape)
                .background(barColor)
        )
    }
}

/**
 * Helper function to format milliseconds to mm:ss timestamp.
 */
fun formatTime(millis: Long): String {
    val totalSeconds = (millis / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format("%02d:%02d", minutes, seconds)
}

/**
 * Interactive Seekable Progress Bar for the Persistent Player.
 *
 * - Smoothly updates in real time based on audio playback position.
 * - Supports direct tap-to-seek and horizontal drag scrubbing.
 * - Expands height smoothly with active cyan thumb and animated time badge during scrubbing.
 * - Generous touch hit target (minimum 28.dp) while maintaining a sleek, modern visual profile.
 */
@Composable
fun SeekablePlayerProgressBar(
    currentPosMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    barHeight: Dp = 4.dp,
    activeBarColor: Color = ZestCyan,
    inactiveBarColor: Color = ZestNavyDark,
    showThumbOnScrub: Boolean = true,
    showTimeTooltip: Boolean = true
) {
    val safeDuration = durationMs.coerceAtLeast(1L)
    val playbackRatio = (currentPosMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubRatio by remember { mutableFloatStateOf(0f) }
    var barWidthPx by remember { mutableFloatStateOf(1f) }

    val displayRatio = if (isScrubbing) scrubRatio else playbackRatio
    val targetPosMs = (displayRatio * safeDuration).toLong()

    val animatedHeight by animateDpAsState(
        targetValue = if (isScrubbing) (barHeight + 3.dp) else barHeight,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "progressBarHeight"
    )

    val thumbSize by animateDpAsState(
        targetValue = if (isScrubbing) 14.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium),
        label = "thumbSize"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp) // Generous touch target
            .onSizeChanged { barWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(safeDuration) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isScrubbing = true
                    scrubRatio = (down.position.x / barWidthPx).coerceIn(0f, 1f)

                    var pointer = down
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointer.id } ?: break
                        if (change.pressed) {
                            change.consume()
                            scrubRatio = (change.position.x / barWidthPx).coerceIn(0f, 1f)
                        } else {
                            // Touch released -> seek to chosen position
                            val finalTargetMs = (scrubRatio * safeDuration).toLong()
                            onSeek(finalTargetMs)
                            isScrubbing = false
                            break
                        }
                    }
                }
            }
            .testTag("seekable_progress_bar"),
        contentAlignment = Alignment.CenterStart
    ) {
        // Inactive background track
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(animatedHeight)
                .clip(CircleShape)
                .background(inactiveBarColor)
        )

        // Active progress track with subtle gradient glow
        Box(
            modifier = Modifier
                .fillMaxWidth(displayRatio)
                .height(animatedHeight)
                .clip(CircleShape)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            ZestBluePrimary,
                            activeBarColor
                        )
                    )
                )
        )

        // Glowing Thumb Indicator (appears smoothly when scrubbing)
        if (showThumbOnScrub && thumbSize > 0.dp) {
            val density = LocalDensity.current
            val thumbXPx = barWidthPx * displayRatio
            val thumbXDp = with(density) { thumbXPx.toDp() }

            Box(
                modifier = Modifier
                    .offset(x = (thumbXDp - (thumbSize / 2)).coerceAtLeast(0.dp))
                    .size(thumbSize)
                    .shadow(6.dp, CircleShape, ambientColor = ZestCyan, spotColor = ZestCyan)
                    .clip(CircleShape)
                    .background(ZestWhite)
                    .border(2.dp, ZestCyan, CircleShape)
            )
        }

        // Floating timestamp tooltip badge while scrubbing
        if (isScrubbing && showTimeTooltip) {
            val density = LocalDensity.current
            val thumbXPx = barWidthPx * displayRatio
            val thumbXDp = with(density) { thumbXPx.toDp() }

            Surface(
                color = ZestNavySurfaceElevated.copy(alpha = 0.95f),
                shape = RoundedCornerShape(8.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, ZestCyan),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .offset(
                        x = (thumbXDp - 40.dp).coerceIn(4.dp, with(density) { (barWidthPx - 90f).toDp().coerceAtLeast(4.dp) }),
                        y = (-32).dp
                    )
            ) {
                Text(
                    text = "${formatTime(targetPosMs)} / ${formatTime(safeDuration)}",
                    color = ZestWhite,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}
