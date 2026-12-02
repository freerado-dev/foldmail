package com.foldmail.app

/** Requests from outside the UI (notification click, menu-bar icon): show the list of all mails. */
object NavSignal {
    val goHome = kotlinx.coroutines.flow.MutableStateFlow(0)
    @Volatile var handled = 0
    /** "compose" or "chat:<key>". */
    val pending = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
}

/** Whether the main window is shown (closing it only hides it; the app keeps running in the menu bar). */
object AppWindow { @Volatile var visible = true }
