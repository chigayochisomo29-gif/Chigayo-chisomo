package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.UserRole
import com.example.ui.components.GlassBox
import com.example.ui.theme.*
import com.example.viewmodel.Screen
import com.example.viewmodel.ZestViewModel

@Composable
fun InsightsScreen(
    viewModel: ZestViewModel,
    modifier: Modifier = Modifier
) {
    BackHandler {
        viewModel.navigateBack()
    }

    val currentUser by viewModel.currentUser.collectAsState()
    val insights by viewModel.insightsData.collectAsState()
    val isDark = LocalIsDarkTheme.current
    val isArtist = currentUser?.role == UserRole.ARTIST
    val isOwner = viewModel.isPlatformOwner(currentUser)

    var selectedTimeframe by remember { mutableStateOf("30 Days") }
    val timeframes = listOf("7 Days", "30 Days", "All Time")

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

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(bgGradient)
            .statusBarsPadding()
            .padding(bottom = 120.dp)
            .testTag("insights_screen")
    ) {
        // App Bar
        item {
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Streaming Insights",
                        color = headingColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    Text(
                        text = if (isArtist) "Artist Analytics & Audience Growth" else if (isOwner) "Platform-Wide Telemetry" else "Personal Listening Soundscape",
                        color = ZestCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Surface(
                    color = if (isArtist) ZestCyan.copy(alpha = 0.15f) else ZestBluePrimary.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(
                        text = if (isArtist) "ARTIST" else if (isOwner) "OWNER" else "LISTENER",
                        color = if (isArtist) ZestCyan else ZestBluePrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Timeframe Selector Tabs
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                timeframes.forEach { tf ->
                    val isSelected = selectedTimeframe == tf
                    Surface(
                        color = if (isSelected) ZestBluePrimary else if (isDark) ZestNavySurfaceCard else Color.White,
                        shape = RoundedCornerShape(20.dp),
                        border = if (!isSelected) androidx.compose.foundation.BorderStroke(1.dp, if (isDark) ZestBorderGlass else ZestLightBorder) else null,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedTimeframe = tf }
                    ) {
                        Text(
                            text = tf,
                            color = if (isSelected) ZestWhite else bodyColor,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                }
            }
        }

        // Hero KPI Cards Grid
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricCard(
                        title = if (isArtist) "Total Track Plays" else "Tracks Streamed",
                        value = "${insights.totalStreamsCount.formatNumber()}",
                        trend = "+28% vs last month",
                        icon = Icons.Default.PlayCircle,
                        tint = ZestCyan,
                        modifier = Modifier.weight(1f),
                        isDark = isDark
                    )
                    MetricCard(
                        title = if (isArtist) "Monthly Listeners" else "Minutes Listened",
                        value = if (isArtist) "${insights.monthlyListeners.formatNumber()}" else "${insights.totalMinutesListened}m",
                        trend = "+19% active reach",
                        icon = Icons.Default.GraphicEq,
                        tint = ZestBluePrimary,
                        modifier = Modifier.weight(1f),
                        isDark = isDark
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricCard(
                        title = "Top Genre",
                        value = insights.topGenre,
                        trend = "42% of total playback",
                        icon = Icons.Default.MusicNote,
                        tint = ZestGreen,
                        modifier = Modifier.weight(1f),
                        isDark = isDark
                    )
                    MetricCard(
                        title = if (isArtist) "Est. Royalties" else "Peak Time",
                        value = if (isArtist) insights.estimatedEarningsMwK else "8:30 PM",
                        trend = if (isArtist) "Payout via Airtel/TNM" else "Evenings in Malawi",
                        icon = if (isArtist) Icons.Default.MonetizationOn else Icons.Default.Schedule,
                        tint = ZestAmber,
                        modifier = Modifier.weight(1f),
                        isDark = isDark
                    )
                }
            }
        }

        // Weekly Streaming Activity Chart
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                GlassBox(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Weekly Activity Pattern",
                                    color = headingColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = "Daily streams across Malawi (Mon – Sun)",
                                    color = bodyColor,
                                    fontSize = 11.sp
                                )
                            }
                            Surface(
                                color = ZestGreen.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.TrendingUp, null, tint = ZestGreen, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Peak: Sat", color = ZestGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // Visual Bar Chart
                        val maxStream = (insights.weeklyStreams.maxOfOrNull { it.streams } ?: 10000).toFloat()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            insights.weeklyStreams.forEach { point ->
                                val barHeight = (point.streams / maxStream).coerceIn(0.15f, 1f)
                                val isPeak = point.streams == (insights.weeklyStreams.maxOfOrNull { it.streams } ?: 0)
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = "${point.streams / 1000}k",
                                        color = if (isPeak) ZestCyan else bodyColor,
                                        fontSize = 9.sp,
                                        fontWeight = if (isPeak) FontWeight.Bold else FontWeight.Normal
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(22.dp)
                                            .fillMaxHeight(barHeight)
                                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                            .background(
                                                if (isPeak) Brush.verticalGradient(listOf(ZestCyan, ZestBluePrimary))
                                                else Brush.verticalGradient(
                                                    listOf(
                                                        ZestBluePrimary.copy(alpha = 0.7f),
                                                        if (isDark) ZestNavySurfaceElevated else Color(0xFFCBD5E1)
                                                    )
                                                )
                                            )
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = point.day,
                                        color = if (isPeak) headingColor else bodyColor,
                                        fontSize = 11.sp,
                                        fontWeight = if (isPeak) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Malawian Geographic Reach
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                GlassBox(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Top Malawian Cities & Reach",
                                color = headingColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Icon(Icons.Default.LocationOn, null, tint = ZestCyan, modifier = Modifier.size(18.dp))
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        insights.cities.forEach { city ->
                            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = city.city,
                                            color = headingColor,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "• ${city.region}",
                                            color = bodyColor,
                                            fontSize = 11.sp
                                        )
                                    }
                                    Text(
                                        text = "${city.percentage}% (${city.totalStreams})",
                                        color = ZestCyan,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { city.percentage / 100f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape),
                                    color = ZestCyan,
                                    trackColor = if (isDark) ZestNavySurfaceElevated else Color(0xFFE2E8F0)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Genre Breakdown
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                GlassBox(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Malawi Soundscape by Genre",
                            color = headingColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        insights.genres.forEach { genre ->
                            val gColor = Color(genre.colorHex)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(gColor)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = genre.name,
                                    color = headingColor,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                LinearProgressIndicator(
                                    progress = { genre.percentage / 100f },
                                    modifier = Modifier
                                        .width(100.dp)
                                        .height(6.dp)
                                        .clip(CircleShape),
                                    color = gColor,
                                    trackColor = if (isDark) ZestNavySurfaceElevated else Color(0xFFE2E8F0)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "${genre.percentage}%",
                                    color = headingColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Artist / Listener Action Card
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                if (isArtist) {
                    Surface(
                        color = ZestBluePrimary.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(16.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, ZestBluePrimary.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Verified, null, tint = ZestCyan, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Malawian Artist Monetization Program",
                                    color = headingColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Streams on Zest Media automatically generate local revenue. Payouts are distributed to verified Malawian mobile money wallets (Airtel Money & Mpamba) on the 1st of every month.",
                                color = bodyColor,
                                fontSize = 12.sp,
                                lineHeight = 16.sp
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { viewModel.navigateTo(Screen.UploadMusic) },
                                colors = ButtonDefaults.buttonColors(containerColor = ZestBluePrimary),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.CloudUpload, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Upload Another Single", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    Surface(
                        color = ZestCyan.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(16.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, ZestCyan.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Celebration, null, tint = ZestCyan, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "2026 Malawi Super Fan Status",
                                    color = headingColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "You are in the top 5% of active Afro-Pop and Gospel music listeners in Malawi! Keep streaming to support local artists from Lilongwe, Blantyre, and Mzuzu.",
                                color = bodyColor,
                                fontSize = 12.sp,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricCard(
    title: String,
    value: String,
    trend: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    isDark: Boolean = true
) {
    val headingColor = if (isDark) ZestWhite else ZestLightTextPrimary
    val bodyColor = if (isDark) ZestTextSecondary else ZestLightTextSecondary

    GlassBox(modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = tint.copy(alpha = 0.15f),
                    shape = CircleShape,
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = value,
                color = headingColor,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = title,
                color = bodyColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = trend,
                color = tint,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private fun Int.formatNumber(): String {
    return String.format("%,d", this)
}
