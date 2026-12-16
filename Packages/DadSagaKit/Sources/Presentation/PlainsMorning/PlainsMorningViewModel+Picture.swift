import CoreGraphics
import Domain

/// What the picture keeps of the morning: the way so far, and what moves by itself.
struct PlainsTrail {
    /// Where the child is drawn. With Reduce Motion it goes from place to place, behind the rules.
    var child: LawnSpot
    var heading: Double
    var dew = PlainsPicture.Dew()
    var sit = PlainsPicture.Sit.looking
    /// What the child goes round, from when it sets off.
    var around: LawnSpot?
    /// Seconds the hedgehog has been on its way; below 0, before it comes.
    var hedgehog: Double?
    var seconds = 0.0
    /// It has begun to turn, and he has felt it.
    var isTurning = false
    /// Seconds of walking, for the small steps in his finger.
    var walked = 0.0

    init(_ route: PlainsRoute) {
        child = route.start
        heading = route.turn.x < route.start.x ? -1 : 1
    }
}

// MARK: - What is drawn

extension PlainsMorningViewModel {
    private enum Pace {
        static let hedgehog = 6.0
        /// On the bench, before it comes.
        static let quiet = 1.0
        /// Between two of the child's small steps, in his finger.
        static let step = 0.45
        /// How quickly the child turns where it goes, of the turn in a second.
        static let turning = 7.0
    }

    /// In lawn widths.
    private enum Length {
        /// Between two marks in the dew.
        static let mark = 0.015
        /// Between two of the child's places, with Reduce Motion: his finger still reaches it.
        static let place = 0.16
    }

    var drawn: PlainsPicture {
        PlainsPicture(
            act: shownAct, way: morning.way, start: morning.route.start, child: trail.child,
            // A hand that has nothing to do here until he touches again isn't there: the child waits for it.
            hand: isWaitingForTouch ? nil : hand,
            heading: trail.heading, dew: trail.dew,
            hedgehog: trail.hedgehog.flatMap { $0 >= 0 ? $0 / Pace.hedgehog : nil }
        )
    }

    private var isWaitingForTouch: Bool {
        switch morning.step {
        case .find, .holdingOutHand, .lift: hands.finger != nil && morning.isOldTouch
        case .grass, .choosing, .walk, .goingOff, .bench: false
        }
    }

    private var shownAct: PlainsPicture.Act {
        let progress = morning.progress
        return switch morning.step {
        case .grass: .grass(progress)
        case .choosing: .grass(1)
        case .walk where morning.isSitting: .sitting(trail.sit)
        case .walk where morning.isSurprising: surprise
        case .walk: .walking(isTogether: isTogether || hands.isHolding, moves: isTogether && !morning.isDone)
        case .find(let find): .playing(find, progress)
        case .goingOff: .goingOff(progress)
        case .holdingOutHand: .holdingOutHand(taken: progress)
        case .lift: .lift(progress)
        case .bench: .bench
        }
    }

    private var surprise: PlainsPicture.Act {
        let progress = morning.surpriseProgress
        return switch morning.surprise {
        case .onceRound: .onceRound(progress, around: around)
        case .drum: .drum(progress)
        case .lookBack: .lookingBack
        }
    }

    private var around: LawnSpot { trail.around ?? places.roundAbout(trail.child, hand) }

    /// Also once they have arrived: the child still holds on.
    private var isTogether: Bool { morning.isTogether || morning.isDone || hands.goal != nil }

    // MARK: As time passes

    /// Brings along what the picture keeps, after `seconds` in which the morning went on from `before`.
    func follow(since before: PlainsMorning, seconds: Double) {
        trail.seconds += seconds
        changeSides(seconds: seconds)
        if !movesInSteps || isAtNextPlace { moveChild(seconds: seconds) }
        if morning.isSurprising, morning.surprise == .onceRound, trail.around == nil {
            trail.around = places.roundAbout(trail.child, hand)
            if movesInSteps { for part in 1...24 { loop(Double(part) / 24) } }
        }
        wear()
        if let passed = trail.hedgehog { trail.hedgehog = passed < Pace.hedgehog ? passed + seconds : nil }
        feel(since: before, seconds: seconds)
    }

