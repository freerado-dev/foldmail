package com.foldmail.app.data

import com.foldmail.app.platform.Context
import com.foldmail.app.platform.Img
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/** An image inside the HTML body, referenced as `cid:<cid>`. */
class InlineImage(val cid: String, val mimeType: String, val bytes: ByteArray, val name: String)

/**
 * Formatted body from the editor, registered under its plain-text version just before sending,
 * so the senders can add an HTML alternative without changing the send API.
 */
object RichBody {
    class Rich(val html: String, val images: List<InlineImage>)
    private val pending = ConcurrentHashMap<String, Rich>()
    fun put(plain: String, rich: Rich) { pending[plain] = rich }
    fun take(plain: String): Rich? = pending.remove(plain)
}

/** The user's signature: text plus an optional small photo that goes out as an inline image in an HTML alternative. */
object Signature {
    /** HTML alternative of a message (formatted body and/or signature with photo) and its inline images. */
    class Html(val html: String, val images: List<InlineImage>)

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

    /** Body with the plain-text signature added; remembers the HTML variant (formatting, photo) for the sender. */
    fun apply(context: Context, accountId: Long, body: String, isReply: Boolean): String {
        val rich = RichBody.take(body)
        fun esc(t: String) = t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        fun page(inner: String) = "<html><head><meta charset=\"utf-8\"><style>p{margin:0}</style></head>" +
            "<body style=\"font-family:-apple-system,Helvetica,Arial,sans-serif;font-size:14px\">" + inner + "</body></html>"
        val signOn = enabled(context, accountId) && !(isReply && !onReplies(context, accountId))
        val text = if (signOn) text(context, accountId).trim() else ""
        val photo = if (signOn && hasPhoto(context, accountId)) photoFile(context, accountId).readBytes() else null
        if (text.isEmpty() && photo == null) {
            if (rich != null) pending[body] = Html(page(rich.html), rich.images)
            return body
        }
        val full = if (text.isEmpty()) body else body.trimEnd() + "\n\n-- \n" + text
        if (photo != null || rich != null) {
            val bodyHtml = rich?.html ?: ("<div style=\"white-space:pre-wrap\">" + esc(body.trimEnd()) + "</div>")
            val sigHtml = "<br>-- <br>" +
                (if (photo != null) "<img src=\"cid:sigphoto\" style=\"max-width:120px;height:auto\" alt=\"\"><br>" else "") +
                "<div style=\"white-space:pre-wrap\">" + esc(text) + "</div>"
            val images = rich?.images.orEmpty() + listOfNotNull(photo?.let { InlineImage("sigphoto", "image/jpeg", it, "podpis.jpg") })
            pending[full] = Html(if (rich != null) page(bodyHtml + sigHtml) else bodyHtml + sigHtml, images)
        }
        return full
    }

    /** HTML variant prepared by [apply] for exactly this body, if any. */
    fun htmlFor(body: String): Html? = pending.remove(body)
}
