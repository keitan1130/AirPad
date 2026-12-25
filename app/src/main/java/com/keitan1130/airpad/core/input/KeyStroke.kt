package com.keitan1130.airpad.core.input

data class KeyStroke(val usage: Int, val modifiers: Int = 0) {
    init {
        require(usage in 1..0xDF && modifiers in 0..255)
    }

    companion object {
        fun letter(char: Char, modifiers: Int = 0): KeyStroke {
            require(char in 'a'..'z')
            return KeyStroke(4 + (char - 'a'), modifiers)
        }

        fun digit(number: Int, keypad: Boolean): KeyStroke {
            require(number in 0..9)
            return KeyStroke((if (keypad) 89 else 30) + (number + 9) % 10)
        }
    }
}

enum class MediaKey(val usage: Int) {
    PREVIOUS(0xB6), PLAY_PAUSE(0xCD), NEXT(0xB5),
    QUIETER(0xEA), MUTE(0xE2), LOUDER(0xE9)
}
