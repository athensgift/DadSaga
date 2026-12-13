import Foundation

/// What goes out: the batches an engine asks for, and what it reports of them (ADR-0065 §1, §4).
extension SyncCoordinator {
    func nextBatch(for pending: [SyncChange], from engine: SyncEngineID) async -> SyncBatch? {
        do {
            return try await onChain { try await self.batch(for: pending, from: engine) }
        } catch {
            Self.logger.error("Sync, a batch: \(error.syncLogLabel, privacy: .public)")
            return nil
        }
    }

    /// The engine's list is only names: what is sent is what `Sync.store` holds for each now, with the row's values
    /// of this moment, so a later edit rides along. A change the ledger no longer holds, or holds for another zone or
    /// as the other kind, leaves the engine's list. A photo's save that no entry lists any more goes as its deletion,
    /// in the same request: the zone may hold the photo (a save whose report never came), and nothing else would
    /// delete it.
    private func batch(for given: [SyncChange], from engine: SyncEngineID) async throws -> SyncBatch? {
        // An engine another took the place of sends nothing more.
        let database = engine.database
        guard engineIDs[database] == engine, let ledger = try await ledgerWhileOn() else { return nil }
        let settings = try await ledger.settings()
        guard settings.pause != .signedOut, !settings.isFull(database) else { return nil }
        let waiting = try await ledger.pending().filter { !$0.behindFetch }
        let current = Set(changes(for: waiting, in: database, settings))
        let wanted = Set(given.filter(current.contains).map(\.name))
        // By type (`batchRank`), photos last; within a type, in the order the changes were made.
        var rest = waiting.enumerated().filter { wanted.contains($0.element.name) }
            .sorted { ($0.element.name.type.batchRank, $0.offset) < ($1.element.name.type.batchRank, $1.offset) }
            .map(\.element)[...]
        var batch = SyncBatch()
        var missing: [RecordName] = []
        var unlisted: [SyncChange] = []
        while batch.saves.count + batch.deletions.count < Self.batchLimit, !rest.isEmpty {
            let chunk = Array(rest.prefix(Self.batchLimit - batch.saves.count - batch.deletions.count))
            rest = rest.dropFirst(chunk.count)
            let saves = try await records(for: chunk.filter { !$0.isDeletion }, ledger, settings)
            batch.saves += saves.records
            batch.deletions += changes(for: chunk.filter(\.isDeletion), in: database, settings) + saves.unlistedPhotos
            unlisted += saves.unlistedPhotos
            missing += Set(chunk.filter { !$0.isDeletion }.map(\.name))
                .subtracting(saves.records.map(\.name)).subtracting(saves.unlistedPhotos.map(\.name))
        }
        // A row gone since, a photo with no file: nothing to send any more.
        if !missing.isEmpty { try await ledger.drop(missing) }
        if !unlisted.isEmpty { try await ledger.record(unlisted.map { .delete($0.name) }) }
        let replaced = Set(unlisted.map(\.name))
        let gone = given.filter { !current.contains($0) || missing.contains($0.name) || replaced.contains($0.name) }
        if !gone.isEmpty { await engines[database]?.remove(gone) }
        // The engine's list follows the ledger: the deletion in the save's place.
        if !unlisted.isEmpty { await engines[database]?.add(unlisted) }
        return batch.saves.isEmpty && batch.deletions.isEmpty ? nil : batch
    }

    /// The records of `saves` as they are now, each set on the system fields kept for it: the rows from the store,
    /// the others from `Sync.store`, the defaults and the photo files. And the deletion of each photo among them that
    /// no entry lists any more, to go in its save's place. A photo an entry lists whose file is gone is in neither:
    /// the zone may hold the only copy (ADR-0065 §1).
    private func records(
        for saves: [PendingChange], _ ledger: SyncLedger, _ settings: SyncSettings
    ) async throws -> (records: [SyncRecord], unlistedPhotos: [SyncChange]) {
        guard !saves.isEmpty, let zones = settings.zones else { return ([], []) }
        let feed = try await saga.open().feed
        var records = try await feed.records(
            saves.filter { $0.name.type.mirrorsARow }.map { ($0.name, $0.fields) }, zones: zones,
            gone: try await ledger.goneIDs()
        )
        let entries = saves.contains { $0.name.type == .photo } ? try await photoEntries(feed) : [:]
        var unlisted: [SyncChange] = []
        for name in saves.map(\.name) where !name.type.mirrorsARow {
            var record = SyncRecord(name: name, zone: zones.zone(for: name.type))
            if name.type == .photo, entries[name.id] == nil {
                unlisted.append(.delete(name, record.zone))
            } else if let content = try await content(of: name, settings, listedBy: entries[name.id]) {
                (record.fields, record.asset) = content
                records.append(record)
            }
        }
        let systemFields = try await ledger.systemFields(of: records.map(\.name))
        let built = Dictionary(records.map { ($0.name, $0) }, uniquingKeysWith: { first, _ in first })
        // In the order asked: the batch's order is the order the zone fills in.
        let ordered: [SyncRecord] = saves.compactMap { save in
            guard var record = built[save.name] else { return nil }
            record.systemFields = systemFields[save.name]
            outgoing[save.name] = save.revision
            return record
        }
        return (ordered, unlisted)
    }

