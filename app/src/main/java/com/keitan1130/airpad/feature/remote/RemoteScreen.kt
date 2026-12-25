@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.keitan1130.airpad.feature.remote

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.activity.compose.BackHandler
import androidx.compose.ui.platform.LocalConfiguration
import com.keitan1130.airpad.feature.settings.Option
import com.keitan1130.airpad.feature.settings.SettingsScreen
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.keitan1130.airpad.feature.trackpad.PadSurface
import androidx.compose.ui.unit.dp
import com.keitan1130.airpad.R
import com.keitan1130.airpad.core.bluetooth.Connection
import kotlinx.coroutines.delay
import com.keitan1130.airpad.feature.macro.MacroPanel
import com.keitan1130.airpad.feature.macro.MacroEditor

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
    val running by model.running.collectAsState()
    var editor by remember { mutableStateOf(false) }
    val enabled = !editor && !sheet && !menu && !settings && connection.active != null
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
        if (running != null) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                SymbolButton(R.drawable.ic_stop, R.string.macro_stop, Modifier.size(48.dp),
                    accent = true, onClick = controller::release)
            }
        } else if (locked) {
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
                        DropdownMenu(menu, { menu = false }, modifier = Modifier.width(268.dp), shape = RoundedCornerShape(24.dp)) {
                            val overflow = Panel.entries.filterNot { it in items }
                            if (overflow.isNotEmpty()) {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly) {
                                    overflow.forEach { item ->
                                        SymbolButton(item.icon, item.title, Modifier.size(48.dp),
                                            active = panel == item) { select(item) }
                                    }
                                }
                                HorizontalDivider(Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                            }
                            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly) {
                                SymbolButton(R.drawable.ic_settings, R.string.settings, Modifier.size(48.dp)) {
                                    menu = false
                                    settings = true
                                }
                                val toLandscape = orientation == 1 || (orientation == 0 && portrait)
                                val next = if (toLandscape) 2 else 1
                                SymbolButton(
                                    if (toLandscape) R.drawable.ic_screen_lock_landscape else R.drawable.ic_screen_lock_portrait,
                                    Option.Orientation.choices[next], Modifier.size(48.dp)
                                ) { menu = false; rotate(next) }
                                SymbolButton(
                                    if (bottom) R.drawable.ic_keyboard_double_arrow_up else R.drawable.ic_keyboard_double_arrow_down,
                                    if (bottom) R.string.above else R.string.below, Modifier.size(48.dp)
                                ) { model.moveBar(); menu = false }
                                if (connection.active != null) {
                                    SymbolButton(R.drawable.ic_lock, R.string.lock, Modifier.size(48.dp)) {
                                        menu = false; locked = true
                                    }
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
            if (!bottom && (!hidden || running != null)) bar()
            OperationArea(Modifier.weight(1f).fillMaxWidth(), pad, panel, locked,
                release = controller::release,
                track = { size ->
                    PadSurface(
                        size, connection.active?.displayName,
                        if (enabled) Modifier.trackpad(connection.session, connection.sensitivity, connection.zoom, prefs,
                            binding = { model.gesture(connection.session, it) }) {
                            controller.pad(connection.session, it)
                        } else Modifier
                    ) { controller.release(); showSheet(true) }
                },
                content = { size ->
                    if (panel != null) key(panel, connection.session) {
                        val presets: @Composable (Modifier) -> Unit = { modifier ->
                            InputPanel(modifier, panel, enabled && running == null,
                                { controller.key(connection.session, it) },
                                { controller.media(connection.session, it) })
                        }
                        if (panel == Panel.MACRO) {
                            MacroPanel(size.testTag(panel.name), model, connection.session,
                                enabled && running == null, locked,
                                { controller.release(); editor = true }, presets)
                        } else presets(size.testTag(panel.name))
                    }
                }
            )
            if (bottom && (!hidden || running != null)) bar()
        }
    }

    if (editor) MacroEditor(model) { editor = false }
    if (hidden && running == null) {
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
                    R.string.failed, R.string.unsupported, R.string.register_failed -> Button(onClick = controller::retry) {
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
                                if (host.id == connection.incoming) Icon(painterResource(R.drawable.ic_bluetooth_connected), null)
                                Text(host.displayName.ifBlank { stringResource(R.string.unknown) } + " · " + host.id.takeLast(5))
                            }
                        }
                    }
                }
            }
        }
    }
}
