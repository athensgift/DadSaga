import ContractCatalogSupport
import ContractDomainSupport
import ContractTestSupport
import Domain
import Foundation

/// `contract/rules/saga-film-rules.json`: what a film can tell (`SagaPeriod`), when home may offer one
/// (`SagaOccasions`), which child an occasion's id is of (`SagaOccasion.isID`), and `SagaPacing.standard`. On the
/// fixture catalog, or its cards with a case's own worlds. The scenes cut from these are in
/// `saga-storyboard.json`.
struct SagaFilmRulesContract: Codable, Equatable {
    /// A world by what the rules read of it: no months is before birth, no `max` open-ended.
    struct WorldCase: Codable, Equatable {
        let id: String
        let order: Int
        let min: Int?
        let max: Int?
        let formerIDs: [String]

        init(_ world: World) {
            id = world.id
            order = world.order
            formerIDs = world.formerIDs
            switch world.span {
            case .beforeBirth: (min, max) = (nil, nil)
            case .months(let first, let last): (min, max) = (first, last)
            }
        }
    }

    struct Period: Codable, Equatable {
        let kind: String
        let number: Int?
        let worldID: String?

        init(_ period: SagaPeriod) {
            switch period {
            case .year(let number): (kind, self.number, worldID) = ("year", number, nil)
            case .world(let id): (kind, number, worldID) = ("world", nil, id)
            case .everything: (kind, number, worldID) = ("everything", nil, nil)
            }
        }
    }

    /// A missing start is `.distantPast`, a missing end `.distantFuture`.
    struct Interval: Codable, Equatable {
        let start: String?
        let end: String?

        init(_ interval: DateInterval) throws {
            start = interval.start == .distantPast ? nil : try ContractValues.instantText(interval.start)
            end = interval.end == .distantFuture ? nil : try ContractValues.instantText(interval.end)
        }
    }

    struct PeriodInterval: Codable, Equatable {
        let period: Period
        /// Missing when the period has none.
        let interval: Interval?
    }

    struct Intervals: Codable, Equatable {
        let name: String
        let worlds: [WorldCase]?
        let zone: String
        let child: ChildCase
        let now: String
        let periods: [PeriodInterval]
    }

    struct Available: Codable, Equatable {
        let name: String
        let worlds: [WorldCase]?
        let zone: String
        let child: ChildCase
        let events: [EventCase]
        let now: String
        let periods: [Period]
    }

    struct Occasion: Codable, Equatable {
        let id: String
        let answerIDs: [String]
        let kind: String
        let years: Int?
        let worldID: String?
        let childID: String
        let date: String
        let period: Period

        init(_ occasion: SagaOccasion) throws {
            id = occasion.id
            answerIDs = occasion.answerIDs.sorted()
            switch occasion.kind {
            case .birthday(let years): (kind, self.years, worldID) = ("birthday", years, nil)
            case .newWorld(let left): (kind, years, worldID) = ("newWorld", nil, left.id)
            }
            childID = occasion.childID.uuidString
            date = try ContractValues.instantText(occasion.date)
            period = Period(occasion.period)
        }
    }

    struct ChildOffer: Codable, Equatable {
        let childID: String
        let occasion: Occasion?
    }

    /// What is offered at one moment: for each child alone, and for the family in the case's order.
    struct Look: Codable, Equatable {
        let now: String
        let answered: [String]
        let children: [ChildOffer]
        let family: Occasion?
    }

    struct Offers: Codable, Equatable {
        let name: String
        let worlds: [WorldCase]?
        let zone: String
        let children: [ChildCase]
        let events: [EventCase]
        let looks: [Look]
    }

    struct OccasionID: Codable, Equatable {
        let id: String
        let childID: String
        let isOfChild: Bool
    }

    /// Seconds as bits.
    struct Pacing: Codable, Equatable {
        let opening: String
        let chapter: String
        let firstWithPhoto: String
        let firstWithoutPhoto: String
        let boss: String
        let photo: String
        let morePhotosPerEntry: Int
        let credits: String
        let maxSeconds: String
        let firstFloor: String

