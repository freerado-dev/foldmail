package com.foldmail.app.platform

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.EncodedImageFormat
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO

/** Picture helpers on top of Skia (decoding, incl. webp/ico) and Java2D (scaling, JPEG output). */
object Img {
    fun decode(bytes: ByteArray): ImageBitmap? = try {
        org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap()
    } catch (_: Throwable) { null }

    fun decodeFile(f: File): ImageBitmap? = try { decode(f.readBytes()) } catch (_: Throwable) { null }

    private fun toBuffered(bytes: ByteArray): BufferedImage? = try {
        val img = org.jetbrains.skia.Image.makeFromEncoded(bytes)
        val png = img.encodeToData(EncodedImageFormat.PNG)?.bytes ?: return null
        ImageIO.read(ByteArrayInputStream(png))
    } catch (_: Throwable) { null }

    private fun scale(src: BufferedImage, w: Int, h: Int, alpha: Boolean): BufferedImage {
        val out = BufferedImage(w, h, if (alpha) BufferedImage.TYPE_INT_ARGB else BufferedImage.TYPE_INT_RGB)
        val g = out.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
        if (!alpha) { g.color = java.awt.Color.WHITE; g.fillRect(0, 0, w, h) }
        g.drawImage(src, 0, 0, w, h, null)
        g.dispose()
        return out
    }

    private fun jpeg(img: BufferedImage, quality: Int): ByteArray {
        val writer = ImageIO.getImageWritersByFormatName("jpeg").next()
        val param = writer.defaultWriteParam.apply { compressionMode = javax.imageio.ImageWriteParam.MODE_EXPLICIT; compressionQuality = quality / 100f }
        val out = ByteArrayOutputStream()
        ImageIO.createImageOutputStream(out).use { ios -> writer.output = ios; writer.write(null, javax.imageio.IIOImage(img, null, null), param) }
        writer.dispose()
        return out.toByteArray()
    }

    /** JPEG of at most [maxSide] px (optionally a centred square crop); null when the input cannot be decoded. */
    fun jpegScaled(bytes: ByteArray, maxSide: Int, square: Boolean, quality: Int): ByteArray? {
        var img = toBuffered(bytes) ?: return null
        if (square) {
            val side = minOf(img.width, img.height)
            img = img.getSubimage((img.width - side) / 2, (img.height - side) / 2, side, side)
        }
        val k = maxSide.toFloat() / maxOf(img.width, img.height)
        val out = if (k < 1f) scale(img, (img.width * k).toInt().coerceAtLeast(1), (img.height * k).toInt().coerceAtLeast(1), false) else scale(img, img.width, img.height, false)
        return jpeg(out, quality)
    }

    /** Scales a big picture down to [maxWidth]; returns (bytes, mime). Small pictures are returned unchanged. */
    fun shrink(bytes: ByteArray, mime: String, maxWidth: Int): Pair<ByteArray, String> {
        val img = toBuffered(bytes) ?: return bytes to mime
        if (img.width <= maxWidth + 100 && bytes.size < 400_000) return bytes to mime
        val h = if (img.width > maxWidth + 100) (img.height.toLong() * maxWidth / img.width).toInt().coerceAtLeast(1) else img.height
        val w = if (img.width > maxWidth + 100) maxWidth else img.width
        val alpha = img.colorModel.hasAlpha()
        val s = scale(img, w, h, alpha)
        return if (alpha) {
            val out = ByteArrayOutputStream(); ImageIO.write(s, "png", out); out.toByteArray() to "image/png"
        } else jpeg(s, 82) to "image/jpeg"
    }
}
