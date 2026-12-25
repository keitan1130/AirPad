package com.keitan1130.airpad.feature.remote

import android.app.Application
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import com.keitan1130.airpad.feature.macro.MacroStore
import com.keitan1130.airpad.core.input.*
import com.keitan1130.airpad.feature.settings.Option
import com.keitan1130.airpad.feature.settings.Preferences
import androidx.lifecycle.AndroidViewModel
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.keitan1130.airpad.core.bluetooth.BluetoothController

class RemoteViewModel(app: Application) : AndroidViewModel(app) {
    val controller = BluetoothController(app)

    private val display = app.getSharedPreferences("display", 0)
    private val assignments = MutableStateFlow(Gesture.entries.associateWith {
        display.getString("gesture.$it", "").orEmpty()
    })
    val bindings = assignments.asStateFlow()

    fun assign(gesture: Gesture, id: String) {
        display.edit { putString("gesture.$gesture", id) }
        assignments.value = assignments.value + (gesture to id)
    }

    fun gesture(session: Long, gesture: Gesture): Boolean {
        val id = assignments.value[gesture].orEmpty()
        if (id.isEmpty()) return false
        val mouse = Button.entries.find { it.name == id }
        val media = MediaKey.entries.find { it.name == id }
        when {
            mouse != null -> controller.pad(session, PadAction.Click(mouse))
            media != null -> controller.media(session, media)
            else -> macros.value.find { it.id == id }?.let { play(session, it) }
        }
        return true
    }

    private val store = MacroStore(app)
    val macros = store.items
    private val playing = MutableStateFlow<String?>(null)
    val running = playing.asStateFlow()
    private var job: Job? = null

    fun save(item: Macro) {
        val items = macros.value.toMutableList()
        val index = items.indexOfFirst { it.id == item.id }
        if (index < 0) items.add(item) else items[index] = item
        store.save(items)
    }

    fun remove(item: Macro) {
        assignments.value.filterValues { it == item.id }.keys.forEach { assign(it, "") }
        store.save(macros.value - item)
    }

    fun play(session: Long, item: Macro) {
        if (playing.value != null) return
        playing.value = item.id
        job = viewModelScope.launch {
            try {
                item.run { controller.key(session, it) }
            } finally {
                playing.value = null
            }
        }
    }

    private val hostOptions = setOf(Option.Layout, Option.Os, Option.Orientation)
    private var hostId: String? = null
    private fun preferenceKey(option: Option): String {
        val id = hostId ?: return option.name
        return if (option in hostOptions) "$id.${option.name}" else option.name
    }

    private fun read() = Preferences(Option.entries.associateWith { option ->
        val fallback = if (option == Option.Bar && display.getBoolean("bottom", false)) 1 else option.initial
        display.getInt(preferenceKey(option), display.getInt(option.name, fallback)).takeIf(option::valid) ?: fallback
    }, Preferences.panels(display.getString("toolbar", null)))
    private val state = MutableStateFlow(read())

    fun useHost(id: String?): PanelState? {
        if (hostId == id) return null
        hostId = id
        state.value = read()
        if (id == null) return null
        val name = display.getString("$id.panel", null) ?: return null
        val current = Panel.entries.find { it.name == name }
        val last = Panel.entries.find { it.name == display.getString("$id.last", null) } ?: Panel.NUMPAD
        return PanelState(current == null || display.getBoolean("$id.pad", true), current, last)
    }

    fun savePanel(layout: PanelState) {
        val id = hostId ?: return
        display.edit {
            putString("$id.panel", layout.current?.name.orEmpty())
            putString("$id.last", layout.last.name)
            putBoolean("$id.pad", layout.pad)
        }
    }

    val preferences = state.asStateFlow()
    private val bottom = MutableStateFlow(state.value.on(Option.Bar))
    val bottomBar = bottom.asStateFlow()

    init {
        controller.onRelease = { job?.cancel() }
        controller.autoReconnect = state.value.on(Option.Reconnect)
    }

    fun update(option: Option, value: Int) {
        require(option.valid(value))
        applyPreferences(state.value.copy(values = state.value.values + (option to value)))
    }

    fun applyPreferences(value: Preferences) {
        if (state.value[Option.Orientation] != value[Option.Orientation]) controller.release()
        display.edit {
            putString("toolbar", value.toolbar.joinToString(",") { it.name })
            for (option in Option.entries) putInt(preferenceKey(option), value[option])
        }
        bottom.value = value.on(Option.Bar)
        controller.autoReconnect = value.on(Option.Reconnect)
        state.value = value
    }

    fun moveBar() {
        controller.release()
        update(Option.Bar, 1 - state.value[Option.Bar])
    }

    override fun onCleared() {
        controller.close()
    }
}
