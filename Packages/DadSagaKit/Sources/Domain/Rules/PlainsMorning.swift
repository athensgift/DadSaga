/// One morning in the Plains: the child leads, and the dad's finger is the hand it holds (ADR-0140 §1).
///
/// Pure, with no clock and no chance of its own: the screen says how much time passed, where his hand is and when its words
/// have been read, and gives the random numbers. Nothing of his happens without him. What the child does is its own, and
/// never comes over words he hasn't read. Every morning ends on the bench, so none can be lost (ADR-0006).
public struct PlainsMorning: Hashable, Sendable {
    /// The world it is played in.
    public static let worldID = "w2-plains"

    public enum Walk: Hashable, Sendable {
        /// The one with a turn in it.
        case toFirstFind
        /// Shorter, with the child's surprise half way.
        case toSecondFind
        case toBench
    }

    /// What the morning is at. Each comes once.
    public enum Step: Hashable, Sendable {
        /// He brushes the grass, for anything sharp.
        case grass
        /// How do they set off today?
        case choosing
        case walk(Walk)
        case find(PlainsFind)
        /// The child lets go of his finger and goes a little way by itself. On the blanket it only leans out of it.
        case goingOff
        /// It has turned round and holds out its hand, for as long as it takes.
        case holdingOutHand
        /// At the bench, its arms up to him.
        case lift
        /// Side by side: the end, for as long as he stays.
        case bench
    }

    /// What just happened, for the screen to say.
    public enum Event: Hashable, Sendable {
        case setOff(PlainsWay)
        case found(PlainsFind)
        case surprised(PlainsSurprise)
        /// He pulled ahead, so it sits and looks at him.
        case satDown
        case heldOutHand
        case onBench
    }

    /// The speed of the morning, in seconds, in one place. Starting values, from the prototype the owner liked.
    enum Pace {
        /// Only a button's: his finger checks the grass as fast as it brushes it.
        static let grass = 1.6
        static let firstWalk = 4.0
        static let secondWalk = 2.4
        static let surprise = 1.5
        /// His hand's time at a find.
        static let find = 4.5
        static let goingOff = 2.0
        static let takingHand = 0.5
        static let toBench = 2.5
        static let lift = 0.8
    }

    /// How near his hand is and how much it brushes, in lawn widths.
    enum Reach {
        /// Of the grass brushed, before the check is done.
        static let grass = 1.5
        /// Beside the child.
        static let beside = 0.20
        /// A little more before its hand slips out of his.
        static let slipping = 0.26
    }

    /// How far into the second walk the surprise comes.
    static let surpriseAt = 0.5

    /// What they stop for, in order.
    public let finds: [PlainsFind]
    public let surprise: PlainsSurprise
    public let route: PlainsRoute

    public private(set) var step = Step.grass
    /// How far the step has come, from 0 to 1.
    public private(set) var progress = 0.0
    /// The step came to its end. The picture stays as it left it until `goOn()`.
    public private(set) var isDone = false
    /// How they set off; `nil` until he says.
    public private(set) var way: PlainsWay?
    /// While they walk: his hand is beside the child, and it goes on. Alone, it waits and looks at him.
    public private(set) var isTogether = false
    /// The child sat down because he pulled ahead, at most once a morning.
    public private(set) var isSitting = false
    /// How far the child's surprise has come, from 0 to 1.
    public private(set) var surpriseProgress = 0.0
    private var isPulledAhead = false
    /// His finger has been at the child since before this step: what it finished ended that touch. Until he touches it
    /// again his hand does nothing here.
    public private(set) var isOldTouch = false
    /// He lifted his finger while the step before was over, or the child going off: he can be back before the next begins.
    private var hasLifted = false
    private var lastBrushed: LawnSpot?
    private var hasSat = false
    private var isSittingRead = false

    init(finds: [PlainsFind], surprise: PlainsSurprise, route: PlainsRoute) {
        self.finds = finds
        self.surprise = surprise
        self.route = route
    }

