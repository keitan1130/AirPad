package com.keitan1130.airpad.feature.remote

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.keitan1130.airpad.R
import com.keitan1130.airpad.core.input.KeyStroke
import com.keitan1130.airpad.core.input.MediaKey

val Panel.title: Int
    get() = when (this) {
        Panel.KEYBOARD -> R.string.keyboard
        Panel.MEDIA -> R.string.media
        Panel.PRESENTATION -> R.string.presentation
        Panel.NUMPAD -> R.string.numpad
        Panel.MACRO -> R.string.macro
    }

@Composable
fun InputPanel(
    modifier: Modifier,
    panel: Panel,
    enabled: Boolean,
    send: (KeyStroke) -> Unit,
    media: (MediaKey) -> Unit
) {
    BoxWithConstraints(modifier) {
        val width = maxWidth
        val height = maxHeight
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            when (panel) {
                Panel.KEYBOARD -> Keyboard(enabled, (width / 52.dp).toInt().coerceIn(1, 10), send)
                Panel.NUMPAD -> Numpad(enabled, height, send)
                Panel.MEDIA -> {
                    val labels = listOf(R.string.previous, R.string.play_pause, R.string.next,
                        R.string.quieter, R.string.mute, R.string.louder)
                    val columns = (width / 104.dp).toInt().coerceIn(1, 3)
                    MediaKey.entries.chunked(columns).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            row.forEach { key ->
                                FilledTonalButton(
                                    onClick = { media(key) }, enabled = enabled,
                                    modifier = Modifier.weight(1f).heightIn(min = 64.dp),
                                    contentPadding = PaddingValues(4.dp)
                                ) { Text(stringResource(labels[key.ordinal])) }
                            }
                        }
                    }
                }
                Panel.PRESENTATION -> {
                    Keys(listOf(stringResource(R.string.previous) to KeyStroke(75),
                        stringResource(R.string.next) to KeyStroke(78)), enabled, send)
                    Keys(listOf("F5" to KeyStroke(62), "Esc" to KeyStroke(41),
                        "B" to KeyStroke.letter('b')), enabled, send)
                }
                Panel.MACRO -> Shortcuts(enabled, send)
            }
        }
    }
}

@Composable
private fun Keys(
    keys: List<Pair<String, KeyStroke>>, enabled: Boolean,
    send: (KeyStroke) -> Unit, minHeight: androidx.compose.ui.unit.Dp = 48.dp
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        keys.forEach { (label, stroke) ->
            FilledTonalButton(
                onClick = { send(stroke) }, enabled = enabled,
                contentPadding = PaddingValues(2.dp),
                modifier = Modifier.weight(1f).heightIn(min = minHeight)
            ) { Text(label) }
        }
    }
}

@Composable
private fun Keyboard(enabled: Boolean, columns: Int, send: (KeyStroke) -> Unit) {
    var mods by remember(enabled) { mutableIntStateOf(0) }
    var extra by rememberSaveable { mutableStateOf(false) }
    val press: (KeyStroke) -> Unit = {
        send(it.copy(modifiers = it.modifiers or mods))
        mods = 0
    }
    Row(Modifier.fillMaxWidth()) {
        listOf("Ctrl" to 1, "Shift" to 2, "Alt" to 4, "⌘" to 8).forEach { (name, mask) ->
            FilterChip(
                selected = mods and mask != 0, enabled = enabled,
                onClick = { mods = mods xor mask }, label = { Text(name) },
                modifier = Modifier.weight(1f)
            )
        }
    }
    if (extra) {
        val keys = (1..12).map { "F$it" to KeyStroke(57 + it) } + listOf(
            "Esc" to KeyStroke(41), "Tab" to KeyStroke(43), "Del" to KeyStroke(76),
            "←" to KeyStroke(80), "↑" to KeyStroke(82), "↓" to KeyStroke(81), "→" to KeyStroke(79),
            "Home" to KeyStroke(74), "End" to KeyStroke(77),
            stringResource(R.string.convert) to KeyStroke(0x8a),
            stringResource(R.string.nonconvert) to KeyStroke(0x8b)
        )
        keys.chunked(columns.coerceAtMost(5)).forEach { Keys(it, enabled, press) }
    } else {
        "qwertyuiopasdfghjklzxcvbnm".chunked(columns).forEach { row ->
            Keys(row.map { it.uppercase() to KeyStroke.letter(it) }, enabled, press)
        }
    }
    Keys(listOf("Space" to KeyStroke(44), "Enter" to KeyStroke(40), "⌫" to KeyStroke(42)), enabled, press)
    TextButton(onClick = { mods = 0; extra = !extra }) { Text(if (extra) "ABC" else "F1–F12 / ←↑↓→") }
}

@Composable
private fun Numpad(enabled: Boolean, height: androidx.compose.ui.unit.Dp, send: (KeyStroke) -> Unit) {
    var keypad by rememberSaveable { mutableStateOf(true) }
    val rowHeight = ((height - 60.dp) / 5).coerceAtLeast(48.dp)
    val rows = listOf(
        listOf("Num" to 83, "/" to 84, "×" to 85, "−" to 86),
        listOf("7" to 7, "8" to 8, "9" to 9, "+" to 87),
        listOf("4" to 4, "5" to 5, "6" to 6, "⌫" to 42),
        listOf("1" to 1, "2" to 2, "3" to 3, "Del" to 76),
        listOf("0" to 0, "." to 99, "Enter" to 88)
    )
    rows.forEach { row ->
        Keys(row.map { (label, code) ->
            label to when {
                code <= 9 -> KeyStroke.digit(code, keypad)
                !keypad && code == 99 -> KeyStroke(55)
                else -> KeyStroke(code)
            }
        }, enabled, send, rowHeight)
    }
    FilterChip(selected = !keypad, onClick = { keypad = !keypad },
        label = { Text(stringResource(R.string.number_row)) })
}

@Composable
private fun Shortcuts(enabled: Boolean, send: (KeyStroke) -> Unit) {
    var command by rememberSaveable { mutableStateOf(false) }
    val mod = if (command) 8 else 1
    val names = listOf(R.string.select_all, R.string.copy_key, R.string.paste_key, R.string.undo_key)
    val actions = "acvz".mapIndexed { index, letter ->
        stringResource(names[index]) to KeyStroke.letter(letter, mod)
    }
    actions.chunked(2).forEach { Keys(it, enabled, send) }
    FilterChip(selected = command, onClick = { command = !command }, label = { Text("⌘ macOS") })
}
