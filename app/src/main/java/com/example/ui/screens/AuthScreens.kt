package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.data.model.OtpFlowType
import com.example.data.model.UserRole
import com.example.data.session.SessionManager
import com.example.data.supabase.OAuthPkceHelper
import com.example.data.supabase.SupabaseConfig
import com.example.ui.components.ZestBrandLogo
import com.example.ui.components.ZestHeaderBrandLockup
import com.example.ui.theme.*
import com.example.viewmodel.Screen
import com.example.viewmodel.ZestViewModel
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.launch

@Composable
fun SignInScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var isGoogleLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ZestBlack)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .testTag("signin_screen")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(ZestBlueDeep.copy(alpha = 0.8f), ZestBlack)
                    )
                )
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (viewModel.canNavigateBack()) {
                        IconButton(onClick = { viewModel.navigateBack() }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = ZestWhite
                            )
                        }
                    } else {
                        ZestHeaderBrandLockup(subtitle = "MALAWI")
                    }

                    TextButton(
                        onClick = { viewModel.enterDiscoverAsGuest() },
                        modifier = Modifier.testTag("browse_discover_guest_btn")
                    ) {
                        Text(
                            text = "Browse Discover",
                            color = ZestCyan,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ZestBrandLogo(size = 76.dp)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Welcome Back",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = ZestWhite,
                        letterSpacing = (-0.4).sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Sign in to stream Malawian hits, sync playlists, and manage creator payouts.",
                        fontSize = 13.sp,
                        color = ZestTextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            GoogleSignInButton(
                isLoading = isGoogleLoading,
                onClick = {
                    if (!isGoogleLoading) {
                        isGoogleLoading = true
                        coroutineScope.launch {
                            try {
                                triggerGoogleSignIn(context, viewModel, UserRole.LISTENER)
                            } finally {
                                isGoogleLoading = false
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = ZestBorderSubtle)
                Text(
                    text = "  or sign in with email  ",
                    style = MaterialTheme.typography.labelSmall,
                    color = ZestTextTertiary
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = ZestBorderSubtle)
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ZestCharcoalCard,
                border = BorderStroke(0.8.dp, ZestBorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            authError = null
                        },
                        label = { Text("Email address") },
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null, tint = ZestCyan) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("signin_email_field"),
                        shape = RoundedCornerShape(12.dp)
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            authError = null
                        },
                        label = { Text("Password") },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = ZestCyan) },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("signin_password_field"),
                        shape = RoundedCornerShape(12.dp)
                    )

                    if (!authError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ZestRed.copy(alpha = 0.14f),
                            border = BorderStroke(0.8.dp, ZestRed.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = authError!!,
                                color = ZestRed,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val cleanEmail = email.trim()
                            if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
                                authError = "Please enter a valid email address."
                                return@Button
                            }
                            if (password.isBlank()) {
                                authError = "Please enter your password."
                                return@Button
                            }
                            authError = null
                            isLoading = true
                            viewModel.signIn(cleanEmail, password) { success, msg ->
                                isLoading = false
                                if (!success) authError = msg
                            }
                        },
                        enabled = !isLoading,
                        colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("signin_submit_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(color = ZestWhite, modifier = Modifier.size(22.dp))
                        } else {
                            Text("Sign In", fontWeight = FontWeight.Bold, color = ZestWhite, fontSize = 15.sp)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "New to Zest Media? ",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZestTextSecondary
                )
                Text(
                    text = "Create Account",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = ZestBluePrimary,
                    modifier = Modifier.clickable { viewModel.navigateTo(Screen.SignUp) }
                )
            }
        }
    }
}

