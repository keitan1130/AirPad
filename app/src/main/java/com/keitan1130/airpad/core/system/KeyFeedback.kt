package com.keitan1130.airpad.core.system

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

@Suppress("DEPRECATION")
class KeyFeedback(context: Context) {
    private val vibrator = if (Build.VERSION.SDK_INT >= 31)
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    else context.getSystemService(Vibrator::class.java)
    private val touch = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()

    fun pulse(percent: Int) {
        val device = vibrator ?: return
        if (!device.hasVibrator()) return
        val amplitude = if (device.hasAmplitudeControl()) (percent * 255 / 100).coerceIn(1, 255)
            else VibrationEffect.DEFAULT_AMPLITUDE
        device.vibrate(VibrationEffect.createOneShot(5L + percent / 6, amplitude), touch)
    }
}
