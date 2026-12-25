package com.keitan1130.airpad.core.bluetooth

class ReconnectPolicy(initial: String?) {
    var selected = initial
        private set
    var attempts = 0
        private set

    fun select(id: String?) {
        selected = id
        resetAttempts()
    }

    fun resetAttempts() {
        attempts = 0
    }

    fun canRetry() = selected != null && attempts < 3

    fun beginAttempt(): Boolean {
        if (!canRetry()) return false
        attempts++
        return true
    }
}
