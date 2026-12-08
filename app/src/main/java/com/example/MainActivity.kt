package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.PersistentBottomSheetPlayer
import com.example.ui.components.SleepTimerDialog
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.viewmodel.Screen
import com.example.viewmodel.ZestViewModel
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val viewModel: ZestViewModel by viewModels()

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleOAuthCallbackUri(intent.data)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewModel.handleOAuthCallbackUri(intent?.data)
        enableEdgeToEdge()
        setContent {
            val isDarkTheme by viewModel.isDarkTheme.collectAsState()
            val currentScreen by viewModel.currentScreen.collectAsState()
            val toastMessage by viewModel.toastMessage.collectAsState()
            val showSleepTimerModal by viewModel.showSleepTimerModal.collectAsState()

            // Handle system back navigation
            BackHandler {
                if (!viewModel.navigateBack()) {
                    finish()
                }
            }

            // Auto dismiss toast after 3 seconds
            LaunchedEffect(toastMessage) {
                if (toastMessage != null) {
                    delay(3000)
                    viewModel.clearToast()
                }
            }

            var showSplashScreen by remember { mutableStateOf(true) }

            ZestMediaTheme(darkTheme = isDarkTheme) {
                if (showSplashScreen) {
                    AnimatedSplashScreen(
                        onSplashFinished = { showSplashScreen = false }
                    )
                } else {
                    // Sleep Timer Dialog
                    if (showSleepTimerModal) {
                        SleepTimerDialog(
                            viewModel = viewModel,
                            onDismiss = { viewModel.showSleepTimerModal.value = false }
                        )
                    }

            val currentUser by viewModel.currentUser.collectAsState()
            val isOnline by viewModel.isOnline.collectAsState()
            val isOwner = viewModel.isPlatformOwner(currentUser)
            val isArtist = currentUser != null && (currentUser?.isArtist == true || currentUser?.role == com.example.data.model.UserRole.ARTIST) && !isOwner

            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("main_activity_scaffold"),
                bottomBar = {
                    // Show clean 5-tab bottom navigation bar on top-level tabs
                    val isBottomBarVisible = when (currentScreen) {
                        Screen.Home, Screen.Charts, Screen.Search, Screen.Feed, Screen.Library -> true
                        else -> false
                    }

                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Persistent Mini/Expanded Audio Player
                        PersistentBottomSheetPlayer(viewModel = viewModel)

                        if (isBottomBarVisible) {
                            HorizontalDivider(color = ZestBorderSubtle, thickness = 0.6.dp)
                            NavigationBar(
                                containerColor = if (isDarkTheme) ZestCharcoalNav else MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp,
                                modifier = Modifier.testTag("main_navigation_bar")
                            ) {
                                val navColors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ZestBluePrimary,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    indicatorColor = ZestBluePrimary.copy(alpha = 0.18f)
                                )
                                NavigationBarItem(
                                    selected = currentScreen == Screen.Home,
                                    onClick = { viewModel.navigateTo(Screen.Home) },
                                    icon = { Icon(Icons.Default.Explore, contentDescription = "Discover") },
                                    label = { Text("Discover", fontSize = 10.sp, maxLines = 1) },
                                    colors = navColors
                                )
                                NavigationBarItem(
                                    selected = currentScreen == Screen.Charts,
                                    onClick = { viewModel.navigateTo(Screen.Charts) },
                                    icon = { Icon(Icons.AutoMirrored.Filled.TrendingUp, contentDescription = "Charts") },
                                    label = { Text("Charts", fontSize = 10.sp, maxLines = 1) },
                                    colors = navColors
                                )
                                NavigationBarItem(
                                    selected = currentScreen == Screen.Search,
                                    onClick = { viewModel.navigateTo(Screen.Search) },
                                    icon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                                    label = { Text("Search", fontSize = 10.sp, maxLines = 1) },
                                    colors = navColors
                                )
                                NavigationBarItem(
                                    selected = currentScreen == Screen.Feed,
                                    onClick = { viewModel.navigateTo(Screen.Feed) },
                                    icon = { Icon(Icons.Default.DynamicFeed, contentDescription = "Feed") },
                                    label = { Text("Feed", fontSize = 10.sp, maxLines = 1) },
                                    colors = navColors
                                )
                                NavigationBarItem(
                                    selected = currentScreen == Screen.Library,
                                    onClick = { viewModel.navigateTo(Screen.Library) },
                                    icon = { Icon(Icons.Default.LibraryMusic, contentDescription = "My Library") },
                                    label = { Text("My Library", fontSize = 10.sp, maxLines = 1) },
                                    colors = navColors
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            AnimatedVisibility(visible = !isOnline) {
                                Surface(
                                    color = ZestBlueDeep.copy(alpha = 0.92f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("offline_mode_banner")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CloudOff,
                                            contentDescription = "Offline Mode",
                                            tint = ZestCyan,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Offline mode - Using cached Room catalog & play history",
                                            color = ZestWhite,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        // Main Screen Routing
                        when (val screen = currentScreen) {
                            is Screen.Home -> HomeScreen(viewModel = viewModel)
                            is Screen.Charts -> ChartsScreen(viewModel = viewModel)
                            is Screen.Search -> SearchScreen(viewModel = viewModel)
                            is Screen.Feed -> FeedScreen(viewModel = viewModel)
                            is Screen.Library -> LibraryScreen(viewModel = viewModel)
                            is Screen.Insights -> InsightsScreen(viewModel = viewModel)
                            is Screen.Profile -> UserProfileScreen(viewModel = viewModel)
                            is Screen.Settings -> SettingsScreen(viewModel = viewModel)
                            is Screen.AdminDashboard -> AdminDashboardScreen(viewModel = viewModel)
                            is Screen.CreatorEarnings -> CreatorEarningsScreen(viewModel = viewModel, initialArtistId = screen.artistId)
                            is Screen.Downloads -> DownloadsScreen(viewModel = viewModel)
                            is Screen.ArtistDetail -> ArtistProfileScreen(artistId = screen.artistId, viewModel = viewModel)
                            is Screen.Login -> SignInScreen(viewModel = viewModel)
                            is Screen.SignUp -> SignUpScreen(viewModel = viewModel)
                            is Screen.VerifyOtp -> VerifyOtpScreen(email = screen.email, flowType = screen.flowType, viewModel = viewModel)
                            is Screen.UploadMusic -> UploadMusicScreen(viewModel = viewModel)
                            is Screen.PlatformRevenue -> PlatformRevenueScreen(viewModel = viewModel)
                            is Screen.Wallet -> CreatorEarningsScreen(viewModel = viewModel)
                            else -> HomeScreen(viewModel = viewModel)
                        }
                            }
                        }

                        // Floating Toast Message
                        AnimatedVisibility(
                            visible = toastMessage != null,
                            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
                            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 16.dp, start = 20.dp, end = 20.dp)
                        ) {
                            if (toastMessage != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.inverseSurface,
                                    shadowElevation = 8.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Info,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.inverseOnSurface,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = toastMessage!!,
                                            color = MaterialTheme.colorScheme.inverseOnSurface,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
}
