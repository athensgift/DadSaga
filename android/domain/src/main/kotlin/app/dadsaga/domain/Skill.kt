package app.dadsaga.domain

/**
 * The four sides of what the dad does. Flavour ("your patience grew") and the name of a gear slot: a skill unlocks
 * nothing (ADR-0055 §1).
 *
 * The order is the Swift core's: a check that names the first missing skill follows it.
 */
enum class Skill(
    /** The word the content and the contract use. Exact: `Care` is not a skill. */
    val rawValue: String,
) {
    CARE("care"),
    PLAY("play"),
    PATIENCE("patience"),

    /** The dad's own wellbeing. Research shows this is the most under-served need. */
    RESILIENCE("resilience"),
    ;

    companion object {
        fun of(rawValue: String): Skill? = entries.firstOrNull { it.rawValue == rawValue }
    }
}
