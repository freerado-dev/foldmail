package com.foldmail.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.unit.dp
import com.foldmail.app.data.AppSettings
import com.foldmail.app.platform.Files
import com.foldmail.app.platform.LocalContext
import com.foldmail.app.wrapHtml
import javafx.application.Platform
import javafx.embed.swing.JFXPanel
import javafx.scene.Scene
import javafx.scene.web.WebView

/** Web view of one mail (JavaFX WebView inside a Swing panel). Links open in the default browser. */
class MailWebPanel : JFXPanel() {
    private var web: WebView? = null
    @Volatile private var current: String = ""

    init {
        Platform.runLater {
            try {
                val w = WebView()
                w.isContextMenuEnabled = false
                w.engine.isJavaScriptEnabled = false
                w.engine.locationProperty().addListener { _, _, loc ->
                    if (!loc.isNullOrEmpty() && loc != "about:blank" && (loc.startsWith("http") || loc.startsWith("mailto:"))) {
                        Files.openUrl(loc)
                        Platform.runLater { w.engine.loadContent(current) }
                    }
                }
                web = w
                scene = Scene(w)
                if (current.isNotEmpty()) w.engine.loadContent(current)
            } catch (_: Throwable) {}
        }
    }

    fun show(html: String) {
        if (html == current) return
        current = html
        Platform.runLater { web?.engine?.loadContent(html) }
    }
}

private fun withoutRemoteImages(html: String): String =
    html.replace(Regex("""(src|srcset|background)\s*=\s*(["'])https?://[^"']*\2""", RegexOption.IGNORE_CASE)) { "${it.groupValues[1]}=\"\"" }
        .replace(Regex("""url\(\s*["']?https?://[^)]*\)""", RegexOption.IGNORE_CASE), "none")

private object Fx {
    val ok: Boolean by lazy {
        try { Class.forName("javafx.embed.swing.JFXPanel"); Platform.setImplicitExit(false); true } catch (_: Throwable) { false }
    }
}

/** Renders the email as HTML (like a mail client) – falls back to the plain text. */
@Composable
fun HtmlView(html: String?, plain: String, modifier: Modifier = Modifier, bottomPadDp: Int = 0) {
    val ctx = LocalContext.current
    val remote by remember { AppSettings.get(ctx).remoteImages }.collectAsState()
    val page = remember(html, plain, bottomPadDp, remote) {
        val p = wrapHtml(html, plain, bottomPadDp)
        if (remote) p else withoutRemoteImages(p)
    }
    if (!Fx.ok) {
        Box(modifier) { Text(plain, Modifier.fillMaxSize().padding(12.dp).verticalScroll(rememberScrollState())) }
        return
    }
    SwingPanel(
        modifier = modifier,
        factory = { MailWebPanel() },
        update = { it.show(page) },
    )
}
