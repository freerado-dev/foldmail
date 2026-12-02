package com.foldmail.app.ui

import androidx.compose.foundation.background
import com.foldmail.designsystem.softGlow
import com.foldmail.designsystem.softRaised
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Refresh
import com.foldmail.app.platform.onRightClick
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.foldmail.app.Folder
import com.foldmail.app.ListView
import com.foldmail.app.MailUiState
import com.foldmail.app.formatTimestamp
import com.foldmail.app.isSelfNote
import com.foldmail.app.previewOf
import com.foldmail.app.sectionOf
import com.foldmail.app.title
import com.foldmail.domain.threading.PersonConversation

/** Icon-only tabs so they never run out of room when the list pane is dragged narrow. */
private enum class Tab(val view: ListView, val label: String, val icon: ImageVector) {
    All(ListView.All, "Všetky", Icons.Filled.Inbox),
    Notes(ListView.Notes, "Poznámky", Icons.Filled.StickyNote2),
    Starred(ListView.Starred, "S hviezdičkou", Icons.Filled.Star),
}

/** Compact Spike-style list: tabs, pinned block, day sections, three text lines per chat. */
@Composable
fun ConversationListPane(
    ui: MailUiState,
    selectedKey: String?,
    onOpen: (String) -> Unit,
    actions: RowActions,
    onView: (ListView) -> Unit,
    onOpenDrawer: () -> Unit,
    modifier: Modifier = Modifier,
    heading: String? = null,
    groupsOnly: Boolean = false,
    listState: androidx.compose.foundation.lazy.LazyListState = androidx.compose.foundation.lazy.rememberLazyListState(),
    search: SearchState = remember { SearchState() },
    onRefresh: () -> Unit = {},
) {
    var pinnedOpen by rememberSaveable { mutableStateOf(true) }
    var revealedKey by remember { mutableStateOf<String?>(null) }
    var moreFor by remember { mutableStateOf<PersonConversation?>(null) }
    var confirmEmpty by remember { mutableStateOf(false) }
    if (confirmEmpty) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmEmpty = false },
            title = { Text("Vyprázdniť kôš?") },
            text = { Text("Všetky správy v koši sa natrvalo vymažú.") },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { confirmEmpty = false; actions.emptyTrash() }) { Text("Vymazať", color = Color(0xFFE53935)) } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { confirmEmpty = false }) { Text("Zrušiť") } },
        )
    }

    val view = ui.view
    val visible = remember(ui, view, groupsOnly) {
        ui.conversations
            .filter { !groupsOnly || it.isGroup }
            .filter {
                when (view) {
                    ListView.Notes -> it.isSelfNote(ui.selfAddress)
                    ListView.Starred -> it.key in ui.starred || it.messages.any { m -> m.localId in ui.flags.starredMsgs }
                    else -> true
                }
            }
    }
    // Compose keeps the list anchored to the item that was on top, so mail arriving above it stays hidden.
    // While the user is at the very top we follow the newest mail instead.
    var stickToTop by remember { androidx.compose.runtime.mutableStateOf(true) }
    androidx.compose.runtime.LaunchedEffect(listState) {
        androidx.compose.runtime.snapshotFlow { listState.isScrollInProgress }.collect { moving ->
            if (!moving) stickToTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
        }
    }
    val newest = visible.firstOrNull()
    androidx.compose.runtime.LaunchedEffect(newest?.key, newest?.last?.localId) {
        if (stickToTop) listState.scrollToItem(0)
    }
    val pinned = if (view == ListView.Archived || view == ListView.Trash) emptyList() else visible.filter { it.key in ui.pinned }
    val sections = remember(visible, pinned) { visible.filter { it !in pinned }.groupBy { sectionOf(it.last.sentAtMillis) } }

    val account = ui.accounts.firstOrNull { it.id == ui.selectedAccount }
    val title = heading ?: when {
        view == ListView.Archived -> "Archív"
        view == ListView.Trash -> "Kôš"
        account != null -> account.name
        else -> "Zjednotené"
    }
    val subtitle = account?.email ?: "Účtov: ${ui.accountCount}"

    val softHdr = com.foldmail.designsystem.LocalSoft.current
    if (search.open) SearchPane(ui, search, actions, onOpen, modifier) else Column(modifier.safeTop()) {
        Column(
            if (softHdr) Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp)
                .softRaised(22.dp, MaterialTheme.colorScheme.background, 4.dp).padding(horizontal = 4.dp, vertical = 2.dp)
            else Modifier,
        ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(30.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).clickable(onClick = onOpenDrawer),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Email, "Účty", tint = Color.White, modifier = Modifier.size(16.dp)) }
            Column(Modifier.padding(start = 10.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.weight(1f))
            if (view == ListView.Trash && visible.isNotEmpty()) {
                IconButton(onClick = { confirmEmpty = true }) { Icon(Icons.Filled.DeleteSweep, contentDescription = "Vyprázdniť kôš") }
            }
            IconButton(onClick = onRefresh) { Icon(Icons.Filled.Refresh, contentDescription = "Obnoviť") }
            IconButton(onClick = { search.open = true }) { Icon(Icons.Filled.Search, contentDescription = "Hľadať") }
        }
        Row(Modifier.fillMaxWidth()) {
            Tab.entries.forEach { t ->
                val active = t.view == view
                Column(
                    Modifier.weight(1f).clickable { onView(t.view) }.padding(top = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        t.icon, contentDescription = t.label, modifier = Modifier.size(20.dp),
                        tint = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Box(
                        Modifier.padding(top = 2.dp).height(2.dp).fillMaxWidth(0.4f)
                            .background(if (active) MaterialTheme.colorScheme.onSurface else Color.Transparent),
                    )
                }
            }
        }
        }
        if (!softHdr) HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
        if (ui.syncing) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp))
        ui.syncProgress?.let {
            Text(it, Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp), fontSize = 10.sp, lineHeight = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ui.syncError?.let {
            Text(
                it, Modifier.fillMaxWidth().background(Color(0xFFFFF0F0)).padding(horizontal = 12.dp, vertical = 4.dp),
                color = Color(0xFFB00020), fontSize = 11.sp, lineHeight = 14.sp, maxLines = 3, overflow = TextOverflow.Ellipsis,
            )
        }

        Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), state = listState) {
            if (pinned.isNotEmpty()) {
                item(key = "hdr-pinned") {
                    SectionHeader("Pripnuté (${pinned.size})", expandable = true, open = pinnedOpen) { pinnedOpen = !pinnedOpen }
                }
                if (pinnedOpen) items(pinned, key = { "p-" + it.key }) { c ->
                    ConversationRow(c, ui, c.key == selectedKey, revealedKey == c.key, { revealedKey = if (it) c.key else null }, onOpen, actions, onOpenDrawer) { moreFor = c }
                }
            }
            sections.forEach { (name, list) ->
                item(key = "hdr-$name") { SectionHeader(name) }
                items(list, key = { it.key }) { c ->
                    ConversationRow(c, ui, c.key == selectedKey, revealedKey == c.key, { revealedKey = if (it) c.key else null }, onOpen, actions, onOpenDrawer) { moreFor = c }
                }
            }
        }
        }
    }

    moreFor?.let { c ->
        MoreMenuDialog(c, ui, actions, onDismiss = { moreFor = null; revealedKey = null })
    }
}

