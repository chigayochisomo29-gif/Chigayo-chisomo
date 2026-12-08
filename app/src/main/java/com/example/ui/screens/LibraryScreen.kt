package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Song
import com.example.data.model.UserRole
import com.example.ui.components.ArtistAvatar
import com.example.ui.components.CoverArtwork
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.*
import com.example.viewmodel.Screen
import com.example.viewmodel.ZestViewModel

@Composable
fun LibraryScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    val currentUser by viewModel.currentUser.collectAsState()
    val likedSongs by viewModel.likedSongs.collectAsState()
    val offlineDownloads by viewModel.offlineDownloads.collectAsState()
    val userPlaylists by viewModel.userPlaylists.collectAsState()
    val playHistoryItems by viewModel.playHistoryItems.collectAsState()
    val isOnline by viewModel.isOnline.collectAsState()
    val currentSong by viewModel.currentSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }

    val isOwnerOrAdmin = currentUser?.role == UserRole.ADMIN || viewModel.isPlatformOwner()
    val isArtistOrAdmin = currentUser?.role == UserRole.ARTIST || isOwnerOrAdmin

    val tabs = listOf(
        "Liked (${likedSongs.size})",
        "Offline (${offlineDownloads.size})",
        "Playlists (${userPlaylists.size})",
        "History (${playHistoryItems.size})"
    )

    if (showCreatePlaylistDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylistDialog = false },
            onCreate = { title, desc ->
                viewModel.createPlaylist(title, desc)
                showCreatePlaylistDialog = false
            }
        )
    }

    val bgColor = MaterialTheme.colorScheme.background
    val primaryTextColor = MaterialTheme.colorScheme.onBackground
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .statusBarsPadding()
            .testTag("library_screen"),
        contentPadding = PaddingValues(bottom = 148.dp)
    ) {
        // Spotify/Audiomack-inspired Library Header + Utility Shortcuts
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { viewModel.navigateTo(Screen.Profile) }
                ) {
                    ArtistAvatar(
                        name = currentUser?.fullName ?: "Z",
                        avatarUrl = currentUser?.avatarUrl,
                        size = 38.dp,
                        borderColor = ZestBluePrimary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "My Library",
                            color = primaryTextColor,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 22.sp
                        )
                        Text(
                            text = "Saved tracks, offline music & playlists",
                            color = secondaryTextColor,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isOwnerOrAdmin) {
                        IconButton(onClick = { viewModel.navigateTo(Screen.AdminDashboard) }) {
                            Icon(
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = "Admin Dashboard",
                                tint = ZestCyan,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                    if (isArtistOrAdmin) {
                        IconButton(onClick = { viewModel.navigateTo(Screen.Insights) }) {
                            Icon(
                                imageVector = Icons.Default.BarChart,
                                contentDescription = "Creator Insights",
                                tint = primaryTextColor,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                    IconButton(onClick = { viewModel.navigateTo(Screen.Downloads) }) {
                        Icon(
                            imageVector = Icons.Default.CloudDownload,
                            contentDescription = "Offline Vault",
                            tint = primaryTextColor,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    IconButton(onClick = { viewModel.navigateTo(Screen.Settings) }) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = primaryTextColor,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
        }

        // Quick Creator / Account Shortcuts
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = ZestCharcoalCard,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.8.dp, ZestBorderSubtle),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { viewModel.navigateTo(Screen.Profile) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.AccountCircle, null, tint = ZestBluePrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = currentUser?.fullName ?: "Sign In / Profile",
                            color = ZestWhite,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    color = ZestCharcoalCard,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.8.dp, ZestBorderSubtle),
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            if (isArtistOrAdmin) viewModel.navigateTo(Screen.UploadMusic)
                            else viewModel.navigateTo(Screen.CreatorEarnings())
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isArtistOrAdmin) Icons.Default.CloudUpload else Icons.Default.Payments,
                            null,
                            tint = ZestCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isArtistOrAdmin) "Upload Track" else "Creator Hub",
                            color = ZestWhite,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // Spotify-Style Pill Filter Tabs
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tabs.forEachIndexed { idx, label ->
                    val selected = selectedTab == idx
                    Surface(
                        color = if (selected) ZestBluePrimary else ZestCharcoalElevated,
                        shape = RoundedCornerShape(50),
                        border = if (selected) null else BorderStroke(0.8.dp, ZestBorderSubtle),
                        modifier = Modifier
                            .testTag("library_tab_$idx")
                            .clickable { selectedTab = idx }
                    ) {
                        Text(
                            text = label,
                            color = if (selected) ZestWhite else ZestTextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            maxLines = 1
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        when (selectedTab) {
            0 -> {
                if (likedSongs.isEmpty()) {
                    item {
                        LibraryEmptyState(
                            icon = Icons.Default.FavoriteBorder,
                            title = "No liked songs yet",
                            subtitle = "Tap the heart on any track to keep it in your library."
                        )
                    }
                } else {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Liked Tracks",
                                color = ZestWhite,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Button(
                                onClick = { viewModel.playSong(likedSongs.first()) },
                                colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary),
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Icon(Icons.Default.PlayArrow, null, tint = ZestWhite, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Play All", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ZestWhite)
                            }
                        }
                    }

                    items(likedSongs, key = { it.id }) { song ->
                        val isCurrent = currentSong?.id == song.id
                        Surface(
                            color = if (isCurrent) ZestBluePrimary.copy(alpha = 0.14f) else ZestCharcoalCard,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.8.dp, if (isCurrent) ZestBluePrimary.copy(alpha = 0.45f) else ZestBorderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .clickable { viewModel.playSong(song) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    CoverArtwork(
                                        title = song.title,
                                        coverUrl = song.coverUrl,
                                        size = 48.dp,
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
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = song.artistName,
                                                color = ZestTextSecondary,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            VerifiedBadge(
                                                isVerified = true,
                                                artistName = song.artistName,
                                                viewModel = viewModel,
                                                size = 12.dp
                                            )
                                            Text(
                                                text = " • ${song.genre}",
                                                color = ZestTextTertiary,
                                                fontSize = 11.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { viewModel.toggleLike(song) }) {
                                        Icon(
                                            imageVector = Icons.Default.Favorite,
                                            contentDescription = "Unlike",
                                            tint = ZestBluePrimary,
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
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                if (offlineDownloads.isEmpty()) {
                    item {
                        LibraryEmptyState(
                            icon = Icons.Default.CloudDownload,
                            title = "No offline tracks yet",
                            subtitle = "Download any song to listen without internet data."
                        )
                    }
                } else {
                    items(offlineDownloads, key = { it.songId }) { dl ->
                        val offlineSong = Song(
                            id = dl.songId,
                            title = dl.title,
                            artistId = "offline",
                            artistName = dl.artistName,
                            coverUrl = dl.coverUrl,
                            audioUrl = dl.localFilePath,
                            isOfflineDownloaded = true,
                            localFilePath = dl.localFilePath,
                            genre = "Offline",
                            approved = true
                        )
                        val isCurrent = currentSong?.id == dl.songId
                        Surface(
                            color = if (isCurrent) ZestBluePrimary.copy(alpha = 0.14f) else ZestCharcoalCard,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.8.dp, if (isCurrent) ZestBluePrimary.copy(alpha = 0.45f) else ZestBorderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .clickable { viewModel.playSong(offlineSong) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    CoverArtwork(title = dl.title, coverUrl = dl.coverUrl, size = 48.dp, cornerRadius = 8.dp)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = dl.title,
                                            color = if (isCurrent) ZestCyan else ZestWhite,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${dl.artistName} • %.1f MB • Offline".format(dl.fileSizeMb),
                                            fontSize = 11.sp,
                                            color = ZestGreen
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = {
                                        if (isCurrent) viewModel.togglePlayPause() else viewModel.playSong(offlineSong)
                                    }) {
                                        Icon(
                                            imageVector = if (isCurrent && isPlaying) Icons.Default.PauseCircle else Icons.Default.PlayCircle,
                                            contentDescription = "Play Offline",
                                            tint = ZestBluePrimary,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    IconButton(onClick = { viewModel.deleteDownload(dl.songId) }) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Delete Download",
                                            tint = ZestTextSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                item {
                    Surface(
                        color = ZestCharcoalCard,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.8.dp, ZestBluePrimary.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clickable { showCreatePlaylistDialog = true }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = ZestBluePrimary.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Add, null, tint = ZestBluePrimary, modifier = Modifier.size(22.dp))
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Create New Playlist", color = ZestWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("Organize your favorite Malawian tracks", fontSize = 11.sp, color = ZestTextSecondary)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                if (userPlaylists.isEmpty()) {
                    item {
                        LibraryEmptyState(
                            icon = Icons.Default.QueueMusic,
                            title = "No custom playlists yet",
                            subtitle = "Create a playlist above or add any track from the player."
                        )
                    }
                } else {
                    items(userPlaylists, key = { it.id }) { pl ->
                        Surface(
                            color = ZestCharcoalCard,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.8.dp, ZestBorderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        color = ZestBlueDeep,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.size(46.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.QueueMusic, null, tint = ZestCyan, modifier = Modifier.size(22.dp))
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(pl.title, color = ZestWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        Text(
                                            text = if (pl.description.isNotBlank()) "${pl.songCount} tracks • ${pl.description}" else "${pl.songCount} tracks",
                                            fontSize = 11.sp,
                                            color = ZestTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                IconButton(onClick = { viewModel.deletePlaylist(pl.id) }) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Delete Playlist",
                                        tint = ZestTextSecondary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                val pendingSyncCount = playHistoryItems.count { it.isPendingSync }
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Recently Played",
                                color = primaryTextColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = when {
                                    pendingSyncCount > 0 -> "Room cache active • $pendingSyncCount track(s) queued to sync when online"
                                    !isOnline -> "Offline mode • Loaded from Room database"
                                    else -> "Cached locally in Room for offline access"
                                },
                                color = if (pendingSyncCount > 0 || !isOnline) ZestCyan else secondaryTextColor,
                                fontSize = 11.sp
                            )
                        }
                        if (playHistoryItems.isNotEmpty()) {
                            TextButton(onClick = { viewModel.clearPlayHistory() }) {
                                Text("Clear", color = ZestBluePrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                if (playHistoryItems.isEmpty()) {
                    item {
                        LibraryEmptyState(
                            icon = Icons.Default.History,
                            title = "No play history yet",
                            subtitle = "Tracks you listen to are automatically cached in Room so your history stays available offline."
                        )
                    }
                } else {
                    val historyQueue = playHistoryItems.map { it.song }
                    items(playHistoryItems, key = { it.id }) { entry ->
                        val song = entry.song
                        val isCurrent = currentSong?.id == song.id
                        Surface(
                            color = if (isCurrent) ZestBluePrimary.copy(alpha = 0.14f) else ZestCharcoalCard,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.8.dp, if (isCurrent) ZestBluePrimary.copy(alpha = 0.45f) else ZestBorderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .testTag("history_item_${song.id}")
                                .clickable { viewModel.playSong(song, historyQueue) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    CoverArtwork(
                                        title = song.title,
                                        coverUrl = song.coverUrl,
                                        size = 48.dp,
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
                                            text = "${song.artistName} • Played ${entry.playCount}x • ${formatRelativeHistoryTime(entry.playedAt)}",
                                            color = ZestTextSecondary,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (entry.isPendingSync) {
                                        Icon(
                                            imageVector = Icons.Default.CloudQueue,
                                            contentDescription = "Queued offline play awaiting sync",
                                            tint = ZestCyan,
                                            modifier = Modifier
                                                .padding(end = 6.dp)
                                                .size(16.dp)
                                        )
                                    }
                                    if (song.isOfflineDownloaded) {
                                        Icon(
                                            imageVector = Icons.Default.DownloadDone,
                                            contentDescription = "Available offline",
                                            tint = ZestGreen,
                                            modifier = Modifier
                                                .padding(end = 4.dp)
                                                .size(17.dp)
                                        )
                                    }
                                    IconButton(onClick = {
                                        if (isCurrent) viewModel.togglePlayPause() else viewModel.playSong(song, historyQueue)
                                    }) {
                                        Icon(
                                            imageVector = if (isCurrent && isPlaying) Icons.Default.PauseCircle else Icons.Default.PlayCircle,
                                            contentDescription = "Play from history",
                                            tint = ZestBluePrimary,
                                            modifier = Modifier.size(24.dp)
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
}

private fun formatRelativeHistoryTime(timestampMs: Long): String {
    val diffSec = ((System.currentTimeMillis() - timestampMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "Just now"
        diffSec < 3600L -> "${diffSec / 60L}m ago"
        diffSec < 86400L -> "${diffSec / 3600L}h ago"
        else -> "${diffSec / 86400L}d ago"
    }
}

@Composable
private fun LibraryEmptyState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Surface(
        color = ZestCharcoalCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.8.dp, ZestBorderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ZestBluePrimary,
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                color = ZestWhite,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = ZestTextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
