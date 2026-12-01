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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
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

fun main() {
    System.setProperty("apple.awt.application.name", "FoldMail")
    application {
        val ctx = remember { Context() }
        val vm = remember { MailViewModel(ctx) }
        val settings = remember { AppSettings.get(ctx) }
        val windowState = rememberWindowState(width = 1280.dp, height = 820.dp)

        Window(
            onCloseRequest = ::exitApplication,
            state = windowState,
            title = "FoldMail",
            onPreviewKeyEvent = { e ->
                when {
                    e.type == KeyEventType.KeyDown && e.key == Key.Escape -> BackStack.back()
                    e.type == KeyEventType.KeyDown && e.isMetaPressed && e.key == Key.N -> { NavSignal.pending.value = "compose"; true }
                    else -> false
                }
            },
        ) {
            LaunchedEffect(Unit) {
                Notifier.onOpen = { window.isMinimized = false; window.toFront(); window.requestFocus(); NavSignal.goHome.value++ }
                Notifier.onQuit = ::exitApplication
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
