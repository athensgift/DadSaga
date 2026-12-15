package app.dadsaga.presentation.shared

import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.ChildLook
import app.dadsaga.domain.Gender
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.SkinTone
import java.util.UUID

/**
 * One child as it is being entered or edited, iOS's `ChildDraft` (ADR-0097 §4). The view model's model, not the view
 * state: the screen sees a [ChildCardState].
 *
 * @property isBorn off while "Not born yet" is on (ADR-0053 §1): then no day is kept, and the day, gender and skin
 *   tone aren't asked.
 * @property birthDay the day the dad picked (ADR-0048 §2), or the day the date dialog starts at: today for a child not
 *   born yet. A day, so a time zone change while the screen is open moves nothing.
 * @property isDayChosen the day is one the dad gave, rather than the one the dialog starts at.
 * @property look held while the family is edited, so saving another change never clears it.
 */
data class ChildDraft(
    val id: UUID,
    val name: String = "",
    val birthDay: CalendarDay,
    val isDayChosen: Boolean = false,
    val isBorn: Boolean = true,
    val gender: Gender = Gender.BOY,
    val skinTone: SkinTone = SkinTone.MEDIUM_LIGHT,
    val look: ChildLook = ChildLook(),
) {
    /** A name that isn't only spaces. */
    val hasName: Boolean get() = name.isNotBlank()

    /** The dad picked [day] in the date dialog. */
    fun pickingBirthDay(day: CalendarDay): ChildDraft = copy(birthDay = day, isDayChosen = true)

    /** "Not born yet" moved. Unticked, the day is [today] unless the dad has given one. */
    fun settingBorn(
        isBorn: Boolean,
        today: CalendarDay,
    ): ChildDraft = copy(isBorn = isBorn, birthDay = if (isBorn && !isDayChosen) today else birthDay)

    /** The child as stored: no day before birth. */
    fun child(): Child =
        Child(
            id = id,
            name = name,
            birthDay = birthDay.takeIf { isBorn },
            gender = gender,
            skinTone = skinTone,
            look = look,
        )

    companion object {
        /** A stored [child] to edit: a stored day is chosen; a child not born yet starts the dialog at [today]. */
        fun of(
            child: Child,
            today: CalendarDay,
        ): ChildDraft =
            ChildDraft(
                id = child.id,
                name = child.name,
                birthDay = child.birthDay ?: today,
                isDayChosen = child.birthDay != null,
                isBorn = child.isBorn,
                gender = child.gender,
                skinTone = child.skinTone,
                look = child.look,
            )
    }
}

/**
 * The family being entered (onboarding) or edited (My family), iOS's `FamilyDraft`: one to four children, the
 * dad's skin tone and whether he raises them with a partner. Immutable: each change gives a new draft.
 *
 * @property hasPartner "I have a partner" (ADR-0053 §4): on unless he turns it off.
 */
data class FamilyDraft(
    val children: List<ChildDraft>,
    val dadSkinTone: SkinTone = SkinTone.MEDIUM_LIGHT,
    val hasPartner: Boolean = true,
) {
    val canAddChild: Boolean get() = children.size < PlayerProfile.MAX_CHILDREN
    val canRemoveChild: Boolean get() = children.size > 1

    /** Every child has a name. */
    val isComplete: Boolean get() = children.isNotEmpty() && children.all { it.hasName }

    /** A child born on [birthDay], with the newest sibling's skin tone, which is usually right; none past four. */
    fun addingChild(
        id: UUID,
        birthDay: CalendarDay,
    ): FamilyDraft =
        if (canAddChild) {
            copy(
                children =
                    children +
                        ChildDraft(
                            id = id,
                            birthDay = birthDay,
                            skinTone =
                                children.lastOrNull()?.skinTone ?: dadSkinTone,
                        ),
            )
        } else {
            this
        }

    /** Without [id]; never the only child. */
    fun removingChild(id: UUID): FamilyDraft =
        if (canRemoveChild) copy(children = children.filter { it.id != id }) else this

    /**
     * The child [id] changed by [change]. A card reads and writes its child by id: a card still drawn while it leaves
     * may report after its child is gone, and that write is dropped.
     */
    fun updating(
        id: UUID,
        change: ChildDraft.() -> ChildDraft,
    ): FamilyDraft =
        if (children.none { it.id == id }) {
            this
        } else {
            copy(children = children.map { if (it.id == id) it.change() else it })
        }

    companion object {
        /** The stored family of [profile] to edit (My family), its children's days as [ChildDraft.of] gives them. */
        fun of(
            profile: PlayerProfile,
            today: CalendarDay,
        ): FamilyDraft =
            FamilyDraft(
                children = profile.children.map { ChildDraft.of(it, today) },
                dadSkinTone = profile.dadSkinTone,
                hasPartner = profile.hasPartner,
            )
    }
}
