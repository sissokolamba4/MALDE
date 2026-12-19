package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.model.UiState
import com.example.data.repository.MessagingRepository
import com.example.data.repository.SocialRepository
import com.example.data.repository.VideoRepository
import com.example.data.repository.authStateFlow
import com.example.data.repository.signOutUser
import com.example.i18n.AppLanguage
import com.example.i18n.AppStrings
import com.example.i18n.LanguagePreferenceStore
import com.example.i18n.LocalAppLanguage
import com.example.i18n.LocalAppStrings
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.CompleteUsernameRegistrationScreen
import com.example.ui.create.CameraCreateScreen
import com.example.ui.feed.VideoFeedScreen
import com.example.ui.messaging.MessagingScreen
import com.example.ui.notifications.NotificationsScreen
import com.example.ui.profile.ProfileScreen
import com.example.ui.profile.VideoPlaybackDialog
import com.example.ui.settings.SettingsAndSearchScreen
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.KlipFlowTheme
import com.example.ui.theme.MidnightCanvas
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.NeonCyan
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

object Routes {
    const val FEED = "feed"
    const val MESSAGES = "messages"
    const val CREATE = "create"
    const val NOTIFICATIONS = "notifications"
    const val PROFILE = "profile"
    const val SETTINGS_SEARCH = "settings_search"
    const val CREATOR_PROFILE = "creator_profile/{userId}"
    fun creatorProfile(userId: String) = "creator_profile/$userId"
}

private data class NavTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

