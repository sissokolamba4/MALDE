package com.example.ui.feed

import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.model.Conversation
import com.example.data.model.LiveStream
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.VideoComment
import com.example.data.model.VideoItem
import com.example.i18n.LocalAppStrings
import com.example.ui.components.UserAvatar
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.MidnightCanvas
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.MidnightSurfaceVariant
import com.example.ui.theme.NeonCyan
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoFeedScreen(
    feedState: UiState<List<VideoItem>>,
    activeLives: List<LiveStream>,
    currentUserId: String,
    followingIds: Set<String>,
    likedVideoIds: Set<String>,
    favoriteVideoIds: Set<String>,
    likedCommentIds: Set<String>,
    comments: List<VideoComment>,
    conversations: List<Conversation>,
    activeUsers: List<UserProfile>,
    isMuted: Boolean,
    isFeedVisible: Boolean,
    onToggleMute: () -> Unit,
    onRecordView: (String) -> Unit,
    onFollowCreator: (String) -> Unit,
    onLikeVideo: (VideoItem, (Boolean) -> Unit) -> Unit,
    onToggleFavorite: (String, (Boolean) -> Unit) -> Unit,
    onOpenComments: (String?) -> Unit,
    onAddComment: (VideoItem, String, () -> Unit) -> Unit,
    onLikeComment: (VideoComment) -> Unit,
    onShareToConversation: (Conversation, VideoItem) -> Unit,
    onShareToUser: (UserProfile, VideoItem) -> Unit,
    onIncrementExternalShare: (String) -> Unit,
    onOpenCreatorProfile: (String) -> Unit,
    onLoadStarterClips: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeCommentVideo by remember { mutableStateOf<VideoItem?>(null) }
    var activeShareVideo by remember { mutableStateOf<VideoItem?>(null) }
    var activeLiveViewer by remember { mutableStateOf<LiveStream?>(null) }

    // Single shared ExoPlayer guarantees NEVER two videos play simultaneously!
    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                exoPlayer.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            exoPlayer.release()
        }
    }

    LaunchedEffect(isFeedVisible) {
        if (!isFeedVisible) {
            exoPlayer.pause()
        } else if (exoPlayer.mediaItemCount > 0) {
            exoPlayer.play()
        }
    }

    Scaffold(
        containerColor = MidnightCanvas,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            when (feedState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(strings.loading, color = Color.White)
                    }
                }
                is UiState.Error -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                            Text(feedState.message, color = ElectricCoral)
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(onClick = onLoadStarterClips) { Text(strings.retry) }
                        }
                    }
                }
                is UiState.Success -> {
                    val videos = feedState.data
                    if (videos.isEmpty()) {
                        EmptyFeedCard(
                            onLoadStarterClips = onLoadStarterClips,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        val pagerState = rememberPagerState(pageCount = { videos.size })
                        var userPaused by remember { mutableStateOf(false) }
                        val viewedIds = remember { mutableSetOf<String>() }

                        val currentVideo = videos.getOrNull(pagerState.currentPage)
                        LaunchedEffect(currentVideo?.id, isFeedVisible) {
                            userPaused = false
                            if (currentVideo != null && isFeedVisible) {
                                exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(currentVideo.videoUrl)))
                                exoPlayer.prepare()
                                exoPlayer.volume = if (!currentVideo.hasSound || isMuted) 0f else 1f
                                exoPlayer.playWhenReady = true
                                if (viewedIds.add(currentVideo.id)) {
                                    onRecordView(currentVideo.id)
                                }
                            } else {
                                exoPlayer.pause()
                            }
                        }

                        LaunchedEffect(isMuted, currentVideo?.hasSound) {
                            val active = currentVideo
                            exoPlayer.volume = if (active == null || !active.hasSound || isMuted) 0f else 1f
                        }

                        VerticalPager(
                            state = pagerState,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("video_vertical_pager")
                        ) { page ->
                            val video = videos[page]
                            val isCurrentPage = page == pagerState.currentPage
                            val isLiked = video.id in likedVideoIds
                            val isFavorited = video.id in favoriteVideoIds
                            val isFollowing = video.userId in followingIds
                            val creatorProfile = activeUsers.firstOrNull { it.id == video.userId }

                            VideoFeedPage(
                                video = video,
                                exoPlayer = exoPlayer,
                                isCurrentPage = isCurrentPage,
                                isPaused = userPaused && isCurrentPage,
                                isMuted = isMuted,
                                isLiked = isLiked,
                                isFavorited = isFavorited,
                                isFollowing = isFollowing,
                                isOwnVideo = video.userId == currentUserId,
                                hasStatusVideo = !creatorProfile?.statusVideoUrl.isNullOrBlank(),
                                onSingleTap = {
                                    if (isCurrentPage) {
                                        userPaused = !userPaused
                                        if (userPaused) exoPlayer.pause() else exoPlayer.play()
                                    }
                                },
                                onDoubleTap = {
                                    onLikeVideo(video) { newlyLiked ->
                                        if (!newlyLiked) {
                                            scope.launch {
                                                snackbarHostState.showSnackbar(strings.alreadyLikedNotice)
                                            }
                                        }
                                    }
                                },
                                onToggleMute = onToggleMute,
                                onFollowClick = {
                                    if (!isFollowing) onFollowCreator(video.userId)
                                },
                                onLikeButtonClick = {
                                    onLikeVideo(video) { newlyLiked ->
                                        if (!newlyLiked) {
                                            scope.launch {
                                                snackbarHostState.showSnackbar(strings.alreadyLikedNotice)
                                            }
                                        }
                                    }
                                },
                                onCommentClick = {
                                    activeCommentVideo = video
                                    onOpenComments(video.id)
                                },
                                onFavoriteClick = {
                                    onToggleFavorite(video.id) { added ->
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                if (added) strings.savedToFavorites else strings.removedFromFavorites
                                            )
                                        }
                                    }
                                },
                                onShareClick = { activeShareVideo = video },
                                onCreatorClick = { onOpenCreatorProfile(video.userId) }
                            )
                        }
                    }
                }
            }

            // Active Live Streams overlay strip at top
            if (activeLives.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .statusBarsPadding()
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                ) {
                    items(activeLives, key = { it.id }) { live ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = ElectricCoral.copy(alpha = 0.92f),
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable { activeLiveViewer = live }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LiveTv,
                                    contentDescription = strings.liveBadge,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${strings.liveBadge} • @${live.hostUsername}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Comments Bottom Sheet
    val commentTarget = activeCommentVideo
    if (commentTarget != null) {
        CommentsBottomSheet(
            video = commentTarget,
            comments = comments,
            likedCommentIds = likedCommentIds,
            onDismiss = {
                activeCommentVideo = null
                onOpenComments(null)
            },
            onSendComment = { text ->
                onAddComment(commentTarget, text) {}
            },
            onLikeComment = onLikeComment,
            onOpenCreatorProfile = { userId ->
                activeCommentVideo = null
                onOpenComments(null)
                onOpenCreatorProfile(userId)
            }
        )
    }

    // Share Bottom Sheet
    val shareTarget = activeShareVideo
    if (shareTarget != null) {
        ShareVideoBottomSheet(
            video = shareTarget,
            conversations = conversations,
            users = activeUsers.filter { it.id != currentUserId },
            onDismiss = { activeShareVideo = null },
            onShareToConversation = { conv ->
                onShareToConversation(conv, shareTarget)
                activeShareVideo = null
                scope.launch { snackbarHostState.showSnackbar(strings.sharedSuccess) }
            },
            onShareToUser = { user ->
                onShareToUser(user, shareTarget)
                activeShareVideo = null
                scope.launch { snackbarHostState.showSnackbar(strings.sharedSuccess) }
            },
            onExternalShare = {
                onIncrementExternalShare(shareTarget.id)
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "${shareTarget.authorUsername}: ${shareTarget.caption}\n${shareTarget.videoUrl}"
                    )
                }
                context.startActivity(Intent.createChooser(sendIntent, strings.shareTitle))
                activeShareVideo = null
            }
        )
    }

    // Live Stream Viewer Dialog/Sheet
    val liveToWatch = activeLiveViewer
    if (liveToWatch != null) {
        ModalBottomSheet(
            onDismissRequest = { activeLiveViewer = null },
            containerColor = MidnightSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.clickable {
                        activeLiveViewer = null
                        onOpenCreatorProfile(liveToWatch.hostId)
                    }
                ) {
                    Surface(color = ElectricCoral, shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = strings.liveBadge,
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Text("@${liveToWatch.hostUsername}", style = MaterialTheme.typography.titleLarge, color = Color.White)
                }
                Text(liveToWatch.title, style = MaterialTheme.typography.bodyLarge, color = Color.White)
                Text(
                    "${liveToWatch.viewerCount} ${strings.liveViewersLabel}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EmeraldLive
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { activeLiveViewer = null },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(strings.close)
                }
            }
        }
    }
}

