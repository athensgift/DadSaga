import Application
import ContractDomainSupport
import ContractTestSupport
import Data
import Domain
import Foundation

/// `contract/rules/screen-queries.json` on the fixture catalog and `contract/smoke/screen-queries.json` on the bundled
/// content: home's overview and the timeline, read through `DefaultGetHomeOverviewUseCase` and
/// `DefaultGetTimelineUseCase` over an in-memory store seeded with each saga. Sets are ascending, a skill's value its
/// bits, `worlds` the map's counts in the catalog's order, `sagaOffer` as `rules/saga-film-rules.json` writes one.
struct ScreenQueriesContract: Codable, Equatable {
    struct Family: Codable, Equatable {
        let hasPartner: Bool
        let hasOlderSibling: Bool
        let hasYoungerSibling: Bool
    }

    /// A stored saga as the queries read it: the hero and the look aren't read, and stay out.
    struct Saga: Codable, Equatable {
        let playerID: String
        let hasPartner: Bool
        let children: [ChildCase]
        let removedChildren: [ChildCase]
        let events: [EventCase]
        let outfit: [String: GearRulesContract.Choice]
        let kept: DadStandingContract.Kept

        init(_ saga: StoredSaga) throws {
            playerID = saga.profile.id.uuidString
            hasPartner = saga.profile.hasPartner
            children = saga.profile.children.map(ChildCase.init)
            removedChildren = saga.profile.removedChildren.map(ChildCase.init)
            events = try saga.events.map(EventCase.init)
            outfit = Dictionary(uniqueKeysWithValues: saga.outfit.choices.map {
                ($0.key.rawValue, GearRulesContract.Choice($0.value))
            })
            kept = DadStandingContract.Kept(saga.kept)
        }
    }

    struct Overview: Codable, Equatable {
        let childID: String
        let today: String
        let ageMonths: Int?
        let isBeyondContent: Bool
        let currentWorldID: String?
        let reachedWorldIDs: [String]
        let shownWorldID: String?
        let isShowingCurrentWorld: Bool
        let isShowingWorldAhead: Bool
        let family: Family
        let questIDs: [String]
        let bossIDs: [String]
        let situationalBossIDs: [String]
        let defeatedBossIDs: [String]
        let capturedFirstIDs: [String]
        let totalXP: Int
        let cardsDone: Int
        let skills: [DadProgressContract.SkillValue]
        let titleID: String?
        let news: DadStandingContract.News?
        let gearIDs: [String]
        let equippedGearIDs: [String]
        let worlds: [DadProgressContract.WorldCase]
        let sagaOffer: SagaFilmRulesContract.Occasion?

        init(_ home: HomeOverview) throws {
            let adventure = home.adventure
            childID = home.child.id.uuidString
            today = home.today.contractText
            if case .months(let months) = adventure.age { ageMonths = months } else { ageMonths = nil }
            isBeyondContent = adventure.isBeyondContent
            currentWorldID = adventure.currentWorld?.id
            reachedWorldIDs = adventure.reachedWorlds.map(\.id)
            shownWorldID = home.shownWorld?.id
            isShowingCurrentWorld = home.isShowingCurrentWorld
            isShowingWorldAhead = home.isShowingWorldAhead
            family = Family(hasPartner: home.family.hasPartner, hasOlderSibling: home.family.hasOlderSibling,
                            hasYoungerSibling: home.family.hasYoungerSibling)
            questIDs = home.quests.map(\.id)
            bossIDs = home.bosses.map(\.id)
            situationalBossIDs = home.situationalBosses.map(\.id)
            defeatedBossIDs = home.defeatedBossIDs.sorted()
            capturedFirstIDs = home.moments.capturedFirstIDs(for: home.child.id).sorted()
            totalXP = home.progress.totalXP
            cardsDone = home.progress.cardsDone
            skills = home.skills.map {
                DadProgressContract.SkillValue(skill: $0.skill.rawValue, value: ContractValues.fractionText($0.value))
            }
            titleID = home.standing.title?.id
            news = home.standing.news.map { DadStandingContract.News(titleID: $0.title.id, gearIDs: $0.gear.map(\.id)) }
            gearIDs = home.standing.gear.map(\.id)
            equippedGearIDs = home.equippedGear.map(\.id)
            worlds = home.catalog.worlds.map { world in
                let done = home.progress.progress(in: world, catalog: home.catalog, childID: home.child.id)
                return DadProgressContract.WorldCase(worldID: world.id, questsDone: done.questsDone,
                                                     bossesDone: done.bossesDone)
            }
            sagaOffer = try home.sagaOffer.map(SagaFilmRulesContract.Occasion.init)
        }
    }

    struct Home: Codable, Equatable {
        let childID: String?
        let worldID: String?
        let instant: String
        let zone: String
        /// The film offers the dad has answered.
        let answered: [String]
        let overview: Overview?
    }

