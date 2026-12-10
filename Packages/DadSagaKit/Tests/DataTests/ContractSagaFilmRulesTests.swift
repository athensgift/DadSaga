import ContractTestSupport
import Domain
import Foundation
import Testing

/// `contract/rules/saga-film-rules.json`, replayed by Android's suite of the same name. The other tests are the
/// record's own checklist. `.serialized`, as a suite that records (ADR-0084 §3).
@Suite("Contract saga film rules", .serialized)
struct ContractSagaFilmRulesTests {
    /// The one test that writes `contract/rules/saga-film-rules.json`.
    @Test("Given the film cases, when reading periods and offers, then they are what saga-film-rules.json records")
    func recordedRules() async throws {
        try Contract.check(try await SagaFilmRulesContract.recorded(), at: "rules/saga-film-rules.json")
    }

    private func looks(_ name: String) async throws -> [SagaFilmRulesContract.Look] {
        try #require(try await SagaFilmRulesContract.recorded().offers.first { $0.name == name }).looks
    }

    @Test("Given a world that ends on a birthday, when offered, then it is the birthday; answered in its own case, nothing")
    func birthdayBeforeAWorldsEnd() async throws {
        let first = try await looks("birthdayBeforeAWorldsEnd").map(\.family?.kind)
        #expect(first == [nil, "birthday", nil, "birthday", "birthday", "birthday", nil])
        #expect(try await looks("secondBirthdayBeforeAWorldsEnd").map(\.family?.years) == [2, nil])
        #expect(try await looks("worldsEndWithNoBirthdayFilm").map(\.family?.worldID) == ["w-plains"])
    }

    @Test("Given a world's end while a birthday still shows, when offered, then the world replaces it; answered, nothing does")
    func newestOnly() async throws {
        #expect(try await looks("aWorldsEndTwentyEightDaysLater").map(\.family?.kind) == ["birthday", "newWorld", nil])
        #expect(try await looks("twoWorldsEndOnOneDay").map(\.family?.worldID) == ["w-b"])
    }

    @Test("Given a renamed world before birth, when its offer was answered under either id, then nothing is offered")
    func formerWorldID() async throws {
        let looks = try await looks("birthDay")
        #expect(looks.map(\.family?.worldID) == [nil, "w0-dock", nil, nil])
        #expect(looks[1].family?.answerIDs.count == 2)
    }

    @Test("Given twins, when the first one's offer is answered, then the other's shows, in family order")
    func twins() async throws {
        let (anna, niko) = (SagaCases.firstChild.uuidString, SagaCases.secondChild.uuidString)
        #expect(try await looks("twins").map(\.family?.childID) == [anna, niko, anna, nil])
        #expect(try await looks("twinsTheOtherWay").map(\.family?.childID) == [niko, niko, anna, nil])
        #expect(try await looks("tenDaysApart").map(\.family?.childID) == [niko, anna, nil])
    }

    @Test("Given one child's world ending on a sibling's birthday, when offered, then the family's order decides, not the kind")
    func familyOrderBeforeKind() async throws {
        #expect(try await looks("aWorldsEndAndASiblingsBirthday").map(\.family?.kind) == ["newWorld", "birthday"])
    }

    @Test("Given only the partner's entry in the year, when the birthday comes, then its film is offered")
    func partnersEntry() async throws {
        #expect(try await looks("partnersEntryOnly").map(\.family?.kind) == ["birthday"])
    }

    @Test("Given a clock change in the 30 days, when they end, then it is at midnight on the wall, not after 720 hours")
    func calendarDays() async throws {
        #expect(try await looks("Europe/Athens 2024-09-28").map { $0.family != nil } == [false, true, true, true, false])
        #expect(try await looks("Europe/Athens 2024-03-10").map { $0.family != nil } == [false, true, true, false])
    }

    @Test("Given a midnight skipped or repeated, or one child in two zones, when the birthday starts, then it is offered then")
    func startOfTheDay() async throws {
        #expect(try await looks("America/Los_Angeles 2024-03-15").map { $0.family != nil } == [false, false, true])
        for name in ["America/Sao_Paulo 2017-11-04", "America/Havana 2024-11-02", "Pacific/Auckland 2024-03-15"] {
            #expect(try await looks(name).map { $0.family != nil } == [false, true], "\(name)")
        }
    }

    @Test("Given the periods, when reading them, then each kind has one with an interval, open ends are missing, some have none")
    func intervals() async throws {
        let periods = try await SagaFilmRulesContract.recorded().intervals.flatMap(\.periods)
        for kind in ["year", "world", "everything"] {
            #expect(periods.contains { $0.period.kind == kind && $0.interval != nil }, "\(kind)")
        }
        #expect(periods.contains { $0.period.worldID == "w0-pier" && $0.interval != nil })
        #expect(periods.filter { $0.period.kind == "everything" }
            .allSatisfy { $0.interval != nil && $0.interval?.start == nil && $0.interval?.end == nil })
        #expect(periods.filter { $0.period.number == 0 || $0.period.worldID == "w-gone" }.allSatisfy { $0.interval == nil })
    }
}
