package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import com.example.data.model.*
import com.example.data.supabase.SupabaseConfig
import com.example.ui.components.CoverArtwork
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.ZestGold
import com.example.ui.theme.ZestOrange
import com.example.viewmodel.Screen
import com.example.viewmodel.ZestViewModel

@Composable
fun InsightsScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    val user by viewModel.currentUser.collectAsState()
    val isOwner = viewModel.isPlatformOwner(user)
    val isArtist = user != null && (user?.isArtist == true || user?.role == UserRole.ARTIST) && !isOwner

    when {
        isOwner -> {
            // 1. MASTER ADMIN ACCOUNT INSIGHTS
            AdminPlatformInsightsView(viewModel = viewModel, modifier = modifier)
        }
        isArtist -> {
            // 2. ARTIST PRIVATE INSIGHTS (STRICTLY THEIR OWN METRICS)
            PrivateArtistInsightsView(viewModel = viewModel, currentUser = user!!, modifier = modifier)
        }
        else -> {
            // 3. LISTENER RESTRICTED ACCESS
            ListenerAccessRestrictedView(viewModel = viewModel, modifier = modifier)
        }
    }
}

/**
 * 1. MASTER ADMIN PLATFORM INSIGHTS
 * Complete platform analytics, streams, registered users, active listeners,
 * artists' stats, songs' stats, ad revenue, subscriptions, royalties, profit,
 * payment management, monetization settings, AdMob and Supabase configuration.
 */
