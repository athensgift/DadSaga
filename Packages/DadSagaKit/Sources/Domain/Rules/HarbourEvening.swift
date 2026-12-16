/// One evening in the Harbour: a dress rehearsal on the pier with a teddy that plays the baby (ADR-0137 §1).
///
/// Pure, with no clock and no chance of its own: the screen says how much time passed and gives the random numbers.
/// Time alone carries it from the crate to the sea, whatever he does, so every evening ends the same way and none can be
/// lost (ADR-0006). At least one rehearsal is always left for another evening.
public struct HarbourEvening: Hashable, Sendable {
    /// The world it is played in.
    public static let worldID = "w0-harbour"
    /// One for each rehearsal, on the pier.
    public static let lampCount = Rehearsal.allCases.count

    public enum Stage: Hashable, Sendable {
        /// The little boat comes in with the crate.
        case crate
        /// What shall they rehearse?
        case choosing
        case rehearsing(Rehearsal)
        /// The two of them look at the sea.
        case sea
        case ended
    }

    /// One thing he does with his hands.
    public enum Act: Hashable, Sendable {
        /// The rope, hand over hand.
        case pull
        /// The teddy into the seat; it flops to one side.
        case lower
        case straighten
        case buckle
        /// Out again: the seat isn't for sleep.
        case liftOut
        /// A gift out of the cot.
        case take(HarbourGift)
        /// His hand on the mattress, which doesn't sink.
        case press
        /// The teddy tries to get into the cot.
        case turnDown
        /// The beam across the mist, until a boat glows back.
        case call(HarbourHelper)
        case verse
        /// The gull sings along.
        case chorus

        /// Whether the teddy is in his hands or under them. Only then is a quick move too quick: a gift can be flung.
        public var handlesTeddy: Bool {
            switch self {
            case .lower, .straighten, .buckle, .liftOut, .turnDown: true
            case .pull, .take, .press, .call, .verse, .chorus: false
            }
        }

        /// Whether it goes where his finger takes it, through `move(by:)`. The others are a stroke or a hand that rests:
        /// they go on with time while he does it, and only a button moves them.
        public var followsFinger: Bool {
            switch self {
            case .pull, .lower, .buckle, .liftOut, .take, .turnDown, .call: true
            case .straighten, .press, .verse, .chorus: false
            }
        }
    }

    /// What just happened, for the screen to say.
    public enum Event: Hashable, Sendable {
        case choosing
        case began(Rehearsal)
        case did(Act)
        /// The teddy was moved too quickly, and waits.
        case gently
        case sea
        case ended
    }

    /// The speed of the evening, in one place. Starting values, to be tuned when the owner plays.
    enum Pace {
        static let rehearsals = 3
        static let gifts = 4
        /// Seconds the picture stays as the crate or a rehearsal left it.
        static let pause = 2.5
        /// Seconds without a choice before he starts one himself.
        static let choice = 9.0
        static let sea = 10.0
        /// With no gesture of his, everything goes on by itself at half speed.
        static let byItself = 0.5
        /// What his finger holds goes on almost only with the finger, so he can dangle the teddy for a while. Never quite
        /// still, or a thumb forgotten on the picture would hold the evening open.
        static let inHand = 0.2
        /// The longest a quick hand makes one act wait, for the same reason: a child scribbling on the screen.
        static let longestWait = 6.0

        /// Seconds an act takes with his gesture.
        static func length(of act: Act) -> Double {
            switch act {
            case .pull: 6
            case .lower, .call: 5
            case .liftOut: 4
            case .straighten, .buckle, .take, .press, .turnDown: 3
            case .verse, .chorus: 7
            }
        }
    }

    /// Tonight's gifts in the cot, in the order they come out when he reaches for none.
    public let gifts: [HarbourGift]
    /// Which rehearsal he starts when nobody chooses.
    let ownOrder: [Rehearsal]

    public private(set) var stage = Stage.crate
    /// What his hands are at; `nil` while the picture pauses, he chooses, or they look at the sea.
    public private(set) var current: Act? = .pull
    /// The rehearsals that came to their end, in his order.
    public private(set) var rehearsed: [Rehearsal] = []
    /// What is left of the crate or the rehearsal after `current`.
    private var nextActs: [Act] = []
    /// Seconds of the current act, or of the stage when there is none.
    private var elapsed = 0.0
    private var isAbrupt = false
    /// Of the whole current act: calm moments in between don't start it again, or the act could wait forever.
    private var abruptSeconds = 0.0

    init(gifts: [HarbourGift], ownOrder: [Rehearsal]) {
        self.gifts = gifts
        self.ownOrder = ownOrder
    }

    /// Tonight's evening, never the same as the last one: the first gift wasn't in the cot then, and what he would start
    /// by himself is something the last evening left undone. `random` gives a number from 0 up to, not including, its own.
    public static func next(after last: HarbourEvening?, random: (Int) -> Int) -> HarbourEvening {
        let newGifts = HarbourGift.allCases.filter { last?.gifts.contains($0) != true }
        let leftUndone = Rehearsal.allCases.filter { last?.rehearsed.contains($0) != true }
        return HarbourEvening(
            gifts: Array(draw(HarbourGift.allCases, first: newGifts, random: random).prefix(Pace.gifts)),
            ownOrder: draw(Rehearsal.allCases, first: leftUndone, random: random)
        )
    }

