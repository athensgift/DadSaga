import Domain
import Foundation
import SwiftData
import Testing
@testable import Data

/// The store 1.0.0 (3) wrote (ADR-0060 §5). The app opens it read-write, which migrates it, and finds everything; the
/// widget can't read it until the app has, and leaves it as it was (ADR-0131 §4). `versionOneIsFrozen` fails when the
/// shape `SchemaV1` stores (a column, its type, a `#Unique`, a `.preserveValueOnDeletion`) is edited in place: the
/// app's read-write open would migrate an edit SwiftData can infer without a word. An added index or literal default
/// changes no stored shape.
@Suite("The store 1.0 wrote")
struct StoreV1FixtureTests {
    /// Writes `Fixtures/StoreV1` the way the app does, through the repositories, once:
    /// `DADSAGA_RECORD_STORE_V1=1 swift test --build-system swiftbuild --filter StoreV1FixtureTests/record`.
    @Test("Recording the store 1.0 writes", .enabled(if: FixtureRecorder.isOn("DADSAGA_RECORD_STORE_V1")))
    func record() async throws {
        try FixtureRecorder.refuseIfRecorded(StoreV1Fixture.directory)
        let written = Self.temporaryDirectory("record")
        defer { try? FileManager.default.removeItem(at: written) }
        let store = LocalStore.live(in: written)
        var family = StoreV1Fixture.profile
        family.children += family.removedChildren + [StoreV1Fixture.goneForGood]
        family.removedChildren = []
        try await store.profiles.create(family)
        let removed = StoreV1Fixture.profile.removedChildren.map(\.id) + [StoreV1Fixture.goneForGood.id]
        try await store.profiles.save(FamilyEdit(removedIDs: Set(removed)))
        _ = try await store.profiles.deleteForGood(childID: StoreV1Fixture.goneForGood.id)
        for event in StoreV1Fixture.events + [StoreV1Fixture.deleted] { try await store.progress.add(event) }
        try await store.progress.delete(id: StoreV1Fixture.deleted.id)
        for (skill, choice) in StoreV1Fixture.outfit.choices { _ = try await store.outfit.setChoice(choice, for: skill) }
        _ = try await store.outfit.setChoice(.hidden, for: StoreV1Fixture.resetSkill)
        _ = try await store.outfit.setChoice(.automatic, for: StoreV1Fixture.resetSkill)
        let catalog = try await BundledContentRepository().fetchCatalog()
        let kept = try #require(StoreV1Fixture.kept.titleID)
        try await store.standing.keep(titleID: kept, catalog: catalog)
        try await store.standing.markSeen(titleID: try #require(StoreV1Fixture.kept.seenTitleID))

        try FileManager.default.copyItem(at: written, to: StoreV1Fixture.directory)
    }

    @Test("Given the store 1.0 wrote, when the app opens a copy read-write, then it finds everything 1.0 stored")
    func appFindsEverything() async throws {
        let directory = try Self.copyOfFixture("app")
        defer { try? FileManager.default.removeItem(at: directory) }
        let store = LocalStore.live(in: directory)

        try await Self.expectEverything(in: store)
        // The app can write to it.
        try await store.standing.markSeen(titleID: "t-dad-with-tricks")
        #expect(try await store.standing.fetchKept().seenTitleID == "t-dad-with-tricks")
    }

    @Test("Given the store 1.0 wrote, when the widget opens it before the app has, then it throws and changes nothing")
    func widgetWaitsForTheApp() async throws {
        let directory = try Self.copyOfFixture("widget")
        defer { try? FileManager.default.removeItem(at: directory) }
        let widget = LocalStore.live(in: directory, readOnly: true)
        let before = try Self.storeFiles(in: directory)

        await #expect(throws: (any Error).self) { try await widget.profiles.fetchProfile() }
        #expect(try Self.storeFiles(in: directory) == before)

        // The app migrates it, untouched by the widget's try; the widget's next read finds everything.
        try await Self.expectEverything(in: LocalStore.live(in: directory))
        try await Self.expectEverything(in: widget)
    }

    @Test("Given the store 1.0 wrote, when the dad chooses looks, then they come back, and the rest is as 1.0 stored it")
    func newLooksOnAnOldStore() async throws {
        let directory = try Self.copyOfFixture("looks")
        defer { try? FileManager.default.removeItem(at: directory) }
        var lena = StoreV1Fixture.lena
        lena.look = ChildLook(hair: .braids, hairColor: .darkBlond, accessory: .off, glasses: .round)
        var expected = StoreV1Fixture.profile
        expected.children[0] = lena
        expected.dadAppearance = DadAppearance(hair: .turban, hairColor: .red, beard: .short, glasses: .off)

        let store = LocalStore.live(in: directory)
        try await store.profiles.save(FamilyEdit(
            changed: [ChildEdit(child: lena, fields: [.hair, .hairColor, .accessory, .glasses])]
        ))
        try await store.profiles.save(HeroEdit(hair: .turban, glasses: .off))

        #expect(try await LocalStore.live(in: directory).profiles.fetchProfile() == expected)
        #expect(try await LocalStore.live(in: directory, readOnly: true).profiles.fetchProfile() == expected)
    }

    @Test("Given the store 1.0 wrote, when opened read-only as version 1, then it opens: SchemaV1 is as 1.0 shipped it")
    func versionOneIsFrozen() throws {
        let directory = try Self.copyOfFixture("frozen")
        defer { try? FileManager.default.removeItem(at: directory) }
        let schema = Schema(versionedSchema: SchemaV1.self)
        let container = try ModelContainer(for: schema, configurations: [ModelConfiguration(
            schema: schema, url: directory.appending(path: "DadSaga.store"), allowsSave: false, cloudKitDatabase: .none
        )])
        let context = ModelContext(container)

        #expect(try context.fetch(FetchDescriptor<SchemaV1.ProfileRecord>()).map(\.profileID) == [StoreV1Fixture.heroID])
        #expect(try context.fetchCount(FetchDescriptor<SchemaV1.ChildRecord>()) == 3)
        #expect(try context.fetchCount(FetchDescriptor<SchemaV1.ProgressEventRecord>()) == StoreV1Fixture.events.count)
        #expect(try context.fetchCount(FetchDescriptor<SchemaV1.OutfitRecord>()) == 2)
    }

    @Test("Given the store 1.0 wrote, when reading its history, then each deleted row is named by its id")
    func historyKeepsTheDeletedIDs() throws {
        let directory = try Self.copyOfFixture("history")
        defer { try? FileManager.default.removeItem(at: directory) }
        let container = try ModelContainer(
            for: Schema(versionedSchema: CurrentSchema.self),
            migrationPlan: DadSagaMigrationPlan.self,
            configurations: [ModelConfiguration(url: directory.appending(path: "DadSaga.store"), cloudKitDatabase: .none)]
        )
        var events: [UUID?] = [], children: [UUID?] = [], skills: [String?] = []
        for transaction in try ModelContext(container).fetchHistory(HistoryDescriptor<DefaultHistoryTransaction>()) {
            for change in transaction.changes {
                guard case .delete(let deletion) = change else { continue }
                switch deletion {
                case let deletion as DefaultHistoryDelete<ProgressEventRecord>:
                    events.append(deletion.tombstone[\.eventID] as? UUID)
                case let deletion as DefaultHistoryDelete<ChildRecord>:
                    children.append(deletion.tombstone[\.childID] as? UUID)
                case let deletion as DefaultHistoryDelete<OutfitRecord>:
                    skills.append(deletion.tombstone[\.skill] as? String)
                default:
                    Issue.record("An unexpected deletion: \(deletion)")
                }
            }
        }
        #expect(events == [StoreV1Fixture.deleted.id])
        #expect(children == [StoreV1Fixture.goneForGood.id])
        #expect(skills == [StoreV1Fixture.resetSkill.rawValue])
    }

    /// Every column 1.0 stored, read back: the profile and its look, the partner answer and the profile id; each
    /// child's id, name, birth day, gender, skin tone, order and whether removed, with no look chosen; each
    /// entry's id, author, kind, card, child, date, note and photos; the wardrobe; the kept title and the closed card.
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

    /// The store and its log as they are on disk now.
    private static func storeFiles(in directory: URL) throws -> [Data] {
        try ["DadSaga.store", "DadSaga.store-wal"].map { try Data(contentsOf: directory.appending(path: $0)) }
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
