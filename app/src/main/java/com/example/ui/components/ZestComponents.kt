package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.Artist
import com.example.data.model.Playlist
import com.example.data.model.Song
import com.example.ui.theme.*

@Composable
fun GlassBox(
    modifier: Modifier = Modifier,
    backgroundColor: Color = if (LocalIsDarkTheme.current) ZestNavySurfaceCard.copy(alpha = 0.85f) else ZestLightSurface.copy(alpha = 0.95f),
    borderColor: Color = if (LocalIsDarkTheme.current) ZestBorderGlass else ZestLightBorderGlass,
    shape: RoundedCornerShape = RoundedCornerShape(16.dp),
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(backgroundColor)
            .border(1.dp, borderColor, shape),
        content = content
    )
}

@Composable
fun CoverArtwork(
    coverUrl: String?,
    title: String,
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(12.dp)
) {
    val resId = when (coverUrl) {
        "res_hero_banner" -> R.drawable.hero_banner_1790860401082
        "res_album_mw" -> R.drawable.album_art_mw_1790860413007
        "res_artist_avatar" -> R.drawable.artist_avatar_1790860424061
        else -> null
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        ZestBlueDark,
                        ZestNavySurfaceElevated,
                        Color(0xFF0F2B5C)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        if (resId != null) {
            androidx.compose.foundation.Image(
                painter = painterResource(id = resId),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Elegant fallback with musical waveform / note
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = ZestBlueLighter.copy(alpha = 0.9f),
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = title.take(2).uppercase(),
                    color = ZestWhite.copy(alpha = 0.7f),
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun SongCardVertical(
    song: Song,
    isPlaying: Boolean,
    onPlayClick: () -> Unit,
    onSongClick: () -> Unit,
    onLikeClick: () -> Unit,
    onAddToPlaylistClick: () -> Unit,
    onDownloadClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }

    GlassBox(
        modifier = modifier
            .width(160.dp)
            .clickable { onSongClick() }
            .testTag("song_card_${song.id}")
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(12.dp))
            ) {
                CoverArtwork(
                    coverUrl = song.coverUrl,
                    title = song.title,
                    modifier = Modifier.fillMaxSize()
                )

                // Play action overlay
                FilledIconButton(
                    onClick = onPlayClick,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isPlaying) ZestCyan else ZestBluePrimary,
                        contentColor = ZestWhite
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(36.dp)
                        .testTag("play_button_${song.id}")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Play ${song.title}",
                        modifier = Modifier.size(20.dp)
                    )
                }

                if (song.isDownloaded) {
                    Surface(
                        color = ZestNavyDark.copy(alpha = 0.8f),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .size(22.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DownloadDone,
                            contentDescription = "Downloaded",
                            tint = ZestGreen,
                            modifier = Modifier.padding(3.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = song.title,
                color = ZestTextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = song.artistName,
                color = ZestTextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onLikeClick,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = if (song.isLiked) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Like",
                        tint = if (song.isLiked) Color(0xFFEF4444) else ZestTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "More Options",
                            tint = ZestTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        modifier = Modifier.background(ZestNavySurfaceCard)
                    ) {
                        DropdownMenuItem(
                            text = { Text("Add to Playlist", color = ZestTextPrimary) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, null, tint = ZestBlueLighter) },
                            onClick = {
                                showMenu = false
                                onAddToPlaylistClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (song.isDownloaded) "Downloaded" else "Download Offline", color = ZestTextPrimary) },
                            leadingIcon = { Icon(if (song.isDownloaded) Icons.Default.Check else Icons.Default.Download, null, tint = ZestCyan) },
                            onClick = {
                                showMenu = false
                                onDownloadClick()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SongRowItem(
    song: Song,
    isPlaying: Boolean,
    onSongClick: () -> Unit,
    onPlayClick: () -> Unit,
    onLikeClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onSongClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("song_row_${song.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoverArtwork(
            coverUrl = song.coverUrl,
            title = song.title,
            modifier = Modifier.size(50.dp)
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = if (isPlaying) ZestCyan else ZestTextPrimary,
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
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = " • ${song.genre}",
                    color = ZestTextTertiary,
                    fontSize = 11.sp
                )
                if (song.isDownloaded) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.DownloadDone,
                        contentDescription = "Offline Available",
                        tint = ZestGreen,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }

        IconButton(onClick = onLikeClick, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = if (song.isLiked) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = "Like",
                tint = if (song.isLiked) Color(0xFFEF4444) else ZestTextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }

        IconButton(onClick = onPlayClick, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.PauseCircle else Icons.Default.PlayCircle,
                contentDescription = "Play/Pause",
                tint = if (isPlaying) ZestCyan else ZestBluePrimary,
                modifier = Modifier.size(26.dp)
            )
        }

        IconButton(onClick = onMoreClick, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = "More",
                tint = ZestTextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun ArtistCard(
    artist: Artist,
    onArtistClick: () -> Unit,
    onFollowClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .width(115.dp)
            .clickable { onArtistClick() }
            .testTag("artist_card_${artist.id}")
    ) {
        Box(
            modifier = Modifier
                .size(92.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(ZestBlueElectric, ZestNavySurfaceElevated)
                    )
                )
                .border(2.dp, if (artist.isFeatured) ZestCyan else ZestBorderGlass, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            val resId = when (artist.avatarUrl) {
                "res_artist_avatar" -> R.drawable.artist_avatar_1790860424061
                "res_artist_gwamba" -> R.drawable.img_artist_gwamba_1791963358884
                "res_artist_zeze" -> R.drawable.img_artist_zeze_1791963393822
                "res_artist_sangie" -> R.drawable.img_artist_sangie_1791963375956
                else -> null
            }

            if (resId != null) {
                androidx.compose.foundation.Image(
                    painter = painterResource(id = resId),
                    contentDescription = artist.artistName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = artist.artistName.take(2).uppercase(),
                    color = ZestWhite,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
            }

            if (artist.verified) {
                Surface(
                    color = ZestBluePrimary,
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Verified,
                        contentDescription = "Verified Artist",
                        tint = ZestWhite,
                        modifier = Modifier.padding(3.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = artist.artistName,
            color = ZestTextPrimary,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Text(
            text = "${artist.followersCount / 1000}k fans",
            color = ZestTextSecondary,
            fontSize = 11.sp
        )

        Spacer(modifier = Modifier.height(4.dp))

        Button(
            onClick = onFollowClick,
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (artist.isFollowed) ZestNavySurfaceCard else ZestBluePrimary.copy(alpha = 0.8f),
                contentColor = if (artist.isFollowed) ZestCyan else ZestWhite
            ),
            modifier = Modifier.height(26.dp)
        ) {
            Text(
                text = if (artist.isFollowed) "Following" else "Follow",
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun PersistentMiniPlayer(
    song: Song?,
    isPlaying: Boolean,
    progress: Float,
    currentPosMs: Long = 0L,
    durationMs: Long = 0L,
    onSeek: (Long) -> Unit = {},
    onPlayerClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onNextClick: () -> Unit,
    onLikeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (song == null) return

    Surface(
        color = ZestNavySurfaceCard.copy(alpha = 0.96f),
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, ZestBorderGlass),
        modifier = modifier
            .fillMaxWidth()
            .clickable { onPlayerClick() }
            .testTag("persistent_mini_player")
    ) {
        Column {
            // Seekable progress bar at the very top of mini player
            SeekablePlayerProgressBar(
                currentPosMs = currentPosMs,
                durationMs = durationMs,
                onSeek = onSeek,
                barHeight = 3.5.dp,
                activeBarColor = ZestCyan,
                inactiveBarColor = ZestNavyDark,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CoverArtwork(
                    coverUrl = song.coverUrl,
                    title = song.title,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(8.dp))
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        color = ZestTextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${song.artistName} • Malawi",
                        color = ZestTextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(onClick = onLikeClick, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = if (song.isLiked) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Like",
                        tint = if (song.isLiked) Color(0xFFEF4444) else ZestTextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }

                FilledIconButton(
                    onClick = onPlayPauseClick,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = ZestBluePrimary,
                        contentColor = ZestWhite
                    ),
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Play/Pause",
                        modifier = Modifier.size(22.dp)
                    )
                }

                IconButton(onClick = onNextClick, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Next Track",
                        tint = ZestTextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun FullScreenPlayerSheet(
    song: Song?,
    isPlaying: Boolean,
    currentPosMs: Long,
    durationMs: Long,
    volume: Float,
    isShuffling: Boolean,
    isRepeating: Boolean,
    onClose: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onLikeClick: () -> Unit,
    onDownloadClick: () -> Unit
) {
    if (song == null) return

    val progress = (currentPosMs.toFloat() / durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    var showLyrics by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF0F1E3D),
                        ZestNavySurface,
                        ZestNavyDark
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp)
            .testTag("full_screen_player")
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Dismiss",
                        tint = ZestWhite,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "PLAYING FROM MALAWI",
                        color = ZestCyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = song.genre,
                        color = ZestTextSecondary,
                        fontSize = 12.sp
                    )
                }

                IconButton(onClick = { showLyrics = !showLyrics }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                        contentDescription = "Toggle Lyrics",
                        tint = if (showLyrics) ZestCyan else ZestWhite
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (showLyrics) {
                // Lyrics view
                GlassBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(vertical = 8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp)
                    ) {
                        Text(
                            text = "Song Lyrics",
                            color = ZestCyan,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = song.lyrics ?: "Lyrics for this Malawian release are being transcribed.\nEnjoy the beat and authentic instrumentation!",
                            color = ZestTextPrimary,
                            lineHeight = 26.sp,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            } else {
                // Large Vinyl / Cover art
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .padding(16.dp)
                        .shadow(24.dp, RoundedCornerShape(20.dp), spotColor = ZestBlueElectric)
                        .clip(RoundedCornerShape(20.dp))
                ) {
                    CoverArtwork(
                        coverUrl = song.coverUrl,
                        title = song.title,
                        modifier = Modifier.fillMaxSize(),
                        shape = RoundedCornerShape(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Title & Artist & Quick actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        color = ZestWhite,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = song.artistName,
                        color = ZestBlueLighter,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(onClick = onLikeClick) {
                    Icon(
                        imageVector = if (song.isLiked) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Like",
                        tint = if (song.isLiked) Color(0xFFEF4444) else ZestWhite,
                        modifier = Modifier.size(26.dp)
                    )
                }

                IconButton(onClick = onDownloadClick) {
                    Icon(
                        imageVector = if (song.isDownloaded) Icons.Default.DownloadDone else Icons.Default.Download,
                        contentDescription = "Download",
                        tint = if (song.isDownloaded) ZestGreen else ZestCyan,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Seek slider
            Slider(
                value = progress,
                onValueChange = { frac ->
                    onSeek((frac * durationMs).toLong())
                },
                colors = SliderDefaults.colors(
                    thumbColor = ZestCyan,
                    activeTrackColor = ZestBluePrimary,
                    inactiveTrackColor = ZestNavySurfaceElevated
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatMs(currentPosMs),
                    color = ZestTextSecondary,
                    fontSize = 12.sp
                )
                Text(
                    text = formatMs(durationMs),
                    color = ZestTextSecondary,
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Playback controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (isShuffling) ZestCyan else ZestTextSecondary
                    )
                }

                IconButton(onClick = onPrevious) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = "Previous Track",
                        tint = ZestWhite,
                        modifier = Modifier.size(34.dp)
                    )
                }

                FilledIconButton(
                    onClick = onPlayPause,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = ZestBluePrimary,
                        contentColor = ZestWhite
                    ),
                    modifier = Modifier.size(64.dp)
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Play/Pause",
                        modifier = Modifier.size(36.dp)
                    )
                }

                IconButton(onClick = onNext) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Next Track",
                        tint = ZestWhite,
                        modifier = Modifier.size(34.dp)
                    )
                }

                IconButton(onClick = onToggleRepeat) {
                    Icon(
                        imageVector = Icons.Default.Repeat,
                        contentDescription = "Repeat",
                        tint = if (isRepeating) ZestCyan else ZestTextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Volume slider
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.VolumeMute,
                    contentDescription = "Min Volume",
                    tint = ZestTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Slider(
                    value = volume,
                    onValueChange = onVolumeChange,
                    colors = SliderDefaults.colors(
                        thumbColor = ZestWhite,
                        activeTrackColor = ZestBlueLighter,
                        inactiveTrackColor = ZestNavySurfaceElevated
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                )
                Icon(
                    imageVector = Icons.Default.VolumeUp,
                    contentDescription = "Max Volume",
                    tint = ZestTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

fun formatMs(ms: Long): String {
    val totalSec = ms / 1000
    val minutes = totalSec / 60
    val seconds = totalSec % 60
    return String.format("%02d:%02d", minutes, seconds)
}

@Composable
fun FeaturedArtistVerticalCard(
    artist: Artist,
    onArtistClick: () -> Unit,
    onFollowClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ZestNavySurfaceCard.copy(alpha = 0.85f),
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (artist.isFeatured) ZestCyan.copy(alpha = 0.35f) else ZestBorderGlass
        ),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onArtistClick() }
            .testTag("featured_artist_item_${artist.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Artist Avatar with dynamic image
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(ZestBlueElectric, ZestNavySurfaceElevated)
                            )
                        )
                        .border(
                            2.dp,
                            if (artist.isFeatured) ZestCyan else ZestBlueLighter.copy(alpha = 0.5f),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    val resId = when (artist.avatarUrl) {
                        "res_artist_avatar" -> R.drawable.artist_avatar_1790860424061
                        "res_artist_gwamba" -> R.drawable.img_artist_gwamba_1791963358884
                        "res_artist_zeze" -> R.drawable.img_artist_zeze_1791963393822
                        "res_artist_sangie" -> R.drawable.img_artist_sangie_1791963375956
                        else -> null
                    }

                    if (resId != null) {
                        androidx.compose.foundation.Image(
                            painter = painterResource(id = resId),
                            contentDescription = artist.artistName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = artist.artistName.take(2).uppercase(),
                            color = ZestWhite,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    }

                    if (artist.verified) {
                        Surface(
                            color = ZestBluePrimary,
                            shape = CircleShape,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(20.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = "Verified Artist",
                                tint = ZestWhite,
                                modifier = Modifier.padding(2.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = artist.artistName,
                            color = ZestWhite,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (artist.isFeatured) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                color = ZestCyan.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(6.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, ZestCyan.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = "FEATURED",
                                    color = ZestCyan,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = artist.primaryGenre,
                            color = ZestBlueLighter,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = " • 🇲🇼 ${artist.topCity}",
                            color = ZestTextSecondary,
                            fontSize = 11.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    Text(
                        text = "${String.format("%,d", artist.followersCount)} followers • ${String.format("%,d", artist.monthlyListeners)} monthly",
                        color = ZestTextTertiary,
                        fontSize = 11.sp
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Follow button
                Button(
                    onClick = onFollowClick,
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (artist.isFollowed) ZestNavySurfaceElevated else ZestBluePrimary,
                        contentColor = if (artist.isFollowed) ZestCyan else ZestWhite
                    ),
                    border = if (artist.isFollowed) androidx.compose.foundation.BorderStroke(1.dp, ZestCyan.copy(alpha = 0.5f)) else null,
                    modifier = Modifier.height(32.dp)
                ) {
                    Text(
                        text = if (artist.isFollowed) "Following" else "Follow",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (artist.bio.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = artist.bio,
                    color = ZestTextSecondary,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 16.sp
                )
            }
        }
    }
}

@Composable
fun TrendingTrackVerticalCard(
    song: Song,
    rank: Int,
    isPlaying: Boolean,
    onPlayClick: () -> Unit,
    onSongClick: () -> Unit,
    onLikeClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showDropdown by remember { mutableStateOf(false) }

    Surface(
        color = if (isPlaying) ZestBluePrimary.copy(alpha = 0.15f) else ZestNavySurfaceCard.copy(alpha = 0.75f),
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (isPlaying) ZestCyan.copy(alpha = 0.5f) else ZestBorderGlass.copy(alpha = 0.5f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onSongClick() }
            .testTag("trending_track_item_${song.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Rank badge (#1, #2, #3, ...)
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(
                        when (rank) {
                            1 -> Brush.radialGradient(listOf(Color(0xFFFBBF24), Color(0xFFD97706)))
                            2 -> Brush.radialGradient(listOf(Color(0xFFE2E8F0), Color(0xFF94A3B8)))
                            3 -> Brush.radialGradient(listOf(Color(0xFFFDBA74), Color(0xFFC2410C)))
                            else -> Brush.radialGradient(listOf(ZestNavySurfaceElevated, ZestNavyDark))
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$rank",
                    color = if (rank <= 3) ZestNavyDark else ZestBlueLighter,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Cover artwork
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(8.dp))
            ) {
                CoverArtwork(
                    coverUrl = song.coverUrl,
                    title = song.title,
                    modifier = Modifier.fillMaxSize()
                )
                if (isPlaying) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = "Playing",
                            tint = ZestCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Title and details
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    color = if (isPlaying) ZestCyan else ZestWhite,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = song.artistName,
                        color = ZestTextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = " • 🔥 ${song.playCount / 1000}k",
                        color = ZestAmber,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Quick Play / Pause Button
            IconButton(
                onClick = onPlayClick,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.PauseCircle else Icons.Default.PlayCircle,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = if (isPlaying) ZestCyan else ZestBluePrimary,
                    modifier = Modifier.size(28.dp)
                )
            }

            // Like Button
            IconButton(
                onClick = onLikeClick,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = if (song.isLiked) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = "Like",
                    tint = if (song.isLiked) Color(0xFFEF4444) else ZestTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            // More Options Dropdown
            Box {
                IconButton(
                    onClick = { showDropdown = true },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Options",
                        tint = ZestTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                DropdownMenu(
                    expanded = showDropdown,
                    onDismissRequest = { showDropdown = false },
                    modifier = Modifier.background(ZestNavySurfaceCard)
                ) {
                    DropdownMenuItem(
                        text = { Text("Song Details", color = ZestWhite) },
                        leadingIcon = { Icon(Icons.Default.Info, null, tint = ZestCyan) },
                        onClick = {
                            showDropdown = false
                            onSongClick()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Add to Playlist", color = ZestWhite) },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, null, tint = ZestBlueLighter) },
                        onClick = {
                            showDropdown = false
                            onMoreClick()
                        }
                    )
                }
            }
        }
    }
}

