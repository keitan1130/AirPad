package com.keitan1130.airpad.core.input

import kotlin.math.roundToInt

object PadSpeed {
    fun percent(gain: Float): Int {
        if (!gain.isFinite()) return 100
        return (gain.coerceIn(.1f, 3f) * 10).roundToInt() * 10
    }

    fun normalize(gain: Float) = percent(gain) / 100f
}