    /// The timeline as its screen reads it in one query (ADR-0028 §1): the family's children in the profile's order,
    /// and the entry ids, newest first.
    struct TimelineCase: Codable, Equatable {
        let childIDs: [String]
        let entryIDs: [String]

        init(_ timeline: FamilyTimeline) {
            childIDs = timeline.children.map(\.id.uuidString)
            entryIDs = timeline.entries.map(\.id.uuidString)
        }
    }

    struct SagaCase: Codable, Equatable {
        let name: String
        let saga: Saga?
        let timeline: TimelineCase
        let homes: [Home]
    }

    let sagas: [SagaCase]

    /// Each saga in a store of its own, read through the app's use cases as home and the timeline read it.
    static func recorded(on catalog: ContentCatalog) async throws -> ScreenQueriesContract {
        let content = CatalogContent(catalog: catalog)
        let instant = try ContractValues.instant(ScreenQueriesSagas.instant)
        var sagas: [SagaCase] = []
        for built in try ScreenQueriesSagas.sagas(on: catalog) {
            let store = LocalStore.inMemory()
            if let stored = built.saga {
                try await store.wholeSaga.replaceAll(with: stored)
                // Kotlin seeds the recorded saga straight into its doubles: the store must read back what was written.
                guard try await store.wholeSaga.readAll()?.saga == stored else {
                    throw ContractValueError(text: "\(built.name) read back as it was written")
                }
            }
            let timeline = try await DefaultGetTimelineUseCase(contentRepository: content, wholeSaga: store.wholeSaga)
                .execute()
            var homes: [Home] = []
            for asked in built.homes {
                let home = try await DefaultGetHomeOverviewUseCase(
                    contentRepository: content, profileRepository: store.profiles, progressRepository: store.progress,
                    outfitRepository: store.outfit, standingRepository: store.standing,
                    sagaOfferRepository: MemoryOffers(Set(asked.answered)), timeZone: try ContractValues.zone(asked.zone)
                ).execute(childID: asked.childID, worldID: asked.worldID, on: instant)
                homes.append(Home(childID: asked.childID?.uuidString, worldID: asked.worldID,
                                  instant: ScreenQueriesSagas.instant, zone: asked.zone, answered: asked.answered.sorted(),
                                  overview: try home.map(Overview.init)))
            }
            sagas.append(SagaCase(name: built.name, saga: try built.saga.map(Saga.init),
                                  timeline: TimelineCase(timeline), homes: homes))
        }
        return ScreenQueriesContract(sagas: sagas)
    }
}

/// The content as a repository: the fixture catalog, or the bundled content read once.
private struct CatalogContent: ContentRepository {
    let catalog: ContentCatalog

    func fetchCatalog() async throws -> ContentCatalog { catalog }
}

/// The sagas both screen-query goldens read. Every card is picked by its position in the catalog, so a card renamed or
/// added in the content needs no edit here, only a new recording of `smoke/`.
enum ScreenQueriesSagas {
    /// One home asked for: the child and the world chosen, if any, the phone's time zone and the film offers answered.
    struct Asked {
        let childID: UUID?
        let worldID: String?
        let zone: String
        let answered: [String]

        init(_ childID: UUID?, _ worldID: String?, _ zone: String, answered: [String] = []) {
            self.childID = childID
            self.worldID = worldID
            self.zone = zone
            self.answered = answered
        }
    }

    struct Built {
        let name: String
        let saga: StoredSaga?
        let homes: [Asked]
    }

    /// 15 January in Athens and still the 14th in UTC: a plain +2 offset, far from any clock change.
    static let instant = "2026-01-14T22:30:00Z"
    static let athens = "Europe/Athens"
    static let utc = "UTC"
    /// In the second world after birth in Athens, in the one before in UTC.
    static let childA = SagaCases.id("CA000000-0000-4000-8000-00000000000A")
    /// Not born yet.
    static let childB = SagaCases.id("CB000000-0000-4000-8000-00000000000B")
    /// Past the last world.
    static let childC = SagaCases.id("CC000000-0000-4000-8000-00000000000C")
    /// Removed from the family.
    static let removed = SagaCases.id("CE000000-0000-4000-8000-00000000000E")
    /// Entries, but no row.
    static let rowless = SagaCases.id("CF000000-0000-4000-8000-00000000000F")
    static let unknownQuest = "q-unknown"
    static let unknownWorld = "w-unknown"

