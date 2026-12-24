package com.foldmail.app.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.ReplyAll
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Translate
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
import androidx.compose.ui.composed
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.foldmail.app.MailUiState
import com.foldmail.app.formatChatStamp
import com.foldmail.app.nameOf
import com.foldmail.app.wrapHtml
import com.foldmail.domain.model.EmailMessage
import com.foldmail.domain.model.normalizeAddress

/** Resolves cid: images of a message's HTML; provided by the app shell. */
val LocalHtmlResolver = androidx.compose.runtime.staticCompositionLocalOf<suspend (Long) -> String?> { { null } }

/** A rich mail rendered inline as the sender made it. Tap opens the full viewer, long press selects. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun RichHtmlCard(
    message: EmailMessage, rawHtml: String, plain: String, selected: Boolean,
    onOpen: () -> Unit, onSelect: () -> Unit, modifier: Modifier = Modifier,
) {
    val resolver = LocalHtmlResolver.current
    val html by androidx.compose.runtime.produceState(rawHtml, message.localId) {
        value = try { resolver(message.localId) } catch (_: Exception) { null } ?: rawHtml
    }
    androidx.compose.material3.Surface(
        color = androidx.compose.ui.graphics.Color.White,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
        modifier = modifier.widthIn(max = 640.dp),
    ) {
        androidx.compose.foundation.layout.Box {
            // Fixed preview height: the row never changes size while the page loads (smooth scrolling); tap opens the full email.
            HtmlView(html.takeIf { it.isNotBlank() }, plain, Modifier.fillMaxWidth().height(240.dp), inline = true)
            // Transparent layer on top: the WebView never steals scroll gestures from the chat list.
            androidx.compose.foundation.layout.Box(
                Modifier.matchParentSize().combinedClickable(onClick = onOpen, onLongClick = onSelect),
            )
        }
    }
}

enum class MessageAction { Reply, ReplyAll, Forward, Delete, ShowFull }

/**
 * Top padding that is never smaller than a comfortable minimum, so the content does not
 * start right under the camera/status bar when two apps share the screen.
 */
@Composable
fun Modifier.safeTop(minimum: Int = 14, cutout: Boolean = true): Modifier = composed {
    val insets = if (cutout) WindowInsets.statusBars.union(WindowInsets.displayCutout) else WindowInsets.statusBars
    val d = LocalDensity.current
    // The system status bar is taller than its icons; give back a little of it so more of the screen is used.
    val top = with(d) { (insets.getTop(d).toDp() - 12.dp).coerceAtLeast(minimum.dp) }
    padding(top = top)
}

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

