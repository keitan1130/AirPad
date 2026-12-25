package com.keitan1130.airpad

import com.keitan1130.airpad.core.hid.Hid
import com.keitan1130.airpad.core.hid.InputDispatcher
import org.junit.Assert.*
import org.junit.Test

class HidTest {
    private val packets = mutableListOf<Pair<Int, List<Int>>>()
    private val input = InputDispatcher { id, bytes -> packets += id to bytes.map { it.toInt() } }

    @Test fun descriptorMatchesWireLengths() {
        val bits = mutableMapOf<Int, Int>()
        val bytes = Hid.descriptor
        var index = 0
        var size = 0
        var count = 0
        var id = 0
        var depth = 0
        while (index < bytes.size) {
            val item = bytes[index++].toInt() and 255
            val length = listOf(0, 1, 2, 4)[item and 3]
            var value = 0
            repeat(length) { value = value or ((bytes[index++].toInt() and 255) shl (8 * it)) }
            when (item) {
                0xA1 -> depth++
                0xC0 -> assertTrue(--depth >= 0)
                0x85 -> id = value
                0x75 -> size = value
                0x95 -> count = value
                0x81 -> bits[id] = bits.getOrDefault(id, 0) + size * count
            }
        }
        assertEquals(0, depth)
        assertEquals(mapOf(1 to 40, 2 to 64, 3 to 16), bits)
        bits.forEach { (report, length) -> assertEquals(length, Hid.neutral(report).size * 8) }
    }

    @Test fun movementRetainsFractionsAndSplitsSignedDeltas() {
        input.move(.75f, -.5f)
        assertTrue(packets.isEmpty())
        input.move(128.25f, -127.5f)
        assertEquals(listOf(1 to listOf(0,127,-127,0,0), 1 to listOf(0,2,-1,0,0)), packets)
    }

    @Test fun clickAndLettersReleaseExactlyOnce() {
        input.click()
        input.letter('a')
        input.letter('z')
        assertEquals(listOf(1,1,2,2,2,2), packets.map { it.first })
        assertEquals(listOf(1,0,0,0,0), packets[0].second)
        assertEquals(listOf(0,0,4,0,0,0,0,0), packets[2].second)
        assertEquals(29, packets[4].second[2])
        listOf(1,3,5).forEach { assertTrue(packets[it].second.all { b -> b == 0 }) }
    }

    @Test fun resetDropsResidualMotionAndReleasesAllReports() {
        input.move(.75f, 0f)
        input.release()
        input.move(.5f, 0f)
        assertEquals(listOf(1,2,3), packets.map { it.first })
        assertTrue(packets.all { it.second.all { b -> b == 0 } })
    }
}
