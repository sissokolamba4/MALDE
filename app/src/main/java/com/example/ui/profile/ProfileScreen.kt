package com.example.ui.profile

import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.model.UserProfile
import com.example.data.model.VideoItem
import com.example.i18n.LocalAppStrings
import com.example.ui.components.UserAvatar
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.MidnightCanvas
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.MidnightSurfaceVariant
import com.example.ui.theme.NeonCyan

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    profile: UserProfile,
    isOwnProfile: Boolean,
    isFollowing: Boolean,
    userVideos: List<VideoItem>,
    favoriteVideos: List<VideoItem>,
    userEmail: String = "",
    onBack: (() -> Unit)? = null,
    onOpenSettingsAndSearch: () -> Unit,
    onUpdateAvatar: (String) -> Unit,
    onUpdateStatusVideo: (String) -> Unit,
    onTogglePublicAccount: (Boolean) -> Unit = {},
    onFollowToggle: () -> Unit,
    onMessageUser: () -> Unit = {},
    onBlockUser: () -> Unit = {},
    onReportUser: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableStateOf(0) } // 0 = Videos, 1 = Favorites
    var playingVideoUrl by remember { mutableStateOf<String?>(null) }

    // Zero-permission Photo Picker for profile avatar
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUpdateAvatar(uri.toString())
        }
    }

    // Zero-permission Video Picker for profile status video
    val statusVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUpdateStatusVideo(uri.toString())
        }
    }

    Scaffold(
        containerColor = MidnightCanvas,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.close, tint = Color.White)
                        }
                    }
                },
                title = {
                    Text(
                        text = "@${profile.username}",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                },
                actions = {
                    if (isOwnProfile) {
                        // Required "trois traits" (≡) menu button at top of Profile
                        IconButton(
                            onClick = onOpenSettingsAndSearch,
                            modifier = Modifier.testTag("profile_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = strings.settingsTitle,
                                tint = Color.White
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MidnightCanvas)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Header: Avatar (with status video ring) + Persistent Counters
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                UserAvatar(
                    username = profile.username,
                    avatarUrl = profile.avatarUrl,
                    size = 86.dp,
                    hasStatusVideo = !profile.statusVideoUrl.isNullOrBlank(),
                    onAvatarClick = {
                        if (!profile.statusVideoUrl.isNullOrBlank()) {
                            playingVideoUrl = profile.statusVideoUrl
                        } else if (isOwnProfile) {
                            statusVideoLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        }
                    }
                )

                if (isOwnProfile && userEmail.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Email,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = userEmail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else if (!isOwnProfile && !profile.publicAccount) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = ElectricCoral,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = strings.privateAccountLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = ElectricCoral
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Persistent counters: Suivis / Abonnés / J'aime
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ProfileStatItem(count = profile.followingCount, label = strings.followingLabel)
                    ProfileStatItem(count = profile.followersCount, label = strings.followersLabel)
                    ProfileStatItem(count = profile.totalLikesCount, label = strings.likesLabel)
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (isOwnProfile) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("edit_avatar_button")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.pickPhotoButton, maxLines = 1)
                            }
                            Button(
                                onClick = {
                                    statusVideoLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("publish_status_video_button")
                            ) {
                                Icon(Icons.Default.PlayCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.profileStatusVideoButton, maxLines = 1)
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MidnightSurface,
                            border = BorderStroke(1.dp, MidnightSurfaceVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (profile.publicAccount) Icons.Default.Public else Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = if (profile.publicAccount) NeonCyan else ElectricCoral,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = strings.accountVisibilityTitle,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color.White
                                        )
                                        Text(
                                            text = if (profile.publicAccount) strings.publicAccountLabel else strings.privateAccountLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (profile.publicAccount) NeonCyan else ElectricCoral
                                        )
                                    }
                                }
                                Switch(
                                    checked = profile.publicAccount,
                                    onCheckedChange = onTogglePublicAccount,
                                    modifier = Modifier.testTag("account_visibility_switch")
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = onFollowToggle,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isFollowing) MidnightSurfaceVariant else ElectricCoral
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("profile_follow_button")
                            ) {
                                Text(if (isFollowing) strings.followingLabel else "+ ${strings.followersLabel}")
                            }
                            OutlinedButton(
                                onClick = onMessageUser,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("profile_message_button")
                            ) {
                                Icon(Icons.Default.Chat, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.messageUserButton, color = Color.White)
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = onBlockUser,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(strings.blockUserButton)
                            }
                            OutlinedButton(
                                onClick = onReportUser,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(strings.reportUserButton, color = ElectricCoral)
                            }
                        }
                    }
                }
            }

            // Tabs: Videos & Favoris
            if (isOwnProfile) {
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MidnightCanvas,
                    contentColor = ElectricCoral
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("${strings.videosTab} (${userVideos.size})") },
                        icon = { Icon(Icons.Default.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("profile_videos_tab")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("${strings.favoritesTab} (${favoriteVideos.size})") },
                        icon = { Icon(Icons.Default.Bookmark, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("profile_favorites_tab")
                    )
                }
            }

            val displayedVideos = if (!isOwnProfile || selectedTab == 0) userVideos else favoriteVideos

            if (!isOwnProfile && !profile.publicAccount && !isFollowing) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MidnightSurface,
                        border = BorderStroke(1.dp, MidnightSurfaceVariant)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = ElectricCoral,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = strings.privateAccountNotice,
                                style = MaterialTheme.typography.bodyLarge,
                                color = Color.White
                            )
                        }
                    }
                }
            } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(displayedVideos, key = { it.id }) { video ->
                    val thumbRes = if (video.thumbnailKey == "urban_night") {
                        R.drawable.img_clip_urban_night
                    } else {
                        R.drawable.img_clip_neon_dance
                    }
                    Box(
                        modifier = Modifier
                            .aspectRatio(9f / 14f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MidnightSurface)
                            .clickable { playingVideoUrl = video.videoUrl }
                    ) {
                        Image(
                            painter = painterResource(id = thumbRes),
                            contentDescription = video.caption,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                                    )
                                )
                        )
                        if (video.visibility == "followers_only") {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = strings.visibilityFollowersOnly,
                                tint = NeonCyan,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(16.dp)
                            )
                        }
                        // Views count displayed directly on each video
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Visibility,
                                contentDescription = strings.viewsLabel,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${video.viewsCount}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
            }
        }
    }

    val urlToPlay = playingVideoUrl
    if (urlToPlay != null) {
        VideoPlaybackDialog(
            videoUrl = urlToPlay,
            onDismiss = { playingVideoUrl = null }
        )
    }
}

@Composable
private fun ProfileStatItem(count: Long, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun VideoPlaybackDialog(
    videoUrl: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val player = remember(videoUrl) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.parse(videoUrl)))
            repeatMode = Player.REPEAT_MODE_ONE
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) {
        onDispose { player.release() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = true
                        this.player = player
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
            ) {
                Surface(shape = RoundedCornerShape(50), color = MidnightSurface.copy(alpha = 0.75f)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = Color.White,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        }
    }
}
