import Application
import Domain
import Foundation
import Testing
@testable import Data

/// A photo an entry lists and the zone holds, but this iPhone has no file for, is read again by its record: at
/// launch, and after each fetch of the family (ADR-0128). Nothing is stored about it, and nothing is sent.
@Suite("Photos this iPhone lacks", .serialized)
struct MissingPhotoTests: SyncBench {
    let root = FileManager.default.temporaryDirectory.appending(path: "dadsaga-lacking-" + UUID().uuidString)
    let lena = Child(name: "Λένα", birthDay: .day(2025, 6, 2), gender: .girl, skinTone: .light)
    let nikos = Child(name: "Νίκος", birthDay: nil)

    /// Another of the dad's iPhones records an entry with one photo, `bytes`; nil: a JPEG as the app stores one.
    /// Returned with the photo's bytes as iCloud holds them.
    @discardableResult
    func entryFromTheOtherIPhone(
        for phone: SyncPhone, photo bytes: Data? = nil, photoID: String = UUID().uuidString
    ) async throws -> (ProgressEvent, Data) {
        let stored = try await phone.photos.storedData(id: try #require(try await phone.photos.storedPhotos().first).id)
        let bytes = bytes ?? stored
        let file = root.appending(path: "from-the-other-iphone-\(UUID().uuidString).jpg")
        try bytes.write(to: file)
        let entry = ProgressEvent(kind: .quest(id: "q1"), childID: nikos.id, date: .now, photoIDs: [photoID])
        let zones = SyncZones(family: try await phone.family())
        await phone.cloud.write(ProgressEventRecord(event: entry).syncRecord(fields: nil, zones: zones), as: "dad")
        var photo = try await record(.photo(photoID), ["entryID": .string(entry.id.uuidString)], for: phone)
        photo.asset = file
        await phone.cloud.write(photo, as: "dad")
        return (entry, bytes)
    }

    @Test("Given a fetched photo whose staged file went before it was placed, when the fetch ends, then it is read and stored")
    func aPhotoThatCouldNotBePlacedComesAtTheFetchsEnd() async throws {
        defer { try? FileManager.default.removeItem(at: root) }
        let cloud = makeCloud()
        let (phone, _) = try await started(on: cloud)
        let (entry, jpeg) = try await entryFromTheOtherIPhone(for: phone)
        let sent = await cloud.requests.count
        await cloud.evictStagedAssets(next: 1)

        try await settle(phone)

        #expect(try await phone.photos.storedData(id: entry.photoIDs[0]) == jpeg)
        #expect(try await phone.store.progress.fetchEvents().contains(entry))
        #expect(try await phone.ledger().knownPhotos()[entry.photoIDs[0]] == entry.id)
        // A read changes no record, and the photo meets `Sync.store` already knowing it: nothing is sent.
        #expect(await cloud.requests.count == sent)
        #expect(try await phone.ledger().pending().isEmpty)
    }

    @Test("Given a photo that couldn't be placed and a read that failed, when the app is launched again, then it is stored")
    func aLackingPhotoComesAtTheNextLaunch() async throws {
        defer { try? FileManager.default.removeItem(at: root) }
        let cloud = makeCloud()
        let (phone, _) = try await started(on: cloud)
        let (entry, jpeg) = try await entryFromTheOtherIPhone(for: phone)
        let sent = await cloud.requests.count
        await cloud.evictStagedAssets(next: 1)
        await cloud.failNextRead()
        try await phone.fetch()
        // The entry shows without its picture meanwhile.
        #expect(try await phone.store.progress.fetchEvents().contains(entry))
        #expect(try await phone.photos.fileURL(id: entry.photoIDs[0]) == nil)

        let again = phone.relaunched()
        await again.coordinator.resume()
        await again.coordinator.lackingPhotosRead()

        #expect(try await again.photos.storedData(id: entry.photoIDs[0]) == jpeg)
        try await settle(again)
        #expect(await cloud.requests.count == sent)
        #expect(try await again.ledger().pending().isEmpty)
    }

    @Test("Given a photo of the dad's own whose file is gone, when the app launches, then iCloud's comes back byte for byte")
    func aPhotoWhoseFileWentIsReadAgainAtLaunch() async throws {
        defer { try? FileManager.default.removeItem(at: root) }
        let cloud = makeCloud()
        let (phone, mine) = try await started(on: cloud)
        let jpeg = try await phone.photos.storedData(id: mine.photoIDs[0])
        let sent = await cloud.requests.count
        await phone.photos.delete(id: mine.photoIDs[0])

        let again = phone.relaunched()
        await again.coordinator.resume()
        await again.coordinator.lackingPhotosRead()

        #expect(try await again.photos.storedData(id: mine.photoIDs[0]) == jpeg)
        #expect(await cloud.reads == [[.photo(mine.photoIDs[0])]])
        try await settle(again)
        #expect(await cloud.requests.count == sent)
        #expect(try await again.ledger().pending().isEmpty)
    }

    @Test("Given more photos lacking than one read asks for, when the app launches, then they come in reads of 25, in order")
    func manyLackingPhotosComeInChunks() async throws {
        defer { try? FileManager.default.removeItem(at: root) }
        let cloud = makeCloud()
        let (phone, mine) = try await started(on: cloud)
        var photoIDs = mine.photoIDs
        for _ in 0..<26 { photoIDs.append(try await phone.photos.save(try smallImage())) }
        try await phone.store.progress.update(ProgressEvent(
            id: mine.id, kind: mine.kind, childID: mine.childID, date: mine.date, note: mine.note, photoIDs: photoIDs
        ))
        try await settle(phone)
        var stored: [String: Data] = [:]
        for photoID in photoIDs {
            stored[photoID] = try await phone.photos.storedData(id: photoID)
            await phone.photos.delete(id: photoID)
        }

        let again = phone.relaunched()
        await again.coordinator.resume()
        await again.coordinator.lackingPhotosRead()

        let names = photoIDs.sorted().map(RecordName.photo)
        #expect(await cloud.reads == [Array(names.prefix(25)), Array(names.dropFirst(25))])
        for photoID in photoIDs {
            #expect(try await again.photos.storedData(id: photoID) == stored[photoID])
        }
    }

    @Test("Given a read of lacking photos out, when a fetch ends with another photo not placed, then one more read follows it")
    func aFetchThatEndsDuringAReadIsFollowedByOneMore() async throws {
        defer { try? FileManager.default.removeItem(at: root) }
        let cloud = makeCloud()
        let (phone, _) = try await started(on: cloud)
        let (first, jpeg) = try await entryFromTheOtherIPhone(for: phone)
        let second = UUID().uuidString
        await cloud.evictStagedAssets(next: 1)
        await cloud.whileNextReadIsOut {
            _ = try? await entryFromTheOtherIPhone(for: phone, photoID: second)
            await cloud.evictStagedAssets(next: 1)
            try? await phone.device.engine()?.fetchChanges()
        }

        try await phone.fetch()

        #expect(await cloud.reads == [[.photo(first.photoIDs[0])], [.photo(second)]])
        #expect(try await phone.photos.storedData(id: first.photoIDs[0]) == jpeg)
        #expect(try await phone.photos.storedData(id: second) == jpeg)
    }

    @Test("Given a photo in iCloud that can never be placed, when fetches end, then it is read once per launch, nothing sent")
    func aPhotoThatCanNeverBePlacedIsReadOncePerLaunch() async throws {
        defer { try? FileManager.default.removeItem(at: root) }
        let cloud = makeCloud()
        let (phone, _) = try await started(on: cloud)
        // Not a JPEG the app stores.
        let (entry, _) = try await entryFromTheOtherIPhone(for: phone, photo: try smallImage())
        let photoID = entry.photoIDs[0]
        let sent = await cloud.requests.count

        try await settle(phone)
        try await phone.fetch()
        try await phone.fetch()
        #expect(await cloud.reads == [[.photo(photoID)]])

        let again = phone.relaunched()
        await again.coordinator.resume()
        await again.coordinator.lackingPhotosRead()
        try await settle(again)
        try await again.fetch()
        #expect(await cloud.reads == [[.photo(photoID)], [.photo(photoID)]])

        #expect(try await again.photos.fileURL(id: photoID) == nil)
        #expect(try await again.store.progress.fetchEvents().contains(entry))
        #expect(try await again.cloudRecord(.photo(photoID)) != nil)
        #expect(await cloud.requests.count == sent)
        #expect(try await again.ledger().pending().isEmpty)
    }

    @Test("Given a lacking photo, when its entry is deleted on another iPhone before it could be read, then it is not read")
    func aLackingPhotoWhoseEntryWentIsNotRead() async throws {
        defer { try? FileManager.default.removeItem(at: root) }
        let cloud = makeCloud()
        let (phone, _) = try await started(on: cloud)
        let (entry, _) = try await entryFromTheOtherIPhone(for: phone)
        let photoID = entry.photoIDs[0]
        await cloud.evictStagedAssets(next: 1)
        await cloud.failNextRead()
        try await phone.fetch()
        #expect(try await phone.ledger().knownPhotos()[photoID] == entry.id)

        let zone = try await phone.family()
        await cloud.delete(.entry(entry.id), in: zone, as: "dad")
        await cloud.delete(.photo(photoID), in: zone, as: "dad")
        try await settle(phone)

        #expect(await cloud.reads.isEmpty)
        #expect(try await phone.photos.fileURL(id: photoID) == nil)
        #expect(try await phone.ledger().knownPhotos()[photoID] == nil)
        #expect(try await !phone.store.progress.fetchEvents().contains(entry))
    }

    @Test("Given a lacking photo being read, when the dad deletes its entry meanwhile, then no file is left, both leave iCloud")
    func anEntryDeletedWhileItsPhotoIsReadLeavesNoFile() async throws {
        defer { try? FileManager.default.removeItem(at: root) }
        let cloud = makeCloud()
        let (phone, _) = try await started(on: cloud)
        let (entry, _) = try await entryFromTheOtherIPhone(for: phone)
        let photoID = entry.photoIDs[0]
        await cloud.evictStagedAssets(next: 1)
        await cloud.whileNextReadIsOut {
            try? await phone.store.progress.delete(id: entry.id)
            await phone.coordinator.drain()
        }

        try await settle(phone)

        #expect(await cloud.reads == [[.photo(photoID)]])
        #expect(try await phone.photos.fileURL(id: photoID) == nil)
        #expect(try await phone.cloudRecord(.entry(entry.id)) == nil)
        #expect(try await phone.cloudRecord(.photo(photoID)) == nil)
        #expect(try await phone.ledger().knownPhotos()[photoID] == nil)
        #expect(try await phone.ledger().pending().isEmpty)
    }

    @Test("Given a lacking photo and a family to follow, when a fetch ends or the app launches, then nothing is read")
    func nothingIsReadWhileTheFamilyWaits() async throws {
        defer { try? FileManager.default.removeItem(at: root) }
        let cloud = makeCloud()
        let (phone, _) = try await started(on: cloud)
        let (entry, _) = try await entryFromTheOtherIPhone(for: phone)
        await cloud.evictStagedAssets(next: 1)
        await cloud.failNextRead()
        try await phone.fetch()
        // The dad's other iPhone moved the saga to another family: this one's zone is about to be left.
        let other: [String: SyncValue] = ["familyZone": .string(UUID().uuidString), "familyOwner": .string("dad")]
        await cloud.write(SyncRecord(name: .saga, zone: .personal, fields: other), as: "dad")

        try await phone.fetch()
        #expect(try await phone.ledger().settings().follow != nil)
        let again = phone.relaunched()
        await again.coordinator.resume()
        await again.coordinator.lackingPhotosRead()
        try await again.fetch()

        #expect(await cloud.reads.isEmpty)
        #expect(try await again.photos.fileURL(id: entry.photoIDs[0]) == nil)
    }

    @Test("Given the owner's photo lacking on the partner's iPhone, when the shared database's fetch ends, then it is read there")
    func thePartnerReadsALackingPhotoFromTheOwnersZone() async throws {
        defer { try? FileManager.default.removeItem(at: root) }
        let family = try await family(on: makeCloud())
        let (dad, mum, cloud) = (family.dad, family.mum, family.cloud)
        let photoID = try await dad.photos.save(try smallImage())
        let entry = try await dad.record(nikos, by: .testDad, minute: 5, photoIDs: [photoID])
        try await dad.sendChanges()
        let sent = await cloud.requests.count
        await cloud.evictStagedAssets(next: 1)

        try await mum.fetch()

        #expect(try await mum.photos.storedData(id: photoID) == (try await dad.photos.storedData(id: photoID)))
        #expect(await cloud.reads == [[.photo(photoID)]])
        #expect(try await mum.entryIDs().contains(entry.id))
        try await settle(dad, mum)
        #expect(await cloud.requests.count == sent)
        #expect(try await mum.ledger().pending().isEmpty)
    }
}
