package com.foldmail.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.KeyShortcut
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.MenuBar
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.foldmail.app.data.AppSettings
import com.foldmail.app.data.Notifier
import com.foldmail.app.platform.BackStack
import com.foldmail.app.platform.Context
import com.foldmail.app.platform.LocalContext
import com.foldmail.app.platform.Toasts
import com.foldmail.app.ui.FoldMailApp
import com.foldmail.designsystem.FoldMailTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged

@OptIn(kotlinx.coroutines.FlowPreview::class)
fun main() {
    System.setProperty("apple.awt.application.name", "FoldMail")
    // Menus go to the Mac menu bar at the top of the screen, not into the window.
    System.setProperty("apple.laf.useScreenMenuBar", "true")
    application {
        val ctx = remember { Context() }
        val appScope = androidx.compose.runtime.rememberCoroutineScope()
        val vm = remember { MailViewModel(ctx) }
        val settings = remember { AppSettings.get(ctx) }
        val winPrefs = remember { ctx.getSharedPreferences("window") }
        val windowState = rememberWindowState(
            width = winPrefs.getInt("w", 1280).dp,
            height = winPrefs.getInt("h", 820).dp,
            position = if (winPrefs.contains("x")) WindowPosition(winPrefs.getInt("x", 0).dp, winPrefs.getInt("y", 0).dp) else WindowPosition.PlatformDefault,
        )
        var visible by remember { mutableStateOf(true) }
        var raise by remember { mutableStateOf(0) }

        fun show() {
            visible = true
            AppWindow.visible = true
            raise++
        }
        fun quit() {
            AppWindow.visible = false
            exitApplication()
        }

        LaunchedEffect(Unit) {
            Notifier.onOpen = { show(); NavSignal.goHome.value++ }
            Notifier.onQuit = ::quit
            Notifier.onRefresh = {
                vm.refresh()
                // Feedback for the menu-bar item: new mail arrives as its own notifications.
                appScope.launch {
                    delay(8000)
                    val n = vm.state.value.totalUnread
                    Notifier.info("FoldMail", if (n > 0) "Pošta skontrolovaná · neprečítané: $n" else "Pošta skontrolovaná · nič nové")
                }
            }
            Notifier.onCompose = { show(); NavSignal.pending.value = "compose" }
            Notifier.install()
            try {
                val desktop = java.awt.Desktop.getDesktop()
                // Clicking the Dock icon brings a closed window back.
                desktop.addAppEventListener(java.awt.desktop.AppReopenedListener { show() })
                // FoldMail → Settings… (⌘,) in the app menu.
                if (desktop.isSupported(java.awt.Desktop.Action.APP_PREFERENCES)) {
                    desktop.setPreferencesHandler { show(); NavSignal.pending.value = "settings" }
                }
            } catch (_: Throwable) {}
        }
        // Unread count on the Dock icon.
        LaunchedEffect(Unit) {
            vm.state.map { it.totalUnread }.distinctUntilChanged().collect { Notifier.setBadge(it) }
        }
        // Remember the window size and position for the next start.
        LaunchedEffect(Unit) {
            snapshotFlow { Triple(windowState.size, windowState.position, windowState.placement) }
                .debounce(800)
                .collect { (size, pos, placement) ->
                    if (placement != WindowPlacement.Floating || size.width.value.isNaN() || size.height.value.isNaN()) return@collect
                    val e = winPrefs.edit().putInt("w", size.width.value.toInt()).putInt("h", size.height.value.toInt())
                    if (pos is WindowPosition.Absolute) e.putInt("x", pos.x.value.toInt()).putInt("y", pos.y.value.toInt())
                    e.apply()
                }
        }

        Window(
            // The red button only hides the window: mail keeps being checked and notifications still come.
            // Quit with ⌘Q or from the menu-bar icon.
            onCloseRequest = { visible = false; AppWindow.visible = false },
            visible = visible,
            state = windowState,
            title = "FoldMail",
            onPreviewKeyEvent = { e ->
                e.type == KeyEventType.KeyDown && e.key == Key.Escape && BackStack.back()
            },
        ) {
            LaunchedEffect(raise) {
                if (raise > 0) {
                    // Clicking the menu-bar icon doesn't activate the app, so the window would stay behind others.
                    try { java.awt.Desktop.getDesktop().requestForeground(true) } catch (_: Throwable) {}
                    window.isMinimized = false
                    window.toFront()
                    window.requestFocus()
                    vm.refresh()
                }
            }
            MenuBar {
                Menu("Súbor") {
                    Item("Nový email", shortcut = KeyShortcut(Key.N, meta = true)) { NavSignal.pending.value = "compose" }
                    Item("Skontrolovať poštu", shortcut = KeyShortcut(Key.R, meta = true)) { vm.refresh() }
                    Separator()
                    Item("Zavrieť okno", shortcut = KeyShortcut(Key.W, meta = true)) { visible = false; AppWindow.visible = false }
                }
                Menu("Zobraziť") {
                    Item("Všetky emaily", shortcut = KeyShortcut(Key.One, meta = true)) { NavSignal.goHome.value++ }
                    Item("Hľadať", shortcut = KeyShortcut(Key.F, meta = true)) { NavSignal.pending.value = "search" }
                    Item("Koncepty", shortcut = KeyShortcut(Key.D, meta = true, shift = true)) { NavSignal.pending.value = "drafts" }
                    // ⌘, is the native FoldMail → Settings… item (set up above).
                    Item("Nastavenia") { NavSignal.pending.value = "settings" }
                }
            }
            val dark by settings.dark.collectAsState()
            val soft by settings.soft.collectAsState()
            CompositionLocalProvider(LocalContext provides ctx) {
                FoldMailTheme(darkTheme = dark, soft = soft) {
                    Box(Modifier.fillMaxSize()) {
                        FoldMailApp(vm)
                        ToastHost(Modifier.align(Alignment.BottomCenter))
                    }
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun ToastHost(modifier: Modifier) {
    val t by Toasts.current.collectAsState()
    var shown by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    LaunchedEffect(t) {
        val cur = t ?: return@LaunchedEffect
        shown = cur.second
        delay(3200)
        if (Toasts.current.value == cur) shown = null
    }
    shown?.let {
        Surface(color = Color(0xFF323232), shape = RoundedCornerShape(10.dp), modifier = modifier.padding(bottom = 90.dp, start = 16.dp, end = 16.dp)) {
            Text(it, color = Color.White, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), style = MaterialTheme.typography.bodyMedium)
        }
    }
}
