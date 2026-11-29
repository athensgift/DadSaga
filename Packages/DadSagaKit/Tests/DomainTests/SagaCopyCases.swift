import ContractDomainSupport
import ContractTestSupport
import Domain
import Foundation

/// The sagas of `contract/rules/saga-copy-rules.json`: a case for each check, each adjacent pair of checks in one
/// saga, and what is never checked. Ids are fixed; instants a minute apart from a past noon.
enum SagaCopyCases {
    struct PhotoCase: Sendable {
        let name: String
        let saga: StoredSaga
        let newIDs: [String: String]
    }

    static let dad = id("D0000000-0000-4000-8000-00000000000D")
    static let partner = id("B0000000-0000-4000-8000-00000000000B")
    static let noon = instant("2025-06-11T12:00:00Z")

    static func id(_ text: String) -> UUID {
        guard let id = try? ContractValues.uuid(text) else { preconditionFailure(text) }
        return id
    }

    static func instant(_ text: String) -> Date {
        guard let date = try? ContractValues.instant(text) else { preconditionFailure(text) }
        return date
    }

    static func childID(_ number: Int) -> UUID {
        id(String(format: "C0000000-0000-4000-8000-%012X", number))
    }

    static func entryID(_ number: Int) -> UUID {
        id(String(format: "E0000000-0000-4000-8000-%012X", number))
    }

    static func child(_ number: Int, _ name: String? = nil, birthDay: String? = "2023-11-14") -> Child {
        Child(id: childID(number), name: name ?? "Παιδί \(number)",
              birthDay: birthDay.flatMap { try? CalendarDay(contract: $0) }, gender: .girl, skinTone: .medium)
    }

    static func entry(
        _ number: Int, child: Int = 1, author: UUID = dad, kind: ProgressEvent.Kind = .first(id: "f-steps"),
        photos: [String] = [], date: Date? = nil, note: String? = nil
    ) -> ProgressEvent {
        ProgressEvent(id: entryID(number), authorID: author, kind: kind, childID: childID(child),
                      date: date ?? noon.addingTimeInterval(Double(number) * 60), note: note, photoIDs: photos)
    }

    static func saga(_ children: [Child] = [child(1, "Λένα")], removed: [Child] = [],
                     events: [ProgressEvent] = []) -> StoredSaga {
        StoredSaga(
            profile: PlayerProfile(id: dad, children: children, heroClassID: "h-chef", removedChildren: removed),
            events: events, outfit: Outfit(), kept: KeptStanding()
        )
    }

    static func named(_ name: String) -> StoredSaga { saga([child(1, name)]) }

    // MARK: checked

    static let checked: [(String, StoredSaga)] = passing + noChild + duplicateChild + emptyChildName + duplicateEntry
        + tooManyPhotos + sharedPhoto + whichWins

    private static let passing: [(String, StoredSaga)] = [
        ("oneChild", saga()),
        ("fourChildren", saga((1...4).map { child($0) })),
        ("sixChildren", saga((1...6).map { child($0) })),
        ("fortyChildren", saga((1...40).map { child($0) })),
        ("notBornYet", saga([child(1, "Μπέμπης", birthDay: nil)])),
        ("bornAfterToday", saga([child(1, "Μαρία", birthDay: "2099-01-01")])),
        ("removedBesideTheFamily", saga([child(1)], removed: [child(2)])),
        ("entriesOfARemovedChild", saga([child(1)], removed: [child(2)], events: [entry(1, child: 2), entry(2)])),
        ("entryOfAChildNoOneHas", saga(events: [entry(1, child: 9)])),
        ("twoAuthors", saga(events: [entry(1), entry(2, author: partner, kind: .boss(id: "b-colic"))])),
        ("onlyPartnersEntries", saga(events: [entry(1, author: partner), entry(2, author: partner)])),
        ("unknownCards", saga(events: [
            entry(1, kind: .quest(id: "q-from-the-future")), entry(2, kind: .boss(id: "b-from-the-future")),
            entry(3, kind: .first(id: "f-from-the-future"))
        ])),
        ("fivePhotos", saga(events: [entry(1, photos: ["a", "b", "c", "d", "e"])])),
        ("photoIDsThatArentUUIDs", saga(events: [entry(1, photos: ["p1"]), entry(2, photos: [""])])),
        ("photoIDsThatDifferInCase", saga(events: [entry(1, photos: ["p1"]), entry(2, photos: ["P1"])])),
        ("entriesOutOfOrder", saga(events: [
            entry(1, date: instant("2100-01-01T00:00:00Z")), entry(2, date: instant("1969-07-20T20:17:00Z"))
        ])),
        ("namesTheTrimKeeps", saga([
            child(1, "\u{1F}"), child(2, "\u{FEFF}"), child(3, "\u{180E}"), child(4, "\u{301}"), child(5, " Λένα ")
        ]))
    ]

