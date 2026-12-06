package com.foldmail.app.data

import com.foldmail.app.platform.Context
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.image.BufferedImage

/** A new incoming message to announce. */
class NewMail(val localId: Long, val sender: String, val subject: String, val preview: String)

/** New-mail notifications on the Mac: a menu-bar icon with banners (clicking one raises the window) and a system sound. */
object Notifier {
    /** Set by the window; called when the user clicks a banner. */
    @Volatile var onOpen: (() -> Unit)? = null
    @Volatile var onQuit: (() -> Unit)? = null
    @Volatile var onRefresh: (() -> Unit)? = null
    @Volatile var onCompose: (() -> Unit)? = null
    private var tray: TrayIcon? = null

    private fun trayIcon(): TrayIcon? {
        tray?.let { return it }
        return try {
            if (!SystemTray.isSupported()) return null
            val img = trayImage(lastUnread)
            val menu = java.awt.PopupMenu().apply {
                add(java.awt.MenuItem("Otvoriť FoldMail").apply { addActionListener { onOpen?.invoke() } })
                add(java.awt.MenuItem("Skontrolovať poštu").apply { addActionListener { onRefresh?.invoke() } })
                add(java.awt.MenuItem("Nový email").apply { addActionListener { onCompose?.invoke() } })
                addSeparator()
                add(java.awt.MenuItem("Ukončiť").apply { addActionListener { onQuit?.invoke() } })
            }
            val t = TrayIcon(img, tooltip(lastUnread), menu).apply {
                isImageAutoSize = true
                addActionListener { onOpen?.invoke() }
            }
            SystemTray.getSystemTray().add(t)
            tray = t
            t
        } catch (_: Throwable) { null }
    }

    /** Announces unread incoming mail from the last three days. */
    fun announce(context: Context, fresh: List<com.foldmail.app.MailItem>) {
        val recent = System.currentTimeMillis() - 3L * 24 * 3600 * 1000
        val news = fresh.filter { !it.email.isOutgoing && !it.email.isRead && it.email.sentAtMillis > recent }
            .sortedBy { it.email.sentAtMillis }
            .map {
                val from = it.email.from
                val name = from.substringBefore('<').trim().trim('"').ifEmpty { com.foldmail.domain.model.normalizeAddress(from) }
                NewMail(it.email.localId, name, it.email.subject, com.foldmail.app.previewOf(it.body))
            }
        notifyNew(context, news)
    }

    @Volatile private var lastUnread = 0

    private fun tooltip(unread: Int) = if (unread > 0) "FoldMail – neprečítané: $unread" else "FoldMail"

    /** Menu-bar icon: an envelope, with a red circle and the unread count when there is new mail. */
    private fun trayImage(unread: Int): BufferedImage = BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB).also { b ->
        val g = b.createGraphics()
        g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING, java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        if (unread <= 0) {
            g.color = java.awt.Color(0x0071E3); g.fillRoundRect(0, 4, 32, 24, 8, 8)
            g.color = java.awt.Color.WHITE; g.stroke = java.awt.BasicStroke(2.5f)
            g.drawLine(5, 10, 16, 19); g.drawLine(16, 19, 27, 10)
        } else {
            // Smaller envelope on the left, count badge bottom-right.
            g.color = java.awt.Color(0x0071E3); g.fillRoundRect(0, 2, 24, 18, 6, 6)
            g.color = java.awt.Color.WHITE; g.stroke = java.awt.BasicStroke(2f)
            g.drawLine(4, 7, 12, 13); g.drawLine(12, 13, 20, 7)
            val text = if (unread > 99) "99" else unread.toString()
            val d = if (text.length > 1) 20 else 18
            g.color = java.awt.Color(0xFF3B30); g.fillOval(32 - d, 32 - d, d, d)
            g.color = java.awt.Color.WHITE
            g.font = java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.BOLD, if (text.length > 1) 12 else 14)
            val fm = g.fontMetrics
            g.drawString(text, 32 - d + (d - fm.stringWidth(text)) / 2, 32 - d + (d - fm.height) / 2 + fm.ascent)
        }
        g.dispose()
    }

    /** Shows the menu-bar icon right away, so the app can be reopened or quit while its window is closed. */
    fun install() { trayIcon() }

    /** Unread count on the Dock icon (the Mac counterpart of the Android home-screen widget). */
    fun setBadge(unread: Int) {
        try {
            if (!java.awt.Taskbar.isTaskbarSupported()) return
            val tb = java.awt.Taskbar.getTaskbar()
            if (tb.isSupported(java.awt.Taskbar.Feature.ICON_BADGE_NUMBER)) tb.setIconBadge(if (unread > 0) unread.toString() else null)
        } catch (_: Throwable) {}
        // Same count on the menu-bar icon.
        lastUnread = unread
        try {
            tray?.let { t -> java.awt.EventQueue.invokeLater { t.image = trayImage(unread); t.toolTip = tooltip(unread) } }
        } catch (_: Throwable) {}
    }

    fun hasPermission(@Suppress("UNUSED_PARAMETER") context: Context) = true

    fun notifyNew(context: Context, mails: List<NewMail>) {
        if (mails.isEmpty()) return
        val settings = AppSettings.get(context)
        settingsRef = settings
        if (!settings.notifications.value) return
        val preview = settings.notificationPreview.value
        playSound(soundByKey(settings.sound.value))
        val lines = mails.take(3).map { m -> m.sender to (if (preview) m.subject.ifBlank { "Nový email" } else "Nový email") } +
            (if (mails.size > 3) listOf("FoldMail" to "${mails.size} nových emailov") else emptyList())
        // Default: banners from FoldMail's menu-bar icon, so they carry FoldMail's name and a click opens the app.
        // Backup (Settings): through Script Editor, which always shows but opens Script Editor when clicked.
        val t = if (settings.notifyViaScript.value) null else trayIcon()
        if (t == null) lines.forEach { (title, text) -> fallback(title, text) }
        else lines.forEach { (title, text) -> t.displayMessage(title, text, TrayIcon.MessageType.NONE) }
    }

    /** A plain banner, e.g. the result of "Skontrolovať poštu" from the menu bar. */
    fun info(title: String, text: String) {
        val t = if (settingsRef?.notifyViaScript?.value == true) null else trayIcon()
        if (t == null) fallback(title, text) else t.displayMessage(title, text, TrayIcon.MessageType.NONE)
    }
    @Volatile private var settingsRef: AppSettings? = null

    private fun fallback(title: String, text: String) {
        try {
            ProcessBuilder("osascript", "-e", "on run argv", "-e", "display notification (item 1 of argv) with title (item 2 of argv)", "-e", "end run", "--", text, title).start()
        } catch (_: Exception) {}
    }

    /** Nothing to remove: banners disappear on their own. */
    fun cancel(@Suppress("UNUSED_PARAMETER") context: Context, @Suppress("UNUSED_PARAMETER") localIds: Collection<Long>) {}

    private fun playSound(s: NotificationSound) {
        try { ProcessBuilder("afplay", "/System/Library/Sounds/${s.file}.aiff").start() } catch (_: Exception) {}
    }

    /** Plays a sound once (preview in the settings). */
    fun preview(@Suppress("UNUSED_PARAMETER") context: Context, s: NotificationSound) = playSound(s)
}
