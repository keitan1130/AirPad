package com.keitan1130.airpad

import com.keitan1130.airpad.core.bluetooth.ReconnectPolicy
import org.junit.Assert.*
import org.junit.Test

class ReconnectPolicyTest {
    @Test fun previousHostGetsThreeAttemptsPerSession() {
        val policy = ReconnectPolicy("PC")
        repeat(3) { assertTrue(policy.beginAttempt()) }
        assertFalse(policy.beginAttempt())
        policy.resetAttempts()
        assertTrue(policy.beginAttempt())
    }

    @Test fun manualDisconnectStopsRetriesEvenAfterResume() {
        val policy = ReconnectPolicy("PC")
        policy.select(null)
        policy.resetAttempts()
        assertFalse(policy.beginAttempt())
        policy.select("Laptop")
        assertEquals("Laptop", policy.selected)
        assertTrue(policy.beginAttempt())
    }
}
