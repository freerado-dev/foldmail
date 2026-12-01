package com.foldmail.app

/** Requests from outside the UI (notification click, menu-bar icon): show the list of all mails. */
object NavSignal {
    val goHome = kotlinx.coroutines.flow.MutableStateFlow(0)
    @Volatile var handled = 0
    /** "compose" or "chat:<key>". */
    val pending = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
}
