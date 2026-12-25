package com.keitan1130.airpad.core.input

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive

data class MacroStep(val key: KeyStroke, val waitMs: Int) {
    init { require(waitMs in 0..10000) }
}

data class Macro(val id: String, val name: String, val icon: Int, val steps: List<MacroStep>) {
    init {
        require(id.isNotBlank() && name.isNotBlank() && name.length <= 32)
        require(icon in 0..5 && steps.size in 1..32)
    }

    suspend fun run(send: (KeyStroke) -> Boolean) {
        for (step in steps) {
            currentCoroutineContext().ensureActive()
            if (!send(step.key)) return
            delay(step.waitMs.toLong())
        }
    }
}