    /// What a record that mirrors no row carries now: its fields, and a photo's file. Nil: nothing to send for it.
    private func content(
        of name: RecordName, _ settings: SyncSettings, listedBy entryID: UUID?
    ) async throws -> (fields: [String: SyncValue], asset: URL?)? {
        switch name.type {
        case .member:
            guard let account = settings.account else { return nil }
            return ([SyncField.Member.userRecordName: .string(account)], nil)
        case .saga:
            return settings.sagaFields.map { ($0, nil) }
        case .photo:
            guard let entryID, let file = try await photos.fileURL(id: name.id) else { return nil }
            return ([SyncField.Photo.entryID: .string(entryID.uuidString)], file)
        default:
            return ([:], nil)
        }
    }

    /// The entry that lists each photo.
    private func photoEntries(_ feed: StoreChangeFeed) async throws -> [String: UUID] {
        var entries: [String: UUID] = [:]
        for (entryID, photoIDs) in try await feed.entryPhotos() {
            for photoID in photoIDs { entries[photoID] = entryID }
        }
        return entries
    }

    // MARK: - Sent

    /// What an engine reports of a batch (ADR-0065 §4). A record saved or deleted leaves `Sync.store`, unless it
    /// changed while the batch was out; a photo saved is checked against the entries as they are now, since the one
    /// that listed it when the batch was built may have let go of it.
    ///
    /// A save that met a newer record is merged and goes again; one whose record or zone is not there waits for the
    /// next fetch to say why; one for which iCloud has no room waits for room. Any other failure stays in `Sync.store`
    /// and is given to the engine again with what is given next: after the dad's next change, a fetch that ends, or a
    /// launch.
    func sent(_ sent: SentRecords, from database: SyncDatabase, _ ledger: SyncLedger) async throws {
        // A record already gone is deleted.
        let deleted = sent.deleted.map(\.name) + sent.failedDeletions.filter { $0.error == .unknownItem }.map(\.change.name)
        let savedAPhoto = sent.saved.contains { $0.name.type == .photo }
        try await ledger.sent(
            saved: sent.saved, revisions: outgoing,
            photoEntries: savedAPhoto ? try await photoEntries(try await saga.open().feed) : [:], deleted: deleted
        )
        let again = Set(sent.saved.map(\.name) + deleted)
        var asNew: [RecordName] = []
        var held = sent.failedDeletions.filter { $0.error == .zoneNotFound }.map(\.change.name)
        var isFull = sent.failedDeletions.contains { $0.error == .quotaExceeded }
        for failure in sent.failed {
            switch failure.error {
            case .serverRecordChanged(let server): try await resolve(server, ledger)
            case .unknownItem: asNew.append(failure.record.name)
            case .zoneNotFound: held.append(failure.record.name)
            case .quotaExceeded: isFull = true
            case .other: break
            }
        }
        try await ledger.hold(asNew, asNew: true)
        try await ledger.hold(held, asNew: false)
        // In the partner's iCloud a zone that isn't there is not this parent's to make: the next fetch decides.
        if database == .shared, !held.isEmpty { familyZoneNotFound = true }
        if isFull { try await ledger.pause(.iCloudFull, full: database) }
        for name in sent.saved.map(\.name) + sent.failed.map(\.record.name) + deleted { outgoing[name] = nil }
        // The engine has let go of everything it sent: a record that changed while its batch was out goes again now.
        let settings = try await ledger.settings()
        if settings.pause == nil {
            let waiting = try await ledger.pending().filter { !$0.behindFetch && again.contains($0.name) }
            await engines[database]?.add(changes(for: waiting, in: database, settings))
        }
        try await endMove(ledger)
    }

    /// A save met a record newer than the one it was set on. The server's record is applied like a fetched one, the
    /// waiting fields left alone, and its system fields kept; the change still waits, so it is given again and goes
    /// set on that record: one merge path, not two (ADR-0065 §4). A save onto a child deleted for good is forgotten
    /// instead, and the marker deletes the child here. A photo or an offer the zone already holds needs nothing more:
    /// its save is forgotten as for one that is fetched (`SyncLedger.fetched`). Unless no entry lists the photo any
    /// more (taken off, or its entry deleted, since the save began to wait): the zone holds it and nothing else would
    /// delete it, so its deletion takes the save's place, and goes with what `apply` gives the engine.
    private func resolve(_ server: SyncRecord, _ ledger: SyncLedger) async throws {
        if server.name.type == .photo, try await photoEntries(try await saga.open().feed)[server.name.id] == nil {
            try await ledger.record([.delete(server.name)])
        } else if FieldMerge.resolve(server: server) == .drop {
            try await ledger.drop([server.name])
        }
        try await apply(fetched: [server], deleted: [], ledger)
    }
}
