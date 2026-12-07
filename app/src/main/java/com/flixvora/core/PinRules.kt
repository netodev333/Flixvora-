package com.flixvora.core

/**
 * The one place that knows how long a parental PIN may be.
 *
 * The setup screen accepted 4-6 digits while the unlock dialog stopped at 4, so a 5 or 6 digit
 * PIN could be created and never entered again. Both dialogs and the view model now ask these
 * rules instead of carrying their own copy of the numbers.
 */
object PinRules {
    const val MIN_LENGTH = 4
    const val MAX_LENGTH = 6

    /** Keeps only digits, never more than [MAX_LENGTH]: the cap has to match [isValid]. */
    fun normalize(input: String): String = input.filter(Char::isDigit).take(MAX_LENGTH)

    fun isValid(pin: String): Boolean = pin.length in MIN_LENGTH..MAX_LENGTH && pin.all { it.isDigit() }
}
