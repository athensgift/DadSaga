/// One rainy day in the Land of No: he holds out two things, the child answers, and then they empty the puddles (ADR-0143).
///
/// Pure, with no clock, and no chance once the day has started: the screen says how much time passed, what his finger does
/// and whether its words have been read. Nothing of his happens without him, and nothing the child does comes over words
/// he hasn't read. Insisting never works and costs nothing, and every day ends, so none can be lost (ADR-0006).
public struct RainyDay: Hashable, Sendable {
    /// The world it is played in.
    public static let worldID = "w3-no-land"

    /// What the day is at. Each comes once, in this order.
    public enum Step: CaseIterable, Hashable, Sendable {
        /// Two pairs of boots to hold out.
        case boots
        /// The chosen ones go on, one at each touch.
        case puttingOn
        /// Two hats to hold out, and two noes.
        case hats
        /// Neither hat, and not no hat either: it looks at the bucket.
        case bucket
        /// It takes his finger, and they go down the one step.
        case goingOut
        /// The two of them and the puddles, side by side.
        case yard
        /// The goat takes the last one, on its own side of the fence.
        case goatsPuddle
        /// A towel, and the wet things on their pegs: the end, for as long as he stays.
        case porch
    }

    /// What has words of its own.
    public enum Event: Hashable, Sendable {
        case refused(RainRefusal)
        /// He touched the boots it wears: it pulled its feet back, and they stay as they are.
        case keptFeet
        case chose(BootsAnswer)
        case bootsOn
        case refusedHats
        case bucketOn
        case firstSplash
        case goatWet
        /// A long press: one, two, three.
        case together
        /// It went into another puddle than the one he showed.
        case preferredAnother
        case goatsTurn
        case over
    }

    /// How he sends them into a puddle.
    public enum Way: Hashable, Sendable {
        /// He points at it, and the child may like another one better.
        case finger
        case button
        /// They were walking through: it waits for nothing.
        case walking
    }

    /// The speed of the day, in seconds, in one place. Starting values, to be tuned when the owner plays.
    enum Pace {
        /// It looks at one, at the other, at him.
        static let looking = 1.2
        static let choosingBoots = 1.0
        static let refusingHats = 2.4
        static let goingOut = 1.4
        /// Into a puddle and out: a thumb that hammers gets a splash this often, and no more.
        static let splash = 1.1
        static let goatsPuddle = 1.8
    }

    /// How many of the noes he pushes for have a line. The rest are only seen.
    static let mostRefusalLines = 2
    /// The splash that reaches the goat.
    static let splashToGoat = 2
    /// About one tap in so many goes to another puddle, never the first.
    static let tapsToStray = 4

    // Today's, drawn before he offers anything: so nothing he does can matter.
    public let coat: RainCoat
    public let pairs: [RainBoots]
    /// The pair it wants, or the one whose boot goes on first.
    public let favourite: RainBoots
    public let answer: BootsAnswer
    /// Today's noes, in the order they turn up, and round again.
    public let refusals: [RainRefusal]
    public let goat: GoatMood
    public let yard: RainYard
    private let strayAt: Int

    public private(set) var step = Step.boots
    /// How far what the child or the goat does by itself has come, from 0 to 1.
    public private(set) var progress = 0.0
    /// What is in his open hands.
    public private(set) var offered: [RainHand: RainPiece] = [:]
    /// How much of a "no" he gets now, from 0 to 1: as much as the piece is near.
    public private(set) var refusing = 0.0
    /// The child hung this on his arm, until he takes it off.
    public private(set) var onHisArm: RainPiece?
    public private(set) var bootsOn = 0
    public private(set) var hasBucket = false
    public private(set) var puddles: [Puddle]
    /// The puddle of the last splash.
    public private(set) var lastPuddle: Int?
    /// How much water the last splash threw, from 1 to 3.
    public private(set) var strength = 0
    /// How far the splash has come, from 0 to 1. At 1 they are out of it.
    public private(set) var splashing = 1.0
    public private(set) var splashes = 0

    private var looked = 0.0
    /// The piece has been at the child since the last "no".
    private var isPushing = false
    /// The child hung the piece on his arm in this very push: his finger has it again only once he lets go.
    private var hasLostIt = false
    private var noes = 0
    private var taps = 0
    /// One tap waits while they are in a puddle. The others are dropped.
    private var wish: Wish?
    /// What has happened and hasn't been said.
    private var owed: [Event] = []
    private var told: Set<Event> = []

    private struct Wish: Hashable, Sendable {
        let place: LawnSpot
        let strength: Int
        let way: Way
    }

    init(
        coat: RainCoat, pairs: [RainBoots], favourite: RainBoots, answer: BootsAnswer, refusals: [RainRefusal],
        goat: GoatMood, yard: RainYard, strayAt: Int
    ) {
        self.coat = coat
        self.pairs = pairs
        self.favourite = favourite
        self.answer = answer
        self.refusals = refusals
        self.goat = goat
        self.yard = yard
        self.strayAt = strayAt
        puddles = yard.puddles
    }

