package com.keitan1130.airpad

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.keitan1130.airpad.core.input.Button
import com.keitan1130.airpad.core.input.KeyStroke
import com.keitan1130.airpad.core.input.PadAction
import com.keitan1130.airpad.feature.remote.InputPanel
import com.keitan1130.airpad.feature.remote.Panel
import com.keitan1130.airpad.feature.trackpad.trackpad
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class PadUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun pointerEventsReachRecognizer() {
        val sent = mutableListOf<PadAction>()
        compose.setContent {
            Box(Modifier.fillMaxSize().testTag("pad").trackpad(1, 1f, false) { sent += it })
        }
        val pad = compose.onNodeWithTag("pad")
        pad.performTouchInput { click() }
        pad.performTouchInput {
            down(0, centerLeft)
            down(1, center)
            up(1)
            up(0)
        }
        compose.runOnIdle {
            assertEquals(listOf(PadAction.Click(Button.LEFT), PadAction.Click(Button.RIGHT)), sent)
        }
        pad.performTouchInput {
            down(0, center)
            down(1, centerRight)
            moveBy(0, androidx.compose.ui.geometry.Offset(0f, -150f))
            moveBy(1, androidx.compose.ui.geometry.Offset(0f, -150f))
            up(0)
            up(1)
        }
        compose.runOnIdle {
            assertTrue(sent.drop(2).any { it is PadAction.Scroll })
            assertFalse(sent.drop(2).any { it is PadAction.Click })
        }
    }

    @Test fun portraitKeyboardAlwaysHasThreeCenteredLetterRows() {
        val width = androidx.compose.runtime.mutableStateOf(320.dp)
        compose.setContent {
            InputPanel(Modifier.width(width.value), Panel.KEYBOARD, true, {}, {})
        }
        for (size in listOf(320, 360, 400)) {
            compose.runOnIdle { width.value = size.dp }
            val rows = listOf("QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM").map { row ->
                row.map { compose.onNodeWithText(it.toString()).fetchSemanticsNode().boundsInRoot }
            }
            rows.forEach { row ->
                assertEquals(1, row.map { it.top }.distinct().size)
                assertTrue(row.zipWithNext().all { (left, right) -> left.right <= right.left })
            }
            assertTrue(rows.zipWithNext().all { (a, b) ->
                a.first().top < b.first().top && a.first().left < b.first().left
            })
        }
    }

    @Test fun longPressKeepsShiftUntilExplicitRelease() {
        val sent = mutableListOf<KeyStroke>()
        compose.setContent {
            InputPanel(Modifier.fillMaxSize(), Panel.KEYBOARD, true, sent::add, {})
        }
        val shift = compose.onNodeWithContentDescription(compose.activity.getString(R.string.shift))
        shift.performTouchInput { longClick() }
        compose.onNodeWithText("A").performClick().performClick()
        shift.performClick()
        compose.onNodeWithText("B").performClick()
        compose.runOnIdle { assertEquals(listOf(2, 2, 0), sent.map { it.modifiers }) }
    }

    @Test fun keyboardSendsExactlyOnceAndConsumesShift() {
        val sent = mutableListOf<KeyStroke>()
        compose.setContent {
            InputPanel(Modifier.fillMaxSize(), Panel.KEYBOARD, true, sent::add, {})
        }
        fun tapIcon(label: Int) = compose.onNodeWithContentDescription(compose.activity.getString(label))
            .performScrollTo().performClick()
        tapIcon(R.string.shift)
        listOf("N", "I", "H", "O", "N").forEach {
            compose.onNodeWithText(it).performScrollTo().performClick()
        }
        tapIcon(R.string.space)
        tapIcon(R.string.enter)
        compose.runOnIdle {
            assertEquals(listOf(17,12,11,18,17,44,40), sent.map { it.usage })
            assertEquals(listOf(2,0,0,0,0,0,0), sent.map { it.modifiers })
        }
    }
}
