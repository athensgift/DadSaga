import ContractTestSupport
import Domain
import Foundation

/// The cases `dad-standing.json` asks: the dad's progressions, what is kept with each, and the kept titles `keeping`
/// meets. Titles of the fixture: `t-waiting` (0), `t-new` (1), `t-handy` (2), `t-steady` (3, formerly `t-solid`) and
/// `t-legend` (4); `t-newer`, `t-a` and `t-b` are titles a newer version may know.
enum DadStandingCases {
    struct Progression: Sendable {
        let name: String
        let events: [ProgressEvent]
    }

    /// One `keeping` case: what is kept and the title arriving.
    struct Keeping: Sendable {
        let kept: String?
        let other: String?
    }

    /// One `orderTies` title: `id(order; minCards, minXP)`.
    struct TieTitle: Sendable {
        let id: String
        let order: Int
        var minCards = 0
        var minXP = 0
    }

    /// One `orderTies` case.
    struct Ties: Sendable {
        let titles: [TieTitle]
        var cardsDone = 0
        var xp = 0
    }

    static let titleOrder = ["t-waiting", "t-new", "t-handy", "t-steady", "t-legend"]

    /// The kept standings every progression is asked with, from the title it holds with none: nothing, its card closed,
    /// and the card of the title above closed when there is one (none above `t-legend`).
    static func kept(holding held: String) -> [KeptStanding] {
        let above = titleOrder.firstIndex(of: held).flatMap { titleOrder.indices.contains($0 + 1) ? $0 + 1 : nil }
        let seenAbove = above.map { [KeptStanding(seenTitleID: titleOrder[$0])] } ?? []
        return [KeptStanding(), KeptStanding(seenTitleID: held)] + seenAbove
    }

    /// What each progression is asked with besides `kept(holding:)`, by its name. `extraKept(for:)` fails on a name no
    /// progression has, so a rename can't drop cases.
    private static let extraKept: [String: [KeptStanding]] = [
        "oneQuest": [
            KeptStanding(titleID: "t-steady"), KeptStanding(titleID: "t-waiting"), KeptStanding(titleID: "t-newer"),
            KeptStanding(titleID: "t-solid"), KeptStanding(seenTitleID: "gone"), KeptStanding(seenTitleID: "t-solid"),
            KeptStanding(seenTitleID: "t-waiting")
        ],
        "tenWalks": [
            KeptStanding(titleID: "t-solid"), KeptStanding(seenTitleID: "t-new"),
            KeptStanding(titleID: "t-legend", seenTitleID: "t-handy")
        ],
        "legend": [KeptStanding(titleID: "t-solid")]
    ]

    static func extraKept(for progression: Progression) throws -> [KeptStanding] {
        let names = Set(progressions.map(\.name))
        guard let unknown = extraKept.keys.first(where: { !names.contains($0) }) else {
            return extraKept[progression.name] ?? []
        }
        throw ContractValueError(text: unknown)
    }

    /// What `legend` is asked with on `valid/no-titles`.
    static let noTitlesKept = [KeptStanding(), KeptStanding(titleID: "t-handy", seenTitleID: "t-handy")]

    static let keepings: [Keeping] = [
        Keeping(kept: "t-handy", other: "t-legend"), Keeping(kept: "t-legend", other: "t-handy"),
        Keeping(kept: nil, other: "t-steady"), Keeping(kept: "t-steady", other: nil),
        Keeping(kept: "t-steady", other: "t-steady"), Keeping(kept: nil, other: nil),
        Keeping(kept: "t-newer", other: "t-legend"), Keeping(kept: "t-legend", other: "t-newer"),
        Keeping(kept: "t-a", other: "t-b"), Keeping(kept: nil, other: "t-newer"),
        Keeping(kept: "t-solid", other: "t-steady"), Keeping(kept: "t-steady", other: "t-solid"),
        Keeping(kept: "t-solid", other: "t-legend"), Keeping(kept: "t-new", other: "t-solid")
    ]

