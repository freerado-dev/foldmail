package com.foldmail.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import com.foldmail.app.platform.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.ReplyAll
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.foldmail.designsystem.softRaised
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.foldmail.app.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.foldmail.app.MailUiState
import com.foldmail.app.formatChatStamp
import com.foldmail.app.nameOf
import com.foldmail.app.wrapHtml
import com.foldmail.domain.model.EmailMessage
import com.foldmail.domain.model.normalizeAddress

/** Resolves cid: images of a message's HTML; provided by the app shell. */
val LocalHtmlResolver = androidx.compose.runtime.staticCompositionLocalOf<suspend (Long) -> String?> { { null } }

enum class MessageAction { Reply, ReplyAll, Forward, Delete, ShowFull }

/**
 * Top padding that is never smaller than a comfortable minimum, so the content does not
 * start right under the camera/status bar when two apps share the screen.
 */
fun Modifier.safeTop(minimum: Int = 14, @Suppress("UNUSED_PARAMETER") cutout: Boolean = true): Modifier = padding(top = minimum.dp)

/** Samsung-style action row: Reply, Reply all, Forward, Delete and (in the chat) Full. */
@Composable
fun MessageActionBar(onAction: (MessageAction) -> Unit, modifier: Modifier = Modifier, showFullEntry: Boolean = true) {
    val soft = com.foldmail.designsystem.LocalSoft.current
    Column(modifier.fillMaxWidth().then(if (soft) Modifier.background(MaterialTheme.colorScheme.background) else Modifier)) {
        if (!soft) HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
        Row(
            Modifier.fillMaxWidth()
                .then(if (soft) Modifier.padding(horizontal = 12.dp, vertical = 5.dp).softRaised(26.dp, MaterialTheme.colorScheme.background, 4.dp).padding(vertical = 2.dp) else Modifier.padding(horizontal = 2.dp, vertical = 2.dp)),
        ) {
            ActionItem(Icons.AutoMirrored.Filled.Reply, "Odpovedať", Modifier.weight(1f)) { onAction(MessageAction.Reply) }
            ActionItem(Icons.AutoMirrored.Filled.ReplyAll, "Odpov. všetkým", Modifier.weight(1.3f)) { onAction(MessageAction.ReplyAll) }
            ActionItem(Icons.AutoMirrored.Filled.Forward, "Preposlať", Modifier.weight(1f)) { onAction(MessageAction.Forward) }
            ActionItem(Icons.Filled.Delete, "Odstrániť", Modifier.weight(1f)) { onAction(MessageAction.Delete) }
            if (showFullEntry) ActionItem(Icons.Filled.OpenInFull, "Full", Modifier.weight(0.8f)) { onAction(MessageAction.ShowFull) }
        }
    }
}

@Composable
private fun ActionItem(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.onSurface)
        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Full-screen message viewer: header, complete HTML body, action bar. */
@Composable
fun MessageViewPane(
    message: EmailMessage,
    ui: MailUiState,
    onBack: () -> Unit,
    onAction: (MessageAction) -> Unit,
    resolveHtml: suspend (Long) -> String?,
    modifier: Modifier = Modifier,
) {
    var loaded by remember(message.localId) { mutableStateOf(false) }
    val html by androidx.compose.runtime.produceState<String?>(null, message.localId) {
        value = try { resolveHtml(message.localId) } catch (_: Exception) { null }
        loaded = true
    }
    Column(modifier.background(MaterialTheme.colorScheme.background).safeTop()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Späť") }
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Text(
                    message.subject.ifBlank { "(bez predmetu)" },
                    style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${nameOf(normalizeAddress(message.from), ui.names)} · ${formatChatStamp(message.sentAtMillis)}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    com.foldmail.app.fromLine(message),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    com.foldmail.app.toLine(message),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
        val files = ui.attachments[message.localId].orEmpty()
        val soft = com.foldmail.designsystem.LocalSoft.current
        Box(Modifier.weight(1f).fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
            if (loaded) HtmlView(html, ui.bodies[message.localId].orEmpty(), Modifier.fillMaxSize().then(if (soft) Modifier.padding(14.dp) else Modifier))
            if (soft) androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                // Inset ("sunk in") shadow around the body: dark from top-left, light from bottom-right.
                val d = 16.dp.toPx(); val dark = Color(0x40000000); val none = Color.Transparent
                val light = Color(0x33FFFFFF)
                drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(dark, none), 0f, d), size = androidx.compose.ui.geometry.Size(size.width, d))
                drawRect(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(dark, none), 0f, d), size = androidx.compose.ui.geometry.Size(d, size.height))
                drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(none, light), size.height - d, size.height), topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - d), size = androidx.compose.ui.geometry.Size(size.width, d))
                drawRect(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(none, light), size.width - d, size.width), topLeft = androidx.compose.ui.geometry.Offset(size.width - d, 0f), size = androidx.compose.ui.geometry.Size(d, size.height))
            }
        }
        if (files.isNotEmpty()) {
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(
                Modifier.fillMaxWidth().heightIn(max = 230.dp)
                    .background(MaterialTheme.colorScheme.background)
                    .verticalScroll(androidx.compose.foundation.rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) { files.forEach { AttachmentTile(it, message.localId, siblings = files) } }
        }
        MessageActionBar(onAction, Modifier.navigationBarsPadding(), showFullEntry = false)
    }
}