    /// Today's morning, never like the last one: another pair of finds, another surprise, another way to go. `random` gives
    /// a number from 0 up to, not including, its own.
    public static func next(after last: PlainsMorning?, random: (Int) -> Int) -> PlainsMorning {
        let pairs = PlainsFind.allCases.flatMap { first in
            PlainsFind.allCases.filter { $0 != first }.map { [first, $0] }
        }
        let newPairs = pairs.filter { Set($0) != last.map { Set($0.finds) } }
        let surprises = PlainsSurprise.allCases.filter { $0 != last?.surprise }
        let routes = PlainsRoute.allCases.filter { $0 != last?.route }
        return PlainsMorning(
            finds: newPairs[random(newPairs.count)],
            surprise: surprises[random(surprises.count)],
            route: routes[random(routes.count)]
        )
    }

    /// Where the child is. During the surprise, this is where it started from.
    public var child: LawnSpot {
        switch step {
        case .grass, .choosing: route.start
        case .walk(let walk): spot(on: path(of: walk))
        case .find(let find): find == finds[0] ? route.firstStop : route.secondStop
        case .goingOff: route.secondStop.towards(asideSpot, by: progress)
        case .holdingOutHand: asideSpot
        case .lift, .bench: PlainsRoute.bench
        }
    }

    /// The child is at its surprise: nothing is asked of his finger.
    public var isSurprising: Bool {
        step == .walk(.toSecondFind) && progress >= Self.surpriseAt && surpriseProgress < 1
    }

    /// Seconds his hand takes for the whole of what he does now: a button does its part of it at the same pace.
    public var handSeconds: Double {
        switch step {
        case .grass: Pace.grass
        case .walk(.toFirstFind): Pace.firstWalk
        case .walk(.toSecondFind): Pace.secondWalk
        case .walk(.toBench): Pace.toBench
        case .find: Pace.find
        case .holdingOutHand: Pace.takingHand
        case .lift: Pace.lift
        case .choosing, .goingOff, .bench: 0
        }
    }

    /// He says how they set off today.
    public mutating func start(_ way: PlainsWay) -> Event? {
        guard step == .choosing else { return nil }
        self.way = way
        enter(.walk(.toFirstFind))
        return .setOff(way)
    }

    /// A button brings what he is doing further, as his hand would: `part` of the whole step, from 0 to 1.
    public mutating func move(by part: Double) {
        guard part > 0, !isDone, !isSurprising, !isSitting || isSittingRead else { return }
        switch step {
        case .grass, .walk, .find, .holdingOutHand, .lift:
            isSitting = false
            isPulledAhead = false
            bringFurther(by: part)
        case .choosing, .goingOff, .bench: break
        }
    }

    /// `seconds` pass with his hand on the lawn at `hand`; `nil` with no finger of his on the picture. Without it only what
    /// the child is already doing by itself goes on.
    public mutating func advance(seconds: Double, hand: LawnSpot? = nil) -> Event? {
        guard seconds > 0 else { return nil }
        if hand == nil { liftFinger() }
        guard !isDone else { return nil }
        switch step {
        case .walk where isSurprising: return goOnSurprising(for: seconds, hand: hand)
        case .walk: follow(for: seconds, hand: hand)
        case .goingOff: return goOff(for: seconds)
        case .grass: brush(hand)
        case .find, .holdingOutHand, .lift: play(for: seconds, hand: hand)
        case .choosing, .bench: break
        }
        return nil
    }

    /// He lifted his finger: what he touches next is a new touch, however soon.
    public mutating func liftFinger() {
        isOldTouch = false
        lastBrushed = nil
        if isDone || step == .goingOff { hasLifted = true }
    }

    /// The words on screen have been read: what comes next can come. A child he has pulled away from sits down only now.
    public mutating func goOn() -> Event? {
        isSittingRead = isSitting
        if isPulledAhead, !hasSat {
            isSitting = true
            hasSat = true
            return .satDown
        }
        return isDone ? goToNext() : nil
    }
}

private extension PlainsMorning {
    mutating func enter(_ next: Step) {
        step = next
        progress = 0
        isDone = false
        isTogether = false
        isPulledAhead = false
        isOldTouch = !hasLifted
        hasLifted = false
    }

