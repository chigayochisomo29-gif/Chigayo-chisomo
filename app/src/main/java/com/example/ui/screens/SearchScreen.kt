package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import com.example.ui.components.ArtistAvatar
import com.example.ui.components.CoverArtwork
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.*
import com.example.viewmodel.Screen
import com.example.viewmodel.ZestViewModel

/**
 * SearchBar component that filters catalog music by song title or artist name.
 */
@Composable
fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search songs, artists, or genres..."
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("search_bar"),
        shape = RoundedCornerShape(14.dp),
        color = ZestCharcoalCard,
        border = BorderStroke(0.8.dp, ZestBorderSubtle)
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
                    color = ZestTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search",
                    tint = ZestBluePrimary,
                    modifier = Modifier.size(21.dp)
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
                            tint = ZestTextSecondary
                        )
                    }
                }
            },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = ZestWhite,
                unfocusedTextColor = ZestWhite,
                focusedBorderColor = ZestBluePrimary,
                unfocusedBorderColor = Color.Transparent,
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                cursorColor = ZestBluePrimary
            ),
            shape = RoundedCornerShape(14.dp)
        )
    }
}

enum class MusicFilterSource(val label: String) {
    ALL_LOCAL("All Music"),
    OFFLINE_DOWNLOADS("Offline"),
    LIKED_SONGS("Liked")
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

    val filteredSongs = remember(searchQuery, selectedGenre, sourcePool) {
        val trimmed = searchQuery.trim()
        sourcePool.filter { song ->
            val matchesQuery = trimmed.isEmpty() ||
                song.title.contains(trimmed, ignoreCase = true) ||
                song.artistName.contains(trimmed, ignoreCase = true) ||
                song.genre.contains(trimmed, ignoreCase = true)

            val matchesGenre = selectedGenre == "All" || song.genre.equals(selectedGenre, ignoreCase = true)
            matchesQuery && matchesGenre
        }
    }

    val matchingArtists = remember(searchQuery, allArtists) {
        val trimmed = searchQuery.trim()
        if (trimmed.isEmpty()) emptyList()
        else allArtists.filter { artist ->
            artist.artistName.contains(trimmed, ignoreCase = true) ||
                artist.primaryGenre.contains(trimmed, ignoreCase = true)
        }
    }

    val genres = listOf("All", "Afro-Pop", "Amapiano", "Gospel", "Hip-Hop", "Dancehall", "Traditional")
    val browseGenreTiles = listOf(
        "Afro-Pop" to Color(0xFF1E78FF),
        "Amapiano" to Color(0xFF0E7490),
        "Hip-Hop" to Color(0xFF1D4ED8),
        "Gospel" to Color(0xFF047857),
        "Dancehall" to Color(0xFF334155),
        "Traditional" to Color(0xFF4338CA)
    )
    val quickSuggestions = listOf("Driemo", "Gwamba", "Namadingo", "Zeze Kingston")

    val bgColor = MaterialTheme.colorScheme.background
    val primaryTextColor = MaterialTheme.colorScheme.onBackground
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .statusBarsPadding()
            .testTag("search_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Clean Search Header
        item {
            Column {
                Text(
                    text = "Search",
                    color = primaryTextColor,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Songs, Malawian artists & genres",
                    color = secondaryTextColor,
                    fontSize = 12.sp
                )
            }
        }

        // Search Input
        item {
            SearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                onClearQuery = { searchQuery = "" }
            )
        }