@Composable
fun SignUpScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var selectedRole by remember { mutableStateOf(UserRole.LISTENER) }
    var isLoading by remember { mutableStateOf(false) }
    var isGoogleLoading by remember { mutableStateOf(false) }
    var signUpError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ZestBlack)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .testTag("signup_screen")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(ZestBlueDeep.copy(alpha = 0.85f), ZestBlack)
                    )
                )
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ZestHeaderBrandLockup(subtitle = "MALAWI")

                    TextButton(
                        onClick = { viewModel.enterDiscoverAsGuest() },
                        modifier = Modifier.testTag("browse_discover_guest_btn")
                    ) {
                        Text(
                            text = "Explore Discover",
                            color = ZestCyan,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ZestBrandLogo(size = 72.dp)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Join Zest Media",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = ZestWhite,
                        letterSpacing = (-0.4).sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Stream Malawian music, download offline, or publish your songs.",
                        fontSize = 13.sp,
                        color = ZestTextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            GoogleSignInButton(
                isLoading = isGoogleLoading,
                onClick = {
                    if (!isGoogleLoading) {
                        isGoogleLoading = true
                        coroutineScope.launch {
                            try {
                                triggerGoogleSignIn(context, viewModel, selectedRole)
                            } finally {
                                isGoogleLoading = false
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = ZestBorderSubtle)
                Text(
                    text = "  or create account with email  ",
                    style = MaterialTheme.typography.labelSmall,
                    color = ZestTextTertiary
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = ZestBorderSubtle)
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ZestCharcoalCard,
                border = BorderStroke(0.8.dp, ZestBorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = {
                            fullName = it
                            signUpError = null
                        },
                        label = { Text("Full Name or Stage Name") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = ZestCyan) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("signup_name_field"),
                        shape = RoundedCornerShape(12.dp)
                    )

                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            signUpError = null
                        },
                        label = { Text("Email address") },
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null, tint = ZestCyan) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("signup_email_field"),
                        shape = RoundedCornerShape(12.dp)
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            signUpError = null
                        },
                        label = { Text("Password (min 6 characters)") },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = ZestCyan) },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("signup_password_field"),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Text(
                        text = "Select Account Type",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = ZestTextSecondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilterChip(
                            selected = selectedRole == UserRole.LISTENER,
                            onClick = { selectedRole = UserRole.LISTENER },
                            label = { Text("Music Listener", fontSize = 12.sp) },
                            leadingIcon = { Icon(Icons.Default.Headphones, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ZestBluePrimary.copy(alpha = 0.22f),
                                selectedLabelColor = ZestWhite,
                                selectedLeadingIconColor = ZestBluePrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = selectedRole == UserRole.ARTIST,
                            onClick = { selectedRole = UserRole.ARTIST },
                            label = { Text("Malawian Artist", fontSize = 12.sp) },
                            leadingIcon = { Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ZestBluePrimary.copy(alpha = 0.22f),
                                selectedLabelColor = ZestWhite,
                                selectedLeadingIconColor = ZestBluePrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (!signUpError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ZestRed.copy(alpha = 0.14f),
                            border = BorderStroke(0.8.dp, ZestRed.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = signUpError!!,
                                color = ZestRed,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val cleanName = fullName.trim()
                            val cleanEmail = email.trim()
                            if (cleanName.length < 2) {
                                signUpError = "Enter your full name or stage name (at least 2 characters)."
                                return@Button
                            }
                            if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
                                signUpError = "Please enter a valid email address."
                                return@Button
                            }
                            if (password.length < 6) {
                                signUpError = "Password must be at least 6 characters long."
                                return@Button
                            }
                            signUpError = null
                            isLoading = true
                            viewModel.signUp(cleanEmail, password, cleanName, selectedRole) { success, msg ->
                                isLoading = false
                                if (!success) signUpError = msg
                            }
                        },
                        enabled = !isLoading,
                        colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("signup_submit_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(color = ZestWhite, modifier = Modifier.size(22.dp))
                        } else {
                            Text("Create Account", fontWeight = FontWeight.Bold, color = ZestWhite, fontSize = 15.sp)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Already have an account? ",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZestTextSecondary
                )
                Text(
                    text = "Sign In",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = ZestBluePrimary,
                    modifier = Modifier.clickable { viewModel.navigateTo(Screen.Login) }
                )
            }
        }
    }
}

/**
 * Google Sign-In Button aligned with Zest Media dark charcoal surface hierarchy.
 */
@Composable
fun GoogleSignInButton(
    onClick: () -> Unit,
    isLoading: Boolean = false,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        enabled = !isLoading,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = ZestCharcoalCard
        ),
        border = BorderStroke(1.dp, ZestBorderSubtle),
        modifier = modifier
            .height(50.dp)
            .testTag("google_signin_button")
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                color = ZestBluePrimary,
                strokeWidth = 2.dp,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "Connecting Google...",
                fontWeight = FontWeight.SemiBold,
                color = ZestWhite,
                fontSize = 15.sp
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White,
                    modifier = Modifier.size(24.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "G",
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF4285F4),
                            fontSize = 15.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Continue with Google",
                    fontWeight = FontWeight.SemiBold,
                    color = ZestWhite,
                    fontSize = 15.sp
                )
            }
        }
    }
}

