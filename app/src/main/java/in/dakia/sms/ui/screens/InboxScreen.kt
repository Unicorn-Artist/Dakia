package `in`.dakia.sms.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MarkChatUnread
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.dakia.sms.R
import `in`.dakia.sms.model.DltSuffix
import `in`.dakia.sms.model.SmsCategory
import `in`.dakia.sms.model.SmsThread
import `in`.dakia.sms.model.SwipeAction
import `in`.dakia.sms.ui.DakiaUiState
import `in`.dakia.sms.ui.components.DltSuffixBadge
import `in`.dakia.sms.ui.components.OfflineShieldPill
import `in`.dakia.sms.ui.components.OtpCopyChip
import `in`.dakia.sms.ui.components.SenderAvatar
import `in`.dakia.sms.ui.components.formatRelativeTime
import `in`.dakia.sms.ui.components.pinchToZoomScale
import `in`.dakia.sms.ui.theme.DakiaTheme
import `in`.dakia.sms.ui.theme.MonoSmall
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun InboxScreen(
    state: DakiaUiState,
    filteredThreads: List<SmsThread>,
    onOpenThread: (Long) -> Unit,
    onOpenLookup: (String?) -> Unit,
    onOpenSettings: () -> Unit,
    onSelectCategory: (SmsCategory) -> Unit,
    onToggleUnread: () -> Unit,
    onToggleOtp: () -> Unit,
    onToggleSim: (Int) -> Unit,
    onSearchChange: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleArchive: (String) -> Unit,
    onToggleMute: (String) -> Unit,
    onToggleBlock: (String, Boolean) -> Unit,
    onDeleteThread: (Long) -> Unit,
    onZoomChange: (Float) -> Unit,
    onRequestPermissions: () -> Unit,
    onNewCompose: (String) -> Unit,
    onSendGroupSms: (List<String>, String, Int) -> Unit,
    onToggleShowArchived: () -> Unit,
    onMarkAllRead: () -> Unit,
    onMarkThreadRead: (Long) -> Unit,
    onSearchContactsAsync: suspend (String) -> List<Pair<String, String>>,
    onPickContact: () -> Unit,
    onRequestContactsPermission: () -> Unit
) {
    val c = DakiaTheme.colors
    var searchExpanded by remember { mutableStateOf(false) }
    var showNewDialog by remember { mutableStateOf(false) }
    var selectedMenuThread by remember { mutableStateOf<SmsThread?>(null) }

    val pinnedThreads = remember(state.threads) {
        state.threads.filter { it.isPinned && !it.isArchived }.take(3)
    }
    val unreadTotal = remember(state.threads) {
        state.threads.count { !it.isArchived && it.unreadCount > 0 }
    }
    val spamCount = remember(state.threads) {
        state.threads.count { it.isSpam && !it.isArchived }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .pinchToZoomScale(state.settings.zoomScale, onScaleChange = onZoomChange)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Sticky Header matching Stitch Inbox.html
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.surface)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.dakia_brand_icon),
                            contentDescription = "Dakia",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                        )
                        Text(
                            text = if (state.showArchived) "Archived" else "Dakia",
                            style = MaterialTheme.typography.headlineMedium,
                            color = c.onSurface
                        )
                        OfflineShieldPill()
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HeaderIconBtn(Icons.Filled.Search, "Search SMS or DLT ID") {
                            searchExpanded = !searchExpanded
                            if (!searchExpanded) onSearchChange("")
                        }
                        HeaderIconBtn(Icons.Filled.VerifiedUser, "Sender Lookup") {
                            onOpenLookup(null)
                        }
                        HeaderIconBtn(Icons.Filled.Tune, "Privacy and zoom settings") {
                            onOpenSettings()
                        }
                    }
                }

                AnimatedVisibility(visible = searchExpanded) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchChange,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text("Search sender, DLT ID, text or OTP…", color = c.outline)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(999.dp),
                        leadingIcon = {
                            Icon(Icons.Filled.Search, contentDescription = null, tint = c.outline)
                        },
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "Clear",
                                    tint = c.outline,
                                    modifier = Modifier.clickable { onSearchChange("") }
                                )
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = c.primary,
                            unfocusedBorderColor = c.outlineVariant,
                            focusedContainerColor = c.surfaceContainer,
                            unfocusedContainerColor = c.surfaceContainer,
                            focusedTextColor = c.onSurface,
                            unfocusedTextColor = c.onSurface
                        )
                    )
                }

                // Category Tabs for Indian DLT SMS organization
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SmsCategory.entries.forEach { cat ->
                        val selected = state.selectedCategory == cat
                        val label = if (cat == SmsCategory.SPAM && spamCount > 0) {
                            "${cat.tabLabel} ($spamCount)"
                        } else cat.tabLabel
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) c.primary else c.surfaceContainer)
                                .clickable { onSelectCategory(cat) }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) c.onPrimary else c.onSurfaceVariant
                            )
                        }
                    }
                }

                // Quick Filter Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterPill(
                        text = "Unread ($unreadTotal)",
                        selected = state.filterUnreadOnly,
                        onClick = onToggleUnread
                    )
                    FilterPill(
                        text = "OTPs Only",
                        selected = state.filterOtpOnly,
                        leadingIcon = Icons.Filled.Pin,
                        leadingTint = c.transactional,
                        onClick = onToggleOtp
                    )
                    state.sims.forEach { sim ->
                        FilterPill(
                            text = sim.shortLabel,
                            selected = state.filterSimSlot == sim.slotIndex,
                            leadingIcon = Icons.Filled.SimCard,
                            onClick = { onToggleSim(sim.slotIndex) }
                        )
                    }
                    FilterPill(
                        text = if (state.showArchived) "Show Inbox" else "Archived",
                        selected = state.showArchived,
                        leadingIcon = Icons.Filled.Archive,
                        onClick = onToggleShowArchived
                    )
                    if (unreadTotal > 0) {
                        FilterPill(
                            text = "Mark all read",
                            selected = false,
                            onClick = onMarkAllRead
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = c.outlineVariant)

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 96.dp)
            ) {
                // Permission / Default SMS banner if running in demo preview
                if (!state.hasSmsPermission || !state.isDefaultSmsApp) {
                    item(key = "perm_banner") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(c.surfaceContainerHigh)
                                .border(1.dp, c.outlineVariant, RoundedCornerShape(16.dp))
                                .clickable { onRequestPermissions() }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = null,
                                tint = c.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (!state.hasSmsPermission) "Grant SMS access" else "Set Dakia as Default SMS app",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.onSurface
                                )
                                Text(
                                    text = if (!state.hasSmsPermission)
                                        "Tap to load your real SMS inbox offline with TRAI DLT decoding."
                                    else
                                        "Required to delete SMS, auto-clear OTPs & store sent replies.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "Enable",
                                style = MaterialTheme.typography.labelLarge,
                                color = c.primary
                            )
                        }
                    }
                }

                // Pinned Conversations Strip
                if (pinnedThreads.isNotEmpty() && !state.showArchived && state.searchQuery.isBlank() && state.selectedCategory == SmsCategory.ALL) {
                    item(key = "pinned_strip") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "PINNED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.outline
                                )
                                Text(
                                    text = "Pinch to zoom · ${String.format(Locale.ENGLISH, "%.1fx", state.settings.zoomScale)}",
                                    style = MonoSmall,
                                    color = c.outline
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pinnedThreads.forEach { pt ->
                                    PinnedCard(
                                        thread = pt,
                                        modifier = Modifier.weight(1f),
                                        onClick = { onOpenThread(pt.threadId) }
                                    )
                                }
                                repeat((3 - pinnedThreads.size).coerceAtLeast(0)) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                        HorizontalDivider(thickness = 1.dp, color = c.outlineVariant)
                    }
                }

                if (filteredThreads.isEmpty()) {
                    item(key = "empty") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 32.dp, vertical = 64.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MarkChatUnread,
                                contentDescription = null,
                                tint = c.outline,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = if (!state.hasSmsPermission) "No SMS access yet" else "No matching messages",
                                style = MaterialTheme.typography.titleLarge,
                                color = c.onSurface
                            )
                            Text(
                                text = if (!state.hasSmsPermission)
                                    "Dakia shows only your real SMS messages. Grant SMS permission to load your inbox."
                                else
                                    "All filtering runs locally on your phone with zero internet access.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.onSurfaceVariant
                            )
                            if (!state.hasSmsPermission) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(
                                    onClick = onRequestPermissions,
                                    colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                                    shape = CircleShape
                                ) {
                                    Text("Grant SMS Access")
                                }
                            }
                        }
                    }
                }

                items(filteredThreads, key = { it.threadId }, contentType = { "thread" }) { thread ->
                    fun performSwipe(action: SwipeAction) {
                        when (action) {
                            SwipeAction.PIN -> onTogglePin(thread.address)
                            SwipeAction.ARCHIVE -> onToggleArchive(thread.address)
                            SwipeAction.MARK_READ -> onMarkThreadRead(thread.threadId)
                            SwipeAction.NEW_MESSAGE -> showNewDialog = true
                            SwipeAction.DELETE -> onDeleteThread(thread.threadId)
                            SwipeAction.NONE -> Unit
                        }
                    }
                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            when (value) {
                                SwipeToDismissBoxValue.StartToEnd -> {
                                    performSwipe(state.settings.swipeRightAction)
                                    false
                                }
                                SwipeToDismissBoxValue.EndToStart -> {
                                    performSwipe(state.settings.swipeLeftAction)
                                    false
                                }
                                SwipeToDismissBoxValue.Settled -> false
                            }
                        }
                    )

                    SwipeToDismissBox(
                        state = dismissState,
                        enableDismissFromStartToEnd = state.settings.swipeRightAction != SwipeAction.NONE,
                        enableDismissFromEndToStart = state.settings.swipeLeftAction != SwipeAction.NONE,
                        backgroundContent = {
                            val color = when (dismissState.targetValue) {
                                SwipeToDismissBoxValue.StartToEnd -> if (state.settings.swipeRightAction == SwipeAction.DELETE) c.errorContainer else c.primaryContainer
                                SwipeToDismissBoxValue.EndToStart -> if (state.settings.swipeLeftAction == SwipeAction.DELETE) c.errorContainer else c.surfaceContainerHighest
                                SwipeToDismissBoxValue.Settled -> c.background
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(color)
                                    .padding(horizontal = 24.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (state.settings.swipeRightAction == SwipeAction.NONE) "" else state.settings.swipeRightAction.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = c.onPrimaryContainer
                                )
                                Text(
                                    text = if (state.settings.swipeLeftAction == SwipeAction.NONE) "" else state.settings.swipeLeftAction.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = c.onSurface
                                )
                            }
                        },
                        content = {
                            Box {
                                ConversationRow(
                                    thread = thread,
                                    zoomScale = state.settings.zoomScale,
                                    onClick = { onOpenThread(thread.threadId) },
                                    onLongClick = { selectedMenuThread = thread },
                                    onHeaderClick = { onOpenLookup(thread.address) }
                                )

                                DropdownMenu(
                                    expanded = selectedMenuThread?.threadId == thread.threadId,
                                    onDismissRequest = { selectedMenuThread = null },
                                    containerColor = c.surfaceContainerHigh
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(if (thread.isPinned) "Unpin" else "Pin to top", color = c.onSurface) },
                                        leadingIcon = { Icon(Icons.Filled.PushPin, null, tint = c.primary) },
                                        onClick = { selectedMenuThread = null; onTogglePin(thread.address) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Inspect Sender ID", color = c.onSurface) },
                                        leadingIcon = { Icon(Icons.Filled.VerifiedUser, null, tint = c.govt) },
                                        onClick = { selectedMenuThread = null; onOpenLookup(thread.address) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (thread.isMuted) "Unmute" else "Mute alerts", color = c.onSurface) },
                                        leadingIcon = { Icon(Icons.Filled.NotificationsOff, null, tint = c.service) },
                                        onClick = { selectedMenuThread = null; onToggleMute(thread.address) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (thread.isArchived) "Unarchive" else "Archive", color = c.onSurface) },
                                        leadingIcon = { Icon(Icons.Filled.Archive, null, tint = c.onSurfaceVariant) },
                                        onClick = { selectedMenuThread = null; onToggleArchive(thread.address) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (thread.isBlocked) "Unblock sender" else "Block sender", color = c.error) },
                                        leadingIcon = { Icon(Icons.Filled.Block, null, tint = c.error) },
                                        onClick = { selectedMenuThread = null; onToggleBlock(thread.address, !thread.isBlocked) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete thread", color = c.error) },
                                        leadingIcon = { Icon(Icons.Filled.Delete, null, tint = c.error) },
                                        onClick = { selectedMenuThread = null; onDeleteThread(thread.threadId) }
                                    )
                                }
                            }
                        }
                    )
                    HorizontalDivider(thickness = 1.dp, color = c.outlineVariant)
                }
            }
        }

        // Floating Compose Button matching Stitch Inbox.html
        FloatingActionButton(
            onClick = { showNewDialog = true },
            containerColor = c.primary,
            contentColor = c.onPrimary,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("New SMS", style = MaterialTheme.typography.labelLarge)
            }
        }
    }

    if (showNewDialog) {
        var recipient by remember { mutableStateOf("") }
        var groupBody by remember { mutableStateOf("") }
        var contactSuggestions by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
        val parsedRecipients = remember(recipient) {
            recipient.split(",", ";").map { it.trim() }.filter { it.isNotEmpty() }
        }
        val isGroup = parsedRecipients.size > 1
        val activeQuery = recipient.substringAfterLast(",").trim()

        LaunchedEffect(activeQuery, state.hasContactsPermission) {
            contactSuggestions = if (state.hasContactsPermission) {
                onSearchContactsAsync(activeQuery)
            } else {
                emptyList()
            }
        }

        AlertDialog(
            onDismissRequest = { showNewDialog = false },
            containerColor = c.surfaceContainer,
            title = { Text(if (isGroup) "Group SMS (${parsedRecipients.size})" else "New SMS", color = c.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = recipient,
                        onValueChange = { recipient = it },
                        placeholder = { Text("Search name, number, or group (comma)", color = c.outline) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = c.primary,
                            unfocusedBorderColor = c.outlineVariant,
                            focusedTextColor = c.onSurface,
                            unfocusedTextColor = c.onSurface
                        )
                    )

                    // Native Android Contact Picker button (works with or without READ_CONTACTS!)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.surfaceContainerHigh)
                                .border(1.dp, c.outlineVariant, RoundedCornerShape(12.dp))
                                .clickable {
                                    showNewDialog = false
                                    onPickContact()
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                        ) {
                            Icon(Icons.Filled.Contacts, contentDescription = null, tint = c.primary, modifier = Modifier.size(16.dp))
                            Text("Choose from Contacts", style = MaterialTheme.typography.labelLarge, color = c.primary)
                        }
                    }

                    if (!state.hasContactsPermission) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(c.surfaceContainerLow)
                                .border(1.dp, c.outlineVariant, RoundedCornerShape(10.dp))
                                .clickable { onRequestContactsPermission() }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Allow Contacts to list them inline",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Text("Allow", style = MaterialTheme.typography.labelLarge, color = c.primary)
                        }
                    }

                    if (isGroup) {
                        OutlinedTextField(
                            value = groupBody,
                            onValueChange = { groupBody = it },
                            placeholder = { Text("Message to send to all (${parsedRecipients.size})", color = c.outline) },
                            shape = RoundedCornerShape(14.dp),
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = c.primary,
                                unfocusedBorderColor = c.outlineVariant,
                                focusedTextColor = c.onSurface,
                                unfocusedTextColor = c.onSurface
                            )
                        )
                    }

                    if (contactSuggestions.isNotEmpty()) {
                        Text(
                            text = if (activeQuery.isEmpty()) "Contacts" else "Matching Contacts",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.outline
                        )
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(contactSuggestions, key = { "${it.first}_${it.second}" }) { (name, number) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(c.surfaceContainerHigh)
                                        .clickable {
                                            if (recipient.contains(",")) {
                                                recipient = recipient.substringBeforeLast(",") + ", $number, "
                                            } else {
                                                showNewDialog = false
                                                onNewCompose(number)
                                            }
                                        }
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = c.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(number, style = MonoSmall.copy(fontSize = 11.sp), color = c.outline)
                                }
                            }
                        }
                    } else if (state.hasContactsPermission) {
                        Text(
                            text = if (activeQuery.isEmpty()) "No contacts found on this device." else "No contacts matching \"$activeQuery\".",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.outline
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (isGroup && groupBody.isNotBlank()) {
                            showNewDialog = false
                            onSendGroupSms(parsedRecipients, groupBody.trim(), state.selectedSimSlot)
                        } else if (parsedRecipients.size == 1) {
                            showNewDialog = false
                            onNewCompose(parsedRecipients.first())
                        }
                    },
                    enabled = if (isGroup) groupBody.isNotBlank() else parsedRecipients.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary)
                ) { Text(if (isGroup) "Send All" else "Start") }
            },
            dismissButton = {
                TextButton(onClick = { showNewDialog = false }) {
                    Text("Cancel", color = c.onSurfaceVariant)
                }
            }
        )
    }
}

