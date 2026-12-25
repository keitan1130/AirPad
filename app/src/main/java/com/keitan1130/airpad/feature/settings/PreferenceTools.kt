package com.keitan1130.airpad.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.keitan1130.airpad.R
import com.keitan1130.airpad.core.bluetooth.Connection
import com.keitan1130.airpad.core.bluetooth.Host
import com.keitan1130.airpad.core.input.PadAction
import com.keitan1130.airpad.feature.remote.*
import com.keitan1130.airpad.feature.trackpad.trackpad

@Composable
fun ToolbarOrder(prefs: Preferences, apply: (Preferences) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    TextButton(onClick = { expanded = !expanded }) { Text(stringResource(R.string.order)) }
    if (!expanded) return
    val order = prefs.toolbar
    (order + Panel.entries.filterNot { it in order }).forEach { panel ->
        key(panel) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(androidx.compose.ui.res.painterResource(panel.icon), null)
                Text(stringResource(panel.title), Modifier.weight(1f).padding(horizontal = 8.dp))
                if (panel in order) {
                    SymbolButton(R.drawable.ic_keyboard_double_arrow_up, R.string.move_first,
                        Modifier.size(48.dp), enabled = order.first() != panel) {
                        apply(prefs.copy(toolbar = listOf(panel) + (order - panel)))
                    }
                }
                Switch(panel in order, onCheckedChange = {
                    apply(prefs.copy(toolbar = if (it) order + panel else order - panel))
                })
            }
        }
    }
    TextButton(onClick = { apply(prefs.copy(toolbar = Panel.entries)) }) { Text(stringResource(R.string.reset)) }
}

@Composable
fun HostEditor(host: Host, save: (String, Boolean) -> Unit) {
    var name by remember(host) { mutableStateOf(host.alias) }
    var favorite by remember(host) { mutableStateOf(host.favorite) }
    Text(host.name)
    OutlinedTextField(name, { name = it.take(40) }, singleLine = true,
        label = { Text(stringResource(R.string.alias)) }, modifier = Modifier.fillMaxWidth())
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(favorite, onCheckedChange = { favorite = it })
        Text(stringResource(R.string.favorite), Modifier.weight(1f))
        TextButton(onClick = { save(name, favorite) }) { Text(stringResource(R.string.apply)) }
    }
}

@Composable
fun PracticePad(prefs: Preferences, connection: Connection) {
    var open by remember { mutableStateOf(false) }
    var label by remember { mutableIntStateOf(R.string.practice_hint) }
    TextButton(onClick = { open = !open }) { Text(stringResource(R.string.practice)) }
    if (open) {
        androidx.compose.ui.window.Dialog(onDismissRequest = { open = false }) {
            Surface(shape = MaterialTheme.shapes.large) {
                Column(Modifier.padding(12.dp)) {
                    TextButton(onClick = { open = false }) { Text(stringResource(R.string.back)) }
                    PracticeSurface(connection, prefs, label) { label = it }
                }
            }
        }
    }
}

@Composable
private fun PracticeSurface(connection: Connection, prefs: Preferences, label: Int, update: (Int) -> Unit) {
    Box(Modifier.fillMaxWidth().height(212.dp)
        .background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.large)
        .trackpad("practice", connection.sensitivity, true, prefs) { action ->
            update(when (action) {
                is PadAction.Click -> when (action.button) {
                    com.keitan1130.airpad.core.input.Button.LEFT -> R.string.click_left
                    com.keitan1130.airpad.core.input.Button.RIGHT -> R.string.click_right
                    com.keitan1130.airpad.core.input.Button.MIDDLE -> R.string.click_middle
                }
                is PadAction.Scroll -> R.string.wheel
                is PadAction.Swipe -> R.string.swipe_test
                is PadAction.Zoom -> R.string.practice_zoom
                PadAction.DragStart, PadAction.DragEnd -> R.string.drag
                is PadAction.Move -> if (label == R.string.drag) label else R.string.pad
                PadAction.Cancel -> R.string.practice_hint
            })
        }, contentAlignment = Alignment.Center) {
        Text(stringResource(label))
    }
}
