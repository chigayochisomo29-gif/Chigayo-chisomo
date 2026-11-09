package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AdPlacement
import com.example.data.model.Song
import com.example.ui.components.CoverArtwork
import com.example.ui.components.VerificationSubscriptionDialog
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.*
import com.example.viewmodel.Screen
import com.example.viewmodel.ZestViewModel

@OptIn(ExperimentalMaterial3Api::class)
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
    }

    val isFollowing = artist != null && followedArtistIds.contains(artist.id)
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
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(artist?.artistName ?: "Artist Profile", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
                navigationIcon = {
                    IconButton(onClick = { viewModel.navigateBack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.showToast("Artist options") }) {
                        Icon(
                            imageVector = Icons.Default.MoreHoriz,
                            contentDescription = "Options",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF0A0F1D),
                    titleContentColor = Color.White
                )
            )
        },
        containerColor = Color(0xFF0A0F1D)
    ) { innerPadding ->
        if (artist == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("Artist not found.", color = Color.Gray)
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("artist_profile_screen"),
            contentPadding = PaddingValues(bottom = 120.dp)
        ) {
            // ====================================================================
            // 1. BANNER WITH SOUND WAVE GRAPHICS & OVERLAPPING AVATAR
            // (Matching Screenshot_20261109-121300_dcdf18de.jpg)
            // ====================================================================
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                ) {
                    // Top banner background with stylized audio sound wave lines
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0xFF131B2E),
                                        Color(0xFF0F172A)
                                    )
                                )
                            )
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val path = Path()
                            val midY = size.height * 0.5f
                            path.moveTo(0f, midY)
                            // Draw elegant acoustic waveform curve
                            var prevX = 0f
                            val points = listOf(
                                0.2f to 0.4f, 0.35f to 0.15f, 0.45f to 0.85f, 0.55f to 0.2f,
                                0.65f to 0.75f, 0.75f to 0.3f, 0.85f to 0.6f, 1.0f to 0.5f
                            )
                            for ((fx, fy) in points) {
                                val x = size.width * fx
                                val y = size.height * fy
                                path.quadraticTo((prevX + x) / 2f, midY, x, y)
                                prevX = x
                            }
                            drawPath(
                                path = path,
                                color = Color(0xFFFF9900).copy(alpha = 0.4f),
                                style = Stroke(width = 3.dp.toPx())
                            )
                        }
                    }

                    // Circular Artist Avatar positioned bottom-left
                    Box(
                        modifier = Modifier
                            .padding(start = 20.dp)
                            .align(Alignment.BottomStart)
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(ZestOrange, ZestCyan)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = artist.artistName.take(1).uppercase(),
                            color = Color.White,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // ====================================================================
            // 2. ARTIST NAME, USERNAME, VERIFIED BADGE & FOLLOW PILL
            // ====================================================================
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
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
                                    color = Color.White,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                if (artist.verified) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Verified Artist",
                                        tint = ZestCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = "@${artist.artistName.lowercase().replace(" ", "")}",
                                color = Color.Gray,
                                fontSize = 12.sp
                            )
                        }

                        // Follow / Following Toggle Button
                        Button(
                            onClick = { viewModel.toggleFollowArtist(artist.id) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isFollowing) Color(0xFF334155) else ZestOrange
                            ),
                            shape = RoundedCornerShape(20.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text(
                                text = if (isFollowing) "Following" else "Follow",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Bio and Genre Tags
                    Text(
                        text = artist.bio.ifBlank { "Malawian recording artist producing top hits on Zest Media." },
                        color = Color.LightGray,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Followers and Genre Row
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color(0xFF1E293B),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "#${artist.primaryGenre.uppercase()}",
                                color = Color.LightGray,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        Surface(
                            color = Color(0xFF1E293B),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "#MALAWI->LOCAL",
                                color = Color.LightGray,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        Text(
                            text = "• %,d Followers".format(artist.followersCount),
                            color = ZestOrange,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // ====================================================================
            // 3. MONTHLY STREAM MILESTONE CARD (MATCHING SCREENSHOT)
            // Yellow lightning icon in circle, "2,509 monthly streams", "Reach more fans with a boost. Keep it going!"
            // ====================================================================
            item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .clickable {
                            viewModel.showToast("Boost active for ${artist.artistName}! Elevating track placement.")
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Yellow lightning circle icon
                        Surface(
                            color = ZestAmber.copy(alpha = 0.2f),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, ZestAmber),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Bolt,
                                    contentDescription = null,
                                    tint = ZestAmber,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "%,d".format(artist.monthlyListeners.coerceAtLeast(2500)),
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "monthly streams",
                                    color = Color.LightGray,
                                    fontSize = 12.sp
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Reach more fans with a boost. ",
                                    color = Color.LightGray,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = "Keep it going!",
                                    color = ZestOrange,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // ====================================================================
            // 4. HIGHLIGHTED SECTION (MATCHING SCREENSHOT_20261109-121300)
            // Square cards with 3-dots, Artist name, Song title
            // ====================================================================
            item {
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "HIGHLIGHTED",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            color = Color.White,
                            letterSpacing = 0.5.sp
                        )

                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Filter",
                            tint = Color.LightGray,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(artistSongs.take(4)) { song ->
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                                modifier = Modifier
                                    .width(150.dp)
                                    .clickable { viewModel.playSong(song) }
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Box {
                                        CoverArtwork(
                                            title = song.title,
                                            coverUrl = song.coverUrl,
                                            size = 130.dp,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(130.dp)
                                                .clip(RoundedCornerShape(8.dp))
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
                                                tint = ZestAmber,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    Text(
                                        text = song.artistName,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = song.title,
                                        color = Color.LightGray,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ====================================================================
            // 5. ALL SONGS DISCOGRAPHY LIST
            // ====================================================================
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "More from artist (${artistSongs.size})",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        color = Color.White,
                        letterSpacing = 0.5.sp
                    )

                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "More",
                        tint = Color.LightGray,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            items(artistSongs, key = { it.id }) { song ->
                val isCurrent = currentSong?.id == song.id
                val isLiked = likedSongIds.contains(song.id)

                Card(
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 3.dp)
                        .clickable { viewModel.playSong(song) }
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
                                .size(44.dp)
                                .clip(RoundedCornerShape(6.dp))
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.title,
                                color = if (isCurrent) ZestCyan else Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${song.genre} • %,d plays".format(song.playsCount),
                                color = Color.Gray,
                                fontSize = 11.sp
                            )
                        }

                        IconButton(
                            onClick = { viewModel.toggleLike(song) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = "Like",
                                tint = if (isLiked) Color.Red else Color.LightGray,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = { viewModel.downloadSong(song) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = if (song.isOfflineDownloaded) Icons.Default.CloudDone else Icons.Default.Download,
                                contentDescription = "Download Offline",
                                tint = if (song.isOfflineDownloaded) ZestGreen else Color.LightGray,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // ====================================================================
            // 6. BOTTOM BANNER AD (MATCHING SCREENSHOT_20261109-121300)
            // "Turn your wildest ideas into real... LEARN MORE >"
            // ====================================================================
            item {
                artistAdCampaign?.let { ad ->
                    Card(
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                            .clickable { viewModel.recordAdClick(ad.id) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = ZestCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column {
                                    Text(
                                        text = ad.title,
                                        color = Color.Black,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = ad.description,
                                        color = Color.DarkGray,
                                        fontSize = 9.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Button(
                                onClick = { viewModel.recordAdClick(ad.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color.Black),
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text(ad.actionLabel, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    // Song 3-Dots Menu Dialog
    if (selectedSongForMenu != null) {
        val song = selectedSongForMenu!!
        AlertDialog(
            onDismissRequest = { selectedSongForMenu = null },
            title = { Text(song.title, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = {
                            viewModel.playSong(song)
                            selectedSongForMenu = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.PlayArrow, null, tint = ZestOrange)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Play Track", color = Color.White)
                    }

                    TextButton(
                        onClick = {
                            viewModel.toggleLike(song)
                            selectedSongForMenu = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Favorite, null, tint = Color.Red)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Favorite Song", color = Color.White)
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
                        Text("Save Offline", color = Color.White)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedSongForMenu = null }) {
                    Text("Close")
                }
            }
        )
    }
}
