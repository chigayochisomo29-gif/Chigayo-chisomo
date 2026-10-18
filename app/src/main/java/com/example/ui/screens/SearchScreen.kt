package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.ArtistCard
import com.example.ui.components.GlassBox
import com.example.ui.components.SongRowItem
import com.example.ui.theme.*
import com.example.viewmodel.Screen
import com.example.viewmodel.ZestViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedFilter by viewModel.selectedSearchFilter.collectAsState()
    val songs by viewModel.songs.collectAsState()
    val artists by viewModel.artists.collectAsState()
    val playlists by viewModel.userPlaylists.collectAsState()
    val currentPlayingSong by viewModel.currentPlayingSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()

    val filterOptions = listOf("All", "Songs", "Artists", "Playlists", "Genres")

    // Filter results dynamically
    val filteredSongs = remember(searchQuery, songs) {
        if (searchQuery.isBlank()) songs else songs.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
            it.artistName.contains(searchQuery, ignoreCase = true) ||
            it.genre.contains(searchQuery, ignoreCase = true)
        }
    }

    val filteredArtists = remember(searchQuery, artists) {
        if (searchQuery.isBlank()) artists else artists.filter {
            it.artistName.contains(searchQuery, ignoreCase = true) ||
            it.primaryGenre.contains(searchQuery, ignoreCase = true) ||
            it.topCity.contains(searchQuery, ignoreCase = true)
        }
    }

    val filteredPlaylists = remember(searchQuery, playlists) {
        if (searchQuery.isBlank()) playlists else playlists.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
            it.description.contains(searchQuery, ignoreCase = true)
        }
    }

    val filteredGenres = remember(searchQuery, viewModel.genres) {
        if (searchQuery.isBlank()) viewModel.genres else viewModel.genres.filter {
            it.name.contains(searchQuery, ignoreCase = true)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("search_screen")
    ) {
        // Top search bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.updateSearchQuery(it) },
                placeholder = { Text("What Malawian track or artist do you want to hear?", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = ZestBlueLighter) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear", tint = ZestTextSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ZestCyan,
                    unfocusedBorderColor = ZestBorderGlass,
                    focusedContainerColor = ZestNavySurfaceCard,
                    unfocusedContainerColor = ZestNavySurfaceCard,
                    focusedTextColor = ZestTextPrimary,
                    unfocusedTextColor = ZestTextPrimary
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("search_input_field")
            )
        }

        // Category Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filterOptions) { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { viewModel.updateSearchFilter(filter) },
                    label = { Text(filter, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ZestBluePrimary,
                        selectedLabelColor = ZestWhite,
                        containerColor = ZestNavySurfaceElevated,
                        labelColor = ZestTextSecondary
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Search Content Results
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp)
        ) {
            // Quick suggested search tags when empty
            if (searchQuery.isBlank()) {
                item {
                    Text(
                        text = "Popular Searches in Malawi",
                        color = ZestTextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )

                    val popularTags = listOf("Driemo", "Gwamba", "Amapiano Malawi", "Faith Mussa", "Eli Njuchi", "Blantyre", "Gospel")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        popularTags.take(3).forEach { tag ->
                            Surface(
                                color = ZestNavySurfaceElevated,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.clickable { viewModel.updateSearchQuery(tag) }
                            ) {
                                Text(
                                    text = tag,
                                    color = ZestBlueLighter,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }
            }

            // Artists results
            if (selectedFilter == "All" || selectedFilter == "Artists") {
                if (filteredArtists.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Artists (${filteredArtists.size})",
                                color = ZestWhite,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Explore Grid ⊞",
                                color = ZestCyan,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable {
                                    viewModel.navigateTo(Screen.ArtistDiscovery)
                                }
                            )
                        }
                    }

                    item {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.padding(bottom = 14.dp)
                        ) {
                            items(filteredArtists) { artist ->
                                ArtistCard(
                                    artist = artist,
                                    onArtistClick = { viewModel.openArtistProfile(artist) },
                                    onFollowClick = { viewModel.toggleArtistFollow(artist.id) }
                                )
                            }
                        }
                    }
                }
            }

            // Songs results
            if (selectedFilter == "All" || selectedFilter == "Songs") {
                if (filteredSongs.isNotEmpty()) {
                    item {
                        Text(
                            text = "Songs (${filteredSongs.size})",
                            color = ZestWhite,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }

                    items(filteredSongs) { song ->
                        val isSongPlaying = currentPlayingSong?.id == song.id && isPlaying
                        SongRowItem(
                            song = song,
                            isPlaying = isSongPlaying,
                            onSongClick = { viewModel.openSongDetails(song) },
                            onPlayClick = {
                                if (isSongPlaying) viewModel.togglePlayPause() else viewModel.playSong(song, filteredSongs)
                            },
                            onLikeClick = { viewModel.toggleLike(song) },
                            onMoreClick = { viewModel.openSongDetails(song) }
                        )
                    }
                }
            }

            // Playlists results
            if (selectedFilter == "All" || selectedFilter == "Playlists") {
                if (filteredPlaylists.isNotEmpty()) {
                    item {
                        Text(
                            text = "Playlists (${filteredPlaylists.size})",
                            color = ZestWhite,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }

                    items(filteredPlaylists) { pl ->
                        GlassBox(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable { viewModel.openPlaylist(pl) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = ZestBlueDark,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(Icons.Default.QueueMusic, null, tint = ZestCyan, modifier = Modifier.padding(10.dp))
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(pl.title, color = ZestWhite, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Text(pl.description.ifBlank { "Malawi curated collection" }, color = ZestTextSecondary, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }

            // Genres results
            if (selectedFilter == "All" || selectedFilter == "Genres") {
                if (filteredGenres.isNotEmpty()) {
                    item {
                        Text(
                            text = "Genres (${filteredGenres.size})",
                            color = ZestWhite,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }

                    item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            filteredGenres.forEach { g ->
                                Surface(
                                    color = Color(g.accentHex).copy(alpha = 0.2f),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(g.accentHex)),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.clickable {
                                        viewModel.updateSearchQuery(g.name)
                                        viewModel.updateSearchFilter("Songs")
                                    }
                                ) {
                                    Text(
                                        text = "${g.name} • ${g.songCount} tracks",
                                        color = ZestWhite,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Empty search state
            if (filteredSongs.isEmpty() && filteredArtists.isEmpty() && filteredPlaylists.isEmpty() && filteredGenres.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.SearchOff,
                            contentDescription = null,
                            tint = ZestTextTertiary,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No Malawian sounds found for '$searchQuery'",
                            color = ZestTextSecondary,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Try searching for Afro-Pop, Driemo, or Lilongwe",
                            color = ZestTextTertiary,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}
