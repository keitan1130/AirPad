package com.keitan1130.airpad.feature.remote

enum class Panel { KEYBOARD, MEDIA, PRESENTATION, NUMPAD, MACRO }

data class PanelState(
    val pad: Boolean = true,
    val current: Panel? = null,
    val last: Panel = Panel.NUMPAD
) {
    fun togglePad() = copy(pad = !pad, current = current ?: last)

    fun select(panel: Panel) = copy(
        current = if (pad && panel == current) null else panel,
        last = panel
    )
}
