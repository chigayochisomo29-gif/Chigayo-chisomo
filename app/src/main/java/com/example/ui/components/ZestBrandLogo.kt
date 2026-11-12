package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.ZestBlack
import com.example.ui.theme.ZestBluePrimary
import com.example.ui.theme.ZestBorderSubtle
import com.example.ui.theme.ZestTextSecondary
import com.example.ui.theme.ZestWhite

/**
 * Official Zest Media Malawi logo mark using the bundled ic_zest_brand asset.
 */
@Composable
fun ZestBrandLogo(
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    showCircularBadge: Boolean = true
) {
    Surface(
        modifier = modifier.size(size),
        shape = if (showCircularBadge) CircleShape else RoundedCornerShape(12.dp),
        color = ZestBlack,
        border = BorderStroke(1.dp, ZestBluePrimary.copy(alpha = 0.35f))
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_zest_brand),
            contentDescription = "Zest Media Malawi Logo",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(if (showCircularBadge) CircleShape else RoundedCornerShape(12.dp))
        )
    }
}

/**
 * Compact header brand lockup showing the official Zest Media logo and crisp wordmark.
 */
@Composable
fun ZestHeaderBrandLockup(
    modifier: Modifier = Modifier,
    subtitle: String? = "MALAWI"
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        ZestBrandLogo(size = 34.dp, showCircularBadge = true)
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(
                text = "Zest Media",
                color = ZestWhite,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 17.sp,
                letterSpacing = (-0.3).sp
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = ZestBluePrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    letterSpacing = 1.6.sp
                )
            }
        }
    }
}
