package com.keitan1130.airpad.feature.settings

import androidx.compose.runtime.staticCompositionLocalOf
import com.keitan1130.airpad.R
import org.json.JSONObject
import com.keitan1130.airpad.feature.remote.Panel

enum class Option(
    val label: Int,
    val initial: Int = 0,
    val min: Int = 0,
    val max: Int = 1,
    val step: Int = 1,
    val choices: List<Int> = emptyList()
) {
    Orientation(R.string.pref_orientation, 0, max = 2, choices = listOf(R.string.pref_orientation_0, R.string.pref_orientation_1, R.string.pref_orientation_2)),
    Bar(R.string.pref_bar, 0, max = 1, choices = listOf(R.string.pref_bar_0, R.string.pref_bar_1)),
    Left(R.string.pref_left, 0),
    Hide(R.string.pref_hide, 0),
    Fullscreen(R.string.pref_fullscreen, 0),
    Theme(R.string.pref_theme, 0, max = 3, choices = listOf(R.string.pref_theme_0, R.string.pref_theme_1, R.string.pref_theme_2, R.string.pref_theme_3)),
    Dynamic(R.string.pref_dynamic, 0),
    Dots(R.string.pref_dots, 1),
    Touch(R.string.pref_touch, 0),
    Inertia(R.string.inertia),
    DragLock(R.string.drag_lock),
    Reverse(R.string.pref_reverse, 0),
    Slop(R.string.pref_slop, 4, 1, 10, 1),
    Tap(R.string.pref_tap, 250, 100, 500, 25),
    Scroll(R.string.pref_scroll, 12, 4, 32, 1),
    KeyHeight(R.string.pref_keyheight, 52, 48, 80, 2),
    KeyGap(R.string.pref_keygap, 3, 0, 6, 1),
    Haptic(R.string.pref_haptic, 0),
    Strength(R.string.strength, 50, 5, 100, 5),
    Repeat(R.string.pref_repeat, 0),
    Layout(R.string.pref_layout, 0, max = 1, choices = listOf(R.string.pref_layout_0, R.string.pref_layout_1)),
    Os(R.string.pref_os, 0, max = 2, choices = listOf(R.string.pref_os_0, R.string.pref_os_1, R.string.pref_os_2)),
    Awake(R.string.pref_awake, 1),
    Power(R.string.power_mode, 1, max = 2, choices = listOf(R.string.economy, R.string.normal_mode, R.string.fast_mode)),
    Brightness(R.string.pref_brightness, 0, 0, 100, 5),
    Dim(R.string.pref_dim, 0, 0, 180, 15),
    Pause(R.string.pref_pause, 0, 0, 300, 15),
    Disconnect(R.string.pref_disconnect, 0, 0, 60, 5),
    Reconnect(R.string.pref_reconnect, 1);

    fun valid(value: Int) = value in min..max && (value - min) % step == 0
}

data class Preferences(
    val values: Map<Option, Int> = emptyMap(),
    val toolbar: List<Panel> = Panel.entries
) {
    operator fun get(option: Option) = values[option] ?: option.initial
    fun on(option: Option) = get(option) == 1

    fun encode() = JSONObject().apply {
        put("airpad", 2)
        put("toolbar", toolbar.joinToString(",") { it.name })
        for (option in Option.entries) put(option.name, this@Preferences[option])
    }.toString(2)

    companion object {
        fun panels(text: String?): List<Panel> {
            if (text == null) return Panel.entries
            if (text.isEmpty()) return emptyList()
            val list = text.split(",").map(Panel::valueOf)
            require(list.distinct().size == list.size)
            return list
        }

        fun decode(source: String): Preferences {
            val json = JSONObject(source)
            val version = json.get("airpad")
            require(version == 1 || version == 2)
            return Preferences(Option.entries.associateWith { option ->
                if (version == 1 && option in listOf(Option.Inertia, Option.DragLock, Option.Power, Option.Strength))
                    return@associateWith option.initial
                val value = json.get(option.name)
                require(value is Int && option.valid(value))
                value
            }, panels(json.getString("toolbar")))
        }
    }
}

val LocalPreferences = staticCompositionLocalOf { Preferences() }