    static let noTitlesKeepings = [Keeping(kept: "t-handy", other: "t-legend"), Keeping(kept: nil, other: "t-legend")]

    /// Lists content can't hold (two titles of one order, ADR-0059 §1), which the public rule still takes.
    static let ties: [Ties] = [
        Ties(titles: [TieTitle(id: "a", order: 1), TieTitle(id: "b", order: 1)]),
        Ties(titles: [TieTitle(id: "b", order: 1), TieTitle(id: "a", order: 1)]),
        Ties(titles: [TieTitle(id: "x", order: 3), TieTitle(id: "y", order: 1), TieTitle(id: "z", order: 2)]),
        Ties(titles: [TieTitle(id: "a", order: 2, minCards: 5, minXP: 50), TieTitle(id: "b", order: 2)]),
        Ties(titles: []),
        Ties(titles: [TieTitle(id: "a", order: 0, minCards: 1)], xp: 100)
    ]

    /// The dad's unless said, ids from `numbered(0x700 + n)`, a minute apart from noon.
    static let progressions: [Progression] = [
        Progression(name: "none", events: []),
        Progression(name: "oneQuest", events: events([(.quest(id: "q-w1-rock"), dad)])),
        Progression(name: "oneBoss", events: events([(.boss(id: "b-w1-nights"), dad)])),
        Progression(name: "twoQuests", events: events([(.quest(id: "q-w1-rock"), dad), (.quest(id: "q-w1-walk"), dad)])),
        Progression(name: "twoBosses", events: events([(.boss(id: "b-w0-wait"), dad), (.boss(id: "b-w0-plan"), dad)])),
        Progression(name: "nineWalks", events: events(Array(repeating: (.quest(id: "q-w1-walk"), dad), count: 9))),
        Progression(name: "tenWalks", events: events(Array(repeating: (.quest(id: "q-w1-walk"), dad), count: 10))),
        Progression(name: "legend", events: legend),
        Progression(name: "partnersOnly", events: events(
            Array(repeating: (.quest(id: "q-w1-rock"), partner), count: 5) + [(.boss(id: "b-w1-nights"), partner)]
        )),
        Progression(name: "mineAndTheirs", events: events(
            [(.quest(id: "q-w1-rock"), dad)] + Array(repeating: (.quest(id: "q-w1-walk"), partner), count: 12)
                + [(.boss(id: "b-w1-nights"), partner), (.boss(id: "b-w2-teeth"), partner)]
        )),
        Progression(name: "bossTwice", events: events(
            [(.boss(id: "b-w1-nights"), dad), (.boss(id: "b-w1-nights"), dad), (.boss(id: "b-w1-nights"), partner)]
        ))
    ]

    private static let dad = SagaCases.dad
    private static let partner = SagaCases.partner

    /// 12 cards and 722 XP: a boss with three children, another with two, seven quests.
    private static var legend: [ProgressEvent] {
        let children = [SagaCases.firstChild, SagaCases.secondChild, SagaCases.thirdChild]
        let bosses = children.map { (ProgressEvent.Kind.boss(id: "b-w1-nights"), $0) }
            + children.prefix(2).map { (ProgressEvent.Kind.boss(id: "b-w2-teeth"), $0) }
        let quests = Array(repeating: (ProgressEvent.Kind.quest(id: "q-w1-rock"), SagaCases.firstChild), count: 7)
        return (bosses + quests).enumerated().map { index, row in
            event(index, kind: row.0, author: dad, child: row.1)
        }
    }

    private static func events(_ rows: [(ProgressEvent.Kind, UUID)]) -> [ProgressEvent] {
        rows.enumerated().map { index, row in event(index, kind: row.0, author: row.1, child: SagaCases.firstChild) }
    }

    private static func event(_ index: Int, kind: ProgressEvent.Kind, author: UUID, child: UUID) -> ProgressEvent {
        ProgressEvent(id: SagaCases.numbered(0x700 + index), authorID: author, kind: kind, childID: child,
                      date: SagaCases.noon.addingTimeInterval(Double(index) * 60))
    }
}
