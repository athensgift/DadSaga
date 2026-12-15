import ContractCatalogSupport
import Foundation
import Testing
@testable import Data

/// `contract/content/invalid/`: content both apps must refuse, each case with the error in its `expected.json`
/// (ADR-0084 §3). Android's suite of the same name runs the same cases through its own loader and validator.
@Suite("Contract invalid content")
struct ContractInvalidContentTests {
    /// Every folder of `contract/content/invalid/`: `<code>.<variant>`, or `<code>` alone.
    static let cases = [
        "agedBeforeBirth.boss",
        "agedBeforeBirth.quest",
        "belowWorldAge.before-birth",
        "belowWorldAge.boss",
        "belowWorldAge.quest",
        "duplicateID.across-kinds",
        "duplicateID.former-id",
        "duplicateID.former-id-twice",
        "duplicateID.id",
        "duplicateID.option",
        "duplicateID.skill-curve",
        "emptyGuide",
        "emptyText.boss-badge",
        "emptyText.boss-intro",
        "emptyText.boss-title",
        "emptyText.first-title",
        "emptyText.guide-en",
        "emptyText.option",
        "emptyText.quest-description",
        "emptyText.quest-title",
        "emptyText.tip-step",
        "emptyText.tip-title",
        "emptyText.title-name",
        "emptyText.world-tagline",
        "emptyText.world-title",
        "emptyTip",
        "gearInTwoTitles",
        "gearWithoutTitle",
        "invalidSkillCurve",
        "invalidTitleOrder.gap",
        "invalidTitleOrder.starts-at-one",
        "invalidTitleThresholds.cards",
        "invalidTitleThresholds.first",
        "invalidTitleThresholds.xp",
        "invalidWorldAges.before-birth-with-ages",
        "invalidWorldAges.no-ages",
        "invalidWorldAges.only-a-last-month",
        "invalidXP.boss",
        "invalidXP.first",
        "invalidXP.quest",
        "longTip",
        "misplacedBeforeBirthWorld.not-first",
        "misplacedBeforeBirthWorld.second",
        "missingAppearanceOption",
        "missingAppearanceOption.child",
        "missingSkillCurve",
        "noWeeklyQuest",
        "noWeeklyQuest.only-weekly-is-retired",
        "undecodable.fraction",
        "undecodable.missing-key",
        "undecodable.quoted-number",
        "unknownAppearanceOption.child-id",
        "unknownAppearanceOption.child-part",
        "unknownAppearanceOption.id",
        "unknownAppearanceOption.part",
        "unknownAudience.boss",
        "unknownAudience.quest",
        "unknownGear",
        "unknownSkill.boss",
        "unknownSkill.curve",
        "unknownSkill.gear",
        "unknownSkill.quest",
        "unknownWorld.boss",
        "unknownWorld.quest",
        "worldAgesNotInARow.ends-before-it-starts",
        "worldAgesNotInARow.gap",
        "worldAgesNotInARow.open-before-the-last",
        "worldAgesNotInARow.overlap",
        "worldWithoutBoss",
        "worldWithoutQuest"
    ]

    static func code(of invalidCase: String) -> String {
        String(invalidCase.prefix { $0 != "." })
    }

    @Test("Given an invalid case laid over the fixture catalog, when loading, then it is refused with its expected error",
          arguments: cases)
    func refused(invalidCase: String) async throws {
        let expected = try ContractCatalog.expectedError(of: invalidCase)
        #expect(expected["code"] == Self.code(of: invalidCase))
        do {
            _ = try await ContractCatalog.load(overlay: "invalid/\(invalidCase)")
            Issue.record("\(invalidCase) loaded")
        } catch let error as ContentDataError {
            #expect(error.contract == expected)
        } catch is DecodingError {
            // What a decoder says about a broken file differs between the two apps: one code, no labels.
            #expect(expected == ["code": "undecodable"])
        }
    }

    @Test("Given the invalid cases, when listing their folders, then they are the cases this suite runs, no more and no fewer")
    func everyFolderIsACase() throws {
        #expect(try ContractCatalog.cases("invalid") == Self.cases.sorted())
    }

    /// `missingResource` is packaging and `unknownLicence` is the film music: neither is content of the catalog.
    /// The list is written here, not read from the enum: a new error needs its code added to
    /// `ContentDataError+Contract.swift` to compile, and its case added here by hand.
    @Test("Given the invalid cases, when listing their codes, then they are the content errors listed here and a broken file")
    func casesCoverTheListedCodes() {
        #expect(Set(Self.cases.map(Self.code)) == [
            "agedBeforeBirth",
            "belowWorldAge",
            "duplicateID",
            "emptyGuide",
            "emptyText",
            "emptyTip",
            "gearInTwoTitles",
            "gearWithoutTitle",
            "invalidSkillCurve",
            "invalidTitleOrder",
            "invalidTitleThresholds",
            "invalidWorldAges",
            "invalidXP",
            "longTip",
            "misplacedBeforeBirthWorld",
            "missingAppearanceOption",
            "missingSkillCurve",
            "noWeeklyQuest",
            "unknownAppearanceOption",
            "unknownAudience",
            "unknownGear",
            "unknownSkill",
            "unknownWorld",
            "worldAgesNotInARow",
            "worldWithoutBoss",
            "worldWithoutQuest",
            "undecodable"
        ])
    }

    @Test("Given an invalid case, when reading its folder, then it holds only resource files that differ from the catalog's",
          arguments: cases)
    func holdsOnlyItsDefect(invalidCase: String) throws {
        let files = try ContractCatalog.files(of: "invalid/\(invalidCase)")
        #expect(!files.isEmpty)
        for file in files {
            #expect(ContractCatalog.resources.contains((file as NSString).deletingPathExtension), "\(file)")
            #expect(try !ContractCatalog.isUnchanged(file, of: "invalid/\(invalidCase)"), "\(file)")
        }
    }
}
