package com.foldmail.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.foldmail.app.Attachment
import com.foldmail.app.platform.Files
import java.io.File

/** Entry point for adding an attachment (the macOS file dialog). */
class AttachmentActions(
    val pickFile: () -> Unit,
)

@Composable
fun rememberAttachmentActions(onPicked: (List<Attachment>) -> Unit): AttachmentActions {
    val callback by rememberUpdatedState(onPicked)
    return remember {
        AttachmentActions(
            pickFile = {
                val files = Files.pick(multiple = true, title = "Vyberte prílohy")
                if (files.isNotEmpty()) callback(files.map { describeFile(it) })
            },
        )
    }
}

/** Display name, size and MIME type of a picked file. */
internal fun describeFile(f: File): Attachment {
    val mime = try { java.nio.file.Files.probeContentType(f.toPath()) } catch (_: Exception) { null }
        ?: when (f.extension.lowercase()) {
            "jpg", "jpeg" -> "image/jpeg"; "png" -> "image/png"; "gif" -> "image/gif"; "webp" -> "image/webp"; "heic" -> "image/heic"
            "pdf" -> "application/pdf"; "mp4" -> "video/mp4"; "mov" -> "video/quicktime"
            else -> "application/octet-stream"
        }
    return Attachment(f.name, f.toURI().toString(), mime, f.length())
}
