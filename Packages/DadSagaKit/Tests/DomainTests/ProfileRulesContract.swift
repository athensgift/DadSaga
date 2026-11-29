import ContractDomainSupport
import ContractTestSupport
import Domain
import Foundation

/// `contract/rules/profile-rules.json`: what makes a profile or an edit acceptable before it is stored (ADR-0053,
/// ADR-0065 §4, ADR-0069). A case that passes writes the answer, one that doesn't writes its `error`: the error's
/// `code`, and for `unknownHeroClass` the `id` refused. The hero classes are written into each case as their ids and
/// former ids, the only fields the rules read.
struct ProfileRulesContract: Codable, Equatable {
    struct ErrorCase: Codable, Equatable {
        let code: String
        let id: String?

        init(code: String, id: String?) {
            self.code = code
            self.id = id
        }

        init(_ error: ProfileValidationError) {
            switch error {
            case .noChildren: (code, id) = ("noChildren", nil)
            case .tooManyChildren: (code, id) = ("tooManyChildren", nil)
            case .emptyChildName: (code, id) = ("emptyChildName", nil)
            case .birthDateInFuture: (code, id) = ("birthDateInFuture", nil)
            case .unknownHeroClass(let heroClassID): (code, id) = ("unknownHeroClass", heroClassID)
            }
        }
    }

    struct HeroClassCase: Codable, Equatable {
        let id: String
        let formerIDs: [String]
    }

    /// A `HeroEdit`, each part by raw value; a missing key leaves the stored value. `beard: "none"` is a part set.
    struct HeroEditCase: Codable, Equatable {
        let heroClassID: String?
        let dadSkinTone: String?
        let hair: String?
        let hairColor: String?
        let beard: String?
        let glasses: String?

        init(_ edit: HeroEdit) {
            heroClassID = edit.heroClassID
            dadSkinTone = edit.dadSkinTone?.rawValue
            hair = edit.hair?.rawValue
            hairColor = edit.hairColor?.rawValue
            beard = edit.beard?.rawValue
            glasses = edit.glasses?.rawValue
        }
    }

    struct Profile: Codable, Equatable {
        let name: String
        let today: String
        let children: [ChildCase]
        let heroClassID: String
        let heroClasses: [HeroClassCase]
        let validChildren: [ChildCase]?
        let error: ErrorCase?
    }

    struct Edit: Codable, Equatable {
        let name: String
        let today: String
        let family: [ChildCase]
        let edit: EditCase
        let validated: EditCase?
        let error: ErrorCase?
    }

    struct Size: Codable, Equatable {
        let count: Int
        let added: Int
        let error: ErrorCase?
    }

    struct HeroEditCheck: Codable, Equatable {
        let name: String
        let edit: HeroEditCase
        let heroClasses: [HeroClassCase]
        let validated: HeroEditCase?
        let error: ErrorCase?
    }

    let profiles: [Profile]
    let edits: [Edit]
    let sizes: [Size]
    let heroEdits: [HeroEditCheck]

    static let today = CalendarDay.day(2026, 11, 21)

    /// `h-bold` was `h-brave` before a rename; the rules check the current id only.
    static let heroClasses = [
        HeroClass(id: "h-bold", order: 1, title: text, tagline: text, look: "bold", formerIDs: ["h-brave"]),
        HeroClass(id: "h-calm", order: 2, title: text, tagline: text, look: "calm")
    ]

    private static let text = LocalizedText(el: "x", en: "x")