    /// A step began: what his hand left in the one before is over, and the child is where it starts.
    func stepBegan() {
        hands.goal = nil
        hands.left = nil
        hands.isHolding = false
        moveChild(seconds: 0)
        switch morning.step {
        // Behind them at the second find, and in front of them on the bench.
        case .find(morning.finds[1]): trail.hedgehog = 0
        // The small hand slips out of his.
        case .goingOff: tap()
        case .bench:
            trail.hedgehog = -Pace.quiet
            tap()
        default: break
        }
    }

    private func moveChild(seconds: Double) {
        let last = trail.child
        trail.child = morning.child
        guard let turn = towards(trail.child, from: last) else { return }
        // It looks, tugs a little, and goes there.
        if turn * trail.heading < 0, abs(turn) > 0.3, morning.isTogether, !trail.isTurning { tap() }
        trail.isTurning = abs(turn - trail.heading) > 0.5
        trail.heading += (turn - trail.heading) * (movesInSteps ? 1 : min(1, seconds * Pace.turning))
    }

    private var isAtNextPlace: Bool {
        guard case .walk = morning.step else { return false }
        return morning.isDone || morning.child.distance(to: trail.child) >= Length.place
    }

    /// Which way that is, from -1 (left) to 1 (right); `nil` where it goes nowhere.
    private func towards(_ next: LawnSpot, from last: LawnSpot) -> Double? {
        // On the blanket it goes nowhere alone, and leans out to where it would have gone.
        if morning.step == .goingOff, morning.way == .blanket {
            return morning.route.aside.x < morning.route.secondStop.x ? -1 : 1
        }
        let length = last.distance(to: next)
        return length > 0.0001 ? (next.x - last.x) / length : nil
    }

    // MARK: The dew

    private func wear() {
        switch morning.step {
        case .grass: brush()
        case .walk where morning.isSurprising:
            if morning.surprise == .onceRound, !movesInSteps { loop(morning.surpriseProgress) }
        case .walk, .goingOff:
            guard isFar(trail.child, from: trail.dew.child.last) else { return }
            trail.dew.child.append(trail.child)
            if isTogether, let hand, morning.step != .goingOff { trail.dew.hand.append(line(of: hand)) }
        case .choosing, .find, .holdingOutHand, .lift, .bench: break
        }
    }

    private func brush() {
        guard let hand, hands.finger != nil || hands.goal != nil else {
            if trail.dew.brushed.last?.isEmpty == false { trail.dew.brushed.append([]) }
            return
        }
        if trail.dew.brushed.isEmpty { trail.dew.brushed = [[]] }
        let touch = trail.dew.brushed.count - 1
        if isFar(hand, from: trail.dew.brushed[touch].last) { trail.dew.brushed[touch].append(hand) }
    }

    private func loop(_ part: Double) {
        trail.dew.child.append(places.onceRound(around, trail.child, part))
    }

    /// His line goes beside the child's, wherever his finger is.
    private func line(of hand: LawnSpot) -> LawnSpot {
        let child = trail.child, side = hand.x < child.x ? -1.0 : 1
        return LawnSpot(
            x: child.x + side * max(0.08, abs(hand.x - child.x)), y: child.y + min(0.06, max(-0.06, hand.y - child.y))
        )
    }

    private func isFar(_ spot: LawnSpot, from last: LawnSpot?) -> Bool {
        last.map { spot.distance(to: $0) >= Length.mark } ?? true
    }

    // MARK: In his finger

    private func feel(since before: PlainsMorning, seconds: Double) {
        guard morning.step == before.step else { return }
        func passes(_ places: [Double], _ part: KeyPath<PlainsMorning, Double> = \.progress) -> Bool {
            places.contains { before[keyPath: part] < $0 && morning[keyPath: part] >= $0 }
        }
        switch morning.step {
        case .walk where morning.isSurprising || before.isSurprising:
            let isDrum = morning.surprise == .drum
            if isDrum, passes([0.33, 0.66, 1], \.surpriseProgress) { tap() }
            if morning.surprise == .onceRound { step(seconds) }
        case .walk where morning.progress > before.progress: step(seconds)
        // It turns up; it is given, taken back and given again; its hand is in his.
        case .grass where passes([0.3]): tap()
        case .find(.stick) where passes([0.2, 0.6, 0.92]): tap()
        case .holdingOutHand where morning.isDone && !before.isDone: tap()
        default: break
        }
    }

    private func step(_ seconds: Double) {
        let steps = Int(trail.walked / Pace.step)
        trail.walked += seconds
        if Int(trail.walked / Pace.step) > steps { tap() }
    }
}
