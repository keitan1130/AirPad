package com.keitan1130.airpad.feature.remote

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.Alignment
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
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
        val columns = keyColumns(maxWidth)
        var extra by rememberSaveable { mutableStateOf(false) }
        var mods by remember(enabled) { mutableIntStateOf(0) }
        var keypad by rememberSaveable { mutableStateOf(true) }
        var command by rememberSaveable { mutableStateOf(false) }
        val count = panelRows(panel, columns)
        val height = ((maxHeight + 3.dp) / count - 3.dp).coerceAtLeast(48.dp)
        val press: (KeyStroke) -> Unit = {
            send(it.copy(modifiers = it.modifiers or mods))
            mods = 0
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(3.dp)) {
            when (panel) {
                Panel.MEDIA -> {
                    val icons = listOf(R.drawable.ic_skip_previous, R.drawable.ic_play_pause,
                        R.drawable.ic_skip_next, R.drawable.ic_volume_down, R.drawable.ic_volume_off,
                        R.drawable.ic_volume_up)
                    val labels = listOf(R.string.previous, R.string.play_pause, R.string.next,
                        R.string.quieter, R.string.mute, R.string.louder)
                    MediaKey.entries.chunked(6 / count).forEach { row ->
                        KeyRow(height) {
                            row.forEach { key ->
                                SymbolButton(icons[key.ordinal], labels[key.ordinal], Modifier.weight(1f).fillMaxHeight(),
                                    enabled = enabled, accent = key == MediaKey.PLAY_PAUSE) { media(key) }
                            }
                        }
                    }
                }
                Panel.PRESENTATION, Panel.MACRO -> {
                    val slides = panel == Panel.PRESENTATION
                    val icons = if (slides) listOf(R.drawable.ic_arrow_back, R.drawable.ic_play_arrow,
                        R.drawable.ic_stop, R.drawable.ic_dark_mode, R.drawable.ic_arrow_forward)
                    else listOf(R.drawable.ic_select_all, R.drawable.ic_content_copy,
                        R.drawable.ic_content_paste, R.drawable.ic_undo, R.drawable.ic_keyboard_command_key)
                    val labels = if (slides) listOf(R.string.previous, R.string.start_show,
                        R.string.end_show, R.string.blackout, R.string.next)
                    else listOf(R.string.select_all, R.string.copy_key, R.string.paste_key,
                        R.string.undo_key, R.string.command)
                    icons.indices.chunked(if (count == 1) 5 else 3).forEach { row ->
                        KeyRow(height) {
                            row.forEach { index ->
                                val toggle = !slides && index == 4
                                SymbolButton(icons[index], labels[index], Modifier.weight(1f).fillMaxHeight(),
                                    active = if (toggle) command else null, enabled = enabled || toggle) {
                                    when {
                                        toggle -> command = !command
                                        slides -> send(KeyStroke(listOf(75,62,41,5,78)[index]))
                                        else -> send(KeyStroke.letter("acvz"[index], if (command) 8 else 1))
                                    }
                                }
                            }
                        }
                    }
                }
                Panel.NUMPAD -> {
                    val digits = listOf("N/×−", "789+", "456⌫", "123D", "0.↵#")
                    digits.forEach { row ->
                        KeyRow(height) {
                            for (symbol in row) {
                                when (symbol) {
                                    '⌫' -> SymbolButton(R.drawable.ic_backspace, R.string.backspace,
                                        Modifier.weight(1f).fillMaxHeight(), enabled = enabled) { send(KeyStroke(42)) }
                                    'D' -> SymbolButton(R.drawable.ic_delete, R.string.delete_key,
                                        Modifier.weight(1f).fillMaxHeight(), enabled = enabled) { send(KeyStroke(76)) }
                                    '↵' -> SymbolButton(R.drawable.ic_keyboard_return, R.string.enter,
                                        Modifier.weight(1f).fillMaxHeight(), enabled = enabled, accent = true) { send(KeyStroke(88)) }
                                    '#' -> SymbolButton(R.drawable.ic_numbers, R.string.number_row,
                                        Modifier.weight(1f).fillMaxHeight(), active = !keypad) { keypad = !keypad }
                                    'N' -> SymbolButton(R.drawable.ic_lock, R.string.num_lock,
                                        Modifier.weight(1f).fillMaxHeight(), enabled = enabled) { send(KeyStroke(83)) }
                                    else -> CharacterKey(symbol.toString(), enabled) {
                                        send(when {
                                            symbol.isDigit() -> KeyStroke.digit(symbol.digitToInt(), keypad)
                                            symbol == '.' -> KeyStroke(if (keypad) 99 else 55)
                                            else -> KeyStroke(84 + "/×−+".indexOf(symbol))
                                        })
                                    }
                                }
                            }
                        }
                    }
                }
                Panel.KEYBOARD -> {
                    KeyRow(height) {
                        val icons = listOf(R.drawable.ic_keyboard_control_key, R.drawable.ic_keyboard_capslock,
                            R.drawable.ic_keyboard_option_key, R.drawable.ic_keyboard_command_key)
                        val labels = listOf(R.string.ctrl, R.string.shift, R.string.alt, R.string.command)
                        icons.forEachIndexed { i, icon ->
                            val mask = 1 shl i
                            SymbolButton(icon, labels[i], Modifier.weight(1f).fillMaxHeight(), active = mods and mask != 0,
                                enabled = enabled) { mods = mods xor mask }
                        }
                        SymbolButton(if (extra) R.drawable.ic_abc else R.drawable.ic_keyboard_alt,
                            if (extra) R.string.letters else R.string.more_keys, Modifier.weight(1f).fillMaxHeight()) {
                            mods = 0
                            extra = !extra
                        }
                    }
                    if (extra) {
                        (1..12).chunked(columns).forEach { row ->
                            KeyRow(height) {
                                row.forEach { n -> CharacterKey("F$n", enabled) { press(KeyStroke(57 + n)) } }
                            }
                        }
                        KeyRow(height) {
                            val arrows = listOf(R.drawable.ic_keyboard_arrow_left, R.drawable.ic_keyboard_arrow_up,
                                R.drawable.ic_keyboard_arrow_down, R.drawable.ic_keyboard_arrow_right)
                            val names = listOf(R.string.left, R.string.up, R.string.down, R.string.right)
                            arrows.forEachIndexed { i, arrow ->
                                SymbolButton(arrow, names[i], Modifier.weight(1f).fillMaxHeight(), enabled = enabled) {
                                    press(KeyStroke(listOf(80,82,81,79)[i]))
                                }
                            }
                        }
                        val keys = listOf("Esc" to 41, "Tab" to 43, "Del" to 76, "Home" to 74, "End" to 77,
                            androidx.compose.ui.res.stringResource(R.string.convert) to 138,
                            androidx.compose.ui.res.stringResource(R.string.nonconvert) to 139)
                        keys.chunked(columns.coerceAtMost(5)).forEach { row ->
                            KeyRow(height) {
                                row.forEach { (name, code) -> CharacterKey(name, enabled) { press(KeyStroke(code)) } }
                            }
                        }
                    } else {
                        "qwertyuiopasdfghjklzxcvbnm".chunked(columns).forEach { row ->
                            KeyRow(height) {
                                row.forEach { key ->
                                    CharacterKey(key.uppercase(), enabled) { press(KeyStroke.letter(key)) }
                                }
                            }
                        }
                    }
                    KeyRow(height) {
                        SymbolButton(R.drawable.ic_space_bar, R.string.space, Modifier.weight(2f).fillMaxHeight(), enabled = enabled) { press(KeyStroke(44)) }
                        SymbolButton(R.drawable.ic_keyboard_return, R.string.enter, Modifier.weight(1f).fillMaxHeight(), enabled = enabled,
                            accent = true) { press(KeyStroke(40)) }
                        SymbolButton(R.drawable.ic_backspace, R.string.backspace, Modifier.weight(1f).fillMaxHeight(), enabled = enabled) { press(KeyStroke(42)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyRow(height: Dp, content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().height(height), horizontalArrangement = Arrangement.spacedBy(3.dp), content = content)
}



@Composable
private fun RowScope.CharacterKey(label: String, enabled: Boolean, press: () -> Unit) {
    Surface(
        modifier = Modifier.weight(1f).fillMaxHeight().clickable(enabled = enabled, role = Role.Button, onClick = press),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else .52f)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}
