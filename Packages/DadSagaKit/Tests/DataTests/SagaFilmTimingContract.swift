import ContractTestSupport
import Domain
import FilmKit
import Foundation

/// `contract/rules/saga-film-timing.json`: every film of `saga-storyboard.json`, and each of its photo choices, in
/// frames (ADR-0118 §5). A clip's frames and the fade it asks for are Domain's `SagaFilmTiming`; the fade it gets and
/// the film's length are `FilmKit`'s, which cuts a fade short so a clip always ends as itself.
struct SagaFilmTimingContract: Codable, Equatable {
    /// The first clip has neither a transition nor a fade: a missing key. A clip with no photo has no glide.
    struct Clip: Codable, Equatable {
        let frames: Int
        var transitionFrames: Int?
        var fadeFrames: Int?
        var glide: String?
    }

    struct Film: Codable, Equatable {
        let name: String
        let clips: [Clip]
        let frameCount: Int
    }

    /// Seconds as bits, and the frames they last: halves among them, which go up where rounding to even goes down.
    struct Rounding: Codable, Equatable {
        let seconds: String
        let frames: Int
    }

    let framesPerSecond: Int
    /// `SagaFilmTiming.musicFadeOutSeconds`, as bits.
    let musicFadeOutSeconds: String
    let rounding: [Rounding]
    let films: [Film]

    /// Lengths no film of the cases has: none of them lands on a half frame.
    static let roundingSeconds: [Double] = [0, 0.0001, 0.75, 1.25, 2.5 / 3, 2.75, 4.45, 62.5 / 14, 90.00000000000003]

    static func recorded() throws -> SagaFilmTimingContract {
        let framesPerSecond = FilmSpec.vertical.framesPerSecond
        return SagaFilmTimingContract(
            framesPerSecond: framesPerSecond,
            musicFadeOutSeconds: ContractValues.fractionText(SagaFilmTiming.musicFadeOutSeconds),
            rounding: roundingSeconds.map {
                Rounding(
                    seconds: ContractValues.fractionText($0),
                    frames: SagaFilmTiming.frames(seconds: $0, framesPerSecond: framesPerSecond)
                )
            },
            films: try SagaStoryboardContract.storyboards().map { name, storyboard in
                film(
                    name,
                    SagaFilmTiming.clips(for: storyboard.scenes, framesPerSecond: framesPerSecond),
                    // With motion on: Reduce Motion stills every photo, which the Kotlin tests check by value.
                    glides: SagaFilmTiming.glides(
                        hasPhoto: storyboard.scenes.map { $0.photoID != nil }, reduceMotion: false
                    )
                )
            }
        )
    }

    private static func film(_ name: String, _ timed: [SagaFilmTiming.Clip], glides: [SagaFilmTiming.Glide?]) -> Film {
        let clips = timed.map { clip in
            FilmClip(
                frames: clip.frames, picture: .solid(.black),
                transitionIn: clip.transitionFrames.map { .crossfade(frames: $0) } ?? .cut
            )
        }
        let timeline = FilmTimeline(spec: .vertical, clips: clips)
        return Film(
            name: name,
            clips: zip(zip(timed, clips), glides).map { pair, glide in
                let (timed, clip) = pair
                return Clip(
                    frames: clip.frames, transitionFrames: timed.transitionFrames,
                    fadeFrames: timed.transitionFrames == nil ? nil : clip.fadeFrames,
                    glide: glide?.rawValue
                )
            },
            frameCount: timeline.frameCount
        )
    }
}
