package app.dadsaga.presentation.film.rendering

import app.dadsaga.designsystem.DSFilmInk
import kotlin.math.pow

/**
 * The scrim's alpha under a card's words, chosen for `Canvas`, which blends in encoded sRGB values, where iOS's film
 * blends the same scrim in linear light (ADR-0118 §7, ADR-0122 §4). iOS's 0.84 drawn as it is would be far darker here.
 * So each alpha is the one that gives, over a white photo, the colour iOS gives: `1 − encode(1 − 0.84 · t)`, t from 0
 * at the top of the fade to 1 under the words. Over a darker photo it is a little lighter than iOS's, never darker.
 */
internal object ScrimRamp {
    /** The stops of the fade: enough that the steps between them can't be seen. */
    const val STOPS = 8

    /** The alpha at [t] of the way from the fade's top (0) to the solid scrim (1). */
    fun alphaAt(
        t: Double,
        scrimOpacity: Double = DSFilmInk.scrimOpacity,
    ): Double = 1 - encode(1 - scrimOpacity * t.coerceIn(0.0, 1.0))

    /** The fade's alphas at [STOPS] evenly spaced points, top to bottom. */
    fun alphas(scrimOpacity: Double = DSFilmInk.scrimOpacity): List<Double> =
        (0 until STOPS).map { alphaAt(it / (STOPS - 1).toDouble(), scrimOpacity) }

    /** The sRGB transfer function: a linear-light value as its encoded one. */
    fun encode(linear: Double): Double =
        if (linear <= LINEAR_KNEE) {
            linear * LINEAR_SLOPE
        } else {
            SCALE * linear.pow(1 / GAMMA) - OFFSET
        }

    /** The sRGB transfer function's inverse. */
    fun decode(encoded: Double): Double =
        if (encoded <= ENCODED_KNEE) {
            encoded / LINEAR_SLOPE
        } else {
            ((encoded + OFFSET) / SCALE).pow(GAMMA)
        }

    private const val LINEAR_KNEE = 0.0031308
    private const val ENCODED_KNEE = 0.04045
    private const val LINEAR_SLOPE = 12.92
    private const val SCALE = 1.055
    private const val OFFSET = 0.055
    private const val GAMMA = 2.4
}