    /// Today's, never like the last one: other boots, another coat, another set of noes, another way to choose, another
    /// yard. `random` gives a number from 0 up to, not including, its own.
    public static func next(after last: RainyDay?, random: (Int) -> Int) -> RainyDay {
        func pick<Element: Equatable>(from all: [Element], not last: Element? = nil) -> Element {
            let others = all.filter { $0 != last }
            return others[random(others.count)]
        }
        let pairs = pick(from: RainBoots.allCases.map { out in RainBoots.allCases.filter { $0 != out } }, not: last?.pairs)
        let isLeftOut = { (refusal: RainRefusal) in last?.refusals.contains(refusal) == false }
        let leftOut = pick(from: RainRefusal.allCases, not: RainRefusal.allCases.first(where: isLeftOut))
        var refusals = RainRefusal.allCases.filter { $0 != leftOut }
        for place in refusals.indices { refusals.swapAt(place, place + random(refusals.count - place)) }
        return RainyDay(
            coat: pick(from: RainCoat.allCases, not: last?.coat),
            pairs: pairs,
            favourite: pick(from: pairs),
            answer: pick(from: BootsAnswer.allCases, not: last?.answer),
            refusals: refusals,
            goat: pick(from: GoatMood.allCases, not: last?.goat),
            yard: pick(from: RainYard.allCases, not: last?.yard),
            strayAt: random(tapsToStray)
        )
    }
}

// MARK: - Getting dressed

extension RainyDay {
    /// The "no" he gets now.
    public var refusal: RainRefusal { refusals[noes % refusals.count] }

    /// What the two hats get, in order.
    public var hatRefusals: [RainRefusal] { [refusal, refusals[(noes + 1) % refusals.count]] }

    /// Whose boot goes on each foot, in the order they go on.
    public var chosen: [RainBoots] {
        let other = pairs.first { $0 != favourite } ?? favourite
        return [favourite, answer == .oneOfEach ? other : favourite]
    }

    /// What this step asks him to hold out, one in each hand.
    public var toOffer: [RainPiece] {
        switch step {
        case .boots: pairs.map(RainPiece.boots)
        case .hats: [.woollyHat, .rainHat]
        default: []
        }
    }

    /// Both hands are full: the child looks, and then it answers.
    public var isAnswering: Bool { !toOffer.isEmpty && offered.count == 2 }

    /// The child is at its answer, and his hands stay where they are.
    public var isDeciding: Bool { isAnswering && progress > 0 }

    /// The bucket too, before anybody wants it: it gets its "no".
    public func canCarry(_ piece: RainPiece) -> Bool {
        if piece == .bucket { return !hasBucket && !isDeciding && step != .goingOut && isDressing }
        return toOffer.contains(piece) && !isDeciding
    }

    /// His finger has `piece`, and it is so near the child: 0 far from it, 1 on it.
    public mutating func carry(_ piece: RainPiece, near: Double) {
        guard canCarry(piece), !hasLostIt else { return }
        offered = offered.filter { $0.value != piece }
        if onHisArm == piece { onHisArm = nil }
        looked = 0
        if step == .bucket {
            hasBucket = near >= 1
            return
        }
        refusing = min(1, max(0, near))
        if refusing >= 1, !isPushing {
            isPushing = true
            if told.count(where: \.isRefusal) < Self.mostRefusalLines { owe(.refused(refusal)) }
            if refusal == .coatStand {
                onHisArm = piece
                hasLostIt = true
            }
        } else if refusing < 0.4 {
            melt()
        }
    }

    /// He let `piece` go at `hand`. If that is full it goes to the other one, and if both are, back to its place, as it
    /// does with `nil`. The bucket is what the child wants: held out, in either hand, it is taken (ADR-0145 §2).
    public mutating func letGo(_ piece: RainPiece, at hand: RainHand?) {
        refusing = 0
        hasLostIt = false
        melt()
        if step == .bucket, hand != nil, canCarry(piece) { hasBucket = true }
        guard toOffer.contains(piece), !isDeciding, onHisArm != piece, let hand else { return }
        offered = offered.filter { $0.value != piece }
        guard let free = ([hand] + RainHand.allCases).first(where: { offered[$0] == nil }) else { return }
        offered[free] = piece
        onHisArm = nil
    }

    /// A boot goes on, on the foot it holds out: the other one.
    public mutating func putOnBoot() {
        guard step == .puttingOn, bootsOn < 2 else { return }
        bootsOn += 1
    }

    /// He touched the boots it wears. `false` while it is at something else.
    @discardableResult
    public mutating func touchBoots() -> Bool {
        guard step == .hats || step == .bucket, !isDeciding, !hasBucket else { return false }
        owe(.keptFeet)
        return true
    }

    /// The button: it holds out what he hasn't yet, gives a boot or the bucket, in one press.
    public mutating func act() {
        switch step {
        case .boots, .hats:
            for (piece, hand) in zip(toOffer, RainHand.allCases) where !offered.values.contains(piece) {
                onHisArm = nil
                letGo(piece, at: hand)
            }
        case .puttingOn: putOnBoot()
        case .bucket: carry(.bucket, near: 1)
        case .yard: if let place = fullest?.place { splash(at: place, by: .button) }
        case .goingOut, .goatsPuddle, .porch: break
        }
    }

