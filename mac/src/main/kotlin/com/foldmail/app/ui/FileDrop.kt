package com.foldmail.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.DragData
import androidx.compose.ui.draganddrop.dragData
import androidx.compose.ui.draw.alpha
import com.foldmail.app.Attachment
import com.foldmail.app.platform.Files

/**
 * Accepts files dragged in from Finder and hands them over as attachments.
 * The area is slightly dimmed while files hover over it.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
fun Modifier.dropFiles(onFiles: (List<Attachment>) -> Unit): Modifier = composed {
    var hovering by remember { mutableStateOf(false) }
    val target = remember(onFiles) {
        object : DragAndDropTarget {
            override fun onEntered(event: DragAndDropEvent) { hovering = true }
            override fun onExited(event: DragAndDropEvent) { hovering = false }
            override fun onEnded(event: DragAndDropEvent) { hovering = false }
            override fun onDrop(event: DragAndDropEvent): Boolean {
                hovering = false
                val data = event.dragData() as? DragData.FilesList ?: return false
                val files = data.readFiles().mapNotNull { Files.fromUri(it) }.filter { it.isFile }
                if (files.isEmpty()) return false
                onFiles(files.map { describeFile(it) })
                return true
            }
        }
    }
    this
        .dragAndDropTarget(shouldStartDragAndDrop = { it.dragData() is DragData.FilesList }, target = target)
        .alpha(if (hovering) 0.6f else 1f)
}
