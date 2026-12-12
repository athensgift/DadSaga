import Domain
import Foundation
import SwiftData
import Testing
@testable import Data

/// The store 1.0.0 (3) wrote (ADR-0060 §5). The app opens it read-write and finds everything; the widget opens it
/// read-only and reads it. While `SchemaV1` is current, the widget's open is the test that fails when the released shape
/// is edited in place: the app's read-write open would migrate an edit SwiftData can infer without a word.
@Suite("The store 1.0 wrote")
struct StoreV1FixtureTests {
    /// Writes `Fixtures/StoreV1` the way the app does, through the repositories, once:
    /// `DADSAGA_RECORD_STORE_V1=1 swift test --build-system swiftbuild --filter StoreV1FixtureTests/record`.
    @Test("Recording the store 1.0 writes", .enabled(if: FixtureRecorder.isOn("DADSAGA_RECORD_STORE_V1")))
    func record() async throws {
        try FixtureRecorder.refuseIfRecorded(StoreV1Fixture.directory)
        let written = Self.temporaryDirectory("record")
        let store = LocalStore.live(in: written)
        var family = StoreV1Fixture.profile
        family.children.append(contentsOf: family.removedChildren)
        family.removedChildren = []
        try await store.profiles.create(family)
        try await store.profiles.save(FamilyEdit(removedIDs: Set(StoreV1Fixture.profile.removedChildren.map(\.id))))
        for event in StoreV1Fixture.events + [StoreV1Fixture.deleted] { try await store.progress.add(event) }
        try await store.progress.delete(id: StoreV1Fixture.deleted.id)
        for (skill, choice) in StoreV1Fixture.outfit.choices { _ = try await store.outfit.setChoice(choice, for: skill) }
        let catalog = try await BundledContentRepository().fetchCatalog()
        let kept = try #require(StoreV1Fixture.kept.titleID)
        try await store.standing.keep(titleID: kept, catalog: catalog)
        try await store.standing.markSeen(titleID: try #require(StoreV1Fixture.kept.seenTitleID))

        try FileManager.default.copyItem(at: written, to: StoreV1Fixture.directory)
    }

    @Test("Given the store 1.0 wrote, when the app opens a copy read-write, then it finds everything 1.0 stored")
    func appFindsEverything() async throws {
        let store = LocalStore.live(in: try Self.copyOfFixture("app"))

        try await Self.expectEverything(in: store)
        // The app can write to it.
        try await store.standing.markSeen(titleID: "t-apprentice-dad")
        #expect(try await store.standing.fetchKept().seenTitleID == "t-apprentice-dad")
    }

    @Test("Given the store 1.0 wrote, when the widget opens a copy read-only, then it reads it without migrating it")
    func widgetReadsIt() async throws {
        try await Self.expectEverything(in: LocalStore.live(in: try Self.copyOfFixture("widget"), readOnly: true))
    }

    @Test("Given the store 1.0 wrote, when reading its history, then the deleted entry is named by its id")
    func historyKeepsTheDeletedID() throws {
        let directory = try Self.copyOfFixture("history")
        let container = try ModelContainer(
            for: Schema(versionedSchema: CurrentSchema.self),
            migrationPlan: DadSagaMigrationPlan.self,
            configurations: [ModelConfiguration(url: directory.appending(path: "DadSaga.store"), cloudKitDatabase: .none)]
        )
        var deleted: [UUID?] = []
        for transaction in try ModelContext(container).fetchHistory(HistoryDescriptor<DefaultHistoryTransaction>()) {
            for change in transaction.changes {
                guard case .delete(let deletion as DefaultHistoryDelete<ProgressEventRecord>) = change else { continue }
                deleted.append(deletion.tombstone[\.eventID] as? UUID)
            }
        }
        #expect(deleted == [StoreV1Fixture.deleted.id])
    }

    /// Every column 1.0 stored, read back: the profile and its look, the partner answer and the profile id; each
    /// child's id, name, birth day, gender, skin tone, order and whether removed; each entry's id, author, kind,
    /// card, child, date, note and photos; the wardrobe; the kept title and the closed card.
    private static func expectEverything(in store: LocalStore) async throws {
        let profile = try #require(try await store.profiles.fetchProfile())
        #expect(profile.id == StoreV1Fixture.profile.id)
        #expect(profile.heroClassID == StoreV1Fixture.profile.heroClassID)
        #expect(profile.dadSkinTone == StoreV1Fixture.profile.dadSkinTone)
        #expect(profile.dadAppearance == StoreV1Fixture.profile.dadAppearance)
        #expect(profile.hasPartner == StoreV1Fixture.profile.hasPartner)
        #expect(profile.children == StoreV1Fixture.profile.children)
        #expect(profile.removedChildren == StoreV1Fixture.profile.removedChildren)
        #expect(profile == StoreV1Fixture.profile)

        let events = try await store.progress.fetchEvents().sorted { $0.date < $1.date }
        #expect(events.map(\.id) == StoreV1Fixture.events.map(\.id))
        for (event, expected) in zip(events, StoreV1Fixture.events) {
            #expect(event.authorID == expected.authorID)
            #expect(event.kind == expected.kind)
            #expect(event.childID == expected.childID)
            #expect(event.date == expected.date)
            #expect(event.note == expected.note)
            #expect(event.photoIDs == expected.photoIDs)
        }
        #expect(try await store.progress.referencedPhotoIDs() == Set(StoreV1Fixture.events.flatMap(\.photoIDs)))
        #expect(try await store.outfit.fetchOutfit() == StoreV1Fixture.outfit)
        #expect(try await store.standing.fetchKept() == StoreV1Fixture.kept)
    }

    private static func temporaryDirectory(_ name: String) -> URL {
        FileManager.default.temporaryDirectory.appending(path: "dadsaga-store-v1-\(name)-" + UUID().uuidString)
    }

    /// A copy of the fixture's files, so no test opens, migrates or writes the recorded store itself.
    private static func copyOfFixture(_ name: String) throws -> URL {
        let directory = temporaryDirectory(name)
        try FileManager.default.copyItem(at: StoreV1Fixture.directory, to: directory)
        return directory
    }
}
