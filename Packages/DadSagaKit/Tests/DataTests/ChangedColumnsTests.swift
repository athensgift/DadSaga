import Domain
import Foundation
import SwiftData
import Testing
@testable import Data

/// Every write says what changed, and only that (ADR-0065 §1, §4): an update lists only the columns whose value moved,
/// and a write of equal values reaches neither the file nor its history ("a row update setting an equal value must not
/// count as a change", ADR-0065 Risks). The change feed sync sends will read exactly this history (ADR-0065 §2).
@Suite("Only changed columns are written", .serialized)
struct ChangedColumnsTests {
    let directory = FileManager.default.temporaryDirectory.appending(path: "dadsaga-columns-" + UUID().uuidString)
    var storeURL: URL { directory.appending(path: "DadSaga.store") }
    let lena = Child(name: "Λένα", birthDay: .day(2025, 6, 2), gender: .girl, skinTone: .light)
    let nikos = Child(name: "Νίκος", birthDay: nil)
    let look = DadAppearance(hair: .curly, hairColor: .black, beard: .full, glasses: .heros)

    /// A store on disk with the dad, Λένα and Νίκος, and one entry of his.
    func onboarded() async throws -> (store: LocalStore, entry: ProgressEvent) {
        let store = LocalStore.live(in: directory)
        try await store.profiles.create(PlayerProfile(
            children: [lena, nikos], heroClassID: "h-cool", dadSkinTone: .medium, dadAppearance: look
        ))
        let entry = ProgressEvent(kind: .quest(id: "q1"), childID: lena.id, date: .now, note: "πρώτο", photoIDs: ["a"])
        try await store.progress.add(entry)
        return (store, entry)
    }

    /// The row changes `act` writes, one list per transaction.
    func changes(_ act: () async throws -> Void) async throws -> [[RowChange]] {
        let before = try storeHistory(at: storeURL).count
        try await act()
        return Array(try storeHistory(at: storeURL).dropFirst(before))
    }

    @Test("Given two children, when one is renamed, then one update of that child lists only its name")
    func renameListsOnlyTheName() async throws {
        defer { try? FileManager.default.removeItem(at: directory) }
        let (store, _) = try await onboarded()
        var renamed = lena
        renamed.name = "Ελένη"

        let written = try await changes {
            try await store.profiles.save(FamilyEdit(changed: [ChildEdit(child: renamed, fields: [.name])]))
        }

        #expect(written == [[.update(ChildRecord.self, [\ChildRecord.name])]])
    }

    @Test("Given a child not born, when a birth day is set, then the three day columns; when moved in the month, only the day")
    func birthDayColumns() async throws {
        defer { try? FileManager.default.removeItem(at: directory) }
        let (store, _) = try await onboarded()
        var born = nikos
        born.birthDay = .day(2026, 11, 1)
        var moved = born
        moved.birthDay = .day(2026, 11, 3)

        let set = try await changes {
            try await store.profiles.save(FamilyEdit(changed: [ChildEdit(child: born, fields: [.birthDay])]))
        }
        let move = try await changes {
            try await store.profiles.save(FamilyEdit(changed: [ChildEdit(child: moved, fields: [.birthDay])]))
        }

        #expect(set == [[.update(ChildRecord.self, [\ChildRecord.birthYear, \.birthMonth, \.birthDay])]])
        #expect(move == [[.update(ChildRecord.self, [\ChildRecord.birthDay])]])
    }

    @Test("Given two children, when one is added or one removed, then only that row is written and none renumbered")
    func addAndRemoveTouchNoOtherChild() async throws {
        defer { try? FileManager.default.removeItem(at: directory) }
        let (store, _) = try await onboarded()

        let added = try await changes {
            try await store.profiles.save(FamilyEdit(added: [Child(name: "Ίρις", birthDay: nil)]))
        }
        let removed = try await changes { try await store.profiles.save(FamilyEdit(removedIDs: [lena.id])) }

        #expect(added == [[.insert(ChildRecord.self)]])
        #expect(removed == [[.update(ChildRecord.self, [\ChildRecord.isRemoved])]])
        #expect(try await store.profiles.fetchProfile()?.children.map(\.name) == ["Νίκος", "Ίρις"])
    }

