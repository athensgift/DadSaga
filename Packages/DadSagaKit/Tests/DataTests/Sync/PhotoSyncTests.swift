import Application
import Domain
import Foundation
import Testing
@testable import Data

/// A photo is a record of its own (ADR-0065 §1, §2): sent once for the entry that lists it, deleted when the entry
/// stops listing it or goes, and placed under its own id, byte for byte, when it comes from another iPhone.
@Suite("Photos, in iCloud", .serialized)
struct PhotoSyncTests: SyncBench {
    let root = FileManager.default.temporaryDirectory.appending(path: "dadsaga-photos-" + UUID().uuidString)
    let lena = Child(name: "Λένα", birthDay: .day(2025, 6, 2), gender: .girl, skinTone: .light)
    let nikos = Child(name: "Νίκος", birthDay: nil)

    func entry(_ entry: ProgressEvent, listing photoIDs: [String]) -> ProgressEvent {
        ProgressEvent(
            id: entry.id, kind: entry.kind, childID: entry.childID, date: entry.date, note: entry.note,
            photoIDs: photoIDs
        )
    }

    @Test("Given an entry and its photo from another iPhone, when they come, in either order, then the photo is stored")
    func aFetchedPhotoIsPlacedUnderItsID() async throws {
        defer { try? FileManager.default.removeItem(at: root) }
        let cloud = makeCloud()
        let (phone, mine) = try await started(on: cloud)
        let jpeg = try await phone.photos.storedData(id: mine.photoIDs[0])
        let file = root.appending(path: "from-the-other-iphone.jpg")
        try jpeg.write(to: file)
        let sent = await cloud.requests.count

        for reversed in [false, true] {
            await cloud.setDeliversInReverse(reversed)
            let photoID = UUID().uuidString
            let other = ProgressEvent(kind: .quest(id: "q1"), childID: nikos.id, date: .now, photoIDs: [photoID])
            let zones = SyncZones(family: try await phone.family())
            await cloud.write(ProgressEventRecord(event: other).syncRecord(fields: nil, zones: zones), as: "dad")
            var photo = try await record(.photo(photoID), ["entryID": .string(other.id.uuidString)], for: phone)
            photo.asset = file
            await cloud.write(photo, as: "dad")

            try await settle(phone)

            #expect(try await phone.photos.storedData(id: photoID) == jpeg)
            #expect(try await phone.store.progress.fetchEvents().contains(other))
            #expect(try await phone.ledger().knownPhotos()[photoID] == other.id)
        }
        // Nothing of it is sent back, at a resume either.
        await phone.coordinator.resume()
        try await settle(phone)
        #expect(await cloud.requests.count == sent)
    }

    @Test("Given an entry that came without its photo, and a kill, when the photo comes at the next launch, then it isn't sent")
    func aPhotoThatComesAfterAKillIsNotUploadedAgain() async throws {
        defer { try? FileManager.default.removeItem(at: root) }
        let cloud = makeCloud()
        let (phone, mine) = try await started(on: cloud)
        let jpeg = try await phone.photos.storedData(id: mine.photoIDs[0])
        let file = root.appending(path: "from-the-other-iphone.jpg")
        try jpeg.write(to: file)
        let photoID = UUID().uuidString
        let other = ProgressEvent(kind: .quest(id: "q1"), childID: nikos.id, date: .now, photoIDs: [photoID])
        let zones = SyncZones(family: try await phone.family())
        await cloud.write(ProgressEventRecord(event: other).syncRecord(fields: nil, zones: zones), as: "dad")
        try await settle(phone)
        #expect(try await phone.store.progress.fetchEvents().contains(other))

        // At launch the entry lists a photo the zone isn't known to hold, so its record waits to be sent.
        let again = phone.relaunched()
        await again.coordinator.resume()
        var photo = try await record(.photo(photoID), ["entryID": .string(other.id.uuidString)], for: again)
        photo.asset = file
        await cloud.write(photo, as: "dad")
        let sent = await cloud.requests.count
        try await again.fetch()
        try await again.send()

        // The zone's photo is final: nothing waits for it any more, and its bytes are not uploaded again.
        #expect(try await again.photos.storedData(id: photoID) == jpeg)
        #expect(await cloud.requests.count == sent)
        #expect(try await again.ledger().pending().isEmpty)
        #expect(await again.device.engine()?.pending.isEmpty == true)
    }