    static func sagas(on catalog: ContentCatalog) throws -> [Built] {
        let athensDay = CalendarDay(try ContractValues.instant(instant), in: try ContractValues.zone(athens))
        let afterBirth = catalog.worlds.filter { !$0.isBeforeBirth }
        guard afterBirth.count >= 2, catalog.titles.count >= 2,
              case .months(let secondMin, _) = afterBirth[1].span,
              let last = afterBirth.last, case .months(_, let lastMax?) = last.span
        else { throw ContractValueError(text: "two worlds after birth, the last one ending, and two titles") }
        let ada = Child(id: childA, name: "Ada", birthDay: athensDay.adding(months: -secondMin), gender: .girl)
        let ben = Child(id: childB, name: "Ben", birthDay: nil)
        let cleo = Child(id: childC, name: "Cleo", birthDay: athensDay.adding(months: -(lastMax + 1)),
                         gender: .girl, skinTone: .dark)
        let rea = Child(id: removed, name: "Rea", birthDay: athensDay.adding(months: -1))
        let events = try events(on: catalog, second: afterBirth[1], first: afterBirth[0])
        let outfit = Outfit(choices: catalog.gear.first.map { [$0.skill: .hidden] } ?? [:])
        let kept = KeptStanding(titleID: catalog.titles[1].id, seenTitleID: catalog.titles[0].id)
        let saga = { (children: [Child], removedChildren: [Child], hasPartner: Bool) in
            StoredSaga(
                profile: PlayerProfile(id: SagaCases.dad, children: children, heroClassID: "h", hasPartner: hasPartner,
                                       removedChildren: removedChildren),
                events: events, outfit: outfit, kept: kept
            )
        }
        let beforeBirth = catalog.worlds.first(where: \.isBeforeBirth).map(\.id)
        let none = Asked(nil, nil, athens)
        let family = [
            none, Asked(childA, nil, utc), Asked(childB, nil, athens), Asked(childC, nil, athens),
            Asked(removed, afterBirth[0].id, athens), Asked(rowless, nil, athens)
        ] + (catalog.worlds.map(\.id) + [unknownWorld]).map { Asked(childA, $0, athens) }
            + [Asked(childB, last.id, athens), Asked(childC, afterBirth[0].id, athens)]
            + answers(leaving: afterBirth[0]).map { Asked(nil, nil, athens, answered: $0) }
        return [
            Built(name: "family", saga: saga([ada, ben, cleo], [rea], true), homes: family),
            Built(name: "noPartner", saga: saga([ada], [], false),
                  homes: [none] + (beforeBirth.map { [Asked(nil, $0, athens)] } ?? [])),
            Built(name: "childless", saga: saga([], [], true), homes: [none]),
            Built(name: "none", saga: nil, homes: [none])
        ]
    }

    /// Answers to the film Ada's leaving `world` offers: hers, which takes it away; the same in lowercase, which is
    /// another id; and the other children's, which leave it.
    static func answers(leaving world: World) -> [[String]] {
        let id = { (child: UUID) in "\(child.uuidString)/world/\(world.id)" }
        return [[id(childA)], ["\(childA.uuidString.lowercased())/world/\(world.id)"], [id(childB), id(childC)]]
    }

    /// The dad's and the partner's entries, an hour apart and oldest first, as the store reads them back.
    private static func events(on catalog: ContentCatalog, second: World, first: World) throws -> [ProgressEvent] {
        let quest = { (world: World) in catalog.quests.first { $0.worldID == world.id && !$0.isRetired } }
        guard let secondQuest = quest(second), let firstQuest = quest(first),
              let boss = catalog.bosses.first(where: { $0.worldID == second.id && !$0.isSituational }),
              let situational = catalog.bosses.first(where: \.isSituational),
              let moment = catalog.firsts.first(where: { !$0.isBeforeBirth && !$0.isRetired })
        else { throw ContractValueError(text: "a quest and a boss in the first two worlds, a situational boss, a first") }
        let former = catalog.quests.first { !$0.formerIDs.isEmpty }?.formerIDs.first
        let beforeBirth = catalog.worlds.first(where: \.isBeforeBirth).flatMap(quest)
        let dad = SagaCases.dad
        let partner = SagaCases.partner
        // swiftlint:disable:next large_tuple
        let rows: [(UUID, ProgressEvent.Kind, UUID)] = [
            (dad, .quest(id: secondQuest.id), childA), (dad, .quest(id: secondQuest.id), childA),
            (dad, .boss(id: boss.id), childA), (dad, .boss(id: situational.id), childA),
            (dad, .quest(id: firstQuest.id), removed), (dad, .quest(id: firstQuest.id), rowless),
            (dad, .quest(id: unknownQuest), childA)
        ] + (former.map { [(dad, .quest(id: $0), childA)] } ?? []) + [
            (partner, .first(id: moment.id), childA), (partner, .boss(id: boss.id), childA)
        ] + (beforeBirth.map { [(partner, .quest(id: $0.id), childB)] } ?? [])
        let start = try ContractValues.instant("2026-01-10T12:00:00Z")
        return rows.enumerated().map { index, row in
            ProgressEvent(id: SagaCases.numbered(0x500 + index), authorID: row.0, kind: row.1, childID: row.2,
                          date: start.addingTimeInterval(Double(index) * 3600))
        }
    }
}
