package app.dadsaga.designsystem

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** WCAG 2.2 contrast, from 0xRRGGBB values: `WCAG.swift`'s expressions, in the same order. */
object WCAG {
    /** AA for small text. */
    const val SMALL_TEXT = 4.5

    fun contrast(
        first: Int,
        second: Int,
    ): Double {
        val lighter = max(luminance(first), luminance(second))
        val darker = min(luminance(first), luminance(second))
        return (lighter + 0.05) / (darker + 0.05)
    }

    /**
     * [top] at [opacity] over [over]. Each channel rounds half away from zero, as Swift's `.rounded()`: `roundToInt`
     * rounds half up, which is the same for channels, never below 0; never `kotlin.math.round`, which rounds half to
     * even.
     */
    fun blend(
        top: Int,
        over: Int,
        opacity: Double,
    ): Int {
        val mixed = channels(top).zip(channels(over)).map { (a, b) -> (a * opacity + b * (1 - opacity)).roundToInt() }
        return mixed[0] shl 16 or (mixed[1] shl 8) or mixed[2]
    }

    private fun luminance(rgb: Int): Double {
        val linear =
            channels(rgb).map { value ->
                val srgb = value / 255
                if (srgb <= 0.039_28) srgb / 12.92 else ((srgb + 0.055) / 1.055).pow(2.4)
            }
        return 0.2126 * linear[0] + 0.7152 * linear[1] + 0.0722 * linear[2]
    }

    private fun channels(rgb: Int): List<Double> =
        listOf((rgb shr 16 and 0xFF).toDouble(), (rgb shr 8 and 0xFF).toDouble(), (rgb and 0xFF).toDouble())
}

/** A colour in a test's message, as the contract writes it. */
fun hex(rgb: Int): String = "#%06X".format(rgb)
