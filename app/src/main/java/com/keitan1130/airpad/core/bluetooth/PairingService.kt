package com.keitan1130.airpad.core.bluetooth

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.keitan1130.airpad.MainActivity
import com.keitan1130.airpad.R

/** Keeps the existing HID registration alive while system pairing UI covers the activity. */
class PairingService : Service() {
    private val timer = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val channel = "pairing"
        val title = getString(R.string.pair_notice)
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(channel, title, NotificationManager.IMPORTANCE_LOW)
        )
        val open = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val notification = Notification.Builder(this, channel)
            .setSmallIcon(R.drawable.ic_bluetooth)
            .setContentTitle(title)
            .setContentText(getString(R.string.pair_step))
            .setContentIntent(PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE))
            .build()
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
            } else startForeground(1, notification)
        } catch (_: SecurityException) {
            stopSelf()
            return START_NOT_STICKY
        }
        timer.removeCallbacksAndMessages(null)
        timer.postDelayed({ stopSelf(startId) }, 150_000)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        timer.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
