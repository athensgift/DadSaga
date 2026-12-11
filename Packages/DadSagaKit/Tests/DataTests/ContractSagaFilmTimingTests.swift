import ContractTestSupport
import Domain
import Foundation
import Testing

/// `contract/rules/saga-film-timing.json`, replayed by Android's suite of the same name. The other tests are the
/// record's own checklist. `.serialized`, as a suite that records (ADR-0084 §3).
@Suite("Contract saga film timing", .serialized)
struct ContractSagaFilmTimingTests {
    /// The one test that writes `contract/rules/saga-film-timing.json`.
    @Test("Given the storyboards of the film cases, when timing them in frames, then they are what saga-film-timing.json records")
    func recordedTiming() throws {
        try Contract.check(try SagaFilmTimingContract.recorded(), at: "rules/saga-film-timing.json")
    }

    @Test("Given the films, when reading their clips, then each length is the sum of its clips and both fades appear")
    func lengthsAndFades() throws {
        let films = try SagaFilmTimingContract.recorded().films
        // Each storyboard case with a film, and each of its photo choices.
        #expect(films.count == (try SagaStoryboardContract.storyboards().count))
        for film in films {
            #expect(film.frameCount == film.clips.reduce(0) { $0 + $1.frames }, "\(film.name)")
            #expect(film.clips.first?.transitionFrames == nil, "\(film.name)")
        }
        let fades = Set(films.flatMap(\.clips).compactMap(\.transitionFrames))
        #expect(fades == [SagaFilmTiming.fadeFrames, SagaFilmTiming.montageFadeFrames])
    }

    @Test("Given the lengths to round, when recorded, then a half where rounding to even goes down went up")
    func halfFrames() throws {
        let recorded = try SagaFilmTimingContract.recorded().rounding
        let frames = { (seconds: Double) in recorded.first { $0.seconds == ContractValues.fractionText(seconds) }?.frames }
        // 22.5 and 82.5 frames: 22 and 82 to even.
        #expect(frames(0.75) == 23)
        #expect(frames(2.75) == 83)
        // Halves that rounding to even takes up too.
        #expect(frames(1.25) == 38)
        #expect(frames(4.45) == 134)
    }

    @Test("Given the films of 90 seconds, when timed, then each scene rounds on its own and some pass 2,700 frames")
    func pastTheLength() throws {
        let films = try SagaFilmTimingContract.recorded().films
        let lengths = Set(films.map(\.frameCount))
        #expect(lengths.isSuperset(of: [2700, 2701, 2703]))
        // Firsts alone take a film past its length: 99.5 s.
        #expect(lengths.contains(2985))
    }

    @Test("Given the films, when reading their glides, then photos alternate in and out, inward first, and words have none")
    func glidesAlternate() throws {
        let films = try SagaFilmTimingContract.recorded().films
        var seen: Set<String> = []
        for film in films {
            let glides = film.clips.compactMap(\.glide)
            seen.formUnion(glides)
            for (index, glide) in glides.enumerated() {
                #expect(glide == (index.isMultiple(of: 2) ? "inward" : "outward"), "\(film.name)")
            }
        }
        #expect(seen == ["inward", "outward"])
    }

    @Test("Given the film's music, when recorded, then it fades out over three seconds")
    func musicFade() throws {
        #expect(try SagaFilmTimingContract.recorded().musicFadeOutSeconds == ContractValues.fractionText(3))
    }
}
