/// One card on home: a quest or a boss, ready to show.
public struct CardModel: Equatable, Identifiable, Sendable {
    public enum Kind: Equatable, Sendable {
        case quest, boss
    }

    public let id: String
    public let title: String
    public let subtitle: String
    /// "BOSS" for a boss; `nil` for a quest, which shows no XP (ADR-0055 §7).
    public let badge: String?
    /// SF Symbol for the card's icon tile.
    public let symbol: String
    public let kind: Kind
    /// The "done" line: how many times a quest was done, or that a boss was recorded; `nil` while the card isn't done.
    /// A done card shows folded to one row on home until the dad opens it (ADR-0102).
    public var doneLine: String?
    /// A marker that the card has more inside, e.g. a tip's title.
    public var hint: String?
    /// The skill a quest feeds, e.g. "Care": flavour, it unlocks nothing (ADR-0055 §1).
    public var skill: String?

    /// Done at least once by the dad for this child: a quest done, a boss recorded.
    public var isDone: Bool { doneLine != nil }
}
