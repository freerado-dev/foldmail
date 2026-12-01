package com.foldmail.app.data

import com.foldmail.app.platform.AppDirs
import com.foldmail.app.platform.Base64
import java.io.File
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Encrypts small secrets (mail passwords, refresh tokens) with a random key kept in the app's private folder. */
object SecretBox {
    private val keyFile = File(AppDirs.data, ".secret")

    private fun key(): SecretKeySpec {
        val bytes = if (keyFile.exists()) keyFile.readBytes() else ByteArray(32).also {
            SecureRandom().nextBytes(it)
            keyFile.writeBytes(it)
            try {
                keyFile.setReadable(false, false); keyFile.setReadable(true, true)
                keyFile.setWritable(false, false); keyFile.setWritable(true, true)
            } catch (_: Exception) {}
        }
        return SecretKeySpec(bytes, "AES")
    }

    fun encrypt(plain: String): String {
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key(), GCMParameterSpec(128, iv))
        return Base64.encodeToString(iv + c.doFinal(plain.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    }

    fun decrypt(stored: String): String {
        val raw = Base64.decode(stored, Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, raw, 0, 12))
        return String(c.doFinal(raw, 12, raw.size - 12), Charsets.UTF_8)
    }
}
