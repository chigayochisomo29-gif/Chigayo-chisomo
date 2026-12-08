package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PayoutDestination
import com.example.data.model.PayoutStatus
import com.example.data.model.WithdrawalTransaction
import com.example.data.paychangu.PayChanguConfig
import com.example.ui.theme.*
import com.example.viewmodel.Screen
import com.example.viewmodel.ZestViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlatformRevenueScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    BackHandler {
        viewModel.navigateBack()
    }

    val currentUser by viewModel.currentUser.collectAsState()
    val isOwner = viewModel.isPlatformOwner(currentUser)
    val platformWallet by viewModel.platformWallet.collectAsState()
    val transactions by viewModel.withdrawalTransactions.collectAsState()
    val activeAds by viewModel.activeAds.collectAsState()

    var showWithdrawModal by remember { mutableStateOf(false) }
    var gatewayTestStatus by remember { mutableStateOf<String?>(null) }
    var isTestingGateway by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("PayChangu Withdrawals & Revenue", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("PayChangu Withdrawal Section • Master Admin Ledger", fontSize = 11.sp, color = ZestCyan)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { viewModel.navigateBack() }) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Surface(
                        color = NeonEmerald.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Surface(color = NeonEmerald, shape = CircleShape, modifier = Modifier.size(6.dp)) {}
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("MALAWIAN MWK", color = NeonEmerald, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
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
        if (!isOwner) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Access Denied: Only Master Platform Administrator (chigayochisomo29@gmail.com) can access Platform Revenue.",
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(24.dp)
                )
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("platform_revenue_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Main Revenue Balance Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, ZestOrange.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = ZestOrange.copy(alpha = 0.2f),
                                    shape = CircleShape,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.AccountBalanceWallet, null, tint = ZestOrange, modifier = Modifier.size(20.dp))
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("PayChangu Withdrawable Balance", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = "MK %,.2f".format(platformWallet.availableBalanceMwk),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 24.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            Button(
                                onClick = { showWithdrawModal = true },
                                colors = ButtonDefaults.buttonColors(containerColor = ZestOrange),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("paychangu_withdraw_btn")
                            ) {
                                Icon(Icons.Default.Send, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Withdraw", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Total Ad Revenue", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("MK %,.2f".format(platformWallet.totalRevenueMwk), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                            Column {
                                Text("Pending Ad Settlement", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("MK %,.2f".format(platformWallet.pendingBalanceMwk), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ZestAmber)
                            }
                            Column {
                                Text("Total Withdrawn", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("MK %,.2f".format(platformWallet.totalWithdrawnMwk), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = NeonEmerald)
                            }
                        }
                    }
                }
            }

            // PayChangu Live Gateway Status & Connection Check
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(
                        1.dp,
                        if (PayChanguConfig.isConfigured) ZestCyan.copy(alpha = 0.35f) else ZestAmber.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("paychangu_withdrawal_section")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("PayChangu Withdrawal Gateway", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(
                                    text = PayChanguConfig.environmentLabel,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (PayChanguConfig.isConfigured) NeonEmerald else ZestAmber
                                )
                            }
                            OutlinedButton(
                                enabled = !isTestingGateway,
                                onClick = {
                                    isTestingGateway = true
                                    gatewayTestStatus = "Connecting to api.paychangu.com..."
                                    viewModel.testPayChanguConnection { _, msg ->
                                        isTestingGateway = false
                                        gatewayTestStatus = msg
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("test_paychangu_btn")
                            ) {
                                Text(if (isTestingGateway) "Testing..." else "Test Connection", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = if (PayChanguConfig.isPublicKeyConfigured) "Public Key: Active" else "Public Key: Missing in Secrets",
                                fontSize = 11.sp,
                                color = if (PayChanguConfig.isPublicKeyConfigured) NeonEmerald else ZestAmber
                            )
                            Text(
                                text = if (PayChanguConfig.isServerSecretConfigured) "Backend Secret: Active" else "Backend Secret: Edge Function Managed",
                                fontSize = 11.sp,
                                color = if (PayChanguConfig.isServerSecretConfigured) NeonEmerald else ZestCyan
                            )
                        }

                        if (gatewayTestStatus != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = gatewayTestStatus!!,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Advertising Metrics Card
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Advertising Performance", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Surface(
                                color = ZestCyan.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    "Google AdMob & Direct Sponsors",
                                    color = ZestCyan,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("%,d".format(platformWallet.totalImpressions), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = ZestCyan)
                                Text("Verified Impressions", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("%,d".format(platformWallet.totalClicks), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = NeonEmerald)
                                Text("Valid Clicks", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                val ctr = if (platformWallet.totalImpressions > 0) (platformWallet.totalClicks.toDouble() / platformWallet.totalImpressions.toDouble()) * 100.0 else 0.0
                                Text("%.2f%%".format(ctr), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = ZestOrange)
                                Text("Click-Through Rate", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            // Active Ad Campaigns
            item {
                Text("Active Campaigns & Revenue Rates", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }

            items(activeAds) { campaign ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(campaign.title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Surface(
                                color = if (campaign.isTestMode) ZestAmber.copy(alpha = 0.2f) else NeonEmerald.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    if (campaign.isTestMode) "SANDBOX / TEST" else "PRODUCTION LIVE",
                                    color = if (campaign.isTestMode) ZestAmber else NeonEmerald,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Text(campaign.description, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("CPM: MK %,.2f".format(campaign.cpmMwk), fontSize = 11.sp, color = ZestCyan)
                            Text("CPC: MK %,.2f".format(campaign.cpcMwk), fontSize = 11.sp, color = NeonEmerald)
                            Text("Earned: MK %,.2f".format(campaign.totalSpentMwk), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Withdrawal History & Transaction Ledger
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Mobile Money Withdrawal Ledger", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("Immutable Audit Log", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            if (transactions.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No platform withdrawals yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                items(transactions) { tx ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = tx.provider.displayName,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            color = when (tx.status) {
                                                PayoutStatus.SUCCESSFUL -> NeonEmerald.copy(alpha = 0.2f)
                                                PayoutStatus.PROCESSING -> ZestOrange.copy(alpha = 0.2f)
                                                PayoutStatus.FAILED -> Color(0xFFEF4444).copy(alpha = 0.2f)
                                                else -> MaterialTheme.colorScheme.outlineVariant
                                            },
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(
                                                text = tx.status.label.uppercase(),
                                                color = when (tx.status) {
                                                    PayoutStatus.SUCCESSFUL -> NeonEmerald
                                                    PayoutStatus.PROCESSING -> ZestOrange
                                                    PayoutStatus.FAILED -> Color(0xFFEF4444)
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                },
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = "To: ${tx.phoneNumber} • Ref: ${tx.providerRef}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    val dateStr = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(tx.createdAt))
                                    Text(
                                        text = "$dateStr • Fee: MK %,.2f".format(tx.feeMwk),
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "-MK %,.2f".format(tx.amountMwk),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.sp,
                                        color = if (tx.status == PayoutStatus.SUCCESSFUL) NeonEmerald else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Net: MK %,.2f".format(tx.netAmountMwk),
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (isOwner && tx.status == PayoutStatus.PROCESSING) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            viewModel.verifyAndSettlePayChanguPayout(tx)
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ZestCyan),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .padding(end = 8.dp)
                                            .testTag("verify_paychangu_tx_${tx.id}")
                                    ) {
                                        Text("Check PayChangu", fontSize = 11.sp)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            viewModel.settlePayout(tx.id, isApproved = false, adminNote = "Rejected by Master Admin")
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFEF4444)),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.padding(end = 8.dp)
                                    ) {
                                        Text("Reject", fontSize = 11.sp)
                                    }
                                    Button(
                                        onClick = {
                                            viewModel.settlePayout(tx.id, isApproved = true, adminNote = "Disbursed via ${tx.provider.displayName} API Gateway")
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Default.CheckCircle, null, modifier = Modifier.size(14.dp), tint = Color.Black)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Verify & Disburse", fontSize = 11.sp, color = Color.Black, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showWithdrawModal) {
        MobileMoneyWithdrawDialog(
            walletType = "PLATFORM",
            availableBalanceMwk = platformWallet.availableBalanceMwk,
            onDismiss = { showWithdrawModal = false },
            onConfirmWithdraw = { provider, phone, amount ->
                viewModel.withdrawToMobileMoney(
                    walletType = "PLATFORM",
                    provider = provider,
                    phoneNumber = phone,
                    amountMwk = amount,
                    onSuccess = {
                        showWithdrawModal = false
                    }
                )
            }
        )
    }
}

/**
 * Genuine Mobile Money Withdrawal Modal supporting Airtel Money and TNM Mpamba with live fee calculation.
 */
@Composable
fun MobileMoneyWithdrawDialog(
    walletType: String,
    availableBalanceMwk: Double,
    onDismiss: () -> Unit,
    onConfirmWithdraw: (provider: PayoutDestination, phone: String, amount: Double) -> Unit
) {
    var selectedProvider by remember { mutableStateOf(PayoutDestination.AIRTEL_MONEY) }
    var phoneNumber by remember { mutableStateOf(if (selectedProvider == PayoutDestination.AIRTEL_MONEY) "0990832409" else "0888817296") }
    var amountInput by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val amount = amountInput.toDoubleOrNull() ?: 0.0
    val fee = if (amount > 0) (amount * 0.015).coerceIn(50.0, 1500.0) else 0.0
    val netAmount = (amount - fee).coerceAtLeast(0.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = ZestOrange.copy(alpha = 0.2f),
                    shape = CircleShape,
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Payments, null, tint = ZestOrange, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text("PayChangu Withdrawal", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("Available to Withdraw", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("MK %,.2f".format(availableBalanceMwk), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = NeonEmerald)
                    }
                }

                Text("Select Mobile Money Network", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = if (selectedProvider == PayoutDestination.AIRTEL_MONEY) Color(0xFFEF4444).copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, if (selectedProvider == PayoutDestination.AIRTEL_MONEY) Color(0xFFEF4444) else Color.Transparent),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                selectedProvider = PayoutDestination.AIRTEL_MONEY
                                phoneNumber = "0990832409"
                            }
                    ) {
                        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Airtel Money", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFFEF4444))
                            Text("099 / 098", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    Surface(
                        color = if (selectedProvider == PayoutDestination.TNM_MPAMBA) ElectricCyan.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, if (selectedProvider == PayoutDestination.TNM_MPAMBA) ElectricCyan else Color.Transparent),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                selectedProvider = PayoutDestination.TNM_MPAMBA
                                phoneNumber = "0888817296"
                            }
                    ) {
                        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("TNM Mpamba", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ElectricCyan)
                            Text("088 / 031", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = { phoneNumber = it },
                    label = { Text("${selectedProvider.displayName} Number") },
                    placeholder = { Text(if (selectedProvider == PayoutDestination.AIRTEL_MONEY) "099XXXXXXX" else "088XXXXXXX") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        validationError = null
                    },
                    label = { Text("Amount (MWK)") },
                    placeholder = { Text("e.g. 50000") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (amount > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Transaction Fee (1.5%):", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("MK %,.2f".format(fee), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Net Payout Amount:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("MK %,.2f".format(netAmount), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = NeonEmerald)
                            }
                        }
                    }
                }

                if (validationError != null) {
                    Text(validationError!!, color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                }

                Surface(
                    color = ZestAmber.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Security, null, tint = ZestAmber, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "Secured with unique transaction references, duplicate protection, and automatic wallet reconciliation.",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (amount < 500) {
                        validationError = "Minimum withdrawal is MK 500"
                        return@Button
                    }
                    if (amount > availableBalanceMwk) {
                        validationError = "Amount exceeds available balance (MK %,.2f)".format(availableBalanceMwk)
                        return@Button
                    }
                    val clean = phoneNumber.replace(" ", "").trim()
                    if (!selectedProvider.prefixes.any { clean.startsWith(it) }) {
                        validationError = "Number must start with ${selectedProvider.prefixes.joinToString(" or ")}"
                        return@Button
                    }
                    onConfirmWithdraw(selectedProvider, clean, amount)
                },
                colors = ButtonDefaults.buttonColors(containerColor = ZestOrange)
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
