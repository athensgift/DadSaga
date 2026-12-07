package app.dadsaga.presentation.shared

import app.dadsaga.domain.BossFight
import app.dadsaga.domain.ChildAge
import app.dadsaga.domain.Skill
import app.dadsaga.domain.World
import app.dadsaga.domain.WorldSpan
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings

/** Home's and the timeline's text, iOS's `HomeStrings`: which `Strings` member, with which argument (ADR-0098 §5). */
object SagaTexts {
    private const val MONTHS_AS_MONTHS = 24
    private const val MONTHS_A_YEAR = 12
    private const val HALF_A_YEAR = 6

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

    /** e.g. "before birth", "0–8 months", "2–3½ years", "from 6 years". The end is the world's last month. */
    fun ageRange(span: WorldSpan): LocalizedText =
        when (span) {
            WorldSpan.BeforeBirth -> {
                Strings.beforeBirth
            }

            is WorldSpan.Months -> {
                val max = span.max
                when {
                    max == null -> Strings.fromYears(years(span.min))
                    max <= MONTHS_AS_MONTHS -> Strings.monthsRange(span.min, max)
                    else -> Strings.yearsRange(years(span.min), years(max + 1))
                }
            }
        }

    /**
     * When a world ahead is ideal, from its own start: a start, never an end or a countdown (ADR-0061 §3). Nothing for
     * a world before birth, which is never ahead.
     */
    fun idealStart(world: World): LocalizedText? {
        val min = (world.span as? WorldSpan.Months)?.min ?: return null
        return when {
            min == 0 -> Strings.ideallyAfterTheBirth
            min < MONTHS_AS_MONTHS -> Strings.ideallyFromMonths(min)
            else -> Strings.ideallyFromYears(years(min))
        }
    }

    /** What was kept in a world, never what was left undone (ADR-0020), e.g. "7 quests · 1 boss". */
    fun worldProgress(
        quests: Int,
        bosses: Int,
    ): LocalizedText = LocalizedText.Joined(listOf(Strings.questsCount(quests), Strings.bossesCount(bosses)))

    /** Whole and half years, e.g. "2", "3½". */
    private fun years(months: Int): LocalizedText =
        LocalizedText.Verbatim("${months / MONTHS_A_YEAR}" + if (months % MONTHS_A_YEAR >= HALF_A_YEAR) "½" else "")
}
