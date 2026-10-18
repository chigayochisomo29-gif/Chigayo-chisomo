package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.UserRole
import com.example.ui.components.FullScreenPlayerSheet
import com.example.ui.components.PersistentBottomSheetPlayer
import com.example.ui.components.PersistentMiniPlayer
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.viewmodel.Screen
import com.example.viewmodel.ZestViewModel
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: ZestViewModel = viewModel()
            val isDarkMode by viewModel.isDarkMode.collectAsState()
            ZestMediaTheme(isDarkTheme = isDarkMode) {
                ZestMediaApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun ZestMediaApp(viewModel: ZestViewModel) {
    val currentScreen by viewModel.currentScreen.collectAsState()
    val currentPlayingSong by viewModel.currentPlayingSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val currentPosMs by viewModel.currentPositionMs.collectAsState()
    val durationMs by viewModel.durationMs.collectAsState()
    val volume by viewModel.volume.collectAsState()
    val isShuffling by viewModel.isShuffling.collectAsState()
    val isRepeating by viewModel.isRepeating.collectAsState()
    val isFullScreenPlayerOpen by viewModel.isFullScreenPlayerOpen.collectAsState()
    val playbackQueue by viewModel.playbackQueue.collectAsState()
    val toastMessage by viewModel.toastMessage.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()

    val progress = (currentPosMs.toFloat() / durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)

    // Handle back button
    BackHandler(enabled = currentScreen !is Screen.Home && currentScreen !is Screen.Splash && currentScreen !is Screen.Login) {
        viewModel.navigateBack()
    }

    // Auto-dismiss toast
    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2800)
            viewModel.dismissToast()
        }
    }

    val hideBottomNavScreens = setOf(
        Screen.Splash::class,
        Screen.Login::class,
        Screen.SignUp::class,
        Screen.VerifyOtp::class,
        Screen.ForgotPassword::class,
        Screen.ResetPassword::class,
        Screen.AdminDashboard::class
    )
    val shouldShowBottomNav = currentScreen::class !in hideBottomNavScreens

    val isDark = LocalIsDarkTheme.current

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (shouldShowBottomNav) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    // Persistent Mini Player (Docked right above the bottom navigation bar)
                    if (currentPlayingSong != null && !isFullScreenPlayerOpen) {
                        PersistentBottomSheetPlayer(
                            song = currentPlayingSong,
                            isPlaying = isPlaying,
                            currentPosMs = currentPosMs,
                            durationMs = durationMs,
                            volume = volume,
                            isShuffling = isShuffling,
                            isRepeating = isRepeating,
                            queue = playbackQueue,
                            isExpanded = false,
                            onExpandChange = { viewModel.setFullScreenPlayer(it) },
                            onPlayPause = { viewModel.togglePlayPause() },
                            onPrevious = { viewModel.skipPrevious() },
                            onNext = { viewModel.skipNext() },
                            onSeek = { viewModel.seekTo(it) },
                            onVolumeChange = { viewModel.setVolume(it) },
                            onToggleShuffle = { viewModel.toggleShuffle() },
                            onToggleRepeat = { viewModel.toggleRepeat() },
                            onLikeClick = { currentPlayingSong?.let { viewModel.toggleLike(it) } },
                            onDownloadClick = { currentPlayingSong?.let { viewModel.downloadSong(it) } },
                            onSongSelectFromQueue = { viewModel.playSong(it, playbackQueue) }
                        )
                    }

                    // Bottom Navigation Bar
                    NavigationBar(
                        containerColor = if (isDark) ZestNavySurfaceCard else Color.White,
                        tonalElevation = 8.dp,
                        modifier = Modifier.testTag("bottom_nav_bar")
                    ) {
                        NavigationBarItem(
                            selected = currentScreen is Screen.Home,
                            onClick = { viewModel.navigateTo(Screen.Home) },
                            icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                            label = { Text("Home", fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ZestCyan,
                                selectedTextColor = ZestCyan,
                                unselectedIconColor = ZestTextSecondary,
                                unselectedTextColor = ZestTextSecondary,
                                indicatorColor = ZestNavySurfaceElevated
                            )
                        )

                        NavigationBarItem(
                            selected = currentScreen is Screen.Search,
                            onClick = { viewModel.navigateTo(Screen.Search) },
                            icon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                            label = { Text("Search", fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ZestCyan,
                                selectedTextColor = ZestCyan,
                                unselectedIconColor = ZestTextSecondary,
                                unselectedTextColor = ZestTextSecondary,
                                indicatorColor = ZestNavySurfaceElevated
                            )
                        )

                        NavigationBarItem(
                            selected = currentScreen is Screen.Library,
                            onClick = { viewModel.navigateTo(Screen.Library) },
                            icon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = "Library") },
                            label = { Text("Library", fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ZestCyan,
                                selectedTextColor = ZestCyan,
                                unselectedIconColor = ZestTextSecondary,
                                unselectedTextColor = ZestTextSecondary,
                                indicatorColor = ZestNavySurfaceElevated
                            )
                        )

                        NavigationBarItem(
                            selected = currentScreen is Screen.UploadMusic,
                            onClick = { viewModel.navigateTo(Screen.UploadMusic) },
                            icon = {
                                BadgedBox(
                                    badge = {
                                        if (currentUser?.role == UserRole.ARTIST) {
                                            Badge(containerColor = ZestCyan) {
                                                Text("★", fontSize = 9.sp, color = ZestNavyDark)
                                            }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.CloudUpload, contentDescription = "Upload")
                                }
                            },
                            label = { Text("Upload", fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ZestCyan,
                                selectedTextColor = ZestCyan,
                                unselectedIconColor = ZestTextSecondary,
                                unselectedTextColor = ZestTextSecondary,
                                indicatorColor = ZestNavySurfaceElevated
                            )
                        )

                        NavigationBarItem(
                            selected = currentScreen is Screen.UserProfile,
                            onClick = { viewModel.navigateTo(Screen.UserProfile) },
                            icon = { Icon(Icons.Default.Person, contentDescription = "Profile") },
                            label = { Text("Profile", fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ZestCyan,
                                selectedTextColor = ZestCyan,
                                unselectedIconColor = ZestTextSecondary,
                                unselectedTextColor = ZestTextSecondary,
                                indicatorColor = ZestNavySurfaceElevated
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (shouldShowBottomNav) innerPadding.calculateBottomPadding() else 0.dp)
        ) {
            // Screen switcher
            when (val screen = currentScreen) {
                is Screen.Splash -> SplashScreen(viewModel = viewModel)
                is Screen.Login -> LoginScreen(viewModel = viewModel)
                is Screen.SignUp -> SignUpScreen(viewModel = viewModel)
                is Screen.VerifyOtp -> VerifyOtpScreen(viewModel = viewModel, screen = screen)
                is Screen.ForgotPassword -> ForgotPasswordScreen(viewModel = viewModel)
                is Screen.ResetPassword -> ResetPasswordScreen(viewModel = viewModel, screen = screen)
                is Screen.Home -> HomeScreen(viewModel = viewModel)
                is Screen.Search -> SearchScreen(viewModel = viewModel)
                is Screen.SongDetails -> SongDetailScreen(viewModel = viewModel)
                is Screen.ArtistProfile -> ArtistProfileScreen(viewModel = viewModel)
                is Screen.ArtistDiscovery -> ArtistDiscoveryScreen(viewModel = viewModel)
                is Screen.PlaylistDetails -> PlaylistScreen(viewModel = viewModel)
                is Screen.Library -> LibraryScreen(viewModel = viewModel)
                is Screen.Downloads -> DownloadsScreen(viewModel = viewModel)
                is Screen.UploadMusic -> UploadScreen(viewModel = viewModel)
                is Screen.UserProfile -> UserProfileScreen(viewModel = viewModel)
                is Screen.Settings -> SettingsScreen(viewModel = viewModel)
                is Screen.Insights -> InsightsScreen(viewModel = viewModel)
                is Screen.AdminDashboard -> AdminDashboardScreen(viewModel = viewModel)
            }

            // Floating Toast notification
            AnimatedVisibility(
                visible = toastMessage != null,
                enter = fadeIn() + slideInVertically(initialOffsetY = { -40 }),
                exit = fadeOut() + slideOutVertically(targetOffsetY = { -40 }),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 16.dp, start = 20.dp, end = 20.dp)
            ) {
                Surface(
                    color = ZestNavySurfaceCard.copy(alpha = 0.95f),
                    shape = RoundedCornerShape(20.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ZestBorderGlass),
                    shadowElevation = 8.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = ZestCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = toastMessage ?: "",
                            color = ZestWhite,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Persistent Bottom Sheet Music Player (Expanded view)
            if (isFullScreenPlayerOpen && currentPlayingSong != null) {
                PersistentBottomSheetPlayer(
                    song = currentPlayingSong,
                    isPlaying = isPlaying,
                    currentPosMs = currentPosMs,
                    durationMs = durationMs,
                    volume = volume,
                    isShuffling = isShuffling,
                    isRepeating = isRepeating,
                    queue = playbackQueue,
                    isExpanded = true,
                    onExpandChange = { viewModel.setFullScreenPlayer(it) },
                    onPlayPause = { viewModel.togglePlayPause() },
                    onPrevious = { viewModel.skipPrevious() },
                    onNext = { viewModel.skipNext() },
                    onSeek = { viewModel.seekTo(it) },
                    onVolumeChange = { viewModel.setVolume(it) },
                    onToggleShuffle = { viewModel.toggleShuffle() },
                    onToggleRepeat = { viewModel.toggleRepeat() },
                    onLikeClick = { currentPlayingSong?.let { viewModel.toggleLike(it) } },
                    onDownloadClick = { currentPlayingSong?.let { viewModel.downloadSong(it) } },
                    onSongSelectFromQueue = { viewModel.playSong(it, playbackQueue) }
                )
            }
        }
    }
}
