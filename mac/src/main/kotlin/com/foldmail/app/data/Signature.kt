package com.foldmail.app.data

import com.foldmail.app.platform.Context
import com.foldmail.app.platform.Img
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/** The user's signature: text plus an optional small photo that goes out as an inline image in an HTML alternative. */
object Signature {
    class Html(val html: String, val photo: ByteArray)

    private val pending = ConcurrentHashMap<String, Html>()

    private fun prefs(context: Context) = context.getSharedPreferences("signatures", Context.MODE_PRIVATE)

    fun enabled(context: Context, accountId: Long) = prefs(context).getBoolean("on_$accountId", false)
    fun text(context: Context, accountId: Long) = prefs(context).getString("text_$accountId", "") ?: ""
    fun onReplies(context: Context, accountId: Long) = prefs(context).getBoolean("replies_$accountId", true)
    fun setEnabled(context: Context, accountId: Long, v: Boolean) = prefs(context).edit().putBoolean("on_$accountId", v).apply()
    fun setText(context: Context, accountId: Long, v: String) = prefs(context).edit().putString("text_$accountId", v).apply()
    fun setOnReplies(context: Context, accountId: Long, v: Boolean) = prefs(context).edit().putBoolean("replies_$accountId", v).apply()

    fun photoFile(context: Context, accountId: Long) = File(context.filesDir, "signature_$accountId.jpg")

    fun hasPhoto(context: Context, accountId: Long) = photoFile(context, accountId).exists()

    /** Saves the picked picture scaled down to at most 240 px (keeps the aspect ratio). */
    fun savePhoto(context: Context, accountId: Long, source: File): Boolean = try {
        val jpg = Img.jpegScaled(source.readBytes(), 240, false, 88)
        if (jpg == null) false else { photoFile(context, accountId).writeBytes(jpg); true }
    } catch (_: Exception) { false }

    fun removePhoto(context: Context, accountId: Long) { photoFile(context, accountId).delete() }

    /** Body with the plain-text signature added; remembers the HTML variant (with the photo) for the sender. */
    fun apply(context: Context, accountId: Long, body: String, isReply: Boolean): String {
        if (!enabled(context, accountId) || (isReply && !onReplies(context, accountId))) return body
        val text = text(context, accountId).trim()
        val photo = if (hasPhoto(context, accountId)) photoFile(context, accountId).readBytes() else null
        if (text.isEmpty() && photo == null) return body
        val full = if (text.isEmpty()) body else body.trimEnd() + "\n\n-- \n" + text
        if (photo != null) {
            fun esc(t: String) = t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            val html = "<div style=\"white-space:pre-wrap\">" + esc(body.trimEnd()) + "</div><br>-- <br>" +
                "<img src=\"cid:sigphoto\" style=\"max-width:120px;height:auto\" alt=\"\"><br>" +
                "<div style=\"white-space:pre-wrap\">" + esc(text) + "</div>"
            pending[full] = Html(html, photo)
        }
        return full
    }

    /** HTML variant prepared by [apply] for exactly this body, if any. */
    fun htmlFor(body: String): Html? = pending.remove(body)
}
