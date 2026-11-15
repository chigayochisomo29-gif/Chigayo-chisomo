package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.PayoutDestination
import com.example.data.model.SleepTimerDuration
import com.example.data.model.User
import com.example.data.paychangu.PayChanguConfig
import com.example.ui.theme.*
import com.example.viewmodel.ZestViewModel

@Composable
fun GlassBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background == ZestBlack || MaterialTheme.colorScheme.background == ZestNavyDark
    val bg = if (isDark) ZestCharcoalCard else ZestLightSurfaceCard
    val borderCol = if (isDark) ZestBorderSubtle else ZestLightBorder.copy(alpha = 0.7f)

    Box(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(BorderStroke(0.8.dp, borderCol), shape),
        content = content
    )
}

@Composable
fun CoverArtwork(
    title: String,
    modifier: Modifier = Modifier,
    coverUrl: String? = null,
    size: Dp = 48.dp,
    cornerRadius: Dp = 8.dp
) {
    val char = title.take(1).uppercase().ifBlank { "Z" }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.linearGradient(
                    listOf(ZestBlueDeep, ZestCharcoalElevated, ZestBluePrimary.copy(alpha = 0.65f))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.GraphicEq,
                contentDescription = null,
                tint = ZestBluePrimary.copy(alpha = 0.85f),
                modifier = Modifier.size((size.value * 0.28f).coerceIn(12f, 44f).dp)
            )
            if (size >= 40.dp) {
                Text(
                    text = char,
                    color = ZestWhite.copy(alpha = 0.9f),
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.24f).coerceIn(10f, 34f).sp
                )
            }
        }
        if (!coverUrl.isNullOrBlank()) {
            AsyncImage(
                model = coverUrl,
                contentDescription = "$title artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun ArtistAvatar(
    name: String,
    avatarUrl: String? = null,
    size: Dp = 56.dp,
    modifier: Modifier = Modifier,
    borderColor: Color = ZestBorderSubtle
) {
    val initial = name.take(1).uppercase().ifBlank { "A" }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(ZestBlueDeep, ZestBluePrimary)
                )
            )
            .border(BorderStroke(1.dp, borderColor), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            color = ZestWhite,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.38f).coerceIn(12f, 36f).sp
        )
        if (!avatarUrl.isNullOrBlank()) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = "$name profile picture",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * Clickable verification badge with dialog
 */
@Composable
fun VerifiedBadge(
    isVerified: Boolean,
    modifier: Modifier = Modifier,
    isOwner: Boolean = false,
    artistName: String = "",
    viewModel: ZestViewModel? = null,
    size: Dp = 16.dp,
    onClick: (() -> Unit)? = null
) {
    var showDialog by remember { mutableStateOf(false) }

    val tint = when {
        isOwner -> ZestCyan
        isVerified -> ZestBluePrimary
        else -> ZestTextTertiary
    }

    val icon = when {
        isOwner -> Icons.Default.AdminPanelSettings
        isVerified -> Icons.Default.Verified
        else -> Icons.Default.VerifiedUser
    }

    IconButton(
        onClick = {
            if (onClick != null) {
                onClick()
            } else if (viewModel != null) {
                showDialog = true
            }
        },
        modifier = modifier.size(size + 8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = if (isOwner) "Master Admin Badge" else if (isVerified) "Verified Blue Badge" else "Get Verified Badge",
            tint = tint,
            modifier = Modifier.size(size)
        )
    }

    if (showDialog && viewModel != null) {
        if (isOwner) {
            AlertDialog(
                onDismissRequest = { showDialog = false },
                icon = { Icon(Icons.Default.AdminPanelSettings, null, tint = Color(0xFFEF4444), modifier = Modifier.size(32.dp)) },
                title = { Text("Master Admin Verification", fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        "This account has a free official verification badge as the Master Platform Owner of Zest Media.",
                        fontSize = 13.sp
                    )
                },
                confirmButton = {
                    TextButton(onClick = { showDialog = false }) { Text("OK") }
                }
            )
        } else if (isVerified) {
            AlertDialog(
                onDismissRequest = { showDialog = false },
                icon = { Icon(Icons.Default.Verified, null, tint = ZestCyan, modifier = Modifier.size(32.dp)) },
                title = { Text("Verified Malawian Artist", fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        "This artist ($artistName) is officially verified on Zest Media with a verified blue badge.",
                        fontSize = 13.sp
                    )
                },
                confirmButton = {
                    TextButton(onClick = { showDialog = false }) { Text("Close") }
                }
            )
        } else {
            VerificationSubscriptionDialog(
                viewModel = viewModel,
                onDismiss = { showDialog = false }
            )
        }
    }
}

