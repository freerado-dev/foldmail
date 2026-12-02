package com.foldmail.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatAlignJustify
import androidx.compose.material.icons.filled.FormatAlignLeft
import androidx.compose.material.icons.filled.FormatAlignRight
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatClear
import androidx.compose.material.icons.filled.FormatIndentDecrease
import androidx.compose.material.icons.filled.FormatIndentIncrease
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.foldmail.app.Attachment
import com.foldmail.app.data.InlineImage
import com.foldmail.app.platform.AppDirs
import com.foldmail.app.platform.Files
import com.foldmail.app.platform.Img
import com.mohamedrejeb.richeditor.model.RichTextState
import com.mohamedrejeb.richeditor.ui.BasicRichTextEditor
import java.io.File

/** Base body text size in the editor and in sent mail. */
private val BASE_SIZE = 14.sp

private val TEXT_COLORS = listOf(
    Color(0xFF000000), Color(0xFF5F6368), Color(0xFFD93025), Color(0xFFE8710A), Color(0xFFF9AB00),
    Color(0xFF188038), Color(0xFF1A73E8), Color(0xFF6A1B9A), Color(0xFFC2185B), Color(0xFF795548),
)

private val EMOJIS = listOf(
    "😀", "😃", "😄", "😁", "😆", "😅", "😂", "🙂", "😉", "😊",
    "😍", "😘", "😎", "🤔", "😐", "😴", "😢", "😭", "😡", "😮",
    "👍", "👎", "👏", "🙏", "💪", "👋", "🤝", "✌️", "👌", "🙌",
    "❤️", "🔥", "⭐", "🎉", "✅", "❌", "⚠️", "📎", "📅", "☕",
)

