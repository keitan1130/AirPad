package com.keitan1130.airpad

import com.keitan1130.airpad.core.input.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class ActionsTest {
    @Test fun lockPersistsAcrossLiftsAndDropsExactlyOnce() = runBlocking {
        val sent = mutableListOf<PadAction>()
        val motion = PadMotion(this, false, true, 32, sent::add)
        motion.frame(0, 1)
        motion.action(PadAction.DragStart)
        motion.frame(5, 0)
        motion.action(PadAction.DragEnd)
        motion.finish()
        motion.frame(10, 1)
        motion.action(PadAction.Move(2f, 3f))
        motion.action(PadAction.Move(4f, 5f))
        assertTrue(motion.consumeTap())
        assertFalse(motion.consumeTap())
        assertEquals(listOf(PadAction.DragStart, PadAction.Move(6f, 8f), PadAction.DragEnd), sent)
    }

    @Test fun inertiaStopsOnContactAndNeverRestartsAfterCancellation() = runBlocking {
        val sent = mutableListOf<PadAction>()
        val motion = PadMotion(this, true, false, 0, sent::add)
        motion.frame(0, 2)
        motion.frame(16, 2)
        motion.action(PadAction.Scroll(-2, 1))
        motion.frame(20, 0)
        motion.finish()
        withTimeout(2000) { while (sent.size == 1) delay(10) }
        motion.frame(60, 1)
        val count = sent.size
        delay(60)
        assertEquals(count, sent.size)
        motion.action(PadAction.Cancel)
        motion.finish()
        delay(40)
        assertEquals(PadAction.Cancel, sent.last())
    }

    @Test fun remapConsumesDefaultClickAndVerticalSwipeFiresOnce() {
        val seen = mutableListOf<Gesture>()
        val pad = GestureRecognizer(4f, 300, 500, 1f, false) { fail("unexpected default") }
        pad.bind = { seen.add(it) }
        pad.frame(0, 1)
        pad.frame(100, 0)
        pad.frame(200, 3)
        pad.frame(210, 3, 0f, -60f)
        pad.frame(220, 3, 0f, -120f)
        pad.frame(230, 0)
        assertEquals(listOf(Gesture.TAP, Gesture.UP), seen)
    }

    @Test fun macroStopsOnFailureOrCancellation() = runBlocking {
        val keys = "acv".map { KeyStroke.letter(it, 1) }
        val macro = Macro("test", "test", 1, keys.map { MacroStep(it, 20) })
        val sent = mutableListOf<KeyStroke>()
        macro.run { sent.add(it); sent.size < 2 }
        assertEquals(keys.take(2), sent)
        sent.clear()
        val job = launch(start = CoroutineStart.UNDISPATCHED) { macro.run(sent::add) }
        job.cancelAndJoin()
        assertEquals(keys.take(1), sent)
        sent.clear()
        macro.run(sent::add)
        assertEquals(keys, sent)
    }
}
