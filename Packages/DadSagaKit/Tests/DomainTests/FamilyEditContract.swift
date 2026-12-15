import ContractDomainSupport
import ContractTestSupport
import Domain
import Foundation

/// A `FamilyEdit` as the goldens write one. A set is written ascending: `removedIDs` by `uuidString`, a change's
/// `fields` by name (`accessory`, `birthDay`, `gender`, `glasses`, `hair`, `hairColor`, `name`, `skinTone`).
/// `added` and `changed` keep their order; a missing
/// `hasPartner` is the partner answer unchanged.
struct EditCase: Codable, Equatable {
    struct Change: Codable, Equatable {
        let child: ChildCase
        let fields: [String]
    }

    let added: [ChildCase]
    let removedIDs: [String]
    let changed: [Change]
    let hasPartner: Bool?

    static let fieldNames: [ChildField: String] = [
        .name: "name", .birthDay: "birthDay", .gender: "gender", .skinTone: "skinTone", .hair: "hair",
        .hairColor: "hairColor", .accessory: "accessory", .glasses: "glasses"
    ]

    init(_ edit: FamilyEdit) {
        added = edit.added.map(ChildCase.init)
        removedIDs = edit.removedIDs.map(\.uuidString).sorted()
        changed = edit.changed.map { change in
            Change(child: ChildCase(change.child), fields: change.fields.compactMap { Self.fieldNames[$0] }.sorted())
        }
        hasPartner = edit.hasPartner
    }

    func edit() throws -> FamilyEdit {
        FamilyEdit(
            added: try added.map { try $0.child() },
            removedIDs: Set(try removedIDs.map(ContractValues.uuid)),
            changed: try changed.map { change in
                ChildEdit(child: try change.child.child(), fields: Set(try change.fields.map(Self.field)))
            },
            hasPartner: hasPartner
        )
    }

    private static func field(_ name: String) throws -> ChildField {
        guard let field = fieldNames.first(where: { $0.value == name })?.key else { throw ContractValueError(text: name) }
        return field
    }
}

/// The children the two goldens are made of: fixed ids whose top bit is set and clear by turns (`F1`, `0A`, `8B`…), so
/// an order by Java's `UUID.compareTo`, which compares signed halves, would differ from the string's.
enum ContractChildren {
    private static let prefixes = ["F1", "0A", "8B", "3C", "D4", "5E", "A6", "17", "C8", "29"]

    static func id(_ number: Int) throws -> UUID {
        try ContractValues.uuid(String(format: "%@000000-0000-4000-8000-%012X", prefixes[number % prefixes.count],
                                       number + 0xC0))
    }

    static func kid(
        _ number: Int, _ name: String = "Λένα", born: String? = "2025-03-01", gender: Gender = .girl,
        skinTone: SkinTone = .light
    ) throws -> Child {
        Child(id: try id(number), name: name, birthDay: try born.map(CalendarDay.init(contract:)), gender: gender,
              skinTone: skinTone)
    }
}

/// `contract/rules/family-edits.json`: what "My family" sends, the difference from what it showed (ADR-0065 §4), and
/// that difference laid on the family as it stands.
struct FamilyEditContract: Codable, Equatable {
    struct Difference: Codable, Equatable {
        let name: String
        let shown: [ChildCase]
        let shownHasPartner: Bool
        let edited: [ChildCase]
        let editedHasPartner: Bool
        let edit: EditCase
        let isEmpty: Bool
    }

    struct Applied: Codable, Equatable {
        let name: String
        let edit: EditCase
        let family: [ChildCase]
        let result: [ChildCase]
    }

    let differences: [Difference]
    let applied: [Applied]

    static func recorded() throws -> FamilyEditContract {
        FamilyEditContract(
            differences: try differenceCases().map { name, shown, shownHasPartner, edited, editedHasPartner in
                let edit = FamilyEdit(shown: shown, hasPartner: shownHasPartner, edited: edited,
                                      hasPartner: editedHasPartner)
                return Difference(
                    name: name, shown: shown.map(ChildCase.init), shownHasPartner: shownHasPartner,
                    edited: edited.map(ChildCase.init), editedHasPartner: editedHasPartner, edit: EditCase(edit),
                    isEmpty: edit.isEmpty
                )
            },
            applied: try appliedCases().map { name, edit, family in
                Applied(name: name, edit: EditCase(edit), family: family.map(ChildCase.init),
                        result: edit.applied(to: family).map(ChildCase.init))
            }
        )
    }

