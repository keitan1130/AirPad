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
    ) { if (it.resultCode > 0) model.controller.pairing() }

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
                        discovery.launch(Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE))
                    } catch (_: SecurityException) {
                        blocked = true
                    } catch (_: ActivityNotFoundException) {
                        model.controller.close(R.string.unsupported)
                    }
                }
            }
            AirPadTheme {
                RemoteScreen(model, connection, sheet, { sheet = it }, blocked, ::requestAccess) {
                    startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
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
