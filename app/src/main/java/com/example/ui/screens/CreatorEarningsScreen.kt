package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AdminWithdrawalLogEntity
import com.example.data.local.CreatorFinancialRecordEntity
import com.example.data.model.Artist
import com.example.data.model.UserRole
import com.example.ui.theme.*
import com.example.viewmodel.Screen
import com.example.viewmodel.ZestViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatorEarningsScreen(
    viewModel: ZestViewModel,
    initialArtistId: String? = null,
    modifier: Modifier = Modifier
) {
    BackHandler {
        viewModel.navigateBack()
    }

    val currentUser by viewModel.currentUser.collectAsState()
    val isOwner = viewModel.isPlatformOwner(currentUser)
    val artists by viewModel.artists.collectAsState()
    val allRecords by viewModel.allFinancialRecords.collectAsState()
    val allWithdrawals by viewModel.allWithdrawalLogs.collectAsState()
    val monetizationList by viewModel.allArtistMonetizations.collectAsState()

    // Determine current viewed artist
    var selectedArtistId by remember(initialArtistId, currentUser, isOwner, artists) {
        mutableStateOf(
            initialArtistId
                ?: if (!isOwner) currentUser?.id ?: ""
                else artists.firstOrNull()?.id ?: currentUser?.id ?: ""
        )
    }

    val selectedArtist = remember(artists, selectedArtistId) {
        artists.find { it.id == selectedArtistId }
    }

    // Filter financial records and withdrawals strictly for selected artist
    val artistRecords = remember(allRecords, selectedArtistId, isOwner) {
        if (isOwner && selectedArtistId == "ALL") allRecords
        else allRecords.filter { it.artistId == selectedArtistId }
    }

    val artistWithdrawals = remember(allWithdrawals, selectedArtistId, isOwner) {
        if (isOwner && selectedArtistId == "ALL") {
            allWithdrawals
        } else {
            allWithdrawals.filter { it.artistId == selectedArtistId }
        }
    }

    val artistMonetization = remember(monetizationList, selectedArtistId) {
        monetizationList.find { it.artistId == selectedArtistId }
    }

    // Balances (zero-defaulted; never fake demo numbers)
    val availableBalance = artistMonetization?.availableBalanceMwk ?: 0.0
    val totalEarnings = artistMonetization?.totalEarningsMwk ?: 0.0
    val totalWithdrawn = artistMonetization?.totalWithdrawnMwk ?: 0.0
    val totalStreams = artistRecords.sumOf { it.streamsCount }

    var showWithdrawModal by remember { mutableStateOf(false) }
    var selectedBarIndex by remember { mutableStateOf<Int?>(null) }
    var timeFilter by remember { mutableStateOf("Weekly") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Creator Earnings & PayChangu",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = "PayChangu Withdrawal Section • Airtel & TNM Mpamba",
                            fontSize = 11.sp,
                            color = ZestCyan
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = { viewModel.navigateBack() },
                        modifier = Modifier.testTag("earnings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    Button(
                        onClick = { showWithdrawModal = true },
                        colors = ButtonDefaults.buttonColors(containerColor = ZestOrange),
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.padding(end = 8.dp).testTag("creator_paychangu_withdraw_btn")
                    ) {
                        Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isOwner) "PayChangu Disburse" else "PayChangu Withdraw", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        modifier = modifier.fillMaxSize()
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Admin Artist Selector Chips (if admin)
            if (isOwner && artists.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Select Creator to Inspect:",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                color = ZestGreen.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = "ADMIN ACTIVE",
                                    color = ZestGreen,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(artists) { artist ->
                                val isSelected = artist.id == selectedArtistId
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        selectedArtistId = artist.id
                                        selectedBarIndex = null
                                    },
                                    label = { Text(artist.artistName) },
                                    leadingIcon = {
                                        if (isSelected) {
                                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                                        }
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ZestOrange,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Creator Header Summary Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(ZestBluePrimary, ZestCyan)
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = (selectedArtist?.artistName ?: "A").take(1).uppercase(),
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 20.sp
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = selectedArtist?.artistName ?: "Creator Portfolio",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp
                                    )
                                    Text(
                                        text = "Monetized Partner • Malawi Royalties",
                                        fontSize = 11.sp,
                                        color = ZestCyan
                                    )
                                }
                            }

                            // Quick Time Filter
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(modifier = Modifier.padding(4.dp)) {
                                    listOf("Weekly", "Monthly").forEach { filter ->
                                        val active = timeFilter == filter
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (active) ZestOrange else Color.Transparent)
                                                .clickable { timeFilter = filter }
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = filter,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Large Available Balance Display
                        Text(
                            text = "Available Balance for Withdrawal",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "MK %,.2f".format(availableBalance),
                                fontSize = 30.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = ZestGreen
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "MWK",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Metric Grid
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MetricBox(
                                title = "Lifetime Gross",
                                value = "MK %,.0f".format(totalEarnings),
                                subtitle = "From all streams",
                                modifier = Modifier.weight(1f)
                            )
                            MetricBox(
                                title = "Total Withdrawn",
                                value = "MK %,.0f".format(totalWithdrawn),
                                subtitle = "Airtel & Mpamba",
                                modifier = Modifier.weight(1f)
                            )
                            MetricBox(
                                title = "Tracked Streams",
                                value = "%,d".format(totalStreams),
                                subtitle = "Room DB verified",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // ================================================================
            // INTERACTIVE REVENUE BAR CHART (COMPOSE CANVAS)
            // ================================================================
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Revenue & Stream Performance",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                                Text(
                                    text = "Tap any column for period breakdown",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = ZestCyan.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = "Rate: MK 350 / 1k",
                                    color = ZestCyan,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        // Selected Bar Tooltip
                        AnimatedVisibility(visible = selectedBarIndex != null) {
                            val idx = selectedBarIndex ?: 0
                            val record = artistRecords.getOrNull(idx)
                            if (record != null) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, ZestCyan),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = "${record.periodLabel} Period",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp
                                            )
                                            Text(
                                                text = "%,d verified streams".format(record.streamsCount),
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "MK %,.2f".format(record.netRoyaltyMwk),
                                                fontWeight = FontWeight.ExtraBold,
                                                color = ZestGreen,
                                                fontSize = 14.sp
                                            )
                                            Text(
                                                text = "Gross: MK %,.2f".format(record.grossEarningsMwk),
                                                fontSize = 10.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Custom Canvas Bar Chart
                        CreatorEarningsBarChart(
                            records = artistRecords,
                            selectedIndex = selectedBarIndex,
                            onSelectIndex = { selectedBarIndex = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Chart Legend
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(ZestCyan)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Net Creator Royalties (MWK)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                            Spacer(modifier = Modifier.width(16.dp))

                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(ZestOrange)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Active Selected", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // ================================================================
            // STREAM ACCELERATION TREND CHART (CANVAS CURVE)
            // ================================================================
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "Growth & Payout Readiness Curve",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "Cumulative royalty growth tracked continuously in Room DB",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        CreatorGrowthTrendChart(
                            records = artistRecords,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                        )
                    }
                }
            }

            // ================================================================
            // MOBILE MONEY WITHDRAWAL ACTION BANNER (AIRTEL & TNM MPAMBA)
            // ================================================================
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Malawi Mobile Money Payouts",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = "Instant disbursement directly to Airtel Money & TNM Mpamba",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Airtel Money Tag
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFE11900).copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, Color(0xFFE11900)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("Airtel Money", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFFE11900))
                                    Text("Prefixes: 099, 098", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }

                            // TNM Mpamba Tag
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF009639).copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, Color(0xFF009639)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("TNM Mpamba", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF009639))
                                    Text("Prefixes: 088, 031", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = { showWithdrawModal = true },
                            colors = ButtonDefaults.buttonColors(containerColor = ZestOrange),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("open_withdrawal_dialog_button")
                        ) {
                            Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isOwner) "Disburse Payout to Creator (Airtel / TNM)" else "Withdraw Available Funds to Mobile Money",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

            // ================================================================
            // ROOM-PERSISTED WITHDRAWAL HISTORY
            // ================================================================
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Disbursement History (${artistWithdrawals.size})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "Persistently recorded in Room database",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "ROOM DB PERSISTED",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = ZestCyan,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (artistWithdrawals.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No withdrawals processed yet for this creator.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            } else {
                items(artistWithdrawals) { log ->
                    WithdrawalLogItem(log = log)
                }
            }
        }
    }

    // ========================================================================
    // WITHDRAWAL DIALOG FOR AIRTEL MONEY & TNM MPAMBA
    // ========================================================================
    if (showWithdrawModal) {
        DisbursementModalDialog(
            artist = selectedArtist,
            availableBalance = availableBalance,
            isOwner = isOwner,
            onDismiss = { showWithdrawModal = false },
            onSubmit = { provider, phone, name, amount, notes ->
                viewModel.processAdminWithdrawal(
                    artistId = selectedArtist?.id ?: "a_01",
                    artistName = selectedArtist?.artistName ?: "Artist",
                    amountMwk = amount,
                    provider = provider,
                    phone = phone,
                    recipientName = name,
                    notes = notes
                ) { success, _ ->
                    if (success) {
                        showWithdrawModal = false
                    }
                }
            }
        )
    }
}