@Composable
fun KlipFlowApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val languageStore = remember(context) { LanguagePreferenceStore(context.applicationContext) }
    val selectedLanguage by languageStore.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.FR)

    val strings = remember(selectedLanguage) { AppStrings.forLanguage(selectedLanguage) }
    val layoutDirection = if (selectedLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    KlipFlowTheme {
        CompositionLocalProvider(
            LocalAppLanguage provides selectedLanguage,
            LocalAppStrings provides strings,
            LocalLayoutDirection provides layoutDirection
        ) {
            val user = currentUser
            if (user == null) {
                AuthScreen(
                    onLanguageSelected = { lang ->
                        scope.launch { languageStore.setLanguage(lang) }
                    },
                    onAuthSuccess = { currentUser = Firebase.auth.currentUser }
                )
            } else {
                val uid = user.uid
                key(uid) {
                    val viewModel: MainViewModel = viewModel(
                        key = uid,
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY])
                                val dbId = app.getString(R.string.firestore_database_id)
                                val db = FirebaseFirestore.getInstance(dbId)
                                MainViewModel(
                                    socialRepo = SocialRepository(db),
                                    videoRepo = VideoRepository(db),
                                    messagingRepo = MessagingRepository(db),
                                    languageStore = LanguagePreferenceStore(app),
                                    currentUserId = uid
                                )
                            }
                        }
                    )

                    AuthenticatedKlipFlowHost(
                        viewModel = viewModel,
                        userEmail = user.email.orEmpty(),
                        displayName = user.displayName.orEmpty(),
                        onLanguageChanged = { lang ->
                            viewModel.setLanguage(lang)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedKlipFlowHost(
    viewModel: MainViewModel,
    userEmail: String,
    displayName: String,
    onLanguageChanged: (AppLanguage) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val strings = LocalAppStrings.current
    val currentLanguage = LocalAppLanguage.current

    val profileState by viewModel.currentProfileState.collectAsStateWithLifecycle()
    val registrationError by viewModel.registrationError.collectAsStateWithLifecycle()
    val isSubmittingRegistration by viewModel.isSubmittingRegistration.collectAsStateWithLifecycle()

    when (val state = profileState) {
        is UiState.Loading -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(MidnightCanvas)
            ) {
                CircularProgressIndicator(color = ElectricCoral)
            }
        }
        is UiState.Error -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(MidnightCanvas)
                    .padding(24.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(state.message, color = ElectricCoral)
                    Button(onClick = { signOutUser(credentialManager, scope) }) {
                        Text(strings.signOutButton)
                    }
                }
            }
        }
        is UiState.Success -> {
            val profile = state.data
            if (profile == null) {
                val suggestedUsername = remember(displayName, userEmail) {
                    val base = displayName.ifBlank { userEmail.substringBefore("@") }
                        .lowercase()
                        .replace(Regex("[^a-z0-9_]"), "_")
                        .trim('_')
                        .take(20)
                    if (base.length >= 3) base else "user_${viewModel.currentUserId.take(5)}"
                }
                val localizedError = when {
                    registrationError == null -> null
                    registrationError!!.contains("USERNAME_TAKEN") -> strings.usernameTakenError
                    registrationError!!.contains("INVALID_USERNAME") -> strings.usernameInvalidError
                    else -> registrationError
                }
                CompleteUsernameRegistrationScreen(
                    email = userEmail.ifBlank { "user@malde.app" },
                    initialSuggestion = suggestedUsername,
                    isSubmitting = isSubmittingRegistration,
                    errorText = localizedError,
                    onSubmit = { username ->
                        viewModel.registerProfile(
                            email = userEmail,
                            username = username,
                            language = currentLanguage
                        )
                    }
                )
            } else {
                // Sync persisted profile language cleanly
                LaunchedEffect(profile.preferredLanguage) {
                    val profileLang = AppLanguage.fromCode(profile.preferredLanguage)
                    if (profileLang != currentLanguage) {
                        onLanguageChanged(profileLang)
                    }
                }

                if (profile.accountBlocked) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MidnightCanvas)
                            .padding(24.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Text(strings.accountBlockedBadge, style = MaterialTheme.typography.titleLarge, color = ElectricCoral)
                            Text(strings.accountBlockedNotice, style = MaterialTheme.typography.bodyLarge, color = Color.White)
                            Button(onClick = { signOutUser(credentialManager, scope) }) {
                                Text(strings.signOutButton)
                            }
                        }
                    }
                } else {
                    MainScaffold(
                        viewModel = viewModel,
                        profile = profile,
                        userEmail = userEmail,
                        onSignOut = { signOutUser(credentialManager, scope) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MainScaffold(
    viewModel: MainViewModel,
    profile: com.example.data.model.UserProfile,
    userEmail: String,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.FEED

    val feedState by viewModel.publicFeedState.collectAsStateWithLifecycle()
    val activeLives by viewModel.activeLives.collectAsStateWithLifecycle()
    val activeUsers by viewModel.activeUsers.collectAsStateWithLifecycle()
    val blockedUsers by viewModel.blockedUsers.collectAsStateWithLifecycle()
    val followingIds by viewModel.followingIds.collectAsStateWithLifecycle()
    val likedVideoIds by viewModel.likedVideoIds.collectAsStateWithLifecycle()
    val favoriteVideoIds by viewModel.favoriteVideoIds.collectAsStateWithLifecycle()
    val likedCommentIds by viewModel.likedCommentIds.collectAsStateWithLifecycle()
    val myVideos by viewModel.myVideos.collectAsStateWithLifecycle()
    val comments by viewModel.currentComments.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val chatMessages by viewModel.currentChatMessages.collectAsStateWithLifecycle()
    val chatMembers by viewModel.currentChatMembers.collectAsStateWithLifecycle()
    val isMuted by viewModel.isMuted.collectAsStateWithLifecycle()

    var selectedConversationId by remember { mutableStateOf<String?>(null) }
    var sharedVideoUrlToPlay by remember { mutableStateOf<String?>(null) }

    val unreadNotifCount = remember(notifications) { notifications.count { !it.readFlag } }

    val tabs = remember(strings) {
        listOf(
            NavTab(Routes.FEED, strings.navFeed, Icons.Default.Home, "nav_feed"),
            NavTab(Routes.MESSAGES, strings.navMessages, Icons.Default.Chat, "nav_messages"),
            NavTab(Routes.CREATE, strings.navCreate, Icons.Default.AddCircle, "nav_create"),
            NavTab(Routes.NOTIFICATIONS, strings.navNotifications, Icons.Default.Notifications, "nav_notifications"),
            NavTab(Routes.PROFILE, strings.navProfile, Icons.Default.Person, "nav_profile")
        )
    }

    val showTopLevelBar = tabs.any { it.route == currentRoute }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MidnightCanvas,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showTopLevelBar && !useRail) {
                    NavigationBar(
                        containerColor = MidnightSurface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(Routes.FEED) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    if (tab.route == Routes.NOTIFICATIONS && unreadNotifCount > 0) {
                                        BadgedBox(badge = { Badge { Text("$unreadNotifCount") } }) {
                                            Icon(tab.icon, contentDescription = tab.label)
                                        }
                                    } else {
                                        Icon(
                                            tab.icon,
                                            contentDescription = tab.label,
                                            modifier = Modifier.size(if (tab.route == Routes.CREATE) 30.dp else 24.dp)
                                        )
                                    }
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = if (tab.route == Routes.CREATE) ElectricCoral else NeonCyan,
                                    selectedTextColor = Color.White,
                                    indicatorColor = ElectricCoral.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopLevelBar && useRail) {
                    NavigationRail(
                        containerColor = MidnightSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(16.dp))
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(Routes.FEED) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    if (tab.route == Routes.NOTIFICATIONS && unreadNotifCount > 0) {
                                        BadgedBox(badge = { Badge { Text("$unreadNotifCount") } }) {
                                            Icon(tab.icon, contentDescription = tab.label)
                                        }
                                    } else {
                                        Icon(tab.icon, contentDescription = tab.label)
                                    }
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.FEED,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(Routes.FEED) {
                        VideoFeedScreen(
                            feedState = feedState,
                            activeLives = activeLives,
                            currentUserId = profile.id,
                            followingIds = followingIds,
                            likedVideoIds = likedVideoIds,
                            favoriteVideoIds = favoriteVideoIds,
                            likedCommentIds = likedCommentIds,
                            comments = comments,
                            conversations = conversations,
                            activeUsers = activeUsers,
                            isMuted = isMuted,
                            isFeedVisible = currentRoute == Routes.FEED,
                            onToggleMute = viewModel::toggleMute,
                            onRecordView = viewModel::recordView,
                            onFollowCreator = { creatorId -> viewModel.followCreator(creatorId) },
                            onLikeVideo = viewModel::likeVideo,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onOpenComments = viewModel::selectCommentsVideo,
                            onAddComment = viewModel::addComment,
                            onLikeComment = viewModel::likeComment,
                            onShareToConversation = { conv, vid ->
                                viewModel.sendMessage(conv.id, "", sharedVideo = vid)
                            },
                            onShareToUser = { user, vid ->
                                viewModel.shareVideoToNewChat(user, vid) {}
                            },
                            onIncrementExternalShare = { videoId ->
                                viewModel.incrementExternalShare(videoId)
                            },
                            onOpenCreatorProfile = { creatorId ->
                                if (creatorId == profile.id) {
                                    navController.navigate(Routes.PROFILE)
                                } else {
                                    navController.navigate(Routes.creatorProfile(creatorId))
                                }
                            },
                            onLoadStarterClips = { viewModel.seedStarterClips(context) }
                        )
                    }

                    composable(Routes.MESSAGES) {
                        val allFeedVideos = (feedState as? UiState.Success)?.data ?: emptyList()
                        val shareable = (myVideos + allFeedVideos).distinctBy { it.id }
                        MessagingScreen(
                            currentUserId = profile.id,
                            conversations = conversations,
                            selectedConversationId = selectedConversationId,
                            messages = chatMessages,
                            members = chatMembers,
                            availableUsers = activeUsers,
                            shareableVideos = shareable,
                            onSelectConversation = { convId ->
                                selectedConversationId = convId
                                viewModel.selectConversation(convId)
                            },
                            onCreateConversation = viewModel::createConversation,
                            onAddGroupMember = { convId, user ->
                                viewModel.addMemberToGroup(convId, user) {}
                            },
                            onSendMessage = { convId, text, vid, recipients ->
                                viewModel.sendMessage(convId, text, vid, recipients)
                            },
                            onOpenSharedVideo = { videoId ->
                                val vid = shareable.firstOrNull { it.id == videoId }
                                if (vid != null) {
                                    sharedVideoUrlToPlay = vid.videoUrl
                                }
                            },
                            onOpenUserProfile = { targetId ->
                                if (targetId == profile.id) {
                                    navController.navigate(Routes.PROFILE)
                                } else {
                                    navController.navigate(Routes.creatorProfile(targetId))
                                }
                            }
                        )
                    }

                    composable(Routes.CREATE) {
                        CameraCreateScreen(
                            onPublishVideo = viewModel::publishVideo,
                            onStartLive = viewModel::startLive,
                            onEndLive = viewModel::endLive,
                            onNavigateToFeed = {
                                navController.navigate(Routes.FEED) {
                                    popUpTo(Routes.FEED) { inclusive = true }
                                }
                            }
                        )
                    }

                    composable(Routes.NOTIFICATIONS) {
                        NotificationsScreen(
                            notifications = notifications,
                            onMarkRead = viewModel::markNotificationRead,
                            onOpenUserProfile = { targetId ->
                                if (targetId == profile.id) {
                                    navController.navigate(Routes.PROFILE)
                                } else {
                                    navController.navigate(Routes.creatorProfile(targetId))
                                }
                            }
                        )
                    }

                    composable(Routes.PROFILE) {
                        val publicVideos = (feedState as? UiState.Success)?.data ?: emptyList()
                        val allVideos = (myVideos + publicVideos).distinctBy { it.id }
                        val favorites = allVideos.filter { it.id in favoriteVideoIds }
                        ProfileScreen(
                            profile = profile,
                            isOwnProfile = true,
                            isFollowing = false,
                            userVideos = myVideos,
                            favoriteVideos = favorites,
                            userEmail = userEmail,
                            onOpenSettingsAndSearch = { navController.navigate(Routes.SETTINGS_SEARCH) },
                            onUpdateAvatar = viewModel::updateAvatar,
                            onUpdateStatusVideo = viewModel::updateStatusVideo,
                            onTogglePublicAccount = viewModel::updatePublicAccount,
                            onFollowToggle = {}
                        )
                    }

                    composable(Routes.SETTINGS_SEARCH) {
                        SettingsAndSearchScreen(
                            currentUserId = profile.id,
                            activeUsers = activeUsers,
                            blockedUsers = blockedUsers,
                            followingIds = followingIds,
                            onBack = { navController.popBackStack() },
                            onLanguageSelected = viewModel::setLanguage,
                            onOpenUserProfile = { targetId ->
                                if (targetId == profile.id) {
                                    navController.navigate(Routes.PROFILE)
                                } else {
                                    navController.navigate(Routes.creatorProfile(targetId))
                                }
                            },
                            onFollowToggle = { target, currentlyFollowing ->
                                if (currentlyFollowing) viewModel.unfollowCreator(target.id)
                                else viewModel.followCreator(target.id)
                            },
                            onBlockUser = viewModel::blockUser,
                            onUnblockUser = viewModel::unblockUser,
                            onReportUser = viewModel::reportUser,
                            onSignOut = onSignOut
                        )
                    }

                    composable(Routes.CREATOR_PROFILE) { entry ->
                        val targetId = entry.arguments?.getString("userId").orEmpty()
                        val publicVideos = (feedState as? UiState.Success)?.data ?: emptyList()
                        if (targetId == profile.id) {
                            val allVideos = (myVideos + publicVideos).distinctBy { it.id }
                            val favorites = allVideos.filter { it.id in favoriteVideoIds }
                            ProfileScreen(
                                profile = profile,
                                isOwnProfile = true,
                                isFollowing = false,
                                userVideos = myVideos,
                                favoriteVideos = favorites,
                                userEmail = userEmail,
                                onBack = { navController.popBackStack() },
                                onOpenSettingsAndSearch = { navController.navigate(Routes.SETTINGS_SEARCH) },
                                onUpdateAvatar = viewModel::updateAvatar,
                                onUpdateStatusVideo = viewModel::updateStatusVideo,
                                onTogglePublicAccount = viewModel::updatePublicAccount,
                                onFollowToggle = {}
                            )
                        } else {
                            LaunchedEffect(targetId) {
                                viewModel.selectCreatorProfile(targetId)
                            }
                            val creatorState by viewModel.selectedCreatorProfile.collectAsStateWithLifecycle()
                            val creatorProfileFromList = activeUsers.firstOrNull { it.id == targetId }
                            val resolvedProfile = (creatorState as? UiState.Success)?.data ?: creatorProfileFromList

                            when {
                                resolvedProfile != null -> {
                                    val creatorVideos = publicVideos.filter { it.userId == targetId }
                                    val isFollowing = targetId in followingIds
                                    ProfileScreen(
                                        profile = resolvedProfile,
                                        isOwnProfile = false,
                                        isFollowing = isFollowing,
                                        userVideos = creatorVideos,
                                        favoriteVideos = emptyList(),
                                        onBack = { navController.popBackStack() },
                                        onOpenSettingsAndSearch = {},
                                        onUpdateAvatar = {},
                                        onUpdateStatusVideo = {},
                                        onFollowToggle = {
                                            if (isFollowing) viewModel.unfollowCreator(targetId)
                                            else viewModel.followCreator(targetId)
                                        },
                                        onMessageUser = {
                                            viewModel.startPrivateChatWithUser(resolvedProfile) { convId ->
                                                selectedConversationId = convId
                                                viewModel.selectConversation(convId)
                                                navController.navigate(Routes.MESSAGES)
                                            }
                                        },
                                        onBlockUser = {
                                            viewModel.blockUser(resolvedProfile)
                                            navController.popBackStack()
                                        },
                                        onReportUser = {
                                            viewModel.reportUser(resolvedProfile, "Inappropriate content") {}
                                        }
                                    )
                                }
                                creatorState is UiState.Loading -> {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(MidnightCanvas)
                                    ) {
                                        CircularProgressIndicator(color = ElectricCoral)
                                    }
                                }
                                else -> {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(MidnightCanvas)
                                            .padding(24.dp)
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Text(strings.profileUnavailable, color = Color.White)
                                            Button(onClick = { navController.popBackStack() }) {
                                                Text(strings.close)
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

    val sharedUrl = sharedVideoUrlToPlay
    if (sharedUrl != null) {
        VideoPlaybackDialog(
            videoUrl = sharedUrl,
            onDismiss = { sharedVideoUrlToPlay = null }
        )
    }
}
