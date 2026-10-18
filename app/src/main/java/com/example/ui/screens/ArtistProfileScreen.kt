package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.CoverArtwork
import com.example.ui.components.GlassBox
import com.example.ui.components.SongRowItem
import com.example.ui.theme.*
import com.example.viewmodel.ZestViewModel

@Composable
fun ArtistProfileScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    BackHandler {
        viewModel.navigateBack()
    }

    val selectedArtist by viewModel.selectedArtist.collectAsState()
    val songs by viewModel.songs.collectAsState()
    val currentPlayingSong by viewModel.currentPlayingSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()

    val artist = selectedArtist ?: return

    val artistSongs = remember(artist, songs) {
        songs.filter { it.artistId == artist.id || it.artistName.equals(artist.artistName, ignoreCase = true) }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ZestNavyDark)
            .testTag("artist_profile_screen"),
        contentPadding = PaddingValues(bottom = 120.dp)
    ) {
        // Hero Header with Avatar & Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
            ) {
                // Background gradient / banner
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFF132F66),
                                    Color(0xFF0F1B35),
                                    ZestNavyDark
                                )
                            )
                        )
                )

                IconButton(
                    onClick = { viewModel.navigateBack() },
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = ZestWhite
                    )
                }

                // Centered Avatar
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(100.dp)
                            .clip(CircleShape)
                            .background(ZestBluePrimary)
                            .border(3.dp, ZestCyan, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        val avatarRes = when (artist.avatarUrl) {
                            "res_artist_avatar" -> R.drawable.artist_avatar_1790860424061
                            "res_artist_gwamba" -> R.drawable.img_artist_gwamba_1791963358884
                            "res_artist_zeze" -> R.drawable.img_artist_zeze_1791963393822
                            "res_artist_sangie" -> R.drawable.img_artist_sangie_1791963375956
                            else -> null
                        }

                        if (avatarRes != null) {
                            Image(
                                painter = painterResource(id = avatarRes),
                                contentDescription = artist.artistName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = artist.artistName.take(2).uppercase(),
                                color = ZestWhite,
                                fontWeight = FontWeight.Bold,
                                fontSize = 28.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = artist.artistName,
                            color = ZestWhite,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (artist.verified) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = "Verified Artist",
                                tint = ZestCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Text(
                        text = "${artist.primaryGenre} • ${artist.topCity}, Malawi",
                        color = ZestTextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // Stats Bar (Followers, Listeners, Streams)
        item {
            GlassBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ArtistStatColumn(
                        label = "Followers",
                        value = "${artist.followersCount / 1000}k"
                    )
                    ArtistStatColumn(
                        label = "Monthly",
                        value = "${artist.monthlyListeners / 1000}k"
                    )
                    ArtistStatColumn(
                        label = "Tracks",
                        value = "${artistSongs.size}"
                    )
                    ArtistStatColumn(
                        label = "Top City",
                        value = artist.topCity
                    )
                }
            }
        }

        // Action row: Play All, Follow button
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { viewModel.toggleArtistFollow(artist.id) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (artist.isFollowed) ZestNavySurfaceElevated else ZestBluePrimary,
                        contentColor = if (artist.isFollowed) ZestCyan else ZestWhite
                    ),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Icon(
                        imageVector = if (artist.isFollowed) Icons.Default.Check else Icons.Default.PersonAdd,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (artist.isFollowed) "Following" else "Follow Artist")
                }

                FilledIconButton(
                    onClick = {
                        if (artistSongs.isNotEmpty()) {
                            viewModel.playSong(artistSongs.first(), artistSongs)
                        }
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = ZestCyan,
                        contentColor = ZestNavyDark
                    ),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Play Artist Tracks",
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }

        // Bio section
        item {
            GlassBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "About ${artist.artistName}",
                        color = ZestBlueLighter,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = artist.bio,
                        color = ZestTextPrimary,
                        fontSize = 13.sp,
                        lineHeight = 20.sp
                    )
                }
            }
        }

        // Artist Songs / Discography Header
        item {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Popular Tracks (${artistSongs.size})",
                color = ZestWhite,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
        }

        // Songs list
        if (artistSongs.isEmpty()) {
            item {
                Text(
                    text = "No songs uploaded yet for this artist.",
                    color = ZestTextTertiary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }
        } else {
            items(artistSongs) { song ->
                val isSongPlaying = currentPlayingSong?.id == song.id && isPlaying
                SongRowItem(
                    song = song,
                    isPlaying = isSongPlaying,
                    onSongClick = { viewModel.openSongDetails(song) },
                    onPlayClick = {
                        if (isSongPlaying) viewModel.togglePlayPause() else viewModel.playSong(song, artistSongs)
                    },
                    onLikeClick = { viewModel.toggleLike(song) },
                    onMoreClick = { viewModel.openSongDetails(song) },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }
    }
}

@Composable
fun ArtistStatColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            color = ZestWhite,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp
        )
        Text(
            text = label,
            color = ZestTextSecondary,
            fontSize = 11.sp
        )
    }
}