    private static let noChild: [(String, StoredSaga)] = [
        ("noChildren", saga([])),
        ("onlyRemovedChildren", saga([], removed: [child(1)])),
        ("noChildrenButEntries", saga([], events: [entry(1)]))
    ]

    private static let duplicateChild: [(String, StoredSaga)] = [
        ("twoWithOneID", saga([child(1, "Λένα"), child(1, "Άλλη")])),
        ("removedWithAFamilyID", saga([child(1, "Λένα")], removed: [child(1, "Άλλη")])),
        ("twoRemovedWithOneID", saga([child(1)], removed: [child(2, "Α"), child(2, "Β")]))
    ]

    /// Every name Foundation trims to nothing, U+200B and U+0085 among them.
    private static let emptyChildName: [(String, StoredSaga)] = [
        "", " ", "\t\n", "\u{200B}", "\u{85}", "\u{A0}", "\u{3000}", "\u{2028}"
    ].enumerated().map { index, name in ("blankName\(index)", named(name)) } + [
        ("blankRemovedName", saga([child(1)], removed: [child(2, " ")])),
        ("blankSecondChild", saga([child(1, "Λένα"), child(2, " "), child(3, "Νίκος")]))
    ]

    private static let duplicateEntry: [(String, StoredSaga)] = [
        ("twoEntriesWithOneID", saga([child(1), child(2)], events: [
            entry(1), entry(1, child: 2, kind: .quest(id: "q-w1-rock"))
        ]))
    ]

    private static let tooManyPhotos: [(String, StoredSaga)] = [
        ("sixPhotos", saga(events: [entry(1, photos: ["a", "b", "c", "d", "e", "f"])]))
    ]

    private static let sharedPhoto: [(String, StoredSaga)] = [
        ("onePhotoOnTwoEntries", saga(events: [entry(1, photos: ["a"]), entry(2, photos: ["a"])])),
        ("onePhotoTwiceOnOne", saga(events: [entry(1, photos: ["a", "a"])])),
        ("emptyIDTwice", saga(events: [entry(1, photos: [""]), entry(2, photos: [""])])),
        ("onTheDadsAndThePartners", saga(events: [entry(1, photos: ["a"]), entry(2, author: partner, photos: ["a"])]))
    ]

    /// Two problems in one saga: the earlier check's error.
    private static let whichWins: [(String, StoredSaga)] = [
        ("noChildAndTwoRemovedWithOneID", saga([], removed: [child(1), child(1)])),
        ("duplicateChildAndBlankName", saga([child(1, " "), child(1, " ")])),
        ("blankNameAndDuplicateEntry", saga([child(1, " ")], events: [entry(1), entry(1)])),
        ("duplicateEntryAndSixPhotos", saga(events: [entry(1, photos: ["a", "b", "c", "d", "e", "f"]), entry(1)])),
        ("sixPhotosOneRepeated", saga(events: [entry(1, photos: ["a", "a", "b", "c", "d", "e"])])),
        ("everyProblem", saga([child(1, " "), child(1, "")], removed: [child(1)], events: [
            entry(1, photos: ["a", "b", "c", "d", "e", "f"]), entry(1, photos: ["a"])
        ]))
    ]

    // MARK: photos

    /// `SagaCopyRulesTests.replacingPhotoIDsKeepsTheOrder`'s saga.
    private static let ordered = saga([child(1, "Λένα")], removed: [child(2, "Νίκος")], events: [
        entry(1, photos: ["a", "b", "c"], note: "Πρώτα βήματα"), entry(2, photos: ["d"], note: ""),
        entry(3, author: partner, kind: .boss(id: "b-colic"))
    ])

    static let photos: [PhotoCase] = [
        PhotoCase(name: "someReplaced", saga: ordered, newIDs: ["a": "A", "c": "C"]),
        PhotoCase(name: "emptyMap", saga: ordered, newIDs: [:]),
        PhotoCase(name: "everyReplaced", saga: ordered, newIDs: ["a": "A", "b": "B", "c": "C", "d": "D"]),
        PhotoCase(name: "keysNoEntryHas", saga: ordered, newIDs: ["x": "X", "a": "A"]),
        PhotoCase(name: "twoOntoOne", saga: ordered, newIDs: ["a": "Z", "b": "Z"]),
        PhotoCase(name: "repeatedID", saga: saga(events: [entry(1, photos: ["a", "b", "a"])]), newIDs: ["a": "A"]),
        PhotoCase(name: "noEntries", saga: saga(), newIDs: ["a": "A"])
    ]
}