// ============================================================================
// METRIC BOX COMPONENT
// ============================================================================
@Composable
private fun MetricBox(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = title,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ============================================================================
// CUSTOM COMPOSE CANVAS BAR CHART
// ============================================================================
@Composable
fun CreatorEarningsBarChart(
    records: List<CreatorFinancialRecordEntity>,
    selectedIndex: Int?,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (records.isEmpty()) return

    val maxVal = remember(records) {
        (records.maxOfOrNull { it.netRoyaltyMwk } ?: 100000.0).coerceAtLeast(1000.0)
    }

    BoxWithConstraints(modifier = modifier) {
        val totalWidth = maxWidth
        val totalHeight = maxHeight

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(records) {
                    detectTapGestures { offset ->
                        val barSlotWidth = size.width / records.size
                        val index = (offset.x / barSlotWidth).toInt().coerceIn(0, records.size - 1)
                        onSelectIndex(index)
                    }
                }
        ) {
            val width = size.width
            val height = size.height
            val bottomPadding = 40f
            val topPadding = 20f
            val chartHeight = height - bottomPadding - topPadding
            val barCount = records.size
            val slotWidth = width / barCount
            val barWidth = (slotWidth * 0.55f).coerceAtMost(48f)

            // Draw horizontal subtle gridlines
            val gridSteps = 3
            for (i in 0..gridSteps) {
                val y = topPadding + chartHeight * (i.toFloat() / gridSteps)
                drawLine(
                    color = Color.Gray.copy(alpha = 0.15f),
                    start = Offset(0f, y),
                    end = Offset(width, y),
                    strokeWidth = 1f
                )
            }

            // Draw Bars
            records.forEachIndexed { i, item ->
                val fraction = (item.netRoyaltyMwk / maxVal).toFloat().coerceIn(0.05f, 1f)
                val barH = chartHeight * fraction
                val x = (i * slotWidth) + (slotWidth - barWidth) / 2f
                val y = topPadding + (chartHeight - barH)
                val isSelected = selectedIndex == i

                val brush = if (isSelected) {
                    Brush.verticalGradient(
                        colors = listOf(ZestOrange, Color(0xFFFF9E00)),
                        startY = y,
                        endY = y + barH
                    )
                } else {
                    Brush.verticalGradient(
                        colors = listOf(ZestCyan, ZestBluePrimary),
                        startY = y,
                        endY = y + barH
                    )
                }

                // Draw Bar
                drawRoundRect(
                    brush = brush,
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barH),
                    cornerRadius = CornerRadius(8f, 8f)
                )

                // Highlight selected ring
                if (isSelected) {
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(x - 2f, y - 2f),
                        size = Size(barWidth + 4f, barH + 4f),
                        cornerRadius = CornerRadius(10f, 10f),
                        style = Stroke(width = 2f)
                    )
                }
            }
        }

        // Period Labels Row at Bottom
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            records.forEachIndexed { idx, item ->
                val isSelected = selectedIndex == idx
                Text(
                    text = item.periodLabel,
                    fontSize = 11.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected) ZestOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

// ============================================================================
// CUSTOM COMPOSE CANVAS GROWTH TREND CHART
// ============================================================================
@Composable
fun CreatorGrowthTrendChart(
    records: List<CreatorFinancialRecordEntity>,
    modifier: Modifier = Modifier
) {
    if (records.isEmpty()) return

    val maxVal = remember(records) {
        (records.maxOfOrNull { it.streamsCount } ?: 50000L).coerceAtLeast(1000L).toFloat()
    }

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val bottomPadding = 20f
        val topPadding = 15f
        val chartHeight = height - bottomPadding - topPadding
        val n = records.size
        val stepX = width / (n - 1).coerceAtLeast(1)

        val points = records.mapIndexed { index, record ->
            val fraction = (record.streamsCount.toFloat() / maxVal).coerceIn(0.1f, 1f)
            val x = index * stepX
            val y = topPadding + (chartHeight * (1f - fraction))
            Offset(x, y)
        }

        // Fill area under line
        val fillPath = Path().apply {
            if (points.isNotEmpty()) {
                moveTo(points.first().x, height - bottomPadding)
                points.forEach { lineTo(it.x, it.y) }
                lineTo(points.last().x, height - bottomPadding)
                close()
            }
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(ZestCyan.copy(alpha = 0.35f), Color.Transparent),
                startY = topPadding,
                endY = height - bottomPadding
            ),
            style = Fill
        )

        // Stroke line
        val strokePath = Path().apply {
            if (points.isNotEmpty()) {
                moveTo(points.first().x, points.first().y)
                for (i in 1 until points.size) {
                    val p0 = points[i - 1]
                    val p1 = points[i]
                    val cx = (p0.x + p1.x) / 2f
                    cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                }
            }
        }

        drawPath(
            path = strokePath,
            color = ZestCyan,
            style = Stroke(width = 4f)
        )

        // Draw point dots
        points.forEach { pt ->
            drawCircle(
                color = Color.White,
                radius = 5f,
                center = pt
            )
            drawCircle(
                color = ZestCyan,
                radius = 3f,
                center = pt
            )
        }
    }
}

