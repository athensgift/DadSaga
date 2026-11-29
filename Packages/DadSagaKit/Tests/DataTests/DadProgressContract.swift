import ContractCatalogSupport
import ContractDomainSupport
import ContractTestSupport
import Domain
import Foundation

/// `contract/rules/dad-progress.json`: `DadProgress(of:events:catalog:)` and `SkillGrowth.all` on the fixture catalog,
/// over `SagaCases` and four sagas of its own. Each saga asks the dad, the partner and a stranger, each with no children
/// in the profile, as that player's own phone asks; each player asks every child of the events by `uuidString`, then a
/// child with none; each child asks every world in its order and the journal of every card the events name, as
/// recorded and then by its current id. Sets are ascending, dictionaries objects, a skill's value its bits.
struct DadProgressContract: Codable, Equatable {
    struct Journal: Codable, Equatable {
        let eventID: String
        let date: String
        let note: String?
        let photoIDs: [String]
    }

    struct JournalCase: Codable, Equatable {
        let kind: String
        let contentID: String
        let journal: Journal?
    }

    struct WorldCase: Codable, Equatable {
        let worldID: String
        let questsDone: Int
        let bossesDone: Int
    }

    struct ChildCase: Codable, Equatable {
        let childID: String
        let defeatedBossIDs: [String]
        let questCompletions: [String: Int]
        let worlds: [WorldCase]
        let journals: [JournalCase]
    }

    struct SkillValue: Codable, Equatable {
        let skill: String
        let value: String
    }

    struct PlayerCase: Codable, Equatable {
        let playerID: String
        let totalXP: Int
        let cardsDone: Int
        let skillXP: [String: Int]
        let skills: [SkillValue]
        let allDefeatedBossIDs: [String]
        let children: [ChildCase]
    }

    struct Saga: Codable, Equatable {
        let name: String
        let events: [EventCase]
        let players: [PlayerCase]
    }

    let sagas: [Saga]

    static let players = [SagaCases.dad, SagaCases.partner, SagaCases.stranger]

    static func player(_ id: UUID) -> PlayerProfile {
        PlayerProfile(id: id, children: [], heroClassID: "h")
    }

    static func recorded() async throws -> DadProgressContract {
        let catalog = try await ContractCatalog.load()
        return try DadProgressContract(sagas: (SagaCases.sagas() + ownSagas).map { name, events in
            Saga(
                name: name,
                events: try events.map(EventCase.init),
                players: try players.map { try player($0, events: events, catalog: catalog) }
            )
        })
    }

    private static func player(_ id: UUID, events: [ProgressEvent], catalog: ContentCatalog) throws -> PlayerCase {
        let progress = DadProgress(of: player(id), events: events, catalog: catalog)
        let children = Set(events.map(\.childID)).sorted { $0.uuidString < $1.uuidString } + [SagaCases.childWithNone]
        let kinds = askedKinds(events, catalog: catalog)
        return PlayerCase(
            playerID: id.uuidString,
            totalXP: progress.totalXP,
            cardsDone: progress.cardsDone,
            skillXP: Dictionary(uniqueKeysWithValues: progress.skillXP.map { ($0.key.rawValue, $0.value) }),
            skills: SkillGrowth.all(progress, catalog: catalog).map {
                SkillValue(skill: $0.skill.rawValue, value: ContractValues.fractionText($0.value))
            },
            allDefeatedBossIDs: progress.allDefeatedBossIDs.sorted(),
            children: try children.map { child in
                ChildCase(
                    childID: child.uuidString,
                    defeatedBossIDs: progress.defeatedBossIDs(for: child).sorted(),
                    questCompletions: progress.questCompletions(for: child),
                    worlds: catalog.worlds.map { world in
                        let done = progress.progress(in: world, catalog: catalog, childID: child)
                        return WorldCase(worldID: world.id, questsDone: done.questsDone, bossesDone: done.bossesDone)
                    },
                    journals: try kinds.map { kind in
                        let (name, contentID) = EventCase.names(of: kind)
                        return JournalCase(
                            kind: name, contentID: contentID,
                            journal: try progress.lastJournal(for: kind, childID: child).map(journal)
                        )
                    }
                )
            }
        )
    }

    /// Every card the events name as recorded, in order of first appearance, then the current id of each that has one
    /// and isn't listed yet.
    private static func askedKinds(_ events: [ProgressEvent], catalog: ContentCatalog) -> [ProgressEvent.Kind] {
        var asked: [ProgressEvent.Kind] = []
        for event in events where !asked.contains(event.kind) {
            asked.append(event.kind)
        }
        for kind in asked {
            let current: ProgressEvent.Kind? = switch kind {
            case .quest(let id): catalog.quest(id: id).map { .quest(id: $0.id) }
            case .boss(let id): catalog.boss(id: id).map { .boss(id: $0.id) }
            case .first(let id): catalog.first(id: id).map { .first(id: $0.id) }
            }
            if let current, !asked.contains(current) { asked.append(current) }
        }
        return asked
    }

    private static func journal(_ entry: JournalEntry) throws -> Journal {
        Journal(
            eventID: entry.eventID.uuidString, date: try ContractValues.instantText(entry.date), note: entry.note,
            photoIDs: entry.photoIDs
        )
    }

    /// One entry of a hand-written saga: the dad's with the first child unless said.
    struct Row: Sendable {
        let kind: ProgressEvent.Kind
        var author = SagaCases.dad
        var child = SagaCases.firstChild
        var note: String?
        var photoIDs: [String] = []
    }

