package com.example.ui.messaging

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.ConversationMember
import com.example.data.model.UserProfile
import com.example.data.model.VideoItem
import com.example.data.repository.MessagingRepository
import com.example.i18n.LocalAppStrings
import com.example.ui.components.UserAvatar
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.MidnightCanvas
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.MidnightSurfaceVariant
import com.example.ui.theme.NeonCyan

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagingScreen(
    currentUserId: String,
    conversations: List<Conversation>,
    selectedConversationId: String?,
    messages: List<ChatMessage>,
    members: List<ConversationMember>,
    availableUsers: List<UserProfile>,
    shareableVideos: List<VideoItem>,
    onSelectConversation: (String?) -> Unit,
    onCreateConversation: (Boolean, String, List<UserProfile>, (Result<String>) -> Unit) -> Unit,
    onAddGroupMember: (String, UserProfile) -> Unit,
    onSendMessage: (String, String, VideoItem?, List<String>) -> Unit,
    onOpenSharedVideo: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    var showNewPrivateDialog by remember { mutableStateOf(false) }
    var showNewGroupDialog by remember { mutableStateOf(false) }

    val activeConversation = conversations.firstOrNull { it.id == selectedConversationId }

    if (activeConversation != null) {
        BackHandler { onSelectConversation(null) }
        ChatThreadScreen(
            conversation = activeConversation,
            currentUserId = currentUserId,
            messages = messages,
            members = members,
            availableUsers = availableUsers,
            shareableVideos = shareableVideos,
            onBack = { onSelectConversation(null) },
            onAddMember = { user -> onAddGroupMember(activeConversation.id, user) },
            onSendMessage = { text, video ->
                val recipientIds = members.map { it.userId }.filter { it != currentUserId }
                onSendMessage(activeConversation.id, text, video, recipientIds)
            },
            onOpenSharedVideo = onOpenSharedVideo,
            onOpenUserProfile = onOpenUserProfile
        )
    } else {
        Scaffold(
            containerColor = MidnightCanvas,
            topBar = {
                TopAppBar(
                    title = { Text(strings.messagesTitle, style = MaterialTheme.typography.titleLarge) },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MidnightCanvas,
                        titleContentColor = Color.White
                    ),
                    actions = {
                        IconButton(
                            onClick = { showNewPrivateDialog = true },
                            modifier = Modifier.testTag("new_private_chat_button")
                        ) {
                            Icon(Icons.Default.PersonAdd, contentDescription = strings.newPrivateChat, tint = NeonCyan)
                        }
                        IconButton(
                            onClick = { showNewGroupDialog = true },
                            modifier = Modifier.testTag("new_group_chat_button")
                        ) {
                            Icon(Icons.Default.GroupAdd, contentDescription = strings.newGroupChat, tint = ElectricCoral)
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showNewPrivateDialog = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.newPrivateChat, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Button(
                        onClick = { showNewGroupDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.GroupAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.newGroupChat, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                if (conversations.isEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp)
                    ) {
                        Text(
                            text = strings.noConversationsYet,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(conversations, key = { it.id }) { conv ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MidnightSurface,
                                border = BorderStroke(1.dp, MidnightSurfaceVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectConversation(conv.id) }
                                    .testTag("conversation_card_${conv.id}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (conv.groupChat) ElectricCoral.copy(alpha = 0.2f) else NeonCyan.copy(alpha = 0.2f),
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (conv.groupChat) Icons.Default.Groups else Icons.Default.Chat,
                                                contentDescription = null,
                                                tint = if (conv.groupChat) ElectricCoral else NeonCyan
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = conv.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (conv.groupChat) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = MidnightSurfaceVariant
                                                ) {
                                                    Text(
                                                        text = "${conv.memberCount}/${MessagingRepository.MAX_GROUP_MEMBERS}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = NeonCyan,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = conv.lastMessageText.ifBlank { "..." },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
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

    if (showNewPrivateDialog) {
        val candidates = availableUsers.filter { it.id != currentUserId && !it.accountBlocked }
        AlertDialog(
            onDismissRequest = { showNewPrivateDialog = false },
            containerColor = MidnightSurface,
            title = { Text(strings.newPrivateChat, color = Color.White) },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                    if (candidates.isEmpty()) {
                        item {
                            Text(strings.noAccountsFound, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        items(candidates, key = { it.id }) { user ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onCreateConversation(false, user.username, listOf(user)) { res ->
                                            res.onSuccess { convId ->
                                                showNewPrivateDialog = false
                                                onSelectConversation(convId)
                                            }
                                        }
                                    }
                                    .padding(vertical = 10.dp)
                            ) {
                                UserAvatar(username = user.username, avatarUrl = user.avatarUrl, size = 38.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text("@${user.username}", color = Color.White, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNewPrivateDialog = false }) { Text(strings.close) }
            }
        )
    }

    if (showNewGroupDialog) {
        var groupName by remember { mutableStateOf("") }
        var selectedIds by remember { mutableStateOf(setOf<String>()) }
        val candidates = availableUsers.filter { it.id != currentUserId && !it.accountBlocked }

        AlertDialog(
            onDismissRequest = { showNewGroupDialog = false },
            containerColor = MidnightSurface,
            title = { Text(strings.newGroupChat, color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = groupName,
                        onValueChange = { groupName = it.take(80) },
                        label = { Text(strings.groupNameLabel) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("group_name_input")
                    )
                    Text(
                        text = strings.groupMaxMembersNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan
                    )
                    Text(
                        text = "${strings.selectMembersPrompt} (${selectedIds.size + 1}/${MessagingRepository.MAX_GROUP_MEMBERS})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White
                    )
                    LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
                        items(candidates, key = { it.id }) { user ->
                            val checked = user.id in selectedIds
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedIds = if (checked) selectedIds - user.id else selectedIds + user.id
                                    }
                                    .padding(vertical = 4.dp)
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        selectedIds = if (isChecked) selectedIds + user.id else selectedIds - user.id
                                    }
                                )
                                Text("@${user.username}", color = Color.White)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val chosen = candidates.filter { it.id in selectedIds }
                        onCreateConversation(true, groupName, chosen) { res ->
                            res.onSuccess { convId ->
                                showNewGroupDialog = false
                                onSelectConversation(convId)
                            }
                        }
                    },
                    enabled = groupName.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral),
                    modifier = Modifier.testTag("confirm_create_group_button")
                ) {
                    Text(strings.createGroupButton)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewGroupDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatThreadScreen(
    conversation: Conversation,
    currentUserId: String,
    messages: List<ChatMessage>,
    members: List<ConversationMember>,
    availableUsers: List<UserProfile>,
    shareableVideos: List<VideoItem>,
    onBack: () -> Unit,
    onAddMember: (UserProfile) -> Unit,
    onSendMessage: (String, VideoItem?) -> Unit,
    onOpenSharedVideo: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var draft by remember { mutableStateOf("") }
    var showVideoPicker by remember { mutableStateOf(false) }
    var showAddMemberDialog by remember { mutableStateOf(false) }
    val otherMemberId = if (!conversation.groupChat) {
        members.firstOrNull { it.userId != currentUserId }?.userId
    } else null

    Scaffold(
        containerColor = MidnightCanvas,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.close, tint = Color.White)
                    }
                },
                title = {
                    Column(
                        modifier = if (otherMemberId != null) {
                            Modifier.clickable { onOpenUserProfile(otherMemberId) }
                        } else {
                            Modifier
                        }
                    ) {
                        Text(conversation.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
                        if (conversation.groupChat) {
                            Text(
                                text = "${conversation.memberCount}/${conversation.maxMembers} ${strings.membersCountLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan
                            )
                        }
                    }
                },
                actions = {
                    if (conversation.groupChat && conversation.memberCount < conversation.maxMembers) {
                        IconButton(onClick = { showAddMemberDialog = true }) {
                            Icon(Icons.Default.PersonAdd, contentDescription = strings.selectMembersPrompt, tint = NeonCyan)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MidnightSurface)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    val isMine = msg.senderId == currentUserId
                    Column(
                        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (!isMine) {
                            Text(
                                text = "@${msg.senderUsername}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan,
                                modifier = Modifier
                                    .clickable { onOpenUserProfile(msg.senderId) }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (isMine) ElectricCoral else MidnightSurface,
                            modifier = Modifier.widthIn(max = 290.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (!msg.sharedVideoId.isNullOrBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.Black.copy(alpha = 0.28f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenSharedVideo(msg.sharedVideoId) }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(10.dp)
                                        ) {
                                            Icon(Icons.Default.Movie, contentDescription = null, tint = NeonCyan)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column {
                                                Text(
                                                    text = strings.sharedVideoTag,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = NeonCyan
                                                )
                                                Text(
                                                    text = msg.sharedVideoCaption.orEmpty().ifBlank { "MALDE" },
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                                if (msg.content.isNotBlank()) {
                                    Text(
                                        text = msg.content,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MidnightSurfaceVariant)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MidnightSurface)
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                IconButton(onClick = { showVideoPicker = true }) {
                    Icon(Icons.Default.VideoLibrary, contentDescription = strings.sharedVideoTag, tint = NeonCyan)
                }
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(1000) },
                    placeholder = { Text(strings.messagePlaceholder) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input")
                )
                IconButton(
                    onClick = {
                        if (draft.isNotBlank()) {
                            onSendMessage(draft, null)
                            draft = ""
                        }
                    },
                    modifier = Modifier.testTag("chat_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = strings.sendLabel, tint = ElectricCoral)
                }
            }
        }
    }

    if (showVideoPicker) {
        ModalBottomSheet(
            onDismissRequest = { showVideoPicker = false },
            containerColor = MidnightSurface
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(strings.shareTitle, style = MaterialTheme.typography.titleLarge, color = Color.White)
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(shareableVideos, key = { it.id }) { vid ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MidnightSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSendMessage("", vid)
                                    showVideoPicker = false
                                }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                                Icon(Icons.Default.Movie, contentDescription = null, tint = NeonCyan)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("@${vid.authorUsername}", color = Color.White, fontWeight = FontWeight.SemiBold)
                                    Text(vid.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddMemberDialog) {
        val currentMemberIds = members.map { it.userId }.toSet()
        val addable = availableUsers.filter { it.id !in currentMemberIds && !it.accountBlocked }
        AlertDialog(
            onDismissRequest = { showAddMemberDialog = false },
            containerColor = MidnightSurface,
            title = { Text(strings.selectMembersPrompt, color = Color.White) },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                    items(addable, key = { it.id }) { user ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onAddMember(user)
                                    showAddMemberDialog = false
                                }
                                .padding(vertical = 10.dp)
                        ) {
                            UserAvatar(username = user.username, avatarUrl = user.avatarUrl, size = 36.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("@${user.username}", color = Color.White)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddMemberDialog = false }) { Text(strings.close) }
            }
        )
    }
}