    private var isDressing: Bool { [.boots, .puttingOn, .hats, .bucket].contains(step) }

    /// The next "no" wears another costume, once this one's words have been said.
    private mutating func melt() {
        guard isPushing, !owed.contains(.refused(refusal)) else { return }
        isPushing = false
        noes += 1
    }
}

// MARK: - The puddles

extension RainyDay {
    /// All that are theirs: only the goat's is left.
    public var areAllEmpty: Bool { puddles.allSatisfy { $0.water == 0 } }

    /// The fullest, for a dad with a button.
    private var fullest: Puddle? { puddles.filter { $0.water > 0 }.max { $0.water < $1.water } }

    /// Into the puddle nearest to `place`. `strength`: 1 for a tap, 3 for a long press.
    public mutating func splash(at place: LawnSpot, strength: Int = 1, by way: Way = .finger) {
        guard step == .yard, !areAllEmpty else { return }
        let wish = Wish(place: place, strength: min(3, max(1, strength)), way: way)
        if splashing >= 1 { goIn(wish) } else if self.wish == nil, way != .walking { self.wish = wish }
    }

    private mutating func goIn(_ wish: Wish) {
        let full = puddles.indices.filter { puddles[$0].water > 0 }
            .sorted { puddles[$0].place.distance(to: wish.place) < puddles[$1].place.distance(to: wish.place) }
        guard let shown = full.first else { return }
        var puddle = shown
        if wish.way == .finger {
            taps += 1
            if taps > 1, wish.strength == 1, taps % Self.tapsToStray == strayAt, let other = full.dropFirst().first {
                puddle = other
                oweOne(of: .preferredAnother, or: .together)
            }
        }
        strength = min(wish.strength, puddles[puddle].water)
        puddles[puddle].water -= strength
        lastPuddle = puddle
        splashing = 0
        splashes += 1
        if splashes == 1 { owe(.firstSplash) }
        if splashes == Self.splashToGoat { owe(.goatWet) }
        if wish.strength == 3 { oweOne(of: .together, or: .preferredAnother) }
    }
}

// MARK: - Time

extension RainyDay {
    /// `seconds` pass. Only what the child and the goat do by themselves goes on, and with `isRead`, when nothing on screen
    /// is left to read, what comes next. The answer is what to say now.
    public mutating func advance(seconds: Double, isRead: Bool) -> Event? {
        guard seconds > 0 else { return nil }
        comeOut(for: seconds)
        if isAnswering { looked += seconds }
        guard isRead else { return nil }
        if !owed.isEmpty { return owed.removeFirst() }
        return isDressing ? dress(for: seconds) : goOut(for: seconds)
    }

    /// Of the puddle, and into the next one if a tap has waited for it.
    private mutating func comeOut(for seconds: Double) {
        guard splashing < 1 else { return }
        splashing = min(1, splashing + seconds / Pace.splash)
        if splashing >= 1, let wish {
            self.wish = nil
            goIn(wish)
        }
    }

    private mutating func dress(for seconds: Double) -> Event? {
        let hasLooked = isAnswering && looked >= Pace.looking && refusing == 0
        return switch step {
        case .boots where hasLooked: goOn(for: seconds, of: Pace.choosingBoots, to: .puttingOn, with: .chose(answer))
        case .puttingOn where bootsOn == 2: enter(.hats, with: .bootsOn)
        case .hats where hasLooked: goOn(for: seconds, of: Pace.refusingHats, to: .bucket, with: .refusedHats)
        case .bucket where hasBucket: enter(.goingOut, with: .bucketOn)
        default: nil
        }
    }

    private mutating func goOut(for seconds: Double) -> Event? {
        switch step {
        case .goingOut: goOn(for: seconds, of: Pace.goingOut, to: .yard, with: nil)
        case .yard where areAllEmpty && splashing >= 1: enter(.goatsPuddle, with: .goatsTurn)
        case .goatsPuddle: goOn(for: seconds, of: Pace.goatsPuddle, to: .porch, with: .over)
        default: nil
        }
    }

    private mutating func goOn(for seconds: Double, of whole: Double, to next: Step, with event: Event?) -> Event? {
        progress = min(1, progress + seconds / whole)
        return progress >= 1 ? enter(next, with: event) : nil
    }

    private mutating func enter(_ next: Step, with event: Event?) -> Event? {
        step = next
        progress = 0
        looked = 0
        offered = [:]
        refusing = 0
        onHisArm = nil
        hasLostIt = false
        return event
    }

    /// Each is said once a day.
    private mutating func owe(_ event: Event) {
        if told.insert(event).inserted { owed.append(event) }
    }

    /// Both would still be there to read after the last splash.
    private mutating func oweOne(of event: Event, or other: Event) {
        if !told.contains(other) { owe(event) }
    }
}

private extension RainyDay.Event {
    var isRefusal: Bool { if case .refused = self { true } else { false } }
}
