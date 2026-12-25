package com.keitan1130.airpad

import com.keitan1130.airpad.core.hid.InputDispatcher
import com.keitan1130.airpad.core.input.KeyStroke
import com.keitan1130.airpad.core.input.MediaKey
import com.keitan1130.airpad.feature.remote.Panel
import com.keitan1130.airpad.feature.remote.PanelState
import org.junit.Assert.*
import org.junit.Test

class PanelTest {
    private val packets = mutableListOf<List<Int>>()
    private val input = InputDispatcher { id, data -> packets += listOf(id) + data.map { it.toInt() and 255 } }

    @Test fun imeSequenceHasExactlyOnePressAndReleasePerCharacter() {
        "nihon".forEach(input::letter)
        input.key(KeyStroke(44))
        input.key(KeyStroke(40))
        assertEquals(14, packets.size)
        assertEquals(listOf(17, 12, 11, 18, 17, 44, 40), packets.chunked(2).map { (down, up) ->
            assertEquals(2, down.first())
            assertEquals(9, down.size)
            assertEquals(listOf(2) + List(8) { 0 }, up)
            down[3]
        })
    }

    @Test fun modifiersAreReleasedBeforePlainInput() {
        input.key(KeyStroke.letter('a', 1))
        input.letter('a')
        assertEquals(listOf(1,0,0,0), packets.map { it[1] })
    }

    @Test fun numpadKeepsZeroAtEndOfHidRange() {
        val digits = 0..9
        assertEquals(listOf(98) + (89..97), digits.map { KeyStroke.digit(it, true).usage })
        assertEquals(listOf(39) + (30..38), digits.map { KeyStroke.digit(it, false).usage })
    }

    @Test fun consumerReportsHaveOneLittleEndianUsageAndRelease() {
        MediaKey.entries.forEach(input::media)
        assertEquals(12, packets.size)
        assertEquals(listOf(182,205,181,234,226,233), packets.chunked(2).map { (down, up) ->
            assertEquals(listOf(3,0,0), up)
            assertEquals(3, down[0])
            assertEquals(0, down[2])
            down[1]
        })
    }

    @Test fun noBlankLayoutForAnyPanel() {
        assertEquals(Panel.NUMPAD, PanelState().togglePad().current)
        Panel.entries.forEach { panel ->
            val split = PanelState().select(panel)
            val full = split.togglePad()
            assertFalse(full.pad)
            assertEquals(panel, full.current)
            assertEquals(full, full.select(panel))
            assertEquals(split, full.togglePad())
            val onlyPad = split.select(panel)
            assertNull(onlyPad.current)
            assertTrue(onlyPad.pad)
            assertEquals(full, onlyPad.togglePad())
        }
    }
}
