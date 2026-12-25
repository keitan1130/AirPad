package com.keitan1130.airpad.feature.trackpad

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import com.keitan1130.airpad.core.input.GestureRecognizer
import com.keitan1130.airpad.core.input.PadAction

fun Modifier.trackpad(
    session: Any,
    sensitivity: Float,
    zoom: Boolean,
    send: (PadAction) -> Unit
) = pointerInput(session, sensitivity, zoom) {
    val gestures = GestureRecognizer(
        (viewConfiguration.touchSlop / density * .55f).coerceIn(2f, 6f),
        viewConfiguration.doubleTapTimeoutMillis,
        viewConfiguration.longPressTimeoutMillis,
        sensitivity, zoom, send
    )
    try {
        awaitEachGesture {
            val down = awaitFirstDown()
            gestures.frame(down.uptimeMillis, 1, down.position.x / density, down.position.y / density)
            down.consume()
            do {
                val event = awaitPointerEvent()
                if (event.changes.any { it.isConsumed }) {
                    gestures.cancel()
                    break
                }
                var fingers = 0
                var x = 0f
                var y = 0f
                var firstX = 0f
                var firstY = 0f
                var span = 0f
                for (change in event.changes) {
                    if (change.pressed) {
                        val point = change.position
                        if (++fingers == 1) {
                            firstX = point.x
                            firstY = point.y
                        } else if (fingers == 2) {
                            span = kotlin.math.hypot(point.x - firstX, point.y - firstY) / density
                        }
                        x += point.x
                        y += point.y
                    }
                    change.consume()
                }
                val divisor = density * fingers.coerceAtLeast(1)
                gestures.frame(event.changes.first().uptimeMillis, fingers, x / divisor, y / divisor, span)
            } while (fingers != 0)
        }
    } finally {
        gestures.cancel()
    }
}
