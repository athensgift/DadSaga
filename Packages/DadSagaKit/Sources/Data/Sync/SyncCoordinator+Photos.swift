import Foundation

/// A photo's file on this iPhone (ADR-0065 §1), and the photos it lacks, read again by their records (ADR-0128).
///
/// A photo is lacking when an entry lists it, `Sync.store` knows the zone holds it, and the moments folder has no
/// file for it: a staged file that went before it was placed, a full disk, a file swept or lost since. That is worked
/// out each time from what is already kept; nothing about it is stored, so a kill, a deleted entry or a rebuilt zone
/// changes the answer by itself.
extension SyncCoordinator {
    /// How many records one read asks for. Each chunk is placed in one turn on the chain, at once: the system takes
    /// staged files back (ADR-0128 §3).
    static let photoReadChunk = 25

    /// What one read works from.
    private struct LackingPhotos: Sendable {
        /// Where the family's zone is.
        let database: SyncDatabase
        let zone: SyncZone
        /// The record of each photo lacking, in order.
        let names: [RecordName]
    }

    // MARK: - Placing

    /// A photo's record under its own id, byte for byte (ADR-0065 §1, ADR-0042 §1); whether its file is here now. One
    /// this iPhone already has is left as it is. A file that can't be placed leaves the entry without its picture, as
    /// before it came: the photo is read again once the fetch has ended, and at the next launch (ADR-0128 §2).
    @discardableResult
    func place(_ record: SyncRecord) async -> Bool {
        do {
            if try await photos.fileURL(id: record.name.id) != nil { return true }
            // The server's record of a save that met it comes with no asset.
            guard let asset = record.asset else { return false }
            try await photos.place(fileAt: asset, id: record.name.id)
            return true
        } catch {
            Self.logger.error("Sync, a photo: \(error.syncLogLabel, privacy: .public)")
            return false
        }
    }

    // MARK: - Reading again

    /// Reads the photos this iPhone lacks, at launch and after a fetch of the family's database (ADR-0128 §2). One
    /// read runs at a time; asked for while one runs, one more follows it. The read is started, never waited for:
    /// its turns on the chain come after the caller's.
    func readLackingPhotos() {
        if photoRead == nil {
            photoRead = Task { [weak self] in await self?.readWhileAsked() }
        } else {
            readPhotosAgain = true
        }
    }

    /// Returns once no read runs. Never called from a turn on the chain: the read's own turns would wait behind the
    /// one waiting for them.
    func lackingPhotosRead() async {
        while let read = photoRead { await read.value }
    }

    private func readWhileAsked() async {
        repeat {
            readPhotosAgain = false
            await readLacking()
        } while readPhotosAgain
        photoRead = nil
    }

    /// One read: what is lacking is worked out on the chain, each chunk is read off it (nothing on the chain waits
    /// for the network), and placed on it. A read that fails whole (no network, the account) ends here and marks
    /// nothing: every photo still lacking is read at the next fetch's end, or the next launch (ADR-0128 §4).
    private func readLacking() async {
        do {
            guard let lacking = try await onChain({ try await self.lackingPhotos() }) else { return }
            var rest = lacking.names[...]
            while !rest.isEmpty {
                let chunk = Array(rest.prefix(Self.photoReadChunk))
                rest = rest.dropFirst(chunk.count)
                let records = try await cloud.records(chunk, in: lacking.zone, of: lacking.database)
                try await onChain { try await self.place(read: records, of: chunk) }
            }
        } catch {
            Self.logger.error("Sync, the photos lacking: \(error.syncLogLabel, privacy: .public)")
        }
    }

    /// The photos to read now; nil: none, or nothing is read. Not while iCloud is off or signed out, nor while the
    /// family waits (a family to follow, a zone to fetch whole): what `Sync.store` knows of the zone is about to
    /// change. A photo whose record hasn't come is not lacking: it is on its way in a fetch.
    private func lackingPhotos() async throws -> LackingPhotos? {
        guard let ledger = try await ledgerWhileOn() else { return nil }
        let settings = try await ledger.settings()
        guard settings.pause != .signedOut, !settings.familyWaits, let zone = settings.familyZone else { return nil }
        let listed = Set(try await saga.open().feed.entryPhotos().values.flatMap(\.self))
        let held = listed.intersection(try await ledger.knownPhotos().keys).subtracting(unplaceable)
            .filter { UUID(uuidString: $0) != nil }
        guard !held.isEmpty else { return nil }
        // One listing of the folder. It throws when the folder can't be read: never taken for a folder without files.
        let lacking = held.subtracting(try await photos.storedPhotos().map(\.id))
        guard !lacking.isEmpty else { return nil }
        return LackingPhotos(
            database: settings.database(for: .family), zone: zone, names: lacking.sorted().map(RecordName.photo)
        )
    }

    /// A chunk as it was read, placed in one turn. Only a photo an entry still lists: an entry deleted, or a photo
    /// taken off, while the read was out leaves no file. One still listed whose file isn't here now (the zone left
    /// its record out, or the file couldn't be placed) is not read again this run (ADR-0128 §4).
    private func place(read records: [SyncRecord], of names: [RecordName]) async throws {
        let listed = Set(try await saga.open().feed.entryPhotos().values.flatMap(\.self))
        let read = Dictionary(records.map { ($0.name, $0) }, uniquingKeysWith: { first, _ in first })
        for name in names where listed.contains(name.id) {
            if let record = read[name], await place(record) { continue }
            unplaceable.insert(name.id)
        }
    }
}