/** Renders the email as HTML (like a mail client) – falls back to the plain text. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HtmlView(html: String?, plain: String, modifier: Modifier = Modifier, inline: Boolean = false, bottomPadDp: Int = 0, onBottom: ((Boolean) -> Unit)? = null) {
    val page = remember(html, plain, bottomPadDp) { wrapHtml(html, plain, bottomPadDp) }
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = false
                // Default (window) acceleration: a forced hardware layer makes tall pages re-render when scrolling back up.
                isNestedScrollingEnabled = false
                isVerticalScrollBarEnabled = true
                overScrollMode = android.view.View.OVER_SCROLL_NEVER
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                settings.builtInZoomControls = !inline
                settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                settings.loadsImagesAutomatically = true
                if (inline) { isVerticalScrollBarEnabled = false; isHorizontalScrollBarEnabled = false; overScrollMode = android.view.View.OVER_SCROLL_NEVER }
                settings.displayZoomControls = false
                settings.allowFileAccess = false
                setBackgroundColor(android.graphics.Color.WHITE)
                if (!inline) alpha = 0f // hidden until the page is rendered, so the white WebView never flashes
                if (onBottom != null) {
                    fun check(v: WebView) { onBottom(v.contentHeight * v.scale <= v.height + v.scrollY + 24f) }
                    setOnScrollChangeListener { v, _, _, _, _ -> check(v as WebView) }
                    setOnTouchListener { v, _ -> v.post { check(v as WebView) }; false }
                }
                webViewClient = object : WebViewClient() {
                    // Show the page as soon as its first content is painted: slow remote images must not keep it blank.
                    override fun onPageCommitVisible(view: WebView, url: String?) {
                        if (!inline && view.alpha < 1f) view.postDelayed({ view.animate().alpha(1f).setDuration(140).start() }, 60)
                    }
                    override fun onPageFinished(view: WebView, url: String?) {
                        if (!inline && view.alpha < 1f) view.postDelayed({ view.animate().alpha(1f).setDuration(140).start() }, 60)
                        onBottom?.invoke(view.contentHeight * view.scale <= view.height + view.scrollY + 24f)
                    }
                    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): android.webkit.WebResourceResponse? {
                        if (!com.foldmail.app.data.AppSettings.get(ctx).remoteImages.value && request.url.scheme.let { it == "http" || it == "https" }) {
                            return android.webkit.WebResourceResponse("text/plain", "utf-8", java.io.ByteArrayInputStream(ByteArray(0)))
                        }
                        return ImageShrinker.intercept(request)
                    }

                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(request.url.toString())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        return true
                    }
                }
            }
        },
        update = { web ->
            if (web.tag != page) {
                web.tag = page
                web.loadDataWithBaseURL(null, page, "text/html", "utf-8", null)
                // Safety net: never stay hidden longer than a moment, whatever the page does.
                if (!inline) web.postDelayed({ if (web.alpha < 1f) web.animate().alpha(1f).setDuration(140).start() }, 900)
            }
        },
    )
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
    val context = LocalContext.current
    val plain = ui.bodies[message.localId].orEmpty()
    // Translation to Slovak: wanted = the user switched it on, translated = kept so that switching back and forth is instant.
    var wantTranslation by remember(message.localId) { mutableStateOf(false) }
    var translated by remember(message.localId) { mutableStateOf<com.foldmail.app.data.TranslatedMail?>(null) }
    androidx.compose.runtime.LaunchedEffect(message.localId, wantTranslation, loaded) {
        if (!wantTranslation || !loaded || translated != null) return@LaunchedEffect
        fun toast(text: String) = android.widget.Toast.makeText(context, text, android.widget.Toast.LENGTH_LONG).show()
        try {
            translated = com.foldmail.app.data.MailTranslator.toSlovak(message.subject, html, plain) {
                toast("Sťahujem jazyk na preklad, len prvýkrát…")
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            toast((e as? com.foldmail.app.data.TranslateException)?.message ?: "Preklad sa nepodaril")
            wantTranslation = false
        }
    }
    val shown = translated.takeIf { wantTranslation }
    Column(modifier.background(MaterialTheme.colorScheme.background).safeTop()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Späť") }
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Text(
                    (shown?.subject ?: message.subject).ifBlank { "(bez predmetu)" },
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
            IconButton(onClick = { wantTranslation = !wantTranslation }, modifier = Modifier.align(Alignment.Bottom)) {
                if (wantTranslation && translated == null) {
                    androidx.compose.material3.CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        Icons.Filled.Translate,
                        contentDescription = if (shown != null) "Zobraziť originál" else "Preložiť do slovenčiny",
                        tint = if (shown != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
        val files = ui.attachments[message.localId].orEmpty()
        var atBottom by remember(message.localId) { mutableStateOf(false) }
        val panelDp = if (files.isEmpty()) 0 else minOf(230, 24 + 104 * ((files.size + 2) / 3))
        val soft = com.foldmail.designsystem.LocalSoft.current
        Box(Modifier.weight(1f).fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
            if (loaded) HtmlView(if (shown != null) shown.html else html, shown?.plain ?: plain, Modifier.fillMaxSize(), bottomPadDp = panelDp, onBottom = { atBottom = it })
            if (soft) androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                // Inset ("sunk in") shadow around the body: dark from top-left, light from bottom-right.
                val d = 16.dp.toPx(); val dark = Color(0x40000000); val none = Color.Transparent
                val light = Color(0x33FFFFFF)
                drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(dark, none), 0f, d), size = androidx.compose.ui.geometry.Size(size.width, d))
                drawRect(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(dark, none), 0f, d), size = androidx.compose.ui.geometry.Size(d, size.height))
                drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(none, light), size.height - d, size.height), topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - d), size = androidx.compose.ui.geometry.Size(size.width, d))
                drawRect(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(none, light), size.width - d, size.width), topLeft = androidx.compose.ui.geometry.Offset(size.width - d, 0f), size = androidx.compose.ui.geometry.Size(d, size.height))
            }
            if (files.isNotEmpty() && atBottom) {
                @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                androidx.compose.foundation.layout.FlowRow(
                    Modifier.align(Alignment.BottomStart).fillMaxWidth().heightIn(max = panelDp.dp)
                        .background(MaterialTheme.colorScheme.background)
                        .verticalScroll(androidx.compose.foundation.rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) { files.forEach { AttachmentTile(it, message.localId, siblings = files) } }
            }
        }
        MessageActionBar(onAction, Modifier.navigationBarsPadding(), showFullEntry = false)
    }
}