/**
 * Verification subscription modal with PayChangu instant Mobile Money / Checkout + manual transfer fallback
 */
@Composable
fun VerificationSubscriptionDialog(
    viewModel: ZestViewModel,
    onDismiss: () -> Unit,
    purpose: String = "VERIFICATION_BADGE",
    amountMwk: Int = 3000,
    dialogTitle: String = "Get Blue Verification Badge",
    subtitleText: String = "Pay instantly via PayChangu (Airtel Money, TNM Mpamba, or Card) or submit manual proof.",
    verifyButtonLabel: String = "Verify Payment & Activate Badge"
) {
    val user by viewModel.currentUser.collectAsState()
    VerificationSubscriptionDialog(
        user = user,
        onDismiss = onDismiss,
        onSubmitProof = { method, phone, name, ref, note ->
            viewModel.submitVerificationRequest(method, phone, name, ref, note)
            onDismiss()
        },
        viewModel = viewModel,
        purpose = purpose,
        amountMwk = amountMwk,
        dialogTitle = dialogTitle,
        subtitleText = subtitleText,
        verifyButtonLabel = verifyButtonLabel
    )
}

@Composable
fun VerificationSubscriptionDialog(
    user: User? = null,
    onDismiss: () -> Unit,
    onSubmitProof: (paymentMethod: String, senderPhone: String, senderName: String, transactionRef: String, proofNote: String) -> Unit,
    viewModel: ZestViewModel? = null,
    purpose: String = "VERIFICATION_BADGE",
    amountMwk: Int = 3000,
    dialogTitle: String = "Get Blue Verification Badge",
    subtitleText: String = "Pay instantly via PayChangu (Airtel Money, TNM Mpamba, or Card) or submit manual proof.",
    verifyButtonLabel: String = "Verify Payment & Activate Badge"
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var paymentTab by remember { mutableStateOf(if (viewModel != null) 0 else 1) } // 0 = PayChangu, 1 = Manual Proof

    // PayChangu state
    var directProvider by remember { mutableStateOf(PayoutDestination.AIRTEL_MONEY) }
    var payChanguMobile by remember { mutableStateOf("") }
    var activePayChanguRef by remember { mutableStateOf<String?>(null) }
    var activeRefIsDirect by remember { mutableStateOf(false) }
    var payChanguStatusMessage by remember { mutableStateOf<String?>(null) }
    var isPayChanguBusy by remember { mutableStateOf(false) }

    // Manual proof fallback state
    var selectedMethod by remember { mutableStateOf("TNM Mpamba (0888817296)") }
    var senderPhone by remember { mutableStateOf("") }
    var senderName by remember { mutableStateOf(user?.fullName ?: "") }
    var transactionRef by remember { mutableStateOf("") }
    var proofNote by remember { mutableStateOf("") }

    val formattedAmount = remember(amountMwk) { "MK %,d".format(amountMwk) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Verified, null, tint = ZestCyan)
                Spacer(modifier = Modifier.width(8.dp))
                Text(dialogTitle, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Surface(
                    color = ZestCyan.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Subscription Fee:", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            Text(formattedAmount, color = ZestGreen, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            subtitleText,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (viewModel != null && purpose == "VERIFICATION_BADGE") {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = paymentTab == 0,
                            onClick = { paymentTab = 0 },
                            label = { Text("PayChangu Instant", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tab_paychangu_instant")
                        )
                        FilterChip(
                            selected = paymentTab == 1,
                            onClick = { paymentTab = 1 },
                            label = { Text("Manual Reference", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tab_manual_proof")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (paymentTab == 0 && viewModel != null) {
                    Surface(
                        color = if (PayChanguConfig.isConfigured) NeonEmerald.copy(alpha = 0.12f) else ZestAmber.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = PayChanguConfig.environmentLabel,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (PayChanguConfig.isConfigured) NeonEmerald else ZestAmber
                            )
                            Text(
                                text = "$formattedAmount MWK",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = ZestCyan
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text("1. Direct Mobile Money Push", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = if (directProvider == PayoutDestination.AIRTEL_MONEY) Color(0xFFEF4444).copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, if (directProvider == PayoutDestination.AIRTEL_MONEY) Color(0xFFEF4444) else Color.Transparent),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { directProvider = PayoutDestination.AIRTEL_MONEY }
                        ) {
                            Text(
                                text = "Airtel Money",
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = Color(0xFFEF4444),
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp)
                            )
                        }
                        Surface(
                            color = if (directProvider == PayoutDestination.TNM_MPAMBA) ElectricCyan.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, if (directProvider == PayoutDestination.TNM_MPAMBA) ElectricCyan else Color.Transparent),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { directProvider = PayoutDestination.TNM_MPAMBA }
                        ) {
                            Text(
                                text = "TNM Mpamba",
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = ElectricCyan,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedTextField(
                        value = payChanguMobile,
                        onValueChange = { payChanguMobile = it },
                        label = { Text("${directProvider.displayName} Phone", fontSize = 11.sp) },
                        placeholder = {
                            Text(if (directProvider == PayoutDestination.AIRTEL_MONEY) "099XXXXXXX" else "088XXXXXXX")
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Button(
                        enabled = !isPayChanguBusy && payChanguMobile.isNotBlank(),
                        onClick = {
                            isPayChanguBusy = true
                            payChanguStatusMessage = "Sending PayChangu Mobile Money prompt..."
                            viewModel.initiatePayChanguDirectVerificationCharge(
                                purpose = purpose,
                                provider = directProvider,
                                mobile = payChanguMobile
                            ) { ok, chargeId, msg ->
                                isPayChanguBusy = false
                                payChanguStatusMessage = msg
                                if (ok && !chargeId.isNullOrBlank()) {
                                    activePayChanguRef = chargeId
                                    activeRefIsDirect = true
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("paychangu_direct_charge_btn")
                    ) {
                        Text("Send $formattedAmount Mobile Prompt", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Spacer(modifier = Modifier.height(10.dp))

                    Text("2. Hosted PayChangu Checkout (Card / Bank / Wallet)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedButton(
                        enabled = !isPayChanguBusy,
                        onClick = {
                            isPayChanguBusy = true
                            payChanguStatusMessage = "Creating PayChangu checkout session..."
                            viewModel.startPayChanguVerificationCheckout(purpose = purpose) { ok, checkoutUrl, refOrErr ->
                                isPayChanguBusy = false
                                if (ok && !checkoutUrl.isNullOrBlank()) {
                                    activePayChanguRef = refOrErr
                                    activeRefIsDirect = false
                                    payChanguStatusMessage = "Checkout ready ($refOrErr). Complete payment in browser, then tap Verify Payment."
                                    runCatching {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(checkoutUrl))
                                        context.startActivity(intent)
                                    }.onFailure {
                                        payChanguStatusMessage = "Open checkout URL: $checkoutUrl"
                                    }
                                } else {
                                    payChanguStatusMessage = refOrErr ?: "Checkout initialization failed."
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("paychangu_checkout_btn")
                    ) {
                        Icon(Icons.Default.OpenInBrowser, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pay $formattedAmount via PayChangu Checkout", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    if (!activePayChanguRef.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "Transaction Ref: $activePayChanguRef",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = ZestCyan
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Button(
                                    enabled = !isPayChanguBusy,
                                    onClick = {
                                        val ref = activePayChanguRef ?: return@Button
                                        isPayChanguBusy = true
                                        payChanguStatusMessage = "Verifying with PayChangu..."
                                        viewModel.verifyPayChanguVerificationPayment(
                                            purpose = purpose,
                                            referenceId = ref,
                                            isDirectCharge = activeRefIsDirect,
                                            paymentMethodLabel = if (activeRefIsDirect) directProvider.displayName else "PayChangu Checkout",
                                            senderPhone = payChanguMobile
                                        ) { verified, msg ->
                                            isPayChanguBusy = false
                                            payChanguStatusMessage = msg
                                            if (verified) onDismiss()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("paychangu_verify_btn")
                                ) {
                                    Text(verifyButtonLabel, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    if (payChanguStatusMessage != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = payChanguStatusMessage!!,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    // Payment Wallet 1: TNM Mpamba
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedMethod = "TNM Mpamba (0888817296)" }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("TNM Mpamba", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZestAmber)
                                Text("0888817296", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            Button(
                                onClick = {
                                    clipboard.setText(AnnotatedString("0888817296"))
                                    viewModel?.showToast("Copied 0888817296 to clipboard")
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text("Copy", fontSize = 10.sp)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Payment Wallet 2: Airtel Money
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedMethod = "Airtel Money (0990832409)" }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Airtel Money", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFFEF4444))
                                Text("0990832409", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            Button(
                                onClick = {
                                    clipboard.setText(AnnotatedString("0990832409"))
                                    viewModel?.showToast("Copied 0990832409 to clipboard")
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text("Copy", fontSize = 10.sp)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Submit Payment Proof:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedTextField(
                        value = senderPhone,
                        onValueChange = { senderPhone = it },
                        label = { Text("Your Phone (Sent From)", fontSize = 11.sp) },
                        placeholder = { Text("e.g. 0888123456") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedTextField(
                        value = transactionRef,
                        onValueChange = { transactionRef = it },
                        label = { Text("SMS Transaction Reference / ID", fontSize = 11.sp) },
                        placeholder = { Text("e.g. MP260819114 or AM260481928") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedTextField(
                        value = senderName,
                        onValueChange = { senderName = it },
                        label = { Text("Sender Name / Artist Name", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            if (paymentTab == 1 || viewModel == null) {
                Button(
                    onClick = {
                        if (senderPhone.isNotBlank() && transactionRef.isNotBlank()) {
                            onSubmitProof(selectedMethod, senderPhone, senderName, transactionRef, proofNote)
                        } else {
                            viewModel?.showToast("Please provide sender phone and transaction reference")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary)
                ) {
                    Text("Submit Payment Proof", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

/**
 * Sleep timer selection dialog with countdown and presets
 */
@Composable
fun SleepTimerDialog(
    viewModel: ZestViewModel,
    onDismiss: () -> Unit
) {
    val currentPreset by viewModel.sleepTimerPreset.collectAsState()
    val remainingSecs by viewModel.sleepTimerRemainingSeconds.collectAsState()
    var customMinInput by remember { mutableStateOf("20") }
    var isCustomSelected by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Bedtime, null, tint = ZestCyan, modifier = Modifier.size(32.dp)) },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Sleep Timer", fontWeight = FontWeight.Bold)
                if (remainingSecs != null && remainingSecs!! > 0) {
                    val m = remainingSecs!! / 60
                    val s = remainingSecs!! % 60
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Pausing in %02d:%02d".format(m, s),
                        color = ZestCyan,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Automatically stops playback when the timer ends so you can fall asleep listening to music.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))

                val presets = listOf(
                    SleepTimerDuration.MIN_15,
                    SleepTimerDuration.MIN_30,
                    SleepTimerDuration.MIN_45,
                    SleepTimerDuration.MIN_60,
                    SleepTimerDuration.END_OF_TRACK
                )

                presets.forEach { preset ->
                    val isSelected = currentPreset == preset && !isCustomSelected
                    Surface(
                        color = if (isSelected) ZestCyan.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        border = if (isSelected) BorderStroke(1.dp, ZestCyan) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable {
                                isCustomSelected = false
                                viewModel.setSleepTimer(preset)
                                onDismiss()
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(preset.label, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal, fontSize = 13.sp)
                            if (isSelected) {
                                Icon(Icons.Default.Check, null, tint = ZestCyan, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Custom duration row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customMinInput,
                        onValueChange = { customMinInput = it.filter { c -> c.isDigit() } },
                        label = { Text("Custom minutes") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val mins = customMinInput.toIntOrNull() ?: 15
                            viewModel.setSleepTimer(SleepTimerDuration.CUSTOM, mins)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary)
                    ) {
                        Text("Set")
                    }
                }
            }
        },
        confirmButton = {
            if (currentPreset != SleepTimerDuration.OFF) {
                Button(
                    onClick = {
                        viewModel.cancelSleepTimer()
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                ) {
                    Text("Turn Off Timer")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

/**
 * Sponsored Ad Banner component for AdSense / AdMob & Local Brand Sponsorships
 * STRICT FAMILY-SAFE POLICY: 100% blocks adult, suggestive, sensual, dating, and gambling ads.
 */
@Composable
fun SponsoredAdBannerCard(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    val adConfig by viewModel.adConfig.collectAsState()
    val listenerSettings by viewModel.listenerSettings.collectAsState()
    if (!adConfig.isAdsEnabled || listenerSettings.isVipSubscriptionActive) return

    LaunchedEffect(Unit) {
        viewModel.recordAdImpression()
    }

    // Family-friendly verified local Malawian sponsors
    val safeSponsors = remember {
        listOf(
            Triple("TNM 4G LTE - Fastest Data in Malawi", "Dial *200# for Yabwino Stream Bundles", "TNM"),
            Triple("Airtel Money - Instant Music Transfers", "Fast & secure payments across Malawi • Dial *211#", "Airtel"),
            Triple("National Bank Mo626 Digital Banking", "Safe mobile banking for Malawian youth & creators", "NBM")
        )
    }
    var currentSponsorIndex by remember { mutableIntStateOf(0) }
    val currentSponsor = safeSponsors[currentSponsorIndex % safeSponsors.size]

    GlassBox(
        modifier = modifier
            .fillMaxWidth()
            .testTag("admob_sponsored_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    color = ZestAmber.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, ZestAmber)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SPONSORED",
                            color = ZestAmber,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = currentSponsor.first,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        // Family-safe shield (clean SVG icon, no emoji)
                        Surface(
                            color = ZestGreen.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = ZestGreen,
                                    modifier = Modifier.size(9.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "G-Safe",
                                    color = ZestGreen,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Text(
                        text = currentSponsor.second,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.clickable {
                    currentSponsorIndex = (currentSponsorIndex + 1) % safeSponsors.size
                    viewModel.showToast("Opening ${currentSponsor.third} sponsored partner offer...")
                }
            ) {
                Text(
                    text = "Visit",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

/**
 * Animated equalizer frequency bars indicator when song is playing
 */
@Composable
fun AnimatedAudioWaveIndicator(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    barCount: Int = 4,
    color: Color = ZestCyan,
    maxHeight: Dp = 16.dp,
    barWidth: Dp = 3.dp,
    spacing: Dp = 2.dp
) {
    val transition = rememberInfiniteTransition(label = "audio_bars")

    val anim1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bar1"
    )
    val anim2 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(560, easing = LinearOutSlowInEasing), RepeatMode.Reverse),
        label = "bar2"
    )
    val anim3 by transition.animateFloat(
        initialValue = 0.2f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(380, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bar3"
    )
    val anim4 by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(tween(490, easing = LinearOutSlowInEasing), RepeatMode.Reverse),
        label = "bar4"
    )

    val factors = listOf(anim1, anim2, anim3, anim4)

    Row(
        modifier = modifier.height(maxHeight),
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.Bottom
    ) {
        for (i in 0 until barCount) {
            val factor = if (isPlaying) factors[i % factors.size] else 0.25f
            Box(
                modifier = Modifier
                    .width(barWidth)
                    .fillMaxHeight(factor)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
    }
}

/**
 * Continuous animated undulating sound wave line indicator for active audio playback
 */
@Composable
fun AnimatedAudioLineWave(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    color: Color = ZestCyan,
    strokeWidth: Float = 4f
) {
    val transition = rememberInfiniteTransition(label = "line_wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
        label = "phase"
    )
    val amplitudeFactor by transition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(750, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "amplitude"
    )

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val midY = height / 2f
        if (width <= 0f || height <= 0f) return@Canvas

        val path = Path()
        val points = 60
        val effectiveAmp = if (isPlaying) (height * 0.4f * amplitudeFactor) else 1.5f

        for (i in 0..points) {
            val x = (i.toFloat() / points) * width
            val normalizedX = (i.toFloat() / points) * 3f * Math.PI.toFloat()
            val y = midY + kotlin.math.sin(normalizedX + (if (isPlaying) phase else 0f)) * effectiveAmp
            if (i == 0) path.moveTo(x, y.toFloat()) else path.lineTo(x, y.toFloat())
        }

        drawPath(
            path = path,
            color = color,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )
    }
}

@Composable
fun EditProfileDialog(
    initialName: String,
    initialBio: String,
    onDismiss: () -> Unit,
    onSave: (name: String, bio: String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var bio by remember { mutableStateOf(initialBio) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Profile", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text("Bio / Description") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onSave(name, bio) },
                colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary)
            ) {
                Text("Save Changes", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ReportToAdminDialog(
    onDismiss: () -> Unit,
    onSubmit: (category: String, reason: String, details: String) -> Unit
) {
    var category by remember { mutableStateOf("Bug Report") }
    var reason by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }

    val categories = listOf(
        "Bug Report",
        "Inappropriate Song / Audio",
        "Copyright Infringement",
        "Payment / Wallet Issue",
        "Account Issue",
        "Feature Suggestion"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report Issue to Administrator", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Select Category:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                var expanded by remember { mutableStateOf(false) }
                OutlinedButton(
                    onClick = { expanded = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(category)
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    categories.forEach { cat ->
                        DropdownMenuItem(
                            text = { Text(cat) },
                            onClick = {
                                category = cat
                                expanded = false
                            }
                        )
                    }
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Brief Subject") },
                    placeholder = { Text("e.g. Song audio not playing") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = { Text("Details") },
                    placeholder = { Text("Provide details so admin can investigate") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (reason.isNotBlank()) onSubmit(category, reason, details) },
                colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary)
            ) {
                Text("Submit Report", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

