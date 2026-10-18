package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.UserRole
import com.example.ui.components.GlassBox
import com.example.ui.components.ZestBrandLogo
import com.example.ui.theme.*
import com.example.viewmodel.Screen
import com.example.viewmodel.ZestViewModel

@Composable
fun LoginScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var showForgotPasswordDialog by remember { mutableStateOf(false) }
    var resetEmail by remember { mutableStateOf("") }
    var loginError by remember { mutableStateOf<String?>(null) }

    val authLoading by viewModel.authLoading.collectAsState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF0D2147),
                        ZestNavySurface,
                        ZestNavyDark
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp)
            .testTag("login_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            ZestBrandLogo(
                size = 96.dp,
                showCircularBadge = true,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            Text(
                text = "Zest Media",
                color = ZestWhite,
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "Made in Malawi. Heard Everywhere.",
                color = ZestCyan,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 2.dp)
            )
            Text(
                text = "Sign in to stream, discover & support Malawian music",
                color = ZestTextSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp, bottom = 16.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))

            GlassBox(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Sign In with Credentials",
                        color = ZestWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email Address") },
                        placeholder = { Text("artist@example.mw") },
                        leadingIcon = { Icon(Icons.Default.Email, null, tint = ZestBlueLighter) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ZestCyan,
                            unfocusedBorderColor = ZestBorderGlass,
                            focusedTextColor = ZestTextPrimary,
                            unfocusedTextColor = ZestTextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_email_input")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        placeholder = { Text("Enter your password") },
                        leadingIcon = { Icon(Icons.Default.Lock, null, tint = ZestBlueLighter) },
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showPassword) "Hide password" else "Show password",
                                    tint = ZestTextSecondary
                                )
                            }
                        },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ZestCyan,
                            unfocusedBorderColor = ZestBorderGlass,
                            focusedTextColor = ZestTextPrimary,
                            unfocusedTextColor = ZestTextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_password_input")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = "Forgot Password?",
                            color = ZestCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clickable {
                                    viewModel.navigateTo(Screen.ForgotPassword)
                                }
                                .padding(vertical = 4.dp)
                                .testTag("login_forgot_password_button")
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            if (email.isNotBlank() && password.isNotBlank()) {
                                loginError = null
                                viewModel.signIn(email, password) { success, err ->
                                    if (!success) {
                                        loginError = err
                                    }
                                }
                            } else {
                                viewModel.showToast("Please enter both email and password")
                            }
                        },
                        enabled = !authLoading && email.isNotBlank() && password.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ZestBluePrimary,
                            contentColor = ZestWhite
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("login_submit_button")
                    ) {
                        if (authLoading) {
                            CircularProgressIndicator(
                                color = ZestWhite,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Text("Sign In", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                    }



                    if (loginError != null) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            color = Color(0xFF7F1D1D).copy(alpha = 0.85f),
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFEF4444)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = Color(0xFFFCA5A5), modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Authentication Error", color = Color(0xFFFCA5A5), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = loginError ?: "",
                                    color = ZestWhite,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Don't have an account?", color = ZestTextSecondary, fontSize = 13.sp)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Sign Up",
                    color = ZestCyan,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clickable { viewModel.navigateTo(Screen.SignUp) }
                        .padding(4.dp)
                )
            }
        }

        // Forgot Password Dialog
        if (showForgotPasswordDialog) {
            AlertDialog(
                onDismissRequest = { showForgotPasswordDialog = false },
                title = { Text("Reset Password", color = ZestWhite, fontWeight = FontWeight.Bold) },
                text = {
                    Column {
                        Text(
                            text = "Enter your email address and we'll send you a password reset link from Supabase Authentication.",
                            color = ZestTextSecondary,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedTextField(
                            value = resetEmail,
                            onValueChange = { resetEmail = it },
                            label = { Text("Account Email") },
                            singleLine = true,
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
                            if (resetEmail.isNotBlank()) {
                                viewModel.recoverPassword(resetEmail)
                                showForgotPasswordDialog = false
                            } else {
                                viewModel.showToast("Please enter your email")
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary)
                    ) {
                        Text("Send Reset Link")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showForgotPasswordDialog = false }) {
                        Text("Cancel", color = ZestWhite)
                    }
                },
                containerColor = ZestNavySurfaceCard
            )
        }
    }
}

