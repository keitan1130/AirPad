package com.keitan1130.airpad.feature.trackpad

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import com.keitan1130.airpad.core.input.Gesture
import com.keitan1130.airpad.core.input.PadMotion
import kotlinx.coroutines.coroutineScope
import com.keitan1130.airpad.feature.settings.Preferences
import com.keitan1130.airpad.feature.settings.Option
import androidx.compose.ui.input.pointer.pointerInput
import com.keitan1130.airpad.core.input.GestureRecognizer
import com.keitan1130.airpad.core.input.PadAction

fun Modifier.trackpad(
    session: Any,
    sensitivity: Float,
    zoom: Boolean,
    prefs: Preferences = Preferences(),
    binding: (Gesture) -> Boolean = { false },
    send: (PadAction) -> Unit
) = pointerInput(session, sensitivity, zoom, prefs) {
    coroutineScope {
        val interval = when (prefs[Option.Power]) {
            0 -> 32
            1 -> 12
            else -> 0
        }
        val motion = PadMotion(this, prefs.on(Option.Inertia), prefs.on(Option.DragLock), interval, send)
        val gestures = GestureRecognizer(
            prefs[Option.Slop].toFloat(),
            viewConfiguration.doubleTapTimeoutMillis,
            viewConfiguration.longPressTimeoutMillis,
            sensitivity, zoom, motion::action
        ).apply {
            bind = { motion.consumeTap() || binding(it) }
            tapTimeoutMs = prefs[Option.Tap]
            scrollStep = prefs[Option.Scroll] * if (prefs.on(Option.Reverse)) -1f else 1f
        }
        try {
            awaitEachGesture {
                val down = awaitFirstDown()
                motion.frame(down.uptimeMillis, 1)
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
                    motion.frame(event.changes.first().uptimeMillis, fingers)
                    gestures.frame(event.changes.first().uptimeMillis, fingers, x / divisor, y / divisor, span)
                } while (fingers != 0)
                motion.finish()
            }
        } finally {
            gestures.cancel()
        }
    }
}
