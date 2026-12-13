import Foundation

/// A photo's file on this iPhone (ADR-0065 §1), and the photos it lacks, read again by their records (ADR-0128).
///
/// A photo is lacking when an entry lists it, `Sync.store` knows the zone holds it, and the moments folder has no
/// file for it: a staged file that went before it was placed, a full disk, a file swept or lost since. That is worked
/// out each time from what is already kept; nothing about it is stored, so a kill, a deleted entry or a zone fetched
/// whole again changes the answer by itself. After a join, a photo the family's zone isn't known to hold yet is read
/// from the zone the parent left, for as long as that zone stands.
extension SyncCoordinator {
    /// How many records one read asks for. Each chunk is placed in one turn on the chain, at once: the system takes
    /// staged files back (ADR-0128 §3).
    static let photoReadChunk = 25

    /// The photos to read from one zone.
    private struct LackingPhotos: Sendable {
        let database: SyncDatabase
        let zone: SyncZone
        /// The record of each photo lacking, in order.
        let names: [RecordName]
        /// The zone is the one a join left: a photo placed from it is still to be sent to the family's.
        var isZoneLeft = false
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
    /// nothing: every photo still lacking is read at the next fetch's end, or the next launch (ADR-0128 §4). So does
    /// one whose chunk gave records of which none could be placed, as with a full disk: the chunks after it would
    /// be downloaded for nothing.
    private func readLacking() async {
        do {
            for lacking in try await onChain({ try await self.lackingPhotos() }) {
                var rest = lacking.names[...]
                while !rest.isEmpty {
                    let chunk = Array(rest.prefix(Self.photoReadChunk))
                    rest = rest.dropFirst(chunk.count)
                    let answers = try await cloud.records(chunk, in: lacking.zone, of: lacking.database)
                    guard try await onChain({ try await self.place(read: answers, of: chunk, lacking) }) else { return }
                }
            }
        } catch {
            Self.logger.error("Sync, the photos lacking: \(error.syncLogLabel, privacy: .public)")
        }
    }

    /// The photos to read now, by the zone to read them from; none while nothing is read. Not while iCloud is off or
    /// signed out, nor while the family waits (a family to follow, a zone to fetch whole): what `Sync.store` knows
    /// of the zone is about to change.
    ///
    /// From the family's zone, the photos it is known to hold: one whose record hasn't come is on its way in a
    /// fetch. From the zone a join left, while it stands, the others (ADR-0128 §6): the family's zone has been
    /// fetched whole by now, so a photo it isn't known to hold is one of this parent's that was never sent there,
    /// which without its file can't be, and that zone may hold the only copy.
    private func lackingPhotos() async throws -> [LackingPhotos] {
        guard let ledger = try await ledgerWhileOn() else { return [] }
        let settings = try await ledger.settings()
        guard settings.pause != .signedOut, !settings.familyWaits, let zone = settings.familyZone else { return [] }
        let listed = Set(try await saga.open().feed.entryPhotos().values.flatMap(\.self))
            .subtracting(unplaceable).filter { UUID(uuidString: $0) != nil }
        guard !listed.isEmpty else { return [] }
        // One listing of the folder. It throws when the folder can't be read: never taken for a folder without files.
        let lacking = listed.subtracting(try await photos.storedPhotos().map(\.id))
        let known = Set(try await ledger.knownPhotos().keys)
        func names(_ photoIDs: Set<String>) -> [RecordName] { photoIDs.sorted().map(RecordName.photo) }
        var reads = [LackingPhotos(
            database: settings.database(for: .family), zone: zone, names: names(lacking.intersection(known))
        )]
        if let left = settings.oldFamilyZoneID, let account = settings.account {
            reads.append(LackingPhotos(
                database: .private, zone: .family(left, owner: account), names: names(lacking.subtracting(known)),
                isZoneLeft: true
            ))
        }
        return reads.filter { !$0.names.isEmpty }
    }

    /// A chunk as it was answered, placed in one turn; whether the read goes on. Only a photo an entry still lists:
    /// an entry deleted, or a photo taken off, while the read was out leaves no file. One still listed that the zone
    /// doesn't hold, or whose file couldn't be placed, is not read again this run; one that got no answer stays
    /// lacking, to be asked for at the next read (ADR-0128 §4). The read ends when records came and none could be
    /// placed.
    private func place(
        read answers: [RecordName: RecordRead], of names: [RecordName], _ lacking: LackingPhotos
    ) async throws -> Bool {
        let listed = Set(try await saga.open().feed.entryPhotos().values.flatMap(\.self))
        var (placed, notPlaced): ([RecordName], Int) = ([], 0)
        for name in names where listed.contains(name.id) {
            switch answers[name] ?? .unanswered {
            case .record(let record):
                if await place(record) {
                    placed.append(name)
                } else {
                    notPlaced += 1
                    unplaceable.insert(name.id)
                }
            case .absent: unplaceable.insert(name.id)
            case .unanswered: break
            }
        }
        // The family's zone isn't known to hold a photo that came from the zone a join left: it is sent there, as
        // a launch would send it, and that zone goes once the family's holds every photo (`endMove`).
        if lacking.isZoneLeft, !placed.isEmpty, let ledger = try await ledgerWhileOn() {
            try await ledger.send(neverSent: placed)
            try await give(ledger)
        }
        return notPlaced == 0 || !placed.isEmpty
    }
}