/**
 * Android Credential Manager + Supabase Auth Google Sign-In implementation
 * with official Supabase OAuth 2.0 PKCE browser fallback.
 */
suspend fun triggerGoogleSignIn(
    context: Context,
    viewModel: ZestViewModel,
    role: UserRole = UserRole.LISTENER
) {
    if (!SupabaseConfig.isConfigured) {
        viewModel.showToast("Configure SUPABASE_URL and SUPABASE_ANON_KEY in AI Studio Secrets or Master Admin before using Google Sign-In.")
        return
    }

    val serverClientId = SupabaseConfig.googleWebClientId
    if (serverClientId.isNotBlank()) {
        val credentialManager = CredentialManager.create(context)
        val (rawNonce, hashedNonce) = OAuthPkceHelper.generateNoncePair()

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(serverClientId)
            .setNonce(hashedNonce)
            .setAutoSelectEnabled(false)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        try {
            val result = credentialManager.getCredential(
                request = request,
                context = context
            )
            val credential = result.credential
            if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val idToken = googleIdTokenCredential.idToken
                if (idToken.isBlank()) {
                    viewModel.showToast("Google account did not return an ID token.")
                    return
                }
                viewModel.signInWithGoogleIdToken(
                    idToken = idToken,
                    rawNonce = rawNonce,
                    role = role
                )
                return
            } else {
                viewModel.showToast("Google credential format not recognized.")
                return
            }
        } catch (_: GetCredentialCancellationException) {
            viewModel.showToast("Google Sign-In cancelled.")
            return
        } catch (_: Exception) {
            // Fall through to official Supabase OAuth 2.0 PKCE redirect flow when Play Services
            // Credential Manager is unavailable or has no saved credential provider on device.
        }
    }

    val urlResult = viewModel.prepareGoogleOAuthUrl(role)
    if (urlResult.isFailure) {
        viewModel.showToast(urlResult.exceptionOrNull()?.message ?: "Unable to start Google OAuth flow.")
        return
    }
    try {
        val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(urlResult.getOrThrow())).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(browserIntent)
    } catch (e: Exception) {
        viewModel.showToast("No browser available to open Google Sign-In (${e.localizedMessage ?: "error"}).")
    }
}

