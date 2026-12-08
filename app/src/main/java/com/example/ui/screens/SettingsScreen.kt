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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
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
import com.example.data.model.PayoutMethod
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.paychangu.PayChanguConfig
import com.example.data.supabase.SupabaseConfig
import com.example.ui.components.EditProfileDialog
import com.example.ui.components.ReportToAdminDialog
import com.example.ui.components.VerificationSubscriptionDialog
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.ZestGold
import com.example.ui.theme.ZestOrange
import com.example.viewmodel.Screen
import com.example.viewmodel.ZestViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    val user by viewModel.currentUser.collectAsState()
    val isOnline by viewModel.isOnline.collectAsState()
    val isSettingsSyncing by viewModel.isSettingsSyncing.collectAsState()
    val lastSettingsSyncTime by viewModel.lastSettingsSyncTime.collectAsState()
    val isOwner = viewModel.isPlatformOwner(user)
    val isArtist = user != null && (user?.isArtist == true || user?.role == UserRole.ARTIST) && !isOwner

    LaunchedEffect(user?.id) {
        viewModel.refreshLiveSettingsFromCloud(showConfirmation = false)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when {
                            isOwner -> "Master Admin Control & Settings"
                            isArtist -> "Artist Settings"
                            else -> "Listener Settings"
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { viewModel.navigateBack() }) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.refreshLiveSettingsFromCloud(showConfirmation = true) },
                        enabled = !isSettingsSyncing,
                        modifier = Modifier.testTag("settings_sync_now_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Sync,
                            contentDescription = "Sync Settings Live",
                            tint = if (SupabaseConfig.isConfigured && isOnline) NeonEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LiveSettingsSyncBanner(
                isLiveConfigured = SupabaseConfig.isConfigured,
                isOnline = isOnline,
                isSyncing = isSettingsSyncing,
                lastSyncedAt = lastSettingsSyncTime,
                onSyncClick = { viewModel.refreshLiveSettingsFromCloud(showConfirmation = true) }
            )
            when {
                isOwner -> MasterAdminSettingsPanel(viewModel = viewModel, user = user, modifier = Modifier.weight(1f))
                isArtist -> ArtistSettingsPanel(viewModel = viewModel, user = user, modifier = Modifier.weight(1f))
                else -> ListenerSettingsPanel(viewModel = viewModel, user = user, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun LiveSettingsSyncBanner(
    isLiveConfigured: Boolean,
    isOnline: Boolean,
    isSyncing: Boolean,
    lastSyncedAt: Long?,
    onSyncClick: () -> Unit
) {
    val isLive = isLiveConfigured && isOnline
    val statusColor = when {
        isSyncing -> ElectricCyan
        isLive -> NeonEmerald
        else -> ZestGold
    }
    val timeLabel = remember(lastSyncedAt) {
        if (lastSyncedAt == null) "Ready"
        else SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(lastSyncedAt))
    }

    Surface(
        color = statusColor.copy(alpha = 0.12f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .testTag("live_settings_sync_banner"),
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        isSyncing -> "Syncing live settings with Supabase..."
                        isLive -> "Live Cloud Sync Active • Updated $timeLabel"
                        !isLiveConfigured -> "Local Persistence Active • Configure Supabase Live to sync"
                        else -> "Offline Cache Active • Auto-syncs when reconnected"
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = statusColor
                )
            }
            TextButton(
                onClick = onSyncClick,
                enabled = !isSyncing,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(if (isSyncing) "Syncing" else "Sync Now", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = statusColor)
            }
        }
    }
}

// ====================================================================
// 1. LISTENER SETTINGS PANEL
// ====================================================================

