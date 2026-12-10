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
        #expect(films.count > 37)
        for film in films {
            #expect(film.frameCount == film.clips.reduce(0) { $0 + $1.frames }, "\(film.name)")
            #expect(film.clips.first?.transitionFrames == nil, "\(film.name)")
        }
        let fades = Set(films.flatMap(\.clips).compactMap(\.transitionFrames))
        #expect(fades == [SagaFilmTiming.fadeFrames, SagaFilmTiming.montageFadeFrames])
    }

    @Test("Given the lengths to round, when counted in frames, then the halves rounding to even would take down went up instead")
    func halfFrames() {
        let halves = SagaFilmTimingContract.roundingSeconds.filter {
            let frames = $0 * 30
            return frames.rounded() != frames.rounded(.toNearestOrEven)
        }
        #expect(halves == [0.75, 2.75])
    }

    @Test("Given the longest films, when timed, then one passes 90 seconds and its frames still count from each scene")
    func pastTheLength() throws {
        let films = try SagaFilmTimingContract.recorded().films
        #expect(films.contains { $0.frameCount > 90 * 30 })
        #expect(films.contains { $0.frameCount == 90 * 30 })
    }
}