@Composable
private fun HeaderIconBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    val c = DakiaTheme.colors
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(c.surfaceContainer)
            .border(1.dp, c.outlineVariant, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = c.onSurface, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun FilterPill(
    text: String,
    selected: Boolean,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    leadingTint: Color? = null,
    onClick: () -> Unit
) {
    val c = DakiaTheme.colors
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) c.primary else c.surfaceContainerLow)
            .border(1.dp, if (selected) c.primary else c.outlineVariant, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = if (selected) c.onPrimary else (leadingTint ?: c.onSurfaceVariant),
                modifier = Modifier.size(14.dp)
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) c.onPrimary else c.onSurfaceVariant
        )
    }
}

@Composable
private fun PinnedCard(
    thread: SmsThread,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val c = DakiaTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(c.surfaceContainerLow)
            .border(1.dp, c.outlineVariant, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        SenderAvatar(
            dltInfo = thread.dltInfo,
            size = 48.dp,
            showCornerBadge = true,
            isPinned = true,
            hasWarning = thread.hasScamWarning
        )
        Text(
            text = thread.dltInfo.displayName.substringBefore(" Ltd.").substringBefore(" Bank"),
            style = MaterialTheme.typography.labelLarge,
            color = c.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        val sub = when {
            thread.latestOtp != null -> "OTP"
            thread.dltInfo.isDltHeader -> "${thread.dltInfo.operatorCode}${thread.dltInfo.circleCode}-${thread.dltInfo.entityCode}".take(9)
            else -> "Personal"
        }
        val subColor = when (thread.dltInfo.suffix) {
            DltSuffix.T -> c.transactional
            DltSuffix.G -> c.govt
            DltSuffix.S -> c.service
            DltSuffix.P -> c.promo
            DltSuffix.NONE -> c.outline
        }
        Text(
            text = sub,
            style = MonoSmall.copy(fontSize = 11.sp),
            color = subColor,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationRow(
    thread: SmsThread,
    zoomScale: Float,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onHeaderClick: () -> Unit
) {
    val c = DakiaTheme.colors
    val bodySize = (14f * zoomScale.coerceIn(0.8f, 1.4f)).sp
    val bodyLine = (20f * zoomScale.coerceIn(0.8f, 1.4f)).sp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.surface)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        SenderAvatar(
            dltInfo = thread.dltInfo,
            size = 48.dp,
            hasWarning = thread.hasScamWarning
        )

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = thread.dltInfo.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = c.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    DltSuffixBadge(suffix = thread.dltInfo.suffix)
                    if (thread.isMuted && !thread.hasScamWarning) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsOff,
                            contentDescription = "Muted",
                            tint = c.outline,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = formatRelativeTime(thread.lastMessage.timestamp),
                        style = MonoSmall,
                        color = if (thread.unreadCount > 0) c.primary else c.outline
                    )
                    if (thread.unreadCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(c.primary.copy(alpha = 0.16f))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = thread.unreadCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = c.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Monospace DLT Header + color-coded Multi-SIM pill (row tap always opens thread; long-press -> Inspect Sender ID)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val note = thread.dltInfo.knownEntity?.note
                val headerMeta = buildString {
                    append(thread.address)
                    if (note != null && thread.dltInfo.isDltHeader) append(" · $note")
                }
                Text(
                    text = headerMeta,
                    style = MonoSmall.copy(fontSize = 11.sp),
                    color = if (thread.hasScamWarning) c.error else c.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                val simTint = if (thread.simSlot == 1) c.transactional else c.primary
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(simTint.copy(alpha = 0.14f))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(simTint)
                    )
                    Text(
                        text = thread.simLabel,
                        style = MonoSmall.copy(fontSize = 10.sp),
                        color = simTint,
                        maxLines = 1
                    )
                }
            }

            Text(
                text = thread.lastMessage.body,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = bodySize, lineHeight = bodyLine),
                color = if (thread.unreadCount > 0) c.onSurface else c.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (thread.latestOtp != null || thread.hasScamWarning) {
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (thread.latestOtp != null) {
                        OtpCopyChip(code = thread.latestOtp, suffix = thread.dltInfo.suffix)
                    }
                    if (thread.hasScamWarning) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(c.errorContainer)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = null,
                                tint = c.onErrorContainer,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Scam Warning",
                                style = MonoSmall.copy(fontSize = 11.sp),
                                color = c.onErrorContainer
                            )
                        }
                    }
                }
            }
        }
    }
}