@Composable
private fun ListenerSettingsPanel(
    viewModel: ZestViewModel,
    user: User?,
    modifier: Modifier = Modifier
) {
    val isDarkTheme by viewModel.isDarkTheme.collectAsState()
    val listenerSettings by viewModel.listenerSettings.collectAsState()
    val selectedLanguage by viewModel.selectedLanguage.collectAsState()
    val isDataSaver by viewModel.isDataSaverEnabled.collectAsState()

    var showPasswordDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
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

    if (showPasswordDialog) {
        ChangePasswordDialog(
            onDismiss = { showPasswordDialog = false },
            onSubmit = { oldP, newP ->
                viewModel.changeUserPassword(oldP, newP) { success, _ ->
                    if (success) showPasswordDialog = false
                }
            }
        )
    }

    if (showReportDialog) {
        ReportToAdminDialog(
            onDismiss = { showReportDialog = false },
            onSubmit = { cat, reason, details ->
                viewModel.submitAdminReport(reason = reason, details = details, reportType = cat)
                showReportDialog = false
            }
        )
    }

    if (showDeleteAccountDialog) {
        DeleteAccountConfirmationDialog(
            onDismiss = { showDeleteAccountDialog = false },
            onConfirm = {
                viewModel.deleteUserAccount { showDeleteAccountDialog = false }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .padding(bottom = 60.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Security: Change Password
        SettingsCard(title = "Account Security") {
            SettingsActionRow(
                icon = Icons.Default.LockReset,
                title = "Change Password",
                subtitle = "Update your Supabase authentication password",
                onClick = { showPasswordDialog = true }
            )
        }

        // VIP Ad-Free Subscription Card
        SettingsCard(title = "VIP Ad-Free Membership") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (listenerSettings.isVipSubscriptionActive) "Zest VIP Pass Active" else "Standard Free Tier",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = if (listenerSettings.isVipSubscriptionActive) NeonEmerald else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (listenerSettings.isVipSubscriptionActive) "Ad-free listening unlocked via PayChangu." else "Upgrade for MK 2,500 / month via PayChangu.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = {
                        if (listenerSettings.isVipSubscriptionActive) viewModel.toggleVipSubscription()
                        else showVipPaymentDialog = true
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (listenerSettings.isVipSubscriptionActive) MaterialTheme.colorScheme.error else ElectricCyan
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (listenerSettings.isVipSubscriptionActive) "Cancel VIP" else "Upgrade (MK 2,500)",
                        color = if (listenerSettings.isVipSubscriptionActive) Color.White else Color.Black,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }
            }
        }

        // Playback & Audio Quality
        SettingsCard(title = "Playback Settings & Audio Quality") {
            Text("Streaming Audio Quality", fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("128 kbps", "320 kbps", "Lossless").forEach { q ->
                    FilterChip(
                        selected = listenerSettings.audioQuality.contains(q),
                        onClick = { viewModel.updateListenerSettings(audioQuality = q) },
                        label = { Text(q, fontSize = 11.sp) }
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))

            SettingsToggleRow(
                title = "Autoplay Similar Music",
                subtitle = "Keep listening to related Malawian artists when a track ends",
                checked = listenerSettings.isAutoplayEnabled,
                onCheckedChange = { viewModel.updateListenerSettings(isAutoplayEnabled = it) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))

            SettingsToggleRow(
                title = "Audio Crossfade (3s)",
                subtitle = "Smooth gapless transition between consecutive songs",
                checked = listenerSettings.crossfadeSeconds > 0,
                onCheckedChange = { viewModel.updateListenerSettings(crossfadeSeconds = if (it) 3 else 0) }
            )
        }

        // Download Settings
        SettingsCard(title = "Download & Offline Vault Settings") {
            SettingsToggleRow(
                title = "Download Over Wi-Fi Only",
                subtitle = "Conserve cellular mobile data bundles (Airtel & TNM)",
                checked = listenerSettings.isDownloadWifiOnly,
                onCheckedChange = { viewModel.updateListenerSettings(isDownloadWifiOnly = it) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
            OutlinedButton(
                onClick = { viewModel.clearAudioCache() },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("clear_audio_cache_btn"),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Clear Audio Cache")
            }
        }

        // Notifications & Privacy
        SettingsCard(title = "Notifications & Privacy") {
            SettingsToggleRow(
                title = "New Releases from Followed Artists",
                subtitle = "Notify when favorite Malawian musicians release music",
                checked = listenerSettings.notifyNewReleases,
                onCheckedChange = { viewModel.updateListenerSettings(notifyNewReleases = it) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))

            SettingsToggleRow(
                title = "Weekly Malawian Top 20 Charts",
                subtitle = "Receive chart updates every Friday",
                checked = listenerSettings.notifyWeeklyCharts,
                onCheckedChange = { viewModel.updateListenerSettings(notifyWeeklyCharts = it) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))

            SettingsToggleRow(
                title = "Private Listening Session",
                subtitle = "Hide current playback from public listening activity",
                checked = listenerSettings.isPrivateSession,
                onCheckedChange = { viewModel.updateListenerSettings(isPrivateSession = it) }
            )
        }

        // Language & Data Usage
        SettingsCard(title = "Language & Data Usage") {
            Text("App Language", fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("English", "Chichewa", "Tumbuka").forEach { lang ->
                    FilterChip(
                        selected = selectedLanguage == lang,
                        onClick = { viewModel.setAppLanguage(lang) },
                        label = { Text(lang, fontSize = 11.sp) }
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))

            SettingsToggleRow(
                title = "Data Saver Mode",
                subtitle = "Stream in highly compressed bandwidth for slower networks",
                checked = isDataSaver,
                onCheckedChange = { viewModel.toggleDataSaver() }
            )
        }

        // Theme Mode Toggle
        SettingsCard(title = "Display Theme") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (isDarkTheme) Icons.Default.DarkMode else Icons.Default.LightMode, contentDescription = null, tint = if (isDarkTheme) ElectricCyan else ZestGold)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text("Dark / Light Theme", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                        Text(if (isDarkTheme) "Dark theme enabled" else "Light theme enabled", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Switch(checked = isDarkTheme, onCheckedChange = { viewModel.toggleTheme() })
            }
        }

        // Help & Support
        SettingsCard(title = "Help & Support") {
            SettingsActionRow(
                icon = Icons.Default.SupportAgent,
                title = "Contact Administrator / Report Problem",
                subtitle = "Submit issue or copyright feedback to platform owner",
                onClick = { showReportDialog = true }
            )
        }

        // Danger Zone: Delete Account
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Danger Zone", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
                Text("Permanently delete your listener account, saved playlists and offline download history.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(
                    onClick = { showDeleteAccountDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Delete Listener Account", fontWeight = FontWeight.Bold)
                }
            }
        }
        Text(
            text = "Zest Media Malawi • Version 2.6 (Build 8)",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }
}

// ====================================================================
// 2. ARTIST SETTINGS PANEL
// ====================================================================

@Composable
private fun ArtistSettingsPanel(
    viewModel: ZestViewModel,
    user: User?,
    modifier: Modifier = Modifier
) {
    val artistPaymentSettings by viewModel.artistPaymentSettings.collectAsState()
    val artistPrivacy by viewModel.artistPrivacySettings.collectAsState()
    val isDarkTheme by viewModel.isDarkTheme.collectAsState()
    val selectedLanguage by viewModel.selectedLanguage.collectAsState()
    val isDataSaver by viewModel.isDataSaverEnabled.collectAsState()

    var showPasswordDialog by remember { mutableStateOf(false) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showManagePaymentDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }

    if (showPasswordDialog) {
        ChangePasswordDialog(
            onDismiss = { showPasswordDialog = false },
            onSubmit = { oldP, newP ->
                viewModel.changeUserPassword(oldP, newP) { success, _ ->
                    if (success) showPasswordDialog = false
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

    if (showManagePaymentDialog) {
        ManageArtistPaymentDialog(
            currentAirtel = artistPaymentSettings.airtelMoneyPhone,
            currentMpamba = artistPaymentSettings.tnmMpambaPhone,
            onDismiss = { showManagePaymentDialog = false },
            onSave = { airtel, mpamba ->
                viewModel.updateArtistPaymentMethods(airtel, mpamba)
                val artistName = user?.fullName ?: "Artist"
                viewModel.registerVerifiedMobileMoneyNumber(PayoutMethod.AIRTEL_MONEY, airtel, artistName)
                viewModel.registerVerifiedMobileMoneyNumber(PayoutMethod.TNM_MPAMBA, mpamba, artistName)
                showManagePaymentDialog = false
            }
        )
    }

    if (showReportDialog) {
        ReportToAdminDialog(
            onDismiss = { showReportDialog = false },
            onSubmit = { cat, reason, details ->
                viewModel.submitAdminReport(reason = reason, details = details, reportType = cat)
                showReportDialog = false
            }
        )
    }

    if (showDeleteAccountDialog) {
        DeleteAccountConfirmationDialog(
            onDismiss = { showDeleteAccountDialog = false },
            onConfirm = {
                viewModel.deleteUserAccount { showDeleteAccountDialog = false }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .padding(bottom = 60.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Edit Artist Profile & Password
        SettingsCard(title = "Artist Profile & Authentication") {
            SettingsActionRow(
                icon = Icons.Default.Person,
                title = "Edit Artist Profile",
                subtitle = "Update artist stage name, biography and links",
                onClick = { showEditProfileDialog = true }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
            SettingsActionRow(
                icon = Icons.Default.LockReset,
                title = "Change Password",
                subtitle = "Update your credentials",
                onClick = { showPasswordDialog = true }
            )
        }

        // Manage Mobile Money & Withdrawal Settings
        SettingsCard(title = "Mobile Money & Royalty Payouts") {
            Text("Registered Malawian Mobile Wallets", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.background.copy(alpha = 0.5f), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Airtel Money (099/098):", color = Color(0xFFEF4444), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(artistPaymentSettings.airtelMoneyPhone, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("TNM Mpamba (088/031):", color = ElectricCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(artistPaymentSettings.tnmMpambaPhone, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            Button(
                onClick = { showManagePaymentDialog = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Update Mobile Money Numbers")
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))

            SettingsActionRow(
                icon = Icons.Default.AccountBalanceWallet,
                title = "PayChangu Withdrawal Section & Balances",
                subtitle = "Withdraw earnings via PayChangu (Airtel Money & TNM Mpamba)",
                onClick = { viewModel.navigateTo(Screen.CreatorEarnings(user?.id)) }
            )
        }

        // Manage Songs
        SettingsCard(title = "Catalog & Music Management") {
            SettingsActionRow(
                icon = Icons.Default.CloudUpload,
                title = "Upload New Single or Track",
                subtitle = "Publish new music with artwork and audio file",
                onClick = { viewModel.navigateTo(Screen.UploadMusic) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
            SettingsActionRow(
                icon = Icons.Default.LibraryMusic,
                title = "Manage Published Tracks",
                subtitle = "Audit streams and delete uploaded tracks",
                onClick = { viewModel.navigateTo(Screen.Profile) }
            )
        }

        // Account Privacy & Notifications
        SettingsCard(title = "Artist Privacy & Notifications") {
            SettingsToggleRow(
                title = "Public Artist Profile",
                subtitle = "Display your catalog in search and Malawian trending charts",
                checked = artistPrivacy.isProfilePublic,
                onCheckedChange = {
                    viewModel.updateArtistPrivacySettings(isProfilePublic = it)
                }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
            SettingsToggleRow(
                title = "Stream Milestone Alerts",
                subtitle = "Notify when your songs cross 10K, 50K or 100K streams",
                checked = artistPrivacy.notifyStreamMilestones,
                onCheckedChange = {
                    viewModel.updateArtistPrivacySettings(notifyStreamMilestones = it)
                }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
            SettingsToggleRow(
                title = "Royalty Payout Notifications",
                subtitle = "Receive instant alert when Airtel/TNM payout dispatches",
                checked = artistPrivacy.notifyRoyaltyPayouts,
                onCheckedChange = {
                    viewModel.updateArtistPrivacySettings(notifyRoyaltyPayouts = it)
                }
            )
        }

        // Display Theme, Language & Data Saver (Live Cloud Synced)
        SettingsCard(title = "Display Theme, Language & Data") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (isDarkTheme) Icons.Default.DarkMode else Icons.Default.LightMode, contentDescription = null, tint = if (isDarkTheme) ElectricCyan else ZestGold)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text("Dark / Light Theme", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                        Text(if (isDarkTheme) "Dark theme active" else "Light theme active", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Switch(checked = isDarkTheme, onCheckedChange = { viewModel.toggleTheme() })
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
            Text("App Language", fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("English", "Chichewa", "Tumbuka").forEach { lang ->
                    FilterChip(
                        selected = selectedLanguage == lang,
                        onClick = { viewModel.setAppLanguage(lang) },
                        label = { Text(lang, fontSize = 11.sp) }
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
            SettingsToggleRow(
                title = "Data Saver Mode",
                subtitle = "Stream in lower bandwidth for mobile bundles",
                checked = isDataSaver,
                onCheckedChange = { viewModel.toggleDataSaver() }
            )
        }

        // Connected Devices
        SettingsCard(title = "Connected Devices & Session") {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = NeonEmerald)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Current Android Device", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("Active session • Malawi Mobile IP", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Surface(shape = RoundedCornerShape(4.dp), color = NeonEmerald.copy(alpha = 0.2f)) {
                    Text("ACTIVE", color = NeonEmerald, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                }
            }
        }

        // Help & Support
        SettingsCard(title = "Help & Support") {
            SettingsActionRow(
                icon = Icons.Default.SupportAgent,
                title = "Contact Administrator / Royalty Support",
                subtitle = "Direct communication with platform owner",
                onClick = { showReportDialog = true }
            )
        }

        // Danger Zone: Delete Artist Account
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Danger Zone", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
                Text("Deleting your artist account removes your catalog and forfeits unpaid royalties.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(
                    onClick = { showDeleteAccountDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Delete Artist Account", fontWeight = FontWeight.Bold)
                }
            }
        }
        Text(
            text = "Zest Media Malawi • Version 2.6 (Build 8)",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }
}

// ====================================================================
// 3. MASTER ADMIN SETTINGS PANEL (ALL 17 MODULES)
// ====================================================================

@Composable
private fun MasterAdminSettingsPanel(
    viewModel: ZestViewModel,
    user: User?,
    modifier: Modifier = Modifier
) {
    val adConfig by viewModel.adConfig.collectAsState()
    val payoutConfig by viewModel.payoutConfig.collectAsState()
    val platformWallet by viewModel.platformWallet.collectAsState()
    val adminUsers by viewModel.adminUsers.collectAsState()
    val artists by viewModel.artists.collectAsState()
    val approvedSongs by viewModel.approvedSongs.collectAsState()
    val isDarkTheme by viewModel.isDarkTheme.collectAsState()

    var showPasswordDialog by remember { mutableStateOf(false) }
    var showAdMobDialog by remember { mutableStateOf(false) }
    var showRoyaltyDialog by remember { mutableStateOf(false) }

    if (showPasswordDialog) {
        ChangePasswordDialog(
            onDismiss = { showPasswordDialog = false },
            onSubmit = { oldP, newP ->
                viewModel.changeUserPassword(oldP, newP) { success, _ ->
                    if (success) showPasswordDialog = false
                }
            }
        )
    }

    if (showAdMobDialog) {
        EditAdMobConfigDialog(
            currentAppId = adConfig.appId,
            currentBannerId = adConfig.bannerAdUnitId,
            onDismiss = { showAdMobDialog = false },
            onSave = { appId, bannerId ->
                viewModel.updateAdMobCredentials(appId, bannerId)
                showAdMobDialog = false
            }
        )
    }

    if (showRoyaltyDialog) {
        EditRoyaltyConfigDialog(
            currentRate = payoutConfig.royaltyRatePerStream,
            currentMinWithdrawal = payoutConfig.minWithdrawalMwk,
            onDismiss = { showRoyaltyDialog = false },
            onSave = { rate, minW ->
                viewModel.adminUpdateRoyaltySettings(rate, minW)
                showRoyaltyDialog = false
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .padding(bottom = 80.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Admin Banner
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = ZestOrange.copy(alpha = 0.15f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = ZestOrange, modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text("Superadmin Management Console", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("17 Live Cloud-Synced Control Modules Active", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Quick Jump to Master Console
        Button(
            onClick = { viewModel.navigateTo(Screen.AdminDashboard) },
            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Icon(Icons.Default.Dashboard, contentDescription = null, tint = Color.Black)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Open Interactive Admin Dashboard", color = Color.Black, fontWeight = FontWeight.Bold)
        }

        // PayChangu Withdrawal Section Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            border = BorderStroke(1.dp, NeonEmerald.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth().testTag("settings_paychangu_withdrawal_card")
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("PayChangu Withdrawal Section", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(PayChanguConfig.environmentLabel, fontSize = 11.sp, color = ElectricCyan)
                    }
                    Surface(shape = RoundedCornerShape(6.dp), color = NeonEmerald.copy(alpha = 0.18f)) {
                        Text(
                            text = if (PayChanguConfig.isConfigured) "ACTIVE" else "ADD PUBLIC KEY",
                            color = if (PayChanguConfig.isConfigured) NeonEmerald else ZestGold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                Text(
                    text = "Withdrawable Platform Balance: MK %,.2f".format(platformWallet.availableBalanceMwk),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp,
                    color = NeonEmerald
                )
                Button(
                    onClick = { viewModel.navigateTo(Screen.PlatformRevenue) },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_paychangu_withdraw_btn")
                ) {
                    Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = Color.Black)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Withdraw Revenue via PayChangu", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Display Theme Toggle (Live Synced)
        SettingsCard(title = "Display Theme") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (isDarkTheme) Icons.Default.DarkMode else Icons.Default.LightMode, contentDescription = null, tint = if (isDarkTheme) ElectricCyan else ZestGold)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text("Dark / Light Theme", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                        Text(if (isDarkTheme) "Dark theme active" else "Light theme active", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Switch(checked = isDarkTheme, onCheckedChange = { viewModel.toggleTheme() })
            }
        }

        // ================================================================
        // 1. PLATFORM MANAGEMENT
        // ================================================================
        SettingsCard(title = "1. Platform Management") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Zest Media Malawi Engine", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("Version 2.6 (Build 8) • Supabase Cloud Backend", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(shape = RoundedCornerShape(6.dp), color = NeonEmerald.copy(alpha = 0.2f)) {
                    Text("HEALTHY", color = NeonEmerald, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                }
            }
        }

        // ================================================================
        // 2. USER MANAGEMENT
        // ================================================================
        SettingsCard(title = "2. User Management") {
            val totalAccounts = maxOf(adminUsers.size, artists.size)
            Text("%,d Registered User Accounts".format(totalAccounts), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text("• All users validated via Supabase Auth\n• Zero unauthorized guest accounts policy enforced", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // ================================================================
        // 3. ARTIST MONETIZATION GOVERNANCE
        // ================================================================
        SettingsCard(title = "3. Artist Monetization Governance") {
            Text("Strict Qualification Engine", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(
                "• Minimum 20,000 genuine followers required to apply\n" +
                "• Minimum 800,000 genuine total listeners required to apply\n" +
                "• Applications undergo mandatory administrator review\n" +
                "• Verification backed by persistent Supabase RLS policies",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = { viewModel.navigateTo(Screen.AdminDashboard) },
                colors = ButtonDefaults.buttonColors(containerColor = ZestOrange),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.MonetizationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Open Monetization Management", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        // ================================================================
        // 4. ARTIST MANAGEMENT
        // ================================================================
        SettingsCard(title = "4. Artist Management") {
            val verifiedArtistNames = artists.filter { it.verified }.joinToString(", ") { it.artistName }.ifBlank { "None verified yet" }
            Text("Verified Malawian Artists (${artists.count { it.verified }})", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text("• $verifiedArtistNames\n• Artist Verification Fee: MK 3,000 via PayChangu / Mobile Money", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // ================================================================
        // 5. LISTENER MANAGEMENT
        // ================================================================
        SettingsCard(title = "5. Listener Management") {
            val listenerCount = adminUsers.count { it.role != UserRole.ADMIN }
            val totalStreams = approvedSongs.sumOf { it.playsCount }
            Text("%,d Active Profiles • %,d Streams Logged".format(listenerCount, totalStreams), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text("Free Tier & PayChangu VIP Subscribers synced with Supabase", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // ================================================================
        // 6. MONETIZATION SETTINGS
        // ================================================================
        SettingsCard(title = "6. Monetization Settings") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Ad Stream Monetization", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(if (adConfig.isAdsEnabled) "Active • Monetizing streams" else "Ads disabled", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = adConfig.isAdsEnabled, onCheckedChange = { viewModel.toggleAds() })
            }
        }

        // ================================================================
        // 7. ADMOB CONFIGURATION
        // ================================================================
        SettingsCard(title = "7. AdMob Configuration") {
            Text("App ID: ${adConfig.appId}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Banner Unit ID: ${adConfig.bannerAdUnitId}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Strict Safe Ad Filter: Enforced (G-Rated, zero adult content)", fontSize = 11.sp, color = NeonEmerald)
            OutlinedButton(
                onClick = { showAdMobDialog = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Edit Live AdMob Credentials", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        // ================================================================
        // 8. SUBSCRIPTION MANAGEMENT
        // ================================================================
        SettingsCard(title = "8. Subscription Management") {
            Text("VIP Ad-Free Pass: MK 2,500 / month", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text("Monthly recurring subscription via PayChangu (TNM Mpamba & Airtel Money)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // ================================================================
        // 9. ARTIST ROYALTY MANAGEMENT
        // ================================================================
        SettingsCard(title = "9. Artist Royalty Management") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Configured Royalty Rate & Min Withdrawal:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("MK %.2f / stream • Min MK %,.0f".format(payoutConfig.royaltyRatePerStream, payoutConfig.minWithdrawalMwk), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = NeonEmerald)
                }
                OutlinedButton(onClick = { showRoyaltyDialog = true }) {
                    Text("Configure", fontSize = 11.sp)
                }
            }
        }

        // ================================================================
        // 10. AIRTEL MONEY INTEGRATION (LIVE TOGGLE)
        // ================================================================
        SettingsCard(title = "10. Airtel Money Integration") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Airtel Money Malawi B2C", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(
                        text = if (payoutConfig.airtelDisbursementsEnabled) "Disbursements Enabled (099 / 098)" else "Disbursements Paused",
                        fontSize = 11.sp,
                        color = if (payoutConfig.airtelDisbursementsEnabled) NeonEmerald else MaterialTheme.colorScheme.error
                    )
                }
                Switch(
                    checked = payoutConfig.airtelDisbursementsEnabled,
                    onCheckedChange = { enabled ->
                        viewModel.adminToggleDisbursementRail(airtelEnabled = enabled)
                    }
                )
            }
        }

        // ================================================================
        // 11. TNM MPAMBA INTEGRATION (LIVE TOGGLE)
        // ================================================================
        SettingsCard(title = "11. TNM Mpamba Integration") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("TNM Mpamba Open API", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(
                        text = if (payoutConfig.tnmMpambaDisbursementsEnabled) "Disbursements Enabled (088 / 031)" else "Disbursements Paused",
                        fontSize = 11.sp,
                        color = if (payoutConfig.tnmMpambaDisbursementsEnabled) ElectricCyan else MaterialTheme.colorScheme.error
                    )
                }
                Switch(
                    checked = payoutConfig.tnmMpambaDisbursementsEnabled,
                    onCheckedChange = { enabled ->
                        viewModel.adminToggleDisbursementRail(tnmEnabled = enabled)
                    }
                )
            }
        }

        // ================================================================
        // 12. PAYMENT MANAGEMENT (PAYCHANGU)
        // ================================================================
        SettingsCard(title = "12. PayChangu Payment Management") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Live Production Disbursements", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("Mode: ${payoutConfig.gatewayMode} • ${PayChanguConfig.environmentLabel}", fontSize = 11.sp, color = ZestGold)
                }
                Switch(
                    checked = payoutConfig.gatewayMode == "PRODUCTION",
                    onCheckedChange = { isProd ->
                        viewModel.adminSetPayoutGatewayMode(if (isProd) "PRODUCTION" else "SANDBOX")
                    }
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { viewModel.navigateTo(Screen.PlatformRevenue) },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("PayChangu Withdraw", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { viewModel.navigateTo(Screen.AdminDashboard) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Review Payouts", fontSize = 11.sp)
                }
            }
        }

        // ================================================================
        // 13. MUSIC MANAGEMENT
        // ================================================================
        SettingsCard(title = "13. Music Management") {
            Text("Music Catalog & Audio Masters", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text("Automated copyright scanning & high bitrate streaming delivery.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // ================================================================
        // 14. PLAYLIST MANAGEMENT
        // ================================================================
        SettingsCard(title = "14. Playlist Management") {
            Text("Editorial Curation", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text("Managing featured editorial playlists: Malawi Top 20, Afro-Zest, Blantyre Nightlife.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // ================================================================
        // 15. MESSAGE MANAGEMENT
        // ================================================================
        SettingsCard(title = "15. Message Management") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Automated Milestone Messages", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("Milestone generator based on verified streams", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(onClick = { viewModel.generateAutomatedMessagesForAllArtists() }) {
                    Text("Generate", fontSize = 11.sp)
                }
            }
        }

        // ================================================================
        // 16. PLATFORM ANALYTICS
        // ================================================================
        SettingsCard(title = "16. Platform Analytics") {
            Text("Aggregated Stream Telemetry", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text("Lilongwe (42%) • Blantyre (34%) • Mzuzu (14%) • Zomba (10%)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = { viewModel.navigateTo(Screen.Insights) }, modifier = Modifier.fillMaxWidth()) {
                Text("View Full Analytics Engine")
            }
        }

        // ================================================================
        // 17. SECURITY AND ACCESS CONTROL
        // ================================================================
        SettingsCard(title = "17. Security and Access Control") {
            Text("Zero-Trust Supabase RLS", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text("• Artists cannot modify wallet balances or approve own withdrawals\n• Listeners strictly barred from telemetry\n• Master Admin (${SupabaseConfig.MASTER_ADMIN_EMAIL}) protected by server-side RLS", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 16.sp)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
            SettingsActionRow(
                icon = Icons.Default.LockReset,
                title = "Change Master Admin Password",
                subtitle = "Update superadmin credentials",
                onClick = { showPasswordDialog = true }
            )
        }
    }
}

// ====================================================================
// SHARED SETTINGS CARD & HELPERS
// ====================================================================

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontWeight = FontWeight.Medium, fontSize = 13.sp)
            Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 15.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(title, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun DeleteAccountConfirmationDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.DeleteForever, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(36.dp)) },
        title = { Text("Delete Account Permanently?", fontWeight = FontWeight.Bold) },
        text = {
            Text(
                "This action cannot be undone. All personal preferences, uploaded files, and session credentials will be removed.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
            ) {
                Text("Delete Account", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ChangePasswordDialog(
    onDismiss: () -> Unit,
    onSubmit: (oldPass: String, newPass: String) -> Unit
) {
    var oldPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Change Password", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = oldPassword,
                    onValueChange = { oldPassword = it },
                    label = { Text("Current Password") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = { Text("New Password (Min 6 characters)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (oldPassword.isNotBlank() && newPassword.length >= 6) {
                        onSubmit(oldPassword, newPassword)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ZestOrange)
            ) {
                Text("Update Password", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ManageArtistPaymentDialog(
    currentAirtel: String,
    currentMpamba: String,
    onDismiss: () -> Unit,
    onSave: (airtelPhone: String, mpambaPhone: String) -> Unit
) {
    var airtel by remember { mutableStateOf(currentAirtel) }
    var mpamba by remember { mutableStateOf(currentMpamba) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update Malawian Mobile Money", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Ensure these phone numbers are registered with Airtel Money or TNM Mpamba under your legal name for royalty disbursements.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = airtel,
                    onValueChange = { airtel = it },
                    label = { Text("Airtel Money Phone Number") },
                    placeholder = { Text("e.g. 0991234567") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = mpamba,
                    onValueChange = { mpamba = it },
                    label = { Text("TNM Mpamba Phone Number") },
                    placeholder = { Text("e.g. 0881234567") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(airtel, mpamba) },
                colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald)
            ) {
                Text("Save Numbers", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun EditAdMobConfigDialog(
    currentAppId: String,
    currentBannerId: String,
    onDismiss: () -> Unit,
    onSave: (appId: String, bannerId: String) -> Unit
) {
    var appId by remember { mutableStateOf(currentAppId) }
    var bannerId by remember { mutableStateOf(currentBannerId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Live AdMob Configuration", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = appId,
                    onValueChange = { appId = it },
                    label = { Text("AdMob App ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bannerId,
                    onValueChange = { bannerId = it },
                    label = { Text("Banner Ad Unit ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(appId, bannerId) },
                colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald)
            ) {
                Text("Save Live", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun EditRoyaltyConfigDialog(
    currentRate: Double,
    currentMinWithdrawal: Double,
    onDismiss: () -> Unit,
    onSave: (rate: Double, minWithdrawal: Double) -> Unit
) {
    var rateText by remember { mutableStateOf(currentRate.toString()) }
    var minText by remember { mutableStateOf(currentMinWithdrawal.toLong().toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Live Artist Royalty Settings", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = rateText,
                    onValueChange = { rateText = it },
                    label = { Text("Royalty Rate (MWK per stream)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = minText,
                    onValueChange = { minText = it },
                    label = { Text("Minimum Withdrawal (MWK)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val r = rateText.toDoubleOrNull() ?: currentRate
                    val m = minText.toDoubleOrNull() ?: currentMinWithdrawal
                    onSave(r, m)
                },
                colors = ButtonDefaults.buttonColors(containerColor = ZestOrange)
            ) {
                Text("Save Live", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