    @Test("Given a child renamed and removed in one edit, when saved, then the row is only marked and keeps its name")
    func aRemovedChildIsNeverChanged() async throws {
        defer { try? FileManager.default.removeItem(at: directory) }
        let (store, _) = try await onboarded()
        var renamed = lena
        renamed.name = "Ελένη"

        let written = try await changes {
            try await store.profiles.save(FamilyEdit(
                removedIDs: [lena.id], changed: [ChildEdit(child: renamed, fields: [.name])]
            ))
        }

        #expect(written == [[.update(ChildRecord.self, [\ChildRecord.isRemoved])]])
        #expect(try await store.profiles.fetchProfile()?.removedChildren.map(\.name) == [lena.name])
    }

    @Test("Given a removed child, when brought back, then one update lists only the mark")
    func bringingBackListsOnlyTheMark() async throws {
        defer { try? FileManager.default.removeItem(at: directory) }
        let (store, _) = try await onboarded()
        try await store.profiles.save(FamilyEdit(removedIDs: [lena.id]))

        let written = try await changes { try await store.profiles.bringBack(childID: lena.id) }

        #expect(written == [[.update(ChildRecord.self, [\ChildRecord.isRemoved])]])
        #expect(try await store.profiles.fetchProfile()?.children.map(\.id) == [lena.id, nikos.id])
    }