        init(_ pacing: SagaPacing) {
            opening = ContractValues.fractionText(pacing.opening)
            chapter = ContractValues.fractionText(pacing.chapter)
            firstWithPhoto = ContractValues.fractionText(pacing.firstWithPhoto)
            firstWithoutPhoto = ContractValues.fractionText(pacing.firstWithoutPhoto)
            boss = ContractValues.fractionText(pacing.boss)
            photo = ContractValues.fractionText(pacing.photo)
            morePhotosPerEntry = pacing.morePhotosPerEntry
            credits = ContractValues.fractionText(pacing.credits)
            maxSeconds = ContractValues.fractionText(pacing.maxSeconds)
            firstFloor = ContractValues.fractionText(pacing.firstFloor)
        }
    }

    let intervals: [Intervals]
    let available: [Available]
    let offers: [Offers]
    let occasionIDs: [OccasionID]
    let pacing: [Pacing]

    static func recorded() async throws -> SagaFilmRulesContract {
        let fixture = try await ContractCatalog.load()
        return try SagaFilmRulesContract(
            intervals: SagaFilmCases.intervals.map { try intervals($0, fixture: fixture) },
            available: SagaFilmCases.available.map { try available($0, fixture: fixture) },
            offers: SagaFilmCases.offers.map { try offers($0, fixture: fixture) },
            occasionIDs: SagaFilmCases.occasionIDs.map { id, childID in
                OccasionID(id: id, childID: childID.uuidString, isOfChild: SagaOccasion.isID(id, ofChild: childID))
            },
            pacing: [Pacing(.standard)]
        )
    }

    private static func catalog(_ worlds: [World]?, fixture: ContentCatalog) -> ContentCatalog {
        guard let worlds else { return fixture }
        return ContentCatalog(worlds: worlds, quests: fixture.quests, bosses: fixture.bosses, firsts: fixture.firsts)
    }

    /// Years 0 to 4, every world of the catalog, a former id, an unknown one, and everything.
    private static func intervals(_ item: SagaFilmCases.Moment, fixture: ContentCatalog) throws -> Intervals {
        let catalog = catalog(item.worlds, fixture: fixture)
        let zone = try ContractValues.zone(item.zone)
        let now = try ContractValues.instant(item.now)
        let periods = (0...4).map(SagaPeriod.year)
            + (catalog.worlds.map(\.id) + ["w0-pier", "w-gone"]).map { SagaPeriod.world(id: $0) } + [.everything]
        return Intervals(
            name: item.name, worlds: item.worlds?.map(WorldCase.init), zone: item.zone, child: ChildCase(item.child),
            now: item.now,
            periods: try periods.map { period in
                let interval = period.interval(for: item.child, catalog: catalog, now: now, timeZone: zone)
                return PeriodInterval(period: Period(period), interval: try interval.map(Interval.init))
            }
        )
    }

    private static func available(_ item: SagaFilmCases.Moment, fixture: ContentCatalog) throws -> Available {
        let periods = SagaPeriod.available(
            for: item.child, events: item.events, catalog: catalog(item.worlds, fixture: fixture),
            now: try ContractValues.instant(item.now), timeZone: try ContractValues.zone(item.zone)
        )
        return Available(
            name: item.name, worlds: item.worlds?.map(WorldCase.init), zone: item.zone, child: ChildCase(item.child),
            events: try item.events.map(EventCase.init), now: item.now, periods: periods.map(Period.init)
        )
    }

    private static func offers(_ item: SagaFilmCases.Family, fixture: ContentCatalog) throws -> Offers {
        let catalog = catalog(item.worlds, fixture: fixture)
        let zone = try ContractValues.zone(item.zone)
        let looks = try item.looks.map { look in
            let now = try ContractValues.instant(look.now)
            let answered = Set(look.answered)
            return Look(
                now: look.now,
                answered: answered.sorted(),
                children: try item.children.map { child in
                    let occasion = SagaOccasions.latest(
                        for: child, events: item.events, catalog: catalog, on: now, answered: answered, timeZone: zone
                    )
                    return ChildOffer(childID: child.id.uuidString, occasion: try occasion.map(Occasion.init))
                },
                family: try SagaOccasions.latest(
                    forFamily: item.children, events: item.events, catalog: catalog, on: now, answered: answered,
                    timeZone: zone
                ).map(Occasion.init)
            )
        }
        return Offers(
            name: item.name, worlds: item.worlds?.map(WorldCase.init), zone: item.zone,
            children: item.children.map(ChildCase.init), events: try item.events.map(EventCase.init), looks: looks
        )
    }
}
