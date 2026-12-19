package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AppNotification
import com.example.data.model.BlockedUserRecord
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.ConversationMember
import com.example.data.model.LiveStream
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.VideoComment
import com.example.data.model.VideoItem
import com.example.data.repository.MessagingRepository
import com.example.data.repository.SocialRepository
import com.example.data.repository.VideoRepository
import com.example.data.repository.unwrapFirestoreError
import com.example.i18n.AppLanguage
import com.example.i18n.LanguagePreferenceStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val socialRepo: SocialRepository,
    private val videoRepo: VideoRepository,
    private val messagingRepo: MessagingRepository,
    private val languageStore: LanguagePreferenceStore,
    val currentUserId: String
) : ViewModel() {

    private val _selectedVideoForComments = MutableStateFlow<String?>(null)
    private val _selectedConversationId = MutableStateFlow<String?>(null)
    private val _selectedCreatorId = MutableStateFlow<String?>(null)

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _registrationState = MutableStateFlow<String?>(null)
    val registrationError: StateFlow<String?> = _registrationState.asStateFlow()

    private val _isSubmittingRegistration = MutableStateFlow(false)
    val isSubmittingRegistration: StateFlow<Boolean> = _isSubmittingRegistration.asStateFlow()

    val currentProfileState: StateFlow<UiState<UserProfile?>> = socialRepo.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing current profile", root)
            emit(UiState.Error(root.message ?: "Failed to load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val selectedCreatorProfile: StateFlow<UiState<UserProfile?>> = _selectedCreatorId
        .flatMapLatest { creatorId ->
            if (creatorId.isNullOrBlank()) {
                flowOf(UiState.Success(null))
            } else {
                socialRepo.observeUserProfile(creatorId)
                    .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
                    .catch { error ->
                        val root = unwrapFirestoreError(error)
                        Log.w(TAG, "Error observing creator profile $creatorId", root)
                        emit(UiState.Error(root.message ?: "Failed to load profile"))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val activeUsers: StateFlow<List<UserProfile>> = socialRepo.observeActiveUsers()
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing users", root)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val blockedUsers: StateFlow<List<BlockedUserRecord>> = socialRepo.observeBlockedUsers(currentUserId)
        .catch { error ->
            unwrapFirestoreError(error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val followingIds: StateFlow<Set<String>> = socialRepo.observeMyFollows(currentUserId)
        .map { list -> list.map { it.followingId }.toSet() }
        .catch { error ->
            unwrapFirestoreError(error)
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val likedVideoIds: StateFlow<Set<String>> = videoRepo.observeMyVideoLikes(currentUserId)
        .catch { error ->
            unwrapFirestoreError(error)
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val favoriteVideoIds: StateFlow<Set<String>> = videoRepo.observeMyFavorites(currentUserId)
        .catch { error ->
            unwrapFirestoreError(error)
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val likedCommentIds: StateFlow<Set<String>> = videoRepo.observeMyCommentLikes(currentUserId)
        .catch { error ->
            unwrapFirestoreError(error)
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val myVideos: StateFlow<List<VideoItem>> = videoRepo.observeMyVideos(currentUserId)
        .catch { error ->
            unwrapFirestoreError(error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val publicFeedState: StateFlow<UiState<List<VideoItem>>> = combine(
        videoRepo.observePublicFeed(),
        blockedUsers,
        activeUsers
    ) { videos, blocked, users ->
        val blockedSet = blocked.map { it.blockedId }.toSet()
        val blockedAccountSet = users.filter { it.accountBlocked }.map { it.id }.toSet()
        val filtered = videos.filter { it.userId !in blockedSet && it.userId !in blockedAccountSet }
        UiState.Success(filtered) as UiState<List<VideoItem>>
    }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing feed", root)
            emit(UiState.Error(root.message ?: "Failed to load feed"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val activeLives: StateFlow<List<LiveStream>> = videoRepo.observeActiveLives()
        .catch { error ->
            unwrapFirestoreError(error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val notifications: StateFlow<List<AppNotification>> = socialRepo.observeNotifications(currentUserId)
        .catch { error ->
            unwrapFirestoreError(error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val conversations: StateFlow<List<Conversation>> = messagingRepo.observeMyConversations(currentUserId)
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing conversations", root)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val currentComments: StateFlow<List<VideoComment>> = _selectedVideoForComments
        .flatMapLatest { videoId ->
            if (videoId.isNullOrBlank()) flowOf(emptyList())
            else videoRepo.observeComments(videoId)
        }
        .catch { error ->
            unwrapFirestoreError(error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val currentChatMessages: StateFlow<List<ChatMessage>> = _selectedConversationId
        .flatMapLatest { convId ->
            if (convId.isNullOrBlank()) flowOf(emptyList())
            else messagingRepo.observeMessages(convId)
        }
        .catch { error ->
            unwrapFirestoreError(error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val currentChatMembers: StateFlow<List<ConversationMember>> = _selectedConversationId
        .flatMapLatest { convId ->
            if (convId.isNullOrBlank()) flowOf(emptyList())
            else messagingRepo.observeMembers(convId)
        }
        .catch { error ->
            unwrapFirestoreError(error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private fun currentProfileOrNull(): UserProfile? =
        (currentProfileState.value as? UiState.Success)?.data

    fun toggleMute() {
        _isMuted.value = !_isMuted.value
    }

    fun selectCommentsVideo(videoId: String?) {
        _selectedVideoForComments.value = videoId
    }

    fun selectConversation(convId: String?) {
        _selectedConversationId.value = convId
    }

    fun selectCreatorProfile(userId: String?) {
        _selectedCreatorId.value = userId
    }

    fun registerProfile(email: String, username: String, language: AppLanguage) {
        viewModelScope.launch {
            _isSubmittingRegistration.value = true
            _registrationState.value = null
            val result = socialRepo.registerUserProfile(
                email = email,
                username = username,
                preferredLanguage = language.code
            )
            _isSubmittingRegistration.value = false
            result.onFailure { e ->
                _registrationState.value = e.message ?: "Error"
            }
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            languageStore.setLanguage(language)
            if (currentProfileOrNull() != null) {
                socialRepo.updateLanguage(language.code)
            }
        }
    }

    fun seedStarterClips(context: Context, onResult: (Boolean) -> Unit = {}) {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            val res = videoRepo.seedStarterClips(
                packageName = context.packageName,
                authorUsername = profile.username,
                authorAvatarUrl = profile.avatarUrl
            )
            onResult(res.isSuccess)
        }
    }

    fun recordView(videoId: String) {
        viewModelScope.launch {
            videoRepo.incrementVideoView(videoId)
        }
    }

    fun likeVideo(video: VideoItem, onResult: (Boolean) -> Unit = {}) {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            val res = videoRepo.likeVideoUnique(profile.username, video)
            onResult(res.getOrDefault(false))
        }
    }

    fun toggleFavorite(videoId: String, onResult: (Boolean) -> Unit = {}) {
        val currentlyFav = videoId in favoriteVideoIds.value
        viewModelScope.launch {
            val res = videoRepo.toggleFavorite(videoId, currentlyFav)
            res.onSuccess { onResult(it) }
        }
    }

    fun followCreator(creatorId: String, onComplete: () -> Unit = {}) {
        val profile = currentProfileOrNull() ?: return
        val target = activeUsers.value.firstOrNull { it.id == creatorId }
            ?: UserProfile(id = creatorId, username = "creator")
        viewModelScope.launch {
            socialRepo.followUserUnique(profile.username, target)
            onComplete()
        }
    }

    fun unfollowCreator(creatorId: String) {
        viewModelScope.launch {
            socialRepo.unfollowUser(creatorId)
        }
    }

    fun addComment(video: VideoItem, content: String, onDone: () -> Unit = {}) {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            val res = videoRepo.addComment(profile.username, profile.avatarUrl, video, content)
            if (res.isSuccess) onDone()
        }
    }

    fun likeComment(comment: VideoComment) {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            videoRepo.likeCommentUnique(profile.username, comment)
        }
    }

    fun incrementExternalShare(videoId: String) {
        viewModelScope.launch {
            videoRepo.incrementShareCount(videoId)
        }
    }

    fun publishVideo(
        videoUrl: String,
        thumbnailKey: String,
        caption: String,
        hasSound: Boolean,
        visibility: String,
        onResult: (Result<String>) -> Unit
    ) {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            val res = videoRepo.publishVideo(
                authorUsername = profile.username,
                authorAvatarUrl = profile.avatarUrl,
                videoUrl = videoUrl,
                thumbnailKey = thumbnailKey,
                caption = caption,
                hasSound = hasSound,
                visibility = visibility
            )
            onResult(res)
        }
    }

    fun startLive(title: String, onStarted: (Result<String>) -> Unit) {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            val res = videoRepo.startLiveStream(profile.username, title)
            onStarted(res)
        }
    }

    fun endLive(streamId: String) {
        viewModelScope.launch {
            videoRepo.endLiveStream(streamId)
        }
    }

    fun updateAvatar(avatarUrl: String) {
        viewModelScope.launch {
            socialRepo.updateAvatar(avatarUrl)
        }
    }

    fun updateStatusVideo(statusVideoUrl: String) {
        viewModelScope.launch {
            socialRepo.updateStatusVideo(statusVideoUrl)
        }
    }

    fun updatePublicAccount(publicAccount: Boolean) {
        viewModelScope.launch {
            socialRepo.updatePublicAccount(publicAccount)
        }
    }

    fun startPrivateChatWithUser(targetUser: UserProfile, onReady: (String) -> Unit) {
        val profile = currentProfileOrNull() ?: return
        val existing = conversations.value.firstOrNull {
            !it.groupChat && it.name.equals(targetUser.username, ignoreCase = true)
        }
        if (existing != null) {
            onReady(existing.id)
            return
        }
        viewModelScope.launch {
            val res = messagingRepo.createConversation(
                creatorUsername = profile.username,
                groupChat = false,
                name = targetUser.username,
                selectedUsers = listOf(targetUser)
            )
            res.onSuccess { convId -> onReady(convId) }
        }
    }

    fun blockUser(target: UserProfile) {
        viewModelScope.launch {
            socialRepo.blockUser(target)
        }
    }

    fun unblockUser(blockedId: String) {
        viewModelScope.launch {
            socialRepo.unblockUser(blockedId)
        }
    }

    fun reportUser(target: UserProfile, reason: String, onResult: (Result<Boolean>) -> Unit) {
        viewModelScope.launch {
            val res = socialRepo.reportUser(target, reason)
            onResult(res)
        }
    }

    fun markNotificationRead(notifId: String) {
        viewModelScope.launch {
            socialRepo.markNotificationRead(notifId)
        }
    }

    fun createConversation(
        groupChat: Boolean,
        name: String,
        members: List<UserProfile>,
        onCreated: (Result<String>) -> Unit
    ) {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            val res = messagingRepo.createConversation(
                creatorUsername = profile.username,
                groupChat = groupChat,
                name = name,
                selectedUsers = members
            )
            onCreated(res)
        }
    }

    fun addMemberToGroup(conversationId: String, user: UserProfile, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = messagingRepo.addGroupMember(conversationId, user)
            onResult(res)
        }
    }

    fun sendMessage(
        conversationId: String,
        content: String,
        sharedVideo: VideoItem? = null,
        recipientIds: List<String> = emptyList(),
        onDone: () -> Unit = {}
    ) {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            val res = messagingRepo.sendMessage(
                conversationId = conversationId,
                senderUsername = profile.username,
                content = content,
                sharedVideo = sharedVideo,
                recipientIds = recipientIds
            )
            if (res.isSuccess) onDone()
        }
    }

    fun shareVideoToNewChat(
        targetUser: UserProfile,
        video: VideoItem,
        onDone: (Result<Unit>) -> Unit
    ) {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            val convRes = messagingRepo.createConversation(
                creatorUsername = profile.username,
                groupChat = false,
                name = targetUser.username,
                selectedUsers = listOf(targetUser)
            )
            convRes.fold(
                onSuccess = { convId ->
                    val sendRes = messagingRepo.sendMessage(
                        conversationId = convId,
                        senderUsername = profile.username,
                        content = "",
                        sharedVideo = video,
                        recipientIds = listOf(targetUser.id)
                    )
                    onDone(sendRes)
                },
                onFailure = { onDone(Result.failure(it)) }
            )
        }
    }

    private companion object {
        const val TAG = "MainViewModel"
    }
}
