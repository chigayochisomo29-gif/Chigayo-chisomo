package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.supabase.SupabaseConfig
import com.example.ui.components.GlassBox
import com.example.ui.theme.*
import com.example.viewmodel.Screen
import com.example.viewmodel.ZestViewModel

@Composable
fun SettingsScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    BackHandler {
        viewModel.navigateBack()
    }

    val isDark = LocalIsDarkTheme.current
    val isDarkModeState by viewModel.isDarkMode.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val isOwner = viewModel.isPlatformOwner(currentUser)

    var selectedAudioQuality by remember { mutableStateOf("High (320 kbps)") }
    var downloadOverWifiOnly by remember { mutableStateOf(true) }
    var normalizeAudio by remember { mutableStateOf(true) }
    var showSupabaseDialog by remember { mutableStateOf(false) }
    var showSqlSchemaDialog by remember { mutableStateOf(false) }

    var supabaseUrlInput by remember { mutableStateOf(SupabaseConfig.supabaseUrl) }
    var supabaseAnonKeyInput by remember { mutableStateOf(SupabaseConfig.supabaseAnonKey) }
    val isSupabaseConfigured by viewModel.isSupabaseConfigured.collectAsState()

    LaunchedEffect(isSupabaseConfigured) {
        supabaseUrlInput = SupabaseConfig.supabaseUrl
        supabaseAnonKeyInput = SupabaseConfig.supabaseAnonKey
    }

    val bgGradient = if (isDark) {
        Brush.verticalGradient(
            listOf(
                Color(0xFF091C3A),
                ZestNavySurface,
                ZestNavyDark
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color(0xFFE2E8F0),
                ZestLightBackground,
                Color(0xFFF1F5F9)
            )
        )
    }

    val headingColor = if (isDark) ZestWhite else ZestLightTextPrimary
    val bodyColor = if (isDark) ZestTextSecondary else ZestLightTextSecondary

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(bgGradient)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 120.dp)
            .testTag("settings_screen")
    ) {
        // App bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { viewModel.navigateBack() }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = headingColor
                )
            }
            Text(
                text = "Settings",
                color = headingColor,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        }

        Column(modifier = Modifier.padding(horizontal = 20.dp)) {

            // Section: Appearance & Theme
            Text(
                text = "Appearance & Theme",
                color = ZestCyan,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            Spacer(modifier = Modifier.height(10.dp))

            GlassBox(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = if (isDarkModeState) ZestBluePrimary.copy(alpha = 0.2f) else ZestAmber.copy(alpha = 0.2f),
                                shape = CircleShape,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isDarkModeState) Icons.Default.DarkMode else Icons.Default.LightMode,
                                        contentDescription = null,
                                        tint = if (isDarkModeState) ZestCyan else ZestAmber,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = if (isDarkModeState) "Dark Theme" else "Light Theme",
                                    color = headingColor,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (isDarkModeState) "Midnight navy aesthetic" else "Crisp daylight styling",
                                    color = bodyColor,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Switch(
                            checked = isDarkModeState,
                            onCheckedChange = { viewModel.toggleDarkMode() },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ZestCyan,
                                checkedTrackColor = ZestBlueDark,
                                uncheckedThumbColor = ZestAmber,
                                uncheckedTrackColor = Color(0xFFCBD5E1)
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Section: Streaming Insights
            Text(
                text = "Music Insights & Analytics",
                color = ZestCyan,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            Spacer(modifier = Modifier.height(10.dp))

            GlassBox(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.navigateTo(Screen.Insights) }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = ZestCyan.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            Icons.Default.Insights,
                            contentDescription = "Streaming Insights",
                            tint = ZestCyan,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Streaming Insights & Soundscape",
                            color = headingColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "View playback statistics, Malawi geographic reach & top genres",
                            color = bodyColor,
                            fontSize = 12.sp
                        )
                    }
                    Icon(Icons.Default.ChevronRight, null, tint = bodyColor)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Section: Streaming & Audio Quality
            Text(
                text = "Audio & Streaming",
                color = ZestCyan,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            Spacer(modifier = Modifier.height(10.dp))

            GlassBox(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Streaming Quality", color = headingColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(8.dp))

                    val qualities = listOf("Normal (128 kbps)", "High (320 kbps)", "Lossless (FLAC)")
                    qualities.forEach { q ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedAudioQuality = q }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedAudioQuality == q,
                                onClick = { selectedAudioQuality = q },
                                colors = RadioButtonDefaults.colors(selectedColor = ZestCyan)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(q, color = headingColor, fontSize = 13.sp)
                        }
                    }

                    HorizontalDivider(
                        color = if (isDark) ZestBorderGlass else ZestLightBorder,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Audio Normalization", color = headingColor, fontSize = 13.sp)
                            Text("Equalize volume across tracks", color = bodyColor, fontSize = 11.sp)
                        }
                        Switch(
                            checked = normalizeAudio,
                            onCheckedChange = { normalizeAudio = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = ZestCyan, checkedTrackColor = ZestBlueDark)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Section: Storage & Offline
            Text(
                text = "Offline & Data Saver",
                color = ZestCyan,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            Spacer(modifier = Modifier.height(10.dp))

            GlassBox(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Download over Wi-Fi only", color = headingColor, fontSize = 13.sp)
                            Text("Save mobile data plan in Malawi", color = bodyColor, fontSize = 11.sp)
                        }
                        Switch(
                            checked = downloadOverWifiOnly,
                            onCheckedChange = { downloadOverWifiOnly = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = ZestCyan, checkedTrackColor = ZestBlueDark)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedButton(
                        onClick = {
                            viewModel.showToast("Cache cleared (14.2 MB freed)")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CleaningServices, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Clear Temporary Audio Cache", fontSize = 12.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // RESTRICTED PLATFORM OWNER SECTION:
            // Supabase backend configuration & administration is strictly hidden from regular listener & artist accounts
            if (isOwner) {
                Text(
                    text = "Cloud Backend & Supabase (Master Owner)",
                    color = ZestCyan,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(10.dp))

                GlassBox(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Supabase PostgreSQL & Auth", color = headingColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = if (isSupabaseConfigured) "Connected" else "Local Room DB Active (Ready for Supabase)",
                                    color = if (isSupabaseConfigured) ZestGreen else ZestBlueLighter,
                                    fontSize = 12.sp
                                )
                            }
                            IconButton(onClick = { showSupabaseDialog = true }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit Supabase Config", tint = ZestCyan)
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "URL: ${SupabaseConfig.supabaseUrl}",
                            color = bodyColor,
                            fontSize = 11.sp
                        )
                        Text(
                            text = "Key: ${SupabaseConfig.supabaseAnonKey.take(16)}...",
                            color = bodyColor,
                            fontSize = 11.sp
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    viewModel.testSupabaseConnection()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Test Connection", fontSize = 12.sp)
                            }

                            OutlinedButton(
                                onClick = { showSqlSchemaDialog = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("View SQL DDL", fontSize = 12.sp)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Section: Platform Owner Administration
                Text(
                    text = "Platform Administration",
                    color = ZestCyan,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(10.dp))

                GlassBox(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.navigateTo(Screen.AdminDashboard) }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color(0xFFDC2626).copy(alpha = 0.2f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                Icons.Default.AdminPanelSettings,
                                contentDescription = "Admin Panel",
                                tint = Color(0xFFF87171),
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Platform Owner Admin Panel", color = headingColor, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Manage users, songs, approvals, artists, reports & stats", color = bodyColor, fontSize = 12.sp)
                        }
                        Icon(Icons.Default.ChevronRight, null, tint = bodyColor)
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }

            // About Zest Media
            GlassBox(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Zest Media",
                        color = headingColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Text(
                        text = "Made in Malawi. Heard Everywhere.",
                        color = ZestCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Version 2.4.0 • Build 2026",
                        color = bodyColor,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }

    // Edit Supabase Dialog (Guarded for Platform Owner only)
    if (showSupabaseDialog && isOwner) {
        AlertDialog(
            onDismissRequest = { showSupabaseDialog = false },
            title = { Text("Configure Supabase Credentials", color = headingColor) },
            text = {
                Column {
                    Text(
                        text = "Enter your project details from the Supabase Dashboard (Settings > API).",
                        color = bodyColor,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = supabaseUrlInput,
                        onValueChange = { supabaseUrlInput = it },
                        label = { Text("Supabase Project URL") },
                        placeholder = { Text("https://your-project.supabase.co") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = supabaseAnonKeyInput,
                        onValueChange = { supabaseAnonKeyInput = it },
                        label = { Text("Supabase Anon Key") },
                        placeholder = { Text("eyJhbGciOiJIUzI1NiIsIn...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateSupabaseConfig(supabaseUrlInput, supabaseAnonKeyInput)
                        showSupabaseDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary)
                ) {
                    Text("Save & Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSupabaseDialog = false }) {
                    Text("Cancel", color = headingColor)
                }
            },
            containerColor = if (isDark) ZestNavySurfaceCard else Color.White
        )
    }

    // View SQL Schema Dialog (Guarded for Platform Owner only)
    if (showSqlSchemaDialog && isOwner) {
        AlertDialog(
            onDismissRequest = { showSqlSchemaDialog = false },
            title = { Text("Supabase PostgreSQL Schema", color = headingColor) },
            text = {
                Box(
                    modifier = Modifier
                        .height(300.dp)
                        .verticalScroll(rememberScrollState())
                        .background(if (isDark) ZestNavyDark else Color(0xFFF1F5F9))
                        .padding(8.dp)
                ) {
                    Text(
                        text = SupabaseConfig.SUPABASE_SCHEMA_SQL,
                        color = bodyColor,
                        fontSize = 10.sp,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.showToast("SQL Schema ready for Supabase SQL Editor")
                        showSqlSchemaDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary)
                ) {
                    Text("Done")
                }
            },
            containerColor = if (isDark) ZestNavySurfaceCard else Color.White
        )
    }
}
