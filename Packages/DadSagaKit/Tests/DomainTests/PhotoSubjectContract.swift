import ContractTestSupport
import Domain
import Foundation

/// `contract/rules/photo-subject.json`: what a saga film's camera looks at in a photo (ADR-0047 §3, ADR-0120 §3). Each
/// case is a photo's faces and salient objects as a device might find them, with `PhotoSubject`'s answers: whether
/// each face is near, and the framing. Android's detector finds faces without ages, so its cases are among these.
struct PhotoSubjectContract: Codable, Equatable {
    /// A part of a photo, each number as bits.
    struct Region: Codable, Equatable {
        let left: String
        let top: String
        let width: String
        let height: String

        init(_ region: PhotoRegion) {
            left = ContractValues.fractionText(region.left)
            top = ContractValues.fractionText(region.top)
            width = ContractValues.fractionText(region.width)
            height = ContractValues.fractionText(region.height)
        }
    }

    /// `isChild` is a missing key when the device couldn't tell.
    struct Face: Codable, Equatable {
        let region: Region
        var isChild: Bool?
    }

    struct Framing: Codable, Equatable {
        let region: Region
        let showsChild: Bool
    }

    /// `foreground` answers for each face, in order; `framing` is a missing key when the photo has no subject.
    struct Case: Codable, Equatable {
        let name: String
        let faces: [Face]
        let salientObjects: [Region]
        let foreground: [Bool]
        var framing: Framing?
    }

    let cases: [Case]

    static func recorded() -> PhotoSubjectContract {
        PhotoSubjectContract(cases: photos.map { answered($0.name, $0.faces, $0.salientObjects) })
    }

    private static func answered(_ name: String, _ faces: [PhotoFace], _ salientObjects: [PhotoRegion]) -> Case {
        let regions = faces.map(\.region)
        let framing = PhotoSubject.framing(faces: faces, salientObjects: salientObjects)
        return Case(
            name: name,
            faces: faces.map { Face(region: Region($0.region), isChild: $0.isChild) },
            salientObjects: salientObjects.map(Region.init),
            foreground: regions.map { PhotoSubject.isInForeground($0, among: regions) },
            framing: framing.map { Framing(region: Region($0.region), showsChild: $0.showsChild) }
        )
    }
}

// MARK: - The cases

extension PhotoSubjectContract {
    /// A photo as a device might see it: the case's inputs.
    struct Photo {
        let name: String
        let faces: [PhotoFace]
        let salientObjects: [PhotoRegion]

        init(_ name: String, _ faces: [PhotoFace], _ salientObjects: [PhotoRegion]) {
            self.name = name
            self.faces = faces
            self.salientObjects = salientObjects
        }
    }

    /// The tallest face of the boundary cases, and the height at exactly a third of it, as the rule multiplies it:
    /// a height whose third by division is an ulp away, so a port that divides fails the golden.
    static let tallest = 0.29
    static let third = tallest * (1.0 / 3)

    static let photos: [Photo] = fromTheUnitTests + boundary + edgesAndCorners + counts + ages + saliency

    private static func region(_ left: Double, _ top: Double, _ width: Double, _ height: Double) -> PhotoRegion {
        PhotoRegion(left: left, top: top, width: width, height: height)
    }

    private static func face(
        _ left: Double, _ top: Double, _ width: Double, _ height: Double, child: Bool? = nil
    ) -> PhotoFace {
        PhotoFace(region: region(left, top, width, height), isChild: child)
    }

    /// The photos of `PhotoSubjectTests`, in its order.
    private static let fromTheUnitTests: [Photo] = [
        Photo("three sizes", [face(0.1, 0.2, 0.3, 0.3), face(0.5, 0.2, 0.1, 0.11), face(0.85, 0.1, 0.05, 0.05)], []),
        Photo("a small face alone", [face(0.85, 0.1, 0.05, 0.05)], []),
        Photo("a child and an adult", [face(0.6, 0.1, 0.25, 0.25, child: false), face(0.1, 0.4, 0.2, 0.2, child: true)], []),
        Photo("two children", [face(0.1, 0.4, 0.2, 0.2, child: true), face(0.6, 0.3, 0.2, 0.2, child: true)], []),
        Photo("an adult and a face of no known age", [face(0.1, 0.1, 0.2, 0.2, child: false), face(0.6, 0.5, 0.2, 0.2)], []),
        Photo(
            "a child near and one in the background",
            [face(0.1, 0.2, 0.3, 0.3, child: true), face(0.85, 0.1, 0.05, 0.05, child: true)], []
        ),
        Photo(
            "two adults near and a child in the background",
            [
                face(0.1, 0.2, 0.3, 0.4, child: false), face(0.5, 0.2, 0.3, 0.4, child: false),
                face(0.94, 0.7, 0.05, 0.05, child: true)
            ],
            []
        ),
        Photo("no face, two salient objects", [], [region(0.2, 0.5, 0.1, 0.1), region(0.5, 0.6, 0.2, 0.2)]),
        Photo("nothing", [], []),
        Photo("a face at the bottom right", [face(0.85, 0.85, 0.15, 0.15)], []),
        Photo("one child", [face(0.4, 0.3, 0.2, 0.2, child: true)], []),
        Photo("one adult", [face(0.4, 0.3, 0.2, 0.2, child: false)], []),
        Photo("one face of no known age", [face(0.4, 0.3, 0.2, 0.2)], []),
        Photo("no face, one salient object", [], [region(0.4, 0.3, 0.2, 0.2)])
    ]

