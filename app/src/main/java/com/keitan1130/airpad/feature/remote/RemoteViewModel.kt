package com.keitan1130.airpad.feature.remote

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.keitan1130.airpad.core.bluetooth.BluetoothController

class RemoteViewModel(app: Application) : AndroidViewModel(app) {
    val controller = BluetoothController(app)

    private val display = app.getSharedPreferences("display", 0)
    private val bottom = MutableStateFlow(display.getBoolean("bottom", false))
    val bottomBar = bottom.asStateFlow()

    fun moveBar() {
        controller.release()
        bottom.value = !bottom.value
        display.edit { putBoolean("bottom", bottom.value) }
    }

    override fun onCleared() {
        controller.close()
    }
}
