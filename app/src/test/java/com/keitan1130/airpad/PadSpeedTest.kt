package com.keitan1130.airpad

import com.keitan1130.airpad.core.input.PadSpeed
import org.junit.Assert.assertEquals
import org.junit.Test

class PadSpeedTest {
    @Test fun everyStepRoundTrips() {
        for (percent in 10..300 step 10) {
            val speed = percent / 100f
            assertEquals(percent, PadSpeed.percent(speed))
            assertEquals(speed, PadSpeed.normalize(speed), 0f)
        }
    }

    @Test fun boundsAndRounding() {
        assertEquals(10, PadSpeed.percent(0f))
        assertEquals(300, PadSpeed.percent(4f))
        assertEquals(100, PadSpeed.percent(Float.NaN))
        assertEquals(70, PadSpeed.percent(.74f))
        assertEquals(80, PadSpeed.percent(.76f))
    }
}