    mutating func goToNext() -> Event? {
        switch step {
        case .grass: enter(.choosing)
        case .walk(.toFirstFind): return find(finds[0])
        case .walk(.toSecondFind): return find(finds[1])
        case .walk(.toBench): enter(.lift)
        case .find(let find): enter(find == finds[0] ? .walk(.toSecondFind) : .goingOff)
        case .holdingOutHand: enter(.walk(.toBench))
        case .lift:
            enter(.bench)
            return .onBench
        case .choosing, .goingOff, .bench: break
        }
        return nil
    }

    mutating func find(_ find: PlainsFind) -> Event {
        enter(.find(find))
        return .found(find)
    }

    mutating func bringFurther(by part: Double) {
        // The child has its surprise to do first, however quick his hand.
        let isBeforeSurprise = step == .walk(.toSecondFind) && surpriseProgress < 1
        progress = min(isBeforeSurprise ? Self.surpriseAt : 1, progress + part)
        isDone = progress >= 1
    }

    /// Anywhere on the lawn: the check is for all of it.
    mutating func brush(_ hand: LawnSpot?) {
        if let hand, let lastBrushed { bringFurther(by: hand.distance(to: lastBrushed) / Reach.grass) }
        lastBrushed = hand
    }

    /// What his hand does at the child, in a touch of its own: a finger left there from the step before does nothing.
    mutating func play(for seconds: Double, hand: LawnSpot?) {
        guard let hand, hand.distance(to: child) <= Reach.slipping else {
            isOldTouch = false
            return
        }
        guard !isOldTouch else { return }
        bringFurther(by: seconds / handSeconds)
    }

    mutating func follow(for seconds: Double, hand: LawnSpot?) {
        keepCompany(with: hand)
        guard isTogether, !isSitting || isSittingRead else { return }
        isSitting = false
        bringFurther(by: seconds / handSeconds)
    }

    mutating func goOnSurprising(for seconds: Double, hand: LawnSpot?) -> Event? {
        keepCompany(with: hand)
        // Busy with its own, it minds nothing he does.
        isPulledAhead = false
        surpriseProgress = min(1, surpriseProgress + seconds / Pace.surprise)
        return surpriseProgress >= 1 ? .surprised(surprise) : nil
    }

    mutating func goOff(for seconds: Double) -> Event? {
        bringFurther(by: seconds / Pace.goingOff)
        guard isDone else { return nil }
        enter(.holdingOutHand)
        return .heldOutHand
    }

    /// The child goes on only with his hand beside it, and nothing he does can move it: pulled, its hand slips out.
    mutating func keepCompany(with hand: LawnSpot?) {
        let wasTogether = isTogether
        guard let hand else {
            isTogether = false
            isPulledAhead = false
            return
        }
        isTogether = hand.distance(to: child) <= (wasTogether ? Reach.slipping : Reach.beside)
        if isTogether {
            isPulledAhead = false
        } else if wasTogether {
            isPulledAhead = isAhead(hand)
        }
    }

    /// Whether `hand` is on the side the child is going to.
    func isAhead(_ hand: LawnSpot) -> Bool {
        guard case .walk(let walk) = step else { return false }
        let path = path(of: walk)
        let next = path[leg(of: path).index + 1]
        return (hand.x - child.x) * (next.x - child.x) + (hand.y - child.y) * (next.y - child.y) > 0
    }

    /// On the blanket the child goes nowhere by itself.
    var asideSpot: LawnSpot { way == .blanket ? route.secondStop : route.aside }

    func path(of walk: Walk) -> [LawnSpot] {
        switch walk {
        case .toFirstFind: [route.start, route.turn, route.firstStop]
        case .toSecondFind: [route.firstStop, route.secondStop]
        case .toBench: [asideSpot, PlainsRoute.bench]
        }
    }

    func spot(on path: [LawnSpot]) -> LawnSpot {
        let leg = leg(of: path)
        return path[leg.index].towards(path[leg.index + 1], by: leg.part)
    }

    /// Which stretch of `path` the child is on, and how far along it.
    func leg(of path: [LawnSpot]) -> (index: Int, part: Double) {
        let lengths = zip(path, path.dropFirst()).map { $0.distance(to: $1) }
        var gone = progress * lengths.reduce(0, +)
        for (index, length) in lengths.enumerated().dropLast() {
            if gone < length { return (index, gone / length) }
            gone -= length
        }
        let last = lengths.count - 1
        return (last, min(1, gone / lengths[last]))
    }
}
