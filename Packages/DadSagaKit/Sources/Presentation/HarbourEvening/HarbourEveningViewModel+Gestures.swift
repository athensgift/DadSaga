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
    /// How far a button has asked the act to come, from 0 to 1; `nil` once it is there. A place and not a length: many small
    /// lengths add up to a little less than the whole, and three presses then left the act just short of done.
    var goal: Double?
    /// Seconds of the stroke, or of the finger resting at the sea, for the notes and the heartbeat.
    var gestureSeconds = 0.0
    /// Seconds of what the picture shows on its own: the crate's lid, the teddy that looks into the cot.
    var pictureSeconds = 0.0

    /// He let go of the teddy over the seat, and it sits down.
    var hasLetGo = false
    /// It sits in the seat.
    var isSeated = false
    /// The harness is open again, and the teddy in his hand.
    var isOutOfSeat = false
    /// Where he left the teddy hanging as he took his finger away.
    var lastHeld: CGPoint?
    /// Arm's lengths of the rope that are in.
    var hauled = 0
    /// Where he left a gift half way out of the cot.
    var leftAt: [HarbourGift: CGPoint] = [:]
    var taken: Set<HarbourGift> = []
    var answered: [HarbourHelper] = []
}

// MARK: - His gestures

/// One finger, on the picture (ADR-0137 §2): it pulls, carries, strokes, slides or rests. None is needed: every act also has
/// a button. Where he lets go, things stay (ADR-0138 §1).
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
        /// How near its seat, over it or to a side, the teddy let go finds it.
        static let seat = CGSize(width: 90, height: 50)
    }

    /// Degrees a stroke counts for, across the whole picture.
    private static let strokeDegrees = 40.0
    private static let noteSeconds = 0.5
    /// Of an act, each second, when a button does it.
    private static let buttonPace = 1.4

    /// The finger is here on the picture, in the stage's units.
    public func touch(at place: CGPoint) {
        isHere()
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
        default: break
        }
        // At once under his finger, not with the next tick.
        draw()
    }

    private func touchBegan(at place: CGPoint) {
        hands.meter.lift()
        hands.gestureSeconds = 0
        hands.hasLetGo = false
        hands.goal = nil
        let act = evening.isDone ? nil : evening.current
        var finger = HarbourHands.Finger(start: place, place: place)
        if case .take = act, let gift = nearestGift(to: place) {
            evening.reach(for: gift)
            let lies = spot(now: gift)
            finger.gift = (gift, CGVector(dx: lies.x - place.x, dy: lies.y - place.y))
        }
        if act == .liftOut { openHarness() }
        finger.held = holding
        hands.finger = finger
        draw()
    }

    public func touchEnded() {
        hands.isSpent = false
        guard let finger = hands.finger else { return }
        hands.finger = nil
        hands.meter.lift()
        // What he holds stays where he left it.
        switch evening.current {
        case .lower where evening.isDone: break
        case .lower where isAtTheSeat(finger.place): hands.hasLetGo = true
        case .lower: hands.lastHeld = finger.place
        case .liftOut: hands.lastHeld = lifted(by: finger)
        case .take where isOut(finger): evening.move(by: 1)
        case .take: if let gift = finger.gift { hands.leftAt[gift.gift] = finger.place + gift.grip }
        default: break
        }
    }

    private func isAtTheSeat(_ place: CGPoint) -> Bool {
        abs(place.x - places.atTheSeat.x) < Way.seat.width && place.y > places.atTheSeat.y - Way.seat.height
    }

    /// The button does what his finger would.
    public func act() {
        isHere()
        hands.goal = switch evening.isDone ? nil : evening.current {
        case .pull, .verse, .chorus: min(1, max(hands.goal ?? 0, evening.progress) + 1 / 3)
        case nil: nil
        default: 1
        }
    }

    /// The teddy he let go has sat down. Reduce Motion may say it twice.
    public func teddySatDown() {
        guard evening.current == .lower, !evening.isDone, !hands.isSeated else { return }
        hands.isSeated = true
        taps += 1
    }

    /// What his hands do in these `seconds` for what he is doing now.
    func handle(seconds: Double) -> Handling {
        hands.pictureSeconds += seconds
        carryOn(seconds: seconds)
        let handling: Handling = if let finger = hands.finger {
            hands.meter.read(RockingSample(tilt: finger.travelled / places.width * Self.strokeDegrees), seconds: seconds)
        } else {
            hands.meter.rest(seconds: seconds)
        }
        switch evening.isDone ? nil : evening.current {
        case .verse, .chorus:
            // The meter stays quick for a while after a quick hand has gone.
            guard hands.finger != nil else { return .still }
            if handling == .gentle { sing(seconds: seconds) }
            return handling
        case .straighten: return handling
        case nil:
            if evening.stage == .sea { holdClose(seconds: seconds) }
            return .still
        case .press: return hands.finger == nil ? .still : .gentle
        case .pull, .take, .call, .lower, .buckle, .liftOut, .turnDown:
            if handling == .abrupt { return .abrupt }
            return hands.finger == nil ? .still : .gentle
        }
    }

    /// What a button of his, or the teddy he let go, brings further.
    private func carryOn(seconds: Double) {
        if let goal = hands.goal {
            evening.move(by: min(goal - evening.progress, seconds * Self.buttonPace))
            // A teddy that waits until it is calm is still on its way there.
            if evening.progress >= goal { hands.goal = nil }
        }
        // Also after too quick a move, when the first try counted for nothing.
        if hands.isSeated { evening.move(by: 1) }
        if evening.current == .liftOut, evening.progress >= Self.opening { openHarness() }
        if leftOut != nil { evening.move(by: 1) }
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

    /// Where his own hand has the teddy, or left it, once it is out of the seat.
    private var leftOut: CGPoint? {
        guard evening.current == .liftOut, let held = hands.finger.map(lifted) ?? hands.lastHeld else { return nil }
        return over(seatBy: 0).y - held.y > Way.out ? held : nil
    }

    private func isOut(_ finger: HarbourHands.Finger) -> Bool {
        guard let gift = finger.gift else { return false }
        let lies = cotPlace(of: gift.gift), now = finger.place + gift.grip
        let across = now.x - lies.x, down = now.y - lies.y
        return (across * across + down * down).squareRoot() > Way.gift
    }

    /// Where the hand is that holds the teddy out of the seat: his finger's, or where he left it.
    var holding: CGPoint {
        if let finger = hands.finger { return lifted(by: finger) }
        if evening.isDone { return hands.lastHeld ?? places.overTheSeat }
        // The button goes on from where he left it.
        let share = max(0, evening.progress - Self.opening) / (1 - Self.opening)
        return way(from: hands.lastHeld ?? over(seatBy: 0), to: places.overTheSeat, share: share)
    }

    /// It goes as far as his finger, wherever on the picture that began, and never lower than the seat.
    private func lifted(by finger: HarbourHands.Finger) -> CGPoint {
        CGPoint(
            x: finger.held.x + finger.place.x - finger.start.x,
            y: min(over(seatBy: 0).y, finger.held.y + finger.place.y - finger.start.y)
        )
    }

    private func cotPlace(of gift: HarbourGift) -> CGPoint { giftPlaces[gift] ?? .zero }

    private func spot(now gift: HarbourGift) -> CGPoint { hands.leftAt[gift] ?? cotPlace(of: gift) }

    private func nearestGift(to place: CGPoint) -> HarbourGift? {
        func way(_ gift: HarbourGift) -> Double {
            let lies = spot(now: gift)
            return (lies.x - place.x) * (lies.x - place.x) + (lies.y - place.y) * (lies.y - place.y)
        }
        return evening.gifts.filter { !hands.taken.contains($0) }.min { way($0) < way($1) }
    }

    /// `act` came to its end: what it left in the picture stays until the words about it have been read.
    func finish(_ act: HarbourEvening.Act) {
        switch act {
        case .take(let gift): hands.taken.insert(gift)
        case .call(let helper): hands.answered.append(helper)
        case .liftOut: hands.lastHeld = leftOut ?? places.overTheSeat
        default: break
        }
        hands.goal = nil
        hands.pictureSeconds = 0
        hands.meter.reset()
        // The teddy stays in his hand, and a stroke or a turn of the lamp goes on into what follows.
        switch act {
        case .liftOut, .call, .verse: break
        default: dropFinger()
        }
    }

    /// The next act, the choice or the sea is here.
    func takeUp() {
        hands.goal = nil
        hands.pictureSeconds = 0
        hands.hasLetGo = false
        hands.isSeated = false
        hands.isOutOfSeat = false
        hands.lastHeld = nil
        if evening.current == nil { hands.leftAt = [:] }
        switch evening.current {
        case .call, .chorus: break
        default: dropFinger()
        }
        hands.meter.reset()
    }

    /// What comes next is begun with a new touch.
    private func dropFinger() {
        guard hands.finger != nil else { return }
        hands.finger = nil
        hands.isSpent = true
    }
}

func + (place: CGPoint, way: CGVector) -> CGPoint { CGPoint(x: place.x + way.dx, y: place.y + way.dy) }
