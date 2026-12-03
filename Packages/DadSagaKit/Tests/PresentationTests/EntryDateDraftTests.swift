import Foundation
import Presentation
import Testing

/// A first's date from its photos, until the dad sets it himself (ADR-0101).
@Suite("Entry date draft")
struct EntryDateDraftTests {
    let opened = Date(timeIntervalSince1970: 10_000_000)
    let earliest = Date(timeIntervalSince1970: 1_000_000)
    var range: ClosedRange<Date> { earliest...opened }
    let taken = Date(timeIntervalSince1970: 5_000_000)

    func draft(photosMayDate: Bool = true) -> EntryDateDraft {
        EntryDateDraft(opened: opened, range: range, photosMayDate: photosMayDate)
    }

    func photos(_ dates: Date?...) -> PhotoDrafts {
        var photos = PhotoDrafts()
        photos.append(dates.enumerated().map { PickedPhoto(Data([UInt8($0.offset)]), takenAt: $0.element) })
        return photos
    }

    @Test("Given a photo that says when it was taken, when it is picked, then the date is that time, from the photo")
    func photoSetsTheDate() {
        let photos = photos(taken)
        #expect(draft().date(with: photos) == taken)
        #expect(draft().isFromPhoto(photos))
    }

    @Test("Given a photo that says no time, when it is picked, then the date stays as it opened")
    func noDateChangesNothing() {
        let photos = photos(nil)
        #expect(draft().date(with: photos) == opened)
        #expect(!draft().isFromPhoto(photos))
    }

    @Test("Given a date the dad set, when a dated photo is picked before or after it, then his date stays")
    func handEditWins() {
        var draft = draft()
        let his = Date(timeIntervalSince1970: 8_000_000)
        #expect(draft.date(with: photos(taken)) == taken)

        draft.setByHand(his)

        #expect(draft.date(with: photos(taken)) == his)
        #expect(draft.date(with: photos(taken, earliest)) == his)
        #expect(!draft.isFromPhoto(photos(taken)))
    }

    @Test("Given a photo before the earliest day, when it is picked, then the date stays: never clamped")
    func beforeTheRangeIsSkipped() {
        let photos = photos(earliest.addingTimeInterval(-1))
        #expect(draft().date(with: photos) == opened)
        #expect(!draft().isFromPhoto(photos))
    }

    @Test("Given photos taken on the range's first and last instants, when picked, then each may date it")
    func boundsAreInside() {
        #expect(draft().date(with: photos(earliest)) == earliest)
        #expect(draft().date(with: photos(opened)) == opened)
        #expect(draft().isFromPhoto(photos(opened)))
    }

    @Test("Given a photo after now, when it is picked, then the date stays")
    func futureIsSkipped() {
        #expect(draft().date(with: photos(opened.addingTimeInterval(60))) == opened)
    }

    @Test("Given several photos, when one is out of range, then the earliest in range wins, whichever is the cover")
    func earliestInRangeWins() throws {
        let later = taken.addingTimeInterval(3_600)
        var photos = photos(later, earliest.addingTimeInterval(-86_400), taken, nil)
        #expect(draft().date(with: photos) == taken)

        photos.makeCover(id: try #require(photos.items.last?.id))
        #expect(draft().date(with: photos) == taken)

        photos.remove(id: try #require(photos.items.first { $0.takenAt == taken }?.id))
        #expect(draft().date(with: photos) == later)

        photos.remove(id: try #require(photos.items.first { $0.takenAt == later }?.id))
        #expect(draft().date(with: photos) == opened)
    }

    @Test("Given a form whose photos may not date it, when a dated photo is picked, then the date stays")
    func photosMayNotDate() {
        #expect(draft(photosMayDate: false).date(with: photos(taken)) == opened)
        #expect(!draft(photosMayDate: false).isFromPhoto(photos(taken)))
    }

    @Test("Given a stored photo, when the form opens, then it says no time")
    func storedPhotosSayNoTime() {
        #expect(draft().date(with: PhotoDrafts(storedIDs: ["a"])) == opened)
    }
}
