package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.*
import com.example.data.paychangu.PayChanguConfig
import com.example.data.supabase.SupabaseConfig
import com.example.ui.components.CoverArtwork
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.ZestAmber
import com.example.ui.theme.ZestGold
import com.example.ui.theme.ZestOrange
import com.example.viewmodel.Screen
import com.example.viewmodel.ZestViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    val user by viewModel.currentUser.collectAsState()
    val isOwner = viewModel.isPlatformOwner(user)
    val verificationRequests by viewModel.verificationRequests.collectAsState()
    val newsArticles by viewModel.newsArticles.collectAsState()
    val songs by viewModel.approvedSongs.collectAsState()
    val pendingSongs by viewModel.pendingApprovalSongs.collectAsState()
    val artists by viewModel.artists.collectAsState()
    val userReports by viewModel.userReports.collectAsState()
    val withdrawalRequests by viewModel.allWithdrawalRequests.collectAsState()
    val payoutConfig by viewModel.payoutConfig.collectAsState()
    val monetizationApplications by viewModel.allMonetizationApplications.collectAsState()
    val coroutineScope = rememberCoroutineScope()

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val tabTitles = listOf(
        "Monetization Applications",
        "User & Artist Accounts",
        "Music Catalog",
        "Mobile Money Payouts",
        "Verification Proofs",
        "Live & Sponsor News",
        "Monetization & Safe Ads",
        "Artist Messaging & Insights",
        "Supabase Live",
        "User Reports & Support",
        "Cloud Storage"
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Master Admin Console", fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.width(8.dp))
                        // Admin has free official verification badge
                        VerifiedBadge(isVerified = true, size = 18.dp)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { viewModel.navigateBack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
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
            // Admin Identity Banner
            Surface(
                color = ZestOrange.copy(alpha = 0.12f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Logged in as Platform Owner",
                            style = MaterialTheme.typography.labelSmall,
                            color = ZestOrange
                        )
                        Text(
                            text = user?.email ?: SupabaseConfig.MASTER_ADMIN_EMAIL,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = NeonEmerald.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = "Free Official Badge",
                            color = NeonEmerald,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Creator Earnings & Room Financial Tracking Shortcut Card
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = ZestOrange.copy(alpha = 0.2f),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.QueryStats,
                                    contentDescription = null,
                                    tint = ZestOrange,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Creator Earnings & Charts",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "Room DB tracking • Airtel & TNM Mpamba withdrawals",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = { viewModel.navigateTo(Screen.CreatorEarnings()) },
                        colors = ButtonDefaults.buttonColors(containerColor = ZestOrange),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text("View Charts", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Tabs
            ScrollableTabRow(
                selectedTabIndex = selectedTabIndex,
                edgePadding = 16.dp,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                tabTitles.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTabIndex == index,
                        onClick = { selectedTabIndex = index },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = title,
                                    fontWeight = if (selectedTabIndex == index) FontWeight.Bold else FontWeight.Normal
                                )
                                if (index == 0) {
                                    val pendingMonApps = monetizationApplications.count { it.status == MonetizationStatus.PENDING_REVIEW }
                                    if (pendingMonApps > 0) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = CircleShape,
                                            color = ZestOrange
                                        ) {
                                            Text(
                                                text = "$pendingMonApps",
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                } else if (index == 2) {
                                    if (pendingSongs.isNotEmpty()) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = CircleShape,
                                            color = ZestAmber
                                        ) {
                                            Text(
                                                text = "${pendingSongs.size}",
                                                color = Color.Black,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                } else if (index == 3) {
                                    val pendingPayouts = withdrawalRequests.count { it.status == WithdrawalStatus.PENDING }
                                    if (pendingPayouts > 0) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = CircleShape,
                                            color = NeonEmerald
                                        ) {
                                            Text(
                                                text = "$pendingPayouts",
                                                color = Color.Black,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                } else if (index == 4) {
                                    val pendingVerif = verificationRequests.count { it.status == VerificationStatus.PENDING }
                                    if (pendingVerif > 0) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = CircleShape,
                                            color = ElectricCyan
                                        ) {
                                            Text(
                                                text = "$pendingVerif",
                                                color = Color.Black,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                } else if (index == 9) {
                                    val unresolvedCount = userReports.count { !it.isResolved }
                                    if (unresolvedCount > 0) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = CircleShape,
                                            color = Color(0xFFEF4444)
                                        ) {
                                            Text(
                                                text = "$unresolvedCount",
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    )
                }
            }

            // Tab Content
            when (selectedTabIndex) {
                0 -> ArtistMonetizationManagementTab(viewModel = viewModel)
                1 -> UserAccountsManagementTab(viewModel = viewModel)
                2 -> MusicCatalogTab(viewModel = viewModel, songs = songs)
                3 -> MobileMoneyPayoutsTab(viewModel = viewModel)
                4 -> VerificationProofsTab(
                    requests = verificationRequests,
                    onApprove = { viewModel.approveVerificationRequest(it) },
                    onReject = { id, reason -> viewModel.rejectVerificationRequest(id, reason) }
                )
                5 -> LiveAndSponsorNewsTab(
                    articles = newsArticles,
                    onPublish = { t, s, c, cat, isLive, isSponsor, sponsorName, actionLabel ->
                        viewModel.publishHomeFeedItem(
                            title = t,
                            summary = s,
                            content = c,
                            category = cat,
                            isLiveNews = isLive,
                            isSponsored = isSponsor,
                            sponsorName = sponsorName,
                            sponsorActionLabel = actionLabel
                        )
                    },
                    onDelete = { viewModel.deleteNewsArticle(it) }
                )
                6 -> MonetizationAndSafeAdsTab(viewModel = viewModel)
                7 -> ArtistMessagingTab(viewModel = viewModel)
                8 -> SupabaseLiveTab(viewModel = viewModel)
                9 -> UserReportsTab(
                    userReports = userReports,
                    onResolve = { viewModel.resolveReport(it) },
                    onDelete = { viewModel.deleteReport(it) }
                )
                10 -> StorageDashboardTab(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun VerificationProofsTab(
    requests: List<VerificationRequest>,
    onApprove: (String) -> Unit,
    onReject: (String, String) -> Unit
) {
    var rejectTarget by remember { mutableStateOf<VerificationRequest?>(null) }
    var rejectReasonInput by remember { mutableStateOf("") }

    if (rejectTarget != null) {
        AlertDialog(
            onDismissRequest = { rejectTarget = null },
            title = { Text("Reject Verification Request", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter the reason for rejecting ${rejectTarget?.artistName}'s verification proof:",
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = rejectReasonInput,
                        onValueChange = { rejectReasonInput = it },
                        label = { Text("Rejection Reason") },
                        placeholder = { Text("e.g. Transaction reference could not be verified") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = rejectTarget ?: return@Button
                        onReject(target.id, rejectReasonInput.trim().ifBlank { "Transaction reference could not be verified" })
                        rejectTarget = null
                        rejectReasonInput = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Reject Request", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { rejectTarget = null }) { Text("Cancel") }
            }
        )
    }

    if (requests.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No artist verification requests submitted yet.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Official Artist Verification Fee: MK 3,000 paid via TNM Mpamba (0888817296) or Airtel Money (0990832409). Check transaction reference before granting blue tick.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        items(requests, key = { it.id }) { req ->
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
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = req.artistName,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                if (req.status == VerificationStatus.APPROVED) {
                                    VerifiedBadge(isVerified = true, size = 16.dp)
                                }
                            }
                            Text(
                                text = req.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Status Badge
                        val (statusBg, statusColor) = when (req.status) {
                            VerificationStatus.APPROVED -> Pair(NeonEmerald.copy(alpha = 0.2f), NeonEmerald)
                            VerificationStatus.REJECTED -> Pair(MaterialTheme.colorScheme.error.copy(alpha = 0.2f), MaterialTheme.colorScheme.error)
                            VerificationStatus.PENDING -> Pair(ZestOrange.copy(alpha = 0.2f), ZestOrange)
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = statusBg
                        ) {
                            Text(
                                text = req.status.name,
                                color = statusColor,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                    // Payment Proof details
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Payment Gateway:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(req.paymentMethod, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Sender Phone:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(req.senderPhone, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Sender Name:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(req.senderName, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Transaction Ref:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(req.transactionRef, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = ElectricCyan)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Fee Amount:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("MK ${req.amountKwk}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = NeonEmerald)
                        }
                        if (req.proofNote.isNotBlank()) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Notes:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(req.proofNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }

                    // Action buttons
                    if (req.status == VerificationStatus.PENDING) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    rejectTarget = req
                                    rejectReasonInput = ""
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                            ) {
                                Text("Reject")
                            }
                            Button(
                                onClick = { onApprove(req.id) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("approve_verification_${req.id}"),
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color.Black,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Grant Blue Tick", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveAndSponsorNewsTab(
    articles: List<NewsArticle>,
    onPublish: (String, String, String, String, Boolean, Boolean, String?, String?) -> Unit,
    onDelete: (String) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }

    if (showDialog) {
        var title by remember { mutableStateOf("") }
        var summary by remember { mutableStateOf("") }
        var content by remember { mutableStateOf("") }
        var postType by remember { mutableStateOf("Live News") }
        var sponsorName by remember { mutableStateOf("") }
        var actionLabel by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("Publish to Home Feed", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Select Broadcast Type:", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Live News", "Sponsor News", "Music Update").forEach { type ->
                            FilterChip(
                                selected = postType == type,
                                onClick = { postType = type },
                                label = { Text(type, fontSize = 11.sp) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title / Headline") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    if (postType == "Sponsor News") {
                        OutlinedTextField(
                            value = sponsorName,
                            onValueChange = { sponsorName = it },
                            label = { Text("Sponsor Name (e.g. TNM, Airtel)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }

                    OutlinedTextField(
                        value = actionLabel,
                        onValueChange = { actionLabel = it },
                        label = { Text("Action Button Label (e.g. Dial *200#, Vote)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = summary,
                        onValueChange = { summary = it },
                        label = { Text("Short Summary") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("Full Story / Broadcast Content") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            onPublish(
                                title.trim(),
                                summary.trim(),
                                content.trim(),
                                postType,
                                postType == "Live News",
                                postType == "Sponsor News",
                                if (postType == "Sponsor News") sponsorName.trim().ifBlank { "Official Sponsor" } else null,
                                actionLabel.trim().ifBlank { null }
                            )
                            showDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ZestOrange)
                ) {
                    Text("Publish to Home", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text("Cancel") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Button(
            onClick = { showDialog = true },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = ZestOrange)
        ) {
            Icon(imageVector = Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Broadcast Live or Sponsor Post to Home", color = Color.White, fontWeight = FontWeight.Bold)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(articles, key = { it.id }) { item ->
                val isLive = item.isLiveNews
                val isSponsor = item.isSponsored

                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = when {
                            isLive -> Color(0xFFEF4444).copy(alpha = 0.12f)
                            isSponsor -> ZestAmber.copy(alpha = 0.12f)
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = when {
                                    isLive -> Color(0xFFEF4444)
                                    isSponsor -> ZestAmber
                                    else -> ElectricCyan
                                }
                            ) {
                                Text(
                                    text = when {
                                        isLive -> "LIVE NOW"
                                        isSponsor -> "SPONSOR: ${item.sponsorName ?: "Partner"}"
                                        else -> item.category.uppercase()
                                    },
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            IconButton(onClick = { onDelete(item.id) }) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = item.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/**
 * Monetization & Strict Family-Safe Ad Management Tab
 */
@Composable
private fun MonetizationAndSafeAdsTab(viewModel: ZestViewModel) {
    val adConfig by viewModel.adConfig.collectAsState()
    val brandSponsorships by viewModel.brandSponsorships.collectAsState()

    val totalMonetization = adConfig.estimatedEarningsMwk + adConfig.sponsorshipRevenueMwk

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Combined Revenue Card
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Total Monetization Revenue", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Surface(color = NeonEmerald.copy(alpha = 0.15f), shape = RoundedCornerShape(6.dp)) {
                            Text("Active Payouts", color = NeonEmerald, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "MK %,d".format(totalMonetization),
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = ZestGold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Ads (MK %,d) + Brand Sponsorships (MK %,d)".format(adConfig.estimatedEarningsMwk, adConfig.sponsorshipRevenueMwk),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Strict Family-Safe Ad Policy Guarantee
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = NeonEmerald.copy(alpha = 0.1f)),
                border = androidx.compose.foundation.BorderStroke(1.dp, NeonEmerald.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Strict Family-Safe Ad Policy: ENFORCED", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = NeonEmerald)
                    }
                    Text(
                        text = "Adult, suggestive, sensual, dating, and gambling ads are 100% blocked on Zest Media.",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Allowed inventory: Verified Malawian mobile money (TNM Mpamba, Airtel Money), banking (National Bank, FDH), education, cultural arts, and beverages.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(color = NeonEmerald.copy(alpha = 0.2f), shape = RoundedCornerShape(4.dp)) {
                            Text("Rating: G (General Audiences)", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = NeonEmerald, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                        Surface(color = ElectricCyan.copy(alpha = 0.2f), shape = RoundedCornerShape(4.dp)) {
                            Text("Sensual Filter: STRICT ON", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ElectricCyan, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                    }
                }
            }
        }

        // Brand Sponsorships List
        item {
            Text("Active Brand Sponsorship Deals", fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }

        items(brandSponsorships) { sponsor ->
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(sponsor.sponsorName, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(sponsor.campaignTitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Term: ${sponsor.startDate} - ${sponsor.endDate}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("MK %,d".format(sponsor.contractAmountMwk), fontWeight = FontWeight.ExtraBold, color = ZestGold, fontSize = 14.sp)
                        Surface(color = NeonEmerald.copy(alpha = 0.2f), shape = RoundedCornerShape(4.dp)) {
                            Text("ACTIVE", color = NeonEmerald, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                        }
                    }
                }
            }
        }

        // AdMob Controls
        item {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Google AdSense / AdMob Network", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("Impressions today: %,d".format(adConfig.impressionsToday), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = adConfig.isAdsEnabled,
                            onCheckedChange = { viewModel.toggleAds() }
                        )
                    }
                    Text(
                        text = "Estimated ad earnings: MK %,d".format(adConfig.estimatedEarningsMwk),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ZestGold
                    )
                }
            }
        }
    }
}

@Composable
private fun SupabaseLiveTab(viewModel: ZestViewModel) {
    val currentUser by viewModel.currentUser.collectAsState()
    var url by remember { mutableStateOf(SupabaseConfig.supabaseUrl) }
    var key by remember { mutableStateOf(SupabaseConfig.supabaseAnonKey) }
    var googleClientId by remember { mutableStateOf(SupabaseConfig.googleWebClientId) }
    var payChanguPublicKey by remember { mutableStateOf(PayChanguConfig.publicKey) }
    var showAnonKey by remember { mutableStateOf(false) }
    var showPayChanguKey by remember { mutableStateOf(false) }
    var isTesting by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }
    var testSuccess by remember { mutableStateOf<Boolean?>(null) }

    val hasJwtSession = currentUser?.authToken?.let {
        it.count { c -> c == '.' } == 2 && it.length > 40 && !it.startsWith("local_")
    } == true

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .padding(bottom = 80.dp)
            .testTag("supabase_live_tab"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(if (SupabaseConfig.isConfigured) NeonEmerald else ZestAmber)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Supabase & PayChangu Live Config",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    TextButton(
                        onClick = { url = SupabaseConfig.DEFAULT_SUPABASE_URL },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("Reset URL", fontSize = 11.sp, color = ElectricCyan)
                    }
                }

                // Live Infrastructure Status Badges
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = (if (SupabaseConfig.isConfigured) NeonEmerald else ZestAmber).copy(alpha = 0.16f),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (SupabaseConfig.isConfigured) "Supabase: Active" else "Supabase: Needs Anon Key",
                            color = if (SupabaseConfig.isConfigured) NeonEmerald else ZestAmber,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = (if (PayChanguConfig.isPublicKeyConfigured) NeonEmerald else ZestAmber).copy(alpha = 0.16f),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (PayChanguConfig.isPublicKeyConfigured) "PayChangu: ${PayChanguConfig.environmentLabel}" else "PayChangu: Key Missing",
                            color = if (PayChanguConfig.isPublicKeyConfigured) NeonEmerald else ZestAmber,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }

                Text(
                    text = if (hasJwtSession) {
                        "Live Admin JWT active. Controls live Auth (Email OTP & Google), catalogs, live settings sync, and PayChangu withdrawals."
                    } else {
                        "Enter your live Supabase Anon (eyJ...) or Publishable (sb_publishable_...) key from Project Settings -> API Keys and PayChangu Public Key below, then tap Save & Sync Live."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it; testResult = null },
                    label = { Text("Supabase URL") },
                    placeholder = { Text(SupabaseConfig.DEFAULT_SUPABASE_URL) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("supabase_url_input")
                )

                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it; testResult = null },
                    label = { Text("Supabase Anon / Publishable Key") },
                    placeholder = { Text("eyJ... or sb_publishable_...") },
                    singleLine = true,
                    visualTransformation = if (showAnonKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showAnonKey = !showAnonKey }) {
                            Icon(
                                imageVector = if (showAnonKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showAnonKey) "Hide Anon Key" else "Show Anon Key"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("supabase_anon_key_input")
                )

                OutlinedTextField(
                    value = googleClientId,
                    onValueChange = { googleClientId = it },
                    label = { Text("Google OAuth Web Client ID") },
                    placeholder = { Text("123456789-xxxx.apps.googleusercontent.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("google_client_id_input")
                )

                OutlinedTextField(
                    value = payChanguPublicKey,
                    onValueChange = { payChanguPublicKey = it; testResult = null },
                    label = { Text("PayChangu Public Key (pub-test-... / pub-live-...)") },
                    placeholder = { Text("pub-live-... or pub-test-...") },
                    singleLine = true,
                    visualTransformation = if (showPayChanguKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPayChanguKey = !showPayChanguKey }) {
                            Icon(
                                imageVector = if (showPayChanguKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showPayChanguKey) "Hide PayChangu Key" else "Show PayChangu Key"
                            )
                        }
                    },
                    supportingText = {
                        Text("Public key only. Server secret stays protected in Supabase Edge Functions.", fontSize = 10.sp)
                    },
                    modifier = Modifier.fillMaxWidth().testTag("paychangu_public_key_input")
                )

                if (testResult != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = (if (testSuccess == true) NeonEmerald else MaterialTheme.colorScheme.error).copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = testResult!!,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = if (testSuccess == true) NeonEmerald else MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        enabled = !isTesting && !isSaving,
                        onClick = {
                            isTesting = true
                            testSuccess = null
                            testResult = "Checking live latency to Supabase..."
                            viewModel.testSupabaseLiveConnection(
                                overrideUrl = url,
                                overrideAnonKey = key
                            ) { ok, msg ->
                                isTesting = false
                                testSuccess = ok
                                testResult = msg
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("test_supabase_connection_btn")
                    ) {
                        Text(
                            text = if (isTesting) "Pinging..." else "Test Connection",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }

                    Button(
                        enabled = !isTesting && !isSaving,
                        onClick = {
                            isSaving = true
                            testSuccess = null
                            testResult = "Saving & syncing live Supabase + PayChangu config..."
                            viewModel.saveAndSyncLiveBackendConfig(
                                url = url,
                                anonKey = key,
                                googleClientId = googleClientId,
                                payChanguPublicKey = payChanguPublicKey
                            ) { ok, msg ->
                                isSaving = false
                                testSuccess = ok
                                testResult = msg
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ZestOrange),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("save_supabase_config_btn")
                    ) {
                        Text(
                            text = if (isSaving) "Syncing..." else "Save & Sync Live",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MusicCatalogTab(viewModel: ZestViewModel, songs: List<Song>) {
    val allSongs by viewModel.allSongsForAdmin.collectAsState()
    val pendingSongs by viewModel.pendingApprovalSongs.collectAsState()
    val displaySongs = if (allSongs.isNotEmpty()) allSongs else songs

    var songToDelete by remember { mutableStateOf<Song?>(null) }
    var songToReject by remember { mutableStateOf<Song?>(null) }
    var rejectReason by remember { mutableStateOf("") }

    if (songToDelete != null) {
        AlertDialog(
            onDismissRequest = { songToDelete = null },
            title = { Text("Delete Song from Platform", fontWeight = FontWeight.Bold) },
            text = {
                Text("Are you sure you want to permanently delete '${songToDelete?.title}' by ${songToDelete?.artistName}? This will remove it from Room, player queues, and Supabase Storage.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteSong(songToDelete!!.id)
                        songToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                ) {
                    Text("Delete Track", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { songToDelete = null }) { Text("Cancel") }
            }
        )
    }

    if (songToReject != null) {
        AlertDialog(
            onDismissRequest = { songToReject = null },
            title = { Text("Reject Submission", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Provide a reason for rejecting '${songToReject?.title}' (sent to the artist):")
                    OutlinedTextField(
                        value = rejectReason,
                        onValueChange = { rejectReason = it },
                        placeholder = { Text("e.g. Audio clipping or unverified ownership") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.rejectSong(songToReject!!.id, rejectReason)
                        songToReject = null
                        rejectReason = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                ) { Text("Reject Track", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { songToReject = null }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (pendingSongs.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = ZestAmber.copy(alpha = 0.14f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Pending Approval Queue (${pendingSongs.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = ZestAmber
                        )
                        Text(
                            text = "Uploaded to 'private-uploads' bucket. Preview & approve to move tracks into the public 'music' bucket.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            items(pendingSongs, key = { "pending_${it.id}" }) { pending ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CoverArtwork(
                                title = pending.title,
                                coverUrl = pending.effectiveCoverUrl,
                                size = 54.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pending.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${pending.artistName} • ${pending.genre} • ${pending.audioFormat.uppercase()} (${AudioStorageValidator.formatBytes(pending.fileSizeBytes)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Bucket: ${pending.audioBucket} • ${pending.audioObjectPath}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ZestAmber
                                )
                            }
                            IconButton(onClick = { viewModel.playSong(pending) }) {
                                Icon(Icons.Default.PlayCircle, contentDescription = "Preview Audio", tint = ElectricCyan, modifier = Modifier.size(30.dp))
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { songToReject = pending },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Reject", color = Color(0xFFEF4444), fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { viewModel.approveAndPublishSong(pending.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald),
                                modifier = Modifier
                                    .weight(1.4f)
                                    .testTag("approve_song_${pending.id}")
                            ) {
                                Icon(Icons.Default.Publish, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Approve & Publish", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Music Catalog & Cloud Storage (${displaySongs.size} Tracks)",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Published songs stream from 'music' bucket; unpublished uploads stay protected in 'private-uploads'.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
        }

        items(displaySongs, key = { it.id }) { song ->
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CoverArtwork(
                        title = song.title,
                        coverUrl = song.effectiveCoverUrl,
                        size = 52.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${song.artistName} • ${song.genre} • ${song.playsCount} plays",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = if (song.isPublished) NeonEmerald.copy(alpha = 0.2f) else ZestAmber.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = "${song.publicationStatus.name} (${song.audioBucket})",
                                    color = if (song.isPublished) NeonEmerald else ZestAmber,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            if (song.fileSizeBytes > 0L) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = ElectricCyan.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "${song.audioFormat.uppercase()} • ${AudioStorageValidator.formatBytes(song.fileSizeBytes)}",
                                        color = ElectricCyan,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                    IconButton(onClick = { viewModel.playSong(song) }) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Play Song", tint = ElectricCyan)
                    }
                    IconButton(
                        onClick = { songToDelete = song }
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteForever,
                            contentDescription = "Delete Song",
                            tint = Color(0xFFEF4444)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageDashboardTab(viewModel: ZestViewModel) {
    val summary by viewModel.storageDashboardSummary.collectAsState()
    val isLoading by viewModel.isStorageLoading.collectAsState()
    var showCleanupConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.refreshStorageDashboard()
    }

    if (showCleanupConfirm) {
        AlertDialog(
            onDismissRequest = { showCleanupConfirm = false },
            title = { Text("Clean Up Orphaned Files", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Remove ${summary.orphanedFiles.size} unreferenced file(s) from Supabase Storage?\n\n" +
                    "Safety Guarantee: Files referenced by any song, retryable upload job, or user/artist profile are strictly protected and will never be deleted."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.cleanupOrphanedStorageFiles()
                        showCleanupConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ZestOrange)
                ) {
                    Text("Clean Up Safely", fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCleanupConfirm = false }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Cloud Storage Audit & Quota", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(
                        text = if (summary.isRemoteSynced) "Synced live with Supabase Storage buckets" else "Local audit (configure Supabase Anon Key for remote sync)",
                        fontSize = 11.sp,
                        color = if (summary.isRemoteSynced) NeonEmerald else ZestAmber
                    )
                }
                OutlinedButton(
                    onClick = { viewModel.refreshStorageDashboard() },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh Storage", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Audit", fontSize = 12.sp)
                    }
                }
            }
        }

        // Quota Overview Card
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Total Storage Used", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(
                            text = "${AudioStorageValidator.formatBytes(summary.totalStorageUsedBytes)} / ${AudioStorageValidator.formatBytes(summary.quotaBytes)}",
                            fontWeight = FontWeight.Bold,
                            color = ElectricCyan,
                            fontSize = 13.sp
                        )
                    }
                    LinearProgressIndicator(
                        progress = { summary.quotaUsageRatio },
                        color = if (summary.quotaUsageRatio > 0.85f) Color(0xFFEF4444) else ElectricCyan,
                        trackColor = MaterialTheme.colorScheme.background,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Available Quota: ${AudioStorageValidator.formatBytes(summary.availableQuotaBytes)}",
                            fontSize = 11.sp,
                            color = NeonEmerald
                        )
                        Text(
                            text = "Est. Monthly Cost: $%.2f (MK %,.0f)".format(summary.estimatedMonthlyCostUsd, summary.estimatedMonthlyCostMwk),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ZestGold
                        )
                    }
                }
            }
        }

        // Key Storage Metrics Grid
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StorageStatCard(
                    title = "Uploaded Songs",
                    value = "${summary.totalUploadedSongs}",
                    subtitle = "${summary.publishedSongsCount} Live • ${summary.pendingApprovalCount} Pending",
                    accent = ElectricCyan,
                    modifier = Modifier.weight(1f)
                )
                StorageStatCard(
                    title = "Failed Uploads",
                    value = "${summary.failedUploadsCount}",
                    subtitle = "Retry queue items",
                    accent = if (summary.failedUploadsCount > 0) Color(0xFFEF4444) else NeonEmerald,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StorageStatCard(
                    title = "Audio Storage",
                    value = AudioStorageValidator.formatBytes(summary.totalAudioStorageBytes),
                    subtitle = "music + private-uploads",
                    accent = ZestOrange,
                    modifier = Modifier.weight(1f)
                )
                StorageStatCard(
                    title = "Artwork Storage",
                    value = AudioStorageValidator.formatBytes(summary.totalArtworkStorageBytes),
                    subtitle = "Profiles: ${AudioStorageValidator.formatBytes(summary.totalProfileMediaBytes)}",
                    accent = ZestAmber,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 4 Buckets Health Status
        item {
            Text("Supabase Storage Buckets (4)", fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }

        items(summary.bucketStatuses, key = { it.bucketName }) { bucket ->
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(bucket.bucketName, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = if (bucket.isPublic) NeonEmerald.copy(alpha = 0.18f) else ZestAmber.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = if (bucket.isPublic) "PUBLIC" else "PRIVATE",
                                    color = if (bucket.isPublic) NeonEmerald else ZestAmber,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(bucket.statusNote, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        text = AudioStorageValidator.formatBytes(bucket.totalBytes),
                        fontWeight = FontWeight.Bold,
                        color = ElectricCyan,
                        fontSize = 13.sp
                    )
                }
            }
        }

        // Storage Usage Per Artist
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text("Storage Usage Per Artist (${summary.artistUsages.size})", fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }

        items(summary.artistUsages, key = { it.artistId }) { artistUsage ->
            Card(
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(artistUsage.artistName, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(
                            text = "${artistUsage.songCount} track(s) • Audio ${AudioStorageValidator.formatBytes(artistUsage.audioBytes)} • Art ${AudioStorageValidator.formatBytes(artistUsage.artworkBytes)}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = AudioStorageValidator.formatBytes(artistUsage.totalBytes),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = ElectricCyan
                        )
                        if (artistUsage.pendingApprovalCount > 0) {
                            Text(
                                text = "${artistUsage.pendingApprovalCount} pending",
                                fontSize = 10.sp,
                                color = ZestAmber,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Orphaned Files & Safe Cleanup
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Orphaned Storage Files (${summary.orphanedFiles.size})", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                if (summary.orphanedFiles.isNotEmpty()) {
                    Button(
                        onClick = { showCleanupConfirm = true },
                        colors = ButtonDefaults.buttonColors(containerColor = ZestOrange),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Clean Up Safely", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (summary.orphanedFiles.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = NeonEmerald.copy(alpha = 0.1f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Verified, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "No orphaned files detected. Every cloud storage object is safely linked to an active song, job, or profile.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        } else {
            items(summary.orphanedFiles, key = { it.fullKey }) { orphan ->
                Card(
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(orphan.objectPath, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            Text("Bucket: ${orphan.bucket}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(AudioStorageValidator.formatBytes(orphan.sizeBytes), fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZestOrange)
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageStatCard(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = accent)
            Text(subtitle, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun UserAccountsManagementTab(viewModel: ZestViewModel) {
    val artists by viewModel.artists.collectAsState()
    val adminUsers by viewModel.adminUsers.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    var accountToDelete by remember { mutableStateOf<Triple<String, String, String>?>(null) } // (id, name, desc)

    if (accountToDelete != null) {
        val (id, name, desc) = accountToDelete!!
        AlertDialog(
            onDismissRequest = { accountToDelete = null },
            title = { Text("Permanently Delete Account", fontWeight = FontWeight.Bold) },
            text = {
                Text("Are you sure you want to permanently delete the account for '$name' ($desc)?\n\nAll associated tracks, artist profiles, applications, and account data will be permanently erased from Zest Media Malawi.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.adminDeleteAccount(id, name)
                        accountToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                ) {
                    Text("Delete Account", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { accountToDelete = null }) { Text("Cancel") }
            }
        )
    }

    val allAccounts = remember(artists, adminUsers, currentUser) {
        val map = linkedMapOf<String, Triple<String, String, String>>()
        adminUsers.forEach { u ->
            map[u.id] = Triple(u.id, u.fullName.ifBlank { u.email }, "${u.email} • ${u.role.name}")
        }
        artists.forEach { a ->
            if (!map.containsKey(a.id)) {
                map[a.id] = Triple(a.id, a.artistName, "${a.followersCount} followers • ARTIST")
            }
        }
        if (currentUser != null && !map.containsKey(currentUser!!.id)) {
            map[currentUser!!.id] = Triple(currentUser!!.id, currentUser!!.fullName, "${currentUser!!.email} • ${currentUser!!.role}")
        }
        map.values.toList()
    }

    val filtered = remember(allAccounts, searchQuery) {
        if (searchQuery.isBlank()) allAccounts
        else allAccounts.filter { it.second.contains(searchQuery, ignoreCase = true) || it.third.contains(searchQuery, ignoreCase = true) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("User & Artist Account Moderation", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text("As Master Administrator, you have full control to permanently delete any user or artist account.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search by name, role, or email...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            )
        }

        items(filtered, key = { it.first }) { (id, name, desc) ->
            val isRootAdmin = id == "usr_admin_master" || name.contains("Chisomo", ignoreCase = true)
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Surface(shape = CircleShape, color = if (desc.contains("ARTIST")) ElectricCyan.copy(alpha = 0.2f) else ZestOrange.copy(alpha = 0.2f), modifier = Modifier.size(42.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(name.take(1).uppercase(), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                if (isRootAdmin) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(shape = RoundedCornerShape(4.dp), color = NeonEmerald.copy(alpha = 0.2f)) {
                                        Text("MASTER ADMIN", color = NeonEmerald, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                                    }
                                }
                            }
                            Text(desc, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    if (!isRootAdmin) {
                        IconButton(onClick = { accountToDelete = Triple(id, name, desc) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Account", tint = Color(0xFFEF4444))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistMonetizationManagementTab(viewModel: ZestViewModel) {
    val applications by viewModel.allMonetizationApplications.collectAsState()
    val artists by viewModel.artists.collectAsState()
    val approvedSongs by viewModel.approvedSongs.collectAsState()

    var rejectTargetApp by remember { mutableStateOf<MonetizationApplication?>(null) }
    var suspendTargetArtist by remember { mutableStateOf<String?>(null) }
    var rejectReason by remember { mutableStateOf("") }
    var suspendReason by remember { mutableStateOf("") }

    if (rejectTargetApp != null) {
        AlertDialog(
            onDismissRequest = { rejectTargetApp = null },
            title = { Text("Decline Monetization Application", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter reason for declining ${rejectTargetApp?.artistName}'s application:")
                    OutlinedTextField(
                        value = rejectReason,
                        onValueChange = { rejectReason = it },
                        placeholder = { Text("e.g. Streams require further audit verification") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.adminRejectMonetization(rejectTargetApp!!.id, rejectReason.ifBlank { "Eligibility criteria not fully met." })
                        rejectTargetApp = null
                        rejectReason = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                ) { Text("Confirm Decline") }
            },
            dismissButton = { TextButton(onClick = { rejectTargetApp = null }) { Text("Cancel") } }
        )
    }

    if (suspendTargetArtist != null) {
        AlertDialog(
            onDismissRequest = { suspendTargetArtist = null },
            title = { Text("Suspend Artist Monetization", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter reason for suspending monetization:")
                    OutlinedTextField(
                        value = suspendReason,
                        onValueChange = { suspendReason = it },
                        placeholder = { Text("e.g. Terms of service review") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.adminSuspendMonetization(suspendTargetArtist!!, suspendReason.ifBlank { "Administrative policy suspension." })
                        suspendTargetArtist = null
                        suspendReason = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                ) { Text("Suspend") }
            },
            dismissButton = { TextButton(onClick = { suspendTargetArtist = null }) { Text("Cancel") } }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Verified, contentDescription = null, tint = NeonEmerald)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Artist Monetization Governance", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Automatic Verification Criteria:\n" +
                        "• Minimum 20,000 genuine followers\n" +
                        "• Minimum 800,000 genuine total listeners (stream profile + plays)\n" +
                        "• Reaching criteria unlocks application only; Master Admin approval activates payout eligibility.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Summary Metric Tiles
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ZestOrange.copy(alpha = 0.15f),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Pending Review", fontSize = 11.sp, color = ZestOrange)
                        Text(
                            text = "${applications.count { it.status == MonetizationStatus.PENDING_REVIEW }}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = ZestOrange
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = NeonEmerald.copy(alpha = 0.15f),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Monetized Active", fontSize = 11.sp, color = NeonEmerald)
                        Text(
                            text = "${applications.count { it.status == MonetizationStatus.APPROVED }}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = NeonEmerald
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ElectricCyan.copy(alpha = 0.15f),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Total Applications", fontSize = 11.sp, color = ElectricCyan)
                        Text(
                            text = "${applications.size}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = ElectricCyan
                        )
                    }
                }
            }
        }

        item {
            Text("Submitted Creator Applications", fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }

        if (applications.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.HourglassEmpty, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(32.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("No monetization applications currently submitted.", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                        Text("When qualified artists with >=20,000 followers and >=800,000 listeners submit their application, they appear here for verification.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            items(applications, key = { it.id }) { app ->
                val followersOk = app.followersCount >= MIN_MONETIZATION_FOLLOWERS
                val listenersOk = app.totalListeners >= MIN_MONETIZATION_LISTENERS

                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(app.artistName, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text("${app.primaryGenre} • ${app.artistEmail}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = when (app.status) {
                                    MonetizationStatus.APPROVED -> NeonEmerald.copy(alpha = 0.2f)
                                    MonetizationStatus.PENDING_REVIEW -> ZestAmber.copy(alpha = 0.2f)
                                    MonetizationStatus.SUSPENDED -> Color(0xFFEF4444).copy(alpha = 0.2f)
                                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                                }
                            ) {
                                Text(
                                    text = app.status.label.uppercase(),
                                    color = when (app.status) {
                                        MonetizationStatus.APPROVED -> NeonEmerald
                                        MonetizationStatus.PENDING_REVIEW -> ZestAmber
                                        MonetizationStatus.SUSPENDED -> Color(0xFFEF4444)
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f))

                        // Stats check grid
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (followersOk) NeonEmerald.copy(alpha = 0.12f) else Color(0xFFEF4444).copy(alpha = 0.12f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text("Followers", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("%,d / 20k".format(app.followersCount), fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (followersOk) NeonEmerald else Color(0xFFEF4444))
                                    Text(if (followersOk) "Qualified" else "Ineligible", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = if (followersOk) NeonEmerald else Color(0xFFEF4444))
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (listenersOk) NeonEmerald.copy(alpha = 0.12f) else Color(0xFFEF4444).copy(alpha = 0.12f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text("Total Listeners", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("%,d / 800k".format(app.totalListeners), fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (listenersOk) NeonEmerald else Color(0xFFEF4444))
                                    Text(if (listenersOk) "Qualified" else "Ineligible", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = if (listenersOk) NeonEmerald else Color(0xFFEF4444))
                                }
                            }
                        }

                        Text("Disbursement: ${app.mobileMoneyProvider} (${app.contactPhone})", fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        if (app.nationalIdOrPassport.isNotBlank()) {
                            Text("National ID / Passport: ${app.nationalIdOrPassport}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        // Action buttons
                        if (app.status == MonetizationStatus.PENDING_REVIEW) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { viewModel.adminApproveMonetization(app.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Approve Monetization", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                                OutlinedButton(
                                    onClick = { rejectTargetApp = app },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(0.7f)
                                ) {
                                    Text("Decline", color = Color(0xFFEF4444), fontSize = 11.sp)
                                }
                            }
                        } else if (app.status == MonetizationStatus.APPROVED) {
                            Button(
                                onClick = { suspendTargetArtist = app.artistId },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444).copy(alpha = 0.2f)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Suspend Creator Monetization", color = Color(0xFFEF4444), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        } else if (app.status == MonetizationStatus.SUSPENDED) {
                            Button(
                                onClick = { viewModel.adminReactivateMonetization(app.artistId) },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Reactivate Monetization", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Section for All Artists Overview
        item {
            Spacer(modifier = Modifier.height(10.dp))
            Text("Malawian Artists Database Overview", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text("Live follower and stream metrics across all catalog artists.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        items(artists, key = { it.id }) { artist ->
            val artistSongs = approvedSongs.filter { it.artistId == artist.id }
            val streams = artistSongs.sumOf { it.playsCount }
            val totalListeners = streams + artist.monthlyListeners.toLong()
            val followersOk = artist.followersCount >= MIN_MONETIZATION_FOLLOWERS
            val listenersOk = totalListeners >= MIN_MONETIZATION_LISTENERS
            val eligible = followersOk && listenersOk

            Card(
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(artist.artistName, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            if (artist.verified) {
                                Spacer(modifier = Modifier.width(4.dp))
                                VerifiedBadge(isVerified = true, size = 14.dp)
                            }
                        }
                        Text(
                            "Followers: %,d (min 20k) • Listeners: %,d (min 800k)".format(artist.followersCount, totalListeners),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (eligible) NeonEmerald.copy(alpha = 0.2f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                    ) {
                        Text(
                            text = if (eligible) "QUALIFIED" else "IN PROGRESS",
                            color = if (eligible) NeonEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}


@Composable
private fun ArtistMessagingTab(viewModel: ZestViewModel) {
    val artists by viewModel.artists.collectAsState()
    val allMessages by viewModel.allMessagesForAdmin.collectAsState()
    val songs by viewModel.approvedSongs.collectAsState()

    var showSendDialog by remember { mutableStateOf(false) }
    var selectedArtistForCustom by remember { mutableStateOf(artists.firstOrNull()) }

    if (showSendDialog && selectedArtistForCustom != null) {
        var title by remember { mutableStateOf("") }
        var content by remember { mutableStateOf("") }
        var selectedCategory by remember { mutableStateOf(MessageCategory.EXECUTIVE) }
        var highlight by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showSendDialog = false },
            title = { Text("Send Note to ${selectedArtistForCustom!!.artistName}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Delivers directly to ${selectedArtistForCustom!!.artistName}'s private account. Other artists cannot see this information.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Message Subject") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = highlight,
                        onValueChange = { highlight = it },
                        label = { Text("Metric Highlight (e.g. +35% in Blantyre)") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("Personalized Message Body") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank() && content.isNotBlank()) {
                            viewModel.sendAdminMessageToArtist(
                                artistId = selectedArtistForCustom!!.id,
                                artistName = selectedArtistForCustom!!.artistName,
                                title = title.trim(),
                                content = content.trim(),
                                category = selectedCategory,
                                highlight = highlight.ifBlank { null }
                            )
                            showSendDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ZestOrange)
                ) {
                    Text("Send Message", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSendDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Explanatory Banner
        item {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Private Artist Insights & Messaging Engine",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        "Messages are strictly confidential between the Master Admin and each individual artist. Artist A can never see Artist B's statistics, royalties, or messages.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Action Button: Auto-generate based on live database
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = { viewModel.generateAutomatedMessagesForAllArtists() },
                    colors = ButtonDefaults.buttonColors(containerColor = ZestOrange),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Auto-Generate Personalized Messages for All Artists", fontWeight = FontWeight.Bold, color = Color.White)
                }
                Text(
                    "Generates distinct milestone, city surge, and growth reports based on actual track plays in the database.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Artist Directory & Direct Message Dispatch
        item {
            Text(
                "Malawian Artists Catalogue (${artists.size})",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        items(artists, key = { it.id }) { artist ->
            val artistSongs = songs.filter {
                it.artistId == artist.id || it.artistName.equals(artist.artistName, ignoreCase = true)
            }
            val totalPlays = artistSongs.sumOf { it.playsCount }

            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                artist.artistName,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            if (artist.verified) {
                                VerifiedBadge(isVerified = true, size = 14.dp)
                            }
                        }
                        Text(
                            "%,d Streams • Top City: %s • %,d Listeners".format(totalPlays, artist.topCity, artist.monthlyListeners),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Button(
                        onClick = {
                            selectedArtistForCustom = artist
                            showSendDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Send Note", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }

        // Dispatched Messages Audit Log
        item {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                "Dispatched Private Artist Messages (${allMessages.size})",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        items(allMessages, key = { it.id }) { msg ->
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = when (msg.category) {
                                MessageCategory.MILESTONE -> NeonEmerald.copy(alpha = 0.2f)
                                MessageCategory.CITY_TREND -> ElectricCyan.copy(alpha = 0.2f)
                                MessageCategory.GROWTH -> ZestOrange.copy(alpha = 0.2f)
                                MessageCategory.ADVISORY -> ZestGold.copy(alpha = 0.2f)
                                else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                            }
                        ) {
                            Text(
                                msg.category.name,
                                color = when (msg.category) {
                                    MessageCategory.MILESTONE -> NeonEmerald
                                    MessageCategory.CITY_TREND -> ElectricCyan
                                    MessageCategory.GROWTH -> ZestOrange
                                    MessageCategory.ADVISORY -> ZestGold
                                    else -> MaterialTheme.colorScheme.primary
                                },
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "To: ${msg.artistName}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            IconButton(onClick = { viewModel.deleteArtistMessage(msg.id) }) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = "Delete",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Text(
                        msg.title,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        msg.content,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (msg.metricHighlight != null) {
                            Text(
                                "Metric: ${msg.metricHighlight}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan
                            )
                        } else {
                            Spacer(modifier = Modifier.width(1.dp))
                        }
                        Text(
                            if (msg.isRead) "Read by artist" else "Unread",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (msg.isRead) NeonEmerald else ZestOrange
                        )
                    }
                }
            }
        }
    }
}

// ====================================================================
// TAB 0: AUTOMATED MOBILE MONEY PAYOUT MANAGEMENT (AIRTEL & MPAMBA)
// ====================================================================

@Composable
private fun MobileMoneyPayoutsTab(viewModel: ZestViewModel) {
    val requests by viewModel.allWithdrawalRequests.collectAsState()
    val payoutConfig by viewModel.payoutConfig.collectAsState()
    val payoutTransactions by viewModel.payoutTransactions.collectAsState()

    var selectedFilter by remember { mutableStateOf("ALL") }
    var requestToReject by remember { mutableStateOf<WithdrawalRequest?>(null) }
    var showRateDialog by remember { mutableStateOf(false) }

    if (requestToReject != null) {
        var rejectReason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { requestToReject = null },
            icon = { Icon(Icons.Default.Cancel, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(32.dp)) },
            title = { Text("Reject Withdrawal Request", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Rejecting will automatically restore MK %,.0f back to ${requestToReject?.artistName}'s available wallet balance.".format(requestToReject?.amount ?: 0.0), fontSize = 12.sp)
                    OutlinedTextField(
                        value = rejectReason,
                        onValueChange = { rejectReason = it },
                        label = { Text("Reason for Rejection") },
                        placeholder = { Text("e.g. Unverified mobile money name mismatch") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.adminRejectPayout(requestToReject!!.id, rejectReason)
                        requestToReject = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                ) {
                    Text("Confirm Rejection", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { requestToReject = null }) { Text("Cancel") }
            }
        )
    }

    if (showRateDialog) {
        var newRateText by remember { mutableStateOf(payoutConfig.royaltyRatePerStream.toString()) }
        AlertDialog(
            onDismissRequest = { showRateDialog = false },
            title = { Text("Configure Stream Royalty Rate", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Set the rate in Malawian Kwacha (MWK) awarded per verified playback stream across the platform.", fontSize = 12.sp)
                    OutlinedTextField(
                        value = newRateText,
                        onValueChange = { newRateText = it },
                        label = { Text("MWK per Stream (e.g. 3.50)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val rate = newRateText.toDoubleOrNull() ?: 3.50
                        viewModel.adminSetRoyaltyRate(rate)
                        showRateDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ZestOrange)
                ) {
                    Text("Save Rate", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRateDialog = false }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Payout Gateway Config Header Card
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Payments, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("PayChangu Mobile Money Payout Engine", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text("Automated Airtel Money & TNM Mpamba B2C Settlement", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { viewModel.navigateTo(Screen.PlatformRevenue) },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp).testTag("admin_tab_paychangu_withdraw")
                        ) {
                            Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Withdraw (PayChangu)", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = { viewModel.navigateTo(Screen.CreatorEarnings()) },
                            colors = ButtonDefaults.buttonColors(containerColor = ZestOrange),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                        ) {
                            Icon(Icons.Default.QueryStats, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Creator Earnings", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Gateway Environment Selector (Sandbox vs Production)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.background.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier.size(8.dp).clip(CircleShape).background(
                                            if (payoutConfig.gatewayMode == "PRODUCTION") NeonEmerald else ZestGold
                                        )
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (payoutConfig.gatewayMode == "PRODUCTION") "Gateway: PRODUCTION (Live B2C)" else "Gateway: SANDBOX (Certified Testnet)",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = if (payoutConfig.gatewayMode == "PRODUCTION") NeonEmerald else ZestGold
                                    )
                                }
                                Text(
                                    text = if (payoutConfig.gatewayMode == "PRODUCTION") "Connected to Live Malawian telecom disbursement switches." else "Testing mode active. Real 099/098/088 mobile format validation with isolated test ledger.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = payoutConfig.gatewayMode == "PRODUCTION",
                                onCheckedChange = { isProd ->
                                    viewModel.adminSetPayoutGatewayMode(if (isProd) "PRODUCTION" else "SANDBOX")
                                }
                            )
                        }
                    }

                    // Royalty Configuration Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Configured Royalty Rate:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("MK %.2f per valid stream".format(payoutConfig.royaltyRatePerStream), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = NeonEmerald)
                        }
                        OutlinedButton(
                            onClick = { showRateDialog = true },
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Adjust Rate", fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // Filter Chips Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val pendingCount = requests.count { it.status == WithdrawalStatus.PENDING }
                val completedCount = requests.count { it.status == WithdrawalStatus.COMPLETED }
                val failedCount = requests.count { it.status == WithdrawalStatus.FAILED }

                FilterChip(
                    selected = selectedFilter == "ALL",
                    onClick = { selectedFilter = "ALL" },
                    label = { Text("All (${requests.size})") }
                )
                FilterChip(
                    selected = selectedFilter == "PENDING",
                    onClick = { selectedFilter = "PENDING" },
                    label = { Text("Pending ($pendingCount)") },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = ZestOrange, selectedLabelColor = Color.White)
                )
                FilterChip(
                    selected = selectedFilter == "COMPLETED",
                    onClick = { selectedFilter = "COMPLETED" },
                    label = { Text("Paid ($completedCount)") },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NeonEmerald, selectedLabelColor = Color.Black)
                )
                FilterChip(
                    selected = selectedFilter == "FAILED",
                    onClick = { selectedFilter = "FAILED" },
                    label = { Text("Failed ($failedCount)") },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFFEF4444), selectedLabelColor = Color.White)
                )
            }
        }

        // Requests List
        val filteredRequests = when (selectedFilter) {
            "PENDING" -> requests.filter { it.status == WithdrawalStatus.PENDING }
            "COMPLETED" -> requests.filter { it.status == WithdrawalStatus.COMPLETED }
            "FAILED" -> requests.filter { it.status == WithdrawalStatus.FAILED }
            else -> requests
        }

        if (filteredRequests.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text("No withdrawal requests matching '$selectedFilter'.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            items(filteredRequests, key = { it.id }) { req ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(req.artistName, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text("Ref: ${req.referenceId} • ${req.requestedAt}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                "MK %,.0f".format(req.amount),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp,
                                color = NeonEmerald
                            )
                        }

                        // Method, Phone, and KYC Account Name
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.background.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = if (req.paymentMethod == PayoutMethod.AIRTEL_MONEY) Color(0xFFEF4444).copy(alpha = 0.2f) else ElectricCyan.copy(alpha = 0.2f)
                                    ) {
                                        Text(
                                            text = req.paymentMethod.title,
                                            color = if (req.paymentMethod == PayoutMethod.AIRTEL_MONEY) Color(0xFFEF4444) else ElectricCyan,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(req.phoneNumber, fontWeight = FontWeight.Medium, fontSize = 12.sp)
                                }
                                Text("KYC: ${req.accountHolderName}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        // Status and Action Controls
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = when (req.status) {
                                    WithdrawalStatus.COMPLETED -> NeonEmerald.copy(alpha = 0.2f)
                                    WithdrawalStatus.PENDING -> ZestOrange.copy(alpha = 0.2f)
                                    WithdrawalStatus.FAILED -> Color(0xFFEF4444).copy(alpha = 0.2f)
                                    WithdrawalStatus.REJECTED -> Color.Gray.copy(alpha = 0.2f)
                                    WithdrawalStatus.PROCESSING -> ElectricCyan.copy(alpha = 0.2f)
                                    else -> Color.DarkGray
                                }
                            ) {
                                Text(
                                    text = req.status.name,
                                    color = when (req.status) {
                                        WithdrawalStatus.COMPLETED -> NeonEmerald
                                        WithdrawalStatus.PENDING -> ZestOrange
                                        WithdrawalStatus.FAILED -> Color(0xFFEF4444)
                                        WithdrawalStatus.REJECTED -> Color.Gray
                                        WithdrawalStatus.PROCESSING -> ElectricCyan
                                        else -> Color.White
                                    },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }

                            if (req.status == WithdrawalStatus.PENDING) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { requestToReject = req },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text("Reject", color = Color(0xFFEF4444), fontSize = 11.sp)
                                    }
                                    Button(
                                        onClick = { viewModel.adminApprovePayout(req.id) },
                                        shape = RoundedCornerShape(8.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.Black)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Disburse", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    }
                                }
                            } else if (req.status == WithdrawalStatus.FAILED && req.retryEligible) {
                                Button(
                                    onClick = { viewModel.adminRetryPayout(req.id) },
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ZestOrange),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Retry Payout", fontSize = 11.sp)
                                }
                            }
                        }

                        if (!req.adminNotes.isNullOrBlank()) {
                            Text(req.adminNotes, fontSize = 11.sp, color = NeonEmerald)
                        }
                        if (!req.failureReason.isNullOrBlank()) {
                            Text("Error: ${req.failureReason}", fontSize = 11.sp, color = Color(0xFFEF4444))
                        }
                    }
                }
            }
        }

        // Payout Gateway Transactions Ledger
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Gateway Transactions Ledger (${payoutTransactions.size})", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    payoutTransactions.forEach { tx ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.background.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(tx.externalReference, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ElectricCyan)
                                    Text("MK %,.0f".format(tx.amount), fontWeight = FontWeight.Bold, fontSize = 12.sp, color = NeonEmerald)
                                }
                                Text("${tx.provider.title} [${tx.gatewayMode}] • ${tx.timestamp}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(tx.rawResponseSummary, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ====================================================================
// TAB 7: USER REPORTS & SUPPORT TICKET RESOLUTION
// ====================================================================

@Composable
private fun UserReportsTab(
    userReports: List<AdminReport>,
    onResolve: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    if (userReports.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("No user tickets or reports logged.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(userReports, key = { it.id }) { rep ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = if (rep.isResolved) NeonEmerald.copy(alpha = 0.2f) else Color(0xFFEF4444).copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = if (rep.isResolved) "RESOLVED" else "OPEN REPORT",
                                color = if (rep.isResolved) NeonEmerald else Color(0xFFEF4444),
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(rep.date, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Text(rep.reason, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    if (rep.details.isNotBlank()) {
                        Text(rep.details, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("From: ${rep.reporterName} (${rep.reporterEmail}) • Type: ${rep.reportType}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!rep.isResolved) {
                            Button(
                                onClick = { onResolve(rep.id) },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("Mark Resolved", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        IconButton(onClick = { onDelete(rep.id) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}


