package com.keitan1130.airpad.feature.remote

import androidx.compose.foundation.layout.*
import androidx.compose.ui.platform.LocalContext
import com.keitan1130.airpad.core.system.KeyFeedback
import com.keitan1130.airpad.feature.settings.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.delay
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.unit.sp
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
    sendStroke: (KeyStroke) -> Unit,
    media: (MediaKey) -> Unit
) {
    BoxWithConstraints(modifier) {
        val prefs = LocalPreferences.current
        val gap = prefs[Option.KeyGap].dp
        val context = LocalContext.current
        val feedback = remember(context) { KeyFeedback(context) }
        val send: (KeyStroke) -> Unit = {
            if (prefs.on(Option.Haptic)) feedback.pulse(prefs[Option.Strength])
            sendStroke(it)
        }
        val columns = keyColumns(maxWidth, gap)
        var numbers by rememberSaveable { mutableStateOf(false) }
        val pitch = (maxWidth + gap) / 10
        var extra by rememberSaveable { mutableStateOf(false) }
        var sticky by remember(enabled) { mutableIntStateOf(0) }
        var mods by remember(enabled) { mutableIntStateOf(0) }
        var keypad by rememberSaveable { mutableStateOf(true) }
        var command by rememberSaveable(prefs[Option.Os]) { mutableStateOf(prefs[Option.Os] == 1) }
        val functionColumns = when {
            columns >= 6 -> 6
            columns >= 4 -> 4
            else -> 3
        }
        val count = if (panel == Panel.KEYBOARD && extra) 6 + 12 / functionColumns
            else panelRows(panel, columns)
        val height = ((maxHeight + gap) / count - gap).coerceAtLeast(48.dp)
        val press: (KeyStroke) -> Unit = {
            send(it.copy(modifiers = it.modifiers or mods))
            mods = sticky
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(gap)) {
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
                    (if (count == 1) listOf(icons.indices.toList())
                    else if (slides) listOf(listOf(0, 4), listOf(1, 2, 3))
                    else listOf(listOf(0, 1, 2), listOf(3, 4))).forEach { row ->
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
                                    '⌫' -> Backspace(enabled) { send(KeyStroke(42)) }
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
                                enabled = enabled,
                                detail = if (sticky and mask != 0) stringResource(R.string.modifier_locked) else null,
                                hold = {
                                    sticky = sticky xor mask
                                    mods = (mods and mask.inv()) or sticky
                                }) {
                                sticky = sticky and mask.inv()
                                mods = mods xor mask
                            }
                        }
                        SymbolButton(if (extra) R.drawable.ic_abc else R.drawable.ic_keyboard_alt,
                            if (extra) R.string.letters else R.string.more_keys, Modifier.weight(1f).fillMaxHeight()) {
                            sticky = 0
                            mods = 0
                            numbers = false
                            extra = !extra
                        }
                    }
                    if (extra) {
                        (1..12).chunked(functionColumns).forEach { row ->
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
                        listOf(keys.take(3), keys.drop(3).take(2), keys.takeLast(2)).forEach { row ->
                            KeyRow(height) {
                                row.forEach { (name, code) -> CharacterKey(name, enabled) { press(KeyStroke(code)) } }
                            }
                        }
                    } else if (numbers) {
                        val jis = prefs[Option.Layout] == 0
                        val shifted = mods and 2 != 0
                        val digitLabels = when {
                            !shifted -> "1234567890"
                            jis -> "!\"#$%&'()0"
                            else -> "!@#$%^&*()"
                        }
                        KeyRow(height) {
                            digitLabels.forEachIndexed { i, symbol ->
                                CharacterKey(symbol.toString(), enabled) {
                                    press(KeyStroke.digit((i + 1) % 10, false))
                                }
                            }
                        }
                        val symbols = when {
                            jis && shifted -> "=~|`{+*}<>?_"
                            jis -> "-^¥@[;:],./\\"
                            shifted -> "_+{}|:\"~<>?"
                            else -> "-=[]\\;'`,./"
                        }
                        val codes = if (jis) listOf(45,46,137,47,48,51,52,50,54,55,56,135)
                            else listOf(45,46,47,48,49,51,52,53,54,55,56)
                        codes.indices.chunked(6).forEach { row ->
                            KeyRow(height) {
                                row.forEach { i ->
                                    CharacterKey(symbols[i].toString(), enabled) { press(KeyStroke(codes[i])) }
                                }
                            }
                        }
                    } else {
                        listOf("qwertyuiop", "asdfghjkl", "zxcvbnm").forEach { row ->
                            KeyRow(height, pitch * (10 - row.length) / 2) {
                                row.forEach { key ->
                                    CharacterKey(key.uppercase(), enabled) { press(KeyStroke.letter(key)) }
                                }
                            }
                        }
                    }
                    KeyRow(height) {
                        SymbolButton(if (numbers) R.drawable.ic_abc else R.drawable.ic_numbers,
                            if (numbers) R.string.letters else R.string.symbol_keys,
                            Modifier.weight(1f).fillMaxHeight()) {
                            numbers = !numbers
                            extra = false
                            sticky = 0
                            mods = 0
                        }
                        SymbolButton(R.drawable.ic_space_bar, R.string.space, Modifier.weight(2f).fillMaxHeight(), enabled = enabled) { press(KeyStroke(44)) }
                        SymbolButton(R.drawable.ic_keyboard_return, R.string.enter, Modifier.weight(1f).fillMaxHeight(), enabled = enabled,
                            accent = true) { press(KeyStroke(40)) }
                        Backspace(enabled) { press(KeyStroke(42)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.Backspace(enabled: Boolean, press: () -> Unit) {
    val modifier = Modifier.weight(1f).fillMaxHeight()
    if (!LocalPreferences.current.on(Option.Repeat)) {
        SymbolButton(R.drawable.ic_backspace, R.string.backspace, modifier, enabled = enabled, onClick = press)
        return
    }
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val send by rememberUpdatedState(press)
    var repeated by remember { mutableStateOf(false) }
    LaunchedEffect(down, enabled) {
        if (down && enabled) {
            repeated = false
            delay(450)
            repeated = true
            while (true) {
                send()
                delay(80)
            }
        }
    }
    IconButton(onClick = { if (!repeated) press() }, modifier = modifier, enabled = enabled,
        interactionSource = source) {
        Icon(painterResource(R.drawable.ic_backspace), stringResource(R.string.backspace))
    }
}

@Composable
private fun KeyRow(height: Dp, inset: Dp = 0.dp, content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = inset).height(height), horizontalArrangement = Arrangement.spacedBy(LocalPreferences.current[Option.KeyGap].dp), content = content)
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
            BasicText(label, style = MaterialTheme.typography.titleMedium.copy(color = LocalContentColor.current),
                autoSize = TextAutoSize.StepBased(9.sp, 18.sp, 1.sp), maxLines = 1,
                overflow = TextOverflow.Clip, softWrap = false)
        }
    }
}
