package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.MidnightSurfaceVariant
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.WarmAmber

@Composable
fun UserAvatar(
    username: String,
    avatarUrl: String?,
    size: Dp = 48.dp,
    hasStatusVideo: Boolean = false,
    showFollowPlus: Boolean = false,
    isFollowing: Boolean = false,
    onAvatarClick: (() -> Unit)? = null,
    onFollowClick: (() -> Unit)? = null
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(size + if (showFollowPlus) 12.dp else 0.dp)
    ) {
        val borderBrush = if (hasStatusVideo) {
            Brush.linearGradient(listOf(ElectricCoral, NeonCyan, WarmAmber))
        } else {
            Brush.linearGradient(listOf(Color.White.copy(alpha = 0.7f), Color.White.copy(alpha = 0.7f)))
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(MidnightSurfaceVariant)
                .border(width = if (hasStatusVideo) 2.5.dp else 1.5.dp, brush = borderBrush, shape = CircleShape)
                .then(
                    if (onAvatarClick != null) {
                        Modifier.clickable(onClick = onAvatarClick)
                    } else Modifier
                )
        ) {
            if (!avatarUrl.isNullOrBlank()) {
                AsyncImage(
                    model = avatarUrl,
                    contentDescription = username,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(2.dp)
                        .clip(CircleShape)
                )
            } else {
                Text(
                    text = username.take(2).uppercase().ifBlank { "KF" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }

        if (showFollowPlus && onFollowClick != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = 2.dp)
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onFollowClick)
                    .testTag("follow_plus_button")
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isFollowing) NeonCyan else ElectricCoral,
                    shadowElevation = 4.dp,
                    modifier = Modifier.size(22.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isFollowing) Icons.Default.Check else Icons.Default.Add,
                            contentDescription = if (isFollowing) "Following" else "Follow",
                            tint = if (isFollowing) Color.Black else Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}
