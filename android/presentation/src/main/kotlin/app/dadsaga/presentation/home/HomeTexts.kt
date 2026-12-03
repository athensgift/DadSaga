package app.dadsaga.presentation.home

import app.dadsaga.domain.BossFight
import app.dadsaga.domain.ChildAge
import app.dadsaga.domain.Skill
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.shared.bilingual

/** Home's text, iOS's `HomeStrings`: which `Strings` member, with which argument (ADR-0098 §5). */
object HomeTexts {
    private const val MONTHS_AS_MONTHS = 24
    private const val MONTHS_A_YEAR = 12

    /** "on the way" before the birth (ADR-0053 §2), then "newborn", months up to two years, then years. */
    fun age(age: ChildAge): LocalizedText {
        val months = age.months ?: return Strings.onTheWay
        return when {
            months == 0 -> Strings.newborn
            months < MONTHS_AS_MONTHS -> Strings.monthsOld(months)
            else -> Strings.yearsOld(months / MONTHS_A_YEAR)
        }
    }

    /** A boss recorded: defeated, unless it is one for when life changes, which no one defeats (ADR-0079 §2). */
    fun recorded(boss: BossFight): LocalizedText =
        LocalizedText.Joined(
            listOf(if (boss.isSituational) Strings.youWereThere else Strings.defeated, boss.badge.bilingual()),
        )

    /** "Done 3 times". */
    fun doneTimes(times: Int): LocalizedText = Strings.doneTimes(times)

    /** The skill's name, e.g. "Care". */
    fun skill(skill: Skill): LocalizedText =
        when (skill) {
            Skill.CARE -> Strings.care
            Skill.PLAY -> Strings.play
            Skill.PATIENCE -> Strings.patience
            Skill.RESILIENCE -> Strings.resilience
        }

    /** "Your patience grew", what a celebration says a card grew (ADR-0100 §3). */
    fun grew(skill: Skill): LocalizedText =
        when (skill) {
            Skill.CARE -> Strings.yourCareGrew
            Skill.PLAY -> Strings.yourPlayGrew
            Skill.PATIENCE -> Strings.yourPatienceGrew
            Skill.RESILIENCE -> Strings.yourResilienceGrew
        }

    /** The skill's symbol, as on its cards (iOS's `Skill.symbol`). */
    fun symbol(skill: Skill): CardSymbol =
        when (skill) {
            Skill.CARE -> CardSymbol.CARE
            Skill.PLAY -> CardSymbol.PLAY
            Skill.PATIENCE -> CardSymbol.PATIENCE
            Skill.RESILIENCE -> CardSymbol.RESILIENCE
        }
}
