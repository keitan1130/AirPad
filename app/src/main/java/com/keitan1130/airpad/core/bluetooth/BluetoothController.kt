package com.keitan1130.airpad.core.bluetooth

import android.Manifest.permission.BLUETOOTH_CONNECT
import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.*
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.edit
import com.keitan1130.airpad.R
import com.keitan1130.airpad.core.input.PadAction
import com.keitan1130.airpad.core.input.PadSpeed
import com.keitan1130.airpad.core.input.KeyStroke
import com.keitan1130.airpad.core.input.SwipeBinding
import com.keitan1130.airpad.core.input.MediaKey
import com.keitan1130.airpad.core.hid.Hid
import com.keitan1130.airpad.core.hid.InputDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Host(val id: String, val name: String, val alias: String = "", val favorite: Boolean = false) {
    val displayName: String get() = alias.ifBlank { name }
}
data class Connection(
    val status: Int = R.string.permission,
    val incoming: String? = null,
    val hosts: List<Host> = emptyList(),
    val active: Host? = null,
    val registered: Boolean = false,
    val session: Long = 0,
    val sensitivity: Float = 1f,
    val zoom: Boolean = false,
    val swipe: SwipeBinding = SwipeBinding.OFF
)

// Controller entry points and platform callbacks are serialized on the main looper.
@SuppressLint("MissingPermission")
class BluetoothController(private val app: Application) {
    private val adapter = app.getSystemService(BluetoothManager::class.java)?.adapter
    private val prefs = app.getSharedPreferences("connection", 0)
    private val pairingIntent = android.content.Intent(app, PairingService::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val defaultSpeed get() = PadSpeed.normalize(prefs.getFloat("defaultSpeed", 1f))
    private val state = MutableStateFlow(Connection(sensitivity = defaultSpeed))
    val connection = state.asStateFlow()
    private var proxy: BluetoothHidDevice? = null
    private var listener: BluetoothProfile.ServiceListener? = null
    private var target: BluetoothDevice? = null
    private val policy = ReconnectPolicy(prefs.getString("selected", null))
    private val selected get() = policy.selected
    private var generation = 0
    private var foreground = false
    private var pending = false
    var sentReports = 0L
        private set
    var autoReconnect = true
    private var nextSession = 0L

    var onRelease: () -> Unit = {}
    private val input = InputDispatcher { id, data ->
        target?.let { device ->
            if (proxy?.sendReport(device, id, data) == true) {
                sentReports++
            } else {
                state.value = state.value.copy(status = R.string.failed)
            }
        }
    }

    private fun permitted() = Build.VERSION.SDK_INT < 31 ||
        app.checkSelfPermission(BLUETOOTH_CONNECT) == PERMISSION_GRANTED

    private inline fun guarded(block: () -> Unit) {
        try {
            if (permitted()) block() else close(R.string.permission)
        } catch (_: SecurityException) {
            close(R.string.permission)
        }
    }

    fun resume() {
        foreground = true
        guarded {
            when {
                adapter == null -> close(R.string.unsupported)
                !adapter.isEnabled -> close(R.string.disabled)
                listener == null -> register(adapter)
                state.value.registered -> {
                    refresh()
                    if (target == null && !pending && policy.canRetry()) reconnect()
                }
            }
        }
    }

    fun pause() {
        foreground = false
        release()
    }

    fun refresh() = guarded {
        if (adapter?.isEnabled != true) {
            close(if (adapter == null) R.string.unsupported else R.string.disabled)
        } else if (state.value.registered) {
            val hosts = adapter.bondedDevices.map {
                Host(it.address, it.name.orEmpty(), prefs.getString("alias.${it.address}", "").orEmpty(),
                    prefs.getBoolean("favorite.${it.address}", false))
            }.sortedWith(compareByDescending<Host> { it.favorite }.thenBy { it.displayName })
            val connected = if (target == null && selected == null)
                proxy?.connectedDevices?.firstOrNull()?.address else null
            val incoming = hosts.firstOrNull { it.id == connected }?.id
            val next = when {
                incoming != null -> R.string.incoming
                state.value.status == R.string.incoming -> R.string.ready
                else -> state.value.status
            }
            state.value = state.value.copy(hosts = hosts.sortedByDescending { it.id == incoming },
                incoming = incoming, status = next)
        }
    }

    fun rename(host: Host, alias: String, favorite: Boolean) {
        if (host.id != state.value.active?.id) return
        val updated = host.copy(alias = alias.trim().take(40), favorite = favorite)
        prefs.edit {
            putString("alias.${host.id}", updated.alias)
            putBoolean("favorite.${host.id}", favorite)
        }
        state.value = state.value.copy(active = updated)
        refresh()
    }

    private fun status(value: Int) {
        state.value = state.value.copy(status = value)
    }

    private fun register(bt: BluetoothAdapter) {
        val token = ++generation
        status(R.string.registering)
        val service = object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, service: BluetoothProfile) {
                if (token != generation) {
                    bt.closeProfileProxy(profile, service)
                    return
                }
                val hid = service as BluetoothHidDevice
                proxy = hid
                guarded {
                    val settings = BluetoothHidDeviceAppSdpSettings(
                        "AirPad", "Mouse and keyboard", "AirPad",
                        BluetoothHidDevice.SUBCLASS1_COMBO, Hid.descriptor
                    )
                    if (!hid.registerApp(settings, null, null, app.mainExecutor, callback(token))) {
                        close(R.string.register_failed)
                    }
                }
            }

            override fun onServiceDisconnected(profile: Int) {
                if (token == generation) close(R.string.failed)
            }
        }
        listener = service
        if (!bt.getProfileProxy(app, service, BluetoothProfile.HID_DEVICE)) {
            close(R.string.unsupported)
        } else {
            handler.postDelayed({
                if (token == generation && !state.value.registered) close(R.string.register_failed)
            }, 10000)
        }
    }

    private fun callback(token: Int) = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            if (token != generation) return
            if (!registered) {
                close(R.string.register_failed)
                return
            }
            state.value = Connection(R.string.ready, registered = true, sensitivity = defaultSpeed)
            refresh()
            reconnect()
        }

        override fun onConnectionStateChanged(device: BluetoothDevice, newState: Int) {
            if (token != generation || !state.value.registered) return
            refresh()
            if (device.address != selected) {
                if (newState == BluetoothProfile.STATE_CONNECTED && selected != null) {
                    guarded { proxy?.disconnect(device) }
                }
                return
            }
            when (newState) {
                BluetoothProfile.STATE_CONNECTING -> status(R.string.connecting)
                BluetoothProfile.STATE_CONNECTED -> activate(device)
                BluetoothProfile.STATE_DISCONNECTED -> {
                    onRelease()
                    target = null
                    input.reset()
                    state.value = state.value.copy(active = null, sensitivity = defaultSpeed)
                    if (!pending) retryLater()
                }
            }
        }

        override fun onGetReport(device: BluetoothDevice, type: Byte, id: Byte, bufferSize: Int) {
            if (token != generation || device != target) return
            guarded {
                if (type == BluetoothHidDevice.REPORT_TYPE_INPUT && id.toInt() in 1..3) {
                    proxy?.replyReport(device, type, id, Hid.neutral(id.toInt()))
                } else {
                    proxy?.reportError(device, BluetoothHidDevice.ERROR_RSP_INVALID_RPT_ID)
                }
            }
        }
    }

    private fun activate(device: BluetoothDevice) {
        if (target == device) return
        val host = state.value.hosts.find { it.id == device.address } ?: return
        handler.removeCallbacksAndMessages(null)
        pending = false
        policy.resetAttempts()
        target = device
        app.stopService(pairingIntent)
        state.value = state.value.copy(
            status = R.string.connected, active = host, incoming = null, session = ++nextSession,
            sensitivity = PadSpeed.normalize(prefs.getFloat("speed.${host.id}", defaultSpeed)),
            zoom = prefs.getBoolean("zoom.${host.id}", false),
            swipe = SwipeBinding.entries.getOrNull(prefs.getInt("swipe.${host.id}", 0)) ?: SwipeBinding.OFF
        )
        release()
    }

    fun choose(host: Host) {
        if (host !in state.value.hosts) return
        if (host.id == selected && target == null) {
            if (!pending) {
                policy.resetAttempts()
                reconnect(manual = true)
            }
            return
        }
        val incoming = state.value.incoming
        disconnect()
        guarded {
            if (incoming != null && incoming != host.id) adapter?.getRemoteDevice(incoming)?.let { proxy?.disconnect(it) }
        }
        policy.select(host.id)
        prefs.edit { putString("selected", selected) }
        reconnect(manual = true)
    }

    private fun reconnect(manual: Boolean = false) {
        if (!autoReconnect && !manual) return
        val address = selected ?: return
        val hid = proxy ?: return
        if (!foreground || !state.value.registered || target != null || pending) return
        guarded {
            val device = adapter?.bondedDevices?.find { it.address == address }
            if (device == null) {
                disconnect()
                return
            }
            // A PC may have initiated the link before the user selected it.
            if (hid.getConnectionState(device) == BluetoothProfile.STATE_CONNECTED) {
                activate(device)
                return
            }
            if (!policy.beginAttempt()) {
                status(R.string.failed)
                return
            }
            status(if (policy.attempts == 1) R.string.connecting else R.string.retrying)
            pending = true
            val accepted = hid.getConnectionState(device) == BluetoothProfile.STATE_CONNECTING || hid.connect(device)
            handler.postDelayed({
                pending = false
                if (target == null && selected == address) guarded {
                    if (hid.getConnectionState(device) == BluetoothProfile.STATE_CONNECTED) activate(device)
                    else retryLater()
                }
            }, if (accepted) 7000L else 750L)
        }
    }

    private fun retryLater() {
        if (!autoReconnect) {
            status(R.string.failed)
            return
        }
        if (!policy.canRetry() || !foreground) {
            status(R.string.failed)
            return
        }
        pending = true
        status(R.string.retrying)
        handler.postDelayed({
            pending = false
            reconnect()
        }, 1500)
    }

    fun disconnect() {
        val previous = selected
        policy.select(null)
        prefs.edit { remove("selected") }
        handler.removeCallbacksAndMessages(null)
        policy.resetAttempts()
        pending = false
        release()
        target = null
        if (state.value.registered) state.value = state.value.copy(active = null, status = R.string.ready, sensitivity = defaultSpeed)
        guarded {
            if (previous != null) adapter?.getRemoteDevice(previous)?.let { proxy?.disconnect(it) }
        }
    }

    fun beginPairing() {
        if (!state.value.registered || target != null) return
        disconnect()
        status(R.string.pair_step)
        try {
            app.startForegroundService(pairingIntent)
        } catch (_: IllegalStateException) {
            // Foreground-service launch restricted. Continue pairing with the activity visible.
        } catch (_: SecurityException) {
            if (!permitted()) close(R.string.permission)
        }
    }

    fun discoveryResult(visible: Boolean) {
        if (!visible) app.stopService(pairingIntent)
        if (target != null || !state.value.registered) return
        status(if (visible) R.string.pair_step else R.string.pair_cancel)
        refresh()
    }

    fun retry() {
        release()
        close(R.string.ready)
        resume()
    }

    fun setSpeed(hostId: String?, speed: Float) {
        if (state.value.active?.id != hostId) return
        val gain = PadSpeed.normalize(speed)
        prefs.edit { putFloat(if (hostId == null) "defaultSpeed" else "speed.$hostId", gain) }
        state.value = state.value.copy(sensitivity = gain)
    }

    fun configureGestures(zoom: Boolean, swipe: SwipeBinding) {
        val host = state.value.active ?: return
        prefs.edit {
            putBoolean("zoom.${host.id}", zoom)
            putInt("swipe.${host.id}", swipe.ordinal)
        }
        state.value = state.value.copy(zoom = zoom, swipe = swipe)
    }

    fun pad(session: Long, action: PadAction) {
        if (foreground && target != null && session == state.value.session) {
            guarded { input.pad(action, state.value.swipe) }
        }
    }

    fun key(session: Long, stroke: KeyStroke): Boolean {
        if (!foreground || target == null || session != state.value.session) return false
        val before = sentReports
        guarded { input.key(stroke) }
        return sentReports == before + 2
    }

    fun media(session: Long, key: MediaKey) {
        if (foreground && target != null && session == state.value.session) guarded { input.media(key) }
    }

    fun release() {
        onRelease()
        if (target != null) state.value = state.value.copy(session = ++nextSession)
        guarded { input.release() }
    }

    fun close(reason: Int = R.string.ready) {
        onRelease()
        generation++
        app.stopService(pairingIntent)
        handler.removeCallbacksAndMessages(null)
        pending = false
        policy.resetAttempts()
        input.reset()
        target = null
        listener = null
        val old = proxy
        proxy = null
        state.value = Connection(reason, sensitivity = defaultSpeed)
        if (old != null) {
            try {
                if (permitted()) old.unregisterApp()
            } catch (_: SecurityException) {
                status(R.string.permission)
            } finally {
                adapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, old)
            }
        }
    }
}
