package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.UserRole
import com.example.data.model.VerificationRequest
import com.example.data.model.VerificationStatus
import com.example.ui.components.GlassBox
import com.example.ui.components.ZestBrandLogo
import com.example.ui.theme.*
import com.example.viewmodel.Screen
import com.example.viewmodel.ZestViewModel

@Composable
fun UserProfileScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val currentUser by viewModel.currentUser.collectAsState()
    val likedSongs by viewModel.likedSongs.collectAsState()
    val playlists by viewModel.userPlaylists.collectAsState()
    val downloadedSongs by viewModel.downloadedSongs.collectAsState()
    val verificationRequests by viewModel.verificationRequests.collectAsState()

    val user = currentUser
    val isVerifiedBadge = viewModel.isUserBadgeVerified(user)
    val isOwnerOrAdmin = user?.role == UserRole.ADMIN || viewModel.isPlatformOwner(user)
    val userVerificationRequest = remember(user, verificationRequests) {
        user?.let { u ->
            verificationRequests.firstOrNull { it.userId == u.id || it.email.equals(u.email, ignoreCase = true) }
        }
    }

    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showVerificationDialog by remember { mutableStateOf(false) }
    var showAdminBadgeDialog by remember { mutableStateOf(false) }
    var showVerifiedArtistDialog by remember { mutableStateOf(false) }

    // Verification Subscription Form State
    var selectedPaymentMethod by remember { mutableStateOf("TNM Mpamba (0888817296)") }
    var senderPhoneInput by remember { mutableStateOf("") }
    var senderNameInput by remember { mutableStateOf(user?.fullName ?: "") }
    var transactionRefInput by remember { mutableStateOf("") }
    var proofNoteInput by remember { mutableStateOf("") }

    var editName by remember { mutableStateOf("") }
    var editUsername by remember { mutableStateOf("") }
    var editBio by remember { mutableStateOf("") }
    var editRole by remember { mutableStateOf(UserRole.LISTENER) }

    LaunchedEffect(user) {
        if (user != null) {
            editName = user.fullName
            editUsername = user.username
            editBio = user.bio
            editRole = user.role
        }
    }

    val avatarPickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? ->
        if (uri != null) {
            try {
                val resolver = context.contentResolver
                var fileName = "avatar_${System.currentTimeMillis()}.jpg"
                resolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (cursor.moveToFirst() && nameIdx != -1) {
                        fileName = cursor.getString(nameIdx) ?: fileName
                    }
                }
                val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes != null && bytes.isNotEmpty()) {
                    viewModel.updateProfileAvatar(bytes, fileName)
                }
            } catch (e: Exception) {
                viewModel.showToast("Failed to read image: ${e.message}")
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF0E2248),
                        ZestNavySurface,
                        ZestNavyDark
                    )
                )
            )
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 120.dp)
            .testTag("user_profile_screen")
    ) {
        // Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Profile",
                color = ZestWhite,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )

            IconButton(onClick = { viewModel.navigateTo(Screen.Settings) }) {
                Icon(Icons.Default.Settings, contentDescription = "Settings", tint = ZestWhite)
            }
        }

        if (user == null) {
            // Logged out state
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ZestBrandLogo(
                    size = 84.dp,
                    showCircularBadge = true
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Welcome to Zest Media",
                    color = ZestWhite,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = "Sign in or create an account to like songs, create playlists, and download music for offline listening.",
                    color = ZestTextSecondary,
                    fontSize = 13.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    lineHeight = 20.sp,
                    modifier = Modifier.padding(vertical = 8.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = { viewModel.navigateTo(Screen.Login) },
                    colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Login, null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sign In / Sign Up", fontWeight = FontWeight.Bold)
                }
            }
        } else {
            // Profile Avatar and Identity
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(ZestBluePrimary, ZestCyan)
                            )
                        )
                        .clickable { avatarPickerLauncher.launch("image/*") },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = user.fullName.take(1).uppercase(),
                        color = ZestWhite,
                        fontWeight = FontWeight.Bold,
                        fontSize = 36.sp
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp),
                        contentAlignment = Alignment.BottomEnd
                    ) {
                        Surface(
                            color = ZestNavyDark,
                            shape = CircleShape,
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = "Change profile picture",
                                tint = ZestCyan,
                                modifier = Modifier.padding(5.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = user.fullName,
                    color = ZestWhite,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = "@${user.username.ifBlank { user.email.substringBefore("@") }}",
                    color = ZestCyan,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )

                Text(
                    text = user.email,
                    color = ZestTextSecondary,
                    fontSize = 12.sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                Surface(
                    color = when (user.role) {
                        UserRole.ADMIN -> Color(0xFFDC2626).copy(alpha = 0.2f)
                        UserRole.ARTIST -> ZestCyan.copy(alpha = 0.2f)
                        UserRole.LISTENER -> ZestBluePrimary.copy(alpha = 0.2f)
                    },
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        when (user.role) {
                            UserRole.ADMIN -> Color(0xFFDC2626)
                            UserRole.ARTIST -> ZestCyan
                            UserRole.LISTENER -> ZestBluePrimary
                        }
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "${user.role.name} ACCOUNT",
                        color = when (user.role) {
                            UserRole.ADMIN -> Color(0xFFF87171)
                            UserRole.ARTIST -> ZestCyan
                            UserRole.LISTENER -> ZestBlueLighter
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = user.bio.ifBlank { "Malawian music enthusiast streaming on Zest Media." },
                    color = ZestTextTertiary,
                    fontSize = 12.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedButton(
                    onClick = {
                        editName = user.fullName
                        editBio = user.bio
                        editRole = user.role
                        showEditProfileDialog = true
                    },
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.height(38.dp)
                ) {
                    Icon(Icons.Default.Edit, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Edit Profile", color = ZestWhite, fontSize = 12.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Activity Stats Card
        GlassBox(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                ProfileStat(label = "Liked Songs", value = "${likedSongs.size}")
                ProfileStat(label = "Playlists", value = "${playlists.size}")
                ProfileStat(label = "Downloaded", value = "${downloadedSongs.size}")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Role Features & Shortcuts
        GlassBox(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Account & Navigation",
                    color = ZestBlueLighter,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(8.dp))

                ProfileMenuItem(
                    icon = Icons.Default.CloudDone,
                    title = "Offline Downloads",
                    subtitle = "${downloadedSongs.size} tracks stored locally",
                    onClick = { viewModel.navigateTo(Screen.Downloads) }
                )

                ProfileMenuItem(
                    icon = Icons.Default.CloudUpload,
                    title = "Artist Upload Studio",
                    subtitle = if (currentUser?.role == UserRole.ARTIST) "Upload your Malawian singles" else "Switch to Artist to publish music",
                    onClick = { viewModel.navigateTo(Screen.UploadMusic) }
                )

                ProfileMenuItem(
                    icon = Icons.Default.Insights,
                    title = "Streaming Insights & Soundscape",
                    subtitle = if (currentUser?.role == UserRole.ARTIST) "Track analytics, reach & monthly royalties" else "Your Malawi playback stats & favorite genres",
                    onClick = { viewModel.navigateTo(Screen.Insights) }
                )

                // Platform Owner Console: Exclusively visible to the verified platform owner
                if (viewModel.isPlatformOwner(user)) {
                    ProfileMenuItem(
                        icon = Icons.Default.AdminPanelSettings,
                        title = "Master Admin Control Panel",
                        subtitle = "Supabase live connection, news publisher, users & approvals",
                        onClick = { viewModel.navigateTo(Screen.AdminDashboard) }
                    )
                }

                ProfileMenuItem(
                    icon = Icons.Default.Settings,
                    title = if (viewModel.isPlatformOwner(user)) "Settings & Supabase Config" else "Settings & Preferences",
                    subtitle = if (viewModel.isPlatformOwner(user)) "Audio, theme, database connection" else "Theme, audio quality, offline cache",
                    onClick = { viewModel.navigateTo(Screen.Settings) }
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Logout Button
        Button(
            onClick = { viewModel.logout() },
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFDC2626).copy(alpha = 0.15f),
                contentColor = Color(0xFFF87171)
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .height(48.dp)
        ) {
            Icon(Icons.Default.Logout, null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Log Out", fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Official Brand Footer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ZestBrandLogo(size = 32.dp, showCircularBadge = true)
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text("Zest Media Malawi", color = ZestWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("Made in Malawi. Heard Everywhere.", color = ZestCyan, fontSize = 11.sp)
            }
        }
    }

    // Edit Profile Dialog
    if (showEditProfileDialog) {
        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            title = { Text("Edit Profile", color = ZestWhite) },
            text = {
                Column {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = ZestTextPrimary,
                            unfocusedTextColor = ZestTextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = editUsername,
                        onValueChange = { editUsername = it.filter { c -> c.isLetterOrDigit() || c == '_' } },
                        label = { Text("Username Handle") },
                        leadingIcon = { Text("@", color = ZestCyan, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 12.dp)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = ZestTextPrimary,
                            unfocusedTextColor = ZestTextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = editBio,
                        onValueChange = { editBio = it },
                        label = { Text("Bio") },
                        minLines = 2,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = ZestTextPrimary,
                            unfocusedTextColor = ZestTextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text("Account Type:", color = ZestTextSecondary, fontSize = 12.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = editRole == UserRole.LISTENER,
                            onClick = { editRole = UserRole.LISTENER },
                            label = { Text("Music Listener", fontSize = 11.sp) }
                        )
                        FilterChip(
                            selected = editRole == UserRole.ARTIST,
                            onClick = { editRole = UserRole.ARTIST },
                            label = { Text("Creator / Artist", fontSize = 11.sp) }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateProfile(editName, editUsername, editBio, editRole)
                        showEditProfileDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary)
                ) {
                    Text("Save Changes")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) {
                    Text("Cancel", color = ZestWhite)
                }
            },
            containerColor = ZestNavySurfaceCard
        )
    }
}

@Composable
fun ProfileStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, color = ZestWhite, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Text(text = label, color = ZestTextSecondary, fontSize = 12.sp)
    }
}

@Composable
fun ProfileMenuItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = ZestNavySurfaceElevated,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.size(36.dp)
        ) {
            Icon(icon, null, tint = ZestCyan, modifier = Modifier.padding(8.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = ZestWhite, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(subtitle, color = ZestTextSecondary, fontSize = 11.sp)
        }
        Icon(Icons.Default.ChevronRight, null, tint = ZestTextTertiary)
    }
}