    static func recorded() throws -> ProfileRulesContract {
        let classes = heroClasses.map { HeroClassCase(id: $0.id, formerIDs: $0.formerIDs) }
        return ProfileRulesContract(
            profiles: try profileCases().map { name, children, hero in
                let profile = PlayerProfile(id: try ContractChildren.id(0), children: children, heroClassID: hero)
                let outcome = Result { try ProfileRules.validated(profile, on: today, heroClasses: heroClasses) }
                return Profile(
                    name: name, today: today.contractText, children: children.map(ChildCase.init), heroClassID: hero,
                    heroClasses: classes, validChildren: try? outcome.get().children.map(ChildCase.init),
                    error: error(outcome)
                )
            },
            edits: try editCases().map { name, family, edit in
                let outcome = Result { try ProfileRules.validated(edit, for: family, on: today) }
                return Edit(
                    name: name, today: today.contractText, family: family.map(ChildCase.init), edit: EditCase(edit),
                    validated: try? EditCase(outcome.get()), error: error(outcome)
                )
            },
            sizes: sizeCases.map { count, added in
                Size(count: count, added: added,
                     error: error(Result { try ProfileRules.checkSize(ofFamily: count, adding: added) }))
            },
            heroEdits: heroEditCases.map { name, edit, known in
                let outcome = Result { try ProfileRules.validated(edit, heroClasses: known) }
                return HeroEditCheck(
                    name: name, edit: HeroEditCase(edit),
                    heroClasses: known.map { HeroClassCase(id: $0.id, formerIDs: $0.formerIDs) },
                    validated: try? HeroEditCase(outcome.get()), error: error(outcome)
                )
            }
        )
    }

    private static func error<Value>(_ outcome: Result<Value, any Error>) -> ErrorCase? {
        guard case .failure(let error) = outcome else { return nil }
        return (error as? ProfileValidationError).map(ErrorCase.init) ?? ErrorCase(code: "notAProfileError", id: "\(error)")
    }
}

// MARK: The cases

extension ProfileRulesContract {

    private static func kid(_ number: Int, _ name: String = "Λένα", born: String? = "2025-03-01") throws -> Child {
        try ContractChildren.kid(number, name, born: born)
    }

    /// Foundation's list (contract/README.md, "Names"), in two halves.
    private static let listedFirst = "\u{9}\u{A}\u{B}\u{C}\u{D}\u{20}\u{85}\u{A0}\u{1680}\u{2000}\u{2001}\u{2002}\u{2003}"
    private static let listedSecond = "\u{2004}\u{2005}\u{2006}\u{2007}\u{2008}\u{2009}\u{200A}"
        + "\u{200B}\u{2028}\u{2029}\u{202F}\u{205F}\u{3000}"

    /// A child for each of `characters`, with it before and after the name.
    private static func neighbours(_ characters: String...) throws -> [Child] {
        try characters.enumerated().map { index, character in try kid(index + 1, character + "Ίρις" + character) }
    }

    private static func renamedBlank(_ child: Child) -> Child {
        var child = child
        child.name = "\t"
        return child
    }

    private static func children(_ count: Int, from first: Int = 1) throws -> [Child] {
        try (first..<first + count).map { try kid($0, "Παιδί \($0)") }
    }

