import CoreGraphics
import Domain

/// His finger on the picture, and what came of it. Places and lengths are in the stage's units.
struct HarbourHands {
    struct Finger {
        let start: CGPoint
        var place: CGPoint
        /// How long a way it has made, in any direction.
        var travelled = 0.0
        /// The gift it took hold of, and from the finger to the gift's middle.
        var gift: (gift: HarbourGift, grip: CGVector)?
        /// Where the hand with the teddy was as this touch began: it goes on from there.
        var held = CGPoint.zero
    }

    /// `nil` while it is up.
    var finger: Finger?
    /// It finished something and hasn't left the picture: what comes next is begun with a new touch.
    var isSpent = false
    var meter = RockingMeter()
    /// What a button asked for and hasn't been done yet, as a part of the act.
    var owed = 0.0
    /// Seconds of the stroke, or of the finger resting at the sea, for the notes and the heartbeat.
    var gestureSeconds = 0.0
    /// Seconds of what the picture shows on its own: the crate's lid, the teddy that looks into the cot.
    var pictureSeconds = 0.0

    /// He let go of the teddy over the seat.
    var hasLetGo = false
    /// It sits in the seat.
    var isSeated = false
    /// The harness is open again, and the teddy in his hand.
    var isOutOfSeat = false
    /// Where the hand is that holds the teddy once it is out.
    var lastHeld: CGPoint?
    /// Arm's lengths of the rope that are in.
    var hauled = 0
    var taken: Set<HarbourGift> = []
    var answered: [HarbourHelper] = []

    /// He is doing something: time doesn't wait for the words.
    var isBusy: Bool { finger != nil || owed > 0 || hasLetGo }
}

// MARK: - His gestures

/// One finger, on the picture (ADR-0137 §2): it pulls, carries, strokes, slides or rests. None is needed: every act also has
/// a button, and goes on by itself.
extension HarbourEveningViewModel {
    /// Lengths of the finger's way for a whole act, in the stage's units.
    private enum Way {
        static let rope = 640.0
        static let straps = 110.0
        static let backDown = 110.0
        static let beam = 120.0
        /// How far from its place a gift is out of the cot.
        static let gift = 48.0
        /// How far up the teddy is out of the seat.
        static let out = 45.0
    }

    /// Degrees a stroke counts for, across the whole picture.
    private static let strokeDegrees = 40.0
    private static let noteSeconds = 0.5
    /// Of an act, each second, when a button does it.
    private static let buttonPace = 1.4

    /// The finger is here on the picture, in the stage's units.
    public func touch(at place: CGPoint) {
        guard !hands.isSpent else { return }
        guard var finger = hands.finger else { return touchBegan(at: place) }
        let across = place.x - finger.place.x, down = place.y - finger.place.y
        finger.travelled += (across * across + down * down).squareRoot()
        finger.place = place
        hands.finger = finger
        switch evening.current {
        // Towards him, whichever way he pulls.
        case .pull: evening.move(by: (max(0, -across) + max(0, down)) / Way.rope)
        case .buckle: evening.move(by: max(0, down) / Way.straps)
        case .turnDown: evening.move(by: max(0, down) / Way.backDown)
        case .call: evening.move(by: max(0, across) / Way.beam)
        case .liftOut where isOut(finger): evening.move(by: 1)
        default: break
        }
        // At once under his finger, not with the next tick.
        draw()
    }

    private func touchBegan(at place: CGPoint) {
        hands.meter.lift()
        hands.gestureSeconds = 0
        hands.hasLetGo = false
        hands.owed = 0
        var finger = HarbourHands.Finger(start: place, place: place)
        if case .take = evening.current, let gift = nearestGift(to: place) {
            evening.reach(for: gift)
            let lies = lies(gift)
            finger.gift = (gift, CGVector(dx: lies.x - place.x, dy: lies.y - place.y))
        }
        if evening.current == .liftOut { openHarness() }
        finger.held = holding
        hands.finger = finger
        draw()
    }

    public func touchEnded() {
        hands.isSpent = false
        guard let finger = hands.finger else { return }
        hands.finger = nil
        hands.meter.lift()
        // Out and still in his hand: it stays where he left it.
        if hands.lastHeld != nil { hands.lastHeld = lifted(by: finger) }
        switch evening.current {
        // Wherever he lets go, it finds its seat.
        case .lower: hands.hasLetGo = true
        case .take where isOut(finger): evening.move(by: 1)
        default: break
        }
    }

    /// The button does what his finger would.
    public func act() {
        hands.owed = switch evening.current {
        case .pull, .verse, .chorus: min(1, hands.owed + 1 / 3)
        case nil: 0
        default: 1
        }
    }

    /// The teddy he let go has sat down. Reduce Motion may say it twice.
    public func teddySatDown() {
        guard evening.current == .lower, !hands.isSeated else { return }
        hands.isSeated = true
        taps += 1
    }

