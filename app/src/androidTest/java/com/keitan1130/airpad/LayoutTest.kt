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
        compose.onNode(hasContentDescription(compose.activity.getString(label)) and hasAnyAncestor(isPopup()))
            .performClick()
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

    @Test fun compactMediaUsesOneRowAndRestoresResize() {
        val model = RemoteViewModel(compose.activity.application)
        val connection = Connection(R.string.connected, active = Host("test", "Test"))
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            AirPadTheme { RemoteScreen(model, connection, false, {}, false, {}, {}) }
        }
        tool(R.string.media).performClick()
        val keys = compose.onNodeWithTag(Panel.MEDIA.name)
        keys.assertHeightIsAtLeast(48.dp)
        val start = keys.fetchSemanticsNode().boundsInRoot.height
        val density = compose.activity.resources.displayMetrics.density
        assertTrue(start <= 64 * density)
        val first = tool(R.string.previous).fetchSemanticsNode().boundsInRoot
        val last = tool(R.string.louder).fetchSemanticsNode().boundsInRoot
        assertEquals(first.center.y, last.center.y, 1f)
        compose.onNodeWithTag("divider").performTouchInput {
            swipe(center, center.copy(y = center.y - 90 * density))
        }
        val resized = keys.fetchSemanticsNode().boundsInRoot.height
        assertTrue(resized > start)
        tool(R.string.pad).performClick()
        tool(R.string.pad).performClick()
        restoration.emulateSavedInstanceStateRestore()
        assertEquals(resized, keys.fetchSemanticsNode().boundsInRoot.height, 1f)
    }

    @Test fun englishAndJapaneseControlNames() {
        val context = compose.activity
        fun label(locale: java.util.Locale): String {
            val config = android.content.res.Configuration(context.resources.configuration)
            config.setLocale(locale)
            return context.createConfigurationContext(config).getString(R.string.play_pause)
        }
        assertEquals("Play / pause", label(java.util.Locale.ENGLISH))
        assertEquals("再生・一時停止", label(java.util.Locale.JAPANESE))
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