        // Source Filter Pills
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MusicFilterSource.entries.forEach { source ->
                    val isSelected = selectedSource == source
                    Surface(
                        color = if (isSelected) ZestBluePrimary else ZestCharcoalElevated,
                        shape = RoundedCornerShape(50),
                        border = if (isSelected) null else BorderStroke(0.8.dp, ZestBorderSubtle),
                        modifier = Modifier.clickable { selectedSource = source }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            val icon = when (source) {
                                MusicFilterSource.ALL_LOCAL -> Icons.Default.MusicNote
                                MusicFilterSource.OFFLINE_DOWNLOADS -> Icons.Default.DownloadDone
                                MusicFilterSource.LIKED_SONGS -> Icons.Default.Favorite
                            }
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (isSelected) ZestWhite else ZestTextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = source.label,
                                color = if (isSelected) ZestWhite else ZestTextSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // Quick Artist Search Suggestions & Genre Browse Cards when Query is Blank
        if (searchQuery.isEmpty()) {
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        Text(
                            text = "Popular:",
                            color = ZestTextTertiary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    items(quickSuggestions) { artistName ->
                        Surface(
                            color = ZestCharcoalCard,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(0.8.dp, ZestBorderSubtle),
                            modifier = Modifier.clickable { searchQuery = artistName }
                        ) {
                            Text(
                                text = artistName,
                                color = ZestWhite,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            if (selectedGenre == "All") {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Browse Genres",
                            color = ZestWhite,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        browseGenreTiles.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { (genreName, accent) ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = ZestCharcoalCard,
                                        border = BorderStroke(0.8.dp, ZestBorderSubtle),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(66.dp)
                                            .clickable { selectedGenre = genreName }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(
                                                    Brush.horizontalGradient(
                                                        listOf(accent.copy(alpha = 0.85f), ZestCharcoalCard)
                                                    )
                                                )
                                                .padding(horizontal = 14.dp, vertical = 12.dp)
                                        ) {
                                            Text(
                                                text = genreName,
                                                color = ZestWhite,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                modifier = Modifier.align(Alignment.CenterStart)
                                            )
                                            Icon(
                                                imageVector = Icons.Default.GraphicEq,
                                                contentDescription = null,
                                                tint = ZestWhite.copy(alpha = 0.25f),
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .align(Alignment.BottomEnd)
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

        // Genre Filter Strip + Result Count
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(genres) { genre ->
                        val isGenreSelected = selectedGenre == genre
                        Surface(
                            color = if (isGenreSelected) ZestWhite else ZestCharcoalCard,
                            shape = RoundedCornerShape(50),
                            border = if (isGenreSelected) null else BorderStroke(0.8.dp, ZestBorderSubtle),
                            modifier = Modifier.clickable { selectedGenre = genre }
                        ) {
                            Text(
                                text = genre,
                                color = if (isGenreSelected) ZestBlack else ZestTextSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (isGenreSelected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Text(
                    text = if (searchQuery.isNotBlank()) {
                        "Results for \"$searchQuery\" (${filteredSongs.size})"
                    } else {
                        "${selectedSource.label} • $selectedGenre (${filteredSongs.size})"
                    },
                    color = ZestWhite,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Matching Artists
        if (matchingArtists.isNotEmpty()) {
            item {
                Text(
                    text = "Artists",
                    color = ZestCyan,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            items(matchingArtists, key = { "artist_${it.id}" }) { artist ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ZestCharcoalCard,
                    border = BorderStroke(0.8.dp, ZestBorderSubtle),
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
                        ArtistAvatar(
                            name = artist.artistName,
                            avatarUrl = artist.avatarUrl,
                            size = 46.dp,
                            borderColor = if (artist.verified) ZestBluePrimary else ZestBorderSubtle
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = artist.artistName,
                                    color = ZestWhite,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                if (artist.verified) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    VerifiedBadge(isVerified = true, size = 15.dp)
                                }
                            }
                            Text(
                                text = "${artist.primaryGenre} • ${artist.followersCount} followers",
                                fontSize = 12.sp,
                                color = ZestTextSecondary
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "Open Profile",
                            tint = ZestTextSecondary
                        )
                    }
                }
            }
        }

        // Empty State or Song Results
        if (filteredSongs.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ZestCharcoalCard,
                    border = BorderStroke(0.8.dp, ZestBorderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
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
                            tint = ZestTextSecondary,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "No tracks found",
                            color = ZestWhite,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = if (searchQuery.isNotBlank()) {
                                "No songs match \"$searchQuery\" in ${selectedSource.label}."
                            } else {
                                "No songs available in ${selectedSource.label}."
                            },
                            fontSize = 12.sp,
                            color = ZestTextSecondary
                        )
                        if (searchQuery.isNotEmpty() || selectedGenre != "All") {
                            OutlinedButton(
                                onClick = {
                                    searchQuery = ""
                                    selectedGenre = "All"
                                },
                                border = BorderStroke(1.dp, ZestBluePrimary)
                            ) {
                                Text("Reset Filters", color = ZestWhite, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        } else {
            items(filteredSongs, key = { it.id }) { song ->
                val isCurrent = currentPlayingSong?.id == song.id
                val isLiked = likedSongIds.contains(song.id)

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isCurrent) ZestBluePrimary.copy(alpha = 0.14f) else ZestCharcoalCard,
                    border = BorderStroke(0.8.dp, if (isCurrent) ZestBluePrimary.copy(alpha = 0.45f) else ZestBorderSubtle),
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
                            size = 50.dp,
                            cornerRadius = 8.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.title,
                                color = if (isCurrent) ZestCyan else ZestWhite,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${song.artistName} • ${song.genre}",
                                fontSize = 12.sp,
                                color = ZestTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                Text(
                                    text = "${song.playsCount} plays",
                                    fontSize = 11.sp,
                                    color = ZestTextTertiary
                                )
                                if (song.isOfflineDownloaded) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.Default.DownloadDone,
                                        contentDescription = "Offline",
                                        tint = ZestGreen,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "Offline",
                                        fontSize = 11.sp,
                                        color = ZestGreen
                                    )
                                }
                            }
                        }

                        IconButton(onClick = { viewModel.toggleLike(song) }) {
                            Icon(
                                imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = "Like Song",
                                tint = if (isLiked) ZestBluePrimary else ZestTextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(onClick = { viewModel.downloadSong(song) }) {
                            Icon(
                                imageVector = if (song.isOfflineDownloaded) Icons.Default.DownloadDone else Icons.Default.Download,
                                contentDescription = "Download",
                                tint = if (song.isOfflineDownloaded) ZestGreen else ZestTextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                if (isCurrent) viewModel.togglePlayPause() else viewModel.playSong(song)
                            },
                            modifier = Modifier.testTag("play_button_${song.id}")
                        ) {
                            Icon(
                                imageVector = if (isCurrent && isPlaying) Icons.Default.PauseCircle else Icons.Default.PlayCircle,
                                contentDescription = if (isCurrent && isPlaying) "Pause" else "Play",
                                tint = if (isCurrent) ZestCyan else ZestBluePrimary,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