/** Formatting toolbar for the email body, like the one in Thunderbird. */
@Composable
fun FormatToolbar(
    state: RichTextState,
    editorFocus: FocusRequester,
    onFormatted: () -> Unit,
    onPickImage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val span = state.currentSpanStyle
    fun act(block: () -> Unit) {
        block()
        onFormatted()
        try { editorFocus.requestFocus() } catch (_: Exception) {}
    }
    val currentSize = span.fontSize.takeIf { it != TextUnit.Unspecified } ?: BASE_SIZE

    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        // Paragraph style
        MenuChip(
            label = when {
                currentSize >= 23.sp && span.fontWeight == FontWeight.Bold -> "Nadpis 1"
                currentSize >= 19.sp && span.fontWeight == FontWeight.Bold -> "Nadpis 2"
                currentSize >= 16.sp && span.fontWeight == FontWeight.Bold -> "Nadpis 3"
                else -> "Odsek"
            },
            width = 108,
        ) { close ->
            listOf("Odsek" to (BASE_SIZE to FontWeight.Normal), "Nadpis 1" to (24.sp to FontWeight.Bold),
                "Nadpis 2" to (20.sp to FontWeight.Bold), "Nadpis 3" to (17.sp to FontWeight.Bold)).forEach { (name, style) ->
                DropdownMenuItem(
                    text = { Text(name, fontSize = if (name == "Odsek") 14.sp else style.first, fontWeight = style.second) },
                    onClick = { close(); act { state.addSpanStyle(SpanStyle(fontSize = style.first, fontWeight = style.second)) } },
                )
            }
        }
        // Font
        MenuChip(label = if (span.fontFamily == FontFamily.Monospace) "Pevná šírka" else "Premenlivá šírka", width = 150) { close ->
            DropdownMenuItem(text = { Text("Premenlivá šírka") }, onClick = { close(); act { state.addSpanStyle(SpanStyle(fontFamily = FontFamily.SansSerif)) } })
            DropdownMenuItem(text = { Text("Pevná šírka", fontFamily = FontFamily.Monospace) }, onClick = { close(); act { state.addSpanStyle(SpanStyle(fontFamily = FontFamily.Monospace)) } })
        }
        // Text colour
        var colorOpen by remember { mutableStateOf(false) }
        Box {
            ToolButton(null, "Farba textu", content = {
                Box(
                    Modifier.size(18.dp).clip(RoundedCornerShape(4.dp))
                        .background(span.color.takeIf { it != Color.Unspecified } ?: MaterialTheme.colorScheme.onSurface),
                )
            }, onClick = { colorOpen = true })
            DropdownMenu(expanded = colorOpen, onDismissRequest = { colorOpen = false }) {
                Column(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TEXT_COLORS.chunked(5).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { c ->
                                Box(
                                    Modifier.size(26.dp).clip(CircleShape).background(c)
                                        .pointerHoverIcon(PointerIcon.Hand)
                                        .clickable { colorOpen = false; act { state.addSpanStyle(SpanStyle(color = c)) } },
                                )
                            }
                        }
                    }
                    Text(
                        "Automatická farba",
                        Modifier.clickable {
                            colorOpen = false
                            act { if (span.color != Color.Unspecified) state.removeSpanStyle(SpanStyle(color = span.color)) }
                        }.padding(vertical = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        // Smaller / larger text
        ToolButton(null, "Zmenšiť písmo", content = { Text("A−", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }) {
            act { state.addSpanStyle(SpanStyle(fontSize = (currentSize.value - 2f).coerceAtLeast(9f).sp)) }
        }
        ToolButton(null, "Zväčšiť písmo", content = { Text("A+", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }) {
            act { state.addSpanStyle(SpanStyle(fontSize = (currentSize.value + 2f).coerceAtMost(36f).sp)) }
        }
        Divider()
        ToolButton(Icons.Filled.FormatBold, "Tučné", active = span.fontWeight == FontWeight.Bold) {
            act { state.toggleSpanStyle(SpanStyle(fontWeight = FontWeight.Bold)) }
        }
        ToolButton(Icons.Filled.FormatItalic, "Kurzíva", active = span.fontStyle == FontStyle.Italic) {
            act { state.toggleSpanStyle(SpanStyle(fontStyle = FontStyle.Italic)) }
        }
        ToolButton(Icons.Filled.FormatUnderlined, "Podčiarknuté", active = span.textDecoration?.contains(TextDecoration.Underline) == true) {
            act { state.toggleSpanStyle(SpanStyle(textDecoration = TextDecoration.Underline)) }
        }
        ToolButton(Icons.Filled.FormatClear, "Zrušiť formátovanie") { act { state.clearSpanStyles() } }
        Divider()
        ToolButton(Icons.Filled.FormatListBulleted, "Odrážky", active = state.isUnorderedList) { act { state.toggleUnorderedList() } }
        ToolButton(Icons.Filled.FormatListNumbered, "Číslovaný zoznam", active = state.isOrderedList) { act { state.toggleOrderedList() } }
        ToolButton(Icons.Filled.FormatIndentDecrease, "Zmenšiť odsadenie", enabled = state.canDecreaseListLevel) { act { state.decreaseListLevel() } }
        ToolButton(Icons.Filled.FormatIndentIncrease, "Zväčšiť odsadenie", enabled = state.canIncreaseListLevel) { act { state.increaseListLevel() } }
        // Alignment
        val align = state.currentParagraphStyle.textAlign
        var alignOpen by remember { mutableStateOf(false) }
        Box {
            ToolButton(
                when (align) {
                    TextAlign.Center -> Icons.Filled.FormatAlignCenter
                    TextAlign.Right, TextAlign.End -> Icons.Filled.FormatAlignRight
                    TextAlign.Justify -> Icons.Filled.FormatAlignJustify
                    else -> Icons.Filled.FormatAlignLeft
                },
                "Zarovnanie", onClick = { alignOpen = true },
            )
            DropdownMenu(expanded = alignOpen, onDismissRequest = { alignOpen = false }) {
                listOf(
                    Triple("Vľavo", Icons.Filled.FormatAlignLeft, TextAlign.Left),
                    Triple("Na stred", Icons.Filled.FormatAlignCenter, TextAlign.Center),
                    Triple("Vpravo", Icons.Filled.FormatAlignRight, TextAlign.Right),
                    Triple("Do bloku", Icons.Filled.FormatAlignJustify, TextAlign.Justify),
                ).forEach { (name, icon, a) ->
                    DropdownMenuItem(
                        text = { Text(name) }, leadingIcon = { Icon(icon, null) },
                        onClick = { alignOpen = false; act { state.addParagraphStyle(ParagraphStyle(textAlign = a)) } },
                    )
                }
            }
        }
        Divider()
        ToolButton(Icons.Filled.Image, "Vložiť obrázok do textu") { onPickImage() }
        var emojiOpen by remember { mutableStateOf(false) }
        Box {
            ToolButton(Icons.Filled.EmojiEmotions, "Emoji") { emojiOpen = true }
            DropdownMenu(expanded = emojiOpen, onDismissRequest = { emojiOpen = false }) {
                Column(Modifier.padding(horizontal = 8.dp)) {
                    EMOJIS.chunked(10).forEach { row ->
                        Row {
                            row.forEach { e ->
                                Text(
                                    e,
                                    Modifier.clip(RoundedCornerShape(6.dp)).pointerHoverIcon(PointerIcon.Hand)
                                        .clickable {
                                            emojiOpen = false
                                            state.addTextAfterSelection(e)
                                            try { editorFocus.requestFocus() } catch (_: Exception) {}
                                        }.padding(5.dp),
                                    fontSize = 20.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Divider() {
    VerticalDivider(Modifier.height(22.dp).padding(horizontal = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

/** Small toolbar button that never takes the keyboard focus away from the editor. */
@Composable
private fun ToolButton(
    icon: ImageVector?, description: String, active: Boolean = false, enabled: Boolean = true,
    content: (@Composable () -> Unit)? = null, onClick: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.size(34.dp).clip(RoundedCornerShape(8.dp))
            .background(if (active) c.primary.copy(alpha = 0.16f) else Color.Transparent)
            .focusProperties { canFocus = false }
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        val tint = when {
            !enabled -> c.onSurfaceVariant.copy(alpha = 0.38f)
            active -> c.primary
            else -> c.onSurface
        }
        if (content != null) {
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides tint) { content() }
        } else if (icon != null) {
            Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(20.dp))
        }
    }
}

/** Drop-down button with the current value, e.g. "Odsek" or "Premenlivá šírka". */
@Composable
private fun MenuChip(label: String, width: Int, items: @Composable (close: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    Box {
        Row(
            Modifier.width(width.dp).height(32.dp).clip(RoundedCornerShape(8.dp)).background(c.surfaceVariant)
                .focusProperties { canFocus = false }
                .pointerHoverIcon(PointerIcon.Hand)
                .clickable { open = true }
                .padding(start = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            Icon(Icons.Filled.KeyboardArrowDown, null, Modifier.size(18.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) { items { open = false } }
    }
}

/** The formatted message body in a rounded grey box, like the other fields. */
@Composable
fun RichBodyField(state: RichTextState, focus: FocusRequester, placeholder: String, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Box(modifier.clip(RoundedCornerShape(14.dp)).background(c.surfaceVariant).padding(horizontal = 16.dp, vertical = 14.dp)) {
        if (state.annotatedString.text.isEmpty()) {
            Text(placeholder, color = c.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
        }
        BasicRichTextEditor(
            state = state,
            modifier = Modifier.fillMaxWidth().heightIn(min = 190.dp).focusRequester(focus),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.onSurface),
            cursorBrush = SolidColor(c.primary),
        )
    }
}

/** Pictures placed in the text, shown under the editor; they go out inline at the end of the message. */
@Composable
fun InlineImagesStrip(images: List<Attachment>, onRemove: (Attachment) -> Unit) {
    if (images.isEmpty()) return
    Column {
        Text("Obrázky v texte (na konci správy)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            images.forEach { a ->
                val bmp = remember(a.uri) {
                    try { org.jetbrains.skia.Image.makeFromEncoded(Files.fromUri(a.uri)!!.readBytes()).toComposeImageBitmap() } catch (_: Exception) { null }
                }
                Box(Modifier.size(96.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                    if (bmp != null) Image(bmp, a.name, Modifier.size(96.dp), contentScale = ContentScale.Crop)
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(4.dp).size(22.dp).clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f)).clickable { onRemove(a) },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Filled.Close, "Odstrániť", tint = Color.White, modifier = Modifier.size(14.dp)) }
                }
            }
        }
    }
}

/** Lets the user pick pictures, scales them down to email size and keeps them as JPEG files. */
fun pickInlineImages(): List<Attachment> {
    val picked = Files.pick(multiple = true, title = "Vyberte obrázky do textu")
        .filter { it.extension.lowercase() in setOf("jpg", "jpeg", "png", "gif", "heic", "webp", "bmp", "tif", "tiff") }
    val dir = File(AppDirs.data, "inline").apply { mkdirs() }
    return picked.mapNotNull { f ->
        try {
            val jpg = Img.jpegScaled(f.readBytes(), 1600, false, 85) ?: return@mapNotNull null
            val out = File(dir, java.util.UUID.randomUUID().toString() + ".jpg")
            out.writeBytes(jpg)
            Attachment(f.nameWithoutExtension + ".jpg", out.toURI().toString(), "image/jpeg", out.length())
        } catch (_: Exception) { null }
    }
}

/** HTML for the pictures placed in the text, appended after the formatted body. */
fun inlineImagesHtml(images: List<Attachment>): String =
    images.indices.joinToString("") { i -> "<p><img src=\"cid:inline$i@foldmail\" style=\"max-width:100%;height:auto\" alt=\"\"></p>" }

fun inlineImageParts(images: List<Attachment>): List<InlineImage> = images.mapIndexedNotNull { i, a ->
    val bytes = Files.fromUri(a.uri)?.takeIf { it.isFile }?.readBytes() ?: return@mapIndexedNotNull null
    InlineImage("inline$i@foldmail", a.mimeType, bytes, a.name)
}