// ============================================================================
// WITHDRAWAL LOG ITEM COMPONENT
// ============================================================================
@Composable
fun WithdrawalLogItem(log: AdminWithdrawalLogEntity) {
    val isAirtel = log.provider.contains("Airtel", ignoreCase = true)
    val providerColor = if (isAirtel) Color(0xFFE11900) else Color(0xFF009639)
    val dateStr = remember(log.timestamp) {
        val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
        sdf.format(Date(log.timestamp))
    }

    Card(
        shape = RoundedCornerShape(14.dp),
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                // Provider Badge
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = providerColor.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, providerColor),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (isAirtel) "AM" else "TM",
                            color = providerColor,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = log.provider,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = ZestGreen.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = log.status,
                                color = ZestGreen,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Text(
                        text = "${log.recipientPhone} • ${log.recipientName}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text(
                        text = "Ref: ${log.transactionRef} • $dateStr",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "- MK %,.2f".format(log.amountMwk),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    color = providerColor
                )
                Text(
                    text = "Room Persisted",
                    fontSize = 9.sp,
                    color = ZestCyan
                )
            }
        }
    }
}

// ============================================================================
// WITHDRAWAL MODAL DIALOG (AIRTEL MONEY & TNM MPAMBA)
// ============================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisbursementModalDialog(
    artist: Artist?,
    availableBalance: Double,
    isOwner: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (provider: String, phone: String, name: String, amount: Double, notes: String) -> Unit
) {
    var selectedProvider by remember { mutableStateOf("Airtel Money") }
    var phoneNumber by remember { mutableStateOf(if (selectedProvider == "Airtel Money") "099" else "088") }
    var recipientName by remember { mutableStateOf(artist?.artistName ?: "") }
    var amountText by remember { mutableStateOf("50000") }
    var adminNotes by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val isAirtel = selectedProvider == "Airtel Money"
    val providerColor = if (isAirtel) Color(0xFFE11900) else Color(0xFF009639)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = if (isOwner) "PayChangu Disbursement to Creator" else "PayChangu Withdrawal (Airtel & Mpamba)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
                Text(
                    text = "Target: ${artist?.artistName ?: "Artist"} • Available: MK %,.2f".format(availableBalance),
                    fontSize = 11.sp,
                    color = ZestCyan
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Provider Selection Buttons
                Text("Select Mobile Money Gateway:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Airtel Option
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isAirtel) Color(0xFFE11900) else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, Color(0xFFE11900)),
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                selectedProvider = "Airtel Money"
                                if (!phoneNumber.startsWith("099") && !phoneNumber.startsWith("098")) {
                                    phoneNumber = "099"
                                }
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                "Airtel Money",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (isAirtel) Color.White else Color(0xFFE11900)
                            )
                            Text(
                                "099 / 098",
                                fontSize = 10.sp,
                                color = if (isAirtel) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // TNM Mpamba Option
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (!isAirtel) Color(0xFF009639) else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, Color(0xFF009639)),
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                selectedProvider = "TNM Mpamba"
                                if (!phoneNumber.startsWith("088") && !phoneNumber.startsWith("031")) {
                                    phoneNumber = "088"
                                }
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                "TNM Mpamba",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (!isAirtel) Color.White else Color(0xFF009639)
                            )
                            Text(
                                "088 / 031",
                                fontSize = 10.sp,
                                color = if (!isAirtel) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Phone Number Input
                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = {
                        phoneNumber = it
                        errorMessage = null
                    },
                    label = { Text("Malawian Mobile Money Phone Number") },
                    placeholder = { Text(if (isAirtel) "0991234567" else "0881234567") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Recipient Name
                OutlinedTextField(
                    value = recipientName,
                    onValueChange = { recipientName = it },
                    label = { Text("Registered Account Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Amount
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        errorMessage = null
                    },
                    label = { Text("Amount (MWK)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Quick Amount Chips
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val presets = listOf(10000.0, 25000.0, 50000.0, 100000.0, availableBalance)
                    items(presets) { p ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.clickable {
                                amountText = p.toLong().toString()
                            }
                        ) {
                            Text(
                                text = if (p == availableBalance) "Full Balance" else "MK %,.0f".format(p),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Notes
                OutlinedTextField(
                    value = adminNotes,
                    onValueChange = { adminNotes = it },
                    label = { Text("Audit / Memo Note (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    val cleanPhone = phoneNumber.trim().replace(" ", "").replace("-", "")

                    if (isAirtel && !cleanPhone.startsWith("099") && !cleanPhone.startsWith("098") &&
                        !cleanPhone.startsWith("+26599") && !cleanPhone.startsWith("+26598")
                    ) {
                        errorMessage = "Airtel Money numbers must begin with 099 or 098"
                        return@Button
                    }

                    if (!isAirtel && !cleanPhone.startsWith("088") && !cleanPhone.startsWith("031") &&
                        !cleanPhone.startsWith("+26588") && !cleanPhone.startsWith("+26531")
                    ) {
                        errorMessage = "TNM Mpamba numbers must begin with 088 or 031"
                        return@Button
                    }

                    if (amt <= 0) {
                        errorMessage = "Please enter a valid amount greater than 0"
                        return@Button
                    }

                    if (amt > availableBalance && availableBalance > 0) {
                        errorMessage = "Amount exceeds available balance (MK %,.2f)".format(availableBalance)
                        return@Button
                    }

                    onSubmit(selectedProvider, cleanPhone, recipientName, amt, adminNotes)
                },
                colors = ButtonDefaults.buttonColors(containerColor = providerColor)
            ) {
                Text("Confirm Payout", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
