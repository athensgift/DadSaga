import Application
import Domain
import Foundation
import Testing
@testable import Data

/// What a read of the photos this iPhone lacks is answered, name by name (ADR-0128 §3, §4): a record is placed, a
/// photo the zone no longer holds or whose file can't be placed waits for the next launch, and one that got no
/// answer, or a read that failed whole, is asked for again at the next fetch's end.
@Suite("Photos this iPhone lacks, as iCloud answers", .serialized)
struct MissingPhotoReadTests: SyncBench {
    let root = FileManager.default.temporaryDirectory.appending(path: "dadsaga-lacking-read-" + UUID().uuidString)
    let lena = Child(name: "Λένα", birthDay: .day(2025, 6, 2), gender: .girl, skinTone: .light)
    let nikos = Child(name: "Νίκος", birthDay: nil)

    /// The dad's entry with 27 photos, all in iCloud, and none of their files on the iPhone any more: more than one
    /// read asks for. The iPhone as it was before its next launch, and each photo's bytes.
    func manyPhotosLacking(on cloud: FakeCloud) async throws -> (SyncPhone, [String: Data]) {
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
        return (phone, stored)
    }

    /// The photos' records, in the order they are read.
    func names(_ stored: [String: Data]) -> [RecordName] {
        stored.keys.sorted().map(RecordName.photo)
    }

    /// The app launched again, and its read of the photos it lacks has run.
    func launched(_ phone: SyncPhone) async -> SyncPhone {
        let again = phone.relaunched()
        await again.coordinator.resume()
        await again.coordinator.lackingPhotosRead()
        return again
    }

    @Test("Given more photos lacking than one read asks for, when the app launches, then they come in reads of 25, in order")
    func manyLackingPhotosComeInChunks() async throws {
        defer { try? FileManager.default.removeItem(at: root) }
        let cloud = makeCloud()
        let (phone, stored) = try await manyPhotosLacking(on: cloud)
        let names = names(stored)

        let again = await launched(phone)

        #expect(await cloud.reads == [Array(names.prefix(25)), Array(names.dropFirst(25))])
        for name in names {
            #expect(try await again.photos.storedData(id: name.id) == stored[name.id])
        }
    }

    @Test("Given one record a read gets no answer for, then the rest of its chunk and the next come, and it is asked for again")
    func aRecordWithNoAnswerStopsNothingAndIsAskedForAgain() async throws {
        defer { try? FileManager.default.removeItem(at: root) }
        let cloud = makeCloud()
        let (phone, stored) = try await manyPhotosLacking(on: cloud)
        let names = names(stored)
        let unanswered = names[3]
        await cloud.leaveUnanswered([unanswered])

        let again = await launched(phone)

        #expect(await cloud.reads == [Array(names.prefix(25)), Array(names.dropFirst(25))])
        for name in names where name != unanswered {
            #expect(try await again.photos.storedData(id: name.id) == stored[name.id])
        }
        #expect(try await again.photos.fileURL(id: unanswered.id) == nil)
        // No answer is not "it can't be placed": the next fetch's end asks again, in the same run.
        try await again.fetch()
        #expect(await cloud.reads.count == 3)
        #expect(await cloud.reads.last == [unanswered])
        await cloud.leaveUnanswered([])
        try await again.fetch()
        #expect(try await again.photos.storedData(id: unanswered.id) == stored[unanswered.id])
    }

    @Test("Given a chunk read of which no photo could be placed, then the read ends there, and the rest come at the next fetch")
    func aChunkOfWhichNothingCouldBePlacedEndsTheRead() async throws {
        defer { try? FileManager.default.removeItem(at: root) }
        let cloud = makeCloud()
        let (phone, stored) = try await manyPhotosLacking(on: cloud)
        let names = names(stored)
        // As with a full disk: nothing of the first chunk can be placed.
        await cloud.evictStagedAssets(next: 25)

        let again = await launched(phone)
        #expect(await cloud.reads == [Array(names.prefix(25))])

        try await again.fetch()
        #expect(await cloud.reads == [Array(names.prefix(25)), Array(names.dropFirst(25))])
        for name in names.dropFirst(25) {
            #expect(try await again.photos.storedData(id: name.id) == stored[name.id])
        }
        #expect(try await again.photos.fileURL(id: names[0].id) == nil)
        // The first chunk's are downloaded once more at the next launch, not before.
        try await again.fetch()
        #expect(await cloud.reads.count == 2)
        let third = await launched(again)
        for name in names {
            #expect(try await third.photos.storedData(id: name.id) == stored[name.id])
        }
    }