@Composable
fun SignUpScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    var fullName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var selectedRole by remember { mutableStateOf(UserRole.LISTENER) }
    var signUpError by remember { mutableStateOf<String?>(null) }

    val authLoading by viewModel.authLoading.collectAsState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF0B1D40),
                        ZestNavySurface,
                        ZestNavyDark
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp)
            .testTag("signup_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            ZestBrandLogo(
                size = 84.dp,
                showCircularBadge = true,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            Text(
                text = "Join Zest Media",
                color = ZestWhite,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "Discover & distribute Malawian music worldwide",
                color = ZestCyan,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))

            GlassBox(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "I want to join as:",
                        color = ZestTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedRole == UserRole.LISTENER,
                            onClick = { selectedRole = UserRole.LISTENER },
                            label = { Text("Music Listener") },
                            leadingIcon = { Icon(Icons.Default.Headphones, null, modifier = Modifier.size(16.dp)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ZestBluePrimary,
                                selectedLabelColor = ZestWhite
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = selectedRole == UserRole.ARTIST,
                            onClick = { selectedRole = UserRole.ARTIST },
                            label = { Text("Creator / Artist") },
                            leadingIcon = { Icon(Icons.Default.Mic, null, modifier = Modifier.size(16.dp)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ZestBluePrimary,
                                selectedLabelColor = ZestWhite
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text(if (selectedRole == UserRole.ARTIST) "Artist / Stage Name *" else "Full Name *") },
                        leadingIcon = { Icon(Icons.Default.Person, null, tint = ZestBlueLighter) },
                        singleLine = true,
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
                        value = username,
                        onValueChange = { username = it.filter { char -> char.isLetterOrDigit() || char == '_' } },
                        label = { Text("Username handle (e.g. malawimusic)") },
                        leadingIcon = { Text("@", color = ZestCyan, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 12.dp)) },
                        singleLine = true,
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
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email Address *") },
                        leadingIcon = { Icon(Icons.Default.Email, null, tint = ZestBlueLighter) },
                        singleLine = true,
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
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password (min. 6 characters) *") },
                        leadingIcon = { Icon(Icons.Default.Lock, null, tint = ZestBlueLighter) },
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = null,
                                    tint = ZestTextSecondary
                                )
                            }
                        },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ZestCyan,
                            unfocusedBorderColor = ZestBorderGlass,
                            focusedTextColor = ZestTextPrimary,
                            unfocusedTextColor = ZestTextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    Button(
                        onClick = {
                            if (fullName.isNotBlank() && email.isNotBlank() && password.length >= 6) {
                                val cleanUsername = username.ifBlank { email.substringBefore("@") }
                                signUpError = null
                                viewModel.signUp(email.trim(), password, fullName.trim(), cleanUsername, selectedRole) { success, err ->
                                    if (!success) {
                                        signUpError = err
                                    }
                                }
                            } else if (password.length < 6) {
                                viewModel.showToast("Password must be at least 6 characters")
                            } else {
                                viewModel.showToast("Please enter your name, email and password")
                            }
                        },
                        enabled = !authLoading && fullName.isNotBlank() && email.isNotBlank() && password.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ZestBluePrimary,
                            contentColor = ZestWhite
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("signup_submit_button")
                    ) {
                        if (authLoading) {
                            CircularProgressIndicator(
                                color = ZestWhite,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Text(
                                text = if (selectedRole == UserRole.ARTIST) "Register as Artist" else "Create Listener Account",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                    }

                    if (signUpError != null) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            color = Color(0xFF7F1D1D).copy(alpha = 0.85f),
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFEF4444)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = Color(0xFFFCA5A5), modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Authentication Error", color = Color(0xFFFCA5A5), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = signUpError ?: "",
                                    color = ZestWhite,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Already have an account?", color = ZestTextSecondary, fontSize = 13.sp)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Sign In",
                    color = ZestCyan,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clickable { viewModel.navigateTo(Screen.Login) }
                        .padding(4.dp)
                )
            }
        }
    }
}

