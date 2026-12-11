import CoreGraphics
import Domain
import FilmKit

/// How a photo of the film moves once it is looked at (ADR-0037 §3, ADR-0047 §3): from the whole photo to its
/// close-up, or back. `contract/rules/saga-film-camera.json` records it for Android.
enum SagaFilmMotion {
    /// How close the camera may come to a photo's subject.
    static let subjectZoomLimit = 1.4
    /// Where a glide ends when the photo has no subject: a little closer, towards the upper middle, where faces
    /// usually are. Near enough to the middle that the glide never moves a photo's edge into the frame.
    static let closeUp = FilmCamera(zoom: 1.12, centerX: 0.5, centerY: 0.45)

    /// The glide, aimed at the photo's subject when one was found: a photo that shows a child always glides in on them.
    static func motion(
        _ glide: SagaFilmTiming.Glide, framing: PhotoFraming?, pictureSize: CGSize, spec: FilmSpec
    ) -> FilmMotion {
        guard let framing else { return motion(glide, closeUp: closeUp) }
        let subject = framing.region
        let closeUp = FilmCamera.closest(
            on: FilmRegion(left: subject.left, top: subject.top, width: subject.width, height: subject.height),
            pictureSize: pictureSize,
            spec: spec,
            maxZoom: subjectZoomLimit
        )
        return motion(framing.showsChild ? .inward : glide, closeUp: closeUp)
    }

    /// In, from the whole photo to its close-up, or out again.
    static func motion(_ glide: SagaFilmTiming.Glide, closeUp: FilmCamera) -> FilmMotion {
        switch glide {
        case .inward: .kenBurns(start: FilmCamera(), end: closeUp)
        case .outward: .kenBurns(start: closeUp, end: FilmCamera())
        }
    }
}