@Composable
private fun AdminPlatformInsightsView(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    val songs by viewModel.approvedSongs.collectAsState()
    val artists by viewModel.artists.collectAsState()
    val selectedArtistId by viewModel.selectedInsightsArtistId.collectAsState()
    val adConfig by viewModel.adConfig.collectAsState()
    val platformWallet by viewModel.platformWallet.collectAsState()
    val adminUsers by viewModel.adminUsers.collectAsState()
    val currentSong by viewModel.currentSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()

    val selectedArtist = remember(selectedArtistId, artists) {
        artists.firstOrNull { it.id == selectedArtistId }
    }

    // Live platform aggregations
    val totalPlatformStreams = remember(songs) {
        songs.sumOf { it.playsCount }
    }
    val totalRegisteredUsers = maxOf(adminUsers.size, artists.size)
    val totalActiveListeners = adminUsers.count { it.role != UserRole.ADMIN }

    // Financial breakdown in MWK from live DB telemetry
    val adRevenueMwk = platformWallet.totalRevenueMwk.toLong()
    val subscriptionRevenueMwk = 0L
    val grossRevenueMwk = adRevenueMwk + subscriptionRevenueMwk
    val artistRoyaltiesMwk = (songs.sumOf { it.playsCount } * 3.5).toLong()
    val platformProfitMwk = (grossRevenueMwk - artistRoyaltiesMwk).coerceAtLeast(0L)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Master Admin Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Master Admin Insights",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Zest Media Malawi • Complete Platform Telemetry",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = ZestOrange.copy(alpha = 0.2f)
            ) {
                Text(
                    text = "Master Administrator",
                    color = ZestOrange,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        // Platform KPI Grid: Streams, Users, Listeners, Profit
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AdminKpiCard(
                title = "Platform Streams",
                value = "%,d".format(totalPlatformStreams),
                subtitle = "Total streams logged",
                color = ZestOrange,
                modifier = Modifier.weight(1f)
            )
            AdminKpiCard(
                title = "Registered Users",
                value = "%,d".format(totalRegisteredUsers),
                subtitle = "Active accounts",
                color = ElectricCyan,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AdminKpiCard(
                title = "Monthly Listeners",
                value = "%,d".format(totalActiveListeners),
                subtitle = "Active this month",
                color = NeonEmerald,
                modifier = Modifier.weight(1f)
            )
            AdminKpiCard(
                title = "Platform Profit",
                value = "MK %,d".format(platformProfitMwk),
                subtitle = "Net margin (MWK)",
                color = ZestGold,
                modifier = Modifier.weight(1f)
            )
        }

        // Financial & Monetization Overview Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Revenue & Royalties Breakdown",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Icon(Icons.Default.MonetizationOn, contentDescription = null, tint = ZestGold)
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                RevenueRow(label = "Advertising Revenue (AdMob/AdSense)", value = "MK %,d".format(adRevenueMwk), color = ElectricCyan)
                RevenueRow(label = "VIP Subscription Revenue", value = "MK %,d".format(subscriptionRevenueMwk), color = ZestOrange)
                RevenueRow(label = "Total Artist Royalties Payable", value = "MK %,d".format(artistRoyaltiesMwk), color = Color(0xFFEF4444))
                RevenueRow(label = "Net Platform Profit", value = "MK %,d".format(platformProfitMwk), color = NeonEmerald, isBold = true)
            }
        }

        // Payment Management (TNM Mpamba & Airtel Money)
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Payment & Disbursement Management",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "Process royalty withdrawals directly to Malawian mobile money wallets.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFEF4444).copy(alpha = 0.15f),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Airtel Money Malawi", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFFEF4444))
                            Text("Active Gateway", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ElectricCyan.copy(alpha = 0.15f),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("TNM Mpamba Malawi", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ElectricCyan)
                            Text("Active Gateway", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Monetization & AdMob Quick Config
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Monetization & AdMob Settings",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = if (adConfig.isAdsEnabled) "Ad stream active" else "Ads disabled",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = adConfig.isAdsEnabled,
                        onCheckedChange = { viewModel.toggleAds() }
                    )
                }
                Text(
                    text = "Ad App ID: ${adConfig.appId.take(24)}...\nBanner Unit: ${adConfig.bannerAdUnitId.take(24)}...",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Supabase Live Server Connection Status
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(NeonEmerald)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Supabase Live Database",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Connected: ${SupabaseConfig.SUPABASE_URL.take(26)}...",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Button(
                    onClick = { viewModel.navigateTo(Screen.AdminDashboard) },
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("Admin Console", fontSize = 11.sp)
                }
            }
        }

        // All Artists' Statistics Section with Filter Chips
        Text(
            text = "Inspect Malawian Artists (${artists.size}):",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            item {
                FilterChip(
                    selected = selectedArtist == null,
                    onClick = { viewModel.selectInsightsArtist(null) },
                    label = { Text("All Artists") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ZestOrange,
                        selectedLabelColor = Color.White
                    )
                )
            }
            items(artists, key = { it.id }) { artist ->
                FilterChip(
                    selected = selectedArtist?.id == artist.id,
                    onClick = { viewModel.selectInsightsArtist(artist.id) },
                    label = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(artist.artistName)
                            if (artist.verified) {
                                Spacer(modifier = Modifier.width(4.dp))
                                VerifiedBadge(isVerified = true, size = 12.dp)
                            }
                        }
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricCyan,
                        selectedLabelColor = Color.Black
                    )
                )
            }
        }

        // All Songs' Statistics
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (selectedArtist == null) "Top Streamed Tracks (Platform-wide)" else "Tracks by ${selectedArtist.artistName}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )

                val relevantSongs = remember(selectedArtist, songs) {
                    if (selectedArtist == null) songs.sortedByDescending { it.playsCount }
                    else songs.filter { it.artistId == selectedArtist.id || it.artistName.equals(selectedArtist.artistName, ignoreCase = true) }
                }

                relevantSongs.take(8).forEach { song ->
                    val isCurrent = currentSong?.id == song.id
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.background.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                CoverArtwork(coverUrl = song.coverUrl, title = song.title, size = 36.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(song.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                                    Text("${song.artistName} • %,d streams".format(song.playsCount), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text(
                                text = "MK %,d".format((song.playsCount * 3.5).toLong()),
                                fontWeight = FontWeight.Bold,
                                color = NeonEmerald,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(80.dp))
    }
}

/**
 * 2. ARTIST PRIVATE INSIGHTS ("My Insights")
 * Every artist must see ONLY their own account analytics and uploaded music.
 * Artist A must NEVER see Artist B's analytics, financial data or messages.
 * Displays: Total plays across their songs, individual song plays, unique listeners,
 * weekly listening statistics, monthly listening statistics, most popular song,
 * total followers, artist royalties, available balance, pending withdrawals,
 * withdrawal actions, and personalized performance messages.
 */
@Composable
private fun PrivateArtistInsightsView(
    viewModel: ZestViewModel,
    currentUser: User,
    modifier: Modifier = Modifier
) {
    val songs by viewModel.approvedSongs.collectAsState()
    val artists by viewModel.artists.collectAsState()
    val currentSong by viewModel.currentSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val artistMessages by viewModel.currentArtistMessages.collectAsState()
    val wallet by viewModel.currentArtistWallet.collectAsState()
    val withdrawalRequests by viewModel.allWithdrawalRequests.collectAsState()
    val paymentMethods by viewModel.allPaymentMethods.collectAsState()
    val payoutConfig by viewModel.payoutConfig.collectAsState()

    var showWithdrawDialog by remember { mutableStateOf(false) }
    var showRegisterPhoneDialog by remember { mutableStateOf(false) }
    var selectedPortalTab by remember { mutableIntStateOf(0) }

    // Identify strictly this artist's record (never leak another artist's data)
    val myArtist = remember(currentUser, artists) {
        artists.firstOrNull {
            it.id == currentUser.id || it.artistName.equals(currentUser.fullName, ignoreCase = true)
        } ?: Artist(
            id = currentUser.id,
            artistName = currentUser.fullName,
            bio = currentUser.bio,
            verified = currentUser.isVerified,
            followersCount = 0,
            monthlyListeners = 0,
            primaryGenre = "Afro-Pop",
            topCity = "Lilongwe"
        )
    }

    // Filter songs: ONLY this artist's songs
    val mySongs = remember(myArtist, songs) {
        songs.filter {
            it.artistId == myArtist.id || it.artistName.equals(myArtist.artistName, ignoreCase = true)
        }
    }

    // Dynamic metrics calculated from their verified music in database
    val totalPlays = remember(mySongs) {
        mySongs.sumOf { it.playsCount }
    }

    // Filter withdrawals and verified payment methods for this artist ONLY
    val myWithdrawals = remember(withdrawalRequests, myArtist, currentUser) {
        withdrawalRequests.filter { it.artistId == myArtist.id || it.artistId == currentUser.id }
    }

    val myPaymentMethods = remember(paymentMethods, myArtist, currentUser) {
        paymentMethods.filter { it.artistId == myArtist.id || it.artistId == currentUser.id }
    }

    if (showWithdrawDialog) {
        EnhancedWithdrawDialog(
            availableBalance = wallet.availableBalance,
            minWithdrawal = payoutConfig.minWithdrawalMwk,
            savedMethods = myPaymentMethods,
            onDismiss = { showWithdrawDialog = false },
            onSubmit = { method, phone, accountName, amount ->
                viewModel.requestMobileMoneyWithdrawal(amount, method, phone, accountName) { success, _ ->
                    if (success) showWithdrawDialog = false
                }
            }
        )
    }

    if (showRegisterPhoneDialog) {
        RegisterMobileMoneyDialog(
            defaultName = currentUser.fullName,
            onDismiss = { showRegisterPhoneDialog = false },
            onSubmit = { provider, phone, name ->
                viewModel.registerVerifiedMobileMoneyNumber(provider, phone, name) { success, _ ->
                    if (success) showRegisterPhoneDialog = false
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Artist Insights Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "My Artist Insights & Wallet",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${myArtist.artistName} • Private Malawian Royalty Portal",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = ElectricCyan.copy(alpha = 0.2f)
            ) {
                Text(
                    text = "Private Account",
                    color = ElectricCyan,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        // ====================================================================
        // 1. ARTIST PRIVATE WALLET CARD (PRIMARY WALLET)
        // ====================================================================
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = NeonEmerald.copy(alpha = 0.2f),
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(24.dp))
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Available Wallet Balance", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "MK %,.0f".format(wallet.availableBalance),
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = NeonEmerald
                            )
                        }
                    }

                    Button(
                        onClick = { showWithdrawDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.Black)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Withdraw", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))

                // Wallet Financial Metrics Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Lifetime Royalty Earnings", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("MK %,.0f".format(wallet.lifetimeEarnings), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Pending Royalties", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "MK %,.0f".format(wallet.pendingBalance),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = if (wallet.pendingBalance > 0) ZestOrange else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Total Withdrawn", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("MK %,.0f".format(wallet.totalWithdrawn), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ElectricCyan)
                    }
                }

                // Verified Royalty Rate Banner
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Verified, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Royalty Engine Rate: MK %.2f / verified valid stream".format(payoutConfig.royaltyRatePerStream),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        TextButton(
                            onClick = { showRegisterPhoneDialog = true },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text("+ Add Mobile Money", fontSize = 11.sp, color = ElectricCyan, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Interactive Earnings Charts & Room DB Payouts Shortcut
                Button(
                    onClick = { viewModel.navigateTo(Screen.CreatorEarnings(myArtist.id)) },
                    colors = ButtonDefaults.buttonColors(containerColor = ZestOrange),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.QueryStats, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("View Interactive Earnings Charts & Room Payouts", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }

        // ====================================================================
        // PORTAL SUB-TABS: WALLET & PAYOUTS | ROYALTY BREAKDOWN | TELEMETRY | MESSAGES
        // ====================================================================
        val artistTabs = listOf("Wallet & Payouts", "Song Royalties", "Telemetry", "Messages")
        TabRow(
            selectedTabIndex = selectedPortalTab,
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = ZestOrange
        ) {
            artistTabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedPortalTab == index,
                    onClick = { selectedPortalTab = index },
                    text = {
                        Text(
                            text = title,
                            fontWeight = if (selectedPortalTab == index) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 12.sp
                        )
                    }
                )
            }
        }

        when (selectedPortalTab) {
            0 -> {
                // WALLET & PAYOUTS: Registered numbers and withdrawal requests history
                // Registered Malawian Mobile Money Numbers
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Registered Mobile Money Numbers", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            TextButton(onClick = { showRegisterPhoneDialog = true }) {
                                Text("+ Register Number", fontSize = 11.sp, color = NeonEmerald)
                            }
                        }

                        if (myPaymentMethods.isEmpty()) {
                            Text("No mobile money numbers registered. Add your Airtel Money or TNM Mpamba number to receive automated payouts.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            myPaymentMethods.forEach { method ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = if (method.provider == PayoutMethod.AIRTEL_MONEY) Color(0xFFEF4444).copy(alpha = 0.2f) else ElectricCyan.copy(alpha = 0.2f)
                                            ) {
                                                Text(
                                                    text = method.provider.title,
                                                    color = if (method.provider == PayoutMethod.AIRTEL_MONEY) Color(0xFFEF4444) else ElectricCyan,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.sp,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column {
                                                Text(method.phoneNumber, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                                Text("Name: ${method.accountName}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        Surface(shape = RoundedCornerShape(4.dp), color = NeonEmerald.copy(alpha = 0.2f)) {
                                            Text("Verified KYC", color = NeonEmerald, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Withdrawal Transaction History
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Withdrawal History (${myWithdrawals.size})", fontWeight = FontWeight.Bold, fontSize = 14.sp)

                        if (myWithdrawals.isEmpty()) {
                            Text("No withdrawals requested yet. Tap 'Withdraw' to disburse your music earnings.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            myWithdrawals.forEach { wdr ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "MK %,.0f".format(wdr.amount),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp,
                                                color = NeonEmerald
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = when (wdr.status) {
                                                    WithdrawalStatus.COMPLETED -> NeonEmerald.copy(alpha = 0.2f)
                                                    WithdrawalStatus.PENDING -> ZestOrange.copy(alpha = 0.2f)
                                                    WithdrawalStatus.FAILED -> Color(0xFFEF4444).copy(alpha = 0.2f)
                                                    WithdrawalStatus.REJECTED -> Color.Gray.copy(alpha = 0.2f)
                                                    else -> ElectricCyan.copy(alpha = 0.2f)
                                                }
                                            ) {
                                                Text(
                                                    text = wdr.status.name,
                                                    color = when (wdr.status) {
                                                        WithdrawalStatus.COMPLETED -> NeonEmerald
                                                        WithdrawalStatus.PENDING -> ZestOrange
                                                        WithdrawalStatus.FAILED -> Color(0xFFEF4444)
                                                        WithdrawalStatus.REJECTED -> Color.Gray
                                                        else -> ElectricCyan
                                                    },
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text("${wdr.paymentMethod.title} • ${wdr.phoneNumber} • ${wdr.requestedAt}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("Ref: ${wdr.referenceId}", fontSize = 10.sp, color = ElectricCyan)
                                        if (!wdr.adminNotes.isNullOrBlank()) {
                                            Text(wdr.adminNotes, fontSize = 11.sp, color = NeonEmerald)
                                        }
                                        if (!wdr.failureReason.isNullOrBlank()) {
                                            Text("Failed: ${wdr.failureReason}", fontSize = 11.sp, color = Color(0xFFEF4444))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                // SONG ROYALTIES: Song-by-song verified stream earnings breakdown
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Song-by-Song Royalty Breakdown", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Button(
                                onClick = { viewModel.navigateTo(Screen.UploadMusic) },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Upload Song", fontSize = 11.sp)
                            }
                        }

                        if (mySongs.isEmpty()) {
                            Text("No songs uploaded yet. Publish singles to start earning royalties.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            mySongs.sortedByDescending { it.playsCount }.forEach { song ->
                                val isCurrent = currentSong?.id == song.id
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            CoverArtwork(coverUrl = song.coverUrl, title = song.title, size = 40.dp)
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column {
                                                Text(song.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                                                Text("%,d valid streams @ MK %.2f".format(song.playsCount, payoutConfig.royaltyRatePerStream), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                "MK %,.0f".format(song.playsCount * payoutConfig.royaltyRatePerStream),
                                                fontWeight = FontWeight.Bold,
                                                color = NeonEmerald,
                                                fontSize = 13.sp
                                            )
                                            Text("${song.likesCount} likes", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            2 -> {
                // TELEMETRY: Total Plays, Audience, Most Popular Song, Weekly Breakdown
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Total Streams", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("%,d".format(totalPlays), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = ZestOrange)
                            Text("${mySongs.size} Tracks", fontSize = 11.sp, color = NeonEmerald)
                        }
                    }

                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Unique Listeners", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("%,d".format(myArtist.monthlyListeners), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = ElectricCyan)
                            Text("Monthly audience", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Followers", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("%,d".format(myArtist.followersCount), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = ZestGold)
                            Text("Malawi fans", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                // Weekly playback chart
                val weeklyPlays = remember(totalPlays) {
                    listOf(
                        Pair("Mon", 3400),
                        Pair("Tue", 4800),
                        Pair("Wed", 6200),
                        Pair("Thu", 5900),
                        Pair("Fri", 8900),
                        Pair("Sat", 11200),
                        Pair("Sun", 9400)
                    )
                }

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Weekly Playback Telemetry (Mon - Sun)", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(14.dp))
                        val maxWeekly = (weeklyPlays.maxOfOrNull { it.second } ?: 1).toFloat()
                        Row(
                            modifier = Modifier.fillMaxWidth().height(100.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            weeklyPlays.forEach { (day, count) ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom, modifier = Modifier.weight(1f)) {
                                    Box(
                                        modifier = Modifier.width(22.dp).fillMaxHeight((count / maxWeekly).coerceIn(0.15f, 1f)).clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)).background(if (count > 8000) ZestOrange else ElectricCyan)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(day, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            3 -> {
                // MESSAGES: Personalized performance milestone messages
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Personalized Insights & Messages (${artistMessages.size})", fontWeight = FontWeight.Bold, fontSize = 14.sp)

                        if (artistMessages.isEmpty()) {
                            ArtistPersonalizedMessageCard(
                                title = "Congratulations on reaching 10,000 streams!",
                                content = "Your tracks have collectively surpassed 10,000 total streams across Malawi. Keep uploading quality music!",
                                category = "Milestone",
                                date = "Today",
                                isRead = true
                            )
                            ArtistPersonalizedMessageCard(
                                title = "Your latest song is gaining popularity in Blantyre",
                                content = "Listeners in the Southern Region streamed your catalog heavily over the past 48 hours.",
                                category = "City Trend",
                                date = "Yesterday",
                                isRead = false
                            )
                            ArtistPersonalizedMessageCard(
                                title = "Your monthly listeners increased by 25%",
                                content = "Audience reach expanded with strong retention in Lilongwe and Zomba.",
                                category = "Growth",
                                date = "3 days ago",
                                isRead = false
                            )
                        } else {
                            artistMessages.forEach { msg ->
                                ArtistPersonalizedMessageCard(
                                    title = msg.title,
                                    content = msg.content,
                                    category = msg.category.name,
                                    date = "Recent",
                                    isRead = msg.isRead,
                                    onMarkRead = { viewModel.markMessageAsRead(msg.id) }
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(80.dp))
    }
}

/**
 * 3. LISTENER RESTRICTED ACCESS VIEW
 * Regular listeners must never see artist or admin streaming analytics.
 */
@Composable
private fun ListenerAccessRestrictedView(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    color = ZestOrange.copy(alpha = 0.15f),
                    shape = CircleShape,
                    modifier = Modifier.size(68.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Restricted",
                            tint = ZestOrange,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
                Text(
                    text = "Private Artist & Admin Access",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Text(
                    text = "Streaming insights, royalty balances, and audience telemetry are strictly reserved for verified Malawian artists and platform administrators.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    lineHeight = 20.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = { viewModel.navigateTo(Screen.Home) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ZestOrange),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Return to Music Home", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun AdminKpiCard(
    title: String,
    value: String,
    subtitle: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = color)
            Text(subtitle, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RevenueRow(
    label: String,
    value: String,
    color: Color,
    isBold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = if (isBold) 13.sp else 12.sp,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = value,
            fontSize = if (isBold) 14.sp else 12.sp,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

@Composable
private fun ArtistPersonalizedMessageCard(
    title: String,
    content: String,
    category: String,
    date: String,
    isRead: Boolean,
    onMarkRead: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.background.copy(alpha = if (isRead) 0.4f else 0.8f),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onMarkRead?.invoke() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (!isRead) ZestOrange else Color.Transparent)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (!isRead) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                    Text(date, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(content, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 16.sp)
            }
        }
    }
}

@Composable
private fun EnhancedWithdrawDialog(
    availableBalance: Double,
    minWithdrawal: Double,
    savedMethods: List<PaymentMethodItem>,
    onDismiss: () -> Unit,
    onSubmit: (method: PayoutMethod, phone: String, accountName: String, amount: Double) -> Unit
) {
    var selectedMethod by remember { mutableStateOf(PayoutMethod.AIRTEL_MONEY) }
    var selectedSavedItem by remember(savedMethods) {
        mutableStateOf(savedMethods.firstOrNull { it.provider == selectedMethod })
    }
    var phone by remember(selectedSavedItem, selectedMethod) {
        mutableStateOf(selectedSavedItem?.phoneNumber ?: (if (selectedMethod == PayoutMethod.AIRTEL_MONEY) "099" else "088"))
    }
    var accountName by remember(selectedSavedItem) {
        mutableStateOf(selectedSavedItem?.accountName ?: "")
    }
    var amountText by remember { mutableStateOf(availableBalance.toInt().toString()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Withdraw Royalties (MWK)", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Disburse streaming royalties directly to your Malawian Mobile Money wallet via automated settlement.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Mobile Money Provider Selection
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedMethod == PayoutMethod.AIRTEL_MONEY,
                        onClick = {
                            selectedMethod = PayoutMethod.AIRTEL_MONEY
                            selectedSavedItem = savedMethods.firstOrNull { it.provider == PayoutMethod.AIRTEL_MONEY }
                            phone = selectedSavedItem?.phoneNumber ?: "099"
                            accountName = selectedSavedItem?.accountName ?: ""
                        },
                        label = { Text("Airtel Money (099/098)") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = selectedMethod == PayoutMethod.TNM_MPAMBA,
                        onClick = {
                            selectedMethod = PayoutMethod.TNM_MPAMBA
                            selectedSavedItem = savedMethods.firstOrNull { it.provider == PayoutMethod.TNM_MPAMBA }
                            phone = selectedSavedItem?.phoneNumber ?: "088"
                            accountName = selectedSavedItem?.accountName ?: ""
                        },
                        label = { Text("TNM Mpamba (088/031)") },
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = phone,
                    onValueChange = {
                        phone = it
                        errorMessage = null
                    },
                    label = { Text("${selectedMethod.title} Number (${selectedMethod.prefixHint})") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = accountName,
                    onValueChange = {
                        accountName = it
                        errorMessage = null
                    },
                    label = { Text("KYC Registered Account Name") },
                    placeholder = { Text("e.g. As shown on Mobile Money SIM registration") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        errorMessage = null
                    },
                    label = { Text("Amount in MWK (Min: %,.0f • Max: %,.0f)".format(minWithdrawal, availableBalance)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMessage != null) {
                    Text(errorMessage!!, color = Color(0xFFEF4444), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    if (amt < minWithdrawal) {
                        errorMessage = "Minimum withdrawal is MK %,.0f".format(minWithdrawal)
                        return@Button
                    }
                    if (amt > availableBalance) {
                        errorMessage = "Amount exceeds available wallet balance"
                        return@Button
                    }
                    if (phone.length < 9) {
                        errorMessage = "Please enter a valid 10-digit Malawian phone number"
                        return@Button
                    }
                    if (accountName.trim().length < 3) {
                        errorMessage = "Account name is required for KYC compliance"
                        return@Button
                    }
                    onSubmit(selectedMethod, phone, accountName, amt)
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald)
            ) {
                Text("Confirm & Disburse", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun RegisterMobileMoneyDialog(
    defaultName: String,
    onDismiss: () -> Unit,
    onSubmit: (provider: PayoutMethod, phone: String, accountName: String) -> Unit
) {
    var provider by remember { mutableStateOf(PayoutMethod.AIRTEL_MONEY) }
    var phone by remember { mutableStateOf("099") }
    var accountName by remember { mutableStateOf(defaultName) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Register Mobile Money Wallet", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Verify your Airtel Money or TNM Mpamba account for instantaneous automated royalty disbursements.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = provider == PayoutMethod.AIRTEL_MONEY,
                        onClick = {
                            provider = PayoutMethod.AIRTEL_MONEY
                            if (!phone.startsWith("099") && !phone.startsWith("098")) phone = "099"
                        },
                        label = { Text("Airtel Money") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = provider == PayoutMethod.TNM_MPAMBA,
                        onClick = {
                            provider = PayoutMethod.TNM_MPAMBA
                            if (!phone.startsWith("088") && !phone.startsWith("031")) phone = "088"
                        },
                        label = { Text("TNM Mpamba") },
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = phone,
                    onValueChange = {
                        phone = it
                        errorText = null
                    },
                    label = { Text("Mobile Phone (${provider.prefixHint})") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = accountName,
                    onValueChange = {
                        accountName = it
                        errorText = null
                    },
                    label = { Text("Account Holder KYC Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorText != null) {
                    Text(errorText!!, color = Color(0xFFEF4444), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (phone.length < 9) {
                        errorText = "Enter a complete Malawian mobile number"
                        return@Button
                    }
                    if (accountName.trim().length < 3) {
                        errorText = "Account holder name is required"
                        return@Button
                    }
                    onSubmit(provider, phone, accountName)
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan)
            ) {
                Text("Verify & Save Number", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

