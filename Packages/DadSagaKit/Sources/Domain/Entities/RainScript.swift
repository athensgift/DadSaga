/// The words of the rainy day (ADR-0143 §3), in the order they are heard. Every pool has at least one line: the Data layer
/// checks it when it loads the script.
public struct RainScript: Hashable, Sendable {
    public let opening: [GameLine]
    /// The first two noes he pushes for.
    public let refusals: [RainRefusal: [GameLine]]
    /// Only if he touches the boots it wears.
    public let keptFeet: [GameLine]
    /// Each says that the boots go on now, since no hint does.
    public let chose: [BootsAnswer: [GameLine]]
    public let bootsOn: [GameLine]
    /// Each says that it looks at the bucket, since no hint does.
    public let refusedHats: [GameLine]
    public let bucketOn: [GameLine]
    public let firstSplash: [GameLine]
    public let goatWet: [GameLine]
    public let together: [GameLine]
    public let preferredAnother: [GameLine]
    public let goatsTurn: [GameLine]
    /// True of any day.
    public let closing: [GameLine]

    public init(
        opening: [GameLine],
        refusals: [RainRefusal: [GameLine]],
        keptFeet: [GameLine],
        chose: [BootsAnswer: [GameLine]],
        bootsOn: [GameLine],
        refusedHats: [GameLine],
        bucketOn: [GameLine],
        firstSplash: [GameLine],
        goatWet: [GameLine],
        together: [GameLine],
        preferredAnother: [GameLine],
        goatsTurn: [GameLine],
        closing: [GameLine]
    ) {
        self.opening = opening
        self.refusals = refusals
        self.keptFeet = keptFeet
        self.chose = chose
        self.bootsOn = bootsOn
        self.refusedHats = refusedHats
        self.bucketOn = bucketOn
        self.firstSplash = firstSplash
        self.goatWet = goatWet
        self.together = together
        self.preferredAnother = preferredAnother
        self.goatsTurn = goatsTurn
        self.closing = closing
    }

    /// What can be said about `event`.
    public func lines(for event: RainyDay.Event) -> [GameLine] {
        switch event {
        case .refused(let refusal): refusals[refusal] ?? []
        case .keptFeet: keptFeet
        case .chose(let answer): chose[answer] ?? []
        case .bootsOn: bootsOn
        case .refusedHats: refusedHats
        case .bucketOn: bucketOn
        case .firstSplash, .goatWet, .together, .preferredAnother, .goatsTurn, .over: yardLines(for: event)
        }
    }

    private func yardLines(for event: RainyDay.Event) -> [GameLine] {
        switch event {
        case .firstSplash: firstSplash
        case .goatWet: goatWet
        case .together: together
        case .preferredAnother: preferredAnother
        case .goatsTurn: goatsTurn
        case .over: closing
        default: []
        }
    }

    /// Every pool of lines, with a name for an error or a test to point at.
    public var pools: [(name: String, lines: [GameLine])] {
        [("opening", opening)]
            + RainRefusal.allCases.map { ("refusals.\($0.rawValue)", refusals[$0] ?? []) }
            + [("keptFeet", keptFeet)]
            + BootsAnswer.allCases.map { ("chose.\($0.rawValue)", chose[$0] ?? []) }
            + [
                ("bootsOn", bootsOn), ("refusedHats", refusedHats), ("bucketOn", bucketOn), ("firstSplash", firstSplash),
                ("goatWet", goatWet), ("together", together), ("preferredAnother", preferredAnother),
                ("goatsTurn", goatsTurn), ("closing", closing)
            ]
    }
}
