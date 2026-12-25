package com.keitan1130.airpad

import android.Manifest.permission.BLUETOOTH_ADVERTISE
import android.Manifest.permission.BLUETOOTH_CONNECT
import android.bluetooth.BluetoothAdapter
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import androidx.core.net.toUri
import android.os.Build
import android.os.Bundle
import androidx.compose.foundation.layout.fillMaxSize
import android.content.pm.ActivityInfo
import android.view.MotionEvent
import android.view.WindowManager
import android.os.SystemClock
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.keitan1130.airpad.feature.settings.*
import kotlinx.coroutines.delay
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.keitan1130.airpad.feature.remote.RemoteScreen
import com.keitan1130.airpad.feature.remote.RemoteViewModel
import com.keitan1130.airpad.ui.theme.AirPadTheme

class MainActivity : ComponentActivity() {
    private val model by viewModels<RemoteViewModel>()
    private var adding by mutableStateOf(false)
    private var blocked by mutableStateOf(false)
    private val permissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val denied = results.filterValues { !it }.keys
        blocked = denied.any { !shouldShowRequestPermissionRationale(it) }
        adding = Build.VERSION.SDK_INT >= 31 && denied.isEmpty() && results[BLUETOOTH_ADVERTISE] == true
        model.controller.resume()
    }

    private val discovery = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { model.controller.discoveryResult(it.resultCode > 0) }

    private fun requestAccess(add: Boolean) {
        if (Build.VERSION.SDK_INT >= 31) {
            val needed = if (add) arrayOf(BLUETOOTH_CONNECT, BLUETOOTH_ADVERTISE)
                else arrayOf(BLUETOOTH_CONNECT)
            val missing = needed.filter { checkSelfPermission(it) != PERMISSION_GRANTED }
            if (missing.isNotEmpty()) {
                if (blocked && missing.none { shouldShowRequestPermissionRationale(it) }) {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri()))
                } else {
                    permissions.launch(missing.toTypedArray())
                }
                return
            }
        }
        blocked = false
        adding = add
        model.controller.resume()
    }

    private var lastInput = SystemClock.elapsedRealtime()
    private var pausedInput by mutableStateOf(false)
    private var swallowing = false

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        lastInput = SystemClock.elapsedRealtime()
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            swallowing = pausedInput
            pausedInput = false
        }
        return swallowing || super.dispatchTouchEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val connection by model.controller.connection.collectAsState()
            var sheet by rememberSaveable { mutableStateOf(false) }
            LaunchedEffect(adding, connection.registered, sheet) {
                if (!sheet) adding = false
                if (adding && connection.registered) {
                    adding = false
                    try {
                        model.controller.beginPairing()
                        discovery.launch(Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
                            .putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120))
                    } catch (_: SecurityException) {
                        model.controller.discoveryResult(false)
                        blocked = true
                    } catch (_: ActivityNotFoundException) {
                        model.controller.close(R.string.unsupported)
                    }
                }
            }
            LaunchedEffect(connection.incoming) {
                if (connection.incoming != null) sheet = true
            }
            val prefs by model.preferences.collectAsState()
            val active = connection.active != null
            LaunchedEffect(prefs[Option.Orientation]) {
                val direction = when (prefs[Option.Orientation]) {
                    1 -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    2 -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                    else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
                if (requestedOrientation != direction) requestedOrientation = direction
            }
            LaunchedEffect(prefs.on(Option.Fullscreen)) {
                val bars = WindowCompat.getInsetsController(window, window.decorView)
                bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (prefs.on(Option.Fullscreen)) bars.hide(WindowInsetsCompat.Type.systemBars())
                else bars.show(WindowInsetsCompat.Type.systemBars())
            }
            LaunchedEffect(prefs, active) {
                val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                if (active && prefs.on(Option.Awake)) window.addFlags(flag) else window.clearFlags(flag)
                lastInput = SystemClock.elapsedRealtime()
                pausedInput = false
                while (true) {
                    val seconds = (SystemClock.elapsedRealtime() - lastInput) / 1000
                    fun elapsed(option: Option, unit: Int = 1) =
                        active && prefs[option] > 0 && seconds >= prefs[option] * unit
                    val brightness = when {
                        elapsed(Option.Dim) -> .04f
                        prefs[Option.Brightness] == 0 -> -1f
                        else -> prefs[Option.Brightness] / 100f
                    }
                    if (window.attributes.screenBrightness != brightness) {
                        window.attributes = window.attributes.apply { screenBrightness = brightness }
                    }
                    if (elapsed(Option.Disconnect, 60)) {
                        model.controller.disconnect()
                        break
                    }
                    if (!pausedInput && elapsed(Option.Pause)) {
                        model.controller.release()
                        pausedInput = true
                    }
                    if (!active || listOf(Option.Dim, Option.Pause, Option.Disconnect).all { prefs[it] == 0 }) break
                    delay(500)
                }
            }
            CompositionLocalProvider(LocalPreferences provides prefs) {
                AirPadTheme {
                    RemoteScreen(model, connection, sheet, { sheet = it }, blocked, ::requestAccess) {
                        startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                    }
                    if (pausedInput) androidx.compose.material3.Surface(
                        modifier = androidx.compose.ui.Modifier.fillMaxSize()
                    ) {
                        androidx.compose.foundation.layout.Box(contentAlignment = androidx.compose.ui.Alignment.Center) {
                            androidx.compose.material3.Text(getString(R.string.resume_input))
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        model.controller.resume()
    }

    override fun onPause() {
        model.controller.pause()
        super.onPause()
    }
}