    /// All of them in a random order that starts with one of `first`.
    private static func draw<Item: Equatable>(_ all: [Item], first: [Item], random: (Int) -> Int) -> [Item] {
        var drawn = [first[random(first.count)]]
        var rest = all.filter { $0 != drawn[0] }
        while !rest.isEmpty { drawn.append(rest.remove(at: random(rest.count))) }
        return drawn
    }

    /// Whether the gull sits in the car seat when he gets there. Only on an evening with no nest for it to move into: it
    /// can't be in both.
    public var hasGullInSeat: Bool { !gifts.contains(.nest) }

    /// How far the current act has come, from 0 to 1.
    public var progress: Double {
        guard let current else { return 0 }
        return min(1, elapsed / Pace.length(of: current))
    }

    /// The lamps alight on the pier: one for each rehearsal, and all of them at the end, however many he did.
    public var lampsLit: Int {
        switch stage {
        case .crate, .choosing, .rehearsing: rehearsed.count
        case .sea, .ended: Self.lampCount
        }
    }

    /// Whether he can start `rehearsal` now.
    public func offers(_ rehearsal: Rehearsal) -> Bool {
        stage == .choosing && !rehearsed.contains(rehearsal)
    }

    /// Whether he can say "enough for tonight": from the first rehearsal on.
    public var offersEnough: Bool {
        switch stage {
        case .rehearsing: true
        case .choosing: !rehearsed.isEmpty
        case .crate, .sea, .ended: false
        }
    }

    public mutating func start(_ rehearsal: Rehearsal) -> [Event] {
        guard offers(rehearsal) else { return [] }
        stage = .rehearsing(rehearsal)
        nextActs = acts(of: rehearsal)
        takeUpNext()
        return [.began(rehearsal)]
    }

    /// "That's enough for tonight": straight to the sea, with the same ending. What he was at stays for another evening.
    public mutating func enough() -> [Event] {
        offersEnough ? [goToSea()] : []
    }

    /// His finger, or a button, brings what he is doing further: `part` of the whole act, from 0 to 1.
    public mutating func move(by part: Double) {
        guard let current, !isAbrupt, part > 0 else { return }
        elapsed += part * Pace.length(of: current)
    }

    /// His hand goes to another of the gifts still in the cot: that one comes out now. What time has done so far stays, so
    /// changing his mind can't hold the evening open.
    public mutating func reach(for gift: HarbourGift) {
        guard case .take = current, let next = current, let index = nextActs.firstIndex(of: .take(gift)) else { return }
        nextActs[index] = next
        current = .take(gift)
    }

    /// `seconds` pass. `handling` is his gesture for what he is doing, and counts only while he does something.
    public mutating func advance(seconds: Double, handling: Handling = .still) -> [Event] {
        guard seconds > 0 else { return [] }
        if let current { return go(on: current, seconds: seconds, handling: handling) }
        elapsed += seconds
        switch stage {
        case .crate, .rehearsing:
            guard elapsed >= Pace.pause else { return [] }
            if rehearsed.count == Pace.rehearsals { return [goToSea()] }
            stage = .choosing
            elapsed = 0
            return [.choosing]
        case .choosing:
            guard elapsed >= Pace.choice, let own = ownOrder.first(where: offers) else { return [] }
            return start(own)
        case .sea:
            guard elapsed >= Pace.sea else { return [] }
            stage = .ended
            return [.ended]
        case .ended:
            return []
        }
    }

    private func acts(of rehearsal: Rehearsal) -> [Act] {
        switch rehearsal {
        case .seat: [.lower, .straighten, .buckle, .liftOut]
        case .cot: gifts.map { .take($0) } + [.press, .turnDown]
        case .lamp: HarbourHelper.allCases.map { .call($0) }
        case .song: [.verse, .chorus]
        }
    }

    private mutating func go(on act: Act, seconds: Double, handling: Handling) -> [Event] {
        var events: [Event] = []
        let wasAbrupt = isAbrupt
        isAbrupt = handling == .abrupt && act.handlesTeddy
        if isAbrupt {
            if !wasAbrupt { events.append(.gently) }
            abruptSeconds += seconds
            // Even one his finger had just finished: the teddy waits until it is calm.
            if abruptSeconds <= Pace.longestWait { return events }
        }
        elapsed += seconds * pace(of: act, handling)
        guard elapsed >= Pace.length(of: act) else { return events }
        takeUpNext()
        if current == nil, case .rehearsing(let rehearsal) = stage { rehearsed.append(rehearsal) }
        return events + [.did(act)]
    }

    private func pace(of act: Act, _ handling: Handling) -> Double {
        if isAbrupt || handling == .still { return Pace.byItself }
        return act.followsFinger ? Pace.inHand : 1
    }

    private mutating func takeUpNext() {
        current = nextActs.isEmpty ? nil : nextActs.removeFirst()
        elapsed = 0
        isAbrupt = false
        abruptSeconds = 0
    }

    private mutating func goToSea() -> Event {
        stage = .sea
        nextActs = []
        takeUpNext()
        return .sea
    }
}