    /// The girl `child` with every field another.
    private static func everyFieldChanged(_ child: Child) -> Child {
        Child(id: child.id, name: "Ελένη", birthDay: nil, gender: .boy, skinTone: .dark,
              look: ChildLook(hair: .short, hairColor: .brown, accessory: .bow, glasses: .round))
    }

    private static let lookFields: Set<ChildField> = [.hair, .hairColor, .accessory, .glasses]
    private static let wholeLook = ChildLook(hair: .ponytail, hairColor: .blond, accessory: .clip, glasses: .square)

    private static func styled(_ child: Child, _ look: ChildLook) -> Child {
        var child = child
        child.look = look
        return child
    }

    private static func renamed(_ child: Child, _ name: String) -> Child {
        var child = child
        child.name = name
        return child
    }

    // swiftlint:disable large_tuple
    /// Every case of `FamilyEditTests`; reordered only (no change: "My family" never reorders); every field of one
    /// child; a child removed and a new one of the same name added; a duplicated id in `shown`, the first kept, in
    /// both orders; one new child listed twice; a name as NFC shown and as NFD saved; a look chosen whole, one part
    /// changed, one set back to not chosen, an accessory of none, kept through a rename, and on a new child; all
    /// eight fields at once.
    private static func differenceCases() throws -> [(String, [Child], Bool, [Child], Bool)] {
        let lena = try ContractChildren.kid(1, "Λένα", born: "2025-03-01", gender: .girl, skinTone: .light)
        let nikos = try ContractChildren.kid(2, "Νίκος", born: nil, gender: .boy, skinTone: .mediumLight)
        let iris = try ContractChildren.kid(3, "Ίρις", born: nil, gender: .boy, skinTone: .mediumLight)
        var born = nikos
        born.birthDay = .day(2026, 11, 1)
        var notBorn = lena
        notBorn.birthDay = nil
        var toned = nikos
        toned.gender = .girl
        toned.skinTone = .dark
        let everything = Child(id: lena.id, name: "Ελένη", birthDay: .day(2025, 4, 2), gender: .boy, skinTone: .dark)
        let irisNFC = try ContractChildren.kid(5, "\u{38A}ρις", born: nil)
        var irisNFD = irisNFC
        irisNFD.name = "\u{399}\u{301}ρις"
        var regenderedNFD = irisNFD
        regenderedNFD.gender = .boy
        let look = ChildLook(hair: .pigtails, hairColor: .darkBlond, accessory: .headband, glasses: .square)
        var (otherHair, noGlasses) = (look, look)
        otherHair.hair = .little
        noGlasses.glasses = nil
        let lenaAgain = try ContractChildren.kid(4, "Λένα", born: "2025-03-01", gender: .girl, skinTone: .light)
        return [
            ("nothingChanged", [lena, nikos], true, [lena, nikos], true),
            ("oneRename", [lena, nikos], true, [renamed(lena, "Ελένη"), nikos], true),
            ("birthDays", [lena, nikos], true, [notBorn, born], true),
            ("genderAndTone", [nikos], true, [toned], true),
            ("addRemovePartner", [lena, nikos], true, [lena, iris], false),
            ("partnerUnchangedAtNo", [lena], false, [lena], false),
            ("partnerBackToYes", [lena], false, [lena], true),
            ("reorderedOnly", [lena, nikos], true, [nikos, lena], true),
            ("everyField", [lena, nikos], true, [everything, nikos], true),
            ("removedAndSameNameAdded", [lena], true, [lenaAgain], true),
            ("duplicateInShownSameAsFirst", [lena, renamed(lena, "Ελένη")], true, [lena], true),
            ("duplicateInShownSameAsSecond", [lena, renamed(lena, "Ελένη")], true, [renamed(lena, "Ελένη")], true),
            ("newChildTwice", [lena], true, [lena, iris, iris], true),
            ("everyoneRemoved", [lena, nikos], true, [], true),
            ("fromEmpty", [], true, [iris], true),
            // Swift's `!=` compares by canonical equivalence: a name as NFC and as NFD is one name, no change.
            ("nameAsNFD", [irisNFC], true, [irisNFD], true),
            ("nameAsNFDAndGender", [irisNFC], true, [regenderedNFD], true),
            ("lookChosen", [lena, nikos], true, [styled(lena, look), nikos], true),
            ("onePartOfALook", [styled(lena, look)], true, [styled(lena, otherHair)], true),
            ("partSetBack", [styled(lena, look)], true, [styled(lena, noGlasses)], true),
            ("accessoryOfNone", [lena], true, [styled(lena, ChildLook(accessory: .off))], true),
            ("renamedWithALook", [styled(lena, look)], true, [renamed(styled(lena, look), "Ελένη")], true),
            ("newChildWithALook", [lena], true, [lena, styled(iris, ChildLook(hair: .curly))], true),
            ("everyFieldAndTheLook", [lena], true, [everyFieldChanged(lena)], true)
        ]
    }

