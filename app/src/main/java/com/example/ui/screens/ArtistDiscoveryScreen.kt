package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.ui.components.GlassBox
import com.example.ui.theme.*
import com.example.viewmodel.Screen
import com.example.viewmodel.ZestViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistDiscoveryScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    BackHandler {
        viewModel.navigateBack()
    }

    val artists by viewModel.artists.collectAsState()
    val songs by viewModel.songs.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var selectedGenre by remember { mutableStateOf("All") }
    var selectedSort by remember { mutableStateOf("Popularity") }
    var selectedCity by remember { mutableStateOf("All") }

    // Selected artist for quick modal summary
    var quickSummaryArtist by remember { mutableStateOf<Artist?>(null) }

    // Genre filter list
    val genres = remember(artists) {
        listOf("All") + artists.map { it.primaryGenre }.distinct().sorted()
    }

    // Filtered and sorted artists
    val filteredArtists = remember(artists, searchQuery, selectedGenre, selectedSort, selectedCity) {
        artists.filter { artist ->
            val matchesQuery = searchQuery.isBlank() ||
                artist.artistName.contains(searchQuery, ignoreCase = true) ||
                artist.bio.contains(searchQuery, ignoreCase = true) ||
                artist.topCity.contains(searchQuery, ignoreCase = true)
            val matchesGenre = selectedGenre == "All" || artist.primaryGenre.equals(selectedGenre, ignoreCase = true)
            val matchesCity = selectedCity == "All" || artist.topCity.equals(selectedCity, ignoreCase = true)
            matchesQuery && matchesGenre && matchesCity
        }.let { list ->
            when (selectedSort) {
                "Followers" -> list.sortedByDescending { it.followersCount }
                "Listeners" -> list.sortedByDescending { it.monthlyListeners }
                "Name" -> list.sortedBy { it.artistName }
                else -> list.sortedWith(compareByDescending<Artist> { it.isFeatured }.thenByDescending { it.monthlyListeners })
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF071933),
                        ZestNavySurface,
                        ZestNavyDark
                    )
                )
            )
            .statusBarsPadding()
            .testTag("artist_discovery_screen")
    ) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 160.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Header: Top App Bar
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { viewModel.navigateBack() },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(ZestNavySurfaceCard)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = ZestWhite
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Malawian Artists",
                                color = ZestWhite,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "🇲🇼",
                                fontSize = 18.sp
                            )
                        }
                        Text(
                            text = "Discover top stars & rising talent across the Warm Heart",
                            color = ZestTextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // Hero Banner: Malawi Music Scene Spotlight
            item(span = { GridItemSpan(maxLineSpan) }) {
                GlassBox(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(0xFF0F326D).copy(alpha = 0.9f),
                                        Color(0xFF0B1F44).copy(alpha = 0.85f),
                                        ZestNavySurfaceElevated
                                    )
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Surface(
                                    color = ZestCyan.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, ZestCyan.copy(alpha = 0.6f))
                                ) {
                                    Text(
                                        text = "DISCOVERY HUB",
                                        color = ZestCyan,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }

                                Text(
                                    text = "${artists.size} Malawian Artists",
                                    color = ZestTextTertiary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = "Explore Malawi's Vibrant Sound",
                                color = ZestWhite,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )

                            Text(
                                text = "From Blantyre Afro-Pop to Lilongwe Amapiano & Mzuzu acoustic rhythms. Tap any artist card to explore their bio, top releases, and profile summary.",
                                color = ZestTextSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
                            )

                            // Quick stats row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                DiscoveryStatItem(
                                    label = "Cities",
                                    value = "Lilongwe • Blantyre",
                                    icon = Icons.Default.LocationOn
                                )
                                DiscoveryStatItem(
                                    label = "Verified Stars",
                                    value = "${artists.count { it.verified }} Artists",
                                    icon = Icons.Default.Verified
                                )
                            }
                        }
                    }
                }
            }

            // Search Bar
            item(span = { GridItemSpan(maxLineSpan) }) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = "Search by artist name, bio, or city...",
                            color = ZestTextTertiary,
                            fontSize = 13.sp
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = ZestCyan)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", tint = ZestTextSecondary)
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
                        .fillMaxWidth()
                        .testTag("artist_discovery_search")
                )
            }

            // Genre & Filter Chips Row
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Filter by Genre",
                            color = ZestWhite,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )

                        // Sort toggle button
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable {
                                    selectedSort = when (selectedSort) {
                                        "Popularity" -> "Followers"
                                        "Followers" -> "Listeners"
                                        "Listeners" -> "Name"
                                        else -> "Popularity"
                                    }
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sort,
                                contentDescription = "Sort",
                                tint = ZestCyan,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Sort: $selectedSort",
                                color = ZestCyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(genres) { genre ->
                            val isSelected = selectedGenre == genre
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedGenre = genre },
                                label = {
                                    Text(
                                        text = genre,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ZestBluePrimary,
                                    selectedLabelColor = ZestWhite,
                                    containerColor = ZestNavySurfaceCard,
                                    labelColor = ZestTextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    borderColor = if (isSelected) ZestCyan else ZestBorderGlass
                                ),
                                shape = RoundedCornerShape(20.dp)
                            )
                        }
                    }
                }
            }

            // Section counter
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Showcasing ${filteredArtists.size} Artists",
                        color = ZestTextTertiary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )

                    if (selectedGenre != "All" || searchQuery.isNotBlank()) {
                        Text(
                            text = "Reset Filters",
                            color = ZestCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable {
                                selectedGenre = "All"
                                searchQuery = ""
                                selectedCity = "All"
                            }
                        )
                    }
                }
            }

            // Empty state if no results match
            if (filteredArtists.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.PersonSearch,
                                contentDescription = null,
                                tint = ZestBlueLighter.copy(alpha = 0.5f),
                                modifier = Modifier.size(54.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "No Malawian artists found",
                                color = ZestWhite,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Try searching with a different genre or artist name.",
                                color = ZestTextSecondary,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Grid Cards
            items(filteredArtists, key = { it.id }) { artist ->
                ArtistGridCard(
                    artist = artist,
                    onCardClick = {
                        viewModel.openArtistProfile(artist)
                    },
                    onQuickSummaryClick = {
                        quickSummaryArtist = artist
                    },
                    onFollowClick = {
                        viewModel.toggleArtistFollow(artist.id)
                    }
                )
            }
        }

        // Quick Profile Summary Bottom Sheet Modal
        quickSummaryArtist?.let { artist ->
            ArtistQuickSummaryModal(
                artist = artist,
                artistSongs = songs.filter { it.artistId == artist.id || it.artistName.equals(artist.artistName, ignoreCase = true) },
                onDismiss = { quickSummaryArtist = null },
                onViewFullProfile = {
                    quickSummaryArtist = null
                    viewModel.openArtistProfile(artist)
                },
                onFollowClick = {
                    viewModel.toggleArtistFollow(artist.id)
                },
                onPlaySong = { song ->
                    viewModel.playSong(song, songs)
                }
            )
        }
    }
}

