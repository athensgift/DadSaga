package app.dadsaga.data.persistence

import app.dadsaga.data.calendarDayText
import app.dadsaga.data.readCalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.ChildEdit
import app.dadsaga.domain.ChildField
import app.dadsaga.domain.ChildLook
import app.dadsaga.domain.DadAppearance
import app.dadsaga.domain.Gender
import app.dadsaga.domain.HeroEdit
import app.dadsaga.domain.KeptStanding
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.SkinTone
import app.dadsaga.domain.uuidString

// The Swift store's `ProfileRecord` mapping (ADR-0088 §5): the profile row and the child rows to and from the Domain.

/** A new profile's row: its look's raw values, and nothing kept for titles. */
internal fun profileRecord(profile: PlayerProfile): ProfileRecord {
    val look = profile.dadAppearance
    return ProfileRecord(
        id = profile.id.uuidString,
        heroClassID = profile.heroClassID,
        skinTone = profile.dadSkinTone.rawValue,
        hair = look.hair.rawValue,
        hairColor = look.hairColor.rawValue,
        beard = look.beard.rawValue,
        glasses = look.glasses.rawValue,
        hasPartner = profile.hasPartner,
        heldTitleID = null,
        seenTitleID = null,
    )
}

/** What the store keeps for titles. Never written by a family or hero edit, so editing can't lower it. */
internal val ProfileRecord.kept: KeptStanding get() = KeptStanding(heldTitleID, seenTitleID)

/**
 * The row with only the parts [edit] names, so a part this version can't name stays as stored (ADR-0065 §1). Never the
 * id, the partner answer or the kept titles.
 */
internal fun ProfileRecord.applying(edit: HeroEdit): ProfileRecord =
    copy(
        heroClassID = edit.heroClassID ?: heroClassID,
        skinTone = edit.dadSkinTone?.rawValue ?: skinTone,
        hair = edit.hair?.rawValue ?: hair,
        hairColor = edit.hairColor?.rawValue ?: hairColor,
        beard = edit.beard?.rawValue ?: beard,
        glasses = edit.glasses?.rawValue ?: glasses,
    )

/**
 * The profile with [children] and [removedChildren]. A part unknown to this version reads as the standard look for the
 * skin tone: the look is stored as strings, not as enums (ADR-0044 §6).
 */
internal fun ProfileRecord.toDomain(
    children: List<Child>,
    removedChildren: List<Child>,
): PlayerProfile {
    val tone = SkinTone.entries.firstOrNull { it.rawValue == skinTone } ?: SkinTone.MEDIUM_LIGHT
    val standard = DadAppearance.standard(tone)
    val look =
        DadAppearance(
            hair = DadAppearance.Hair.entries.firstOrNull { it.rawValue == hair } ?: standard.hair,
            hairColor = DadAppearance.HairColor.entries.firstOrNull { it.rawValue == hairColor } ?: standard.hairColor,
            beard = DadAppearance.Beard.entries.firstOrNull { it.rawValue == beard } ?: standard.beard,
            glasses = DadAppearance.Glasses.entries.firstOrNull { it.rawValue == glasses } ?: standard.glasses,
        )
    return PlayerProfile(
        id = storedID(id),
        children = children,
        heroClassID = heroClassID,
        dadSkinTone = tone,
        dadAppearance = look,
        hasPartner = hasPartner,
        removedChildren = removedChildren,
    )
}

/** [isRemoved]: removed from the family, kept to bring back or delete for good (ADR-0065 §4). */
internal fun childRecord(
    child: Child,
    position: Int,
    isRemoved: Boolean,
): ChildRecord =
    ChildRecord(
        id = child.id.uuidString,
        name = child.name,
        birthDay = child.birthDay?.let(::calendarDayText),
        gender = child.gender.rawValue,
        skinTone = child.skinTone.rawValue,
        position = position,
        isRemoved = isRemoved,
        hair = child.look.hair?.rawValue,
        hairColor = child.look.hairColor?.rawValue,
        accessory = child.look.accessory?.rawValue,
        glasses = child.look.glasses?.rawValue,
    )

/** The family, then the children removed from it, numbered from 0 in that order. */
internal fun familyRows(profile: PlayerProfile): List<ChildRecord> {
    val children = profile.children.map { it to false } + profile.removedChildren.map { it to true }
    return children.mapIndexed { position, (child, isRemoved) -> childRecord(child, position, isRemoved) }
}

/** The row with only the fields [edit] names. Never the id, the position or the removed mark. */
internal fun ChildRecord.applying(edit: ChildEdit): ChildRecord {
    val child = edit.child
    return copy(
        name = if (ChildField.NAME in edit.fields) child.name else name,
        birthDay = if (ChildField.BIRTH_DAY in edit.fields) child.birthDay?.let(::calendarDayText) else birthDay,
        gender = if (ChildField.GENDER in edit.fields) child.gender.rawValue else gender,
        skinTone = if (ChildField.SKIN_TONE in edit.fields) child.skinTone.rawValue else skinTone,
        hair = if (ChildField.HAIR in edit.fields) child.look.hair?.rawValue else hair,
        hairColor = if (ChildField.HAIR_COLOR in edit.fields) child.look.hairColor?.rawValue else hairColor,
        accessory = if (ChildField.ACCESSORY in edit.fields) child.look.accessory?.rawValue else accessory,
        glasses = if (ChildField.GLASSES in edit.fields) child.look.glasses?.rawValue else glasses,
    )
}

/**
 * No birth day is a child not born yet (ADR-0053 §1). A text that isn't a day the calendar has is a damaged row: it
 * throws rather than quietly making a born child not born. A part of the look unknown to this version reads as not
 * chosen (ADR-0131 §4).
 */
internal fun ChildRecord.toDomain(): Child =
    Child(
        id = storedID(id),
        name = name,
        birthDay =
            birthDay?.let { readCalendarDay(it) ?: throw StoredDataException(StoredDataError.UnreadableBirthDay(id)) },
        gender = Gender.entries.firstOrNull { it.rawValue == gender } ?: Gender.BOY,
        skinTone = SkinTone.entries.firstOrNull { it.rawValue == skinTone } ?: SkinTone.MEDIUM_LIGHT,
        look =
            ChildLook(
                hair = ChildLook.Hair.entries.firstOrNull { it.rawValue == hair },
                hairColor = ChildLook.HairColor.entries.firstOrNull { it.rawValue == hairColor },
                accessory = ChildLook.Accessory.entries.firstOrNull { it.rawValue == accessory },
                glasses = ChildLook.Glasses.entries.firstOrNull { it.rawValue == glasses },
            ),
    )

/**
 * The profile, with every child row in position order (then by id), split into the family and the children removed
 * from it (ADR-0065 §4); `null` before onboarding. A removed child is read like any other, so a damaged removed row
 * fails the read as a damaged child in the family does. Two statements: call it in a transaction.
 */
internal suspend fun ProfileDao.readProfile(): Pair<ProfileRecord, PlayerProfile>? {
    val profile = profile() ?: return null
    val (removed, family) = children().partition { it.isRemoved }
    return profile to profile.toDomain(family.map { it.toDomain() }, removed.map { it.toDomain() })
}
