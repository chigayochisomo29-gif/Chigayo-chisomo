package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Album
import com.example.ui.components.ArtistCard
import com.example.ui.components.CoverArtwork
import com.example.ui.components.GlassBox
import com.example.ui.components.SongRowItem
import com.example.ui.theme.*
import com.example.viewmodel.Screen
import com.example.viewmodel.ZestViewModel

@Composable
fun LibraryScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    val likedSongs by viewModel.likedSongs.collectAsState()
    val playlists by viewModel.userPlaylists.collectAsState()
    val artists by viewModel.artists.collectAsState()
    val downloadedSongs by viewModel.downloadedSongs.collectAsState()
    val currentPlayingSong by viewModel.currentPlayingSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val tabs = listOf("Liked Songs", "Playlists", "Albums", "Artists", "Downloads")

    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var newPlaylistDesc by remember { mutableStateOf("") }

    val sampleAlbums = remember {
        listOf(
            Album("alb_01", "Mzuka Experience", "art_driemo", "Driemo", "res_album_mw", "2026", 12, "Afro-Pop"),
            Album("alb_02", "Gospel Vibe MW", "art_gwamba", "Gwamba", "res_hero_banner", "2026", 10, "Gospel"),
            Album("alb_03", "Red Flag EP", "art_eli", "Eli Njuchi", null, "2026", 6, "Dancehall"),
            Album("alb_04", "Kalimba Rhythms", "art_faith", "Faith Mussa", null, "2025", 8, "Traditional")
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("library_screen")
    ) {
        // Library Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Your Library",
                color = ZestWhite,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )

            IconButton(
                onClick = { showCreatePlaylistDialog = true },
                modifier = Modifier
                    .clip(CircleShape)
                    .background(ZestNavySurfaceCard)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Create Playlist",
                    tint = ZestCyan
                )
            }
        }

        // Tabs
        ScrollableTabRow(
            selectedTabIndex = selectedTabIndex,
            containerColor = Color.Transparent,
            contentColor = ZestCyan,
            edgePadding = 16.dp,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                    color = ZestCyan
                )
            },
            divider = {}
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTabIndex == index,
                    onClick = { selectedTabIndex = index },
                    text = {
                        Text(
                            text = title,
                            color = if (selectedTabIndex == index) ZestCyan else ZestTextSecondary,
                            fontWeight = if (selectedTabIndex == index) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 13.sp
                        )
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Tab Content
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (selectedTabIndex) {
                0 -> { // Liked Songs
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${likedSongs.size} Liked Songs",
                                color = ZestWhite,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (likedSongs.isNotEmpty()) {
                                Button(
                                    onClick = { viewModel.playSong(likedSongs.first(), likedSongs) },
                                    colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary),
                                    shape = RoundedCornerShape(16.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Play All", fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    if (likedSongs.isEmpty()) {
                        item {
                            EmptyLibraryView(
                                icon = Icons.Default.FavoriteBorder,
                                title = "No liked songs yet",
                                subtitle = "Tap the heart icon on any Malawian track to save it here!"
                            )
                        }
                    } else {
                        items(likedSongs) { song ->
                            val isSongPlaying = currentPlayingSong?.id == song.id && isPlaying
                            SongRowItem(
                                song = song,
                                isPlaying = isSongPlaying,
                                onSongClick = { viewModel.openSongDetails(song) },
                                onPlayClick = {
                                    if (isSongPlaying) viewModel.togglePlayPause() else viewModel.playSong(song, likedSongs)
                                },
                                onLikeClick = { viewModel.toggleLike(song) },
                                onMoreClick = { viewModel.openSongDetails(song) }
                            )
                        }
                    }
                }

                1 -> { // Playlists
                    item {
                        Button(
                            onClick = { showCreatePlaylistDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ZestNavySurfaceElevated,
                                contentColor = ZestCyan
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Add, null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Create New Playlist", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (playlists.isEmpty()) {
                        item {
                            EmptyLibraryView(
                                icon = Icons.AutoMirrored.Filled.QueueMusic,
                                title = "No playlists created",
                                subtitle = "Create your custom playlists for Malawian roadtrips, chillouts, or workouts!"
                            )
                        }
                    } else {
                        items(playlists) { pl ->
                            GlassBox(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.openPlaylist(pl) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = ZestBlueDark,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.size(52.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.QueueMusic,
                                            contentDescription = null,
                                            tint = ZestCyan,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(pl.title, color = ZestWhite, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                        Text(pl.description.ifBlank { "Malawi curated collection" }, color = ZestTextSecondary, fontSize = 12.sp)
                                        Text("${pl.songCount} tracks • Tap to open", color = ZestBlueLighter, fontSize = 11.sp)
                                    }
                                    Icon(Icons.Default.ChevronRight, null, tint = ZestTextTertiary)
                                }
                            }
                        }
                    }
                }

                2 -> { // Albums
                    items(sampleAlbums) { album ->
                        GlassBox(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    // Filter songs by album
                                    viewModel.updateSearchFilter("Songs")
                                    viewModel.updateSearchQuery(album.title)
                                    viewModel.navigateTo(Screen.Search)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CoverArtwork(
                                    coverUrl = album.coverUrl,
                                    title = album.title,
                                    modifier = Modifier.size(54.dp)
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(album.title, color = ZestWhite, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    Text(album.artistName, color = ZestBlueLighter, fontSize = 13.sp)
                                    Text("${album.releaseYear} • ${album.genre} • ${album.trackCount} tracks", color = ZestTextSecondary, fontSize = 11.sp)
                                }
                                Icon(Icons.Default.ChevronRight, null, tint = ZestTextTertiary)
                            }
                        }
                    }
                }

                3 -> { // Artists
                    val followedArtists = artists.filter { it.isFollowed }
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Followed Artists (${followedArtists.size})",
                                color = ZestWhite,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            TextButton(onClick = { viewModel.navigateTo(Screen.ArtistDiscovery) }) {
                                Text("Discover All ⊞", color = ZestCyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    if (followedArtists.isEmpty()) {
                        item {
                            EmptyLibraryView(
                                icon = Icons.Default.PersonSearch,
                                title = "No followed artists",
                                subtitle = "Follow Driemo, Gwamba, Zeze Kingston, and other Malawian stars to track their releases!"
                            )
                        }
                    } else {
                        items(followedArtists) { artist ->
                            GlassBox(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.openArtistProfile(artist) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = ZestBluePrimary,
                                        shape = CircleShape,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(artist.artistName.take(2).uppercase(), color = ZestWhite, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(artist.artistName, color = ZestWhite, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                        Text("${artist.primaryGenre} • ${artist.topCity}", color = ZestTextSecondary, fontSize = 12.sp)
                                    }
                                    TextButton(onClick = { viewModel.toggleArtistFollow(artist.id) }) {
                                        Text("Following", color = ZestCyan, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                4 -> { // Downloads
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Offline Storage",
                                color = ZestWhite,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            TextButton(onClick = { viewModel.navigateTo(Screen.Downloads) }) {
                                Text("Open Downloads Page", color = ZestCyan, fontSize = 12.sp)
                            }
                        }
                    }

                    if (downloadedSongs.isEmpty()) {
                        item {
                            EmptyLibraryView(
                                icon = Icons.Default.DownloadDone,
                                title = "No offline songs saved",
                                subtitle = "Download songs to listen offline without consuming mobile data!"
                            )
                        }
                    } else {
                        items(downloadedSongs) { song ->
                            val isSongPlaying = currentPlayingSong?.id == song.id && isPlaying
                            SongRowItem(
                                song = song,
                                isPlaying = isSongPlaying,
                                onSongClick = { viewModel.openSongDetails(song) },
                                onPlayClick = {
                                    if (isSongPlaying) viewModel.togglePlayPause() else viewModel.playSong(song, downloadedSongs)
                                },
                                onLikeClick = { viewModel.toggleLike(song) },
                                onMoreClick = { viewModel.openSongDetails(song) }
                            )
                        }
                    }
                }
            }

            // Bottom space for mini player
            item {
                Spacer(modifier = Modifier.height(100.dp))
            }
        }
    }

    // Create playlist dialog
    if (showCreatePlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            title = { Text("New Playlist", color = ZestWhite) },
            text = {
                Column {
                    OutlinedTextField(
                        value = newPlaylistName,
                        onValueChange = { newPlaylistName = it },
                        label = { Text("Playlist Name") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = ZestTextPrimary,
                            unfocusedTextColor = ZestTextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newPlaylistDesc,
                        onValueChange = { newPlaylistDesc = it },
                        label = { Text("Description (Optional)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = ZestTextPrimary,
                            unfocusedTextColor = ZestTextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newPlaylistName.isNotBlank()) {
                            viewModel.createPlaylist(newPlaylistName, newPlaylistDesc)
                            newPlaylistName = ""
                            newPlaylistDesc = ""
                            showCreatePlaylistDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary)
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) {
                    Text("Cancel", color = ZestTextSecondary)
                }
            },
            containerColor = ZestNavySurfaceCard
        )
    }
}

@Composable
fun EmptyLibraryView(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    GlassBox(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ZestCyan.copy(alpha = 0.7f),
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                color = ZestWhite,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                color = ZestTextSecondary,
                fontSize = 12.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                lineHeight = 18.sp
            )
        }
    }
}
