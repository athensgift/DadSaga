package app.dadsaga.domain

/**
 * How fast one skill's mark on home grows (ADR-0059 §2): the skill XP at which it is half grown. Content, from
 * `skills.json`, never code (ADR-0005). A value that has shipped may only go down (ADR-0048 §5).
 */
data class SkillCurve(
    val skill: Skill,
    /** Above 0. */
    val halfGrownXP: Int,
)