    // swiftlint:disable large_tuple function_body_length
    /// Names trimmed as Foundation trims them (contract/README.md, "Names"), where Kotlin's `trim()` and Java's
    /// `strip()` and `trim()` part from it; one to four children; a day after today, today itself, none; the hero by its
    /// current id; and which error wins when a profile has two.
    private static func profileCases() throws -> [(String, [Child], String)] {
        [
            ("bornToday", [try kid(1, born: "2026-11-21")], "h-bold"),
            ("trimmed", [try kid(1, "  Νίκος \n"), try kid(2, "\tΆννα", born: "2023-05-04")], "h-bold"),
            ("noBreakSpaces", [try kid(1, "\u{A0}Ίρις\u{A0}"), try kid(2, "\u{2007}Ίρις\u{202F}")], "h-bold"),
            ("ideographicSpaces", [try kid(1, "\u{3000}Ίρις\u{3000}")], "h-bold"),
            ("lineAndParagraphSeparators", [try kid(1, "Ίρις\u{2028}"), try kid(2, "\u{2029}Ίρις")], "h-bold"),
            ("nextLine", [try kid(1, "\u{85}Ίρις")], "h-bold"),
            ("controlCharactersKept", [try kid(1, "\u{1F}Ίρις"), try kid(2, "Ίρις\u{1C}")], "h-bold"),
            ("zeroWidthSpaceTrimmed", [try kid(1, "\u{200B}Ίρις"), try kid(2, "Ίρις\u{200B}")], "h-bold"),
            ("otherFormatCharactersKept",
             [try kid(1, "Ίρις\u{FEFF}"), try kid(2, "\u{180E}Ίρις"), try kid(3, "\u{2060}Ίρις"),
              try kid(4, "Ίρις\u{200C}")],
             "h-bold"),
            ("onlyAZeroWidthSpace", [try kid(1, "\u{200B}")], "h-bold"),
            ("combiningMarkAfterASpace", [try kid(1, "Ίρις \u{301}")], "h-bold"),
            // Every character of the list, before and after a name; and every neighbour of one, which is kept.
            ("everyListedCharacterAround",
             [try kid(1, listedFirst + "Ίρις" + listedSecond), try kid(2, listedSecond + "Ίρις" + listedFirst)],
             "h-bold"),
            ("neighboursKept1", try neighbours("\u{8}", "\u{E}", "\u{84}", "\u{86}"), "h-bold"),
            ("neighboursKept2", try neighbours("\u{9F}", "\u{A1}", "\u{167F}", "\u{1681}"), "h-bold"),
            ("neighboursKept3", try neighbours("\u{1FFF}", "\u{200C}", "\u{200D}", "\u{2027}"), "h-bold"),
            ("neighboursKept4", try neighbours("\u{202A}", "\u{202E}", "\u{2030}", "\u{205E}"), "h-bold"),
            ("neighboursKept5", try neighbours("\u{2060}", "\u{2FFF}", "\u{3001}"), "h-bold"),
            ("onlyAControlCharacter", [try kid(1, "\u{1F}")], "h-bold"),
            ("onlySpaces", [try kid(1, "   ")], "h-bold"),
            ("onlyNextLine", [try kid(1, "\u{85}")], "h-bold"),
            ("onlyNoBreakSpace", [try kid(1, "\u{A0}")], "h-bold"),
            ("empty", [try kid(1, "")], "h-bold"),
            ("noChildren", [], "h-bold"),
            ("four", try children(4), "h-bold"),
            ("five", try children(5), "h-bold"),
            ("bornTomorrow", [try kid(1, born: "2026-11-22")], "h-bold"),
            ("notBornYet", [try kid(1, born: nil)], "h-calm"),
            ("unknownHero", [try kid(1)], "nope"),
            ("formerHeroID", [try kid(1)], "h-brave"),
            ("blankNameAndFutureDay", [try kid(1, " ", born: "2026-12-01")], "h-bold"),
            ("futureDayThenBlankName", [try kid(1, born: "2026-12-01"), try kid(2, " ")], "h-bold"),
            ("blankNameAndUnknownHero", [try kid(1, " ")], "nope"),
            ("fiveAndUnknownHero", try children(5), "nope"),
            ("noneAndUnknownHero", [], "nope"),
            ("fiveWithTheFifthBlank", try children(4) + [try kid(5, "\n")], "h-bold")
        ]
    }

    // MARK: Edits