@Composable
private fun VideoFeedPage(
    video: VideoItem,
    exoPlayer: ExoPlayer,
    isCurrentPage: Boolean,
    isPaused: Boolean,
    isMuted: Boolean,
    isLiked: Boolean,
    isFavorited: Boolean,
    isFollowing: Boolean,
    isOwnVideo: Boolean,
    hasStatusVideo: Boolean,
    onSingleTap: () -> Unit,
    onDoubleTap: () -> Unit,
    onToggleMute: () -> Unit,
    onFollowClick: () -> Unit,
    onLikeButtonClick: () -> Unit,
    onCommentClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onShareClick: () -> Unit,
    onCreatorClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    var showDoubleTapHeart by remember { mutableStateOf(false) }

    LaunchedEffect(showDoubleTapHeart) {
        if (showDoubleTapHeart) {
            delay(750)
            showDoubleTapHeart = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightCanvas)
            .pointerInput(video.id) {
                detectTapGestures(
                    onTap = { onSingleTap() },
                    onDoubleTap = {
                        showDoubleTapHeart = true
                        onDoubleTap()
                    }
                )
            }
    ) {
        // Poster backdrop
        val fallbackDrawable = if (video.thumbnailKey == "urban_night") {
            R.drawable.img_clip_urban_night
        } else {
            R.drawable.img_clip_neon_dance
        }
        Image(
            painter = painterResource(id = fallbackDrawable),
            contentDescription = video.caption,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Attach ExoPlayer Surface ONLY to the currently active page
        if (isCurrentPage) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { view ->
                    if (view.player !== exoPlayer) {
                        view.player = exoPlayer
                    }
                },
                onRelease = { view ->
                    view.player = null
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Bottom readability scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, MidnightCanvas.copy(alpha = 0.88f))
                    )
                )
        )

        // Pause indicator
        if (isPaused) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.55f),
                modifier = Modifier
                    .size(76.dp)
                    .align(Alignment.Center)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Play",
                        tint = Color.White,
                        modifier = Modifier.size(44.dp)
                    )
                }
            }
        }

        // Double-tap heart burst animation
        AnimatedVisibility(
            visible = showDoubleTapHeart,
            enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Icon(
                imageVector = Icons.Default.Favorite,
                contentDescription = null,
                tint = ElectricCoral,
                modifier = Modifier.size(116.dp)
            )
        }

        // Right-side Creator Avatar (anchored to video) + "+" Follow + Action Rail
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 12.dp, bottom = 22.dp)
        ) {
            // Anchored creator avatar with "+" follow button
            UserAvatar(
                username = video.authorUsername,
                avatarUrl = video.authorAvatarUrl,
                size = 52.dp,
                hasStatusVideo = hasStatusVideo,
                showFollowPlus = !isOwnVideo,
                isFollowing = isFollowing,
                onAvatarClick = onCreatorClick,
                onFollowClick = onFollowClick
            )

            FeedRailAction(
                icon = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                label = video.likesCount.toString(),
                tint = if (isLiked) ElectricCoral else Color.White,
                testTag = "like_video_button",
                onClick = onLikeButtonClick
            )

            FeedRailAction(
                icon = Icons.Default.ChatBubble,
                label = video.commentsCount.toString(),
                tint = Color.White,
                testTag = "comment_video_button",
                onClick = onCommentClick
            )

            FeedRailAction(
                icon = if (isFavorited) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                label = strings.favoritesTab,
                tint = if (isFavorited) NeonCyan else Color.White,
                testTag = "favorite_video_button",
                onClick = onFavoriteClick
            )

            FeedRailAction(
                icon = Icons.Default.Share,
                label = video.sharesCount.toString(),
                tint = Color.White,
                testTag = "share_video_button",
                onClick = onShareClick
            )

            FeedRailAction(
                icon = when {
                    !video.hasSound -> Icons.Default.MusicOff
                    isMuted -> Icons.Default.VolumeOff
                    else -> Icons.Default.VolumeUp
                },
                label = when {
                    !video.hasSound -> strings.noAudioTrack
                    isMuted -> strings.soundMuted
                    else -> strings.soundOn
                },
                tint = if (!video.hasSound || isMuted) Color.White.copy(alpha = 0.7f) else NeonCyan,
                testTag = "mute_toggle_button",
                onClick = onToggleMute
            )
        }

        // Bottom-left creator metadata + persistent views counter
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, end = 88.dp, bottom = 24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.clickable(onClick = onCreatorClick)
            ) {
                Text(
                    text = "@${video.authorUsername}",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.45f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Visibility,
                            contentDescription = strings.viewsLabel,
                            tint = NeonCyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${video.viewsCount} ${strings.viewsLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }

            if (video.caption.isNotBlank()) {
                Text(
                    text = video.caption,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.94f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun FeedRailAction(
    icon: ImageVector,
    label: String,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val scale by animateFloatAsState(targetValue = 1f, label = "railScale")
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.scale(scale)
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.testTag(testTag)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.35f),
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = tint,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EmptyFeedCard(
    onLoadStarterClips: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MidnightSurface,
        border = BorderStroke(1.dp, MidnightSurfaceVariant),
        modifier = modifier
            .padding(24.dp)
            .fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                tint = ElectricCoral,
                modifier = Modifier.size(48.dp)
            )
            Text(
                text = strings.feedEmptyTitle,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White
            )
            Text(
                text = strings.feedEmptySubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onLoadStarterClips,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral),
                modifier = Modifier.testTag("load_starter_clips_button")
            ) {
                Text(strings.loadStarterClips)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CommentsBottomSheet(
    video: VideoItem,
    comments: List<VideoComment>,
    likedCommentIds: Set<String>,
    onDismiss: () -> Unit,
    onSendComment: (String) -> Unit,
    onLikeComment: (VideoComment) -> Unit,
    onOpenCreatorProfile: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var commentDraft by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MidnightSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 320.dp, max = 560.dp)
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = "${strings.commentsTitle} (${comments.size})",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            HorizontalDivider(color = MidnightSurfaceVariant)

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (comments.isEmpty()) {
                    item {
                        Text(
                            text = strings.noCommentsYet,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 24.dp)
                        )
                    }
                } else {
                    items(comments, key = { it.id }) { comment ->
                        val isLiked = comment.id in likedCommentIds
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            UserAvatar(
                                username = comment.authorUsername,
                                avatarUrl = comment.authorAvatarUrl,
                                size = 36.dp,
                                onAvatarClick = { onOpenCreatorProfile(comment.userId) }
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "@${comment.authorUsername}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = NeonCyan,
                                    modifier = Modifier.clickable { onOpenCreatorProfile(comment.userId) }
                                )
                                Text(
                                    text = comment.content,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = Color.White
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                IconButton(
                                    onClick = { onLikeComment(comment) },
                                    modifier = Modifier.testTag("like_comment_${comment.id}")
                                ) {
                                    Icon(
                                        imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = "Like comment",
                                        tint = if (isLiked) ElectricCoral else Color.White.copy(alpha = 0.7f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = comment.likesCount.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.75f)
                                )
                            }
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp, top = 8.dp)
            ) {
                OutlinedTextField(
                    value = commentDraft,
                    onValueChange = { commentDraft = it.take(500) },
                    placeholder = { Text(strings.commentPlaceholder) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("comment_input_field")
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        if (commentDraft.isNotBlank()) {
                            onSendComment(commentDraft)
                            commentDraft = ""
                        }
                    },
                    modifier = Modifier.testTag("send_comment_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = strings.sendLabel,
                        tint = ElectricCoral
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShareVideoBottomSheet(
    video: VideoItem,
    conversations: List<Conversation>,
    users: List<UserProfile>,
    onDismiss: () -> Unit,
    onShareToConversation: (Conversation) -> Unit,
    onShareToUser: (UserProfile) -> Unit,
    onExternalShare: () -> Unit
) {
    val strings = LocalAppStrings.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MidnightSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(strings.shareTitle, style = MaterialTheme.typography.titleLarge, color = Color.White)
            Text(strings.shareToChat, style = MaterialTheme.typography.bodyMedium, color = NeonCyan)

            if (conversations.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(conversations, key = { it.id }) { conv ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MidnightSurfaceVariant,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable { onShareToConversation(conv) }
                        ) {
                            Text(
                                text = conv.name,
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }

            if (users.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(users.take(15), key = { it.id }) { user ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onShareToUser(user) }
                                .padding(6.dp)
                        ) {
                            UserAvatar(username = user.username, avatarUrl = user.avatarUrl, size = 44.dp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "@${user.username}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onExternalShare,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.shareExternal)
            }
        }
    }
}
