package com.keitan1130.airpad.core.hid

import com.keitan1130.airpad.core.input.KeyStroke
import com.keitan1130.airpad.core.input.SwipeBinding
import com.keitan1130.airpad.core.input.MediaKey
import com.keitan1130.airpad.core.input.Button
import com.keitan1130.airpad.core.input.PadAction

object Hid {
    const val MOUSE = 1
    const val KEYBOARD = 2
    const val CONSUMER = 3

    // sendReport takes the report ID separately. No ID byte in payloads.
    val descriptor = """
        05 01 09 02 A1 01 85 01 09 01 A1 00
        05 09 19 01 29 03 15 00 25 01 75 01 95 03 81 02
        75 05 95 01 81 03
        05 01 09 30 09 31 09 38 15 81 25 7F 75 08 95 03 81 06
        05 0C 0A 38 02 95 01 81 06 C0 C0

        05 01 09 06 A1 01 85 02
        05 07 19 E0 29 E7 15 00 25 01 75 01 95 08 81 02
        75 08 95 01 81 03
        19 00 2A E7 00 15 00 26 E7 00 75 08 95 06 81 00 C0

        05 0C 09 01 A1 01 85 03
        15 00 26 FF 03 19 00 2A FF 03 75 10 95 01 81 00 C0
    """.trim().split(Regex("\\s+")).map { it.toInt(16).toByte() }.toByteArray()

    fun neutral(id: Int) = ByteArray(when (id) {
        MOUSE -> 5
        KEYBOARD -> 8
        CONSUMER -> 2
        else -> error("Unknown report")
    })
}

class InputDispatcher(private val send: (Int, ByteArray) -> Unit) {
    private var x = 0f
    private var y = 0f

    private var buttons: Byte = 0

    fun pad(action: PadAction, binding: SwipeBinding = SwipeBinding.OFF) {
        when (action) {
            is PadAction.Move -> move(action.dx, action.dy)
            is PadAction.Click -> pulse(Hid.MOUSE, byteArrayOf(action.button.mask.toByte(), 0, 0, 0, 0))
            PadAction.DragStart -> {
                buttons = Button.LEFT.mask.toByte()
                send(Hid.MOUSE, byteArrayOf(buttons, 0, 0, 0, 0))
            }
            PadAction.DragEnd -> {
                reset()
                send(Hid.MOUSE, Hid.neutral(Hid.MOUSE))
            }
            is PadAction.Scroll -> scroll(action.wheel, action.pan)
            is PadAction.Zoom -> {
                send(Hid.KEYBOARD, byteArrayOf(1, 0, 0, 0, 0, 0, 0, 0))
                try {
                    scroll(action.steps, 0)
                } finally {
                    send(Hid.KEYBOARD, Hid.neutral(Hid.KEYBOARD))
                }
            }
            is PadAction.Swipe -> binding.stroke(action.right)?.let(::key)
            PadAction.Cancel -> release()
        }
    }

    private fun scroll(wheel: Int, pan: Int) {
        var vertical = wheel
        var horizontal = pan
        while (vertical != 0 || horizontal != 0) {
            val v = vertical.coerceIn(-127, 127)
            val h = horizontal.coerceIn(-127, 127)
            send(Hid.MOUSE, byteArrayOf(buttons, 0, 0, v.toByte(), h.toByte()))
            vertical -= v
            horizontal -= h
        }
    }

    fun move(dx: Float, dy: Float) {
        x += dx
        y += dy
        while (x.toInt() != 0 || y.toInt() != 0) {
            val sx = x.toInt().coerceIn(-127, 127)
            val sy = y.toInt().coerceIn(-127, 127)
            x -= sx
            y -= sy
            send(Hid.MOUSE, byteArrayOf(buttons, sx.toByte(), sy.toByte(), 0, 0))
        }
    }

    fun click() = pad(PadAction.Click(Button.LEFT))

    fun letter(key: Char) = key(KeyStroke.letter(key))

    fun key(stroke: KeyStroke) {
        pulse(Hid.KEYBOARD, Hid.neutral(Hid.KEYBOARD).apply {
            this[0] = stroke.modifiers.toByte()
            this[2] = stroke.usage.toByte()
        })
    }

    fun media(key: MediaKey) {
        pulse(Hid.CONSUMER, byteArrayOf(key.usage.toByte(), (key.usage shr 8).toByte()))
    }

    private fun pulse(id: Int, bytes: ByteArray) {
        send(id, bytes)
        send(id, Hid.neutral(id))
    }

    fun reset() {
        buttons = 0
        x = 0f
        y = 0f
    }

    fun release() {
        reset()
        for (id in Hid.MOUSE..Hid.CONSUMER) send(id, Hid.neutral(id))
    }
}
