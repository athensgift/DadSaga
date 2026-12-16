/// One evening in the Harbour: a dress rehearsal on the pier with a teddy that plays the baby (ADR-0137 §1).
///
/// Pure, with no clock and no chance of its own: the screen says how long his hand has been at it and gives the random
/// numbers. Nothing of his happens without him: time alone changes nothing here, and what he lets go half way stays as he
/// left it (ADR-0138 §1). None can be lost (ADR-0006), and at least one rehearsal is always left for another evening.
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
        /// The two of them look at the sea: the end, for as long as he stays.
        case sea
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

        /// Seconds of a stroke, or of a hand that rests, until it is done; `nil` for what goes where his finger takes it,
        /// through `move(by:)`.
        var strokeSeconds: Double? {
            switch self {
            case .straighten, .press: 3
            case .verse, .chorus: 7
            case .pull, .lower, .buckle, .liftOut, .take, .turnDown, .call: nil
            }
        }
    }

    /// What just happened, for the screen to say.
    public enum Event: Hashable, Sendable {
        case began(Rehearsal)
        case did(Act)
        /// The teddy was moved too quickly, and waits.
        case gently
        case sea
    }

    static let rehearsalCount = 3
    static let giftCount = 4

    /// Tonight's gifts in the cot, in the order they come out when he reaches for none.
    public let gifts: [HarbourGift]

    public private(set) var stage = Stage.crate
    /// What his hands are at; `nil` while he chooses, or they look at the sea.
    public private(set) var current: Act? = .pull
    /// How far the current act has come, from 0 to 1.
    public private(set) var progress = 0.0
    /// The current act came to its end. The picture stays as it left it until `goOn()`.
    public private(set) var isDone = false
    /// The rehearsals that came to their end, in his order.
    public private(set) var rehearsed: [Rehearsal] = []
    /// What is left of the crate or the rehearsal after `current`.
    private var nextActs: [Act] = []
    private var isAbrupt = false

    init(gifts: [HarbourGift]) { self.gifts = gifts }

    /// Tonight's evening, never the same as the last one: the first gift wasn't in the cot then. `random` gives a number
    /// from 0 up to, not including, its own.
    public static func next(after last: HarbourEvening?, random: (Int) -> Int) -> HarbourEvening {
        let new = HarbourGift.allCases.filter { last?.gifts.contains($0) != true }
        var gifts = [new[random(new.count)]]
        var rest = HarbourGift.allCases.filter { $0 != gifts[0] }
        while gifts.count < giftCount { gifts.append(rest.remove(at: random(rest.count))) }
        return HarbourEvening(gifts: gifts)
    }

    /// Whether the gull sits in the car seat when he gets there. Only on an evening with no nest for it to move into: it
    /// can't be in both.
    public var hasGullInSeat: Bool { !gifts.contains(.nest) }

    /// The lamps alight on the pier: one for each rehearsal, and all of them at the end, however many he did.
    public var lampsLit: Int {
        switch stage {
        case .crate, .choosing, .rehearsing: rehearsed.count
        case .sea: Self.lampCount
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
        case .crate, .sea: false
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
        guard current != nil, !isDone, !isAbrupt, part > 0 else { return }
        progress = min(1, progress + part)
    }

    /// His hand goes to another of the gifts still in the cot: that one comes out now.
    public mutating func reach(for gift: HarbourGift) {
        guard !isDone, case .take = current, let next = current, let index = nextActs.firstIndex(of: .take(gift)) else { return }
        nextActs[index] = next
        current = .take(gift)
    }

    /// His hand was at it for `seconds`, as `handling` says. With no gesture of his nothing goes on.
    public mutating func advance(seconds: Double, handling: Handling = .still) -> [Event] {
        guard let current, !isDone, seconds > 0 else { return [] }
        let wasAbrupt = isAbrupt
        isAbrupt = handling == .abrupt && current.handlesTeddy
        // Even one his finger had just finished: the teddy waits until it is calm.
        if isAbrupt { return wasAbrupt ? [] : [.gently] }
        if handling != .still, let strokeSeconds = current.strokeSeconds { progress = min(1, progress + seconds / strokeSeconds) }
        guard progress >= 1 else { return [] }
        isDone = true
        if nextActs.isEmpty, case .rehearsing(let rehearsal) = stage { rehearsed.append(rehearsal) }
        return [.did(current)]
    }

    /// The words about what he did have been read: the next act, the choice, or the sea.
    public mutating func goOn() -> [Event] {
        guard isDone else { return [] }
        takeUpNext()
        guard current == nil else { return [] }
        if rehearsed.count == Self.rehearsalCount { return [goToSea()] }
        stage = .choosing
        return []
    }

    private func acts(of rehearsal: Rehearsal) -> [Act] {
        switch rehearsal {
        case .seat: [.lower, .straighten, .buckle, .liftOut]
        case .cot: gifts.map { .take($0) } + [.press, .turnDown]
        case .lamp: HarbourHelper.allCases.map { .call($0) }
        case .song: [.verse, .chorus]
        }
    }

    private mutating func takeUpNext() {
        current = nextActs.isEmpty ? nil : nextActs.removeFirst()
        progress = 0
        isDone = false
        isAbrupt = false
    }

    private mutating func goToSea() -> Event {
        stage = .sea
        nextActs = []
        takeUpNext()
        return .sea
    }
}
