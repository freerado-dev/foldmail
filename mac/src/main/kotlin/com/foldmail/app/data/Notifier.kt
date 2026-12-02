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
            val img = BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB).also { b ->
                val g = b.createGraphics()
                g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON)
                g.color = java.awt.Color(0x0071E3); g.fillRoundRect(0, 4, 32, 24, 8, 8)
                g.color = java.awt.Color.WHITE; g.stroke = java.awt.BasicStroke(2.5f)
                g.drawLine(5, 10, 16, 19); g.drawLine(16, 19, 27, 10)
                g.dispose()
            }
            val menu = java.awt.PopupMenu().apply {
                add(java.awt.MenuItem("Otvoriť FoldMail").apply { addActionListener { onOpen?.invoke() } })
                add(java.awt.MenuItem("Skontrolovať poštu").apply { addActionListener { onRefresh?.invoke() } })
                add(java.awt.MenuItem("Nový email").apply { addActionListener { onCompose?.invoke() } })
                addSeparator()
                add(java.awt.MenuItem("Ukončiť").apply { addActionListener { onQuit?.invoke() } })
            }
            val t = TrayIcon(img, "FoldMail", menu).apply {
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

    /** Shows the menu-bar icon right away, so the app can be reopened or quit while its window is closed. */
    fun install() { trayIcon() }

    /** Unread count on the Dock icon (the Mac counterpart of the Android home-screen widget). */
    fun setBadge(unread: Int) {
        try {
            if (!java.awt.Taskbar.isTaskbarSupported()) return
            val tb = java.awt.Taskbar.getTaskbar()
            if (tb.isSupported(java.awt.Taskbar.Feature.ICON_BADGE_NUMBER)) tb.setIconBadge(if (unread > 0) unread.toString() else null)
        } catch (_: Throwable) {}
    }

    fun hasPermission(@Suppress("UNUSED_PARAMETER") context: Context) = true

    fun notifyNew(context: Context, mails: List<NewMail>) {
        if (mails.isEmpty()) return
        val settings = AppSettings.get(context)
        if (!settings.notifications.value) return
        val preview = settings.notificationPreview.value
        playSound(soundByKey(settings.sound.value))
        val t = trayIcon()
        if (t == null) { fallback(mails.first().sender, if (mails.size > 1) "${mails.size} nových emailov" else mails.first().subject); return }
        mails.take(3).forEach { m ->
            t.displayMessage(m.sender, if (preview) m.subject else "Nový email", TrayIcon.MessageType.NONE)
        }
        if (mails.size > 3) t.displayMessage("FoldMail", "${mails.size} nových emailov", TrayIcon.MessageType.NONE)
    }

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
