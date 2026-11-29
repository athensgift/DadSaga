package app.dadsaga.domain

/** Why [ProfileRules] refuses a profile or an edit. */
sealed interface ProfileValidationError {
    data object NoChildren : ProfileValidationError

    data object TooManyChildren : ProfileValidationError

    data object EmptyChildName : ProfileValidationError

    data object BirthDateInFuture : ProfileValidationError

    data class UnknownHeroClass(
        val heroClassID: String,
    ) : ProfileValidationError
}

/** What [ProfileRules] throws: the first problem found, as a value that compares. */
class ProfileValidationException(
    val error: ProfileValidationError,
) : Exception(error.toString())

/**
 * What makes a profile or an edit acceptable before it is stored. The checks run in the Swift core's order, so the
 * error thrown for a profile with two problems is the same: each added child, then each changed one, a name before its
 * day; then no children; then the limit; then the hero.
 */
object ProfileRules {
    /**
     * Onboarding: every child is added to an empty family, so one to [PlayerProfile.MAX_CHILDREN], names trimmed, and
     * the hero one the content has now. Returns the profile with the names trimmed, or throws the first problem found.
     */
    fun validated(
        profile: PlayerProfile,
        today: CalendarDay,
        heroClasses: List<HeroClass>,
    ): PlayerProfile {
        val family = validated(FamilyEdit(added = profile.children), emptyList(), today)
        validated(HeroEdit(heroClassID = profile.heroClassID), heroClasses)
        return profile.copy(children = family.added)
    }

    /**
     * [edit] with its names trimmed, checked against [family] as it stands (ADR-0065 §4). Only what the edit sets is
     * checked: an added or renamed child needs a name, and an added child's birth day, or a changed one, can't be after
     * [today]. `NoChildren` when the edit leaves the family without a child; `TooManyChildren` only when the edit adds
     * a child and the family after it holds more than [PlayerProfile.MAX_CHILDREN], so a family that holds more (a
     * copy, or two parents adding at once) can still be edited.
     */
    fun validated(
        edit: FamilyEdit,
        family: List<Child>,
        today: CalendarDay,
    ): FamilyEdit {
        val added = edit.added.map { checked(it, ChildField.entries.toSet(), today) }
        val changed = edit.changed.map { ChildEdit(checked(it.child, it.fields, today), it.fields) }
        val valid = edit.copy(added = added, changed = changed)
        val after = valid.appliedTo(family)
        if (after.isEmpty()) throw ProfileValidationException(ProfileValidationError.NoChildren)
        val adding = after.count { child -> family.none { it.id == child.id } }
        checkSize(after.size, adding)
        return valid
    }

    /**
     * The limit applies to adding only (ADR-0065 §4): `TooManyChildren` when a write adds [added] children, one or
     * more, and the family after it holds [count], more than [PlayerProfile.MAX_CHILDREN]. Bringing a removed child
     * back is adding one. A write that adds none passes whatever the count.
     */
    fun checkSize(
        count: Int,
        added: Int,
    ) {
        if (added > 0 && count > PlayerProfile.MAX_CHILDREN) {
            throw ProfileValidationException(ProfileValidationError.TooManyChildren)
        }
    }

    /**
     * A hero the edit names must be one the content has, by its current id; an edit naming none is never checked, so
     * the look and the family can always be edited, even when the stored hero is one the content no longer has
     * (ADR-0048 §5).
     */
    fun validated(
        edit: HeroEdit,
        heroClasses: List<HeroClass>,
    ): HeroEdit {
        val heroClassID = edit.heroClassID
        if (heroClassID != null && heroClasses.none { it.id == heroClassID }) {
            throw ProfileValidationException(ProfileValidationError.UnknownHeroClass(heroClassID))
        }
        return edit
    }

    private fun checked(
        child: Child,
        fields: Set<ChildField>,
        today: CalendarDay,
    ): Child {
        var result = child
        if (ChildField.NAME in fields) {
            result = result.copy(name = trimmedName(result.name))
            if (result.name.isEmpty()) throw ProfileValidationException(ProfileValidationError.EmptyChildName)
        }
        // A child not born yet has no day to check (ADR-0053 §1).
        val birthDay = result.birthDay
        if (ChildField.BIRTH_DAY in fields && birthDay != null && birthDay > today) {
            throw ProfileValidationException(ProfileValidationError.BirthDateInFuture)
        }
        return result
    }

    /**
     * [name] trimmed as Foundation's `trimmingCharacters(in: .whitespacesAndNewlines)` trims it (contract/README.md,
     * "Names"). Never Kotlin's `trim()`, Java's `strip()` or Java's `String.trim()`: each drops or keeps other
     * characters. Every character Foundation trims is in the BMP, so a `Char` is enough.
     */
    internal fun trimmedName(name: String): String = name.trim(::isFoundationWhitespace)

    /**
     * CoreFoundation's own list, not a Unicode category: tab to carriage return, U+0085, U+2028 and U+2029, and the
     * spaces U+0020, U+00A0, U+1680, U+2000 to U+200B (the zero width space included), U+202F, U+205F and U+3000.
     */
    private fun isFoundationWhitespace(char: Char): Boolean =
        when (char) {
            in '\u0009'..'\u000D', '\u0020', '\u0085', '\u00A0', '\u1680', in '\u2000'..'\u200B', '\u2028', '\u2029',
            '\u202F', '\u205F', '\u3000',
            -> true

            else -> false
        }
}
