/// The words of the Plains' morning (ADR-0140 §3), in the order they are heard. Every pool has at least one line: the Data
/// layer checks it when it loads the script.
public struct PlainsScript: Hashable, Sendable {
    /// While he brushes the grass, for anything sharp.
    public let opening: [GameLine]
    /// As they set off.
    public let ways: [PlainsWay: [GameLine]]
    /// As each one starts, so they are read while he plays.
    public let finds: [PlainsFind: [GameLine]]
    public let surprises: [PlainsSurprise: [GameLine]]
    /// Only if he pulls ahead.
    public let sat: [GameLine]
    /// It let go, turned round and holds out its hand.
    public let hand: [GameLine]
    /// True of any morning. The only words that name the bench.
    public let closing: [GameLine]

    public init(
        opening: [GameLine],
        ways: [PlainsWay: [GameLine]],
        finds: [PlainsFind: [GameLine]],
        surprises: [PlainsSurprise: [GameLine]],
        sat: [GameLine],
        hand: [GameLine],
        closing: [GameLine]
    ) {
        self.opening = opening
        self.ways = ways
        self.finds = finds
        self.surprises = surprises
        self.sat = sat
        self.hand = hand
        self.closing = closing
    }

    /// What can be said about `event`.
    public func lines(for event: PlainsMorning.Event) -> [GameLine] {
        switch event {
        case .setOff(let way): ways[way] ?? []
        case .found(let find): finds[find] ?? []
        case .surprised(let surprise): surprises[surprise] ?? []
        case .satDown: sat
        case .heldOutHand: hand
        case .onBench: closing
        }
    }

    /// Every pool of lines, with a name for an error or a test to point at.
    public var pools: [(name: String, lines: [GameLine])] {
        [("opening", opening)]
            + PlainsWay.allCases.map { ("ways.\($0.rawValue)", ways[$0] ?? []) }
            + PlainsFind.allCases.map { ("finds.\($0.rawValue)", finds[$0] ?? []) }
            + PlainsSurprise.allCases.map { ("surprises.\($0.rawValue)", surprises[$0] ?? []) }
            + [("sat", sat), ("hand", hand), ("closing", closing)]
    }
}
