package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.AdPlacement
import com.example.data.model.Song
import com.example.ui.components.ArtistAvatar
import com.example.ui.components.CoverArtwork
import com.example.ui.components.VerificationSubscriptionDialog
import com.example.ui.theme.*
import com.example.viewmodel.ZestViewModel

@Composable
fun ArtistProfileScreen(
    artistId: String,
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    val artists by viewModel.artists.collectAsState()
    val songs by viewModel.approvedSongs.collectAsState()
    val likedSongIds by viewModel.likedSongIds.collectAsState()
    val followedArtistIds by viewModel.followedArtistIds.collectAsState()
    val currentSong by viewModel.currentSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val user by viewModel.currentUser.collectAsState()
    val activeAds by viewModel.activeAds.collectAsState()

    val artist = artists.firstOrNull { it.id == artistId }
    val artistSongs = remember(artist, songs) {
        if (artist == null) emptyList()
        else songs.filter { it.artistName.equals(artist.artistName, ignoreCase = true) || it.artistId == artist.id }
            .sortedByDescending { it.playsCount }
    }
    val totalArtistPlays = remember(artistSongs) {
        artistSongs.sumOf { it.playsCount }
    }

    val isFollowing = artist != null && followedArtistIds.contains(artist.id)
    val isSelfArtist = artist != null && user != null && (user?.id == artist.id || user?.artistProfileId == artist.id)
    val followingCountDisplay = if (isSelfArtist) followedArtistIds.size else 0

    var showVerificationModal by remember { mutableStateOf(false) }
    var selectedSongForMenu by remember { mutableStateOf<Song?>(null) }

    val artistAdCampaign = remember(activeAds) {
        activeAds.firstOrNull { it.placement == AdPlacement.FEED_INLINE && it.isActive }
            ?: activeAds.firstOrNull { it.isActive }
    }

    LaunchedEffect(artistAdCampaign) {
        artistAdCampaign?.let { viewModel.recordAdImpression(it.id) }
    }

    if (showVerificationModal) {
        VerificationSubscriptionDialog(
            user = user,
            onDismiss = { showVerificationModal = false },
            onSubmitProof = { method, phone, name, ref, note ->
                viewModel.submitVerificationRequest(method, phone, name, ref, note)
                showVerificationModal = false
            },
            viewModel = viewModel
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ZestBlack)
            .testTag("artist_profile_screen")
    ) {
        if (artist == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("Artist not found.", color = ZestTextSecondary)
                Spacer(modifier = Modifier.height(12.dp))
                TextButton(onClick = { viewModel.navigateBack() }) {
                    Text("Go Back", color = ZestCyan)
                }
            }
            return
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 140.dp)
        ) {
            // ====================================================================
            // 1. LARGE COVER IMAGE & OVERLAPPING CIRCULAR PROFILE PICTURE
            // ====================================================================
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
                ) {
                    // Large Cover Image with Subtle Blue Waveform Fallback
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(206.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(ZestBlueDeep, ZestCharcoalCard, ZestBlack)
                                )
                            )
                    ) {
                        val heroCover = artist.bannerUrl?.takeIf { it.isNotBlank() } ?: artist.avatarUrl
                        if (!heroCover.isNullOrBlank()) {
                            AsyncImage(
                                model = heroCover,
                                contentDescription = "${artist.artistName} cover image",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val path = Path()
                                val midY = size.height * 0.55f
                                path.moveTo(0f, midY)
                                var prevX = 0f
                                val points = listOf(
                                    0.2f to 0.35f, 0.35f to 0.18f, 0.48f to 0.8f, 0.6f to 0.25f,
                                    0.72f to 0.7f, 0.85f to 0.3f, 1.0f to 0.52f
                                )
                                for ((fx, fy) in points) {
                                    val x = size.width * fx
                                    val y = size.height * fy
                                    path.quadraticTo((prevX + x) / 2f, midY, x, y)
                                    prevX = x
                                }
                                drawPath(
                                    path = path,
                                    color = ZestBluePrimary.copy(alpha = 0.45f),
                                    style = Stroke(width = 3.dp.toPx())
                                )
                            }
                        }

                        // Dark bottom gradient scrim blending into pure black
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            ZestBlack.copy(alpha = 0.35f),
                                            Color.Transparent,
                                            ZestBlack.copy(alpha = 0.92f)
                                        )
                                    )
                                )
                        )
                    }

                    // Top Floating Controls (Back & Options)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = ZestBlack.copy(alpha = 0.65f),
                            shape = CircleShape,
                            modifier = Modifier
                                .size(40.dp)
                                .clickable { viewModel.navigateBack() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = ZestWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Surface(
                            color = ZestBlack.copy(alpha = 0.65f),
                            shape = CircleShape,
                            modifier = Modifier
                                .size(40.dp)
                                .clickable { showVerificationModal = true }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.MoreHoriz,
                                    contentDescription = "Options",
                                    tint = ZestWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Large Overlapping Circular Profile Picture
                    Box(
                        modifier = Modifier
                            .padding(start = 16.dp)
                            .align(Alignment.BottomStart)
                    ) {
                        ArtistAvatar(
                            name = artist.artistName,
                            avatarUrl = artist.avatarUrl,
                            size = 92.dp,
                            borderColor = ZestBlack
                        )
                    }
                }
            }

            // ====================================================================
            // 2. ARTIST NAME, USERNAME, BLUE BADGE & FOLLOW / FOLLOWING BUTTON
            // ====================================================================
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = artist.artistName,
                                    color = ZestWhite,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-0.4).sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (artist.verified) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Default.Verified,
                                        contentDescription = "Verified Blue Badge",
                                        tint = ZestBluePrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Text(
                                text = "@${artist.artistName.lowercase().replace(" ", "")}",
                                color = ZestTextSecondary,
                                fontSize = 13.sp
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        // Clear FOLLOW / FOLLOWING Button
                        Button(
                            onClick = { viewModel.toggleFollowArtist(artist.id) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isFollowing) ZestCharcoalElevated else ZestBluePrimary
                            ),
                            border = if (isFollowing) BorderStroke(1.dp, ZestBorderSubtle) else null,
                            shape = RoundedCornerShape(22.dp),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                            modifier = Modifier
                                .height(38.dp)
                                .testTag("artist_follow_button")
                        ) {
                            Text(
                                text = if (isFollowing) "FOLLOWING" else "FOLLOW",
                                color = ZestWhite,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // ====================================================================
                    // 3. FOLLOWERS, FOLLOWING, MONTHLY LISTENERS & TOTAL PLAYS
                    // ====================================================================
                    Surface(
                        color = ZestCharcoalCard,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.8.dp, ZestBorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            ArtistStatColumn(
                                value = formatCompactMetric(artist.followersCount.toLong()),
                                label = "Followers"
                            )
                            ArtistStatColumn(
                                value = formatCompactMetric(followingCountDisplay.toLong()),
                                label = "Following"
                            )
                            ArtistStatColumn(
                                value = formatCompactMetric(artist.monthlyListeners.toLong()),
                                label = "Monthly Listeners"
                            )
                            ArtistStatColumn(
                                value = formatCompactMetric(totalArtistPlays),
                                label = "Total Plays"
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = artist.bio.ifBlank { "Malawian recording artist streaming on Zest Media." },
                        color = ZestTextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(color = ZestCharcoalElevated, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = "#${artist.primaryGenre.uppercase()}",
                                color = ZestCyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Surface(color = ZestCharcoalElevated, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = artist.topCity.uppercase(),
                                color = ZestTextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // ====================================================================
            // 4. HIGHLIGHTED MUSIC (HORIZONTAL CARDS)
            // ====================================================================
            if (artistSongs.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Highlighted Music",
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = ZestWhite
                            )
                            if (artistSongs.isNotEmpty()) {
                                TextButton(
                                    onClick = { viewModel.playSong(artistSongs.first(), artistSongs) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Icon(Icons.Default.PlayArrow, null, tint = ZestCyan, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Play All", color = ZestCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(artistSongs.take(6)) { song ->
                                val isCurrentPlaying = currentSong?.id == song.id && isPlaying
                                Column(
                                    modifier = Modifier
                                        .width(146.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { viewModel.playSong(song, artistSongs) }
                                ) {
                                    Box {
                                        CoverArtwork(
                                            title = song.title,
                                            coverUrl = song.coverUrl,
                                            size = 146.dp,
                                            cornerRadius = 10.dp
                                        )
                                        IconButton(
                                            onClick = { selectedSongForMenu = song },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(2.dp)
                                                .size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.MoreVert,
                                                contentDescription = "Options",
                                                tint = ZestWhite,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = song.title,
                                        color = if (isCurrentPlaying) ZestCyan else ZestWhite,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "%,d plays".format(song.playsCount),
                                        color = ZestTextSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ====================================================================
            // 5. TOP TRACKS LIST
            // ====================================================================
            item {
                Text(
                    text = "Top Tracks (${artistSongs.size})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = ZestWhite,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }

            itemsIndexed(artistSongs, key = { _, it -> it.id }) { idx, song ->
                val isCurrent = currentSong?.id == song.id
                val isLiked = likedSongIds.contains(song.id)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.playSong(song, artistSongs) }
                        .background(if (isCurrent) ZestCharcoalCard else Color.Transparent)
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${idx + 1}",
                        color = if (idx < 3) ZestBluePrimary else ZestTextSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        modifier = Modifier.width(26.dp)
                    )
                    CoverArtwork(
                        coverUrl = song.coverUrl,
                        title = song.title,
                        size = 48.dp,
                        cornerRadius = 6.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            color = if (isCurrent) ZestCyan else ZestWhite,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${song.genre} • %,d plays".format(song.playsCount),
                            color = ZestTextSecondary,
                            fontSize = 11.sp
                        )
                    }
                    IconButton(
                        onClick = { viewModel.toggleLike(song) },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Like",
                            tint = if (isLiked) ZestBluePrimary else ZestTextSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = { viewModel.downloadSong(song) },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = if (song.isOfflineDownloaded) Icons.Default.CheckCircle else Icons.Default.Download,
                            contentDescription = "Download Offline",
                            tint = if (song.isOfflineDownloaded) ZestGreen else ZestTextSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            // ====================================================================
            // 6. CLEAN SPONSORED FOOTER BANNER
            // ====================================================================
            item {
                artistAdCampaign?.let { ad ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ZestCharcoalCard,
                        border = BorderStroke(0.8.dp, ZestBorderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .clickable { viewModel.recordAdClick(ad.id) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "SPONSORED • ${ad.title}",
                                    color = ZestCyan,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = ad.description,
                                    color = ZestTextSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = { viewModel.recordAdClick(ad.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary),
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Text(ad.actionLabel, color = ZestWhite, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (selectedSongForMenu != null) {
        val song = selectedSongForMenu!!
        AlertDialog(
            onDismissRequest = { selectedSongForMenu = null },
            containerColor = ZestCharcoalCard,
            title = { Text(song.title, fontWeight = FontWeight.Bold, color = ZestWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = {
                            viewModel.playSong(song)
                            selectedSongForMenu = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.PlayArrow, null, tint = ZestBluePrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Play Track", color = ZestWhite)
                    }
                    TextButton(
                        onClick = {
                            viewModel.toggleLike(song)
                            selectedSongForMenu = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Favorite, null, tint = ZestBluePrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Favorite Song", color = ZestWhite)
                    }
                    TextButton(
                        onClick = {
                            viewModel.downloadSong(song)
                            selectedSongForMenu = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Download, null, tint = ZestCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Save Offline", color = ZestWhite)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedSongForMenu = null }) {
                    Text("Close", color = ZestCyan)
                }
            }
        )
    }
}

@Composable
private fun ArtistStatColumn(
    value: String,
    label: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            color = ZestWhite,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 15.sp
        )
        Text(
            text = label,
            color = ZestTextSecondary,
            fontSize = 10.sp
        )
    }
}

private fun formatCompactMetric(value: Long): String {
    return when {
        value >= 1_000_000L -> String.format("%.1fM", value / 1_000_000.0)
        value >= 1_000L -> String.format("%.1fK", value / 1_000.0)
        else -> value.toString()
    }
}