@Composable
fun ForgotPasswordScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    var email by remember { mutableStateOf("") }
    val authLoading by viewModel.authLoading.collectAsState()

    BackHandler {
        viewModel.navigateTo(Screen.Login)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF0D2147),
                        ZestNavySurface,
                        ZestNavyDark
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp)
            .testTag("forgot_password_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            ZestBrandLogo(
                size = 80.dp,
                showCircularBadge = true,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            Text(
                text = "Zest Media",
                color = ZestWhite,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "Account Recovery",
                color = ZestCyan,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 2.dp)
            )
            Text(
                text = "Enter your registered email address to receive a secure 6-digit recovery code from Supabase.",
                color = ZestTextSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp, bottom = 24.dp, start = 12.dp, end = 12.dp)
            )

            GlassBox(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Reset Your Password",
                        color = ZestWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email Address *") },
                        placeholder = { Text("artist@example.mw") },
                        leadingIcon = { Icon(Icons.Default.Email, null, tint = ZestBlueLighter) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ZestCyan,
                            unfocusedBorderColor = ZestBorderGlass,
                            focusedTextColor = ZestTextPrimary,
                            unfocusedTextColor = ZestTextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("forgot_password_email_input")
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = {
                            if (email.isNotBlank()) {
                                viewModel.requestPasswordReset(email.trim())
                            } else {
                                viewModel.showToast("Please enter your account email")
                            }
                        },
                        enabled = !authLoading && email.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ZestBluePrimary,
                            contentColor = ZestWhite
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("forgot_password_submit_button")
                    ) {
                        if (authLoading) {
                            CircularProgressIndicator(
                                color = ZestWhite,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Text("Send Verification Code", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                color = ZestNavySurfaceCard.copy(alpha = 0.7f),
                shape = RoundedCornerShape(10.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, ZestBorderGlass),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "Email Info",
                        tint = ZestCyan,
                        modifier = Modifier.size(16.dp).padding(top = 2.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Supabase Email Configuration: Password reset emails require custom SMTP in Supabase Dashboard (Auth -> Email Templates / SMTP Settings).",
                        color = ZestTextTertiary,
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clickable { viewModel.navigateTo(Screen.Login) }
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
                    text = "Back to Sign In",
                    color = ZestCyan,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
fun ResetPasswordScreen(
    viewModel: ZestViewModel,
    screen: Screen.ResetPassword,
    modifier: Modifier = Modifier
) {
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showNewPassword by remember { mutableStateOf(false) }
    var showConfirmPassword by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val authLoading by viewModel.authLoading.collectAsState()

    BackHandler {
        viewModel.navigateTo(Screen.Login)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF0D2147),
                        ZestNavySurface,
                        ZestNavyDark
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp)
            .testTag("reset_password_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            ZestBrandLogo(
                size = 80.dp,
                showCircularBadge = true,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            Text(
                text = "Zest Media",
                color = ZestWhite,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "Set New Password",
                color = ZestCyan,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 2.dp)
            )
            Text(
                text = "Create a secure new password for ${screen.email}",
                color = ZestTextSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp, bottom = 24.dp, start = 12.dp, end = 12.dp)
            )

            GlassBox(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "New Password Credentials",
                        color = ZestWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = {
                            newPassword = it
                            validationError = null
                        },
                        label = { Text("New Password (min 6 chars) *") },
                        leadingIcon = { Icon(Icons.Default.Lock, null, tint = ZestBlueLighter) },
                        trailingIcon = {
                            IconButton(onClick = { showNewPassword = !showNewPassword }) {
                                Icon(
                                    imageVector = if (showNewPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showNewPassword) "Hide password" else "Show password",
                                    tint = ZestTextSecondary
                                )
                            }
                        },
                        visualTransformation = if (showNewPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ZestCyan,
                            unfocusedBorderColor = ZestBorderGlass,
                            focusedTextColor = ZestTextPrimary,
                            unfocusedTextColor = ZestTextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("new_password_input")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = {
                            confirmPassword = it
                            validationError = null
                        },
                        label = { Text("Confirm New Password *") },
                        leadingIcon = { Icon(Icons.Default.Lock, null, tint = ZestBlueLighter) },
                        trailingIcon = {
                            IconButton(onClick = { showConfirmPassword = !showConfirmPassword }) {
                                Icon(
                                    imageVector = if (showConfirmPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showConfirmPassword) "Hide password" else "Show password",
                                    tint = ZestTextSecondary
                                )
                            }
                        },
                        visualTransformation = if (showConfirmPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ZestCyan,
                            unfocusedBorderColor = ZestBorderGlass,
                            focusedTextColor = ZestTextPrimary,
                            unfocusedTextColor = ZestTextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("confirm_password_input")
                    )

                    if (validationError != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = validationError ?: "",
                            color = Color(0xFFF87171),
                            fontSize = 12.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = {
                            when {
                                newPassword.length < 6 -> {
                                    validationError = "Password must be at least 6 characters"
                                }
                                newPassword != confirmPassword -> {
                                    validationError = "Passwords do not match"
                                }
                                else -> {
                                    viewModel.updatePassword(newPassword, screen.recoveryToken)
                                }
                            }
                        },
                        enabled = !authLoading && newPassword.isNotBlank() && confirmPassword.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ZestBluePrimary,
                            contentColor = ZestWhite
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("reset_password_submit_button")
                    ) {
                        if (authLoading) {
                            CircularProgressIndicator(
                                color = ZestWhite,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Text("Update Password", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clickable { viewModel.navigateTo(Screen.Login) }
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
                    text = "Cancel & Return to Sign In",
                    color = ZestCyan,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }
    }
}
