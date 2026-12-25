package com.keitan1130.airpad.feature.remote

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.keitan1130.airpad.core.bluetooth.BluetoothController

class RemoteViewModel(app: Application) : AndroidViewModel(app) {
    val controller = BluetoothController(app)

    override fun onCleared() {
        controller.close()
    }
}
