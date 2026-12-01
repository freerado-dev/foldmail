package com.foldmail.app.ui

import com.foldmail.app.platform.Img

/** Big embedded pictures are scaled to screen size before they go into the HTML view. */
object ImageShrinker {
    private const val MAX_WIDTH = 1000

    /** Scaling for images embedded in the mail itself (base64 data); returns (mime, base64). */
    fun shrinkBase64(mime: String, base64: String): Pair<String, String> {
        if (mime.contains("gif", true) || mime.contains("svg", true) || !mime.startsWith("image/", true)) return mime to base64
        return try {
            val (bytes, m) = Img.shrink(java.util.Base64.getMimeDecoder().decode(base64), mime, MAX_WIDTH)
            m to java.util.Base64.getEncoder().encodeToString(bytes)
        } catch (_: Throwable) {
            mime to base64
        }
    }
}