/**
 * Polished, high-fidelity grid card showcasing dynamic artist portrait,
 * verification badge, music genre chip, fans count, bio preview, and action buttons.
 */
@Composable
fun ArtistGridCard(
    artist: Artist,
    onCardClick: () -> Unit,
    onQuickSummaryClick: () -> Unit,
    onFollowClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val avatarRes = when (artist.avatarUrl) {
        "res_artist_avatar" -> R.drawable.artist_avatar_1790860424061
        "res_artist_gwamba" -> R.drawable.img_artist_gwamba_1791963358884
        "res_artist_zeze" -> R.drawable.img_artist_zeze_1791963393822
        "res_artist_sangie" -> R.drawable.img_artist_sangie_1791963375956
        else -> null
    }

    GlassBox(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onCardClick() }
            .testTag("artist_grid_card_${artist.id}"),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ZestNavySurfaceCard.copy(alpha = 0.95f),
                            ZestNavySurfaceElevated.copy(alpha = 0.98f)
                        )
                    )
                )
        ) {
            // Top Image Container with gradient overlay and badges
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                    .background(
                        Brush.radialGradient(
                            listOf(
                                ZestBlueElectric.copy(alpha = 0.7f),
                                ZestNavyDark
                            )
                        )
                    )
            ) {
                if (avatarRes != null) {
                    Image(
                        painter = painterResource(id = avatarRes),
                        contentDescription = artist.artistName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    // Modern stylized typography banner for artists without a raster image
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        ZestBlueDark,
                                        Color(0xFF13386E),
                                        ZestNavySurfaceElevated
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                color = ZestBluePrimary.copy(alpha = 0.8f),
                                shape = CircleShape,
                                modifier = Modifier.size(52.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = artist.artistName.take(2).uppercase(),
                                        color = ZestWhite,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 20.sp
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Malawi Musician",
                                color = ZestCyan.copy(alpha = 0.8f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Vignette gradient over bottom of image
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.5f to Color.Transparent,
                                1.0f to ZestNavySurfaceCard
                            )
                        )
                )

                // Featured / Verified Badge Top Left
                if (artist.isFeatured) {
                    Surface(
                        color = Color(0xFFD97706),
                        shape = RoundedCornerShape(bottomEnd = 10.dp),
                        modifier = Modifier.align(Alignment.TopStart)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = ZestWhite,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "FEATURED",
                                color = ZestWhite,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }

                // Quick summary inspect button top right
                IconButton(
                    onClick = onQuickSummaryClick,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(ZestNavyDark.copy(alpha = 0.75f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "Quick Summary",
                        tint = ZestCyan,
                        modifier = Modifier.size(16.dp)
                    )
                }

                // Genre chip at bottom of image
                Surface(
                    color = ZestNavyDark.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ZestBorderGlass),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = artist.primaryGenre,
                        color = ZestCyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            // Artist Details Section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                // Name & Verified Check
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = artist.artistName,
                        color = ZestWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    if (artist.verified) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = "Verified Malawian Artist",
                            tint = ZestCyan,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // City location
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = ZestTextTertiary,
                        modifier = Modifier.size(11.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = "${artist.topCity}, Malawi",
                        color = ZestTextTertiary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Bio summary snippet
                Text(
                    text = artist.bio,
                    color = ZestTextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Stats row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(ZestNavySurfaceCard.copy(alpha = 0.5f))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = formatStatCount(artist.followersCount),
                            color = ZestWhite,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Followers",
                            color = ZestTextTertiary,
                            fontSize = 9.sp
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(18.dp)
                            .background(ZestBorderGlass)
                    )

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = formatStatCount(artist.monthlyListeners),
                            color = ZestCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Monthly",
                            color = ZestTextTertiary,
                            fontSize = 9.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Follow / Following Action Button
                Button(
                    onClick = onFollowClick,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (artist.isFollowed) ZestNavySurfaceElevated else ZestBluePrimary,
                        contentColor = if (artist.isFollowed) ZestCyan else ZestWhite
                    ),
                    border = if (artist.isFollowed) androidx.compose.foundation.BorderStroke(1.dp, ZestCyan.copy(alpha = 0.6f)) else null,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                ) {
                    Icon(
                        imageVector = if (artist.isFollowed) Icons.Default.Check else Icons.Default.PersonAdd,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (artist.isFollowed) "Following" else "Follow Artist",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

/**
 * Interactive Profile Summary Modal dialog displaying the artist's full portrait,
 * extensive Malawian background, stats, and top tracks with instant playback.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistQuickSummaryModal(
    artist: Artist,
    artistSongs: List<com.example.data.model.Song>,
    onDismiss: () -> Unit,
    onViewFullProfile: () -> Unit,
    onFollowClick: () -> Unit,
    onPlaySong: (com.example.data.model.Song) -> Unit
) {
    val avatarRes = when (artist.avatarUrl) {
        "res_artist_avatar" -> R.drawable.artist_avatar_1790860424061
        "res_artist_gwamba" -> R.drawable.img_artist_gwamba_1791963358884
        "res_artist_zeze" -> R.drawable.img_artist_zeze_1791963393822
        "res_artist_sangie" -> R.drawable.img_artist_sangie_1791963375956
        else -> null
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ZestNavySurfaceElevated,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 10.dp)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(ZestTextTertiary.copy(alpha = 0.5f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 32.dp)
        ) {
            // Artist Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Avatar circle
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(ZestBluePrimary)
                        .border(2.dp, ZestCyan, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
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
                            fontSize = 22.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = artist.artistName,
                            color = ZestWhite,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (artist.verified) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = "Verified Artist",
                                tint = ZestCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Text(
                        text = "${artist.primaryGenre} • ${artist.topCity}, Malawi",
                        color = ZestCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "${formatStatCount(artist.followersCount)} followers • ${formatStatCount(artist.monthlyListeners)} monthly listeners",
                        color = ZestTextSecondary,
                        fontSize = 11.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Bio Summary Box
            Surface(
                color = ZestNavySurfaceCard.copy(alpha = 0.7f),
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, ZestBorderGlass),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = null,
                            tint = ZestCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Artist Biography & Heritage",
                            color = ZestWhite,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = artist.bio,
                        color = ZestTextPrimary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Popular tracks preview
            if (artistSongs.isNotEmpty()) {
                Text(
                    text = "Popular Songs (${artistSongs.size})",
                    color = ZestWhite,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(8.dp))

                artistSongs.take(2).forEach { song ->
                    Surface(
                        color = ZestNavySurfaceCard.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clickable { onPlaySong(song) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayCircle,
                                contentDescription = "Play",
                                tint = ZestCyan,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    color = ZestWhite,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${song.genre} • ${song.durationSec / 60}:${String.format("%02d", song.durationSec % 60)}",
                                    color = ZestTextTertiary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onFollowClick,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (artist.isFollowed) ZestCyan else ZestWhite
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (artist.isFollowed) "Following" else "Follow")
                }

                Button(
                    onClick = onViewFullProfile,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary),
                    modifier = Modifier.weight(1.5f)
                ) {
                    Text("View Full Profile")
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun DiscoveryStatItem(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = ZestCyan,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Column {
            Text(
                text = value,
                color = ZestWhite,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                color = ZestTextTertiary,
                fontSize = 9.sp
            )
        }
    }
}

private fun formatStatCount(count: Int): String {
    return when {
        count >= 1_000_000 -> "${String.format("%.1f", count / 1_000_000.0)}M"
        count >= 1_000 -> "${count / 1000}k"
        else -> count.toString()
    }
}
