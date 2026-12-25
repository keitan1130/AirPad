package com.keitan1130.airpad.core.input

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class Gesture { TAP, TWO, THREE, HOLD, LEFT, RIGHT, UP, DOWN }

class PadMotion(
    private val scope: CoroutineScope,
    private val inertia: Boolean,
    private val lock: Boolean,
    private val interval: Int,
    private val send: (PadAction) -> Unit
) {
    private var fling: Job? = null
    private var previous = 0
    private var now = 0L
    private var lastWheel = 0L
    private var lastMove = -100L
    private var vx = 0f
    private var vy = 0f
    private var x = 0f
    private var y = 0f
    private var held = false
    private var lifted = false

    fun frame(time: Long, fingers: Int) {
        now = time
        lifted = fingers == 0
        if (previous == 0 || fingers > 2) {
            fling?.cancel()
            vx = 0f
            vy = 0f
            lastWheel = time
        }
        if (fingers > 1 && held) drop()
        previous = fingers
    }

    private fun flush() {
        if (x != 0f || y != 0f) send(PadAction.Move(x, y))
        x = 0f
        y = 0f
        lastMove = now
    }

    private fun drop() {
        flush()
        held = false
        send(PadAction.DragEnd)
    }

    fun consumeTap(): Boolean {
        if (!held) return false
        drop()
        return true
    }

    fun action(event: PadAction) {
        when (event) {
            PadAction.Cancel -> {
                fling?.cancel()
                held = false
                previous = 0
                x = 0f
                y = 0f
                vx = 0f
                vy = 0f
            }
            PadAction.DragStart -> held = true
            PadAction.DragEnd -> {
                if (held && !(lifted && lock)) drop()
                return
            }
            is PadAction.Move -> {
                x += event.dx
                y += event.dy
                if (now - lastMove >= interval) flush()
                return
            }
            is PadAction.Scroll -> {
                val dt = (now - lastWheel).coerceAtLeast(12)
                vx = event.pan * 16f / dt
                vy = event.wheel * 16f / dt
                lastWheel = now
            }
            else -> Unit
        }
        send(event)
    }

    fun finish() {
        flush()
        if (!inertia || now - lastWheel > 70 || maxOf(abs(vx), abs(vy)) < .45f) return
        var dx = vx.coerceIn(-4f, 4f)
        var dy = vy.coerceIn(-4f, 4f)
        fling = scope.launch {
            var pan = 0f
            var wheel = 0f
            repeat(if (interval > 16) 12 else 32) {
                delay(16)
                dx *= .88f
                dy *= .88f
                pan += dx
                wheel += dy
                if (pan.toInt() != 0 || wheel.toInt() != 0) {
                    send(PadAction.Scroll(wheel.toInt(), pan.toInt()))
                    pan -= pan.toInt()
                    wheel -= wheel.toInt()
                }
            }
        }
    }
}
