package com.keitan1130.airpad.feature.settings

import android.widget.Toast
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.keitan1130.airpad.core.input.PadSpeed
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.keitan1130.airpad.R
import com.keitan1130.airpad.core.input.SwipeBinding
import com.keitan1130.airpad.core.bluetooth.Connection
import com.keitan1130.airpad.feature.remote.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(model: RemoteViewModel, connection: Connection, close: () -> Unit) {
    val prefs by model.preferences.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<Preferences?>(null) }
    var reset by remember { mutableStateOf(false) }
    var license by remember { mutableStateOf<String?>(null) }
    fun message(id: Int) = Toast.makeText(context, id, Toast.LENGTH_SHORT).show()
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val data = prefs.encode()
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    requireNotNull(context.contentResolver.openOutputStream(uri, "wt")).bufferedWriter().use { it.write(data) }
                }.isSuccess
            }
            message(if (ok) R.string.saved_settings else R.string.invalid_settings)
        }
    }
    val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            pending = withContext(Dispatchers.IO) {
                runCatching {
                    requireNotNull(context.contentResolver.openInputStream(uri)).bufferedReader().use { stream ->
                        val data = StringBuilder()
                        val chunk = CharArray(1024)
                        while (true) {
                            val n = stream.read(chunk)
                            if (n < 0) break
                            require(data.length + n <= 16384)
                            data.append(chunk, 0, n)
                        }
                        Preferences.decode(data.toString())
                    }
                }.getOrNull()
            }
            if (pending == null) message(R.string.invalid_settings)
        }
    }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SymbolButton(R.drawable.ic_arrow_back, R.string.back, Modifier.size(48.dp), onClick = close)
                    Text(stringResource(R.string.settings), style = MaterialTheme.typography.titleLarge)
                }
                val scroll = rememberScrollState()
                val indicator = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .55f)
                Column(Modifier.weight(1f).fillMaxWidth().testTag("settingsList")
                    .drawWithContent {
                        drawContent()
                        if (scroll.maxValue > 0) {
                            val thumb = (size.height * size.height / (size.height + scroll.maxValue))
                                .coerceIn(minOf(24.dp.toPx(), size.height), size.height)
                            val y = (size.height - thumb) * scroll.value / scroll.maxValue
                            drawRoundRect(indicator, Offset(size.width - 3.dp.toPx(), y),
                                Size(3.dp.toPx(), thumb), androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()))
                        }
                    }
                    .verticalScroll(scroll).padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Section(R.string.pad_section)
                    key(connection.active?.id) {
                        SpeedSlider(connection.sensitivity) {
                            model.controller.setSpeed(connection.active?.id, it)
                        }
                    }
                    val options = remember {
                        val pad = listOf(Option.Inertia, Option.DragLock, Option.Reverse, Option.Slop, Option.Tap, Option.Scroll)
                        pad + Option.entries.filterNot { it in pad }
                    }
                    for (option in options) {
                        when (option) {
                            Option.Orientation -> Section(R.string.display_section)
                            Option.KeyHeight -> {
                                Section(R.string.keys_section)
                                Text(stringResource(R.string.hold_modifier), style = MaterialTheme.typography.bodySmall)
                            }
                            Option.Awake -> Section(R.string.power_section)
                            else -> Unit
                        }
                        if (option == Option.Strength && !prefs.on(Option.Haptic)) continue
                        Setting(option, prefs[option]) {
                            model.update(option, it)
                            if (option == Option.Strength)
                                com.keitan1130.airpad.core.system.KeyFeedback(context).pulse(it)
                        }
                        when (option) {
                            Option.Bar -> ToolbarOrder(prefs, model::applyPreferences)
                            Option.Scroll -> {
                                GestureSettings(model)
                                if (connection.active != null) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(painterResource(R.drawable.ic_pinch), null)
                                        Text(stringResource(R.string.zoom), Modifier.weight(1f).padding(horizontal = 8.dp))
                                        Switch(connection.zoom, onCheckedChange = {
                                            model.controller.configureGestures(it, connection.swipe)
                                        })
                                    }
                                    val names = listOf(R.string.off, R.string.history, R.string.tabs)
                                    var expanded by remember { mutableStateOf(false) }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(painterResource(R.drawable.ic_swipe), null)
                                        Text(stringResource(R.string.three_fingers), Modifier.weight(1f).padding(horizontal = 8.dp))
                                        Box {
                                            TextButton(onClick = { expanded = true }) {
                                                Text(stringResource(names[connection.swipe.ordinal]))
                                            }
                                            DropdownMenu(expanded, { expanded = false }) {
                                                SwipeBinding.entries.forEach { binding ->
                                                    DropdownMenuItem(
                                                        text = { Text(stringResource(names[binding.ordinal])) },
                                                        onClick = {
                                                            expanded = false
                                                            model.controller.configureGestures(connection.zoom, binding)
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                PracticePad(prefs, connection)
                            }
                            Option.Reconnect -> connection.active?.let { host ->
                                HostEditor(host) { name, favorite -> model.controller.rename(host, name, favorite) }
                            }
                            else -> Unit
                        }
                    }
                    Section(R.string.about)
                    Text("AirPad " + context.packageManager.getPackageInfo(context.packageName, 0).versionName)
                    Text(stringResource(connection.status))
                    Text(stringResource(R.string.reports) + "   " + model.controller.sentReports)
                    Text(stringResource(R.string.privacy), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = {
                        scope.launch {
                            license = withContext(Dispatchers.IO) {
                                context.assets.open("MaterialSymbols-LICENSE.txt").bufferedReader().use { it.readText() }
                            }
                        }
                    }) { Text("Material Symbols · Apache 2.0") }
                    Row {
                        TextButton(onClick = { save.launch("AirPad.json") }) { Text(stringResource(R.string.export_file)) }
                        TextButton(onClick = { load.launch(arrayOf("application/json", "text/plain")) }) {
                            Text(stringResource(R.string.import_file))
                        }
                    }
                    OutlinedButton(onClick = { reset = true }) { Text(stringResource(R.string.reset)) }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
        if (reset || pending != null) {
            fun cancel() { reset = false; pending = null }
            AlertDialog(
                onDismissRequest = ::cancel,
                title = { Text(stringResource(if (reset) R.string.confirm_reset else R.string.confirm_import)) },
                confirmButton = {
                    TextButton(onClick = { model.applyPreferences(pending ?: Preferences()); cancel() }) {
                        Text(stringResource(R.string.apply))
                    }
                },
                dismissButton = { TextButton(onClick = ::cancel) { Text(stringResource(R.string.cancel)) } }
            )
        }
        license?.let { text ->
            AlertDialog(onDismissRequest = { license = null },
                text = { Text(text, Modifier.verticalScroll(rememberScrollState())) },
                confirmButton = { TextButton(onClick = { license = null }) { Text(stringResource(R.string.back)) } })
        }
    }
}

@Composable
internal fun SpeedSlider(speed: Float, onChange: (Float) -> Unit) {
    val percent = PadSpeed.percent(speed)
    val label = stringResource(R.string.speed, percent)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(R.drawable.ic_speed), null)
        Slider(
            value = percent.toFloat(),
            onValueChange = { onChange(PadSpeed.normalize(it / 100f)) },
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                .semantics { contentDescription = label },
            valueRange = 10f..300f,
            steps = 28
        )
        Text("$percent%", maxLines = 1)
    }
}

