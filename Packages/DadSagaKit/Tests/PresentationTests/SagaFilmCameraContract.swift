import ContractTestSupport
import CoreGraphics
import Domain
import FilmKit
import Foundation
@testable import Presentation

/// `contract/rules/saga-film-camera.json`: how a film's photo moves once it is looked at (ADR-0037 §3, ADR-0047 §3),
/// over photo shapes, both formats, subjects anywhere in the photo, both glides and a child or not. Numbers as bits.
struct SagaFilmCameraContract: Codable, Equatable {
    struct Camera: Codable, Equatable {
        let zoom: String
        let centerX: String
        let centerY: String

        init(_ camera: FilmCamera) {
            zoom = ContractValues.fractionText(camera.zoom)
            centerX = ContractValues.fractionText(camera.centerX)
            centerY = ContractValues.fractionText(camera.centerY)
        }
    }

    /// A subject as the analyzer's framing gives it, in parts of the photo.
    struct Subject: Codable, Equatable {
        let left: String
        let top: String
        let width: String
        let height: String
        let showsChild: Bool
    }

    struct Case: Codable, Equatable {
        let pictureWidth: Int
        let pictureHeight: Int
        let filmWidth: Int
        let filmHeight: Int
        /// The glide the film asks for; a child's framing may turn it.
        let glide: String
        /// Missing when no subject was found.
        var subject: Subject?
        let start: Camera
        let end: Camera
    }

    let subjectZoomLimit: String
    let closeUp: Camera
    let cases: [Case]

    static let pictures: [(Int, Int)] = [(4032, 3024), (3024, 4032), (2048, 2048), (2520, 1080), (2048, 1536), (3, 5)]
    static let specs: [FilmSpec] = [.vertical, .wide]
    /// left, top, width, height: none, small in the middle, at each corner and edge, large, two faces together.
    static let subjects: [PhotoRegion?] = [
        nil,
        PhotoRegion(left: 0.45, top: 0.4, width: 0.1, height: 0.12),
        PhotoRegion(left: 0, top: 0, width: 0.15, height: 0.2),
        PhotoRegion(left: 0.85, top: 0.8, width: 0.15, height: 0.2),
        PhotoRegion(left: 0.9, top: 0.3, width: 0.1, height: 0.1),
        PhotoRegion(left: 0.4, top: 0.92, width: 0.2, height: 0.08),
        PhotoRegion(left: 0.05, top: 0.1, width: 0.9, height: 0.85),
        PhotoRegion(left: 0.1, top: 0.35, width: 0.8, height: 0.2)
    ]

    static func recorded() -> SagaFilmCameraContract {
        var cases: [Case] = []
        for (width, height) in pictures {
            for spec in specs {
                for subject in subjects {
                    for showsChild in subject == nil ? [false] : [false, true] {
                        for glide in [SagaFilmTiming.Glide.inward, .outward] {
                            let framing = subject.map { PhotoFraming(region: $0, showsChild: showsChild) }
                            let motion = SagaFilmMotion.motion(
                                glide, framing: framing, pictureSize: CGSize(width: width, height: height), spec: spec
                            )
                            guard case .kenBurns(let start, let end) = motion else { continue }
                            cases.append(Case(
                                pictureWidth: width, pictureHeight: height,
                                filmWidth: spec.width, filmHeight: spec.height,
                                glide: glide.rawValue,
                                subject: framing.map {
                                    Subject(
                                        left: ContractValues.fractionText($0.region.left),
                                        top: ContractValues.fractionText($0.region.top),
                                        width: ContractValues.fractionText($0.region.width),
                                        height: ContractValues.fractionText($0.region.height),
                                        showsChild: $0.showsChild
                                    )
                                },
                                start: Camera(start), end: Camera(end)
                            ))
                        }
                    }
                }
            }
        }
        return SagaFilmCameraContract(
            subjectZoomLimit: ContractValues.fractionText(SagaFilmMotion.subjectZoomLimit),
            closeUp: Camera(SagaFilmMotion.closeUp),
            cases: cases
        )
    }
}
