package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Song
import com.example.ui.components.CoverArtwork
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ZestAmber
import com.example.ui.theme.ZestBluePrimary
import com.example.ui.theme.ZestOrange
import com.example.viewmodel.Screen
import com.example.viewmodel.ZestViewModel

/**
 * Dedicated SearchBar component that allows users to filter local music by song title or artist name.
 */
@Composable
fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Filter local music by title or artist..."
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("search_bar"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f),
        tonalElevation = 2.dp
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("search_text_field"),
            placeholder = {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search Icon",
                    tint = ZestOrange,
                    modifier = Modifier.size(22.dp)
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = onClearQuery,
                        modifier = Modifier.testTag("clear_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear Search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ZestOrange,
                unfocusedBorderColor = Color.Transparent,
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent
            ),
            shape = RoundedCornerShape(16.dp)
        )
    }
}

enum class MusicFilterSource(val label: String) {
    ALL_LOCAL("All Local Music"),
    OFFLINE_DOWNLOADS("Offline Downloads"),
    LIKED_SONGS("Liked Songs")
}

@Composable
fun SearchScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    BackHandler {
        viewModel.navigateTo(Screen.Home)
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedSource by remember { mutableStateOf(MusicFilterSource.ALL_LOCAL) }
    var selectedGenre by remember { mutableStateOf("All") }

    val allSongs by viewModel.approvedSongs.collectAsState()
    val likedSongs by viewModel.likedSongs.collectAsState()
    val offlineDownloads by viewModel.offlineDownloads.collectAsState()
    val allArtists by viewModel.artists.collectAsState()
    val likedSongIds by viewModel.likedSongIds.collectAsState()
    val currentPlayingSong by viewModel.currentSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()

    // Determine the base pool of local songs according to selected source filter
    val sourcePool = remember(selectedSource, allSongs, likedSongs, offlineDownloads) {
        when (selectedSource) {
            MusicFilterSource.ALL_LOCAL -> allSongs
            MusicFilterSource.OFFLINE_DOWNLOADS -> {
                val downloadedIds = offlineDownloads.map { it.songId }.toSet()
                allSongs.filter { it.id in downloadedIds }
            }
            MusicFilterSource.LIKED_SONGS -> likedSongs
        }
    }

    // Filter local music by song title or artist name
    val filteredSongs = remember(searchQuery, selectedGenre, sourcePool) {
        val trimmed = searchQuery.trim()
        sourcePool.filter { song ->
            val matchesQuery = trimmed.isEmpty() ||
                    song.title.contains(trimmed, ignoreCase = true) ||
                    song.artistName.contains(trimmed, ignoreCase = true)

            val matchesGenre = selectedGenre == "All" || song.genre.equals(selectedGenre, ignoreCase = true)
            matchesQuery && matchesGenre
        }
    }

    // Filter artists matching the search query
    val matchingArtists = remember(searchQuery, allArtists) {
        val trimmed = searchQuery.trim()
        if (trimmed.isEmpty()) emptyList()
        else allArtists.filter { artist ->
            artist.artistName.contains(trimmed, ignoreCase = true) ||
                    artist.primaryGenre.contains(trimmed, ignoreCase = true)
        }
    }

    val genres = listOf("All", "Afro-Pop", "Amapiano", "Gospel", "Hip-Hop", "Dancehall", "Traditional")
    val quickArtistSuggestions = listOf("Driemo", "Gwamba", "Namadingo", "Zeze Kingston")

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("search_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top Header with Back Navigation and Title
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { viewModel.navigateTo(Screen.Home) },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to Home",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column {
                Text(
                    text = "Filter Local Music",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Search by song title or artist name",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Dedicated SearchBar Component
        SearchBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            onClearQuery = { searchQuery = "" },
            placeholder = "Filter by song title or artist..."
        )

        // Source Filter Chips (All Local, Offline Downloads, Liked Songs)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MusicFilterSource.values().forEach { source ->
                val isSelected = selectedSource == source
                FilterChip(
                    selected = isSelected,
                    onClick = { selectedSource = source },
                    label = { Text(source.label, fontSize = 12.sp) },
                    leadingIcon = {
                        val icon = when (source) {
                            MusicFilterSource.ALL_LOCAL -> Icons.Default.MusicNote
                            MusicFilterSource.OFFLINE_DOWNLOADS -> Icons.Default.FileDownloadDone
                            MusicFilterSource.LIKED_SONGS -> Icons.Default.Favorite
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ZestOrange,
                        selectedLabelColor = Color.White,
                        selectedLeadingIconColor = Color.White
                    )
                )
            }
        }

        // Quick suggestions row when query is empty
        if (searchQuery.isEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Try:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(quickArtistSuggestions) { artistName ->
                        SuggestionChip(
                            onClick = { searchQuery = artistName },
                            label = { Text(artistName, fontSize = 11.sp) },
                            colors = SuggestionChipDefaults.suggestionChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            )
                        )
                    }
                }
            }
        }

        // Results Summary & Genre Filter
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val resultSummary = if (searchQuery.isNotBlank()) {
                "Results for \"$searchQuery\" (${filteredSongs.size})"
            } else {
                "${selectedSource.label} (${filteredSongs.size})"
            }
            Text(
                text = resultSummary,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground
            )

            // Optional genre tag chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.widthIn(max = 180.dp)
            ) {
                items(genres) { genre ->
                    val isGenreSelected = selectedGenre == genre
                    FilterChip(
                        selected = isGenreSelected,
                        onClick = { selectedGenre = genre },
                        label = { Text(genre, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ZestBluePrimary,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        // Songs & Artists List
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 90.dp)
        ) {
            // Matching Artists Section
            if (matchingArtists.isNotEmpty()) {
                item {
                    Text(
                        text = "Matching Artists",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = ZestOrange
                    )
                }

                items(matchingArtists, key = { "artist_${it.id}" }) { artist ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.navigateTo(Screen.ArtistDetail(artist.id)) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(ZestOrange),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = artist.artistName.take(1),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = artist.artistName,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    if (artist.verified) {
                                        VerifiedBadge(isVerified = true, size = 16.dp)
                                    }
                                }
                                Text(
                                    text = "${artist.primaryGenre} • ${artist.followersCount} followers",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { viewModel.navigateTo(Screen.ArtistDetail(artist.id)) }) {
                                Text("View", color = ZestOrange, fontSize = 12.sp)
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Matching Local Songs",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            // Empty state
            if (filteredSongs.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SearchOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = "No local tracks found",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (searchQuery.isNotBlank()) {
                                    "No songs match title or artist \"$searchQuery\" in ${selectedSource.label}."
                                } else {
                                    "No songs available in ${selectedSource.label}."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (searchQuery.isNotEmpty() || selectedGenre != "All") {
                                OutlinedButton(
                                    onClick = {
                                        searchQuery = ""
                                        selectedGenre = "All"
                                    },
                                    modifier = Modifier.padding(top = 8.dp)
                                ) {
                                    Text("Reset Filters")
                                }
                            }
                        }
                    }
                }
            } else {
                // List of filtered local songs
                items(filteredSongs, key = { it.id }) { song ->
                    val isCurrent = currentPlayingSong?.id == song.id
                    val isLiked = likedSongIds.contains(song.id)

                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isCurrent) ZestOrange.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.playSong(song) }
                            .testTag("song_item_${song.id}")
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
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isCurrent) ZestOrange else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${song.artistName} • ${song.genre}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(top = 2.dp)
                                ) {
                                    Text(
                                        text = "${song.playsCount} streams",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                    )
                                    if (song.isOfflineDownloaded) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Icon(
                                            imageVector = Icons.Default.OfflinePin,
                                            contentDescription = "Offline cached",
                                            tint = ElectricCyan,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text(
                                            text = "Offline",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ElectricCyan
                                        )
                                    }
                                }
                            }

                            // Like Button (Room Cache)
                            IconButton(onClick = { viewModel.toggleLike(song) }) {
                                Icon(
                                    imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = "Like Song",
                                    tint = if (isLiked) ZestOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            // Download / Offline Toggle
                            IconButton(onClick = { viewModel.downloadSong(song) }) {
                                Icon(
                                    imageVector = if (song.isOfflineDownloaded) Icons.Default.DownloadDone else Icons.Default.FileDownload,
                                    contentDescription = "Download Offline",
                                    tint = if (song.isOfflineDownloaded) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            // Play / Pause Button
                            IconButton(
                                onClick = {
                                    if (isCurrent) viewModel.togglePlayPause() else viewModel.playSong(song)
                                },
                                modifier = Modifier.testTag("play_button_${song.id}")
                            ) {
                                Icon(
                                    imageVector = if (isCurrent && isPlaying) Icons.Default.PauseCircle else Icons.Default.PlayCircle,
                                    contentDescription = if (isCurrent && isPlaying) "Pause" else "Play",
                                    tint = if (isCurrent) ZestOrange else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
