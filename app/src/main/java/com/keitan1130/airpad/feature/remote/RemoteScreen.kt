@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.keitan1130.airpad.feature.remote

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.activity.compose.BackHandler
import com.keitan1130.airpad.core.input.SwipeBinding
import com.keitan1130.airpad.feature.trackpad.trackpad
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import kotlin.math.roundToInt
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.keitan1130.airpad.R
import com.keitan1130.airpad.core.bluetooth.Connection
import kotlinx.coroutines.delay

@Composable
fun RemoteScreen(
    model: RemoteViewModel,
    connection: Connection,
    sheet: Boolean,
    showSheet: (Boolean) -> Unit,
    blocked: Boolean,
    request: (Boolean) -> Unit,
    bluetoothSettings: () -> Unit
) {
    val controller = model.controller
    val bottom by model.bottomBar.collectAsState()
    var locked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(connection.active) {
        if (connection.active == null) locked = false
    }
    BackHandler(enabled = locked) { controller.release() }
    var layout by rememberSaveable(stateSaver = androidx.compose.runtime.saveable.listSaver(
        save = { listOf(it.pad, it.current?.name.orEmpty(), it.last.name) },
        restore = { PanelState(it[0] as Boolean, (it[1] as String).takeIf(String::isNotEmpty)?.let(Panel::valueOf),
            Panel.valueOf(it[2] as String)) }
    )) { mutableStateOf(PanelState()) }
    val pad = layout.pad
    val panel = layout.current
    var menu by remember { mutableStateOf(false) }
    val enabled = !sheet && !menu && connection.active != null

    val bar: @Composable () -> Unit = bar@{
        if (locked) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val hint = stringResource(R.string.unlock)
                Icon(
                    painterResource(R.drawable.ic_lock), hint,
                    Modifier.size(48.dp).combinedClickable(
                        onClick = {}, onLongClickLabel = hint,
                        onLongClick = { controller.release(); locked = false }
                    ).padding(12.dp)
                )
                Text(hint, style = MaterialTheme.typography.labelLarge)
            }
            return@bar
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Tool(R.drawable.ic_bluetooth, R.string.connect, connection.active != null) {
                controller.release()
                showSheet(true)
            }
            Text(
                connection.active?.name?.ifBlank { null } ?: stringResource(connection.status),
                Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge
            )
            Tool(R.drawable.ic_touchpad_mouse, R.string.pad, pad) {
                controller.release()
                layout = layout.togglePad()
            }
            Tool(R.drawable.ic_keyboard, R.string.keyboard, panel == Panel.KEYBOARD) {
                controller.release()
                layout = layout.select(Panel.KEYBOARD)
            }
            Box {
                Tool(R.drawable.ic_more_vert, R.string.menu, menu) {
                    controller.release()
                    menu = true
                }
                DropdownMenu(menu, { menu = false }) {
                    Panel.entries.forEach { item ->
                        DropdownMenuItem(
                            text = { Text(stringResource(item.title)) },
                            onClick = { layout = layout.select(item); menu = false }
                        )
                    }
                    if (connection.active != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.lock)) },
                            onClick = { menu = false; locked = true }
                        )
                        var gain by remember(connection.active) { mutableFloatStateOf(connection.sensitivity) }
                        Column(Modifier.width(232.dp).padding(horizontal = 16.dp)) {
                            Text(stringResource(R.string.speed, (gain * 100).roundToInt()))
                            Slider(
                                value = gain, onValueChange = { gain = it },
                                valueRange = .5f..3f, steps = 24,
                                onValueChangeFinished = { controller.configurePad(gain, connection.zoom) }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.zoom)) },
                            trailingIcon = { Switch(checked = connection.zoom, onCheckedChange = null) },
                            onClick = { controller.configurePad(gain, !connection.zoom) }
                        )
                        val binding = when (connection.swipe) {
                            SwipeBinding.OFF -> R.string.off
                            SwipeBinding.HISTORY -> R.string.history
                            SwipeBinding.TABS -> R.string.tabs
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.swipe, stringResource(binding))) },
                            onClick = {
                                val options = SwipeBinding.entries
                                controller.configurePad(gain, connection.zoom,
                                    options[(connection.swipe.ordinal + 1) % options.size])
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(if (bottom) R.string.above else R.string.below)) },
                        onClick = { model.moveBar(); menu = false }
                    )
                }
            }
        }
    }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().padding(8.dp)) {
            if (!bottom) bar()
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val track: @Composable (Modifier) -> Unit = { modifier ->
                    Box(
                        modifier.testTag("trackpad").background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(28.dp))
                            .then(
                                if (enabled) Modifier.trackpad(
                                    connection.session, connection.sensitivity, connection.zoom
                                ) { controller.pad(connection.session, it) }
                                else Modifier
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (enabled) Text(stringResource(R.string.hint))
                        else FilledTonalButton(onClick = { showSheet(true) }) {
                            Text(stringResource(R.string.connect))
                        }
                    }
                }
                val content: @Composable (Modifier) -> Unit = { size ->
                    if (panel != null) key(panel, connection.session) {
                        InputPanel(size.testTag(panel.name), panel, enabled,
                            { controller.key(connection.session, it) },
                            { controller.media(connection.session, it) })
                    }
                }
                if (maxWidth > maxHeight) {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (pad) track(Modifier.weight(1f).fillMaxHeight())
                        content(Modifier.weight(1f).fillMaxHeight())
                    }
                } else {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (pad) track(Modifier.weight(1f).fillMaxWidth())
                        content(Modifier.weight(1f).fillMaxWidth())
                    }
                }
            }
            if (bottom) bar()
        }
    }

    if (sheet) {
        LaunchedEffect(connection.registered) {
            while (connection.registered) {
                controller.refresh()
                delay(1500)
            }
        }
        ModalBottomSheet(onDismissRequest = { showSheet(false) }) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(stringResource(connection.status), style = MaterialTheme.typography.titleLarge)
                if (connection.status == R.string.permission || blocked || connection.status == R.string.ready) {
                    Text(stringResource(R.string.explain))
                }
                when (connection.status) {
                    R.string.permission -> Button(onClick = { request(false) }) {
                        Text(stringResource(if (blocked) R.string.settings else R.string.allow))
                    }
                    R.string.disabled -> Button(onClick = bluetoothSettings) {
                        Text(stringResource(R.string.settings))
                    }
                    R.string.failed, R.string.unsupported -> Button(onClick = controller::retry) {
                        Text(stringResource(R.string.retry))
                    }
                }
                if (connection.registered) {
                    if (connection.active != null) {
                        Text(connection.active.name)
                    }
                    if (connection.active != null || connection.status in listOf(R.string.connecting, R.string.retrying)) {
                        OutlinedButton(onClick = controller::disconnect) {
                            Text(stringResource(R.string.disconnect))
                        }
                    } else {
                        Button(onClick = { request(true) }) {
                            Text(stringResource(if (blocked) R.string.settings else R.string.add))
                        }
                        connection.hosts.forEach { host ->
                            OutlinedButton(onClick = {
                                controller.choose(host)
                                showSheet(false)
                            }, modifier = Modifier.fillMaxWidth()) {
                                Text(host.name.ifBlank { stringResource(R.string.unknown) } + " · " + host.id.takeLast(5))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Tool(icon: Int, label: Int, selected: Boolean, onClick: () -> Unit) {
    val name = stringResource(label)
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(name) } },
        state = rememberTooltipState()
    ) {
        FilledTonalIconToggleButton(
            checked = selected, onCheckedChange = { onClick() }, modifier = Modifier.size(48.dp)
        ) {
            Icon(painterResource(icon), name)
        }
    }
}