    /// A saga's rows, ids from `numbered(base + n)`, a minute apart from noon.
    private static func saga(_ base: Int, _ rows: [Row]) -> [ProgressEvent] {
        rows.enumerated().map { index, row in
            ProgressEvent(
                id: SagaCases.numbered(base + index), authorID: row.author, kind: row.kind, childID: row.child,
                date: SagaCases.noon.addingTimeInterval(Double(index) * 60), note: row.note, photoIDs: row.photoIDs
            )
        }
    }

    static let ownSagas: [SagaCases.Saga] = [
        ("journals", journals), ("journalTies", journalTies), ("authorship", authorship),
        ("cardsAndWorlds", cardsAndWorlds)
    ]

    /// The newest counted entry with a note or photos is the journal, `""` and a space included; a boss's or a
    /// first's is its counted entry's, the first; a former id's is under the current one; a partner's is never his.
    private static let journals = saga(0x600, [
        Row(kind: .quest(id: "q-w1-rock"), note: "Κούνια ως τον ύπνο"),
        Row(kind: .quest(id: "q-w1-rock")),
        Row(kind: .quest(id: "q-w1-rock"), photoIDs: ["p1", "p2"]),
        Row(kind: .quest(id: "q-w1-rock")),
        Row(kind: .quest(id: "q-w1-walk"), note: ""),
        Row(kind: .quest(id: "q-w1-hum"), note: " "),
        Row(kind: .boss(id: "b-w1-nights")),
        Row(kind: .boss(id: "b-w1-nights"), note: "Again"),
        Row(kind: .boss(id: "b-w2-teeth"), note: "First time"),
        Row(kind: .boss(id: "b-w2-teeth"), note: "Second time"),
        Row(kind: .quest(id: "q-w2-pause"), note: "Under the old id"),
        Row(kind: .first(id: "f-smile"), note: "Χαμόγελο 😊"),
        Row(kind: .quest(id: "q-w1-rock"), child: SagaCases.secondChild, note: "Per child"),
        Row(kind: .quest(id: "q-w1-rock"), author: SagaCases.partner, note: "Theirs")
    ])

    /// Ids whose order as strings and as Java's signed halves disagree, at one instant: the journal and the counted
    /// boss follow the string.
    private static let journalTies: [ProgressEvent] = {
        let event = { (text: String, kind: ProgressEvent.Kind, note: String) in
            ProgressEvent(id: SagaCases.id(text), authorID: SagaCases.dad, kind: kind, childID: SagaCases.firstChild,
                          date: SagaCases.noon, note: note)
        }
        return [
            event("F0000000-0000-4000-8000-000000000601", .quest(id: "q-w1-rock"), "high"),
            event("0A000000-0000-4000-8000-000000000601", .quest(id: "q-w1-rock"), "low"),
            event("12345678-9ABC-4DEF-8123-4567890006A1", .boss(id: "b-w2-teeth"), "eight"),
            event("12345678-9ABC-4DEF-0123-4567890006A1", .boss(id: "b-w2-teeth"), "zero")
        ]
    }()

    /// The partner's cards first, then the dad's same boss and first with the same child: each counts for him; both
    /// parents' boss at one instant, once for each.
    private static let authorship: [ProgressEvent] = {
        let partner = SagaCases.partner
        let second = SagaCases.secondChild
        var events = saga(0x620, [
            Row(kind: .quest(id: "q-w1-rock"), author: partner),
            Row(kind: .quest(id: "q-w1-walk"), author: partner),
            Row(kind: .boss(id: "b-w1-nights"), author: partner),
            Row(kind: .first(id: "f-smile"), author: partner),
            Row(kind: .boss(id: "b-w1-nights")),
            Row(kind: .first(id: "f-smile")),
            Row(kind: .quest(id: "q-w2-pause"), author: partner, child: second)
        ])
        for (index, author) in [SagaCases.dad, partner].enumerated() {
            events.append(ProgressEvent(id: SagaCases.numbered(0x630 + index), authorID: author,
                                        kind: .boss(id: "b-w2-teeth"), childID: second, date: SagaCases.noon))
        }
        return events
    }()

    /// What a world counts: every quest and boss whose home it is, retired, evergreen, situational, audience-only and
    /// not weekly alike; a boss with three children is one medal.
    private static let cardsAndWorlds = saga(0x640, [
        Row(kind: .boss(id: "b-w1-nights")),
        Row(kind: .boss(id: "b-w1-nights"), child: SagaCases.secondChild),
        Row(kind: .boss(id: "b-w1-nights"), child: SagaCases.thirdChild),
        Row(kind: .quest(id: "q-w1-hum")),
        Row(kind: .quest(id: "q-w1-hum")),
        Row(kind: .quest(id: "q-w1-older")),
        Row(kind: .boss(id: "b-w1-early")),
        Row(kind: .quest(id: "q-w0-list")),
        Row(kind: .quest(id: "q-w0-song")),
        Row(kind: .boss(id: "b-w1-team")),
        Row(kind: .boss(id: "b-w1-crew")),
        Row(kind: .first(id: "f-old")),
        Row(kind: .first(id: "f-news")),
        Row(kind: .quest(id: "w1-nest")),
        Row(kind: .boss(id: "b-w2-move"), child: SagaCases.secondChild),
        Row(kind: .quest(id: "q-w2-crawl"), child: SagaCases.secondChild),
        Row(kind: .quest(id: "q-w2-book"), child: SagaCases.secondChild)
    ])
}
