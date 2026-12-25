package com.keitan1130.airpad.feature.macro

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.keitan1130.airpad.R
import com.keitan1130.airpad.core.input.*
import com.keitan1130.airpad.feature.remote.RemoteViewModel
import com.keitan1130.airpad.feature.remote.SymbolButton
import java.util.UUID

internal val macroIcons = listOf(R.drawable.ic_grid_view, R.drawable.ic_play_arrow,
    R.drawable.ic_keyboard, R.drawable.ic_slideshow, R.drawable.ic_numbers, R.drawable.ic_abc)

private val keys = buildMap {
    ('A'..'Z').forEachIndexed { i, c -> put(i + 4, c.toString()) }
    "1234567890".forEachIndexed { i, c -> put(i + 30, c.toString()) }
    listOf("Enter","Esc","⌫","Tab","Space","-","=","[","]","\\","#",";","'","`",",",".","/","Caps")
        .forEachIndexed { i, key -> put(40 + i, key) }
    repeat(12) { put(58 + it, "F" + (it + 1)) }
    listOf("PrtSc","ScrLk","Pause","Ins","Home","PgUp","Del","End","PgDn","→","←","↓","↑")
        .forEachIndexed { i, key -> put(70 + i, key) }
}
private val modifiers = listOf("Ctrl", "Shift", "Alt", "Meta")

private fun KeyStroke.label() = (modifiers.indicesForMask() + keys.getValue(usage)).joinToString("+")
private fun Int.indicesForMask() = modifiers.filterIndexed { i, _ -> this and (1 shl i) != 0 }

@Composable
fun MacroEditor(model: RemoteViewModel, close: () -> Unit) {
    val items by model.macros.collectAsState()
    var editing by remember { mutableStateOf(false) }
    var original by remember { mutableStateOf<Macro?>(null) }
    var removing by remember { mutableStateOf<Macro?>(null) }
    fun back() { if (editing) editing = false else close() }
    Dialog(::back, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().imePadding().padding(horizontal = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SymbolButton(R.drawable.ic_arrow_back, R.string.back, Modifier.size(48.dp), onClick = ::back)
                    Text(stringResource(R.string.macro_edit), style = MaterialTheme.typography.titleLarge)
                }
                if (editing) {
                    EditSteps(original) { model.save(it); editing = false }
                } else Column(Modifier.verticalScroll(rememberScrollState())) {
                    TextButton(onClick = { original = null; editing = true }, enabled = items.size < 32) {
                        Text(stringResource(if (items.size < 32) R.string.macro_add else R.string.macro_limit))
                    }
                    items.forEach { item ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { original = item; editing = true }, Modifier.weight(1f)) {
                                Text(item.name)
                            }
                            SymbolButton(R.drawable.ic_delete, R.string.macro_delete, Modifier.size(48.dp)) {
                                removing = item
                            }
                        }
                    }
                }
            }
        }
    }
    removing?.let { item ->
        AlertDialog(onDismissRequest = { removing = null }, title = { Text(item.name) },
            text = { Text(stringResource(R.string.macro_remove)) },
            confirmButton = { TextButton(onClick = { model.remove(item); removing = null }) {
                Text(stringResource(R.string.macro_delete))
            } }, dismissButton = { TextButton(onClick = { removing = null }) { Text(stringResource(R.string.back)) } })
    }
}

@Composable
private fun EditSteps(item: Macro?, save: (Macro) -> Unit) {
    var name by remember { mutableStateOf(item?.name.orEmpty()) }
    var icon by remember { mutableIntStateOf(item?.icon ?: 0) }
    val steps = remember { item?.steps.orEmpty().toMutableStateList() }
    var index by remember { mutableIntStateOf(-1) }
    var key by remember { mutableIntStateOf(4) }
    var mask by remember { mutableIntStateOf(0) }
    var wait by remember { mutableStateOf("50") }
    var expanded by remember { mutableStateOf(false) }
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(name, { name = it.take(32) }, Modifier.fillMaxWidth().testTag("macroName"),
            singleLine = true, label = { Text(stringResource(R.string.macro_name)) })
        Row {
            macroIcons.forEachIndexed { i, res ->
                SymbolButton(res, R.string.macro_icon, Modifier.weight(1f).height(48.dp),
                    active = i == icon, detail = (i + 1).toString()) { icon = i }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            modifiers.forEachIndexed { i, label ->
                val bit = 1 shl i
                FilterChip(mask and bit != 0, { mask = mask xor bit }, { Text(label) })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                FilledTonalButton(onClick = { expanded = true }) { Text(keys.getValue(key) + " ▾") }
                DropdownMenu(expanded, { expanded = false }) {
                    keys.forEach { (usage, label) ->
                        DropdownMenuItem(text = { Text(label) }, onClick = { key = usage; expanded = false })
                    }
                }
            }
            OutlinedTextField(wait, { wait = it.filter(Char::isDigit).take(5) }, Modifier.weight(1f),
                singleLine = true, label = { Text(stringResource(R.string.macro_wait)) },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
        }
        Row {
            val ms = wait.toIntOrNull()
            FilledTonalButton(enabled = ms != null && ms <= 10000 && (steps.size < 32 || index >= 0),
                onClick = {
                    val step = MacroStep(KeyStroke(key, mask), wait.toInt())
                    if (index >= 0) steps[index] = step else steps.add(step)
                    index = -1
                }) { Text(stringResource(if (index < 0) R.string.macro_step else R.string.macro_change)) }
            Spacer(Modifier.weight(1f))
            Button(enabled = name.isNotBlank() && steps.isNotEmpty() && index < 0, onClick = {
                save(Macro(item?.id ?: UUID.randomUUID().toString(), name.trim(), icon, steps.toList()))
            }) { Text(stringResource(R.string.macro_save)) }
        }
        Text(stringResource(R.string.macro_hint), style = MaterialTheme.typography.bodySmall)
        steps.forEachIndexed { i, step ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = {
                    index = i
                    key = step.key.usage
                    mask = step.key.modifiers
                    wait = step.waitMs.toString()
                }, modifier = Modifier.weight(1f)) { Text("${i+1}. ${step.key.label()} · ${step.waitMs} ms") }
                SymbolButton(R.drawable.ic_keyboard_arrow_up, R.string.above, Modifier.size(48.dp),
                    enabled = i > 0) { steps.add(i - 1, steps.removeAt(i)); index = -1 }
                SymbolButton(R.drawable.ic_keyboard_arrow_down, R.string.below, Modifier.size(48.dp),
                    enabled = i < steps.lastIndex) { steps.add(i + 1, steps.removeAt(i)); index = -1 }
                SymbolButton(R.drawable.ic_delete, R.string.macro_delete, Modifier.size(48.dp)) {
                    steps.removeAt(i); index = -1
                }
            }
        }
    }
}
