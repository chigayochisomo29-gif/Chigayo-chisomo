package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.*
import com.example.ui.components.AnimatedAudioWaveIndicator
import com.example.ui.components.CoverArtwork
import com.example.ui.components.EditProfileDialog
import com.example.ui.components.VerificationSubscriptionDialog
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.*
import com.example.viewmodel.Screen
import com.example.viewmodel.ZestViewModel

@Composable
fun UserProfileScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    val user by viewModel.currentUser.collectAsState()
    val isOwner = viewModel.isPlatformOwner(user)
    val isArtist = user != null && (user?.isArtist == true || user?.role == UserRole.ARTIST) && !isOwner

    when {
        isOwner -> MasterAdminAccountPanel(viewModel = viewModel, user = user, modifier = modifier)
        isArtist -> ArtistAccountPanel(viewModel = viewModel, user = user, modifier = modifier)
        else -> ListenerAccountPanel(viewModel = viewModel, user = user, modifier = modifier)
    }
}

// ====================================================================
// 1. LISTENER ACCOUNT PANEL
// ====================================================================

@Composable
private fun ListenerAccountPanel(
    viewModel: ZestViewModel,
    user: User?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val likedSongs by viewModel.likedSongs.collectAsState()
    val downloads by viewModel.offlineDownloads.collectAsState()
    val playlists by viewModel.userPlaylists.collectAsState()
    val artists by viewModel.artists.collectAsState()
    val followedIds by viewModel.followedArtistIds.collectAsState()
    val listenerSettings by viewModel.listenerSettings.collectAsState()

    var showEditDialog by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var showVipPaymentDialog by remember { mutableStateOf(false) }

    if (showVipPaymentDialog) {
        VerificationSubscriptionDialog(
            viewModel = viewModel,
            onDismiss = { showVipPaymentDialog = false },
            purpose = "VIP_PASS",
            amountMwk = 2500,
            dialogTitle = "Zest VIP Ad-Free Pass",
            subtitleText = "Pay MK 2,500 via PayChangu (Airtel Money, TNM Mpamba, or Card) to unlock ad-free streaming.",
            verifyButtonLabel = "Verify Payment & Activate VIP"
        )
    }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.updateUserAvatar(uri.toString())
    }

    if (showEditDialog && user != null) {
        EditProfileDialog(
            initialName = user.fullName,
            initialBio = user.bio,
            onDismiss = { showEditDialog = false },
            onSave = { name, bio ->
                viewModel.updateUserProfile(name, bio)
                showEditDialog = false
            }
        )
    }

    if (showCreatePlaylistDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylistDialog = false },
            onCreate = { title, desc ->
                viewModel.createPlaylist(title, desc)
                showCreatePlaylistDialog = false
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 120.dp)
            .testTag("user_profile_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Header with Listener Avatar & Identity
        Card(
            shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(ZestBlueDeep.copy(alpha = 0.55f), Color.Transparent)
                        )
                    )
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { viewModel.navigateBack() },
                        modifier = Modifier.testTag("profile_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "Account",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = { viewModel.navigateTo(Screen.Settings) }) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = ZestCyan
                        )
                    }
                }

                Box(contentAlignment = Alignment.BottomEnd) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(CircleShape)
                            .border(3.dp, ZestBluePrimary, CircleShape)
                            .background(Brush.linearGradient(listOf(ZestBluePrimary, ZestCyan)))
                            .clickable {
                                avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (user?.avatarUrl != null) {
                            AsyncImage(
                                model = user.avatarUrl,
                                contentDescription = "Profile Picture",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = (user?.fullName?.take(1) ?: "L").uppercase(),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 36.sp
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = ZestBluePrimary,
                        modifier = Modifier
                            .size(28.dp)
                            .clickable {
                                avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.CameraAlt, contentDescription = "Change Picture", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                Text(
                    text = user?.fullName ?: "Music Listener",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "@${user?.username?.ifBlank { "listener_mw" } ?: "listener_mw"} • ${user?.email ?: "user@zestmedia.mw"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Subscription Badge & PayChangu Upgrade CTA
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (listenerSettings.isVipSubscriptionActive) NeonEmerald.copy(alpha = 0.2f) else ZestBluePrimary.copy(alpha = 0.2f),
                    modifier = if (!listenerSettings.isVipSubscriptionActive) Modifier.clickable { showVipPaymentDialog = true } else Modifier
                ) {
                    Text(
                        text = if (listenerSettings.isVipSubscriptionActive) "Zest VIP Ad-Free Pass Active" else "Standard Free Tier • Tap to Upgrade VIP (MK 2,500)",
                        color = if (listenerSettings.isVipSubscriptionActive) NeonEmerald else ZestCyan,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showEditDialog = true },
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Edit Profile", fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            val sendIntent = Intent().apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TEXT, "Check out my music taste on Zest Media Malawi! Stream top Malawian music at https://zestmedia.mw/u/${user?.username ?: "listener"}")
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Zest Media Profile"))
                        },
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Share Account", fontSize = 12.sp)
                    }
                }
            }
        }

        // Stats Row (Playlists, Liked, Offline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AccountStatBox(label = "Playlists", count = playlists.size.toString(), color = ElectricCyan, modifier = Modifier.weight(1f))
            AccountStatBox(label = "Favourite Songs", count = likedSongs.size.toString(), color = ZestOrange, modifier = Modifier.weight(1f), onClick = { viewModel.navigateTo(Screen.Library) })
            AccountStatBox(label = "Offline Vault", count = downloads.size.toString(), color = NeonEmerald, modifier = Modifier.weight(1f), onClick = { viewModel.navigateTo(Screen.Downloads) })
        }

        // My Playlists Section
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("My Playlists (${playlists.size})", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    TextButton(onClick = { showCreatePlaylistDialog = true }) {
                        Text("+ Create Playlist", color = ElectricCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                playlists.forEach { pl ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.background.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(shape = CircleShape, color = ElectricCyan.copy(alpha = 0.2f), modifier = Modifier.size(36.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.QueueMusic, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(20.dp))
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(pl.title, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("${pl.songCount} tracks • ${pl.description}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                }
                            }
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Followed Malawian Artists
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Followed Artists (${followedIds.size})", fontWeight = FontWeight.Bold, fontSize = 15.sp)

                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val followedArtistsList = artists.filter { followedIds.contains(it.id) }
                    items(followedArtistsList, key = { it.id }) { artist ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(70.dp)
                                .clickable { viewModel.navigateTo(Screen.ArtistDetail(artist.id)) }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(ElectricCyan.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(artist.artistName.take(1), fontWeight = FontWeight.Bold, fontSize = 18.sp, color = ElectricCyan)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(artist.artistName, fontSize = 11.sp, maxLines = 1, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }

        // Settings & Logout Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ProfileMenuItem(
                    icon = Icons.Default.Settings,
                    title = "Listener Settings & Audio Preferences",
                    onClick = { viewModel.navigateTo(Screen.Settings) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                ProfileMenuItem(
                    icon = Icons.AutoMirrored.Filled.ExitToApp,
                    title = "Logout",
                    iconColor = MaterialTheme.colorScheme.error,
                    onClick = { viewModel.logout() }
                )
            }
        }
    }
}

// ====================================================================
// 2. ARTIST ACCOUNT PANEL
// ====================================================================

@Composable
private fun ArtistAccountPanel(
    viewModel: ZestViewModel,
    user: User?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val approvedSongs by viewModel.approvedSongs.collectAsState()
    val artists by viewModel.artists.collectAsState()
    val wallet by viewModel.currentArtistWallet.collectAsState()
    val isVerified = viewModel.isUserBadgeVerified(user)
    val currentSong by viewModel.currentSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()

    var showVerificationDialog by remember { mutableStateOf(false) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showMonetizationDialog by remember { mutableStateOf(false) }
    var songToDelete by remember { mutableStateOf<Song?>(null) }
    val monetization by viewModel.currentArtistMonetization.collectAsState()

    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.updateUserCover(uri.toString())
    }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.updateUserAvatar(uri.toString())
    }

    val followedIds by viewModel.followedArtistIds.collectAsState()
    val currentArtistAllSongs by viewModel.currentArtistAllSongs.collectAsState()

    val myArtist = remember(user, artists) {
        artists.firstOrNull { it.id == user?.id || it.artistName.equals(user?.fullName, ignoreCase = true) }
    }

    val mySongs = remember(myArtist, approvedSongs, currentArtistAllSongs, user) {
        (currentArtistAllSongs + approvedSongs.filter {
            (myArtist != null && (it.artistId == myArtist.id || it.artistName.equals(myArtist.artistName, ignoreCase = true))) ||
                    (user != null && (it.artistId == user.id || it.artistName.equals(user.fullName, ignoreCase = true)))
        }).distinctBy { it.id }
    }

    if (showVerificationDialog) {
        VerificationSubscriptionDialog(
            user = user,
            onDismiss = { showVerificationDialog = false },
            onSubmitProof = { method, phone, name, ref, note ->
                viewModel.submitVerificationRequest(method, phone, name, ref, note)
                showVerificationDialog = false
            },
            viewModel = viewModel
        )
    }

    if (showMonetizationDialog && user != null) {
        ArtistMonetizationApplicationDialog(
            artistName = user.fullName,
            followersCount = monetization.followersCount,
            totalListeners = monetization.totalListeners,
            onDismiss = { showMonetizationDialog = false },
            onSubmit = { phone, provider, natId, notes ->
                viewModel.submitMonetizationApplication(
                    phone = phone,
                    provider = provider,
                    nationalId = natId,
                    statementNote = notes
                ) { success, _ ->
                    if (success) showMonetizationDialog = false
                }
            }
        )
    }

    if (showEditProfileDialog && user != null) {
        EditProfileDialog(
            initialName = user.fullName,
            initialBio = user.bio,
            onDismiss = { showEditProfileDialog = false },
            onSave = { name, bio ->
                viewModel.updateUserProfile(name, bio)
                showEditProfileDialog = false
            }
        )
    }

    if (songToDelete != null) {
        AlertDialog(
            onDismissRequest = { songToDelete = null },
            title = { Text("Delete Song", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to delete '${songToDelete?.title}' from your catalog?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteSong(songToDelete!!.id)
                        songToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                ) { Text("Delete", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { songToDelete = null }) { Text("Cancel") } }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 120.dp)
            .testTag("artist_account_panel"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Cover Photo Banner & Avatar
        Box(modifier = Modifier.fillMaxWidth().height(210.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .background(Brush.verticalGradient(listOf(ZestBlueDeep, ZestBluePrimary.copy(alpha = 0.45f), MaterialTheme.colorScheme.background)))
            ) {
                if (user?.coverUrl != null) {
                    AsyncImage(
                        model = user.coverUrl,
                        contentDescription = "Artist Cover Photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.background.copy(alpha = 0.85f))))
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp)
                        .size(36.dp)
                        .clickable { viewModel.navigateBack() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(14.dp)
                        .clickable {
                            coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                ) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Upload Cover", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Avatar overlapping cover
            Box(modifier = Modifier.align(Alignment.BottomStart).padding(start = 20.dp)) {
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clip(CircleShape)
                        .border(3.dp, MaterialTheme.colorScheme.background, CircleShape)
                        .background(Brush.linearGradient(listOf(ZestOrange, ElectricCyan)))
                        .clickable {
                            avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (user?.avatarUrl != null) {
                        AsyncImage(model = user.avatarUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Text(text = (user?.fullName?.take(1) ?: "A").uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 34.sp)
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = ZestOrange,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(28.dp)
                        .clickable {
                            avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                    }
                }
            }
        }

        // Details Row
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(user?.fullName ?: "Artist", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                        Spacer(modifier = Modifier.width(6.dp))
                        if (isVerified) {
                            VerifiedBadge(isVerified = true, size = 18.dp)
                        }
                    }
                    Text("@${user?.username?.ifBlank { "artist_mw" } ?: "artist_mw"} • ${user?.email}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { showEditProfileDialog = true }, shape = RoundedCornerShape(20.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                        Text("Edit", fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            val sendIntent = Intent().apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TEXT, "Stream music by ${user?.fullName} on Zest Media Malawi! https://zestmedia.mw/artist/${myArtist?.id ?: user?.id}")
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Artist Profile"))
                        },
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(13.dp))
                    }
                }
            }

            if (!user?.bio.isNullOrBlank()) {
                Text(user!!.bio, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            }

            // Public followers & Following
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("%,d Followers".format(myArtist?.followersCount ?: 0), fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ElectricCyan)
                Text("%,d Following".format(followedIds.size), fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // Verification CTA if not verified
            if (!isVerified) {
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = { showVerificationDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Verified, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Get Blue Artist Verification Badge (MK 3,000)", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }

        // Quick Artist Action Tiles (Upload Music, Wallet, Insights)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = ZestOrange.copy(alpha = 0.15f)),
                border = BorderStroke(1.dp, ZestOrange.copy(alpha = 0.4f)),
                modifier = Modifier.weight(1f).clickable { viewModel.navigateTo(Screen.UploadMusic) }
            ) {
                Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.CloudUpload, contentDescription = null, tint = ZestOrange, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Upload Song", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZestOrange)
                }
            }

            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = NeonEmerald.copy(alpha = 0.15f)),
                border = BorderStroke(1.dp, NeonEmerald.copy(alpha = 0.4f)),
                modifier = Modifier.weight(1f).clickable { viewModel.navigateTo(Screen.CreatorEarnings(myArtist?.id ?: user?.id)) }
            ) {
                Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("PayChangu Payouts", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = NeonEmerald)
                    Text("MK %,.0f".format(wallet.availableBalance), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = ElectricCyan.copy(alpha = 0.15f)),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.4f)),
                modifier = Modifier.weight(1f).clickable { viewModel.navigateTo(Screen.Insights) }
            ) {
                Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Analytics, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("My Insights", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ElectricCyan)
                }
            }
        }

        // ================================================================
        // ARTIST MONETIZATION SECTION
        // Minimum: 20,000 genuine followers & 800,000 genuine total listeners
        // ================================================================
        val followersProgress = (monetization.followersCount.toFloat() / MIN_MONETIZATION_FOLLOWERS.toFloat()).coerceIn(0f, 1f)
        val listenersProgress = (monetization.totalListeners.toFloat() / MIN_MONETIZATION_LISTENERS.toFloat()).coerceIn(0f, 1f)
        val followersQualified = monetization.followersCount >= MIN_MONETIZATION_FOLLOWERS
        val listenersQualified = monetization.totalListeners >= MIN_MONETIZATION_LISTENERS
        val isEligible = followersQualified && listenersQualified

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            border = BorderStroke(
                1.dp,
                if (monetization.isMonetized) NeonEmerald.copy(alpha = 0.5f)
                else if (isEligible) ElectricCyan.copy(alpha = 0.5f)
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.MonetizationOn,
                            contentDescription = null,
                            tint = if (monetization.isMonetized) NeonEmerald else if (isEligible) ElectricCyan else ZestOrange,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Artist Monetization", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = when (monetization.status) {
                            MonetizationStatus.APPROVED -> NeonEmerald.copy(alpha = 0.2f)
                            MonetizationStatus.PENDING_REVIEW -> ZestAmber.copy(alpha = 0.2f)
                            MonetizationStatus.ELIGIBLE -> ElectricCyan.copy(alpha = 0.2f)
                            MonetizationStatus.SUSPENDED -> Color(0xFFEF4444).copy(alpha = 0.2f)
                            MonetizationStatus.REJECTED -> Color(0xFFEF4444).copy(alpha = 0.2f)
                            MonetizationStatus.NOT_ELIGIBLE -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                        }
                    ) {
                        Text(
                            text = monetization.status.label.uppercase(),
                            color = when (monetization.status) {
                                MonetizationStatus.APPROVED -> NeonEmerald
                                MonetizationStatus.PENDING_REVIEW -> ZestAmber
                                MonetizationStatus.ELIGIBLE -> ElectricCyan
                                MonetizationStatus.SUSPENDED, MonetizationStatus.REJECTED -> Color(0xFFEF4444)
                                MonetizationStatus.NOT_ELIGIBLE -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Text(
                    text = "Eligibility requires at least 20,000 genuine followers and 800,000 genuine total listeners from real database stream records. Reaching both milestones unlocks your monetization application.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Metric 1: Followers Progress
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Genuine Followers", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "%,d / 20,000".format(monetization.followersCount),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (followersQualified) NeonEmerald else MaterialTheme.colorScheme.onSurface
                            )
                            if (followersQualified) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                    LinearProgressIndicator(
                        progress = { followersProgress },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                        color = if (followersQualified) NeonEmerald else ZestOrange,
                        trackColor = MaterialTheme.colorScheme.background
                    )
                }

                // Metric 2: Listeners Progress
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Genuine Total Listeners", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "%,d / 800,000".format(monetization.totalListeners),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (listenersQualified) NeonEmerald else MaterialTheme.colorScheme.onSurface
                            )
                            if (listenersQualified) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                    LinearProgressIndicator(
                        progress = { listenersProgress },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                        color = if (listenersQualified) NeonEmerald else ElectricCyan,
                        trackColor = MaterialTheme.colorScheme.background
                    )
                }

                // Monetization Application & Status Area
                when (monetization.status) {
                    MonetizationStatus.APPROVED -> {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = NeonEmerald.copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Creator Royalties Activated", fontWeight = FontWeight.Bold, color = NeonEmerald, fontSize = 13.sp)
                                    Text("Available Balance: MK %,.2f".format(monetization.availableBalanceMwk), fontSize = 11.sp)
                                }
                                Button(
                                    onClick = { viewModel.navigateTo(Screen.CreatorEarnings(myArtist?.id ?: user?.id)) },
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text("Withdraw", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                    MonetizationStatus.PENDING_REVIEW -> {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ZestAmber.copy(alpha = 0.15f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.HourglassTop, contentDescription = null, tint = ZestAmber)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("Application Under Review", fontWeight = FontWeight.Bold, color = ZestAmber, fontSize = 13.sp)
                                    Text("Master Administrator Chisomo Chigayo is reviewing your application.", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                    MonetizationStatus.ELIGIBLE -> {
                        Button(
                            onClick = { showMonetizationDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = ZestOrange),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("APPLY FOR MONETIZATION", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 13.sp)
                        }
                    }
                    MonetizationStatus.SUSPENDED -> {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFEF4444).copy(alpha = 0.15f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFEF4444))
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("Monetization Suspended", fontWeight = FontWeight.Bold, color = Color(0xFFEF4444), fontSize = 13.sp)
                                    Text(monetization.suspensionReason ?: "Policy review in progress.", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                    else -> {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.background.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (!followersQualified) "Need %,d more followers to unlock application".format(MIN_MONETIZATION_FOLLOWERS - monetization.followersCount)
                                           else "Need %,d more listeners to unlock application".format(MIN_MONETIZATION_LISTENERS - monetization.totalListeners),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Application History
                if (monetization.applicationHistory.isNotEmpty()) {
                    Text("Application History", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    monetization.applicationHistory.take(3).forEach { hist ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.background.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Applied: ${hist.appliedAt}", fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                    Text(hist.status.label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (hist.status == MonetizationStatus.APPROVED) NeonEmerald else ZestOrange)
                                }
                                if (!hist.adminNotes.isNullOrBlank()) {
                                    Text("Admin Note: ${hist.adminNotes}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Uploaded Songs Catalog & Deletion
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Uploaded Tracks (${mySongs.size})", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    TextButton(onClick = { viewModel.navigateTo(Screen.UploadMusic) }) {
                        Text("+ Add Track", color = ZestOrange, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (mySongs.isEmpty()) {
                    Text("No uploaded songs. Tap 'Upload Song' to publish your singles.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    mySongs.forEach { song ->
                        val isCurrent = currentSong?.id == song.id
                        val statusLabel = when {
                            !song.isCloudStored -> "KEPT IN APP DB"
                            song.isPublished -> "PUBLISHED"
                            else -> "PENDING REVIEW"
                        }
                        val statusColor = when {
                            !song.isCloudStored -> ElectricCyan
                            song.isPublished -> NeonEmerald
                            else -> ZestAmber
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.background.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f).clickable { viewModel.playSong(song) }
                                ) {
                                    CoverArtwork(coverUrl = song.coverUrl, title = song.title, size = 38.dp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(song.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                                            if (isCurrent) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                AnimatedAudioWaveIndicator(isPlaying = isPlaying, color = ElectricCyan, maxHeight = 12.dp)
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text("${song.playsCount} streams", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Surface(shape = RoundedCornerShape(4.dp), color = statusColor.copy(alpha = 0.18f)) {
                                                Text(
                                                    text = statusLabel,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = statusColor,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                IconButton(
                                    onClick = { songToDelete = song },
                                    modifier = Modifier.size(48.dp).testTag("delete_artist_song_${song.id}")
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete Track", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Settings & Logout
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ProfileMenuItem(
                    icon = Icons.Default.Settings,
                    title = "Artist Settings & Payout Preferences",
                    onClick = { viewModel.navigateTo(Screen.Settings) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                ProfileMenuItem(
                    icon = Icons.AutoMirrored.Filled.ExitToApp,
                    title = "Logout",
                    iconColor = MaterialTheme.colorScheme.error,
                    onClick = { viewModel.logout() }
                )
            }
        }
    }
}

// ====================================================================
// 3. MASTER ADMIN ACCOUNT PANEL
// ====================================================================

@Composable
private fun MasterAdminAccountPanel(
    viewModel: ZestViewModel,
    user: User?,
    modifier: Modifier = Modifier
) {
    val verificationRequests by viewModel.verificationRequests.collectAsState()
    val withdrawalRequests by viewModel.allWithdrawalRequests.collectAsState()
    val userReports by viewModel.userReports.collectAsState()
    val payoutConfig by viewModel.payoutConfig.collectAsState()
    val platformWallet by viewModel.platformWallet.collectAsState()

    val pendingVerifications = verificationRequests.count { it.status == com.example.data.model.VerificationStatus.PENDING }
    val pendingPayouts = withdrawalRequests.count { it.status == com.example.data.model.WithdrawalStatus.PENDING }
    val openReports = userReports.count { !it.isResolved }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .padding(bottom = 100.dp)
            .testTag("admin_account_panel"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Admin Profile Hero Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            border = BorderStroke(1.dp, ZestBluePrimary.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(ZestBlueDeep.copy(alpha = 0.7f), Color.Transparent)
                        )
                    )
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { viewModel.navigateBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onSurface)
                    }
                    Text("Platform Owner", fontSize = 12.sp, color = ZestCyan, fontWeight = FontWeight.SemiBold)
                    IconButton(onClick = { viewModel.navigateTo(Screen.Settings) }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = ZestCyan)
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = ZestBluePrimary.copy(alpha = 0.2f),
                    modifier = Modifier.size(76.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = ZestCyan, modifier = Modifier.size(42.dp))
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(user?.fullName ?: "Chisomo Chigayo", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                    Spacer(modifier = Modifier.width(6.dp))
                    VerifiedBadge(isVerified = true, size = 18.dp)
                }
                Text("Master Platform Administrator", fontSize = 12.sp, color = ZestCyan, fontWeight = FontWeight.Bold)
                Text(user?.email ?: "chigayochisomo29@gmail.com", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                Button(
                    onClick = { viewModel.navigateTo(Screen.AdminDashboard) },
                    colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Default.Dashboard, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open Master Admin Console", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }

        // PayChangu Withdrawal Section Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            border = BorderStroke(1.dp, NeonEmerald.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth().testTag("admin_paychangu_withdrawal_card")
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("PayChangu Withdrawal Section", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(com.example.data.paychangu.PayChanguConfig.environmentLabel, fontSize = 11.sp, color = ZestCyan)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = NeonEmerald.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = if (com.example.data.paychangu.PayChanguConfig.isConfigured) "READY" else "SETUP KEY",
                            color = if (com.example.data.paychangu.PayChanguConfig.isConfigured) NeonEmerald else ZestAmber,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = "Available Platform Revenue: MK %,.2f".format(platformWallet.availableBalanceMwk),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    color = NeonEmerald
                )
                Text(
                    text = "Disburse funds directly to Airtel Money (099/098) or TNM Mpamba (088/031) via PayChangu.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Button(
                    onClick = { viewModel.navigateTo(Screen.PlatformRevenue) },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("admin_paychangu_withdraw_button")
                ) {
                    Icon(Icons.Default.Payments, contentDescription = null, tint = Color.Black)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Withdraw Revenue via PayChangu", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Active Admin Notifications & Alerts
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Platform Alerts & Action Items", fontWeight = FontWeight.Bold, fontSize = 15.sp)

                AdminAlertItem(
                    title = "Pending Mobile Money Payouts",
                    count = "$pendingPayouts requests",
                    color = if (pendingPayouts > 0) ZestOrange else NeonEmerald,
                    onClick = { viewModel.navigateTo(Screen.AdminDashboard) }
                )

                AdminAlertItem(
                    title = "Artist Blue Badge Verification Proofs",
                    count = "$pendingVerifications pending",
                    color = if (pendingVerifications > 0) ElectricCyan else NeonEmerald,
                    onClick = { viewModel.navigateTo(Screen.AdminDashboard) }
                )

                AdminAlertItem(
                    title = "Unresolved User & Content Tickets",
                    count = "$openReports open",
                    color = if (openReports > 0) Color(0xFFEF4444) else NeonEmerald,
                    onClick = { viewModel.navigateTo(Screen.AdminDashboard) }
                )
            }
        }

        // Security & Session Info
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Superadmin Security & Active Session", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text("• Supabase Row Level Security: Enforced\n• Role Privilege: Superadministrator (Platform Owner)\n• Mobile Money Gateway: ${payoutConfig.gatewayMode}\n• Active Session: Authenticated Android Client", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp)
            }
        }

        // Settings & Logout
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ProfileMenuItem(
                    icon = Icons.Default.AccountBalanceWallet,
                    title = "PayChangu Platform Withdrawals & Revenue",
                    onClick = { viewModel.navigateTo(Screen.PlatformRevenue) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                ProfileMenuItem(
                    icon = Icons.Default.Settings,
                    title = "Admin Settings (17 Master Control Modules)",
                    onClick = { viewModel.navigateTo(Screen.Settings) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                ProfileMenuItem(
                    icon = Icons.AutoMirrored.Filled.ExitToApp,
                    title = "Logout Superadmin",
                    iconColor = MaterialTheme.colorScheme.error,
                    onClick = { viewModel.logout() }
                )
            }
        }
    }
}

// ====================================================================
// SHARED COMPONENTS & DIALOGS
// ====================================================================

@Composable
private fun AccountStatBox(
    label: String,
    count: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = modifier.clickable(enabled = onClick != null) { onClick?.invoke() }
    ) {
        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(count, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = color)
            Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun AdminAlertItem(
    title: String,
    count: String,
    color: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, fontWeight = FontWeight.Medium, fontSize = 13.sp)
            Surface(shape = RoundedCornerShape(6.dp), color = color.copy(alpha = 0.2f)) {
                Text(count, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
            }
        }
    }
}

@Composable
private fun ProfileMenuItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    iconColor: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(imageVector = icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(14.dp))
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.onSurface)
        }
        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

@Composable
fun CreatePlaylistDialog(
    onDismiss: () -> Unit,
    onCreate: (title: String, description: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create New Playlist", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Playlist Title") },
                    placeholder = { Text("e.g. My Malawian Favourites") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (title.isNotBlank()) onCreate(title, description) },
                colors = ButtonDefaults.buttonColors(containerColor = ZestOrange)
            ) {
                Text("Create Playlist", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ArtistMonetizationApplicationDialog(
    artistName: String,
    followersCount: Int,
    totalListeners: Long,
    onDismiss: () -> Unit,
    onSubmit: (phone: String, provider: String, nationalId: String, notes: String) -> Unit
) {
    var phone by remember { mutableStateOf("") }
    var selectedProvider by remember { mutableStateOf("AIRTEL_MONEY") }
    var nationalId by remember { mutableStateOf("") }
    var statementNotes by remember { mutableStateOf("") }
    var termsAgreed by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.MonetizationOn, contentDescription = null, tint = ZestOrange)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Monetization Application", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(shape = RoundedCornerShape(8.dp), color = NeonEmerald.copy(alpha = 0.15f)) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("Verified Eligibility Confirmed", color = NeonEmerald, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text(
                            "• Genuine Followers: %,d (min 20,000)\n• Genuine Listeners: %,d (min 800,000)".format(followersCount, totalListeners),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Text("Stage / Legal Name: $artistName", fontWeight = FontWeight.Bold, fontSize = 13.sp)

                Text("Mobile Money Payout Provider:", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedProvider == "AIRTEL_MONEY",
                        onClick = { selectedProvider = "AIRTEL_MONEY" },
                        label = { Text("Airtel (099/098)") }
                    )
                    FilterChip(
                        selected = selectedProvider == "TNM_MPAMBA",
                        onClick = { selectedProvider = "TNM_MPAMBA" },
                        label = { Text("Mpamba (088/031)") }
                    )
                }

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Registered Mobile Money Phone") },
                    placeholder = { Text(if (selectedProvider == "AIRTEL_MONEY") "e.g. 0991234567" else "e.g. 0881234567") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = nationalId,
                    onValueChange = { nationalId = it },
                    label = { Text("Malawi National ID or Passport") },
                    placeholder = { Text("e.g. MW-2026-XXXX") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = statementNotes,
                    onValueChange = { statementNotes = it },
                    label = { Text("Artist Statement / Notes (Optional)") },
                    placeholder = { Text("Brief message to administrator...") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth().clickable { termsAgreed = !termsAgreed },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = termsAgreed, onCheckedChange = { termsAgreed = it })
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        "I verify that my streams and followers are genuine, and I agree to Zest Media creator payout terms.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (phone.isNotBlank() && termsAgreed) {
                        onSubmit(phone, selectedProvider, nationalId, statementNotes)
                    }
                },
                enabled = phone.isNotBlank() && termsAgreed,
                colors = ButtonDefaults.buttonColors(containerColor = ZestOrange)
            ) {
                Text("Submit Application", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

