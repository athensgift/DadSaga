import ContractTestSupport
import Domain
import Foundation
import Testing

/// `contract/rules/saga-storyboard.json`, replayed by Android's suite of the same name. The other tests are the
/// record's own checklist. `.serialized`, as a suite that records (ADR-0084 §3).
@Suite("Contract saga storyboard", .serialized)
struct ContractSagaStoryboardTests {
    /// The one test that writes `contract/rules/saga-storyboard.json`.
    @Test("Given the film cases, when cutting them and choosing photos, then they are what saga-storyboard.json records")
    func recordedStoryboards() throws {
        try Contract.check(try SagaStoryboardContract.recorded(), at: "rules/saga-storyboard.json")
    }

    private func film(_ name: String) throws -> SagaStoryboardContract.Film {
        try #require(try SagaStoryboardContract.recorded().films.first { $0.name == name })
    }

    /// The places kept, in whole numbers: a half goes up, where rounding to even would take every other one down.
    @Test("Given a film thinned onto halves, when reading the places kept, then each half went away from zero")
    func halves() throws {
        for (name, expected) in SagaStoryboardCases.halfCounts {
            let film = try film(name)
            let scenes = try #require(film.storyboard).scenes
            let further = scenes.filter { $0.kind == "photo" }
            // The thinned entries are numbered from 1 in their order; a first after them is never thinned.
            let thinned = film.events.prefix(expected.count).map(\.id)
            let kept = (further.isEmpty ? scenes.filter { $0.kind == "entry" } : further)
                .compactMap { scene in thinned.firstIndex { $0 == scene.entryID } }
            let (last, gaps) = (expected.count - 1, expected.keep - 1)
            #expect(kept == (0...gaps).map { (2 * $0 * last + gaps) / (2 * gaps) }, "\(name)")
            let wouldDiffer = (0...gaps).contains { place in
                let exact = Double(place) * Double(last) / Double(gaps)
                return exact.rounded() != exact.rounded(.toNearestOrEven)
            }
            #expect(wouldDiffer, "\(name)")
        }
    }

    @Test("Given the films, when reading their lengths, then one is exactly 90 seconds, one longer, and firsts share a fraction")
    func lengths() throws {
        let seconds = { (value: Double) in ContractValues.fractionText(value) }
        #expect(try film("bossesOnAHalf").storyboard?.seconds == seconds(90))
        #expect(try film("firstsPastTheLength").storyboard?.seconds == seconds(99.5))
        let shared = try #require(try film("firstsShareTheTimeLeft").storyboard).scenes.filter { $0.kind == "entry" }
        #expect(Set(shared.map(\.seconds)) == [seconds(3), seconds(62.5 / 14)])
    }

    @Test("Given the films, when reading them, then every kind of scene is there, some have no film and one no birth")
    func everyBranch() throws {
        let films = try SagaStoryboardContract.recorded().films
        let scenes = films.compactMap(\.storyboard).flatMap(\.scenes)
        #expect(Set(scenes.map(\.kind)) == ["opening", "chapter", "entry", "photo", "credits"])
        #expect(films.filter { $0.storyboard == nil }.map(\.name) == ["aYearNotStarted"])
        #expect(films.contains { $0.storyboard != nil && $0.storyboard?.ageMonths == nil })
        let chapters = { (name: String) in try film(name).storyboard?.scenes.compactMap(\.worldID) }
        #expect(try chapters("bornTodayInAthens Europe/Athens") == ["w-harbour", "w-cave"])
        #expect(try film("bornTodayInAthens Europe/Athens").storyboard != film("bornTodayInAthens UTC").storyboard)
        #expect(try chapters("noWorldBeforeBirth") == ["w-a", "w-b"])
    }

    @Test("Given ratings and unreadable photos, when choosing, then the photos played are these")
    func choices() throws {
        let film = try film("fourFurtherPhotosForThreePlaces")
        let played = Dictionary(uniqueKeysWithValues: film.choices.map { choice in
            (choice.name, choice.storyboard.scenes.compactMap(\.photoID).joined())
        })
        #expect(played == [
            "unrated": "abc", "bestThree": "acd", "utilityGoesFirst": "bcd", "equal": "abc", "equalButOneUtility": "acd",
            "oneUnrated": "abc", "zeros": "abc", "zerosTied": "abd", "zerosTiedForTheLastPlace": "abc", "unreadable": "acd",
            "unreadableRatedBest": "bcd", "twoUnreadable": "bd", "noneReadable": ""
        ])
        // Both zeros are in the record, as the bits that differ.
        let zeros = try #require(film.choices.first { $0.name == "zeros" })
        #expect(Set(zeros.ratings.map(\.score)) == ["0000000000000000", "8000000000000000"])
    }

    @Test("Given a world left without a scene, when choosing, then its chapter goes, and every chapter when one world is left")
    func chapters() throws {
        let film = try film("threeWorlds")
        #expect(film.choices.map { $0.storyboard.scenes.compactMap(\.worldID) } == [
            ["w-cave", "w-plains", "w-no"], ["w-cave", "w-plains", "w-no"], ["w-cave", "w-no"], []
        ])
        #expect(film.choices.first?.storyboard == film.storyboard)
    }
}
