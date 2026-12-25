package com.keitan1130.airpad

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.CompositionLocalProvider
import com.keitan1130.airpad.feature.settings.*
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
                CompositionLocalProvider(LocalPreferences provides Preferences(
                    mapOf(Option.Orientation to if (wide.value) 2 else 1))) {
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
                    val direct = tool(panel.title)
                    if (direct.isDisplayed()) direct.performClick() else item(panel.title)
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

    @Test fun menuContainsOnlyMissingModes() {
        val model = RemoteViewModel(compose.activity.application)
        compose.setContent {
            AirPadTheme { RemoteScreen(model, Connection(), false, {}, false, {}, {}) }
        }
        val names = Panel.entries.map { compose.activity.getString(it.title) }
        val visible = names.filter { compose.onNodeWithContentDescription(it).isDisplayed() }
        tool(R.string.menu).performClick()
        names.forEach { name ->
            val inMenu = hasContentDescription(name) and hasAnyAncestor(isPopup())
            compose.onAllNodes(inMenu).assertCountEquals(if (name in visible) 0 else 1)
        }
        compose.onNodeWithText("100%").assertDoesNotExist()
    }

    @Test fun narrowMenuExposesHiddenPanelsWithoutRepeatingKeyboard() {
        val model = RemoteViewModel(compose.activity.application)
        compose.setContent {
            AirPadTheme {
                Box(Modifier.width(264.dp)) {
                    RemoteScreen(model, Connection(), false, {}, false, {}, {})
                }
            }
        }
        val visible = Panel.entries.filter { tool(it.title).isDisplayed() }
        assertEquals(1, visible.size)
        val missing = Panel.entries.first { it !in visible }
        tool(R.string.menu).performClick()
        Panel.entries.forEach { panel ->
            val matcher = hasContentDescription(compose.activity.getString(panel.title))
            compose.onAllNodes(matcher).assertCountEquals(1)
        }
        tool(missing.title).performClick()
        compose.onNodeWithTag(missing.name).assertIsDisplayed()
    }

    @Test fun speedSliderCoversAllThirtyPositions() {
        val gain = mutableStateOf(1f)
        compose.setContent { AirPadTheme { SpeedSlider(gain.value) { gain.value = it } } }
        val slider = compose.onNode(SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.SetProgress))
        slider.assertRangeInfoEquals(androidx.compose.ui.semantics.ProgressBarRangeInfo(100f, 10f..300f, 28))
        for (percent in 10..300 step 10) {
            slider.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) {
                it(percent.toFloat())
            }
            compose.onNodeWithText("$percent%").assertIsDisplayed()
            compose.runOnIdle { assertEquals(percent / 100f, gain.value, 0f) }
        }
    }

    @Test fun compactMediaUsesOneRowAndRestoresResize() {
        val model = RemoteViewModel(compose.activity.application)
        val connection = Connection(R.string.connected, active = Host("test", "Test"))
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            CompositionLocalProvider(LocalPreferences provides Preferences(mapOf(Option.Orientation to 1))) {
                AirPadTheme { RemoteScreen(model, connection, false, {}, false, {}, {}) }
            }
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

    @Test fun preferencesRoundTripAndRejectBadValues() {
        val original = Preferences(Option.entries.associateWith { it.max }, listOf(Panel.MEDIA, Panel.KEYBOARD))
        assertEquals(original, Preferences.decode(original.encode()))
        val invalid = org.json.JSONObject(original.encode()).put("KeyHeight", -20)
        assertThrows(IllegalArgumentException::class.java) { Preferences.decode(invalid.toString()) }
        assertThrows(IllegalArgumentException::class.java) { Preferences.panels("MEDIA,MEDIA") }
    }

    @Test fun hostSettingsAndLayoutAreIndependent() {
        val app = compose.activity.application
        val model = RemoteViewModel(app)
        val initial = model.preferences.value
        val host = "test-host-layout"
        try {
            model.useHost(host)
            model.update(Option.Layout, 1 - initial[Option.Layout])
            val saved = PanelState().select(Panel.MEDIA).togglePad()
            model.savePanel(saved)
            val next = RemoteViewModel(app)
            assertEquals(initial[Option.Layout], next.preferences.value[Option.Layout])
            assertEquals(saved, next.useHost(host))
            assertNotEquals(initial[Option.Layout], next.preferences.value[Option.Layout])
            next.useHost(null)
            assertEquals(initial[Option.Layout], next.preferences.value[Option.Layout])
        } finally {
            val display = app.getSharedPreferences("display", 0)
            val editor = display.edit()
            display.all.keys.filter { it.startsWith("$host.") }.forEach { editor.remove(it) }
            editor.apply()
        }
    }

    @Test fun settingsScrollFromSpeedToResetAndBack() {
        val model = RemoteViewModel(compose.activity.application)
        compose.setContent {
            AirPadTheme { RemoteScreen(model, Connection(), false, {}, false, {}, {}) }
        }
        item(R.string.settings)
        val list = compose.onNodeWithTag("settingsList")
        val speed = compose.onNodeWithContentDescription(compose.activity.getString(R.string.speed, 100))
        val reset = compose.onNodeWithText(compose.activity.getString(R.string.reset))
        speed.assertIsDisplayed()
        repeat(16) {
            if (!reset.isDisplayed()) list.performTouchInput { swipeUp() }
        }
        reset.assertIsDisplayed()
        speed.assertIsNotDisplayed()
        tool(R.string.back).assertIsDisplayed()
        repeat(16) {
            if (!speed.isDisplayed()) list.performTouchInput { swipeDown() }
        }
        speed.assertIsDisplayed()
    }

    @Test fun settingsOpenAndCloseWithoutChangingPanel() {
        val model = RemoteViewModel(compose.activity.application)
        compose.setContent {
            AirPadTheme { RemoteScreen(model, Connection(), false, {}, false, {}, {}) }
        }
        tool(R.string.keyboard).performClick()
        item(R.string.settings)
        compose.onNodeWithText(compose.activity.getString(R.string.order)).performScrollTo().performClick()
        tool(R.string.back).performClick()
        compose.onNodeWithTag(Panel.KEYBOARD.name).assertIsDisplayed()
    }

    @Test fun createMacroRestoreAndRemoveBinding() {
        val model = RemoteViewModel(compose.activity.application)
        val gesture = com.keitan1130.airpad.core.input.Gesture.UP
        val old = model.bindings.value[gesture].orEmpty()
        val name = "test-" + System.nanoTime()
        compose.setContent {
            AirPadTheme { com.keitan1130.airpad.feature.macro.MacroEditor(model) {} }
        }
        fun label(id: Int) = compose.onNodeWithText(compose.activity.getString(id))
        try {
            label(R.string.macro_add).performClick()
            compose.onNodeWithTag("macroName").performTextInput(name)
            compose.onNodeWithText("Ctrl").performScrollTo().performClick()
            label(R.string.macro_step).performScrollTo().performClick()
            label(R.string.macro_save).performScrollTo().performClick()
            compose.onNodeWithText(name).performScrollTo().assertIsDisplayed()
            val item = model.macros.value.single { it.name == name }
            model.assign(gesture, item.id)
            val restored = RemoteViewModel(compose.activity.application)
            assertEquals(item, restored.macros.value.single { it.name == name })
            assertEquals(item.id, restored.bindings.value[gesture])
            assertEquals(1, item.steps.single().key.modifiers)
            model.remove(item)
            assertEquals("", model.bindings.value[gesture])
        } finally {
            model.macros.value.find { it.name == name }?.let(model::remove)
            model.assign(gesture, old)
        }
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
            CompositionLocalProvider(LocalPreferences provides Preferences(mapOf(Option.Orientation to 1))) {
                AirPadTheme { RemoteScreen(model, connection, false, {}, false, {}, {}) }
            }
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
