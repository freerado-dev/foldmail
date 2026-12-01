package com.foldmail.app.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

/** Stand-ins for Android UI helpers so the screens can stay close to the Android version. */
val LocalContext = staticCompositionLocalOf { Context() }

@Composable
fun <T> StateFlow<T>.collectAsStateWithLifecycle(): State<T> = collectAsState()

fun Modifier.navigationBarsPadding(): Modifier = this
fun Modifier.imePadding(): Modifier = this

// ---------------------------------------------------------------------------------------------
// Back navigation: Esc (or Cmd+[) calls the most recently registered enabled handler.
// ---------------------------------------------------------------------------------------------
object BackStack {
    private val handlers = ArrayList<() -> Unit>()
    fun push(h: () -> Unit) { synchronized(handlers) { handlers.add(h) } }
    fun remove(h: () -> Unit) { synchronized(handlers) { handlers.remove(h) } }
    /** True when a handler consumed the key. */
    fun back(): Boolean {
        val h = synchronized(handlers) { handlers.lastOrNull() } ?: return false
        h(); return true
    }
}

@Composable
fun BackHandler(enabled: Boolean = true, onBack: () -> Unit) {
    val current by rememberUpdatedState(onBack)
    DisposableEffect(enabled) {
        val h: () -> Unit = { current() }
        if (enabled) BackStack.push(h)
        onDispose { BackStack.remove(h) }
    }
}

// ---------------------------------------------------------------------------------------------
// Toast: short messages shown by the main window.
// ---------------------------------------------------------------------------------------------
class Toast private constructor(private val text: String) {
    fun show() { Toasts.current.value = System.nanoTime() to text }

    companion object {
        const val LENGTH_SHORT = 0
        const val LENGTH_LONG = 1
        @Suppress("UNUSED_PARAMETER")
        fun makeText(context: Any?, text: CharSequence, duration: Int): Toast = Toast(text.toString())
    }
}

object Toasts { val current = MutableStateFlow<Pair<Long, String>?>(null) }

// ---------------------------------------------------------------------------------------------
// Files and links
// ---------------------------------------------------------------------------------------------
object Files {
    /** Native macOS open dialog. */
    fun pick(multiple: Boolean = true, title: String = "Vyberte súbory"): List<File> {
        val d = FileDialog(null as Frame?, title, FileDialog.LOAD)
        d.isMultipleMode = multiple
        d.isVisible = true
        return d.files?.toList().orEmpty()
    }

    fun pickImage(title: String = "Vyberte obrázok"): File? {
        val d = FileDialog(null as Frame?, title, FileDialog.LOAD)
        d.setFilenameFilter { _, name -> name.lowercase().let { it.endsWith(".jpg") || it.endsWith(".jpeg") || it.endsWith(".png") || it.endsWith(".gif") || it.endsWith(".webp") || it.endsWith(".heic") || it.endsWith(".bmp") } }
        d.isVisible = true
        return d.files?.firstOrNull()
    }

    fun open(f: File) {
        try { java.awt.Desktop.getDesktop().open(f) } catch (_: Throwable) { try { ProcessBuilder("open", f.path).start() } catch (_: Exception) {} }
    }

    fun openUrl(url: String) {
        try { java.awt.Desktop.getDesktop().browse(java.net.URI(url)) } catch (_: Throwable) { try { ProcessBuilder("open", url).start() } catch (_: Exception) {} }
    }

    fun reveal(f: File) {
        try { ProcessBuilder("open", "-R", f.path).start() } catch (_: Exception) {}
    }

    /** Copies a file into ~/Downloads (adds a number when the name is taken); returns the copy. */
    fun saveToDownloads(src: File, name: String = src.name): File {
        val dir = File(System.getProperty("user.home"), "Downloads").apply { mkdirs() }
        var target = File(dir, name)
        var n = 1
        while (target.exists()) { target = File(dir, name.substringBeforeLast('.', name) + " ($n)" + (name.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" })); n++ }
        src.copyTo(target)
        return target
    }

    fun fromUri(uri: String?): File? = try { uri?.let { File(java.net.URI(it)) } } catch (_: Exception) { null }
}

/** Secondary (right) mouse click. */
fun Modifier.onRightClick(action: () -> Unit): Modifier = this.pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val e = awaitPointerEvent()
            if (e.type == PointerEventType.Press && e.buttons.isSecondaryPressed) action()
        }
    }
}
