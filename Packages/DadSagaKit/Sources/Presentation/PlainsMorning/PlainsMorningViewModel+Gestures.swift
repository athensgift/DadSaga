import CoreGraphics
import Domain

/// His finger on the picture, in the stage's units, and the button that stands for it.
struct PlainsHands {
    /// `nil` while it is up.
    var finger: CGPoint?
    /// It was there when he pressed a button: it does nothing more until he lifts it.
    var isSpent = false
    /// Which side of the child his hand is on: -1 left, 1 right.
    var side = 1.0
    /// How far over there it is, from -1 to 1: it goes across in a moment, not at once.
    var lean = 1.0
    /// How far a button has asked the step to come, from 0 to 1; `nil` once it is there (ADR-0141 §4).
    var goal: Double?
    /// Where his hand was left in this step.
    var left: LawnSpot?
    /// A button left it there: the child still holds on, until his next press.
    var isHolding = false
}

// MARK: - His hand

/// One finger, on the picture (ADR-0140 §2): it is the hand the child holds. None is needed: every act also has a button.
/// Lifted, his hand stays where it was.
extension PlainsMorningViewModel {
    /// In lawn widths.
    private enum Beside {
        /// His hand lies at least so far from the middle of the child: there is room for it, and for a line of its own.
        static let least = 0.1
        /// How far past the child his finger has to be for its other hand to take it.
        static let crossing = 0.03
        /// Seconds for that.
        static let secondsAcross = 0.25
    }

    /// The finger is here on the picture, in the stage's units.
    public func touch(at point: CGPoint) {
        isHere()
        guard !hands.isSpent else { return }
        if hands.finger == nil {
            hands.goal = nil
            hands.isHolding = false
            take(side: across(to: point) < 0 ? -1 : 1)
        }
        hands.finger = point
        draw()
    }

    public func touchEnded() {
        hands.isSpent = false
        guard hands.finger != nil else { return }
        hands.left = hand
        hands.finger = nil
        // At once: he may be back before the next tick.
        morning.liftFinger()
    }

    /// The button does what his finger would, at its pace: a walk or a find a third at each press, the rest at once.
    public func act() {
        isHere()
        guard canAct else { return }
        hands.isSpent = hands.isSpent || hands.finger != nil
        hands.finger = nil
        // Where it lay, or where there is more room.
        if hands.left == nil { take(side: trail.child.x > 0.5 ? -1 : 1) }
        hands.goal = switch morning.step {
        case .walk, .find: min(1, max(hands.goal ?? 0, morning.progress) + 1 / 3)
        default: 1
        }
    }

    /// What his hand does in these `seconds`, and what the child does by itself.
    func play(seconds: Double) -> PlainsMorning.Event? {
        if let goal = hands.goal {
            morning.move(by: min(goal - morning.progress, seconds / max(0.1, morning.handSeconds)))
            if morning.progress >= goal { letGoOfButton() }
        }
        return morning.advance(seconds: seconds, hand: handForRules)
    }

    private func letGoOfButton() {
        hands.left = hand
        hands.goal = nil
        hands.isHolding = true
    }

    /// With no hand there yet, it comes to that side at once.
    private func take(side: Double) {
        hands.side = side
        if hands.left == nil || movesInSteps { hands.lean = side }
    }

    /// Where his hand is on the lawn, for the picture: his finger's, or where a button has it, or where he left it.
    var hand: LawnSpot? {
        if let finger = hands.finger { return spot(under: finger) }
        if hands.goal != nil { return handOfButton }
        return hands.left
    }

    /// The same for the rules, as far from where they have the child as he sees it: with Reduce Motion the picture is behind.
    private var handForRules: LawnSpot? {
        guard let finger = hands.finger else { return nil }
        let hand = spot(under: finger), seen = trail.child, child = morning.child
        return LawnSpot(x: hand.x + child.x - seen.x, y: hand.y + child.y - seen.y)
    }

    /// A finger on the child or next to it, as high as any of it, is a hand beside it.
    private func spot(under finger: CGPoint) -> LawnSpot {
        let child = trail.child
        switch morning.step {
        case .grass, .choosing, .bench: return places.spot(finger)
        case .walk, .find, .goingOff, .holdingOutHand, .lift: break
        }
        guard let beside = places.beside(child, finger) else { return places.spot(finger) }
        return LawnSpot(x: child.x + hands.lean * max(Beside.least, abs(beside.x - child.x)), y: child.y)
    }

    /// How far to the right of the child his finger is, where it looks to be.
    private func across(to finger: CGPoint) -> Double {
        (places.beside(trail.child, finger) ?? places.spot(finger)).x - trail.child.x
    }

    /// His finger went over to the child's other side.
    func changeSides(seconds: Double) {
        if let finger = hands.finger, across(to: finger) * hands.side < -Beside.crossing { hands.side = -hands.side }
        let way = movesInSteps ? 2 : 2 * seconds / Beside.secondsAcross
        hands.lean += min(way, max(-way, hands.side - hands.lean))
    }

    /// To and fro over the grass, and for the shadow; else beside the child.
    private var handOfButton: LawnSpot {
        let child = trail.child, wave = movesInSteps ? 0 : sin(trail.seconds * 5)
        return switch morning.step {
        case .grass: LawnSpot(x: child.x + 0.2 * wave, y: 0.12)
        case .find(.shadow): LawnSpot(x: child.x + hands.side * (0.2 + 0.06 * wave), y: child.y - 0.04)
        default: LawnSpot(x: child.x + hands.lean * Beside.least, y: child.y)
        }
    }
}
