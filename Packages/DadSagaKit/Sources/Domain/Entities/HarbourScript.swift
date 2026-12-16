/// The words of the Harbour's evening (ADR-0137 §3). Every pool has at least one line: the Data layer checks it when it
/// loads the script.
public struct HarbourScript: Hashable, Sendable {
    /// The car seat: as it starts, with or without the gull in it, and after each thing he does.
    public struct Seat: Hashable, Sendable {
        public let start: [GameLine]
        /// Instead of `start`, when the gull got there first.
        public let gull: [GameLine]
        public let lowered: [GameLine]
        public let straightened: [GameLine]
        public let buckled: [GameLine]
        public let liftedOut: [GameLine]

        public init(
            start: [GameLine],
            gull: [GameLine],
            lowered: [GameLine],
            straightened: [GameLine],
            buckled: [GameLine],
            liftedOut: [GameLine]
        ) {
            self.start = start
            self.gull = gull
            self.lowered = lowered
            self.straightened = straightened
            self.buckled = buckled
            self.liftedOut = liftedOut
        }
    }

    public struct Cot: Hashable, Sendable {
        public let start: [GameLine]
        /// As each one goes up to the loft.
        public let gifts: [HarbourGift: [GameLine]]
        public let mattress: [GameLine]
        /// The teddy doesn't sleep there either.
        public let turnedDown: [GameLine]

        public init(
            start: [GameLine], gifts: [HarbourGift: [GameLine]], mattress: [GameLine], turnedDown: [GameLine]
        ) {
            self.start = start
            self.gifts = gifts
            self.mattress = mattress
            self.turnedDown = turnedDown
        }
    }

    public struct Lamp: Hashable, Sendable {
        public let start: [GameLine]
        /// As each one's boat glows back.
        public let helpers: [HarbourHelper: [GameLine]]

        public init(start: [GameLine], helpers: [HarbourHelper: [GameLine]]) {
            self.start = start
            self.helpers = helpers
        }
    }

    public struct Song: Hashable, Sendable {
        public let start: [GameLine]
        /// The gull joins in.
        public let verse: [GameLine]
        public let chorus: [GameLine]

        public init(start: [GameLine], verse: [GameLine], chorus: [GameLine]) {
            self.start = start
            self.verse = verse
            self.chorus = chorus
        }
    }

    /// For a dad whose child isn't born. It promises nothing: the child may never be.
    public let opening: [GameLine]
    /// For a dad whose child is born, of any age.
    public let openingBorn: [GameLine]
    /// The lid lifts: the teddy.
    public let crate: [GameLine]
    /// Before the first rehearsal as before the last.
    public let choosing: [GameLine]
    /// After too quick a move with the teddy.
    public let gently: [GameLine]
    public let seat: Seat
    public let cot: Cot
    public let lamp: Lamp
    public let song: Song
    public let sea: [GameLine]
    /// True of any evening, even one with nothing rehearsed to its end.
    public let closing: [GameLine]

    public init(
        opening: [GameLine],
        openingBorn: [GameLine],
        crate: [GameLine],
        choosing: [GameLine],
        gently: [GameLine],
        seat: Seat,
        cot: Cot,
        lamp: Lamp,
        song: Song,
        sea: [GameLine],
        closing: [GameLine]
    ) {
        self.opening = opening
        self.openingBorn = openingBorn
        self.crate = crate
        self.choosing = choosing
        self.gently = gently
        self.seat = seat
        self.cot = cot
        self.lamp = lamp
        self.song = song
        self.sea = sea
        self.closing = closing
    }

    public func opening(isChildBorn: Bool) -> [GameLine] { isChildBorn ? openingBorn : opening }

    /// What can be said about `event` on this `evening`.
    public func lines(for event: HarbourEvening.Event, on evening: HarbourEvening) -> [GameLine] {
        switch event {
        case .choosing: choosing
        case .began(.seat): evening.hasGullInSeat ? seat.gull : seat.start
        case .began(.cot): cot.start
        case .began(.lamp): lamp.start
        case .began(.song): song.start
        case .did(let act): lines(after: act)
        case .gently: gently
        case .sea: sea
        case .ended: closing
        }
    }

    // One pool for each act, and nothing else.
    // swiftlint:disable:next cyclomatic_complexity
    private func lines(after act: HarbourEvening.Act) -> [GameLine] {
        switch act {
        case .pull: crate
        case .lower: seat.lowered
        case .straighten: seat.straightened
        case .buckle: seat.buckled
        case .liftOut: seat.liftedOut
        case .take(let gift): cot.gifts[gift] ?? []
        case .press: cot.mattress
        case .turnDown: cot.turnedDown
        case .call(let helper): lamp.helpers[helper] ?? []
        case .verse: song.verse
        case .chorus: song.chorus
        }
    }

    /// Every pool of lines, with a name for an error or a test to point at.
    public var pools: [(name: String, lines: [GameLine])] {
        [
            ("opening", opening), ("openingBorn", openingBorn), ("crate", crate), ("choosing", choosing), ("gently", gently),
            ("seat.start", seat.start), ("seat.gull", seat.gull), ("seat.lowered", seat.lowered),
            ("seat.straightened", seat.straightened), ("seat.buckled", seat.buckled), ("seat.liftedOut", seat.liftedOut),
            ("cot.start", cot.start), ("cot.mattress", cot.mattress), ("cot.turnedDown", cot.turnedDown),
            ("lamp.start", lamp.start), ("song.start", song.start), ("song.verse", song.verse), ("song.chorus", song.chorus),
            ("sea", sea), ("closing", closing)
        ]
            + HarbourGift.allCases.map { ("cot.gifts.\($0.rawValue)", cot.gifts[$0] ?? []) }
            + HarbourHelper.allCases.map { ("lamp.\($0.rawValue)", lamp.helpers[$0] ?? []) }
    }
}
