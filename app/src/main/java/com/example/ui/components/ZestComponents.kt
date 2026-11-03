package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.SleepTimerDuration
import com.example.ui.theme.*
import com.example.viewmodel.ZestViewModel

@Composable
fun GlassBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background == ZestNavyDark
    val bg = if (isDark) ZestNavySurfaceCard.copy(alpha = 0.85f) else ZestLightSurfaceCard
    val borderCol = if (isDark) ZestBorderGlass else ZestLightBorder.copy(alpha = 0.6f)

    Box(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(BorderStroke(1.dp, borderCol), shape),
        content = content
    )
}

@Composable
fun CoverArtwork(
    title: String,
    modifier: Modifier = Modifier,
    coverUrl: String? = null,
    size: Dp = 48.dp
) {
    val char = title.take(1).uppercase().ifBlank { "Z" }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.linearGradient(
                    listOf(ZestBluePrimary, ZestCyan)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = char,
            color = ZestWhite,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.45f).sp
        )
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
        isOwner -> Color(0xFFEF4444)
        isVerified -> ZestCyan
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
 * Verification subscription modal with TNM Mpamba & Airtel Money payment details and proof submission
 */
@Composable
fun VerificationSubscriptionDialog(
    viewModel: ZestViewModel,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var selectedMethod by remember { mutableStateOf("TNM Mpamba (0888817296)") }
    var senderPhone by remember { mutableStateOf("") }
    var senderName by remember { mutableStateOf("") }
    var transactionRef by remember { mutableStateOf("") }
    var proofNote by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Verified, null, tint = ZestCyan)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Get Blue Verification Badge", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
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
                            Text("MK 3,000", color = ZestGreen, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Artists must subscribe to get the blue verification badge. Pay using either local wallet below:",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Payment Wallet 1: TNM Mpamba
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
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
                                viewModel.showToast("Copied 0888817296 to clipboard")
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
                    modifier = Modifier.fillMaxWidth()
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
                                viewModel.showToast("Copied 0990832409 to clipboard")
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
        },
        confirmButton = {
            Button(
                onClick = {
                    if (senderPhone.isBlank() || transactionRef.isBlank()) {
                        viewModel.showToast("Please provide sender phone and transaction reference")
                        return@Button
                    }
                    viewModel.submitVerificationRequest(
                        paymentMethod = selectedMethod,
                        senderPhone = senderPhone,
                        senderName = senderName,
                        transactionRef = transactionRef,
                        proofNote = proofNote
                    )
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary)
            ) {
                Text("Submit Payment Proof", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun VerificationSubscriptionDialog(
    user: com.example.data.model.User? = null,
    onDismiss: () -> Unit,
    onSubmitProof: (paymentMethod: String, senderPhone: String, senderName: String, transactionRef: String, proofNote: String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var selectedMethod by remember { mutableStateOf("TNM Mpamba (0888817296)") }
    var senderPhone by remember { mutableStateOf("") }
    var senderName by remember { mutableStateOf(user?.fullName ?: "") }
    var transactionRef by remember { mutableStateOf("") }
    var proofNote by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Verified, null, tint = ZestCyan)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Get Blue Verification Badge", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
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
                            Text("MK 3,000", color = ZestGreen, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Artists must subscribe to get the blue verification badge. Pay using either local wallet below:",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Payment Wallet 1: TNM Mpamba
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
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
                    modifier = Modifier.fillMaxWidth()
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
        },
        confirmButton = {
            Button(
                onClick = {
                    if (senderPhone.isNotBlank() && transactionRef.isNotBlank()) {
                        onSubmitProof(selectedMethod, senderPhone, senderName, transactionRef, proofNote)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary)
            ) {
                Text("Submit Payment Proof", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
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
 * Sponsored Ad Banner component for AdSense / AdMob monetization
 */
@Composable
fun SponsoredAdBannerCard(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    val adConfig by viewModel.adConfig.collectAsState()
    if (!adConfig.isAdsEnabled) return

    LaunchedEffect(Unit) {
        viewModel.recordAdImpression()
    }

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
                    Text(
                        text = "SPONSORED",
                        color = ZestAmber,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "TNM 4G LTE - Fastest Data in Malawi",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Dial *200# for Yabwino Data Bundles",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.clickable {
                    viewModel.showToast("Opening sponsored partner link...")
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
