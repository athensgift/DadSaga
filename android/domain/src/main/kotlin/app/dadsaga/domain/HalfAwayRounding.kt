package app.dadsaga.domain

import kotlin.math.abs
import kotlin.math.sign
import kotlin.math.truncate

/**
 * The nearest whole number, a half away from zero: Swift's `.rounded()`. Never `round`, which takes a half to the even
 * number, nor `roundToInt`, which takes it up.
 */
internal fun Double.roundedAwayFromZero(): Int {
    val whole = truncate(this)
    return (if (abs(this - whole) >= HALF) whole + sign else whole).toInt()
}

private const val HALF = 0.5