    /// A second face at a third of the tallest, and an ulp either side of it.
    private static let boundary: [Photo] = [
        Photo("exactly a third of the tallest", [face(0.1, 0.2, 0.3, tallest), face(0.6, 0.4, 0.1, third)], []),
        Photo("an ulp under a third of the tallest", [face(0.1, 0.2, 0.3, tallest), face(0.6, 0.4, 0.1, third.nextDown)], []),
        Photo("an ulp over a third of the tallest", [face(0.1, 0.2, 0.3, tallest), face(0.6, 0.4, 0.1, third.nextUp)], []),
        Photo(
            "a child an ulp under a third of an adult",
            [face(0.1, 0.2, 0.3, tallest, child: false), face(0.6, 0.4, 0.1, third.nextDown, child: true)], []
        ),
        Photo("a face of no height", [face(0.3, 0.3, 0.2, 0)], []),
        Photo("a face of no size beside one", [face(0.3, 0.3, 0.2, 0.2), face(0.7, 0.7, 0, 0)], [])
    ]

    /// The margin is cut to the photo on each side it would pass.
    private static let edgesAndCorners: [Photo] = [
        Photo("at the left edge", [face(0, 0.4, 0.2, 0.2)], []),
        Photo("at the top edge", [face(0.4, 0, 0.2, 0.2)], []),
        Photo("at the right edge", [face(0.8, 0.4, 0.2, 0.2)], []),
        Photo("at the bottom edge", [face(0.4, 0.8, 0.2, 0.2)], []),
        Photo("in the top left corner", [face(0, 0, 0.2, 0.2)], []),
        Photo("in the top right corner", [face(0.8, 0, 0.2, 0.2)], []),
        Photo("in the bottom left corner", [face(0, 0.8, 0.2, 0.2)], []),
        Photo("in the bottom right corner", [face(0.8, 0.8, 0.2, 0.2)], []),
        Photo("near an edge, the margin reaching it", [face(0.05, 0.03, 0.2, 0.2)], []),
        Photo("the whole photo", [face(0, 0, 1, 1)], []),
        Photo("partly outside the photo", [face(-0.05, -0.1, 0.3, 0.3), face(0.8, 0.85, 0.3, 0.3)], []),
        Photo("faces in opposite corners", [face(0, 0, 0.15, 0.15), face(0.85, 0.85, 0.15, 0.15)], []),
        // Its width inside the photo is below zero: the framing's is zero.
        Photo("a face past the right edge", [face(1.1, 0.2, 0.2, 0.2)], [])
    ]

    /// One face away from every edge, and as many as Android's detector gives: six near and two in the background.
    private static let counts: [Photo] = [
        Photo("one face in the middle", [face(0.37, 0.41, 0.23, 0.29)], []),
        Photo(
            "eight faces",
            [
                face(0.05, 0.1, 0.1, 0.12), face(0.2, 0.12, 0.11, 0.13), face(0.35, 0.08, 0.1, 0.14),
                face(0.5, 0.11, 0.12, 0.15), face(0.65, 0.1, 0.1, 0.12), face(0.8, 0.13, 0.11, 0.13),
                face(0.3, 0.6, 0.03, 0.04), face(0.9, 0.7, 0.02, 0.03)
            ],
            []
        )
    ]

    /// Where the faces of `ages` are, in order, and their size.
    static let places = [(0.1, 0.15), (0.4, 0.5), (0.7, 0.2)]
    static let placedSize = (width: 0.18, height: 0.22)

    /// Faces a device called a child's, an adult's or neither, in every mix.
    private static let ages: [Photo] = {
        let mixes: [(String, [Bool?])] = [
            ("no known age, twice", [nil, nil]),
            ("no known age and an adult", [nil, false]),
            ("no known age and a child", [nil, true]),
            ("a child then an adult", [true, false]),
            ("two adults", [false, false]),
            ("no known age, an adult and a child", [nil, false, true]),
            ("a child, no known age and a child", [true, nil, true]),
            ("an adult, a child and an adult", [false, true, false]),
            ("no known age, three times", [nil, nil, nil])
        ]
        return mixes.map { name, children in
            let faces = zip(places, children).map { place, child in
                face(place.0, place.1, placedSize.width, placedSize.height, child: child)
            }
            return Photo(name, faces, [])
        }
    }()

    /// Salient objects count only when the photo has no face: a photo with a face has a near one, its tallest.
    private static let saliency: [Photo] = [
        Photo("a face and a salient object", [face(0.1, 0.1, 0.2, 0.2)], [region(0.6, 0.6, 0.3, 0.3)]),
        Photo("a child and a salient object", [face(0.1, 0.1, 0.2, 0.2, child: true)], [region(0.6, 0.6, 0.3, 0.3)]),
        Photo(
            "a face near, one in the background and a salient object",
            [face(0.1, 0.1, 0.3, 0.3), face(0.8, 0.8, 0.05, 0.05)], [region(0.75, 0.75, 0.2, 0.2)]
        ),
        Photo("no face, one salient object at an edge", [], [region(0, 0.7, 0.4, 0.3)]),
        Photo(
            "no face, three salient objects",
            [], [region(0.6, 0.1, 0.2, 0.1), region(0.1, 0.3, 0.15, 0.4), region(0.45, 0.8, 0.3, 0.15)]
        )
    ]
}
