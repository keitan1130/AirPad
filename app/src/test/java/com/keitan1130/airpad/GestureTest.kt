package com.keitan1130.airpad

import com.keitan1130.airpad.core.hid.InputDispatcher
import com.keitan1130.airpad.core.input.GestureRecognizer
import com.keitan1130.airpad.core.input.SwipeBinding
import org.junit.Assert.*
import org.junit.Test

class GestureTest {
    private val packets = mutableListOf<List<Int>>()
    private val input = InputDispatcher { id, data -> packets += listOf(id) + data.map { it.toInt() } }
    private fun recognizer(zoom: Boolean) = GestureRecognizer(4f, 300, 500, 1f, zoom, input::pad)
    private val pad = recognizer(false)
    private val up = listOf(1, 0, 0, 0, 0, 0)

    @Test fun jitterDoesNotMoveAndDoubleTapHasTwoPulses() {
        repeat(2) {
            val t = it * 150L
            pad.frame(t, 1)
            pad.frame(t + 30, 1, 2f, 1f)
            pad.frame(t + 70, 0)
        }
        assertEquals(listOf(1, 0, 1, 0), packets.map { it[1] })
        assertTrue(packets.all { it.drop(2).all { v -> v == 0 } })
    }

    @Test fun secondTouchDragsAndReleases() {
        pad.frame(0, 1)
        pad.frame(50, 0)
        pad.frame(150, 1)
        pad.frame(400, 1, 14f)
        pad.frame(430, 1, 18f)
        pad.frame(460, 0)
        assertEquals(listOf(1, 0, 1, 1, 1, 0), packets.map { it[1] })
        assertEquals(listOf(20, 8), packets.drop(3).take(2).map { it[2] })
        assertEquals(up, packets.last())
    }

    @Test fun distantTouchNeverDrags() {
        pad.frame(0, 1)
        pad.frame(60, 0)
        pad.frame(100, 1, 100f)
        pad.frame(120, 1, 110f)
        pad.frame(160, 0)
        assertEquals(listOf(1, 0, 0), packets.map { it[1] })
    }

    @Test fun longPressAndMultiFingerTaps() {
        pad.frame(0, 1)
        pad.frame(600, 0)
        for (n in 2..3) {
            for (i in 1..n) pad.frame(600L * n + i, i, i * 50f)
            for (i in n-1 downTo 0) pad.frame(600L * n + 100 - i, i, i * 50f)
        }
        assertEquals(listOf(2, 0, 2, 0, 4, 0), packets.map { it[1] })
    }

    @Test fun scrollAccumulatesAndNeverClicksOrMovesAfterLift() {
        pad.frame(0, 1)
        pad.frame(20, 2, 80f, 80f, 50f)
        pad.frame(40, 2, 80f, 88f, 50f)
        assertTrue(packets.isEmpty())
        pad.frame(60, 2, 80f, 96f, 50f)
        pad.frame(80, 2, 56f, 96f, 50f)
        pad.frame(90, 1, 12f, 20f)
        pad.frame(100, 1, 30f, 20f)
        pad.frame(110, 0)
        assertEquals(listOf(listOf(1,0,0,0,-1,0), listOf(1,0,0,0,0,-2)), packets)
    }

    @Test fun cancellationReleasesDragAndDiscardsTapHistory() {
        pad.frame(0, 1)
        pad.frame(40, 0)
        pad.frame(80, 1)
        pad.frame(110, 1, 12f)
        pad.cancel()
        assertEquals(listOf(1, 2, 3), packets.takeLast(3).map { it.first() })
        assertTrue(packets.takeLast(3).all { it.drop(1).all { b -> b == 0 } })
        pad.frame(120, 1)
        pad.frame(130, 1, 15f)
        assertEquals(0, packets.last()[1])
    }

    @Test fun pinchIsOptInAndAlwaysReleasesCtrl() {
        for (test in listOf(pad, recognizer(true))) {
            test.frame(0, 2, span = 50f)
            test.frame(20, 2, span = 85f)
            test.frame(40, 0)
            if (test == pad) assertTrue(packets.isEmpty())
        }
        assertEquals(listOf(2,1,2), packets.map { it.first() })
        assertEquals(1, packets.first()[1])
        assertEquals(1, packets[1][4])
        assertTrue(packets.last().drop(1).all { it == 0 })
    }

    @Test fun threeFingerSwipeIsOptInAndFiresOncePerGesture() {
        for (binding in SwipeBinding.entries) {
            val recognizer = GestureRecognizer(4f, 300, 500, 1f, false) { input.pad(it, binding) }
            recognizer.frame(0, 1)
            recognizer.frame(30, 2)
            recognizer.frame(40, 3)
            recognizer.frame(60, 3, 12f)
            recognizer.frame(90, 3, 52f)
            recognizer.frame(120, 3, 110f)
            recognizer.frame(150, 0)
        }
        assertEquals(listOf(79,0,78,0), packets.map { it[3] })
        assertEquals(listOf(4,0,1,0), packets.map { it[1] })
    }

    @Test fun secondFingerEndsDragBeforeFurtherMovement() {
        pad.frame(0, 1)
        pad.frame(30, 0)
        pad.frame(70, 1)
        pad.frame(90, 1, 12f)
        pad.frame(130, 2)
        assertEquals(up, packets.last())
        val size = packets.size
        pad.frame(150, 2, 40f)
        pad.frame(170, 0)
        assertEquals(size, packets.size)
    }
}
