package com.foldmail.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import android.graphics.Color
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.foldmail.app.data.AppSettings
import com.foldmail.app.data.MailSyncWorker
import com.foldmail.app.ui.FoldMailApp
import com.foldmail.designsystem.FoldMailTheme

/** Tapping a new-mail notification asks the app to show the list of all mails, wherever the user left off. */
object NavSignal {
    val goHome = kotlinx.coroutines.flow.MutableStateFlow(0)
    @Volatile var handled = 0
    /** "compose" or "chat:<key>" requested by a widget. */
    val pending = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    fun route(intent: android.content.Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra("fm_compose", false)) pending.value = "compose"
        else intent.getStringExtra("fm_open")?.let { pending.value = "chat:$it" }
    }
}

class MainActivity : ComponentActivity() {
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        NavSignal.route(intent)
        if (intent.getBooleanExtra(com.foldmail.app.data.Notifier.EXTRA_FROM_NOTIFICATION, false)) NavSignal.goHome.value++
    }

    override fun onResume() {
        super.onResume()
        // Coming back to the app: pick up what changed on other devices (read, deleted) right away.
        com.foldmail.app.data.GmailRepository.get(this).refresh()
        com.foldmail.app.data.ImapRepository.get(this).refresh()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) NavSignal.route(intent)
        val settings = AppSettings.get(this)
        MailSyncWorker.schedule(this, settings.notifications.value)
        com.foldmail.app.data.MorningDigest.schedule(this)
        // Android 13+ shows no notifications until the user allows them; ask once at start.
        if (settings.notifications.value && android.os.Build.VERSION.SDK_INT >= 33 && !com.foldmail.app.data.Notifier.hasPermission(this)) {
            registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { }
                .launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            val dark by settings.dark.collectAsState()
            val soft by settings.soft.collectAsState()
            DisposableEffect(dark) {
                val bar = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = bar, navigationBarStyle = bar)
                onDispose { }
            }
            FoldMailTheme(darkTheme = dark, soft = soft) {
                FoldMailApp()
            }
        }
    }
}