@Composable
private fun SectionHeader(text: String, expandable: Boolean = false, open: Boolean = true, onToggle: () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = expandable, onClick = onToggle).padding(horizontal = 12.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold)
        if (expandable) Icon(if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null, Modifier.size(16.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ConversationRow(
    c: PersonConversation,
    ui: MailUiState,
    selected: Boolean,
    revealed: Boolean,
    onRevealedChange: (Boolean) -> Unit,
    onOpen: (String) -> Unit,
    actions: RowActions,
    onSwipeRight: () -> Unit,
    onMore: () -> Unit,
) {
    val title = remember(c, ui.names, ui.selfAddress) { c.title(ui.names, ui.selfAddress) }
    val unread = c.unreadCount > 0
    val last = c.last
    val hasAttachment = ui.attachments[last.localId].orEmpty().isNotEmpty()
    val base = MaterialTheme.typography.bodyMedium
    val titleStyle = base.copy(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = if (unread) FontWeight.Bold else FontWeight.Medium)
    val subjectStyle = base.copy(fontSize = 11.sp, lineHeight = 15.sp, fontWeight = if (unread) FontWeight.SemiBold else FontWeight.Normal)
    val previewStyle: TextStyle = base.copy(fontSize = 10.sp, lineHeight = 14.sp)

    var askTrash by remember { mutableStateOf(false) }
    var askForever by remember { mutableStateOf(false) }
    if (askForever) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { askForever = false; onRevealedChange(false) },
            title = { Text("Vymazať natrvalo?") },
            text = { Text("Správy sa nedajú vrátiť späť.") },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { askForever = false; onRevealedChange(false); actions.moveTo(c.key, Folder.Trash) }) { Text("Vymazať", color = Color(0xFFE53935)) } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { askForever = false; onRevealedChange(false) }) { Text("Zrušiť") } },
        )
    }
    if (askTrash) {
        TrashChoiceDialog(
            count = c.messages.size,
            onLast = { askTrash = false; onRevealedChange(false); actions.trashMessage(c.last.localId) },
            onAll = { askTrash = false; onRevealedChange(false); actions.moveTo(c.key, Folder.Trash) },
            onDismiss = { askTrash = false; onRevealedChange(false) },
        )
    }
    SwipeRevealRow(
        revealed = revealed,
        onRevealedChange = onRevealedChange,
        actionsWidth = 216.dp,
        onSwipeRight = onSwipeRight,
        actions = {
            SwipeActionButtons(
                onMore = onMore,
                onTrash = { if (ui.view == ListView.Trash) askForever = true else if (c.messages.size > 1) askTrash = true else actions.moveTo(c.key, Folder.Trash) },
                onArchive = { actions.moveTo(c.key, Folder.Archive) },
            )
        },
    ) {
        val soft = com.foldmail.designsystem.LocalSoft.current
        val rowShape = RoundedCornerShape(if (soft) 18.dp else 0.dp)
        Row(
            Modifier
                .fillMaxWidth()
                // Opaque full-width base first, so the swipe actions behind the row never show through the soft margins.
                .background(MaterialTheme.colorScheme.background)
                .then(if (soft) Modifier.padding(horizontal = 6.dp, vertical = 2.dp) else Modifier)
                .then(if (soft && selected) Modifier.softRaised(18.dp, MaterialTheme.colorScheme.surfaceVariant, 4.dp) else Modifier)
                .clip(rowShape)
                // Unread chats get a light tint of the accent colour.
                .background(
                    when {
                        selected -> MaterialTheme.colorScheme.surfaceVariant
                        unread -> MaterialTheme.colorScheme.primary.copy(alpha = 0.07f)
                        else -> Color.Transparent
                    },
                )
                .onRightClick(onMore)
                .combinedClickable(onClick = { if (revealed) onRevealedChange(false) else onOpen(c.key) }, onLongClick = onMore)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box {
                Avatar(title, size = 36.dp, isGroup = c.isGroup, address = c.participants.singleOrNull())
                // Blue "new" dot on the avatar, like an unread mark in Mail.
                if (unread) Box(
                    Modifier.align(Alignment.TopStart).size(12.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.background).padding(2.dp)
                        .clip(CircleShape).background(Color(0xFF0A84FF)),
                )
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(width = 4.dp, height = 13.dp).clip(RoundedCornerShape(2.dp)).background(Color(ui.accountColor(last.accountId))))
                    // Name (and flags) take all free space, so the time is always flush right.
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Text(title, Modifier.weight(1f, fill = false).padding(start = 5.dp), maxLines = 1, overflow = TextOverflow.Ellipsis, style = titleStyle)
                        if (c.key in ui.flags.muted) Icon(Icons.Filled.NotificationsOff, null, Modifier.padding(start = 4.dp).size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (c.key in ui.flags.priority) Icon(Icons.Filled.PriorityHigh, null, Modifier.padding(start = 2.dp).size(12.dp), tint = Color(0xFFFF3B30))
                    }
                    Text(formatTimestamp(last.sentAtMillis), Modifier.padding(start = 8.dp), fontSize = 9.sp, lineHeight = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(last.subject, maxLines = 1, overflow = TextOverflow.Ellipsis, style = subjectStyle)
                val preview = (if (hasAttachment) "[Prílohy] " else "") +
                    (if (last.isOutgoing) "Ty: " else "") + (ui.previews[last.localId] ?: previewOf(ui.bodies[last.localId].orEmpty()))
                Text(preview, maxLines = 1, overflow = TextOverflow.Ellipsis, style = previewStyle, color = if (unread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f))
            }
            if (unread) {
                val badge = if (soft) com.foldmail.designsystem.SoftRed else MaterialTheme.colorScheme.primary
                Box(
                    Modifier.padding(top = 2.dp).softGlow(badge, 10.dp, 3.dp).clip(CircleShape).background(badge)
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                ) { Text(c.unreadCount.toString(), color = MaterialTheme.colorScheme.onPrimary, fontSize = 10.sp, lineHeight = 12.sp) }
            }
        }
    }
}

/** Asks what to delete when a chat holds more than one message. */
@Composable
private fun TrashChoiceDialog(count: Int, onLast: () -> Unit, onAll: () -> Unit, onDismiss: () -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        androidx.compose.material3.Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.background) {
            Column {
                // Whole chat first (plain), the last message alone below in red.
                Row(
                    Modifier.fillMaxWidth().clickable(onClick = onAll).padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Delete, null, Modifier.size(24.dp))
                    Text("Vymazať všetky správy ($count)", Modifier.padding(start = 16.dp))
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                Row(
                    Modifier.fillMaxWidth().clickable(onClick = onLast).padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Delete, null, Modifier.size(24.dp), tint = Color(0xFFE53935))
                    Text("Vymazať poslednú správu", Modifier.padding(start = 16.dp), color = Color(0xFFE53935))
                }
            }
        }
    }
}
