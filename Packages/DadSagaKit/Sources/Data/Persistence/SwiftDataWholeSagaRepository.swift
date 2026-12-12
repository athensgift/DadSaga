import Application
import Domain
import Foundation
import SwiftData

/// `WholeSagaRepository` backed by SwiftData. Rows are fetched and deleted on one context, then saved once, so each
/// write is all or nothing and nothing depends on how SwiftData runs a batch delete (ADR-0030, ADR-0057 §7).
///
/// The store's files are never swapped: the container stays open for the process and the widget may hold them.
///
/// A restore and start over replace rows by the dad's confirmed act, so both save under the `sync` author and the change
/// feed never reads them as his edits (ADR-0065 §4); the zones they need are sent in full.
actor SwiftDataWholeSagaRepository: WholeSagaRepository, SagaStoreActor {
    nonisolated let modelExecutor: any ModelExecutor
    nonisolated let modelContainer: ModelContainer

    init(queue: DefaultSerialModelExecutor, container: ModelContainer) {
        modelExecutor = queue
        modelContainer = container
    }

    /// In one actor turn, so no write lands between the reads. What a newer DadSaga wrote and this version can't name
    /// stays in the store and out of the saga read, and the read says so: an entry or a wardrobe row with no Domain
    /// value, and a profile or child row with a value read as another (ADR-0065 §1).
    func readAll() async throws -> WholeSagaRead? {
        guard let record = try modelContext.fetch(FetchDescriptor<ProfileRecord>()).first else { return nil }
        let children = try modelContext.childRows()
        let entries = try modelContext.fetch(FetchDescriptor<ProgressEventRecord>(sortBy: [SortDescriptor(\.date)]))
        let wardrobe = try modelContext.fetch(FetchDescriptor<OutfitRecord>())
        let events = entries.compactMap { $0.toDomain() }
        let slots = wardrobe.compactMap(\.slot)
        let saga = StoredSaga(
            profile: try record.toDomain(childRows: children), events: events, outfit: Outfit(slots: slots),
            kept: record.kept
        )
        let isWhole = events.count == entries.count && slots.count == wardrobe.count
            && record.namesEveryValue && children.allSatisfy(\.namesEveryValue)
        return WholeSagaRead(saga: saga, leavesOutNewerData: !isWhole)
    }

    /// The kept standing is written column by column: `ProfileRecord(profile:)` keeps nothing. The profile's id is the
    /// copy's, and every entry keeps its author (ADR-0065 §5). The removed children follow the family in order.
    func replaceAll(with saga: StoredSaga) async throws {
        try modelContext.saveAllOrNothing(as: .sync) {
            try deleteEveryRow()
            let profile = ProfileRecord(profile: saga.profile)
            profile.heldTitleID = saga.kept.titleID
            profile.seenTitleID = saga.kept.seenTitleID
            modelContext.insert(profile)
            modelContext.insertChildren(of: saga.profile)
            for event in saga.events {
                modelContext.insert(ProgressEventRecord(event: event))
            }
            for (skill, choice) in saga.outfit.choices {
                guard let encoded = OutfitCoding.encode(choice) else { continue }
                modelContext.insert(OutfitRecord(skill: skill.rawValue, choice: encoded))
            }
        }
    }

    func eraseAll() async throws {
        try modelContext.saveAllOrNothing(as: .sync) { try deleteEveryRow() }
    }

    private func deleteEveryRow() throws {
        try deleteEvery(ProfileRecord.self)
        try deleteEvery(ChildRecord.self)
        try deleteEvery(ProgressEventRecord.self)
        try deleteEvery(OutfitRecord.self)
    }

    private func deleteEvery<Model: PersistentModel>(_: Model.Type) throws {
        for model in try modelContext.fetch(FetchDescriptor<Model>()) {
            modelContext.delete(model)
        }
    }
}