    @Test("Given a removed child with an entry, when deleted for good, then one write of deletes only: the child and the entry")
    func deletingForGoodIsDeletesOnly() async throws {
        defer { try? FileManager.default.removeItem(at: directory) }
        let (store, entry) = try await onboarded()
        try await store.progress.add(ProgressEvent(kind: .quest(id: "q2"), childID: nikos.id, date: .now))
        try await store.profiles.save(FamilyEdit(removedIDs: [lena.id]))

        var photoIDs: [String] = []
        let written = try await changes { photoIDs = try await store.profiles.deleteForGood(childID: lena.id) }

        #expect(written.count == 1)
        #expect(written.first?.sorted { $0.model < $1.model } == [
            .delete(ChildRecord.self), .delete(ProgressEventRecord.self)
        ])
        #expect(photoIDs == entry.photoIDs)
        #expect(try await store.progress.fetchEvents().map(\.childID) == [nikos.id])
    }

    @Test("Given the dad's look, when only the beard changes, then one update of the profile lists only the beard")
    func beardListsOnlyTheBeard() async throws {
        defer { try? FileManager.default.removeItem(at: directory) }
        let (store, _) = try await onboarded()

        let written = try await changes { try await store.profiles.save(HeroEdit(beard: .short)) }

        #expect(written == [[.update(ProfileRecord.self, [\ProfileRecord.beard])]])
    }

    @Test("Given an entry, when its photos change, then one update lists only the photos")
    func photosListOnlyThePhotos() async throws {
        defer { try? FileManager.default.removeItem(at: directory) }
        let (store, entry) = try await onboarded()
        let changed = ProgressEvent(
            id: entry.id, kind: entry.kind, childID: entry.childID, date: entry.date, note: entry.note, photoIDs: ["a", "b"]
        )

        let written = try await changes { try await store.progress.update(changed) }

        #expect(written == [[.update(ProgressEventRecord.self, [\ProgressEventRecord.photoIDs])]])
    }

    @Test("Given stored values, when a family, hero, entry, wardrobe or title write sets the same ones, then nothing is written")
    func equalValuesWriteNothing() async throws {
        defer { try? FileManager.default.removeItem(at: directory) }
        let (store, entry) = try await onboarded()
        _ = try await store.outfit.setChoice(.hidden, for: .care)
        try await store.standing.keep(titleID: "t1", catalog: .threeTitles)
        try await store.standing.markSeen(titleID: "t1")

        let written = try await changes {
            try await store.profiles.save(FamilyEdit(
                changed: [ChildEdit(child: lena, fields: Set(ChildField.allCases))], hasPartner: true
            ))
            try await store.profiles.save(FamilyEdit(added: [nikos]))
            try await store.profiles.save(HeroEdit(
                heroClassID: "h-cool", dadSkinTone: .medium, hair: look.hair, hairColor: look.hairColor,
                beard: look.beard, glasses: look.glasses
            ))
            try await store.progress.update(entry)
            _ = try await store.outfit.setChoice(.hidden, for: .care)
            try await store.standing.keep(titleID: "t1", catalog: .threeTitles)
            try await store.standing.markSeen(titleID: "t1")
        }

        #expect(written.isEmpty)
    }

    @Test("Given a rename saved meanwhile, when a stale edit changes the tone, then the rename stays and only the tone is new")
    func staleEditWritesOnlyItsFields() async throws {
        defer { try? FileManager.default.removeItem(at: directory) }
        let (store, _) = try await onboarded()
        var renamed = lena
        renamed.name = "Ελένη"
        try await store.profiles.save(FamilyEdit(changed: [ChildEdit(child: renamed, fields: [.name])]))
        // Opened before the rename: still shows the old name.
        var stale = lena
        stale.skinTone = .dark

        let written = try await changes {
            try await store.profiles.save(FamilyEdit(changed: [ChildEdit(child: stale, fields: [.skinTone])]))
        }

        #expect(written == [[.update(ChildRecord.self, [\ChildRecord.skinTone])]])
        let child = try await store.profiles.fetchProfile()?.children.first
        #expect(child?.name == "Ελένη")
        #expect(child?.skinTone == .dark)
    }

    @Test("Given a removed child after the family, when a child is added, then it goes after the removed row's order")
    func addedGoesAfterRemovedRows() async throws {
        defer { try? FileManager.default.removeItem(at: directory) }
        let store = LocalStore.live(in: directory)
        let iris = Child(name: "Ίρις", birthDay: nil)
        try await store.wholeSaga.replaceAll(with: StoredSaga(
            profile: PlayerProfile(children: [lena, nikos], heroClassID: "h-cool", removedChildren: [iris]), events: [],
            outfit: Outfit(), kept: KeptStanding()
        ))
        let orders = try storedChildOrders(at: storeURL)

        try await store.profiles.save(FamilyEdit(added: [Child(name: "Άρης", birthDay: nil)]))

        let after = try storedChildOrders(at: storeURL)
        #expect(after["Άρης"] == (orders.values.max() ?? 0) + 1)
        #expect(Set(after.values).count == after.count)
    }

    @Test("Given an entry with Λένα, when it is updated naming another child, then it stays Λένα's")
    func updateNeverMovesTheChild() async throws {
        defer { try? FileManager.default.removeItem(at: directory) }
        let (store, entry) = try await onboarded()
        let moved = ProgressEvent(
            id: entry.id, kind: entry.kind, childID: nikos.id, date: entry.date, note: "άλλο", photoIDs: entry.photoIDs
        )

        try await store.progress.update(moved)

        let stored = try await store.progress.fetchEvents().first { $0.id == entry.id }
        #expect(stored?.childID == lena.id)
        #expect(stored?.note == "άλλο")
    }

    @Test("Given a removed child, when an edit adds them back and removes the last child, then noChildren and nothing written")
    func noChildLeftIsCheckedWithRemovedRows() async throws {
        defer { try? FileManager.default.removeItem(at: directory) }
        let store = LocalStore.live(in: directory)
        let iris = Child(name: "Ίρις", birthDay: nil)
        try await store.wholeSaga.replaceAll(with: StoredSaga(
            profile: PlayerProfile(children: [lena], heroClassID: "h-cool", removedChildren: [iris]), events: [],
            outfit: Outfit(), kept: KeptStanding()
        ))

        let written = try await changes {
            await #expect(throws: ProfileValidationError.noChildren) {
                try await store.profiles.save(FamilyEdit(added: [iris], removedIDs: [lena.id]))
            }
        }

        #expect(written.isEmpty)
        #expect(try await store.profiles.fetchProfile()?.children == [lena])
    }

    @Test("Given four in the family and a removed child, when the store is asked to bring them back or add a fifth, then refused")
    func theLimitIsCheckedInTheWrite() async throws {
        defer { try? FileManager.default.removeItem(at: directory) }
        let (store, _) = try await onboarded()
        let iris = Child(name: "Ίρις", birthDay: nil)
        try await store.profiles.save(FamilyEdit(added: [iris]))
        try await store.profiles.save(FamilyEdit(removedIDs: [iris.id]))
        try await store.profiles.save(FamilyEdit(added: ["Άρης", "Μαρία"].map { Child(name: $0, birthDay: nil) }))

        let written = try await changes {
            await #expect(throws: ProfileValidationError.tooManyChildren) {
                try await store.profiles.bringBack(childID: iris.id)
            }
            await #expect(throws: ProfileValidationError.tooManyChildren) {
                try await store.profiles.save(FamilyEdit(added: [Child(name: "Γιάννης", birthDay: nil)]))
            }
        }

        #expect(written.isEmpty)
        let profile = try #require(try await store.profiles.fetchProfile())
        #expect(profile.children.count == 4)
        #expect(profile.removedChildren == [iris])
    }

    @Test("Given five in the family, when one is renamed or removed, then it saves; adding and bringing back stay refused")
    func aFamilyPastTheLimitIsStillEdited() async throws {
        defer { try? FileManager.default.removeItem(at: directory) }
        let store = LocalStore.live(in: directory)
        let five = (1...5).map { Child(name: "Παιδί \($0)", birthDay: nil) }
        let iris = Child(name: "Ίρις", birthDay: nil)
        try await store.wholeSaga.replaceAll(with: StoredSaga(
            profile: PlayerProfile(children: five, heroClassID: "h-cool", removedChildren: [iris]), events: [],
            outfit: Outfit(), kept: KeptStanding()
        ))
        var renamed = five[0]
        renamed.name = "Ελένη"

        try await store.profiles.save(FamilyEdit(
            removedIDs: [five[4].id], changed: [ChildEdit(child: renamed, fields: [.name])]
        ))
        await #expect(throws: ProfileValidationError.tooManyChildren) {
            try await store.profiles.bringBack(childID: iris.id)
        }
        try await store.profiles.save(FamilyEdit(removedIDs: [five[3].id]))
        try await store.profiles.bringBack(childID: iris.id)

        let family = try #require(try await store.profiles.fetchProfile()).children
        #expect(family.map(\.name) == ["Ελένη", "Παιδί 2", "Παιδί 3", "Ίρις"])
    }

    @Test("Given two children, when an edit adds and removes the same new id, then nothing is added")
    func addedAndRemovedIsNotAdded() async throws {
        defer { try? FileManager.default.removeItem(at: directory) }
        let (store, _) = try await onboarded()
        let other = Child(name: "Άρης", birthDay: nil)

        try await store.profiles.save(FamilyEdit(added: [other], removedIDs: [other.id]))

        #expect(try await store.profiles.fetchProfile()?.children == [lena, nikos])
    }
}

// A child's look (ADR-0131 §2).
extension ChangedColumnsTests {
    @Test("Given a child, when one part of the look is chosen, then only its column; when not chosen again, the same one")
    func eachPartOfTheLookIsItsOwnColumn() async throws {
        defer { try? FileManager.default.removeItem(at: directory) }
        let (store, _) = try await onboarded()
        let all = ChildLook(hair: .afro, hairColor: .red, accessory: .off, glasses: .square)
        let parts: [(ChildField, PartialKeyPath<ChildRecord> & Sendable)] = [
            (.hair, \.hair), (.hairColor, \.hairColor), (.accessory, \.accessory), (.glasses, \.glasses)
        ]

        for look in [all, ChildLook()] {
            var changed = lena
            changed.look = look
            for (field, column) in parts {
                let written = try await changes {
                    try await store.profiles.save(FamilyEdit(changed: [ChildEdit(child: changed, fields: [field])]))
                }
                #expect(written == [[.update(ChildRecord.self, [column])]], "\(field)")
            }
            #expect(try await store.profiles.fetchProfile()?.children.first?.look == look)
        }
    }
}
