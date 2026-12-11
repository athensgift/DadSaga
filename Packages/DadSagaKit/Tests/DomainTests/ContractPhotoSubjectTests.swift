import ContractTestSupport
import Domain
import Foundation
import Testing

/// `contract/rules/photo-subject.json`, replayed by Android's suite of the same name (ADR-0121 §3). The other tests
/// are the record's own checklist. `.serialized`, as a suite that records (ADR-0084 §3).
@Suite("Contract photo subject", .serialized)
struct ContractPhotoSubjectTests {
    private let cases = PhotoSubjectContract.recorded().cases

    private func recorded(_ name: String) throws -> PhotoSubjectContract.Case {
        try #require(cases.first { $0.name == name }, "\(name)")
    }

    private func fraction(_ text: String) throws -> Double {
        Double(bitPattern: try #require(UInt64(text, radix: 16), "\(text)"))
    }

    /// The one test that writes `contract/rules/photo-subject.json`.
    @Test("Given the photos of the cases, when finding each one's subject, then it is what photo-subject.json records")
    func recordedSubjects() throws {
        try Contract.check(PhotoSubjectContract.recorded(), at: "rules/photo-subject.json")
    }

    @Test("Given the cases, when reading their names, then each is there once and answers for each of its faces")
    func namesAndAnswers() {
        #expect(Set(cases.map(\.name)).count == cases.count)
        for photo in cases {
            #expect(photo.foreground.count == photo.faces.count, "\(photo.name)")
        }
    }

    @Test("Given a face at a third of the tallest, when recorded, then it is near, and an ulp under it is not")
    func boundary() throws {
        #expect(try recorded("exactly a third of the tallest").foreground == [true, true])
        #expect(try recorded("an ulp over a third of the tallest").foreground == [true, true])
        #expect(try recorded("an ulp under a third of the tallest").foreground == [true, false])
        // A child's face in the background doesn't make the film a child's.
        let child = try recorded("a child an ulp under a third of an adult")
        #expect(child.foreground == [true, false])
        #expect(child.framing?.showsChild == false)
        // A third is multiplied, never divided: at this height the two differ, so the golden tells them apart.
        #expect(PhotoSubjectContract.tallest * (1.0 / 3) != PhotoSubjectContract.tallest / 3)
    }

    @Test("Given faces at every edge and corner, when recorded, then each framing stays inside the photo and holds its face")
    func edgesAndCorners() throws {
        let names = [
            "at the left edge", "at the top edge", "at the right edge", "at the bottom edge",
            "in the top left corner", "in the top right corner", "in the bottom left corner",
            "in the bottom right corner", "the whole photo", "faces in opposite corners"
        ]
        for name in names {
            let photo = try recorded(name)
            let framing = try #require(photo.framing, "\(name)").region
            let (left, top) = (try fraction(framing.left), try fraction(framing.top))
            let (right, bottom) = (left + (try fraction(framing.width)), top + (try fraction(framing.height)))
            #expect(left >= 0 && top >= 0 && right <= 1 + 1e-12 && bottom <= 1 + 1e-12, "\(name)")
            for face in photo.faces {
                let (faceLeft, faceTop) = (try fraction(face.region.left), try fraction(face.region.top))
                #expect(left <= faceLeft && top <= faceTop, "\(name)")
                #expect(right >= faceLeft + (try fraction(face.region.width)) - 1e-12, "\(name)")
                #expect(bottom >= faceTop + (try fraction(face.region.height)) - 1e-12, "\(name)")
            }
        }
        // Clamped at the corner itself: the margin there is cut to nothing.
        let corner = try #require(try recorded("in the top left corner").framing).region
        #expect(try fraction(corner.left) == 0 && (try fraction(corner.top)) == 0)
    }

    @Test("Given a child among adults, when recorded, then the framing is the child's; with no child, everyone's")
    func childOrEveryone() throws {
        let mixed = try recorded("an adult, a child and an adult")
        let (place, size) = (PhotoSubjectContract.places[1], PhotoSubjectContract.placedSize)
        let region = PhotoRegion(left: place.0, top: place.1, width: size.width, height: size.height)
        let child = PhotoSubject.framing(
            faces: [PhotoFace(region: region, isChild: true)],
            salientObjects: []
        )
        #expect(mixed.framing?.showsChild == true)
        #expect(mixed.framing?.region == child.map { PhotoSubjectContract.Region($0.region) })

        // Android's faces have no age: every near face, and never a child's film (ADR-0121 §1).
        let unknown = try recorded("no known age, three times")
        let adults = try recorded("two adults")
        #expect(unknown.framing?.showsChild == false && adults.framing?.showsChild == false)
        let everyone = try fraction(try #require(unknown.framing).region.width)
        #expect(everyone > (try fraction(try #require(mixed.framing).region.width)))
        #expect(Set(cases.compactMap(\.framing?.showsChild)) == [true, false])
        #expect(Set(cases.flatMap(\.faces).map(\.isChild)) == [true, false, nil])
    }

    @Test("Given salient objects, when recorded, then they are the subject only in a photo with no face")
    func saliencyOnlyWithoutFaces() throws {
        let alone = try recorded("a face and a salient object")
        let without = PhotoSubject.framing(
            faces: [PhotoFace(region: PhotoRegion(left: 0.1, top: 0.1, width: 0.2, height: 0.2), isChild: nil)],
            salientObjects: []
        )
        #expect(alone.framing?.region == without.map { PhotoSubjectContract.Region($0.region) })

        let objects = try recorded("no face, one salient object at an edge")
        #expect(objects.framing?.region == objects.salientObjects.first)
        #expect(objects.framing?.showsChild == false)
        #expect(try recorded("nothing").framing == nil)
        // Every photo with a face has a subject: its tallest face is always near.
        for photo in cases where !photo.faces.isEmpty {
            #expect(photo.framing != nil && photo.foreground.contains(true), "\(photo.name)")
        }
    }
}
