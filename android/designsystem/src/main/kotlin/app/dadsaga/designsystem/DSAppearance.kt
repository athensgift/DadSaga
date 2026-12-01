package app.dadsaga.designsystem

import kotlin.math.roundToInt

/** What every colour depends on: light or dark, and whether the system's contrast is raised (ADR-0092 §3). */
data class DSAppearance(
    val isDark: Boolean,
    val isIncreasedContrast: Boolean,
) {
    companion object {
        /** The four appearances, for the tests and the showcase. */
        val all: List<DSAppearance> =
            listOf(false, true).flatMap { dark -> listOf(false, true).map { DSAppearance(dark, it) } }
    }
}

/** This pair's value in [appearance], as 0xRRGGBB. */
fun ColorPair.resolve(appearance: DSAppearance): Int = if (appearance.isDark) dark else light

/** Secondary text: its Increase Contrast value while the system's contrast is raised (ADR-0086 §5). */
internal fun secondaryText(appearance: DSAppearance): Int =
    (if (appearance.isIncreasedContrast) DSText.secondaryIncreased else DSText.secondary).resolve(appearance)

/**
 * [top] at [opacity] over [over], both 0xRRGGBB. Each channel rounds half away from zero, as Swift's `.rounded()`:
 * `roundToInt` rounds half up, the same for channels, never below 0; never `kotlin.math.round`, which rounds half to
 * even (ADR-0086 §4).
 */
internal fun blend(
    top: Int,
    over: Int,
    opacity: Double,
): Int {
    val mixed = channels(top).zip(channels(over)).map { (a, b) -> (a * opacity + b * (1 - opacity)).roundToInt() }
    return mixed[0] shl RED_SHIFT or (mixed[1] shl GREEN_SHIFT) or mixed[2]
}

/** [tint] washed over the surface ground at `DSTint.washOpacity`: the containers' colour (ADR-0092 §3). */
internal fun wash(
    tint: ColorPair,
    appearance: DSAppearance,
): Int = blend(tint.resolve(appearance), DSGround.surface.resolve(appearance), DSTint.washOpacity)

private const val RED_SHIFT = 16
private const val GREEN_SHIFT = 8
private const val CHANNEL = 0xFF

private fun channels(rgb: Int): List<Double> =
    listOf(rgb shr RED_SHIFT and CHANNEL, rgb shr GREEN_SHIFT and CHANNEL, rgb and CHANNEL).map { it.toDouble() }
