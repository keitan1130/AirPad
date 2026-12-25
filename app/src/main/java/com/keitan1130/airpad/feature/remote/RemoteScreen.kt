@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.keitan1130.airpad.feature.remote

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.activity.compose.BackHandler
import androidx.compose.ui.platform.LocalConfiguration
import com.keitan1130.airpad.feature.settings.Option
import com.keitan1130.airpad.feature.settings.SettingsScreen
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
import com.keitan1130.airpad.feature.trackpad.PadSurface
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
    val prefs by model.preferences.collectAsState()
    val orientation = prefs[Option.Orientation]
    val portrait = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT
    var settings by rememberSaveable { mutableStateOf(false) }
    var hidden by rememberSaveable { mutableStateOf(false) }
    var wake by remember { mutableIntStateOf(0) }
    fun rotate(next: Int) {
        model.update(Option.Orientation, next)
        hidden = false
    }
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
    LaunchedEffect(connection.active?.id) {
        val actual = controller.connection.value.active?.id
        if (connection.active?.id == actual) model.useHost(actual)?.let { layout = it }
    }
    val pad = layout.pad
    val panel = layout.current
    var menu by remember { mutableStateOf(false) }
    val enabled = !sheet && !menu && !settings && connection.active != null
    LaunchedEffect(prefs.on(Option.Hide), enabled, locked, wake, panel, pad) {
        hidden = false
        if (prefs.on(Option.Hide) && enabled && !locked) {
            delay(5000)
            hidden = true
        }
    }

    fun select(item: Panel) {
        controller.release()
        layout = layout.select(item)
        model.savePanel(layout)
        menu = false
    }

    val bar: @Composable () -> Unit = {
        if (locked) {
            val hint = stringResource(R.string.unlock)
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_lock), hint,
                    Modifier.size(48.dp).combinedClickable(
                        onClick = {}, onLongClickLabel = hint,
                        onLongClick = { controller.release(); locked = false }
                    ).padding(12.dp))
            }
        } else {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val showRotation = maxWidth >= 192.dp
                val slots = ((maxWidth / 48.dp).toInt() - (if (showRotation) 4 else 3)).coerceIn(0, Panel.entries.size)
                val items = prefs.toolbar.take(slots).toMutableList()
                if (panel != null && panel in prefs.toolbar && panel !in items && items.isNotEmpty()) items[items.lastIndex] = panel
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    SymbolButton(
                        if (connection.active == null) R.drawable.ic_bluetooth else R.drawable.ic_bluetooth_connected,
                        R.string.connect, Modifier.size(48.dp),
                        detail = connection.active?.displayName ?: stringResource(connection.status)
                    ) { controller.release(); showSheet(true) }
                    SymbolButton(
                        if (pad) R.drawable.ic_touchpad_mouse else R.drawable.ic_touchpad_mouse_off,
                        R.string.pad, Modifier.size(48.dp), active = pad
                    ) { controller.release(); layout = layout.togglePad(); model.savePanel(layout) }
                    items.forEach { item ->
                        SymbolButton(item.icon, item.title, Modifier.size(48.dp),
                            active = panel == item) { select(item) }
                    }
                    if (showRotation) {
                        SymbolButton(
                            if (orientation == 0) R.drawable.ic_screen_rotation else R.drawable.ic_screen_lock_rotation,
                            if (orientation == 0) R.string.rotate else R.string.unrotate,
                            Modifier.size(48.dp), active = orientation != 0
                        ) { rotate(if (orientation != 0) 0 else if (portrait) 1 else 2) }
                    }
                    Box {
                        SymbolButton(R.drawable.ic_more_vert, R.string.menu, Modifier.size(48.dp)) { controller.release(); menu = true }
                        DropdownMenu(menu, { menu = false }, shape = RoundedCornerShape(24.dp)) {
                            Row(Modifier.padding(horizontal = 8.dp)) {
                                Panel.entries.forEach { item ->
                                    SymbolButton(item.icon, item.title, Modifier.size(48.dp),
                                        active = panel == item) { select(item) }
                                }
                            }
                            HorizontalDivider(Modifier.padding(8.dp))
                            Row(Modifier.padding(horizontal = 8.dp)) {
                                SymbolButton(R.drawable.ic_settings, R.string.settings, Modifier.size(48.dp)) {
                                    menu = false
                                    settings = true
                                }
                                listOf(R.drawable.ic_screen_rotation, R.drawable.ic_screen_lock_portrait,
                                    R.drawable.ic_screen_lock_landscape).forEachIndexed { index, icon ->
                                    SymbolButton(icon, Option.Orientation.choices[index], Modifier.size(48.dp),
                                        active = orientation == index) { menu = false; rotate(index) }
                                }
                            }
                            Row(Modifier.padding(horizontal = 8.dp)) {
                                SymbolButton(
                                    if (bottom) R.drawable.ic_keyboard_double_arrow_up else R.drawable.ic_keyboard_double_arrow_down,
                                    if (bottom) R.string.above else R.string.below, Modifier.size(48.dp)
                                ) { model.moveBar(); menu = false }
                                if (connection.active != null) {
                                    Spacer(Modifier.width(6.dp))
                                    SymbolButton(R.drawable.ic_lock, R.string.lock, Modifier.size(48.dp)) {
                                        menu = false; locked = true
                                    }
                                    SymbolButton(R.drawable.ic_pinch, R.string.zoom, Modifier.size(48.dp),
                                        active = connection.zoom) {
                                        controller.configurePad(connection.sensitivity, !connection.zoom)
                                    }
                                    val binding = when (connection.swipe) {
                                        SwipeBinding.OFF -> R.string.off
                                        SwipeBinding.HISTORY -> R.string.history
                                        SwipeBinding.TABS -> R.string.tabs
                                    }
                                    SymbolButton(R.drawable.ic_swipe, R.string.three_fingers, Modifier.size(48.dp),
                                        active = connection.swipe != SwipeBinding.OFF,
                                        detail = stringResource(binding)) {
                                        val options = SwipeBinding.entries
                                        controller.configurePad(connection.sensitivity, connection.zoom,
                                            options[(connection.swipe.ordinal + 1) % options.size])
                                    }
                                }
                            }
                            if (connection.active != null) {
                                var gain by remember(connection.active) { mutableFloatStateOf(connection.sensitivity) }
                                Row(Modifier.width(256.dp).padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Icon(painterResource(R.drawable.ic_speed),
                                        stringResource(R.string.speed, (gain * 100).roundToInt()))
                                    Slider(
                                        value = gain, onValueChange = { gain = it },
                                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                                        valueRange = .5f..3f, steps = 24,
                                        onValueChangeFinished = { controller.configurePad(gain, connection.zoom) }
                                    )
                                    Text("${(gain * 100).roundToInt()}%")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().padding(horizontal = 6.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)) {
            if (!bottom && !hidden) bar()
            OperationArea(Modifier.weight(1f).fillMaxWidth(), pad, panel, locked,
                release = controller::release,
                track = { size ->
                    PadSurface(
                        size, connection.active?.displayName,
                        if (enabled) Modifier.trackpad(connection.session, connection.sensitivity, connection.zoom, prefs) {
                            controller.pad(connection.session, it)
                        } else Modifier
                    ) { controller.release(); showSheet(true) }
                },
                content = { size ->
                    if (panel != null) key(panel, connection.session) {
                        InputPanel(size.testTag(panel.name), panel, enabled,
                            { controller.key(connection.session, it) },
                            { controller.media(connection.session, it) })
                    }
                }
            )
            if (bottom && !hidden) bar()
        }
    }

    if (hidden) {
        Box(Modifier.fillMaxSize().safeDrawingPadding(),
            contentAlignment = if (bottom) Alignment.BottomEnd else Alignment.TopEnd) {
            SymbolButton(R.drawable.ic_more_vert, R.string.menu, Modifier.size(48.dp)) {
                controller.release()
                hidden = false
                wake++
            }
        }
    }
    if (settings) SettingsScreen(model, connection) { settings = false }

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
                Icon(painterResource(R.drawable.ic_bluetooth), null,
                    Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
                Text(stringResource(connection.status), style = MaterialTheme.typography.titleLarge)
                if (connection.status == R.string.permission || blocked) {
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
                        Text(connection.active.displayName)
                    }
                    if (connection.active != null || connection.status in listOf(R.string.connecting, R.string.retrying)) {
                        OutlinedButton(onClick = controller::disconnect) {
                            Text(stringResource(R.string.disconnect))
                        }
                    } else {
                        Button(onClick = { request(true) }) {
                            Icon(painterResource(if (blocked) R.drawable.ic_settings else R.drawable.ic_add), null)
                            Text(stringResource(if (blocked) R.string.settings else R.string.add))
                        }
                        connection.hosts.forEach { host ->
                            OutlinedButton(onClick = {
                                controller.choose(host)
                                showSheet(false)
                            }, modifier = Modifier.fillMaxWidth()) {
                                Text(host.displayName.ifBlank { stringResource(R.string.unknown) } + " · " + host.id.takeLast(5))
                            }
                        }
                    }
                }
            }
        }
    }
}
