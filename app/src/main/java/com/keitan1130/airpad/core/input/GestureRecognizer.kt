package com.keitan1130.airpad.core.input

import kotlin.math.hypot
import kotlin.math.abs

enum class Button(val mask: Int) { LEFT(1), RIGHT(2), MIDDLE(4) }

sealed interface PadAction {
    data class Move(val dx: Float, val dy: Float) : PadAction
    data class Click(val button: Button) : PadAction
    data object DragStart : PadAction
    data object DragEnd : PadAction
    data class Scroll(val wheel: Int, val pan: Int) : PadAction
    data class Zoom(val steps: Int) : PadAction
    data class Swipe(val right: Boolean) : PadAction
    data object Cancel : PadAction
}

/** Coordinates and finger span in dp, event times in monotonic milliseconds. */
class GestureRecognizer(
    private val slop: Float,
    private val doubleTapMs: Long,
    private val longPressMs: Long,
    private val sensitivity: Float,
    private val zoomEnabled: Boolean,
    private val emit: (PadAction) -> Unit
) {
    private enum class Mode { TAP, MOVE, DRAG, SCROLL, ZOOM, SWIPE, IGNORE }

    var bind: (Gesture) -> Boolean = { false }
    var tapTimeoutMs = 250
    var scrollStep = 12f
    private var mode = Mode.TAP
    private var count = 0
    private var peak = 0
    private var started = 0L
    private var lastTap: Long? = null
    private var tapX = 0f
    private var tapY = 0f
    private var second = false
    private var originX = 0f
    private var originY = 0f
    private var originSpan = 0f
    private var previousX = 0f
    private var previousY = 0f
    private var wheel = 0f
    private var pan = 0f

    fun frame(time: Long, fingers: Int, x: Float = 0f, y: Float = 0f, span: Float = 0f) {
        if (fingers == 0) {
            if (count != 0) finish(time)
            return
        }
        if (fingers != count) {
            if (count == 0) {
                started = time
                second = lastTap?.let { time - it in 0..doubleTapMs } == true &&
                    hypot(x - tapX, y - tapY) <= 36f
                lastTap = null
                peak = 0
                mode = Mode.TAP
                wheel = 0f
                pan = 0f
            } else {
                // Never continue a drag or a scroll with a different set of contacts.
                if (mode == Mode.DRAG) emit(PadAction.DragEnd)
                if (mode != Mode.TAP) mode = Mode.IGNORE
                second = false
            }
            if (fingers > 3) mode = Mode.IGNORE
            peak = maxOf(peak, fingers)
            count = fingers
            originX = x
            previousX = x
            originY = y
            previousY = y
            originSpan = span
            return
        }

        val travel = hypot(x - originX, y - originY)
        val stretch = span - originSpan
        if (mode == Mode.TAP) {
            if (count == 2 && abs(stretch) > slop * 2 && abs(stretch) > travel * 2) {
                mode = if (zoomEnabled) Mode.ZOOM else Mode.IGNORE
            } else if (travel > slop) {
                mode = when {
                    count < peak -> Mode.IGNORE
                    count == 2 -> Mode.SCROLL
                    count == 3 -> Mode.SWIPE
                    second -> {
                        emit(PadAction.DragStart)
                        Mode.DRAG
                    }
                    else -> Mode.MOVE
                }
                // Remove the dead zone without losing the rest of the first movement.
                previousX += (x - originX) * slop / travel
                previousY += (y - originY) * slop / travel
            } else return
        }

        val dx = x - previousX
        val dy = y - previousY
        previousX = x
        previousY = y
        when (mode) {
            Mode.MOVE, Mode.DRAG -> {
                val gain = 2f * sensitivity
                if (dx != 0f || dy != 0f) emit(PadAction.Move(dx * gain, dy * gain))
            }
            Mode.SCROLL -> {
                wheel -= dy / scrollStep
                pan += dx / scrollStep
                val vertical = wheel.toInt()
                val horizontal = pan.toInt()
                wheel -= vertical
                pan -= horizontal
                if (vertical != 0 || horizontal != 0) emit(PadAction.Scroll(vertical, horizontal))
            }
            Mode.SWIPE -> {
                if (travel >= 48f) {
                    if (abs(x - originX) > abs(y - originY) * 1.5f) {
                        val right = x > originX
                        if (!bind(if (right) Gesture.RIGHT else Gesture.LEFT)) emit(PadAction.Swipe(right))
                    } else if (abs(y - originY) > abs(x - originX) * 1.5f) {
                        bind(if (y > originY) Gesture.DOWN else Gesture.UP)
                    }
                    mode = Mode.IGNORE
                }
            }
            Mode.ZOOM -> {
                val steps = (stretch / 32f).toInt()
                if (steps != 0) {
                    emit(PadAction.Zoom(steps))
                    originSpan += steps * 32f
                }
            }
            else -> Unit
        }
    }

    private fun finish(time: Long) {
        val elapsed = time - started
        when {
            mode == Mode.DRAG -> emit(PadAction.DragEnd)
            mode != Mode.TAP -> Unit
            peak == 1 && elapsed >= longPressMs -> if (!bind(Gesture.HOLD)) emit(PadAction.Click(Button.RIGHT))
            elapsed <= tapTimeoutMs -> {
                val button = when (peak) {
                    2 -> Button.RIGHT
                    3 -> Button.MIDDLE
                    else -> Button.LEFT
                }
                val gesture = when (peak) {
                    2 -> Gesture.TWO
                    3 -> Gesture.THREE
                    else -> Gesture.TAP
                }
                val handled = bind(gesture)
                if (!handled) emit(PadAction.Click(button))
                if (peak == 1 && !second && !handled) {
                    lastTap = time
                    tapX = originX
                    tapY = originY
                }
            }
        }
        count = 0
    }

    fun cancel() {
        count = 0
        lastTap = null
        emit(PadAction.Cancel)
    }
}
