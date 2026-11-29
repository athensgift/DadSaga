package app.dadsaga.data

// Wire format of the bundled JSON, as the Swift core's ContentDTOs.swift. Kept separate from the Domain entities so
// the file format can change without touching business code. Each DTO comes with the reader of its JSON object;
// skill, audience and part stay strings here, so the mapper can name the item with a word it doesn't know.

internal data class LocalizedTextDto(
    val el: String,
    val en: String,
)

internal fun JsonFields.toLocalizedTextDto() = LocalizedTextDto(el = string("el"), en = string("en"))

internal data class WorldDto(
    val id: String,
    val order: Int,
    val title: LocalizedTextDto,
    val tagline: LocalizedTextDto,
    /** Ids it had before a rename (ADR-0048 §5). Once shipped, an id is never dropped. */
    val formerIDs: List<String>? = null,
    /** `true` for the world before birth, which has no ages (ADR-0053 §2). */
    val beforeBirth: Boolean? = null,
    val minAgeMonths: Int? = null,
    val maxAgeMonths: Int? = null,
)

internal fun JsonFields.toWorldDto() =
    WorldDto(
        id = string("id"),
        order = int("order"),
        title = item("title") { it.toLocalizedTextDto() },
        tagline = item("tagline") { it.toLocalizedTextDto() },
        formerIDs = optionalStrings("formerIDs"),
        beforeBirth = optionalBool("beforeBirth"),
        minAgeMonths = optionalInt("minAgeMonths"),
        maxAgeMonths = optionalInt("maxAgeMonths"),
    )

internal data class QuestDto(
    val id: String,
    val worldID: String,
    val title: LocalizedTextDto,
    val description: LocalizedTextDto,
    val skill: String,
    val xp: Int,
    val minAgeMonths: Int,
    val formerIDs: List<String>? = null,
    val tip: QuestTipDto? = null,
    val evergreen: Boolean? = null,
    /** Who the card is for, as `Audience` raw values (ADR-0053 §4); every one must hold. */
    val onlyFor: List<String>? = null,
    /** A shipped card never offered again (ADR-0053 §6). */
    val retired: Boolean? = null,
    /** `false`: never the weekly quest, still on the map and on home (ADR-0082 §2). */
    val weekly: Boolean? = null,
)

internal fun JsonFields.toQuestDto() =
    QuestDto(
        id = string("id"),
        worldID = string("worldID"),
        title = item("title") { it.toLocalizedTextDto() },
        description = item("description") { it.toLocalizedTextDto() },
        skill = string("skill"),
        xp = int("xp"),
        minAgeMonths = int("minAgeMonths"),
        formerIDs = optionalStrings("formerIDs"),
        tip = optionalItem("tip") { it.toQuestTipDto() },
        evergreen = optionalBool("evergreen"),
        onlyFor = optionalStrings("onlyFor"),
        retired = optionalBool("retired"),
        weekly = optionalBool("weekly"),
    )

internal data class QuestTipDto(
    val title: LocalizedTextDto,
    val steps: List<LocalizedTextDto>,
    val medical: Boolean? = null,
)

internal fun JsonFields.toQuestTipDto() =
    QuestTipDto(
        title = item("title") { it.toLocalizedTextDto() },
        steps = items("steps") { it.toLocalizedTextDto() },
        medical = optionalBool("medical"),
    )

internal data class BossFightDto(
    val id: String,
    val worldID: String,
    val title: LocalizedTextDto,
    val intro: LocalizedTextDto,
    val guide: List<LocalizedTextDto>,
    val badge: LocalizedTextDto,
    val skill: String,
    val xp: Int,
    val minAgeMonths: Int,
    val formerIDs: List<String>? = null,
    /** Who the card is for, as `Audience` raw values (ADR-0053 §4); every one must hold. */
    val onlyFor: List<String>? = null,
    /** For when life changes: home keeps it in a closed row (ADR-0053 §5). */
    val situational: Boolean? = null,
    /** Also shown in every later world (ADR-0053 §5). */
    val evergreen: Boolean? = null,
)

