package app.dadsaga.data

import app.dadsaga.domain.Audience
import app.dadsaga.domain.BossFight
import app.dadsaga.domain.DadAppearance
import app.dadsaga.domain.DadAppearanceOption
import app.dadsaga.domain.DadTitle
import app.dadsaga.domain.FirstMoment
import app.dadsaga.domain.GearItem
import app.dadsaga.domain.HeroClass
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.Quest
import app.dadsaga.domain.QuestTip
import app.dadsaga.domain.Skill
import app.dadsaga.domain.SkillCurve
import app.dadsaga.domain.World
import app.dadsaga.domain.WorldSpan

internal fun LocalizedTextDto.toDomain() = LocalizedText(el = el, en = en)

/** A world is either before birth with no ages, or has a minimum age (ADR-0053 §7). */
internal fun WorldDto.toDomain(): World {
    val isBeforeBirth = beforeBirth ?: false
    val span =
        when {
            isBeforeBirth && minAgeMonths == null && maxAgeMonths == null -> WorldSpan.BeforeBirth
            !isBeforeBirth && minAgeMonths != null -> WorldSpan.Months(min = minAgeMonths, max = maxAgeMonths)
            else -> throw ContentDataError.InvalidWorldAges(worldID = id)
        }
    return World(
        id = id,
        order = order,
        title = title.toDomain(),
        tagline = tagline.toDomain(),
        span = span,
        formerIDs = formerIDs.orEmpty(),
    )
}

internal fun QuestDto.toDomain() =
    Quest(
        id = id,
        worldID = worldID,
        title = title.toDomain(),
        description = description.toDomain(),
        skill = skill(skill, itemID = id),
        xp = xp,
        minAgeMonths = minAgeMonths,
        tip = tip?.toDomain(),
        isEvergreen = evergreen ?: false,
        onlyFor = audiences(onlyFor, itemID = id),
        isRetired = retired ?: false,
        isWeekly = weekly ?: true,
        formerIDs = formerIDs.orEmpty(),
    )

internal fun QuestTipDto.toDomain() =
    QuestTip(title = title.toDomain(), steps = steps.map { it.toDomain() }, isMedical = medical ?: false)

internal fun BossFightDto.toDomain() =
    BossFight(
        id = id,
        worldID = worldID,
        title = title.toDomain(),
        intro = intro.toDomain(),
        guide = guide.map { it.toDomain() },
        badge = badge.toDomain(),
        skill = skill(skill, itemID = id),
        xp = xp,
        minAgeMonths = minAgeMonths,
        onlyFor = audiences(onlyFor, itemID = id),
        isSituational = situational ?: false,
        isEvergreen = evergreen ?: false,
        formerIDs = formerIDs.orEmpty(),
    )

internal fun FirstMomentDto.toDomain() =
    FirstMoment(
        id = id,
        order = order,
        emoji = emoji,
        title = title.toDomain(),
        xp = xp,
        companionTrait = companionTrait,
        isBeforeBirth = beforeBirth ?: false,
        isRetired = retired ?: false,
        formerIDs = formerIDs.orEmpty(),
    )

internal fun HeroClassDto.toDomain() =
    HeroClass(
        id = id,
        order = order,
        title = title.toDomain(),
        tagline = tagline.toDomain(),
        look = look,
        formerIDs = formerIDs.orEmpty(),
    )

internal fun GearItemDto.toDomain() =
    GearItem(
        id = id,
        skill = skill(skill, itemID = id),
        look = look,
        title = title.toDomain(),
        formerIDs = formerIDs.orEmpty(),
    )

/** A curve has no id: its unknown skill is named on the file, `skills`. */
internal fun SkillCurveDto.toDomain() = SkillCurve(skill = skill(skill, itemID = "skills"), halfGrownXP = halfGrownXP)

internal fun DadTitleDto.toDomain() =
    DadTitle(
        id = id,
        order = order,
        minCards = minCards,
        minXP = minXP,
        gearIDs = gear,
        name = name.toDomain(),
        formerIDs = formerIDs.orEmpty(),
    )

internal fun AppearanceOptionDto.toDomain() =
    DadAppearanceOption(
        part = DadAppearance.Part.of(part) ?: throw ContentDataError.UnknownAppearanceOption(part = part, id = id),
        id = id,
        title = title.toDomain(),
    )

private fun skill(
    raw: String,
    itemID: String,
): Skill = Skill.of(raw) ?: throw ContentDataError.UnknownSkill(itemID = itemID, skill = raw)

/** Audience words are parsed like skills: an unknown one fails the load (ADR-0053 §4). */
private fun audiences(
    raw: List<String>?,
    itemID: String,
): Set<Audience> =
    raw
        .orEmpty()
        .map { Audience.of(it) ?: throw ContentDataError.UnknownAudience(itemID = itemID, audience = it) }
        .toSet()
