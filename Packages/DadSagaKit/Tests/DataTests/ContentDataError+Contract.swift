@testable import Data

extension ContentDataError {
    /// The error as an `expected.json` of `contract/content/invalid/` names it: `code` is the case's name, then its
    /// labels (`id` for `duplicateID`, `resource` for `missingResource`). Android's validator answers with the same
    /// codes. The switch has no `default`, so a new case doesn't compile until it has a code.
    var contract: [String: String] {
        switch self {
        case .missingResource(let resource): ["code": "missingResource", "resource": resource]
        case .unknownSkill(let itemID, let skill): ["code": "unknownSkill", "itemID": itemID, "skill": skill]
        case .duplicateID(let id): ["code": "duplicateID", "id": id]
        case .unknownWorld(let itemID, let worldID): ["code": "unknownWorld", "itemID": itemID, "worldID": worldID]
        case .emptyTip(let itemID): ["code": "emptyTip", "itemID": itemID]
        case .longTip(let itemID): ["code": "longTip", "itemID": itemID]
        case .emptyGuide(let itemID): ["code": "emptyGuide", "itemID": itemID]
        case .invalidXP(let itemID): ["code": "invalidXP", "itemID": itemID]
        case .unknownLicence(let itemID, let licence): ["code": "unknownLicence", "itemID": itemID, "licence": licence]
        case .emptyText(let itemID): ["code": "emptyText", "itemID": itemID]
        case .unknownAppearanceOption(let part, let id): ["code": "unknownAppearanceOption", "part": part, "id": id]
        case .missingAppearanceOption(let part, let id): ["code": "missingAppearanceOption", "part": part, "id": id]
        case .unknownAudience(let itemID, let audience):
            ["code": "unknownAudience", "itemID": itemID, "audience": audience]
        case .invalidWorldAges(let worldID): ["code": "invalidWorldAges", "worldID": worldID]
        case .worldAgesNotInARow(let worldID): ["code": "worldAgesNotInARow", "worldID": worldID]
        case .misplacedBeforeBirthWorld(let worldID): ["code": "misplacedBeforeBirthWorld", "worldID": worldID]
        case .agedBeforeBirth(let itemID): ["code": "agedBeforeBirth", "itemID": itemID]
        case .noWeeklyQuest(let worldID): ["code": "noWeeklyQuest", "worldID": worldID]
        case .invalidTitleOrder(let titleID): ["code": "invalidTitleOrder", "titleID": titleID]
        case .missingSkillCurve(let skill): ["code": "missingSkillCurve", "skill": skill]
        case .invalidSkillCurve(let skill): ["code": "invalidSkillCurve", "skill": skill]
        case .invalidTitleThresholds(let titleID): ["code": "invalidTitleThresholds", "titleID": titleID]
        case .unknownGear(let titleID, let gearID): ["code": "unknownGear", "titleID": titleID, "gearID": gearID]
        case .gearWithoutTitle(let gearID): ["code": "gearWithoutTitle", "gearID": gearID]
        case .gearInTwoTitles(let gearID): ["code": "gearInTwoTitles", "gearID": gearID]
        case .worldWithoutQuest(let worldID): ["code": "worldWithoutQuest", "worldID": worldID]
        case .worldWithoutBoss(let worldID): ["code": "worldWithoutBoss", "worldID": worldID]
        case .belowWorldAge(let itemID): ["code": "belowWorldAge", "itemID": itemID]
        }
    }
}
