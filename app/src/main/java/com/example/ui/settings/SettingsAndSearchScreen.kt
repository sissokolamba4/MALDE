package com.example.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.BlockedUserRecord
import com.example.data.model.UserProfile
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppLanguage
import com.example.i18n.LocalAppStrings
import com.example.ui.components.UserAvatar
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.MidnightCanvas
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.MidnightSurfaceVariant
import com.example.ui.theme.NeonCyan
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsAndSearchScreen(
    currentUserId: String,
    activeUsers: List<UserProfile>,
    blockedUsers: List<BlockedUserRecord>,
    followingIds: Set<String>,
    onBack: () -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onFollowToggle: (UserProfile, Boolean) -> Unit,
    onBlockUser: (UserProfile) -> Unit,
    onUnblockUser: (String) -> Unit,
    onReportUser: (UserProfile, String, (Result<Boolean>) -> Unit) -> Unit,
    onSignOut: () -> Unit
) {
    val strings = LocalAppStrings.current
    val currentLanguage = LocalAppLanguage.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var searchQuery by remember { mutableStateOf("") }
    var reportTarget by remember { mutableStateOf<UserProfile?>(null) }

    val blockedSet = remember(blockedUsers) { blockedUsers.map { it.blockedId }.toSet() }
    val filteredUsers = remember(searchQuery, activeUsers, currentUserId) {
        val q = searchQuery.trim().lowercase()
        activeUsers
            .filter { it.id != currentUserId }
            .filter { q.isEmpty() || it.usernameLower.contains(q) }
    }

    Scaffold(
        containerColor = MidnightCanvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.close, tint = Color.White)
                    }
                },
                title = { Text(strings.settingsTitle, style = MaterialTheme.typography.titleLarge) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MidnightCanvas,
                    titleContentColor = Color.White
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Section 1: 4 Languages with immediate RTL / writing update
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MidnightSurface,
                    border = BorderStroke(1.dp, MidnightSurfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Language, contentDescription = null, tint = NeonCyan)
                            Text(strings.languageSectionTitle, style = MaterialTheme.typography.titleMedium, color = Color.White)
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppLanguage.entries.forEach { lang ->
                                FilterChip(
                                    selected = currentLanguage == lang,
                                    onClick = { onLanguageSelected(lang) },
                                    label = { Text(lang.nativeName) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ElectricCoral.copy(alpha = 0.25f),
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("settings_lang_${lang.code}")
                                )
                            }
                        }
                    }
                }
            }

            // Section 2: Account Search Bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(strings.searchAccountsPlaceholder) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("account_search_input")
                )
            }

            if (filteredUsers.isEmpty()) {
                item {
                    Text(
                        text = strings.noAccountsFound,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(filteredUsers, key = { it.id }) { user ->
                    val isBlocked = user.id in blockedSet
                    val isFollowing = user.id in followingIds
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MidnightSurface,
                        border = BorderStroke(1.dp, MidnightSurfaceVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenUserProfile(user.id) }
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                UserAvatar(
                                    username = user.username,
                                    avatarUrl = user.avatarUrl,
                                    size = 44.dp,
                                    hasStatusVideo = !user.statusVideoUrl.isNullOrBlank()
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("@${user.username}", style = MaterialTheme.typography.titleMedium, color = Color.White)
                                    Text(
                                        text = "${user.followersCount} ${strings.followersLabel} • ${strings.reportsProgressLabel}: ${user.reportsCount}/100",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (user.accountBlocked) ElectricCoral else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = { onFollowToggle(user, isFollowing) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isFollowing) MidnightSurfaceVariant else ElectricCoral
                                    )
                                ) {
                                    Text(if (isFollowing) strings.followingLabel else "+")
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        if (isBlocked) onUnblockUser(user.id) else onBlockUser(user)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (isBlocked) strings.unblockUserButton else strings.blockUserButton)
                                }
                                OutlinedButton(
                                    onClick = { reportTarget = user },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Flag, contentDescription = null, tint = ElectricCoral, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.reportUserButton, color = ElectricCoral)
                                }
                            }
                        }
                    }
                }
            }

            // Section 3: Blocked Accounts
            if (blockedUsers.isNotEmpty()) {
                item {
                    HorizontalDivider(color = MidnightSurfaceVariant)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(strings.blockedUsersTitle, style = MaterialTheme.typography.titleMedium, color = Color.White)
                }
                items(blockedUsers, key = { it.id }) { blocked ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MidnightSurface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Text("@${blocked.blockedUsername}", color = Color.White)
                            TextButton(onClick = { onUnblockUser(blocked.blockedId) }) {
                                Text(strings.unblockUserButton, color = NeonCyan)
                            }
                        }
                    }
                }
            }

            // Section 4: Sign Out
            item {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = ElectricCoral)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.signOutButton, color = ElectricCoral)
                }
            }
        }
    }

    val targetToReport = reportTarget
    if (targetToReport != null) {
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reportTarget = null },
            containerColor = MidnightSurface,
            title = { Text("${strings.reportUserButton} @${targetToReport.username}", color = Color.White) },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(300) },
                    label = { Text(strings.reportReasonHint) },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReportUser(targetToReport, reason) { res ->
                            reportTarget = null
                            scope.launch {
                                val blockedNow = res.getOrDefault(false)
                                snackbarHostState.showSnackbar(
                                    if (blockedNow) strings.accountBlockedBadge else strings.reportSubmitted
                                )
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral)
                ) {
                    Text(strings.confirm)
                }
            },
            dismissButton = {
                TextButton(onClick = { reportTarget = null }) { Text(strings.cancel) }
            }
        )
    }
}