    @Test("Given an entry's photos in iCloud, when the dad removes one, then its record goes; deleting the entry takes the rest")
    func photosGoWithWhatListedThem() async throws {
        defer { try? FileManager.default.removeItem(at: root) }
        let cloud = makeCloud()
        let (phone, recorded) = try await started(on: cloud)
        let first = recorded.photoIDs[0]
        let second = try await phone.photos.save(try smallImage())

        try await phone.store.progress.update(entry(recorded, listing: [first, second]))
        try await settle(phone)
        #expect(try await phone.cloudRecord(.photo(second)) == ["entryID": .string(recorded.id.uuidString)])

        try await phone.store.progress.update(entry(recorded, listing: [second]))
        try await settle(phone)
        #expect(try await phone.cloudRecord(.photo(first)) == nil)
        #expect(try await phone.cloudRecord(.photo(second)) != nil)
        #expect(try await phone.cloudRecord(.entry(recorded.id))?["photoIDs"] == .strings([second]))

        try await phone.store.progress.delete(id: recorded.id)
        try await settle(phone)
        #expect(try await phone.cloudRecord(.photo(second)) == nil)
        #expect(try await phone.cloudRecord(.entry(recorded.id)) == nil)
        #expect(try await phone.ledger().knownPhotos().isEmpty)
        #expect(try await phone.ledger().pending().isEmpty)
    }

    @Test("Given a photo's first upload on its way, when the dad takes it off the entry, then its record leaves iCloud")
    func aPhotoTakenOffWhileItsUploadIsOutLeavesICloud() async throws {
        defer { try? FileManager.default.removeItem(at: root) }
        let cloud = makeCloud()
        let (phone, recorded) = try await started(on: cloud)
        let first = recorded.photoIDs[0]
        let second = try await phone.photos.save(try smallImage())
        try await phone.store.progress.update(entry(recorded, listing: [first, second]))
        await phone.coordinator.drain()
        let without = entry(recorded, listing: [first])
        await cloud.whileNextRequestIsOut {
            try? await phone.store.progress.update(without)
            await phone.coordinator.drain()
        }

        try await settle(phone)

        // The entry stays, with the photo it still lists.
        #expect(try await phone.cloudRecord(.photo(second)) == nil)
        #expect(try await phone.cloudRecord(.photo(first)) != nil)
        #expect(try await phone.cloudRecord(.entry(recorded.id))?["photoIDs"] == .strings([first]))
        #expect(try await phone.ledger().knownPhotos() == [first: recorded.id])
        #expect(try await phone.ledger().pending().isEmpty)
        #expect(await phone.device.engine()?.pending.isEmpty == true)
    }

    @Test("Given a photo fetched while its entry's deletion waits, then it leaves iCloud with the entry")
    func aPhotoFetchedWhileItsEntrysDeletionWaitsGoesWithIt() async throws {
        defer { try? FileManager.default.removeItem(at: root) }
        let cloud = makeCloud()
        let (phone, recorded) = try await started(on: cloud)
        let file = root.appending(path: "from-the-other-iphone.jpg")
        try await phone.photos.storedData(id: recorded.photoIDs[0]).write(to: file)
        // Another iPhone added a photo to the entry; its record is in iCloud, not here yet.
        let photoID = UUID().uuidString
        var photo = try await record(.photo(photoID), ["entryID": .string(recorded.id.uuidString)], for: phone)
        photo.asset = file
        await cloud.write(photo, as: "dad")

        try await phone.store.progress.delete(id: recorded.id)
        await phone.coordinator.drain()
        try await phone.fetch()
        try await settle(phone)

        #expect(try await phone.cloudRecord(.photo(photoID)) == nil)
        #expect(try await phone.cloudRecord(.photo(recorded.photoIDs[0])) == nil)
        #expect(try await phone.cloudRecord(.entry(recorded.id)) == nil)
        #expect(try await phone.ledger().knownPhotos().isEmpty)
        #expect(try await phone.ledger().pending().isEmpty)
    }

