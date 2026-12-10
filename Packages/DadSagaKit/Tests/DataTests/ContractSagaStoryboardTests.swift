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

    @Test("Given the films, when reading lengths, then some are exactly 90 seconds, one is longer, and firsts share a fraction")
    func lengths() throws {
        let seconds = { (value: Double) in ContractValues.fractionText(value) }
        #expect(try film("bossesOnAHalf").storyboard?.seconds == seconds(90))
        #expect(try film("firstsPastTheLength").storyboard?.seconds == seconds(99.5))
        let shared = try #require(try film("firstsShareTheTimeLeft").storyboard).scenes.filter { $0.kind == "entry" }
        #expect(Set(shared.map(\.seconds)) == [seconds(3), seconds(62.5 / 14)])
    }

    @Test("Given the films, when reading them, then every kind of scene is there, and only a year not started has no film")
    func everyBranch() throws {
        let films = try SagaStoryboardContract.recorded().films
        let scenes = films.compactMap(\.storyboard).flatMap(\.scenes)
        #expect(Set(scenes.map(\.kind)) == ["opening", "chapter", "entry", "photo", "credits"])
        #expect(films.filter { $0.storyboard == nil }.map(\.name) == ["aYearNotStarted"])
        #expect(films.contains { $0.storyboard != nil && $0.storyboard?.ageMonths == nil })
        #expect(try film("noWorldBeforeBirth").storyboard?.scenes.compactMap(\.worldID) == ["w-a", "w-b"])
        #expect(try film("oneWorldAndNoneBeforeBirth").storyboard?.scenes.map(\.kind) == ["opening", "entry", "entry", "credits"])
        #expect(try film("aFirstCapturedAgainAYearLater").storyboard?.scenes.compactMap(\.entryID)
            == [SagaCases.numbered(0x703).uuidString])
    }

    @Test("Given entries around a birth day and a year's end, when cut in two zones, then the phone's day decides")
    func zones() throws {
        let kinds = { (zone: String) in try film("bornTodayInAthens \(zone)").storyboard?.scenes.map(\.kind) }
        // The entry at 00:30 on the birth day in Athens comes after World 1's chapter there, before it in UTC.
        #expect(try kinds("Europe/Athens") == ["opening", "chapter", "entry", "chapter", "entry", "entry", "credits"])
        #expect(try kinds("UTC") == ["opening", "chapter", "entry", "entry", "chapter", "entry", "credits"])
        #expect(try film("aYearInLosAngeles").storyboard?.ageMonths == 11)
    }

    @Test("Given ratings and unreadable photos, when choosing, then the photos played are these")
    func choices() throws {
        let film = try film("fourFurtherPhotosForThreePlaces")
        let played = Dictionary(uniqueKeysWithValues: film.choices.map { choice in
            (choice.name, choice.storyboard.scenes.compactMap(\.photoID).joined())
        })
        #expect(played == [
            "unrated": "abc", "bestThree": "acd", "utilityGoesFirst": "bcd", "equal": "abc", "equalButOneUtility": "acd",
            "oneUnrated": "abc", "zeros": "abc", "zerosTiedForTheLastPlace": "abc", "unreadable": "acd",
            "unreadableRatedBest": "bcd", "twoUnreadable": "bd", "noneReadable": ""
        ])
        // Both zeros are in the record, as the bits that differ.
        let zeros = try #require(film.choices.first { $0.name == "zeros" })
        #expect(Set(zeros.ratings.map(\.score)) == ["0000000000000000", "8000000000000000"])
    }

    @Test("Given unreadable photos, when the others are rated or step in, then the best plays, in the dad's order")
    func unreadable() throws {
        let rated = try #require(try film("onePlaceOrNone").choices.last)
        let played = rated.storyboard.scenes.compactMap(\.photoID)
        #expect(!played.isEmpty && played.allSatisfy { $0.hasPrefix("d") })
        let two = try film("twoPlacesForThree")
        let sixth = { (scenes: [SagaStoryboardContract.Scene]?) in scenes?.compactMap(\.photoID).filter { $0.hasSuffix("6") } }
        #expect(sixth(two.storyboard?.scenes) == ["c6", "d6"])
        #expect(sixth(two.choices.first?.storyboard.scenes) == ["b6", "d6"])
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
