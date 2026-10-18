package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.BorderStroke
import com.example.data.model.AdminUser
import com.example.data.model.NewsArticle
import com.example.data.model.UserRole
import com.example.data.model.VerificationRequest
import com.example.data.model.VerificationStatus
import com.example.data.supabase.SupabaseConfig
import com.example.ui.components.CoverArtwork
import com.example.ui.components.GlassBox
import com.example.ui.theme.*
import com.example.viewmodel.Screen
import com.example.viewmodel.ZestViewModel

@Composable
fun AdminDashboardScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    BackHandler {
        viewModel.navigateBack()
    }

    val currentUser by viewModel.currentUser.collectAsState()
    val adminSongs by viewModel.adminSongs.collectAsState()
    val adminStats by viewModel.adminStats.collectAsState()
    val adminUsers by viewModel.adminUsers.collectAsState()
    val playlists by viewModel.userPlaylists.collectAsState()
    val newsArticles by viewModel.newsArticles.collectAsState()
    val isSupabaseConfigured by viewModel.isSupabaseConfigured.collectAsState()

    val verificationRequests by viewModel.verificationRequests.collectAsState()
    val pendingVerifications = verificationRequests.count { it.status == VerificationStatus.PENDING }

    var selectedAdminTab by remember { mutableIntStateOf(0) }
    val pendingCount = adminSongs.count { !it.approved }
    val adminTabs = listOf(
        "Supabase & Control",
        "News & Updates",
        "Users & Accounts",
        if (pendingVerifications > 0) "Badges & Proofs ($pendingVerifications)" else "Badges & Proofs",
        if (pendingCount > 0) "Music & Approvals ($pendingCount)" else "Music & Approvals"
    )

    val isOwner = viewModel.isPlatformOwner(currentUser)

    // Supabase Connection Control State
    var supabaseUrlInput by remember { mutableStateOf(SupabaseConfig.supabaseUrl) }
    var supabaseAnonKeyInput by remember { mutableStateOf(SupabaseConfig.supabaseAnonKey) }
    var showAnonKey by remember { mutableStateOf(false) }
    var isTestingConnection by remember { mutableStateOf(false) }
    var connectionTestStatus by remember { mutableStateOf<String?>(null) }
    var connectionTestSuccess by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(isSupabaseConfigured) {
        supabaseUrlInput = SupabaseConfig.supabaseUrl
        supabaseAnonKeyInput = SupabaseConfig.supabaseAnonKey
    }

    // Add News Article Dialog State
    var showAddNewsDialog by remember { mutableStateOf(false) }
    var newArticleTitle by remember { mutableStateOf("") }
    var newArticleCategory by remember { mutableStateOf("Malawi Music") }
    var newArticleSummary by remember { mutableStateOf("") }
    var newArticleContent by remember { mutableStateOf("") }

    // Broadcast Announcement Dialog State
    var showBroadcastDialog by remember { mutableStateOf(false) }
    var broadcastTitle by remember { mutableStateOf("") }
    var broadcastMessage by remember { mutableStateOf("") }

    // User Delete Confirmation State
    var userToDelete by remember { mutableStateOf<AdminUser?>(null) }

    // Read News Article Dialog State
    var viewingArticle by remember { mutableStateOf<NewsArticle?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF160E2A),
                        ZestNavySurface,
                        ZestNavyDark
                    )
                )
            )
            .statusBarsPadding()
            .testTag("admin_dashboard_screen")
    ) {
        // App bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = { viewModel.navigateBack() }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = ZestWhite
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AdminPanelSettings,
                        contentDescription = null,
                        tint = ZestCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Master Admin Panel",
                        color = ZestWhite,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                }
                Text(
                    text = "Single Platform Owner: ${SupabaseConfig.PLATFORM_OWNER_EMAIL}",
                    color = ZestCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            IconButton(onClick = { viewModel.navigateTo(Screen.Settings) }) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Settings",
                    tint = ZestTextSecondary
                )
            }
        }

        if (!isOwner) {
            // Strict Authorization Barrier
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                GlassBox(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            color = Color(0xFFEF4444).copy(alpha = 0.2f),
                            shape = CircleShape,
                            modifier = Modifier.size(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Security,
                                    contentDescription = "Security Alert",
                                    tint = Color(0xFFEF4444),
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = "Access Restricted",
                            color = ZestWhite,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 20.sp
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "This master control panel is strictly restricted to the platform owner account:\n${SupabaseConfig.PLATFORM_OWNER_EMAIL}",
                            color = ZestTextSecondary,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        Button(
                            onClick = { viewModel.navigateTo(Screen.Home) },
                            colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Default.Home, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Return to Home", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            // Admin Tabs
            ScrollableTabRow(
                selectedTabIndex = selectedAdminTab,
                containerColor = Color.Transparent,
                contentColor = ZestCyan,
                edgePadding = 16.dp,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedAdminTab]),
                        color = ZestCyan
                    )
                },
                divider = {}
            ) {
                adminTabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedAdminTab == idx,
                        onClick = { selectedAdminTab = idx },
                        text = {
                            Text(
                                text = title,
                                color = if (selectedAdminTab == idx) ZestCyan else ZestTextSecondary,
                                fontWeight = if (selectedAdminTab == idx) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 13.sp
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedAdminTab) {
                    0 -> { // TAB 0: Supabase & System Control
                        item {
                            // Supabase Connection Control Hub
                            GlassBox(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.CloudSync,
                                                contentDescription = null,
                                                tint = ZestCyan,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Supabase Live Connection",
                                                color = ZestWhite,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp
                                            )
                                        }

                                        Surface(
                                            color = if (isSupabaseConfigured) Color(0xFF065F46) else Color(0xFF7F1D1D),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isSupabaseConfigured) Color(0xFF10B981) else Color(0xFFEF4444))
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = if (isSupabaseConfigured) "LIVE CONNECTED" else "UNCONFIGURED",
                                                    color = if (isSupabaseConfigured) Color(0xFF34D399) else Color(0xFFFCA5A5),
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    Text(
                                        text = "Control your cloud database URL and public anon key in real time. Changes are immediately saved and applied across the entire app.",
                                        color = ZestTextSecondary,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp
                                    )

                                    Spacer(modifier = Modifier.height(14.dp))

                                    OutlinedTextField(
                                        value = supabaseUrlInput,
                                        onValueChange = { supabaseUrlInput = it },
                                        label = { Text("Supabase Project URL") },
                                        placeholder = { Text("https://xyzcompany.supabase.co") },
                                        singleLine = true,
                                        leadingIcon = { Icon(Icons.Default.Link, null, tint = ZestCyan) },
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = ZestCyan,
                                            unfocusedBorderColor = ZestBorderGlass,
                                            focusedTextColor = ZestTextPrimary,
                                            unfocusedTextColor = ZestTextPrimary
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Spacer(modifier = Modifier.height(10.dp))

                                    OutlinedTextField(
                                        value = supabaseAnonKeyInput,
                                        onValueChange = { supabaseAnonKeyInput = it },
                                        label = { Text("Supabase Anon API Key") },
                                        placeholder = { Text("eyJhbGciOiJIUzI1NiIsInR5cCI6...") },
                                        singleLine = true,
                                        leadingIcon = { Icon(Icons.Default.VpnKey, null, tint = ZestCyan) },
                                        trailingIcon = {
                                            IconButton(onClick = { showAnonKey = !showAnonKey }) {
                                                Icon(
                                                    imageVector = if (showAnonKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                    contentDescription = null,
                                                    tint = ZestTextSecondary
                                                )
                                            }
                                        },
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = ZestCyan,
                                            unfocusedBorderColor = ZestBorderGlass,
                                            focusedTextColor = ZestTextPrimary,
                                            unfocusedTextColor = ZestTextPrimary
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    if (connectionTestStatus != null) {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Surface(
                                            color = if (connectionTestSuccess == true) Color(0xFF065F46).copy(alpha = 0.5f) else Color(0xFF7F1D1D).copy(alpha = 0.5f),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = if (connectionTestSuccess == true) Icons.Default.CheckCircle else Icons.Default.Error,
                                                    contentDescription = null,
                                                    tint = if (connectionTestSuccess == true) Color(0xFF34D399) else Color(0xFFEF4444),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = connectionTestStatus ?: "",
                                                    color = ZestWhite,
                                                    fontSize = 11.sp
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(14.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                viewModel.updateSupabaseConfig(supabaseUrlInput, supabaseAnonKeyInput)
                                                connectionTestStatus = null
                                                connectionTestSuccess = null
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1.2f).height(42.dp)
                                        ) {
                                            Icon(Icons.Default.Save, null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Save & Apply", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                isTestingConnection = true
                                                viewModel.testSupabaseConnection { success, message ->
                                                    isTestingConnection = false
                                                    connectionTestSuccess = success
                                                    connectionTestStatus = message
                                                }
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, ZestBorderGlass),
                                            modifier = Modifier.weight(1f).height(42.dp)
                                        ) {
                                            if (isTestingConnection) {
                                                CircularProgressIndicator(
                                                    color = ZestCyan,
                                                    strokeWidth = 2.dp,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            } else {
                                                Icon(Icons.Default.NetworkCheck, null, tint = ZestCyan, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Ping Test", color = ZestCyan, fontSize = 12.sp)
                                            }
                                        }

                                        IconButton(
                                            onClick = { viewModel.refreshCatalog() },
                                            modifier = Modifier.size(42.dp)
                                        ) {
                                            Icon(Icons.Default.Refresh, contentDescription = "Sync Catalog", tint = ZestCyan)
                                        }
                                    }
                                }
                            }
                        }

                        // Live Platform Stats
                        item {
                            GlassBox(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = "Platform Growth & Metrics",
                                        color = ZestWhite,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    MetricRow(label = "Total Music Listeners", value = "${adminStats.totalUsers.formatNumber()}")
                                    MetricRow(label = "Registered Malawian Artists", value = "${adminStats.totalArtists}")
                                    MetricRow(label = "Catalogue Tracks", value = "${adminStats.totalSongs}")
                                    MetricRow(label = "Total Platform Streams", value = "${adminStats.totalStreams.formatNumber()} plays")
                                    MetricRow(label = "Platform Owner Email", value = SupabaseConfig.PLATFORM_OWNER_EMAIL)
                                }
                            }
                        }
                    }

                    1 -> { // TAB 1: News & Updates Management
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Music News & Announcements",
                                        color = ZestWhite,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                    Text(
                                        text = "${newsArticles.size} published stories across Malawi",
                                        color = ZestTextSecondary,
                                        fontSize = 12.sp
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { showAddNewsDialog = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = ZestGreen),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        modifier = Modifier.height(36.dp)
                                    ) {
                                        Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Add News", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }

                                    OutlinedButton(
                                        onClick = { showBroadcastDialog = true },
                                        shape = RoundedCornerShape(10.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, ZestCyan),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.height(36.dp)
                                    ) {
                                        Icon(Icons.Default.Campaign, null, tint = ZestCyan, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Broadcast", color = ZestCyan, fontSize = 11.sp)
                                    }
                                }
                            }
                        }

                        if (newsArticles.isEmpty()) {
                            item {
                                GlassBox(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(Icons.Default.Article, null, tint = ZestCyan, modifier = Modifier.size(40.dp))
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text("No news published yet", color = ZestWhite, fontWeight = FontWeight.Bold)
                                        Text("Tap 'Add News' to publish an article for all Malawian listeners.", color = ZestTextSecondary, fontSize = 12.sp)
                                    }
                                }
                            }
                        } else {
                            items(newsArticles) { article ->
                                GlassBox(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                color = ZestCyan.copy(alpha = 0.15f),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = article.category.uppercase(),
                                                    color = ZestCyan,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }

                                            Text(article.date, color = ZestTextTertiary, fontSize = 11.sp)
                                        }

                                        Spacer(modifier = Modifier.height(8.dp))

                                        Text(
                                            text = article.title,
                                            color = ZestWhite,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            lineHeight = 19.sp
                                        )

                                        Spacer(modifier = Modifier.height(4.dp))

                                        Text(
                                            text = article.summary,
                                            color = ZestTextSecondary,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )

                                        Spacer(modifier = Modifier.height(10.dp))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "By ${article.author}",
                                                color = ZestTextTertiary,
                                                fontSize = 11.sp
                                            )

                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                TextButton(
                                                    onClick = { viewingArticle = article },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                                ) {
                                                    Text("Read Full", color = ZestCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                }

                                                IconButton(
                                                    onClick = { viewModel.deleteNewsArticle(article.id) },
                                                    modifier = Modifier.size(30.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.DeleteOutline,
                                                        contentDescription = "Delete",
                                                        tint = Color(0xFFEF4444),
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> { // TAB 2: Users & Accounts Management
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "User Accounts (${adminUsers.size})",
                                        color = ZestWhite,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                    Text(
                                        text = "Suspend or permanently delete user/artist accounts",
                                        color = ZestTextSecondary,
                                        fontSize = 12.sp
                                    )
                                }

                                Surface(
                                    color = ZestGreen.copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "SINGLE OWNER",
                                        color = ZestGreen,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        items(adminUsers) { user ->
                            val isMasterOwner = user.role == UserRole.ADMIN || SupabaseConfig.isOwnerEmail(user.email)

                            GlassBox(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            color = when {
                                                isMasterOwner -> Color(0xFFDC2626).copy(alpha = 0.25f)
                                                user.role == UserRole.ARTIST -> ZestCyan.copy(alpha = 0.2f)
                                                else -> ZestBluePrimary.copy(alpha = 0.2f)
                                            },
                                            shape = CircleShape,
                                            modifier = Modifier.size(42.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = user.fullName.take(1).uppercase(),
                                                    color = when {
                                                        isMasterOwner -> Color(0xFFF87171)
                                                        user.role == UserRole.ARTIST -> ZestCyan
                                                        else -> ZestWhite
                                                    },
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 16.sp
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(12.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = user.fullName,
                                                    color = ZestWhite,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Surface(
                                                    color = when {
                                                        isMasterOwner -> Color(0xFFDC2626).copy(alpha = 0.25f)
                                                        user.role == UserRole.ARTIST -> ZestCyan.copy(alpha = 0.2f)
                                                        else -> ZestNavySurfaceCard
                                                    },
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = if (isMasterOwner) "MASTER ADMIN" else user.role.name,
                                                        color = if (isMasterOwner) Color(0xFFF87171) else if (user.role == UserRole.ARTIST) ZestCyan else ZestTextSecondary,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(user.email, color = ZestTextSecondary, fontSize = 12.sp)

                                            if (user.isSuspended) {
                                                Text(
                                                    text = "⚠️ Account currently suspended",
                                                    color = Color(0xFFEF4444),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Joined: ${user.joinedDate}",
                                            color = ZestTextTertiary,
                                            fontSize = 11.sp
                                        )

                                        if (isMasterOwner) {
                                            Surface(
                                                color = ZestGreen.copy(alpha = 0.15f),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = "IMMUTABLE MASTER ACCOUNT",
                                                    color = ZestGreen,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        } else {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Button(
                                                    onClick = { viewModel.toggleUserSuspension(user.id) },
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = if (user.isSuspended) ZestGreen.copy(alpha = 0.2f) else Color(0xFFEF4444).copy(alpha = 0.2f),
                                                        contentColor = if (user.isSuspended) ZestGreen else Color(0xFFF87171)
                                                    ),
                                                    shape = RoundedCornerShape(8.dp),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                                    modifier = Modifier.height(32.dp)
                                                ) {
                                                    Text(if (user.isSuspended) "Reinstate" else "Suspend", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                }

                                                Button(
                                                    onClick = { userToDelete = user },
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = Color(0xFFDC2626),
                                                        contentColor = ZestWhite
                                                    ),
                                                    shape = RoundedCornerShape(8.dp),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                                    modifier = Modifier.height(32.dp)
                                                ) {
                                                    Icon(Icons.Default.Delete, null, modifier = Modifier.size(13.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Delete", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    3 -> { // TAB 3: Badges & Payment Proofs
                        item {
                            GlassBox(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Verified,
                                                contentDescription = null,
                                                tint = ZestCyan,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Blue Verification Subscriptions",
                                                color = ZestWhite,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp
                                            )
                                        }

                                        Surface(
                                            color = ZestCyan.copy(alpha = 0.15f),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = "FEE: MK 3,000",
                                                color = ZestCyan,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Artists must subscribe to get the blue verification badge (MK 3,000). The master admin account has a free official badge. Verify the payment on your TNM Mpamba (0888817296) or Airtel Money (0990832409) and tap Approve to grant the blue badge.",
                                        color = ZestTextSecondary,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp
                                    )

                                    Spacer(modifier = Modifier.height(12.dp))

                                    // Metrics Row
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            color = ZestNavySurfaceElevated,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Text("Total Proofs", color = ZestTextTertiary, fontSize = 10.sp)
                                                Text("${verificationRequests.size}", color = ZestWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                            }
                                        }

                                        Surface(
                                            color = if (pendingVerifications > 0) Color(0xFFD97706).copy(alpha = 0.25f) else ZestNavySurfaceElevated,
                                            shape = RoundedCornerShape(10.dp),
                                            border = if (pendingVerifications > 0) BorderStroke(1.dp, Color(0xFFD97706)) else null,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Text("Pending Review", color = if (pendingVerifications > 0) Color(0xFFFBBF24) else ZestTextTertiary, fontSize = 10.sp)
                                                Text("$pendingVerifications", color = if (pendingVerifications > 0) Color(0xFFFBBF24) else ZestWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                            }
                                        }

                                        Surface(
                                            color = ZestNavySurfaceElevated,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            val approvedCount = verificationRequests.count { it.status == VerificationStatus.APPROVED }
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Text("Revenue", color = ZestTextTertiary, fontSize = 10.sp)
                                                Text("MK ${(approvedCount * 3000)}", color = ZestGreen, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Proof Items
                        if (verificationRequests.isEmpty()) {
                            item {
                                GlassBox(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(Icons.Default.Verified, null, tint = ZestCyan, modifier = Modifier.size(36.dp))
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text("No verification requests submitted yet.", color = ZestWhite, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        } else {
                            items(verificationRequests) { req ->
                                GlassBox(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        text = req.artistName,
                                                        color = ZestWhite,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 15.sp
                                                    )
                                                    if (req.status == VerificationStatus.APPROVED) {
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Icon(Icons.Default.Verified, contentDescription = "Verified", tint = ZestCyan, modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                                Text(text = req.email, color = ZestTextSecondary, fontSize = 12.sp)
                                            }

                                            Surface(
                                                color = when (req.status) {
                                                    VerificationStatus.PENDING -> Color(0xFFD97706).copy(alpha = 0.25f)
                                                    VerificationStatus.APPROVED -> Color(0xFF059669).copy(alpha = 0.25f)
                                                    VerificationStatus.REJECTED -> Color(0xFFDC2626).copy(alpha = 0.25f)
                                                },
                                                shape = RoundedCornerShape(8.dp),
                                                border = BorderStroke(
                                                    1.dp,
                                                    when (req.status) {
                                                        VerificationStatus.PENDING -> Color(0xFFD97706)
                                                        VerificationStatus.APPROVED -> Color(0xFF059669)
                                                        VerificationStatus.REJECTED -> Color(0xFFDC2626)
                                                    }
                                                )
                                            ) {
                                                Text(
                                                    text = when (req.status) {
                                                        VerificationStatus.PENDING -> "PENDING APPROVAL"
                                                        VerificationStatus.APPROVED -> "✓ APPROVED"
                                                        VerificationStatus.REJECTED -> "REJECTED"
                                                    },
                                                    color = when (req.status) {
                                                        VerificationStatus.PENDING -> Color(0xFFFBBF24)
                                                        VerificationStatus.APPROVED -> Color(0xFF34D399)
                                                        VerificationStatus.REJECTED -> Color(0xFFF87171)
                                                    },
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(10.dp))

                                        // Payment Details Box
                                        Surface(
                                            color = ZestNavySurfaceElevated,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text("Fee Paid:", color = ZestTextTertiary, fontSize = 11.sp)
                                                    Text("MK ${req.amountKwk}", color = ZestGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                }
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text("Method:", color = ZestTextTertiary, fontSize = 11.sp)
                                                    Text(req.paymentMethod, color = ZestWhite, fontWeight = FontWeight.Medium, fontSize = 11.sp)
                                                }
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text("Sender Phone:", color = ZestTextTertiary, fontSize = 11.sp)
                                                    Text(req.senderPhone, color = ZestCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                }
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text("Sender Name:", color = ZestTextTertiary, fontSize = 11.sp)
                                                    Text(req.senderName, color = ZestWhite, fontSize = 11.sp)
                                                }
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text("SMS Transaction Ref:", color = ZestTextTertiary, fontSize = 11.sp)
                                                    Surface(
                                                        color = ZestNavyDark,
                                                        shape = RoundedCornerShape(6.dp)
                                                    ) {
                                                        Text(
                                                            text = req.transactionRef,
                                                            color = ZestAmber,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 12.sp,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                                if (req.proofNote.isNotBlank()) {
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text("Notes: ${req.proofNote}", color = ZestTextSecondary, fontSize = 11.sp)
                                                }
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text("Submitted: ${req.submittedAt}", color = ZestTextTertiary, fontSize = 10.sp)
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(10.dp))

                                        // Actions Row
                                        if (req.status == VerificationStatus.PENDING) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.End
                                            ) {
                                                OutlinedButton(
                                                    onClick = { viewModel.rejectVerificationRequest(req.id) },
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier.height(34.dp)
                                                ) {
                                                    Icon(Icons.Default.Close, null, tint = Color(0xFFEF4444), modifier = Modifier.size(14.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Reject", color = Color(0xFFEF4444), fontSize = 12.sp)
                                                }

                                                Spacer(modifier = Modifier.width(8.dp))

                                                Button(
                                                    onClick = { viewModel.approveVerificationRequest(req.id) },
                                                    colors = ButtonDefaults.buttonColors(containerColor = ZestGreen),
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier.height(34.dp)
                                                ) {
                                                    Icon(Icons.Default.Check, null, tint = ZestWhite, modifier = Modifier.size(14.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Approve & Grant Blue Badge", color = ZestWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        } else if (req.status == VerificationStatus.APPROVED) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(Icons.Default.Verified, null, tint = ZestCyan, modifier = Modifier.size(14.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Blue Badge is live for this artist", color = ZestCyan, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                                }

                                                TextButton(
                                                    onClick = { viewModel.rejectVerificationRequest(req.id, "Badge revoked by Admin") },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                                ) {
                                                    Text("Revoke", color = Color(0xFFEF4444), fontSize = 11.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    4 -> { // TAB 4: Music & Approvals
                        val pending = adminSongs.filter { !it.approved }
                        item {
                            Text(
                                text = "Pending Song Submissions (${pending.size})",
                                color = ZestWhite,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        }

                        if (pending.isEmpty()) {
                            item {
                                GlassBox(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(Icons.Default.CheckCircle, null, tint = ZestGreen, modifier = Modifier.size(36.dp))
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text("All artist submissions reviewed!", color = ZestWhite, fontWeight = FontWeight.Bold)
                                        Text("No pending tracks awaiting approval.", color = ZestTextSecondary, fontSize = 12.sp)
                                    }
                                }
                            }
                        } else {
                            items(pending) { song ->
                                GlassBox(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            CoverArtwork(coverUrl = song.coverUrl, title = song.title, modifier = Modifier.size(44.dp))
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(song.title, color = ZestWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                                Text("${song.artistName} • ${song.genre}", color = ZestBlueLighter, fontSize = 12.sp)
                                            }
                                            IconButton(onClick = { viewModel.playSong(song) }) {
                                                Icon(Icons.Default.PlayArrow, contentDescription = "Preview", tint = ZestCyan)
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(8.dp))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            TextButton(onClick = { viewModel.rejectOrDeleteSong(song.id) }) {
                                                Text("Reject", color = Color(0xFFEF4444), fontSize = 12.sp)
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Button(
                                                onClick = { viewModel.approveSong(song.id) },
                                                colors = ButtonDefaults.buttonColors(containerColor = ZestGreen),
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp),
                                                modifier = Modifier.height(32.dp)
                                            ) {
                                                Text("Approve", color = ZestWhite, fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Approved Catalogue (${adminSongs.filter { it.approved }.size} Tracks)",
                                color = ZestWhite,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        }

                        items(adminSongs.filter { it.approved }) { song ->
                            GlassBox(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CoverArtwork(coverUrl = song.coverUrl, title = song.title, modifier = Modifier.size(40.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(song.title, color = ZestWhite, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                        Text("${song.artistName} • ${song.genre}", color = ZestTextSecondary, fontSize = 11.sp)
                                    }
                                    IconButton(
                                        onClick = { viewModel.toggleFeatureSong(song.id, song.isFeatured) }
                                    ) {
                                        Icon(
                                            imageVector = if (song.isFeatured) Icons.Default.Star else Icons.Default.StarBorder,
                                            contentDescription = "Feature",
                                            tint = if (song.isFeatured) ZestAmber else ZestTextSecondary
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.rejectOrDeleteSong(song.id) }
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Track", tint = Color(0xFFEF4444), modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(100.dp))
                }
            }
        }
    }

    // Add News Dialog
    if (showAddNewsDialog) {
        AlertDialog(
            onDismissRequest = { showAddNewsDialog = false },
            title = { Text("Publish Malawi Music News", color = ZestWhite, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Add an article to be featured on the Zest Media Home Feed:", color = ZestTextSecondary, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = newArticleTitle,
                        onValueChange = { newArticleTitle = it },
                        label = { Text("Headline / Title") },
                        placeholder = { Text("Gwamba Drops New Album...") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ZestCyan,
                            unfocusedBorderColor = ZestBorderGlass,
                            focusedTextColor = ZestTextPrimary,
                            unfocusedTextColor = ZestTextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = newArticleCategory,
                        onValueChange = { newArticleCategory = it },
                        label = { Text("Category / Tag") },
                        placeholder = { Text("Malawi Music, Events, Albums") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ZestCyan,
                            unfocusedBorderColor = ZestBorderGlass,
                            focusedTextColor = ZestTextPrimary,
                            unfocusedTextColor = ZestTextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = newArticleSummary,
                        onValueChange = { newArticleSummary = it },
                        label = { Text("Short Summary") },
                        placeholder = { Text("Brief 1-line overview") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ZestCyan,
                            unfocusedBorderColor = ZestBorderGlass,
                            focusedTextColor = ZestTextPrimary,
                            unfocusedTextColor = ZestTextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = newArticleContent,
                        onValueChange = { newArticleContent = it },
                        label = { Text("Full Article Content") },
                        minLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ZestCyan,
                            unfocusedBorderColor = ZestBorderGlass,
                            focusedTextColor = ZestTextPrimary,
                            unfocusedTextColor = ZestTextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addNewsArticle(newArticleTitle, newArticleSummary, newArticleContent, newArticleCategory)
                        showAddNewsDialog = false
                        newArticleTitle = ""
                        newArticleSummary = ""
                        newArticleContent = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ZestGreen)
                ) {
                    Text("Publish Article", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddNewsDialog = false }) {
                    Text("Cancel", color = ZestWhite)
                }
            },
            containerColor = ZestNavySurfaceCard
        )
    }

    // Broadcast Announcement Dialog
    if (showBroadcastDialog) {
        AlertDialog(
            onDismissRequest = { showBroadcastDialog = false },
            title = { Text("Global Platform Broadcast", color = ZestWhite, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Broadcast an instant announcement to all Malawian music listeners and artists:", color = ZestTextSecondary, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = broadcastTitle,
                        onValueChange = { broadcastTitle = it },
                        label = { Text("Announcement Title") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ZestCyan,
                            unfocusedBorderColor = ZestBorderGlass,
                            focusedTextColor = ZestTextPrimary,
                            unfocusedTextColor = ZestTextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = broadcastMessage,
                        onValueChange = { broadcastMessage = it },
                        label = { Text("Message Body") },
                        minLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ZestCyan,
                            unfocusedBorderColor = ZestBorderGlass,
                            focusedTextColor = ZestTextPrimary,
                            unfocusedTextColor = ZestTextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.sendPlatformBroadcast(broadcastTitle, broadcastMessage)
                        showBroadcastDialog = false
                        broadcastTitle = ""
                        broadcastMessage = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary)
                ) {
                    Text("Broadcast Now", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBroadcastDialog = false }) {
                    Text("Cancel", color = ZestWhite)
                }
            },
            containerColor = ZestNavySurfaceCard
        )
    }

    // Delete User Confirmation Dialog
    if (userToDelete != null) {
        AlertDialog(
            onDismissRequest = { userToDelete = null },
            icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(32.dp)) },
            title = { Text("Permanently Delete Account?", color = ZestWhite, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        text = "Are you sure you want to delete the account for '${userToDelete?.fullName}' (${userToDelete?.email})?",
                        color = ZestTextPrimary,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "This action will immediately revoke access and permanently remove their user data from the platform and Supabase database.",
                        color = Color(0xFFFCA5A5),
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        userToDelete?.let { viewModel.deleteUserAsAdmin(it.id) }
                        userToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) {
                    Text("Delete Account", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { userToDelete = null }) {
                    Text("Cancel", color = ZestWhite)
                }
            },
            containerColor = ZestNavySurfaceCard
        )
    }

    // View Full Article Dialog
    if (viewingArticle != null) {
        AlertDialog(
            onDismissRequest = { viewingArticle = null },
            title = {
                Column {
                    Surface(
                        color = ZestCyan.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = viewingArticle?.category ?: "NEWS",
                            color = ZestCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(viewingArticle?.title ?: "", color = ZestWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            },
            text = {
                Column {
                    Text("By ${viewingArticle?.author} • ${viewingArticle?.date}", color = ZestTextTertiary, fontSize = 11.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = viewingArticle?.content ?: "",
                        color = ZestTextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewingArticle = null },
                    colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary)
                ) {
                    Text("Close")
                }
            },
            containerColor = ZestNavySurfaceCard
        )
    }
}

@Composable
fun MetricRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = ZestTextSecondary, fontSize = 13.sp)
        Text(value, color = ZestCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

private fun Int.formatNumber(): String {
    return if (this >= 1000) String.format("%,d", this) else this.toString()
}

private fun Long.formatNumber(): String {
    return if (this >= 1000) String.format("%,d", this) else this.toString()
}
