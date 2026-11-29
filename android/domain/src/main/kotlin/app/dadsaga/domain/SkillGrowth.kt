package app.dadsaga.domain

/**
 * How much one of the dad's skills has grown, from the XP his entries give it now (ADR-0059 §2). Pure.
 *
 * It is `xp / (xp + halfGrownXP)`: 0 before any card of the skill, half at `halfGrownXP`, three quarters at three
 * times that, and never 1. Nothing fills up and there is nothing to reach. It follows the entries, so an undo or a
 * deletion takes back what its card gave; a first has no skill and grows none.
 */
@ConsistentCopyVisibility
data class SkillGrowth private constructor(
    val skill: Skill,
    /** From 0 up to, never reaching, 1. */
    val value: Double,
) {
    companion object {
        /**
         * A skill without a curve doesn't grow: the validator makes sure the content has one for each. One IEEE
         * division of two doubles, as Swift's; the sum is a `Long`, as Swift's `Int` is 64-bit, so two large XP
         * values don't wrap to a negative denominator.
         */
        fun of(
            skill: Skill,
            xp: Int,
            curve: SkillCurve?,
        ): SkillGrowth {
            if (curve == null || curve.halfGrownXP <= 0 || xp <= 0) return SkillGrowth(skill, 0.0)
            return SkillGrowth(skill, xp.toDouble() / (xp.toLong() + curve.halfGrownXP).toDouble())
        }

        /** The four skills, always in [Skill.entries] order, never sorted by size. */
        fun all(
            progress: DadProgress,
            catalog: ContentCatalog,
        ): List<SkillGrowth> = Skill.entries.map { of(it, progress.skillXP[it] ?: 0, catalog.curve(it)) }
    }
}