    /// Every `applied` case of `FamilyEditTests`; one id added twice (the first lands); an id removed and added (not
    /// added); a removed id not in the family; two changes for one child (the last); removing everyone; adding to an
    /// empty family; changes listed in another order than the family's (the family's order stays); one part of a look
    /// over a look changed meanwhile, parts set back to not chosen, and a whole look set and set back.
    private static func appliedCases() throws -> [(String, FamilyEdit, [Child])] {
        let lena = try ContractChildren.kid(1, "Λένα", born: "2025-03-01", gender: .girl, skinTone: .light)
        let nikos = try ContractChildren.kid(2, "Νίκος", born: nil, gender: .boy, skinTone: .mediumLight)
        let iris = try ContractChildren.kid(3, "Ίρις", born: nil, gender: .boy, skinTone: .mediumLight)
        let mine = FamilyEdit(shown: [lena, nikos], hasPartner: true, edited: [renamed(lena, "Ελένη"), nikos],
                              hasPartner: true)
        var myLena = lena
        myLena.name = "Ελένη"
        myLena.skinTone = .dark
        var storedLena = lena
        storedLena.gender = .boy
        var firstChange = lena
        firstChange.name = "Α"
        firstChange.gender = .boy
        return [
            ("overAChangedFamily", mine, [lena, renamed(nikos, "Νικόλας"), iris]),
            ("changeToAChildGoneAndAddedIDThere",
             FamilyEdit(added: [lena], changed: [ChildEdit(child: renamed(nikos, "Νικόλας"), fields: [.name])]),
             [lena]),
            ("onlyNamedFields", FamilyEdit(changed: [ChildEdit(child: myLena, fields: [.name])]), [storedLena]),
            ("everyNamedField",
             FamilyEdit(changed: [ChildEdit(child: myLena, fields: [.name, .birthDay, .gender, .skinTone])]),
             [storedLena]),
            ("oneIDAddedTwice", FamilyEdit(added: [iris, renamed(iris, "Ίριδα")]), [lena]),
            ("removedAndAdded", FamilyEdit(added: [renamed(nikos, "Νικόλας")], removedIDs: [nikos.id]), [lena, nikos]),
            ("removedAndAddedNotThere", FamilyEdit(added: [iris], removedIDs: [iris.id]), [lena]),
            ("removedNotInFamily", FamilyEdit(removedIDs: [iris.id]), [lena, nikos]),
            ("twoChangesForOneChild",
             FamilyEdit(changed: [ChildEdit(child: firstChange, fields: [.name, .gender]),
                                  ChildEdit(child: renamed(lena, "Β"), fields: [.name])]),
             [lena]),
            ("removingEveryone", FamilyEdit(removedIDs: [lena.id, nikos.id]), [lena, nikos]),
            ("addingToEmpty", FamilyEdit(added: [iris, lena]), []),
            ("changesInAnotherOrder",
             FamilyEdit(changed: [ChildEdit(child: renamed(nikos, "Νικόλας"), fields: [.name]),
                                  ChildEdit(child: renamed(lena, "Ελένη"), fields: [.name])]),
             [lena, nikos]),
            ("nothing", FamilyEdit(), [lena, nikos]),
            ("onePartOfALook",
             FamilyEdit(changed: [ChildEdit(child: styled(lena, ChildLook(hair: .afro)), fields: [.hair])]),
             [styled(lena, ChildLook(hair: .long, hairColor: .red, glasses: .round))]),
            ("partsSetBack",
             FamilyEdit(changed: [ChildEdit(child: lena, fields: [.accessory, .hairColor])]),
             [styled(lena, ChildLook(hair: .braids, hairColor: .black, accessory: .off))]),
            ("wholeLook", FamilyEdit(changed: [ChildEdit(child: styled(lena, wholeLook), fields: lookFields)]), [lena]),
            ("wholeLookSetBack", FamilyEdit(changed: [ChildEdit(child: lena, fields: lookFields)]),
             [styled(lena, wholeLook)])
        ]
    }
    // swiftlint:enable large_tuple
}
