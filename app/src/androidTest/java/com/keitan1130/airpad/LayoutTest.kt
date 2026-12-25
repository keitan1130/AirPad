package com.keitan1130.airpad

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.keitan1130.airpad.core.bluetooth.Connection
import com.keitan1130.airpad.core.bluetooth.Host
import com.keitan1130.airpad.feature.remote.*
import com.keitan1130.airpad.ui.theme.AirPadTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class LayoutTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun tool(label: Int) = compose.onNodeWithContentDescription(compose.activity.getString(label))
    private fun item(label: Int) {
        tool(R.string.menu).performClick()
        compose.onNodeWithText(compose.activity.getString(label)).performScrollTo().performClick()
        compose.waitForIdle()
    }

    @Test fun panelAndPadBoundsAcrossWindowShapesAndBars() {
        val model = RemoteViewModel(compose.activity.application)
        val wide = mutableStateOf(false)
        val initial = model.bottomBar.value
        val connection = Connection(R.string.connected, active = Host("test", "Test"), registered = true)
        compose.setContent {
            AirPadTheme {
                Box(if (wide.value) Modifier.height(220.dp) else Modifier.fillMaxSize()) {
                    RemoteScreen(model, connection, false, {}, false, {}, {})
                }
            }
        }
        val pad = compose.onNodeWithTag("trackpad")
        pad.assertIsDisplayed()
        for (landscape in listOf(false, true)) {
            compose.runOnIdle { wide.value = landscape }
            repeat(2) {
                Panel.entries.forEach { panel ->
                    item(panel.title)
                    val keys = compose.onNodeWithTag(panel.name)
                    val split = keys.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
                    val track = pad.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
                    if (landscape) assertTrue(track.right <= split.left)
                    else assertTrue(track.bottom <= split.top)
                    tool(R.string.pad).performClick()
                    pad.assertDoesNotExist()
                    val full = keys.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
                    if (landscape) assertTrue(full.width >= split.width + track.width)
                    else assertTrue(full.height >= split.height + track.height)
                    tool(R.string.pad).performClick()
                }
                val old = model.bottomBar.value
                item(if (old) R.string.above else R.string.below)
                assertNotEquals(old, model.bottomBar.value)
            }
        }
        assertEquals(initial, model.bottomBar.value)
    }

    @Test fun lockSurvivesRestoreAndLongPressUnlocks() {
        val model = RemoteViewModel(compose.activity.application)
        val connection = Connection(R.string.connected, active = Host("test", "Test"))
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            AirPadTheme { RemoteScreen(model, connection, false, {}, false, {}, {}) }
        }
        tool(R.string.keyboard).performClick()
        item(R.string.lock)
        restoration.emulateSavedInstanceStateRestore()
        tool(R.string.menu).assertDoesNotExist()
        compose.onNodeWithTag("trackpad").assertIsDisplayed()
        compose.onNodeWithTag(Panel.KEYBOARD.name).assertIsDisplayed()
        tool(R.string.unlock).performTouchInput { longClick() }
        tool(R.string.menu).assertIsDisplayed()
    }
}
