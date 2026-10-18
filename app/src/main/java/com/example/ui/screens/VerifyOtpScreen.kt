package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.OtpFlowType
import com.example.ui.components.GlassBox
import com.example.ui.components.ZestBrandLogo
import com.example.ui.theme.*
import com.example.viewmodel.Screen
import com.example.viewmodel.ZestViewModel

@Composable
fun VerifyOtpScreen(
    viewModel: ZestViewModel,
    screen: Screen.VerifyOtp,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    var otpCode by remember { mutableStateOf("") }

    val errorMessage by viewModel.otpErrorMessage.collectAsState()
    val isVerifying by viewModel.otpVerifying.collectAsState()
    val isResending by viewModel.otpResending.collectAsState()
    val isSuccess by viewModel.otpSuccessState.collectAsState()
    val cooldownSeconds by viewModel.otpResendCooldown.collectAsState()
    val isSupabaseConfigured by viewModel.isSupabaseConfigured.collectAsState()

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(250)
        try {
            focusRequester.requestFocus()
        } catch (_: Exception) {}
    }

    BackHandler {
        viewModel.clearOtpError()
        viewModel.navigateTo(Screen.Login)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF0B1F44),
                        ZestNavySurface,
                        ZestNavyDark
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp)
            .testTag("verify_otp_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Official Brand Logo
            ZestBrandLogo(
                size = 90.dp,
                showCircularBadge = true
            )

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Verify your email",
                color = ZestWhite,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "We have sent a 6-digit verification code to:",
                color = ZestTextSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )

            Text(
                text = screen.email,
                color = ZestCyan,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 2.dp, bottom = 20.dp)
            )

            GlassBox(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (isSuccess) {
                        Surface(
                            color = Color(0xFF065F46),
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF10B981)),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Email verified successfully! Setting up your Zest profile...", color = ZestWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Text(
                        text = "Enter 6-digit code",
                        color = ZestTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // 6-digit OTP input with automatic movement and full paste support
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (i in 0 until 6) {
                                val char = otpCode.getOrNull(i)?.toString() ?: ""
                                val isCurrent = i == otpCode.length

                                Box(
                                    modifier = Modifier
                                        .width(44.dp)
                                        .height(54.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(ZestNavySurfaceCard)
                                        .border(
                                            width = if (isCurrent) 2.dp else 1.dp,
                                            color = if (errorMessage != null) Color(0xFFDC2626) else if (isCurrent) ZestCyan else ZestBorderGlass,
                                            shape = RoundedCornerShape(12.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = char,
                                        color = ZestWhite,
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // Invisible text field capturing numeric keyboard and paste events
                        BasicTextField(
                            value = otpCode,
                            onValueChange = { input ->
                                val digits = input.filter { it.isDigit() }.take(6)
                                otpCode = digits
                                viewModel.clearOtpError()
                                if (digits.length == 6) {
                                    focusManager.clearFocus()
                                    viewModel.verifyOtp(
                                        email = screen.email,
                                        code = digits,
                                        flowType = screen.flowType,
                                        pendingFullName = screen.pendingFullName,
                                        pendingUsername = screen.pendingUsername,
                                        pendingRole = screen.pendingRole
                                    )
                                }
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    focusManager.clearFocus()
                                    if (otpCode.length == 6) {
                                        viewModel.verifyOtp(
                                            email = screen.email,
                                            code = otpCode,
                                            flowType = screen.flowType,
                                            pendingFullName = screen.pendingFullName,
                                            pendingUsername = screen.pendingUsername,
                                            pendingRole = screen.pendingRole
                                        )
                                    }
                                }
                            ),
                            modifier = Modifier
                                .matchParentSize()
                                .focusRequester(focusRequester)
                                .alpha(0.01f)
                                .testTag("otp_code_input")
                        )
                    }

                    // Error message
                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = Color(0xFFF87171),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = errorMessage ?: "",
                                color = Color(0xFFF87171),
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            viewModel.verifyOtp(
                                email = screen.email,
                                code = otpCode,
                                flowType = screen.flowType,
                                pendingFullName = screen.pendingFullName,
                                pendingUsername = screen.pendingUsername,
                                pendingRole = screen.pendingRole
                            )
                        },
                        enabled = !isVerifying && otpCode.length == 6,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ZestBluePrimary,
                            contentColor = ZestWhite
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("verify_otp_button")
                    ) {
                        if (isVerifying) {
                            CircularProgressIndicator(
                                color = ZestWhite,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Text("Verify Code", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Resend Code with Countdown Timer and Rate Limiting
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isResending) {
                            CircularProgressIndicator(
                                color = ZestCyan,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Requesting code from Supabase...",
                                color = ZestCyan,
                                fontSize = 13.sp
                            )
                        } else if (cooldownSeconds > 0) {
                            Text(
                                text = "Resend code in ${cooldownSeconds}s",
                                color = ZestTextSecondary,
                                fontSize = 13.sp
                            )
                        } else {
                            Text(
                                text = "Didn't receive the code?",
                                color = ZestTextSecondary,
                                fontSize = 13.sp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Resend Code",
                                color = ZestCyan,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                modifier = Modifier
                                    .clickable {
                                        viewModel.resendOtp(screen.email, screen.flowType)
                                    }
                                    .padding(4.dp)
                                    .testTag("resend_otp_button")
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Change Email Option
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clickable {
                        viewModel.clearOtpError()
                        viewModel.navigateTo(Screen.SignUp)
                    }
                    .padding(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = null,
                    tint = ZestCyan,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Change email address",
                    color = ZestCyan,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            if (!isSupabaseConfigured) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    color = ZestNavySurfaceCard.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ZestAmber.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = ZestAmber, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Account Email: ${screen.email}", color = ZestAmber, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "To deliver OTPs directly to ${screen.email} via live Supabase SMTP, configure your Supabase project credentials. Alternatively, enter demo code 123456 to verify instantly.",
                            color = ZestWhite,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { otpCode = "123456" },
                                colors = ButtonDefaults.buttonColors(containerColor = ZestAmber),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text("Use 123456 (Demo Code)", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(14.dp))
                // Supabase Live Delivery Notice
                Surface(
                    color = ZestNavySurfaceCard.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Email,
                            contentDescription = "Email sent",
                            tint = Color(0xFF34D399),
                            modifier = Modifier.size(18.dp).padding(top = 2.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "OTP Request Sent",
                                color = Color(0xFF34D399),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "A 6-digit confirmation code was requested for ${screen.email}. Check your email inbox (and spam/junk folder).",
                                color = ZestWhite,
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
