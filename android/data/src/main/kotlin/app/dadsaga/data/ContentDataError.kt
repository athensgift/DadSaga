package app.dadsaga.data

/**
 * Why the content was refused. One class per case of the Swift core's `ContentDataError`, with its labels as
 * properties, so both apps name an error the same way (`contract/README.md`).
 */
sealed class ContentDataError : Exception() {
    override val message: String get() = toString()

    data class MissingResource(
        val resource: String,
    ) : ContentDataError()

    /**
     * A file that can't be read at all: not JSON, a key missing, or a value of the wrong type. Swift throws its
     * decoder's own error here; the contract names both `undecodable`, with no labels.
     */
    data class Undecodable(
        val resource: String,
    ) : ContentDataError()

    data class UnknownSkill(
        val itemID: String,
        val skill: String,
    ) : ContentDataError()

    data class DuplicateID(
        val id: String,
    ) : ContentDataError()

    data class UnknownWorld(
        val itemID: String,
        val worldID: String,
    ) : ContentDataError()

    data class EmptyTip(
        val itemID: String,
    ) : ContentDataError()

    /** A tip with more steps than [ContentValidator.MAX_TIP_STEPS] (ADR-0073). */
    data class LongTip(
        val itemID: String,
    ) : ContentDataError()

    /** A boss with no survival guide. */
    data class EmptyGuide(
        val itemID: String,
    ) : ContentDataError()

    /** A card or first whose XP isn't above 0. */
    data class InvalidXP(
        val itemID: String,
    ) : ContentDataError()

    /** A text that is empty in Greek or in English. A look option is named `<part>.<id>`. */
    data class EmptyText(
        val itemID: String,
    ) : ContentDataError()

    /** A look option whose part or id the app cannot draw. */
    data class UnknownAppearanceOption(
        val part: String,
        val id: String,
    ) : ContentDataError()

    /** A look option the app can draw that the content does not name. */
    data class MissingAppearanceOption(
        val part: String,
        val id: String,
    ) : ContentDataError()

    /** An `onlyFor` word that is not an `Audience` (ADR-0053 §4). */
    data class UnknownAudience(
        val itemID: String,
        val audience: String,
    ) : ContentDataError()

    /** A bundled track whose licence is neither `original` nor `cc0` (ADR-0036 §8). */
    data class UnknownLicence(
        val itemID: String,
        val licence: String,
    ) : ContentDataError()

    /** A world neither before birth without ages, nor with a minimum age (ADR-0053 §7). */
    data class InvalidWorldAges(
        val worldID: String,
    ) : ContentDataError()

    /** A world whose ages don't start the month after the world before it ends, the first one at 0. */
    data class WorldAgesNotInARow(
        val worldID: String,
    ) : ContentDataError()

    /** A second world before birth, or one that isn't the first world by order. */
    data class MisplacedBeforeBirthWorld(
        val worldID: String,
    ) : ContentDataError()

    /** A card in the world before birth with a minimum age above 0 months. */
    data class AgedBeforeBirth(
        val itemID: String,
    ) : ContentDataError()

    /** A world with quests of its own, none of which may be the weekly quest (ADR-0082 §3). */
    data class NoWeeklyQuest(
        val worldID: String,
    ) : ContentDataError()

    /** Title orders that don't run 0, 1, 2… without a gap or a repeat: the order is the dad's level (ADR-0059 §1). */
    data class InvalidTitleOrder(
        val titleID: String,
    ) : ContentDataError()

    /** A skill `skills.json` doesn't give a curve (ADR-0059 §2). */
    data class MissingSkillCurve(
        val skill: String,
    ) : ContentDataError()

    /** A skill curve whose `halfGrownXP` isn't above 0. */
    data class InvalidSkillCurve(
        val skill: String,
    ) : ContentDataError()

    /**
     * Titles whose first needs anything, or one that doesn't need more cards and more XP than the one before
     * (ADR-0055 §2).
     */
    data class InvalidTitleThresholds(
        val titleID: String,
    ) : ContentDataError()

    /** A title brings an item the content doesn't have. */
    data class UnknownGear(
        val titleID: String,
        val gearID: String,
    ) : ContentDataError()

    /** No title brings the item. */
    data class GearWithoutTitle(
        val gearID: String,
    ) : ContentDataError()

    /** Two titles bring the item. */
    data class GearInTwoTitles(
        val gearID: String,
    ) : ContentDataError()

    /** A world none of the quests belongs to. */
    data class WorldWithoutQuest(
        val worldID: String,
    ) : ContentDataError()

    /** A world none of the bosses belongs to. */
    data class WorldWithoutBoss(
        val worldID: String,
    ) : ContentDataError()

    /** A quest or a boss with a minimum age below the first month of its world. */
    data class BelowWorldAge(
        val itemID: String,
    ) : ContentDataError()
}