    @Test("Given a photo not placed and a read that failed whole, when the next fetch ends in the same run, then it is stored")
    func aReadThatFailedWholeMarksNothing() async throws {
        defer { try? FileManager.default.removeItem(at: root) }
        let cloud = makeCloud()
        let (phone, _) = try await started(on: cloud)
        let (entry, jpeg) = try await entryFromTheOtherIPhone(for: phone)
        await cloud.evictStagedAssets(next: 1)
        await cloud.failNextRead()
        try await phone.fetch()
        #expect(try await phone.photos.fileURL(id: entry.photoIDs[0]) == nil)

        try await phone.fetch()

        #expect(try await phone.photos.storedData(id: entry.photoIDs[0]) == jpeg)
        #expect(await cloud.reads == [[.photo(entry.photoIDs[0])]])
    }

    @Test("Given a lacking photo the zone no longer holds, when fetches end, then it is read once, and once at the next launch")
    func aPhotoTheZoneNoLongerHoldsIsReadOncePerLaunch() async throws {
        defer { try? FileManager.default.removeItem(at: root) }
        let cloud = makeCloud()
        let (phone, mine) = try await started(on: cloud)
        let photo = RecordName.photo(mine.photoIDs[0])
        await phone.photos.delete(id: photo.id)
        // Its record went from the zone, and this iPhone hasn't fetched the family's zone since.
        await cloud.delete(photo, in: try await phone.family(), as: "dad")

        let again = await launched(phone)
        #expect(await cloud.reads == [[photo]])
        // A fetch of the parent's own zone ends: the same database, and nothing new of the family.
        try await again.device.engine()?.fetchChanges(in: [.personal])
        await again.coordinator.lackingPhotosRead()
        #expect(await cloud.reads == [[photo]])

        let third = await launched(again)
        #expect(await cloud.reads == [[photo], [photo]])
        #expect(try await third.photos.fileURL(id: photo.id) == nil)
        #expect(try await third.store.progress.fetchEvents() == [mine])
    }

    @Test("Given a photo only her own zone still holds, when she joins, then it is read from that zone and sent to the family's")
    func aPhotoOnlyTheZoneSheLeftHoldsIsReadFromIt() async throws {
        defer { try? FileManager.default.removeItem(at: root) }
        let cloud = makeCloud()
        let (dad, _) = try await started("dad", on: cloud)
        let partner = try await partnerAlone(on: cloud)
        let mum = partner.phone
        let photoID = try await mum.photos.save(try smallImage())
        let jpeg = try await mum.photos.storedData(id: photoID)
        let pictured = try await mum.record(partner.ownLena, by: .partner, minute: 2, photoIDs: [photoID])
        try await settle(mum)
        let (own, zone) = (try await mum.family(), try await dad.family())
        // The file is no longer on this iPhone (swept, or a restore that came without it): iCloud has the only copy.
        await mum.photos.delete(id: photoID)
        await cloud.share(zone, with: "mum")

        try await mum.coordinator.join(zone, childMap: ChildMap(familyIDs: [partner.ownLena.id: lena.id]))
        try await settle(dad, mum)

        #expect(await cloud.reads == [[.photo(photoID)]])
        #expect(try await mum.photos.storedData(id: photoID) == jpeg)
        #expect(await cloud.asset(of: .photo(photoID), in: zone, of: "dad") == jpeg)
        #expect(try await dad.photos.storedData(id: photoID) == jpeg)
        #expect(try await dad.entryIDs().contains(pictured.id))
        // Only then does the zone she left go.
        #expect(await !cloud.zones(of: "mum").contains(own))
        #expect(try await mum.ledger().settings().oldFamilyZoneID == nil)
        #expect(try await mum.ledger().pending().isEmpty)
    }
}
