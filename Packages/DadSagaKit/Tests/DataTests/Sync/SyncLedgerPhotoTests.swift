import Foundation
import Testing
@testable import Data

/// What `Sync.store` keeps of photos (ADR-0065 §1, §2): a photo is known for the entry that lists it once the zone
/// holds it, and one no entry lists any more is deleted from the zone, never dropped. On a store on disk.
@Suite("Sync.store's ledger: photos", .serialized)
struct SyncLedgerPhotoTests {
    let directory = FileManager.default.temporaryDirectory.appending(path: "dadsaga-ledger-photos-" + UUID().uuidString)

    func ledger() async throws -> SyncLedger {
        let directory = directory
        return try #require(try await SyncStoreConnection(directory: { directory }).open(creating: true))
    }

    /// `name` as an engine reports it saved, with system fields.
    func saved(_ name: RecordName) -> SyncRecord {
        SyncRecord(name: name, zone: .personal, systemFields: Data([1]))
    }

    @Test("Given a photo reported saved that no entry lists any more, then its deletion waits, and it is not known")
    func aSavedPhotoNoEntryListsIsDeleted() async throws {
        defer { try? FileManager.default.removeItem(at: directory) }
        let ledger = try await ledger()
        let (listed, unlisted) = (RecordName.photo("listed"), RecordName.photo("unlisted"))
        let forgotten = RecordName.photo("forgotten")
        let entryID = UUID()
        try await ledger.record([.save(listed, fields: nil), .save(unlisted, fields: nil)], through: nil)

        // `forgotten`: nothing waited for it any more when its save was reported.
        try await ledger.sent(
            saved: [saved(listed), saved(unlisted), saved(forgotten)], revisions: [listed: 1, unlisted: 1, forgotten: 1],
            photoEntries: [listed.id: entryID], deleted: []
        )

        #expect(try await ledger.pending() == [
            PendingChange(name: unlisted, isDeletion: true, fields: [], revision: 2, behindFetch: false),
            PendingChange(name: forgotten, isDeletion: true, fields: [], revision: 1, behindFetch: false)
        ])
        #expect(try await ledger.systemFields(of: unlisted) == Data([1]))
        #expect(try await ledger.systemFields(of: forgotten) == Data([1]))
        #expect(try await ledger.knownPhotos() == [listed.id: entryID])
    }

    @Test("Given a photo's deletion waiting, when its entry lists it again, then a save of the whole record waits in its place")
    func aPhotoListedAgainTakesItsDeletionBack() async throws {
        defer { try? FileManager.default.removeItem(at: directory) }
        let ledger = try await ledger()
        let (known, unknown) = (RecordName.photo("known"), RecordName.photo("unknown"))
        let entryID = UUID()
        // One the zone is known to hold for the entry, taken off; one whose save was reported when no entry listed it.
        try await ledger.record([.entryPhotos(entryID: entryID, photoIDs: [known.id, unknown.id])], through: nil)
        try await ledger.sent(
            saved: [saved(known), saved(unknown)], revisions: [known: 1, unknown: 1], photoEntries: [known.id: entryID],
            deleted: []
        )
        try await ledger.record([.entryPhotos(entryID: entryID, photoIDs: [])], through: nil)
        #expect(try await ledger.pending().map(\.isDeletion) == [true, true])

        try await ledger.record([.entryPhotos(entryID: entryID, photoIDs: [known.id, unknown.id])], through: nil)

        // Whole, on the system fields kept: a deletion already on its way then leaves a save to go as a new record.
        #expect(try await ledger.pending() == [
            PendingChange(name: unknown, isDeletion: false, fields: nil, revision: 3, behindFetch: false),
            PendingChange(name: known, isDeletion: false, fields: nil, revision: 2, behindFetch: false)
        ])
        #expect(try await ledger.systemFields(of: known) == Data([1]))
    }
}
