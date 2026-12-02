package app.dadsaga.presentation.shared

import app.dadsaga.domain.ChildAge
import app.dadsaga.heroart.ChildStage

/** How a child is drawn beside the dad, iOS's `CompanionStage` (ADR-0097 §3). */
enum class CompanionStage(
    /** The figure drawn; `null` on the way, which is a mark, not a child (ADR-0053 §2). */
    val childStage: ChildStage?,
) {
    ON_THE_WAY(null),
    BABY(ChildStage.BABY),
    TODDLER(ChildStage.TODDLER),
    PRESCHOOLER(ChildStage.PRESCHOOLER),
    KID(ChildStage.KID),
    ;

    companion object {
        private const val TODDLER_FROM = 12
        private const val PRESCHOOLER_FROM = 36
        private const val KID_FROM = 72

        /** Before birth on the way, 0–11 months a baby, 1–2 years a toddler, 3–5 years a preschooler, 6+ a kid. */
        fun of(age: ChildAge): CompanionStage {
            val months = age.months ?: return ON_THE_WAY
            return when {
                months < TODDLER_FROM -> BABY
                months < PRESCHOOLER_FROM -> TODDLER
                months < KID_FROM -> PRESCHOOLER
                else -> KID
            }
        }
    }
}