internal fun JsonFields.toBossFightDto() =
    BossFightDto(
        id = string("id"),
        worldID = string("worldID"),
        title = item("title") { it.toLocalizedTextDto() },
        intro = item("intro") { it.toLocalizedTextDto() },
        guide = items("guide") { it.toLocalizedTextDto() },
        badge = item("badge") { it.toLocalizedTextDto() },
        skill = string("skill"),
        xp = int("xp"),
        minAgeMonths = int("minAgeMonths"),
        formerIDs = optionalStrings("formerIDs"),
        onlyFor = optionalStrings("onlyFor"),
        situational = optionalBool("situational"),
        evergreen = optionalBool("evergreen"),
    )

internal data class FirstMomentDto(
    val id: String,
    val order: Int,
    val emoji: String,
    val title: LocalizedTextDto,
    val xp: Int,
    val companionTrait: String? = null,
    val formerIDs: List<String>? = null,
    /** A first before the birth (ADR-0053 §3). */
    val beforeBirth: Boolean? = null,
    /** A shipped first never offered again (ADR-0053 §6). */
    val retired: Boolean? = null,
)

internal fun JsonFields.toFirstMomentDto() =
    FirstMomentDto(
        id = string("id"),
        order = int("order"),
        emoji = string("emoji"),
        title = item("title") { it.toLocalizedTextDto() },
        xp = int("xp"),
        companionTrait = optionalString("companionTrait"),
        formerIDs = optionalStrings("formerIDs"),
        beforeBirth = optionalBool("beforeBirth"),
        retired = optionalBool("retired"),
    )

internal data class HeroClassDto(
    val id: String,
    val order: Int,
    val title: LocalizedTextDto,
    val tagline: LocalizedTextDto,
    val look: String,
    val formerIDs: List<String>? = null,
)

internal fun JsonFields.toHeroClassDto() =
    HeroClassDto(
        id = string("id"),
        order = int("order"),
        title = item("title") { it.toLocalizedTextDto() },
        tagline = item("tagline") { it.toLocalizedTextDto() },
        look = string("look"),
        formerIDs = optionalStrings("formerIDs"),
    )

internal data class GearItemDto(
    val id: String,
    val skill: String,
    val look: String,
    val title: LocalizedTextDto,
    val formerIDs: List<String>? = null,
)

internal fun JsonFields.toGearItemDto() =
    GearItemDto(
        id = string("id"),
        skill = string("skill"),
        look = string("look"),
        title = item("title") { it.toLocalizedTextDto() },
        formerIDs = optionalStrings("formerIDs"),
    )

/** One of the dad's titles (ADR-0055 §2). Its `gear` is required, empty when it brings nothing. */
internal data class DadTitleDto(
    val id: String,
    val order: Int,
    val minCards: Int,
    val minXP: Int,
    val gear: List<String>,
    val name: LocalizedTextDto,
    val formerIDs: List<String>? = null,
)

internal fun JsonFields.toDadTitleDto() =
    DadTitleDto(
        id = string("id"),
        order = int("order"),
        minCards = int("minCards"),
        minXP = int("minXP"),
        gear = strings("gear"),
        name = item("name") { it.toLocalizedTextDto() },
        formerIDs = optionalStrings("formerIDs"),
    )

/** How fast one skill's mark grows (ADR-0059 §2). No text: skill names are UI strings (ADR-0027). */
internal data class SkillCurveDto(
    val skill: String,
    val halfGrownXP: Int,
)

internal fun JsonFields.toSkillCurveDto() = SkillCurveDto(skill = string("skill"), halfGrownXP = int("halfGrownXP"))

/** The name of one of the dad's look options (ADR-0044 §3). `id` is unique within its `part` only. */
internal data class AppearanceOptionDto(
    val part: String,
    val id: String,
    val title: LocalizedTextDto,
)

internal fun JsonFields.toAppearanceOptionDto() =
    AppearanceOptionDto(part = string("part"), id = string("id"), title = item("title") { it.toLocalizedTextDto() })