/**
 * Screen for verifying the genuine Supabase Email OTP dispatched during account creation.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerifyOtpScreen(
    email: String,
    viewModel: ZestViewModel,
    flowType: OtpFlowType = OtpFlowType.SIGNUP,
    modifier: Modifier = Modifier
) {
    var otpCode by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var isResending by remember { mutableStateOf(false) }
    var resendCooldown by remember(email, flowType) {
        mutableIntStateOf(if (flowType == OtpFlowType.LOGIN_UNCONFIRMED) 0 else 60)
    }
    var otpExpirySeconds by remember(email) {
        mutableLongStateOf(viewModel.getPendingOtpRemainingSeconds(email).coerceAtLeast(0L))
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(resendCooldown) {
        if (resendCooldown > 0) {
            kotlinx.coroutines.delay(1000)
            resendCooldown -= 1
        }
    }

    LaunchedEffect(otpExpirySeconds) {
        if (otpExpirySeconds > 0L) {
            kotlinx.coroutines.delay(1000)
            otpExpirySeconds -= 1L
        }
    }

    val minutes = otpExpirySeconds / 60L
    val seconds = otpExpirySeconds % 60L
    val formattedCountdown = "%02d:%02d".format(minutes, seconds)
    val isExpired = otpExpirySeconds <= 0L

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Verify Email", fontWeight = FontWeight.Bold, color = ZestWhite) },
                navigationIcon = {
                    IconButton(onClick = { viewModel.navigateBack() }) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ZestWhite)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ZestBlack,
                    titleContentColor = ZestWhite
                )
            )
        },
        containerColor = ZestBlack
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                shape = CircleShape,
                color = ZestBluePrimary.copy(alpha = 0.16f),
                modifier = Modifier.size(76.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.MarkEmailRead,
                        contentDescription = null,
                        tint = ZestBluePrimary,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }

            Text(
                text = "Check Your Email",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = ZestWhite
            )

            Text(
                text = "Enter the verification code sent to your email address to activate your Zest Media Malawi account:",
                style = MaterialTheme.typography.bodyMedium,
                color = ZestTextSecondary,
                textAlign = TextAlign.Center
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ZestCharcoalCard,
                border = BorderStroke(1.dp, ZestBorderSubtle)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Email,
                        contentDescription = null,
                        tint = ZestBluePrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = email,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = ZestWhite
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isExpired) ZestRed.copy(alpha = 0.12f) else ZestCyan.copy(alpha = 0.12f),
                border = BorderStroke(
                    1.dp,
                    if (isExpired) ZestRed.copy(alpha = 0.4f) else ZestCyan.copy(alpha = 0.35f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isExpired) Icons.Default.TimerOff else Icons.Default.Timer,
                        contentDescription = null,
                        tint = if (isExpired) ZestRed else ZestCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (isExpired) "Verification Code Expired" else "Code Expires in $formattedCountdown",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = if (isExpired) ZestRed else ZestCyan
                        )
                        Text(
                            text = if (isExpired) {
                                "Tap Resend OTP below to request a new code from Supabase."
                            } else {
                                "Check your inbox (and spam folder) for your Zest Media verification email."
                            },
                            fontSize = 11.sp,
                            color = ZestTextSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            OutlinedTextField(
                value = otpCode,
                onValueChange = {
                    if (it.length <= 8 && it.all { ch -> ch.isDigit() }) {
                        otpCode = it
                        errorMessage = null
                    }
                },
                label = { Text("Enter Verification Code") },
                placeholder = { Text("000000") },
                leadingIcon = { Icon(Icons.Default.VpnKey, contentDescription = null, tint = ZestCyan) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                textStyle = LocalTextStyle.current.copy(
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 6.sp,
                    textAlign = TextAlign.Center
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("otp_code_input")
            )

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    color = ZestRed,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }

            if (infoMessage != null) {
                Text(
                    text = infoMessage!!,
                    color = NeonEmerald,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            }

            Button(
                onClick = {
                    if (isExpired) {
                        errorMessage = "Your verification code has expired. Please tap Resend OTP."
                        return@Button
                    }
                    if (otpCode.length >= 6) {
                        isLoading = true
                        errorMessage = null
                        infoMessage = null
                        viewModel.verifyEmailSignUpOtp(email, otpCode, flowType) { success, msg ->
                            isLoading = false
                            if (!success) {
                                errorMessage = msg
                            }
                        }
                    } else {
                        errorMessage = "Please enter the complete verification code from your email."
                    }
                },
                enabled = !isLoading && otpCode.length >= 6,
                colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("verify_otp_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(color = ZestWhite, modifier = Modifier.size(24.dp))
                } else {
                    Text("Verify & Activate Account", fontWeight = FontWeight.Bold, color = ZestWhite, fontSize = 15.sp)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Didn't receive the code? ",
                    fontSize = 13.sp,
                    color = ZestTextSecondary
                )
                if (resendCooldown > 0 && !isExpired) {
                    Text(
                        text = "Resend in ${resendCooldown}s",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = ZestTextTertiary
                    )
                } else {
                    Text(
                        text = if (isResending) "Sending..." else "Resend OTP",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = ZestBluePrimary,
                        modifier = Modifier
                            .clickable(enabled = !isResending) {
                                isResending = true
                                errorMessage = null
                                viewModel.resendEmailOtp(email) { success, msg ->
                                    isResending = false
                                    if (success) {
                                        resendCooldown = 60
                                        otpExpirySeconds = SessionManager.DEFAULT_OTP_EXPIRY_SECONDS
                                        infoMessage = msg
                                    } else {
                                        errorMessage = msg
                                    }
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 12.dp)
                    )
                }
            }

            TextButton(onClick = { viewModel.navigateBack() }) {
                Text("Change email address", fontSize = 12.sp, color = ZestTextSecondary)
            }
        }
    }
}
