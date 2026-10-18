package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.CoverArtwork
import com.example.ui.components.GlassBox
import com.example.ui.components.SongRowItem
import com.example.ui.theme.*
import com.example.viewmodel.ZestViewModel

@Composable
fun DownloadsScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    BackHandler {
        viewModel.navigateBack()
    }

    val downloadedSongs by viewModel.downloadedSongs.collectAsState()
    val activeDownloads by viewModel.activeDownloads.collectAsState()
    val currentPlayingSong by viewModel.currentPlayingSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()

    val totalSizeMb = remember(activeDownloads) {
        val total = activeDownloads.sumOf { it.fileSizeMb.toDouble() }
        String.format("%.1f", total)
    }

    var songToDeleteDownload by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF071936),
                        ZestNavySurface,
                        ZestNavyDark
                    )
                )
            )
            .statusBarsPadding()
            .testTag("downloads_screen")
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
                text = "Offline Downloads",
                color = ZestWhite,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
            Icon(
                imageVector = Icons.Default.CloudDone,
                contentDescription = null,
                tint = ZestCyan,
                modifier = Modifier.padding(end = 12.dp)
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Storage footprint overview
            item {
                GlassBox(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Offline Storage Used",
                                    color = ZestTextSecondary,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "$totalSizeMb MB",
                                    color = ZestWhite,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 22.sp
                                )
                            }

                            Surface(
                                color = ZestGreen.copy(alpha = 0.2f),
                                border = androidx.compose.foundation.BorderStroke(1.dp, ZestGreen),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.CheckCircle, null, tint = ZestGreen, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "${downloadedSongs.size} Tracks Saved",
                                        color = ZestGreen,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Downloaded audio files are verified and playable completely offline without data connection.",
                            color = ZestTextTertiary,
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        )

                        if (downloadedSongs.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    viewModel.playSong(downloadedSongs.first(), downloadedSongs)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.PlayArrow, null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Play All Offline Tracks")
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Saved Tracks (${downloadedSongs.size})",
                    color = ZestWhite,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }

            if (downloadedSongs.isEmpty()) {
                item {
                    GlassBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.DownloadForOffline,
                                contentDescription = null,
                                tint = ZestCyan.copy(alpha = 0.7f),
                                modifier = Modifier.size(54.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "No Offline Downloads Yet",
                                color = ZestWhite,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Save your favorite Malawian singles to your phone storage to play them without internet connection.",
                                color = ZestTextSecondary,
                                fontSize = 12.sp,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(downloadedSongs) { song ->
                    val isSongPlaying = currentPlayingSong?.id == song.id && isPlaying
                    GlassBox(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CoverArtwork(
                                coverUrl = song.coverUrl,
                                title = song.title,
                                modifier = Modifier.size(48.dp)
                            )

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    color = if (isSongPlaying) ZestCyan else ZestWhite,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "${song.artistName} • ${song.fileSizeMb} MB",
                                    color = ZestTextSecondary,
                                    fontSize = 12.sp
                                )
                            }

                            IconButton(
                                onClick = {
                                    if (isSongPlaying) viewModel.togglePlayPause() else viewModel.playSong(song, downloadedSongs)
                                }
                            ) {
                                Icon(
                                    imageVector = if (isSongPlaying) Icons.Default.PauseCircle else Icons.Default.PlayCircle,
                                    contentDescription = "Play Offline",
                                    tint = if (isSongPlaying) ZestCyan else ZestBluePrimary,
                                    modifier = Modifier.size(32.dp)
                                )
                            }

                            IconButton(
                                onClick = { songToDeleteDownload = song.id }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Delete Download",
                                    tint = ZestTextTertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(100.dp))
            }
        }
    }

    // Delete download confirm dialog
    if (songToDeleteDownload != null) {
        val targetId = songToDeleteDownload!!
        AlertDialog(
            onDismissRequest = { songToDeleteDownload = null },
            title = { Text("Remove Download?", color = ZestWhite) },
            text = {
                Text("This will delete the local audio file from device storage. You can re-download it anytime.", color = ZestTextSecondary)
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.removeDownload(targetId)
                        songToDeleteDownload = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { songToDeleteDownload = null }) {
                    Text("Cancel", color = ZestWhite)
                }
            },
            containerColor = ZestNavySurfaceCard
        )
    }
}
