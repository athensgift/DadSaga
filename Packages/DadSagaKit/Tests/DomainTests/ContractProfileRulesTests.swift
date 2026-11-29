import ContractTestSupport
import Domain
import Foundation
import Testing

/// `contract/rules/profile-rules.json`, replayed by Android's suite of the same name. The other tests are the record's
/// own checklist. `.serialized`, as a suite that records (ADR-0084 §3).
@Suite("Contract profile rules", .serialized)
struct ContractProfileRulesTests {
    /// The one test that writes `contract/rules/profile-rules.json`.
    @Test("Given profiles, edits, sizes and hero edits, when validating them, then each is what the file records")
    func recordedRules() throws {
        try Contract.check(try ProfileRulesContract.recorded(), at: "rules/profile-rules.json")
    }

    @Test("Given the recorded cases, when reading them, then each passes or fails, never both, and every error is there")
    func everyOutcome() throws {
        let rules = try ProfileRulesContract.recorded()
        for profile in rules.profiles {
            #expect((profile.validChildren == nil) != (profile.error == nil), "\(profile.name)")
        }
        for edit in rules.edits {
            #expect((edit.validated == nil) != (edit.error == nil), "\(edit.name)")
        }
        let errors = rules.profiles.compactMap(\.error) + rules.edits.compactMap(\.error)
            + rules.sizes.compactMap(\.error) + rules.heroEdits.compactMap(\.error)
        #expect(Set(errors.map(\.code))
            == ["noChildren", "tooManyChildren", "emptyChildName", "birthDateInFuture", "unknownHeroClass"])
        #expect(rules.sizes.contains { $0.error == nil } && rules.heroEdits.contains { $0.error == nil })
    }

    @Test("Given names where Kotlin's trim and Foundation part, when validating, then Foundation's answer is recorded")
    func namesFoundationTrims() throws {
        let profiles = try ProfileRulesContract.recorded().profiles
        func names(_ name: String) throws -> [String] {
            let profile = try #require(profiles.first { $0.name == name })
            return try #require(profile.validChildren).map(\.name)
        }
        #expect(try names("nextLine") == ["Ίρις"])
        #expect(try names("controlCharactersKept") == ["\u{1F}Ίρις", "Ίρις\u{1C}"])
        #expect(try names("noBreakSpaces") == ["Ίρις", "Ίρις"])
        #expect(try names("onlyAControlCharacter") == ["\u{1F}"])
        #expect(try names("trimmed") == ["Νίκος", "Άννα"])
        // CoreFoundation's list, not the Zs category: U+200B is trimmed, U+180E and U+FEFF are kept.
        #expect(try names("zeroWidthSpaceTrimmed") == ["Ίρις", "Ίρις"])
        #expect(try names("otherFormatCharactersKept")
            == ["Ίρις\u{FEFF}", "\u{180E}Ίρις", "\u{2060}Ίρις", "Ίρις\u{200C}"])
        #expect(try names("combiningMarkAfterASpace") == ["Ίρις \u{301}"])
        #expect(try names("everyListedCharacterAround") == ["Ίρις", "Ίρις"])
        for name in ["onlyNextLine", "onlyAZeroWidthSpace"] {
            #expect(profiles.first { $0.name == name }?.error?.code == "emptyChildName", "\(name)")
        }
    }

    /// The list contract/README.md states and Android's `ProfileRules` trims by: if Foundation's set ever changes,
    /// this fails before a golden drifts.
    @Test("Given every Unicode scalar, when the rules trim a name, then exactly the README's list is dropped")
    func foundationsWhitespaceList() {
        // Through the rule itself, so the list is the one `ProfileRules` trims by, not only Foundation's.
        let today = ProfileRulesContract.today
        let trimmed = (0...0x10FFFF).compactMap(Unicode.Scalar.init).filter { scalar in
            var name = String.UnicodeScalarView()
            name.append("a")
            name.append(scalar)
            let edit = FamilyEdit(added: [Child(name: String(name), birthDay: nil)])
            return (try? ProfileRules.validated(edit, for: [], on: today))?.added.first?.name == "a"
        }
        let expected = Array(0x09...0x0D) + [0x20, 0x85, 0xA0, 0x1680] + Array(0x2000...0x200B)
            + [0x2028, 0x2029, 0x202F, 0x205F, 0x3000]
        #expect(trimmed.map(\.value) == expected.map(UInt32.init))
    }

    @Test("Given a profile with two problems, when validating, then the error checked first in Swift's order is recorded")
    func whichErrorWins() throws {
        let profiles = try ProfileRulesContract.recorded().profiles
        let expected = [
            "blankNameAndFutureDay": "emptyChildName", "futureDayThenBlankName": "birthDateInFuture",
            "blankNameAndUnknownHero": "emptyChildName", "fiveAndUnknownHero": "tooManyChildren",
            "noneAndUnknownHero": "noChildren", "fiveWithTheFifthBlank": "emptyChildName"
        ]
        for (name, code) in expected {
            #expect(profiles.first { $0.name == name }?.error?.code == code, "\(name)")
        }
    }

    @Test("Given a former hero id, when validating it, then it is refused: the check is by the current id")
    func formerHeroIDRefused() throws {
        let heroEdits = try ProfileRulesContract.recorded().heroEdits
        let former = try #require(heroEdits.first { $0.name == "formerID" })
        #expect(former.error == ProfileRulesContract.ErrorCase(code: "unknownHeroClass", id: "h-brave"))
        #expect(heroEdits.first { $0.name == "lookOnlyNoClasses" }?.validated?.beard == "none")
    }
}
