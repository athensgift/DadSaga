package app.dadsaga.presentation.home

/**
 * How a skill's mark is drawn for how much the skill has grown (ADR-0059 §2), iOS's `SkillMarkLook`. Plain values, so
 * tests can read them.
 *
 * The symbol fills with the tint from its own bottom up, like liquid. It never changes size, and its circle stays the
 * same pale wash at every growth. The first card colours its foot clearly, each card after it raises the level a
 * little, and the level never reaches the top: nothing ever looks finished.
 */
class SkillMarkLook(
    growth: Double,
) {
    /** From 0 up to 1, held there. */
    val growth: Double = growth.coerceIn(0.0, 1.0)

    /**
     * How far up the symbol the colour stands, as a share of its height: nothing before the skill has grown, then
     * straight with the growth from the lowest level towards the highest.
     */
    val fillLevel: Double
        get() = if (growth == 0.0) 0.0 else LOWEST_LEVEL + (HIGHEST_LEVEL - LOWEST_LEVEL) * growth

    override fun equals(other: Any?): Boolean = other is SkillMarkLook && other.growth == growth

    override fun hashCode(): Int = growth.hashCode()

    override fun toString(): String = "SkillMarkLook(growth=$growth)"

    companion object {
        /** The symbol's share of the circle's side, the same at every growth: even its corners stay inside. */
        const val SYMBOL_SCALE = 0.56

        /** The level the first card starts from: less would colour only the tip of the heart. */
        const val LOWEST_LEVEL = 0.25

        /** The level the colour nears and never reaches. */
        const val HIGHEST_LEVEL = 0.85
    }
}