    @Test("Given a photo iCloud already holds, when its save meets it after the dad took it off the entry, then it leaves iCloud")
    func aPhotoMetInICloudThatNoEntryListsLeavesICloud() async throws {
        defer { try? FileManager.default.removeItem(at: root) }
        let cloud = makeCloud()
        let (phone, recorded) = try await started(on: cloud)
        let first = recorded.photoIDs[0]
        let second = try await phone.photos.save(try smallImage())
        try await phone.store.progress.update(entry(recorded, listing: [first, second]))
        await phone.coordinator.drain()
        // Its upload reached iCloud with no report (a kill): the save that waits will meet the record there.
        var photo = try await record(.photo(second), ["entryID": .string(recorded.id.uuidString)], for: phone)
        photo.asset = try await phone.photos.fileURL(id: second)
        await cloud.write(photo, as: "dad")
        let without = entry(recorded, listing: [first])
        await cloud.whileNextRequestIsOut {
            try? await phone.store.progress.update(without)
            await phone.coordinator.drain()
        }

        try await settle(phone)

        #expect(try await phone.cloudRecord(.photo(second)) == nil)
        #expect(try await phone.ledger().knownPhotos() == [first: recorded.id])
        #expect(try await phone.cloudRecord(.entry(recorded.id))?["photoIDs"] == .strings([first]))
        #expect(try await phone.ledger().pending().isEmpty)
    }

    @Test("Given an entry and its photo uploaded with no report before a kill, when the dad deletes it, then both leave iCloud")
    func aPhotoWhoseUploadWasNeverReportedGoesWithItsEntry() async throws {
        defer { try? FileManager.default.removeItem(at: root) }
        let cloud = makeCloud()
        let (phone, _) = try await started(on: cloud)
        let photoID = try await phone.photos.save(try smallImage())
        let short = ProgressEvent(kind: .quest(id: "q1"), childID: nikos.id, date: .now, photoIDs: [photoID])
        try await phone.store.progress.add(short)
        await phone.coordinator.drain()
        // The request reached iCloud; the app was killed before iCloud's report reached it.
        let zones = SyncZones(family: try await phone.family())
        await cloud.write(ProgressEventRecord(event: short).syncRecord(fields: nil, zones: zones), as: "dad")
        var photo = try await record(.photo(photoID), ["entryID": .string(short.id.uuidString)], for: phone)
        photo.asset = try await phone.photos.fileURL(id: photoID)
        await cloud.write(photo, as: "dad")
        let again = phone.relaunched()
        await again.coordinator.resume()

        // The photo's save still waits, with no entry to list it when its batch is built: its deletion goes instead.
        try await again.store.progress.delete(id: short.id)
        await again.coordinator.drain()
        try await again.send()
        try await settle(again)

        #expect(try await again.cloudRecord(.photo(photoID)) == nil)
        #expect(try await again.cloudRecord(.entry(short.id)) == nil)
        #expect(try await again.ledger().knownPhotos()[photoID] == nil)
        #expect(try await again.ledger().pending().isEmpty)
    }

    // The entry's save and deletion merge to a deletion; the photo's save finds no entry when its batch is built and
    // goes as a deletion too: the zone may hold either (a report that never came), and deleting what it lacks is free.
    @Test("Given an entry with a photo never sent, when the dad deletes the entry, then only their deletions are sent")
    func aPhotoThatOnlyWaitedGoesAsItsDeletion() async throws {
        defer { try? FileManager.default.removeItem(at: root) }
        let cloud = makeCloud()
        let (phone, _) = try await started(on: cloud)
        let before = try await phone.cloudNames()
        let photoID = try await phone.photos.save(try smallImage())
        let short = ProgressEvent(kind: .quest(id: "q1"), childID: nikos.id, date: .now, photoIDs: [photoID])

        try await phone.store.progress.add(short)
        await phone.coordinator.drain()
        try await phone.store.progress.delete(id: short.id)
        try await settle(phone)

        #expect(try await phone.cloudNames() == before)
        #expect(try await phone.ledger().pending().isEmpty)
        #expect(await phone.device.engine()?.pending.isEmpty == true)
    }
}
