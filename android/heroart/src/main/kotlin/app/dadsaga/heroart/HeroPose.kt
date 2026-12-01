package app.dadsaga.heroart

import kotlin.math.sin

/**
 * Time-driven idle animation values. The poses are the description's inputs; the clock that makes them is the
 * avatar's (ADR-0095 §2), and isn't recorded (ADR-0093 §4).
 */
internal data class HeroPose(
    val bob: Double = 0.0,
    val breath: Double = 1.0,
    val eyeScale: Double = 1.0,
    /** Horizontal pupil offset: the hero glances left and right. */
    val look: Double = 0.0,
    val sway: Double = 0.0,
    val glow: Double = 0.5,
    /** 0...1, repeating: Strong Dad's dumbbell lift. */
    val pump: Double = 0.0,
) {
    companion object {
        val REST = HeroPose()

        /** iOS's `HeroPose(time:)`: the same formulas in the same order. */
        @Suppress("MagicNumber") // iOS's waves, verbatim; HeroPoseTests checks each.
        fun at(seconds: Double): HeroPose =
            HeroPose(
                bob = sin(seconds * 2.2) * 2.5,
                breath = 1 + sin(seconds * 2.2) * 0.02,
                // Kotlin's `%` truncates, as Swift's `truncatingRemainder`.
                eyeScale = if (seconds % BLINK_EVERY < BLINK_FOR) 0.1 else 1.0,
                look = sin(seconds * 0.7) * 1.2,
                sway = sin(seconds * 1.6) * 4,
                glow = 0.5 + 0.5 * sin(seconds * 3),
                pump = 0.5 + 0.5 * sin(seconds * 2.4),
            )

        private const val BLINK_EVERY = 3.6
        private const val BLINK_FOR = 0.14
    }
}