    /// Every case of `ProfileRulesTests`; a birth day cleared (back to not born yet, ADR-0053); a field the edit
    /// doesn't set is neither checked nor trimmed; an added id already in a family of four (not an addition); a
    /// change to a child no longer there; an empty family given one (ADR-0069) or only a partner answer; an empty
    /// edit; an added child checked before a changed one.
    private static func editCases() throws -> [(String, [Child], FamilyEdit)] {
        let four = try children(4)
        let five = try children(5)
        let one = [try kid(1)]
        var renamed = five[0]
        renamed.name = "Ίρις"
        var blank = one[0]
        blank.name = "  "
        var padded = one[0]
        padded.name = " Ίρις "
        let storedLater = [try kid(1, born: "2026-11-22")]
        var moved = storedLater[0]
        moved.birthDay = .day(2026, 11, 23)
        var renamedLater = storedLater[0]
        renamedLater.name = "Ίρις"
        var cleared = one[0]
        cleared.birthDay = nil
        let nameless = [try kid(1, "")]
        var regendered = nameless[0]
        regendered.gender = .boy
        var paddedRegendered = one[0]
        paddedRegendered.name = " Ίρις "
        paddedRegendered.gender = .boy
        var sameID = four[2]
        sameID.name = "Άλλο"
        var future = one[0]
        future.birthDay = .day(2026, 12, 1)
        return [
            ("addingPastFour", four, FamilyEdit(added: [try kid(9)])),
            ("renameInFive", five,
             FamilyEdit(changed: [ChildEdit(child: renamed, fields: [.name])], hasPartner: false)),
            ("removeOneOfFive", five, FamilyEdit(removedIDs: [five[4].id])),
            ("removeTwoAddOne", five, FamilyEdit(added: [try kid(9, "Νέα")], removedIDs: [five[0].id, five[1].id])),
            ("removeEveryone", Array(four.prefix(2)), FamilyEdit(removedIDs: Set(four.prefix(2).map(\.id)))),
            ("blankAdded", one, FamilyEdit(added: [try kid(9, " ")])),
            ("blankRename", one, FamilyEdit(changed: [ChildEdit(child: blank, fields: [.name])])),
            ("paddedRename", one, FamilyEdit(changed: [ChildEdit(child: padded, fields: [.name])])),
            ("paddedAdded", one, FamilyEdit(added: [try kid(9, "\u{3000}Νέα\u{85}")])),
            ("birthDayMovedPastToday", storedLater,
             FamilyEdit(changed: [ChildEdit(child: moved, fields: [.birthDay])])),
            ("renameBesideAStoredLaterDay", storedLater,
             FamilyEdit(changed: [ChildEdit(child: renamedLater, fields: [.name])])),
            ("birthDayCleared", one, FamilyEdit(changed: [ChildEdit(child: cleared, fields: [.birthDay])])),
            ("genderOfANamelessChild", nameless,
             FamilyEdit(changed: [ChildEdit(child: regendered, fields: [.gender])])),
            ("untouchedNameNotTrimmed", one,
             FamilyEdit(changed: [ChildEdit(child: paddedRegendered, fields: [.gender])])),
            ("addedIDAlreadyInFour", four, FamilyEdit(added: [sameID])),
            ("changeToAChildGone", one,
             FamilyEdit(changed: [ChildEdit(child: try kid(7, "Νικόλας"), fields: [.name])])),
            ("emptyFamilyGivenOne", [], FamilyEdit(added: [try kid(9, "Νέα", born: nil)])),
            ("emptyFamilyPartnerOnly", [], FamilyEdit(hasPartner: true)),
            ("emptyEdit", one, FamilyEdit()),
            ("addedFutureBeforeChangedBlank", one,
             FamilyEdit(added: [try kid(9, born: "2026-12-01")],
                        changed: [ChildEdit(child: blank, fields: [.name])])),
            ("changedFutureAfterAddedBlank", one,
             FamilyEdit(added: [try kid(9, " ")], changed: [ChildEdit(child: future, fields: [.birthDay])])),
            ("blankAddedPastFour", four, FamilyEdit(added: [try kid(9, " ")])),
            // Checked before they are applied, so an edit that won't land is still refused.
            ("blankRenameOfAChildGone", one,
             FamilyEdit(changed: [ChildEdit(child: try kid(7, " "), fields: [.name])])),
            ("futureDayOfAChildGone", one,
             FamilyEdit(changed: [ChildEdit(child: try kid(7, born: "2026-12-01"), fields: [.birthDay])])),
            ("blankNameOnAnAddedIDAlreadyThere", four, FamilyEdit(added: [renamedBlank(four[1])]))
        ]
    }
    // swiftlint:enable large_tuple function_body_length

    // MARK: Sizes and the hero

    private static let sizeCases = [(4, 1), (4, 4), (5, 1), (6, 2), (5, 0), (6, 0), (0, 0), (1, 1), (0, 1)]

    // swiftlint:disable:next large_tuple
    private static let heroEditCases: [(String, HeroEdit, [HeroClass])] = [
        ("noHeroNoClasses", HeroEdit(), []),
        ("lookOnlyNoClasses", HeroEdit(beard: DadAppearance.Beard.none, glasses: DadAppearance.Glasses.none), []),
        ("currentID", HeroEdit(heroClassID: "h-bold"), heroClasses),
        ("unknownID", HeroEdit(heroClassID: "nope"), heroClasses),
        ("formerID", HeroEdit(heroClassID: "h-brave"), heroClasses),
        ("emptyID", HeroEdit(heroClassID: ""), heroClasses),
        ("everyPart",
         HeroEdit(heroClassID: "h-calm", dadSkinTone: .mediumDark, hair: .curly, hairColor: .grey, beard: .short,
                  glasses: .round),
         heroClasses)
    ]
}
