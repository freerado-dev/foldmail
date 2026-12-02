package com.foldmail.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Pixels moved per unit of scroll delta; matches how Compose scrolls lists on macOS (10dp per unit). */
private const val DP_PER_SCROLL_UNIT = 10f

/** No scroll events for this long means the fingers left the trackpad. */
private const val GESTURE_END_MS = 120L

/** After a gesture ends, horizontal momentum events are swallowed for this long so they don't start a new one. */
private const val MOMENTUM_COOLDOWN_MS = 300L

/**
 * Two-finger horizontal swipe on a Mac trackpad (or Shift + mouse wheel).
 *
 * Trackpads send scroll events, not drags, and there is no "fingers lifted" event, so the gesture
 * ends after a short pause. [onDelta] gets the movement in pixels in the same direction as the
 * system scrolling setting (natural scrolling: content follows the fingers). Mostly vertical
 * scrolling is left alone so lists still scroll.
 */
@OptIn(ExperimentalComposeUiApi::class)
fun Modifier.trackpadSwipe(
    onDelta: (dxPx: Float) -> Unit,
    onEnd: () -> Unit,
): Modifier = composed {
    val scope = rememberCoroutineScope()
    val pxPerUnit = DP_PER_SCROLL_UNIT * LocalDensity.current.density
    var active by remember { mutableStateOf(false) }
    var cooldownUntil by remember { mutableLongStateOf(0L) }
    var endJob by remember { mutableStateOf<Job?>(null) }

    onPointerEvent(PointerEventType.Scroll) { event ->
        val change = event.changes.firstOrNull() ?: return@onPointerEvent
        if (change.isConsumed) return@onPointerEvent
        val d = change.scrollDelta
        val horizontal = abs(d.x) > abs(d.y)
        val now = System.currentTimeMillis()

        if (!active && now < cooldownUntil) {
            if (horizontal) {
                change.consume()
                cooldownUntil = now + MOMENTUM_COOLDOWN_MS
            }
            return@onPointerEvent
        }
        if (!active && !horizontal) return@onPointerEvent

        active = true
        change.consume()
        onDelta(-d.x * pxPerUnit)
        endJob?.cancel()
        endJob = scope.launch {
            delay(GESTURE_END_MS)
            active = false
            cooldownUntil = System.currentTimeMillis() + MOMENTUM_COOLDOWN_MS
            onEnd()
        }
    }
}
