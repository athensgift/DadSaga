package app.dadsaga.data

import app.dadsaga.contractreplay.Contract

/**
 * The error as an `expected.json` of `contract/content/invalid/` names it: `code` is the name of the Swift core's
 * case, then its labels (`id` for `duplicateID`, `resource` for `missingResource`), as the Swift core's
 * `ContentDataError+Contract.swift`. The `when` has no `else`, so a new error doesn't compile until it has a code.
 *
 * `undecodable` has no labels: what a decoder says about a broken file differs between the two apps.
 */
internal val ContentDataError.contract: Map<String, String>
    get() =
        when (this) {
            is ContentDataError.MissingResource -> named("missingResource", "resource" to resource)
            is ContentDataError.Undecodable -> named("undecodable")
            is ContentDataError.UnknownSkill -> named("unknownSkill", "itemID" to itemID, "skill" to skill)
            is ContentDataError.DuplicateID -> named("duplicateID", "id" to id)
            is ContentDataError.UnknownWorld -> named("unknownWorld", "itemID" to itemID, "worldID" to worldID)
            is ContentDataError.EmptyTip -> named("emptyTip", "itemID" to itemID)
            is ContentDataError.LongTip -> named("longTip", "itemID" to itemID)
            is ContentDataError.EmptyGuide -> named("emptyGuide", "itemID" to itemID)
            is ContentDataError.InvalidXP -> named("invalidXP", "itemID" to itemID)
            is ContentDataError.EmptyText -> named("emptyText", "itemID" to itemID)
            is ContentDataError.UnknownAppearanceOption -> named("unknownAppearanceOption", "part" to part, "id" to id)
            is ContentDataError.MissingAppearanceOption -> named("missingAppearanceOption", "part" to part, "id" to id)
            is ContentDataError.UnknownAudience -> named("unknownAudience", "itemID" to itemID, "audience" to audience)
            is ContentDataError.UnknownLicence -> named("unknownLicence", "itemID" to itemID, "licence" to licence)
            is ContentDataError.InvalidWorldAges -> named("invalidWorldAges", "worldID" to worldID)
            is ContentDataError.WorldAgesNotInARow -> named("worldAgesNotInARow", "worldID" to worldID)
            is ContentDataError.MisplacedBeforeBirthWorld -> named("misplacedBeforeBirthWorld", "worldID" to worldID)
            is ContentDataError.AgedBeforeBirth -> named("agedBeforeBirth", "itemID" to itemID)
            is ContentDataError.NoWeeklyQuest -> named("noWeeklyQuest", "worldID" to worldID)
            is ContentDataError.InvalidTitleOrder -> named("invalidTitleOrder", "titleID" to titleID)
            is ContentDataError.MissingSkillCurve -> named("missingSkillCurve", "skill" to skill)
            is ContentDataError.InvalidSkillCurve -> named("invalidSkillCurve", "skill" to skill)
            is ContentDataError.InvalidTitleThresholds -> named("invalidTitleThresholds", "titleID" to titleID)
            is ContentDataError.UnknownGear -> named("unknownGear", "titleID" to titleID, "gearID" to gearID)
            is ContentDataError.GearWithoutTitle -> named("gearWithoutTitle", "gearID" to gearID)
            is ContentDataError.GearInTwoTitles -> named("gearInTwoTitles", "gearID" to gearID)
            is ContentDataError.WorldWithoutQuest -> named("worldWithoutQuest", "worldID" to worldID)
            is ContentDataError.WorldWithoutBoss -> named("worldWithoutBoss", "worldID" to worldID)
            is ContentDataError.BelowWorldAge -> named("belowWorldAge", "itemID" to itemID)
        }

private fun named(
    code: String,
    vararg labels: Pair<String, String>,
): Map<String, String> = mapOf("code" to code, *labels)
