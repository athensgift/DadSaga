package app.dadsaga.heroart

/**
 * Time-driven idle animation values. The poses are the description's inputs; the clock that makes them is the
 * animation's (2.4c), and isn't recorded (ADR-0093 §4).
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
    }
}
