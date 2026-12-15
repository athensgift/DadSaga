package app.dadsaga.data.sagacopy

import app.dadsaga.data.calendarDayText
import app.dadsaga.data.readCalendarDay
import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.DadAppearance
import app.dadsaga.domain.Gender
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.Skill
import app.dadsaga.domain.SkinTone

/** A value the copy's format has no name for: the copy is damaged, never guessed (ADR-0090 §3). */
internal class SagaCopyNameException(
    name: String,
) : Exception("$name is not a name the copy's format has")

/**
 * Format 1's names for the Domain's values, both ways (ADR-0090 §3): never a `rawValue` or an enum's name, so renaming
 * a case can't change the file. FROZEN with Android 1.0. A look with no name here gives `null`, which decides that the
 * copy is written in a later format: no list of "new" looks is kept by hand (ADR-0131 §5).
 */
@Suppress("TooManyFunctions")
internal object SagaCopyNamesV1 {
    fun name(tone: SkinTone): String =
        when (tone) {
            SkinTone.LIGHT -> "light"
            SkinTone.MEDIUM_LIGHT -> "mediumLight"
            SkinTone.MEDIUM -> "medium"
            SkinTone.MEDIUM_DARK -> "mediumDark"
            SkinTone.DARK -> "dark"
        }

    fun skinTone(name: String): SkinTone =
        when (name) {
            "light" -> SkinTone.LIGHT
            "mediumLight" -> SkinTone.MEDIUM_LIGHT
            "medium" -> SkinTone.MEDIUM
            "mediumDark" -> SkinTone.MEDIUM_DARK
            "dark" -> SkinTone.DARK
            else -> unknown(name)
        }

    fun name(gender: Gender): String =
        when (gender) {
            Gender.BOY -> "boy"
            Gender.GIRL -> "girl"
        }

    fun gender(name: String): Gender =
        when (name) {
            "boy" -> Gender.BOY
            "girl" -> Gender.GIRL
            else -> unknown(name)
        }

    fun name(hair: DadAppearance.Hair): String? =
        when (hair) {
            DadAppearance.Hair.SHORT -> "short"
            DadAppearance.Hair.CURLY -> "curly"
            DadAppearance.Hair.LONG -> "long"
            DadAppearance.Hair.SHAVED -> "shaved"
            else -> null
        }

    fun hair(name: String): DadAppearance.Hair =
        when (name) {
            "short" -> DadAppearance.Hair.SHORT
            "curly" -> DadAppearance.Hair.CURLY
            "long" -> DadAppearance.Hair.LONG
            "shaved" -> DadAppearance.Hair.SHAVED
            else -> unknown(name)
        }

    fun name(color: DadAppearance.HairColor): String? =
        when (color) {
            DadAppearance.HairColor.BLACK -> "black"
            DadAppearance.HairColor.BROWN -> "brown"
            DadAppearance.HairColor.BLOND -> "blond"
            DadAppearance.HairColor.RED -> "red"
            DadAppearance.HairColor.GREY -> "grey"
            else -> null
        }

    fun hairColor(name: String): DadAppearance.HairColor =
        when (name) {
            "black" -> DadAppearance.HairColor.BLACK
            "brown" -> DadAppearance.HairColor.BROWN
            "blond" -> DadAppearance.HairColor.BLOND
            "red" -> DadAppearance.HairColor.RED
            "grey" -> DadAppearance.HairColor.GREY
            else -> unknown(name)
        }

    fun name(beard: DadAppearance.Beard): String? =
        when (beard) {
            DadAppearance.Beard.NONE -> "none"
            DadAppearance.Beard.SHORT -> "short"
            DadAppearance.Beard.FULL -> "full"
            else -> null
        }

    fun beard(name: String): DadAppearance.Beard =
        when (name) {
            "none" -> DadAppearance.Beard.NONE
            "short" -> DadAppearance.Beard.SHORT
            "full" -> DadAppearance.Beard.FULL
            else -> unknown(name)
        }

    fun name(glasses: DadAppearance.Glasses): String? =
        when (glasses) {
            DadAppearance.Glasses.HEROS -> "none"
            DadAppearance.Glasses.ROUND_UNDER_HEROS -> "round"
            else -> null
        }

    fun glasses(name: String): DadAppearance.Glasses =
        when (name) {
            "none" -> DadAppearance.Glasses.HEROS
            "round" -> DadAppearance.Glasses.ROUND_UNDER_HEROS
            else -> unknown(name)
        }

    fun name(skill: Skill): String =
        when (skill) {
            Skill.CARE -> "care"
            Skill.PLAY -> "play"
            Skill.PATIENCE -> "patience"
            Skill.RESILIENCE -> "resilience"
        }

    fun skill(name: String): Skill =
        when (name) {
            "care" -> Skill.CARE
            "play" -> Skill.PLAY
            "patience" -> Skill.PATIENCE
            "resilience" -> Skill.RESILIENCE
            else -> unknown(name)
        }

    /** The kind's name; the content id travels beside it as stored. */
    fun name(kind: ProgressEvent.Kind): String =
        when (kind) {
            is ProgressEvent.Kind.Quest -> "quest"
            is ProgressEvent.Kind.Boss -> "boss"
            is ProgressEvent.Kind.First -> "first"
        }

    fun kind(
        name: String,
        contentID: String,
    ): ProgressEvent.Kind =
        when (name) {
            "quest" -> ProgressEvent.Kind.Quest(contentID)
            "boss" -> ProgressEvent.Kind.Boss(contentID)
            "first" -> ProgressEvent.Kind.First(contentID)
            else -> unknown(name)
        }

    /** Throws for a year outside 0–9999, which [day] couldn't read back. */
    fun name(day: CalendarDay): String = calendarDayText(day).takeIf { dayText.matches(it) } ?: unknown(day.toString())

    /** Only `yyyy-MM-dd`, four digits for the year, naming a day the Gregorian calendar has. */
    fun day(name: String): CalendarDay = name.takeIf { dayText.matches(it) }?.let(::readCalendarDay) ?: unknown(name)

    private val dayText = Regex("""[0-9]{4}-[0-9]{2}-[0-9]{2}""")

    private fun unknown(name: String): Nothing = throw SagaCopyNameException(name)
}