@Composable
private fun Section(label: Int) {
    Text(stringResource(label), Modifier.padding(top = 16.dp, bottom = 4.dp),
        color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun Setting(option: Option, value: Int, change: (Int) -> Unit) {
    val label = stringResource(option.label)
    if (option.choices.isEmpty() && option.max > 1) {
        var draft by remember(value) { mutableFloatStateOf(value.toFloat()) }
        Text("$label   ${draft.roundToInt()}", Modifier.padding(top = 8.dp))
        Slider(value = draft, modifier = Modifier.semantics { contentDescription = label }, onValueChange = { draft = it },
            valueRange = option.min.toFloat()..option.max.toFloat(),
            steps = (option.max - option.min) / option.step - 1,
            onValueChangeFinished = { change(draft.roundToInt()) })
    } else {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f))
            if (option.choices.isEmpty()) {
                Switch(value == 1, onCheckedChange = { change(if (it) 1 else 0) })
            } else {
                var expanded by remember { mutableStateOf(false) }
                Box {
                    TextButton(onClick = { expanded = true }) { Text(stringResource(option.choices[value])) }
                    DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                        option.choices.forEachIndexed { index, name ->
                            DropdownMenuItem(text = { Text(stringResource(name)) },
                                onClick = { expanded = false; change(index) })
                        }
                    }
                }
            }
        }
    }
}