    /// What his hands do in these `seconds` for what he is doing now.
    func handle(seconds: Double) -> Handling {
        hands.pictureSeconds += seconds
        moveByItself(seconds: seconds)
        let handling: Handling = if let finger = hands.finger {
            hands.meter.read(RockingSample(tilt: finger.travelled / places.width * Self.strokeDegrees), seconds: seconds)
        } else {
            hands.meter.rest(seconds: seconds)
        }
        switch evening.current {
        case .verse, .chorus:
            if handling == .gentle { sing(seconds: seconds) }
            return handling
        case .straighten: return handling
        case nil:
            if evening.stage == .sea || evening.stage == .ended { holdClose(seconds: seconds) }
            return .still
        case .pull, .take, .press, .call, .lower, .buckle, .liftOut, .turnDown:
            if handling == .abrupt { return .abrupt }
            return hands.finger == nil ? .still : .gentle
        }
    }

    /// What a button, or the teddy itself, brings further.
    private func moveByItself(seconds: Double) {
        if hands.owed > 0 {
            let part = min(hands.owed, seconds * Self.buttonPace)
            hands.owed -= part
            evening.move(by: part)
        }
        // Also after too quick a move, when the first try counted for nothing.
        if hands.isSeated { evening.move(by: 1) }
        if evening.current == .liftOut, evening.progress >= Self.opening { openHarness() }
    }

    private func sing(seconds: Double) {
        if passes(every: Self.noteSeconds, at: 0, seconds: seconds) {
            notes += 1
            taps += 1
        }
        hands.gestureSeconds += seconds
    }

    /// Two soft taps and a pause, as a heart at rest.
    private func holdClose(seconds: Double) {
        guard hands.finger != nil else { return }
        if passes(every: 1, at: 0.1, seconds: seconds) || passes(every: 1, at: 0.35, seconds: seconds) { taps += 1 }
        hands.gestureSeconds += seconds
    }

    /// Whether the gesture reaches, in these `seconds`, the moment `at` of a beat of `length`.
    private func passes(every length: Double, at moment: Double, seconds: Double) -> Bool {
        let before = ((hands.gestureSeconds - moment) / length).rounded(.down)
        let after = ((hands.gestureSeconds + seconds - moment) / length).rounded(.down)
        return after > before
    }

    // MARK: What he holds

    private func openHarness() {
        hands.isOutOfSeat = true
        evening.move(by: Self.opening - evening.progress)
    }

    private func isOut(_ finger: HarbourHands.Finger) -> Bool {
        if let gift = finger.gift {
            let lies = lies(gift.gift), now = finger.place + gift.grip
            let across = now.x - lies.x, down = now.y - lies.y
            return (across * across + down * down).squareRoot() > Way.gift
        }
        return finger.start.y - finger.place.y > Way.out
    }

    /// Where the hand is that holds the teddy out of the seat: his finger's, or the one that lifts it by itself.
    var holding: CGPoint {
        if let finger = hands.finger { return lifted(by: finger) }
        guard evening.current == .liftOut else { return hands.lastHeld ?? places.overTheSeat }
        return over(seatBy: max(0, evening.progress - Self.opening) / (1 - Self.opening))
    }

    /// It goes as far as his finger, wherever on the picture that began, and never lower than the seat.
    private func lifted(by finger: HarbourHands.Finger) -> CGPoint {
        CGPoint(
            x: finger.held.x + finger.place.x - finger.start.x,
            y: min(over(seatBy: 0).y, finger.held.y + finger.place.y - finger.start.y)
        )
    }

    private func lies(_ gift: HarbourGift) -> CGPoint { places.gifts[gift] ?? .zero }

    private func nearestGift(to place: CGPoint) -> HarbourGift? {
        func way(_ gift: HarbourGift) -> Double {
            let lies = lies(gift)
            return (lies.x - place.x) * (lies.x - place.x) + (lies.y - place.y) * (lies.y - place.y)
        }
        return evening.gifts.filter { !hands.taken.contains($0) }.min { way($0) < way($1) }
    }

    /// Something ended, or began: what `act` left in the picture stays, and his hands are free.
    func restHands(after act: HarbourEvening.Act?) {
        switch act {
        case .take(let gift): hands.taken.insert(gift)
        case .call(let helper): hands.answered.append(helper)
        case .liftOut: hands.lastHeld = hands.finger.map(lifted) ?? places.overTheSeat
        default: break
        }
        hands.owed = 0
        hands.pictureSeconds = 0
        hands.hasLetGo = false
        hands.isSeated = false
        hands.isOutOfSeat = false
        // A stroke, a turn of the lamp and the teddy in his hand go on into what follows.
        switch (act, evening.current) {
        case (.call, .call), (.verse, .chorus), (.liftOut, nil): return
        default: break
        }
        if evening.current != nil || act == nil { hands.lastHeld = nil }
        if hands.finger != nil {
            hands.finger = nil
            hands.isSpent = true
        }
        hands.meter.reset()
    }

    /// As he goes to the sea: whatever was in his hands is put down.
    func rest() { restHands(after: nil) }
}

func + (place: CGPoint, way: CGVector) -> CGPoint { CGPoint(x: place.x + way.dx, y: place.y + way.dy) }
