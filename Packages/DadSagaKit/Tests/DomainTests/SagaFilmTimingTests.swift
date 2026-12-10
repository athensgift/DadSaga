import Domain
import Foundation
import Testing

/// A saga film's scenes in frames, and the fades between them (ADR-0036 §5, ADR-0118 §4).
@Suite("Saga film timing")
struct SagaFilmTimingTests {
    private let fixtures = SagaFixtures()

    @Test("Given seconds on a half frame, when counted in frames, then the half goes up, where rounding to even goes down")
    func halfFrameRoundsUp() {
        // 0.75 s × 30 is 22.5 frames: 23 away from zero, 22 to even.
        #expect(SagaFilmTiming.frames(seconds: 0.75, framesPerSecond: 30) == 23)
        #expect(SagaFilmTiming.frames(seconds: 2.5, framesPerSecond: 30) == 75)
    }

    @Test("Given a scene shorter than a frame, when counted, then it still lasts one frame")
    func atLeastOneFrame() {
        #expect(SagaFilmTiming.frames(seconds: 0.0001, framesPerSecond: 30) == 1)
        #expect(SagaFilmTiming.frames(seconds: 0, framesPerSecond: 30) == 1)
    }

    @Test("Given a first with further photos and two quests with photos, when timed, then photos alone fade in faster")
    func fades() throws {
        let storyboard = try #require(fixtures.storyboard([
            fixtures.event(.first(id: "f1"), months: 2, photos: "a", "b", "c"),
            fixtures.event(.quest(id: "q1"), months: 3, photos: "d"),
            fixtures.event(.quest(id: "q1"), months: 4)
        ]))

        let clips = SagaFilmTiming.clips(for: storyboard.scenes, framesPerSecond: 30)

        // Opening, the first over its cover, its two further photos, the walk with a photo, credits: one world, so no
        // chapter, and the walk without a photo isn't in the film.
        #expect(clips.map(\.transitionFrames) == [nil, 12, 12, 9, 9, 12])
        #expect(clips.map(\.frames) == storyboard.scenes.map {
            SagaFilmTiming.frames(seconds: $0.seconds, framesPerSecond: 30)
        })
    }

    @Test("Given each kind of scene, when asked, then a further photo and a quest are photos alone, and nothing else is")
    func photosAlone() throws {
        let storyboard = try #require(fixtures.storyboard([
            fixtures.event(.first(id: "f1"), months: 2, photos: "a", "b"),
            fixtures.event(.boss(id: "b1"), months: 3, photos: "c"),
            fixtures.event(.quest(id: "q1"), months: 10, photos: "d")
        ]))

        let alone = storyboard.scenes.map { scene -> String in
            switch scene.kind {
            case .opening: "opening \(scene.showsPhotoAlone)"
            case .chapter: "chapter \(scene.showsPhotoAlone)"
            case .entry(let entry): "\(entry.coverPhotoID ?? "-") \(scene.showsPhotoAlone)"
            case .photo(_, let id): "\(id) \(scene.showsPhotoAlone)"
            case .credits: "credits \(scene.showsPhotoAlone)"
            }
        }

        #expect(alone == [
            "opening false", "chapter false", "a false", "b true", "c false", "chapter false", "d true", "credits false"
        ])
        #expect(storyboard.scenes.allSatisfy { $0.isShown })
    }
}
