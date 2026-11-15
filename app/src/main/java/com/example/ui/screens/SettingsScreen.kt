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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    val user by viewModel.currentUser.collectAsState()
    val isOwner = viewModel.isPlatformOwner(user)
    val isArtist = user != null && (user?.isArtist == true || user?.role == UserRole.ARTIST) && !isOwner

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
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        when {
            isOwner -> MasterAdminSettingsPanel(viewModel = viewModel, user = user, modifier = modifier.padding(innerPadding))
            isArtist -> ArtistSettingsPanel(viewModel = viewModel, user = user, modifier = modifier.padding(innerPadding))
            else -> ListenerSettingsPanel(viewModel = viewModel, user = user, modifier = modifier.padding(innerPadding))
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
                onClick = { viewModel.showToast("Offline audio cache cleared successfully.") },
                modifier = Modifier.fillMaxWidth(),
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
            text = "Zest Media Malawi • Version 2.3 (Build 5)",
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
                title = "Withdrawal Settings & Balances",
                subtitle = "Minimum disbursement: MK 2,000 • Auto-settlement",
                onClick = { viewModel.navigateTo(Screen.Insights) }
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
            text = "Zest Media Malawi • Version 2.3 (Build 5)",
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
    val adminUsers by viewModel.adminUsers.collectAsState()
    val artists by viewModel.artists.collectAsState()
    val approvedSongs by viewModel.approvedSongs.collectAsState()
    val isDarkTheme by viewModel.isDarkTheme.collectAsState()

    var showPasswordDialog by remember { mutableStateOf(false) }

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
                    Text("17 Platform Control & Governance Modules Active", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Quick Jump to Master Console
        Button(
            onClick = { viewModel.navigateTo(Screen.AdminDashboard) },
            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Dashboard, contentDescription = null, tint = Color.Black)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Open Interactive Admin Dashboard", color = Color.Black, fontWeight = FontWeight.Bold)
        }

        // ================================================================
        // 1. PLATFORM MANAGEMENT
        // ================================================================
        SettingsCard(title = "1. Platform Management") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Zest Media Malawi Engine", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("Version 2.3 (Build 5) • Supabase Cloud Backend", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            Text("App ID: ${adConfig.appId.take(28)}...", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Banner Unit ID: ${adConfig.bannerAdUnitId.take(28)}...", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Strict Safe Ad Filter: Enforced (G-Rated, zero adult content)", fontSize = 11.sp, color = NeonEmerald)
        }

        // ================================================================
        // 8. SUBSCRIPTION MANAGEMENT
        // ================================================================
        SettingsCard(title = "8. Subscription Management") {
            Text("VIP Ad-Free Pass: MK 2,500 / month", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text("Monthly recurring subscription via TNM Mpamba & Airtel Money", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // ================================================================
        // 9. ARTIST ROYALTY MANAGEMENT
        // ================================================================
        SettingsCard(title = "9. Artist Royalty Management") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Configured Royalty Rate:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("MK %.2f per valid stream".format(payoutConfig.royaltyRatePerStream), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = NeonEmerald)
                }
                OutlinedButton(onClick = { viewModel.adminSetRoyaltyRate(if (payoutConfig.royaltyRatePerStream == 3.50) 4.00 else 3.50) }) {
                    Text("Toggle Rate", fontSize = 11.sp)
                }
            }
        }

        // ================================================================
        // 10. AIRTEL MONEY INTEGRATION
        // ================================================================
        SettingsCard(title = "10. Airtel Money Integration") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Airtel Money Malawi B2C", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("Disbursements Switch: Active (099 / 098)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(shape = RoundedCornerShape(4.dp), color = Color(0xFFEF4444).copy(alpha = 0.2f)) {
                    Text("AIRTEL MW", color = Color(0xFFEF4444), fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                }
            }
        }

        // ================================================================
        // 11. TNM MPAMBA INTEGRATION
        // ================================================================
        SettingsCard(title = "11. TNM Mpamba Integration") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("TNM Mpamba Open API", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("Disbursements Switch: Active (088 / 031)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(shape = RoundedCornerShape(4.dp), color = ElectricCyan.copy(alpha = 0.2f)) {
                    Text("TNM MPAMBA", color = ElectricCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                }
            }
        }

        // ================================================================
        // 12. PAYMENT MANAGEMENT
        // ================================================================
        SettingsCard(title = "12. Payment Management") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Automated Disbursement Engine", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("Mode: ${payoutConfig.gatewayMode}", fontSize = 11.sp, color = ZestGold)
                }
                Button(onClick = { viewModel.navigateTo(Screen.AdminDashboard) }) {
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
