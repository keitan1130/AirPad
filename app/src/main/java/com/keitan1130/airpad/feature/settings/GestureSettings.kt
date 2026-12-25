package com.keitan1130.airpad.feature.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.keitan1130.airpad.R
import com.keitan1130.airpad.core.input.Gesture
import com.keitan1130.airpad.feature.remote.RemoteViewModel

@Composable
internal fun GestureSettings(model: RemoteViewModel) {
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { open = !open }) { Text(stringResource(R.string.assign_pad)) }
    if (!open) return
    var editor by remember { mutableStateOf(false) }
    if (editor) com.keitan1130.airpad.feature.macro.MacroEditor(model) { editor = false }
    TextButton(onClick = { editor = true }) { Text(stringResource(R.string.macro_edit)) }
    val names = listOf(R.string.tap_one, R.string.tap_two, R.string.tap_three, R.string.tap_hold,
        R.string.swipe_l, R.string.swipe_r, R.string.swipe_u, R.string.swipe_d)
    val actions = linkedMapOf(
        "" to stringResource(R.string.standard_action),
        "off" to stringResource(R.string.off),
        "LEFT" to stringResource(R.string.click_l),
        "RIGHT" to stringResource(R.string.click_r),
        "MIDDLE" to stringResource(R.string.click_m),
        "PREVIOUS" to stringResource(R.string.previous),
        "PLAY_PAUSE" to stringResource(R.string.play_pause),
        "NEXT" to stringResource(R.string.next),
        "QUIETER" to stringResource(R.string.quieter),
        "MUTE" to stringResource(R.string.mute),
        "LOUDER" to stringResource(R.string.louder)
    )
    val bindings by model.bindings.collectAsState()
    val macros by model.macros.collectAsState()
    macros.forEach { actions[it.id] = "▦ " + it.name }
    Text(stringResource(R.string.macro_gesture), style = MaterialTheme.typography.bodySmall)
    Gesture.entries.forEach { gesture ->
        var expanded by remember { mutableStateOf(false) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(names[gesture.ordinal]), Modifier.weight(1f))
            Box(Modifier.widthIn(max = 160.dp)) {
                TextButton(onClick = { expanded = true }) {
                    Text(actions[bindings[gesture]] ?: actions.getValue(""), maxLines = 2)
                }
                DropdownMenu(expanded, { expanded = false }) {
                    actions.forEach { (id, name) ->
                        DropdownMenuItem(text = { Text(name) }, onClick = {
                            expanded = false
                            model.assign(gesture, id)
                        })
                    }
                }
            }
        }
    }
}
