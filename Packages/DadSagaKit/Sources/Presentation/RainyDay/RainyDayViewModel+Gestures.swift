import CoreGraphics
import Domain

/// His finger on the picture, in the stage's units, and the button that stands for a long press.
struct RainFinger {
    /// `nil` while it is up.
    var point: CGPoint?
    var start = CGPoint.zero
    /// Which side of the child it is on: -1 left, 1 right.
    var side = 1.0
    /// It is still down, but a button, the next step or the system ended what it was at: only a new touch counts.
    var isSpent = false
    /// It went somewhere: it isn't a tap.
    var hasMoved = false
    /// What it carries on the porch.
    var piece: RainPiece?
    var hasBoot = false
    /// How long it has been down in one place.
    var held = 0.0
    /// How far the button has counted, in the same seconds.
    var counting: Double?
}

// MARK: - His finger

/// One finger (ADR-0143 §1). On the porch it carries a piece: beside the child it is an offer, onto the child it gets a "no".
/// In the yard it taps a puddle, holds for a bigger splash, or shows them the way. None is needed: every act has a button.
extension RainyDayViewModel {
    enum Touch {
        /// How near a thing his finger takes it.
        static let grasp = 46.0
        /// How far it goes before it is no tap: on the porch, in the yard, and once it counts there.
        static let tap = 9.0
        static let yardTap = 16.0
        static let press = 34.0
        /// How long each count of "one, two, three" is.
        static let count = 0.55
        /// How far past the child's middle it must be to be on the other side.
        static let crossing = 30.0
    }

    public func touch(at point: CGPoint) {
        guard !isAway, !hands.isSpent else { return }
        isHere()
        if hands.point == nil { touchBegan(at: point) }
        // It has changed sides once it is clearly across.
        if (point.x - places.child.x) * hands.side < -Touch.crossing { hands.side = -hands.side }
        hands.point = point
        if distance(hands.start, point) > slack { hands.hasMoved = true }
        if hands.hasMoved { carry(to: point) }
        draw()
    }

    /// How far his finger may roll and still be a tap or a press.
    private var slack: Double {
        guard day.step == .yard else { return Touch.tap }
        return hands.held < Touch.count ? Touch.yardTap : Touch.press
    }

    private func touchBegan(at point: CGPoint) {
        hands = RainFinger(start: point, side: point.x < places.child.x ? -1 : 1)
        switch day.step {
        case .boots, .hats, .bucket: take(at: point)
        case .puttingOn: hands.hasBoot = day.bootsOn < 2 && distance(point, places.hand(handOfNextBoot)) < Touch.grasp * 1.3
        case .goingOut, .yard, .goatsPuddle, .porch: break
        }
    }

    private func take(at point: CGPoint) {
        let near = pieces.filter { day.canCarry($0) }
            .map { (piece: $0, distance: distance(place(of: $0), point)) }.min { $0.distance < $1.distance }
        if let near, near.distance < Touch.grasp { hands.piece = near.piece }
    }

    private func carry(to point: CGPoint) {
        if hands.hasBoot, distance(point, places.feet) < places.reach {
            hands.hasBoot = false
            putOnBoot()
        }
        guard let piece = hands.piece else { return }
        let was = day.refusing, hadBucket = day.hasBucket
        day.carry(piece, near: (places.noticed - distance(point, places.child)) / (places.noticed - places.reach))
        if day.refusing >= 1, was < 1 { tap() }
        remember(refusedAt: shownFinger)
        if day.hasBucket, !hadBucket {
            hands.piece = nil
            tap()
        } else if day.onHisArm == piece || !day.canCarry(piece) {
            // The child has hung it on his arm.
            hands.piece = nil
            day.letGo(piece, at: nil)
        }
    }

    /// He lifted his finger.
    public func touchEnded() {
        guard let point = hands.point else {
            hands.isSpent = false
            return
        }
        let finger = hands
        hands = RainFinger()
        isHere()
        if day.step == .yard {
            if !finger.hasMoved { day.splash(at: places.spot(point), strength: strength(of: finger.held)) }
        } else if day.step == .puttingOn {
            // A tap on the boot, or on the foot that waits for it.
            if !finger.hasMoved, finger.hasBoot || distance(point, places.child) < places.noticed { putOnBoot() }
        } else if let piece = finger.piece {
            if finger.hasMoved { letGo(piece, at: point) } else { tapped(piece) }
        } else if !finger.hasMoved, distance(point, places.feet) < Touch.grasp, day.touchBoots() {
            trail.keepsFeet = RainTrail.keepingFeet
            tap()
        }
        draw()
    }

    /// The system took the touch away: what he held goes back, and nothing comes of it.
    public func touchLost() {
        if hands.point != nil { endTouch() }
        hands.isSpent = false
    }

    /// What his finger is at ends here, though it may still be down: what he held goes back.
    func endTouch() {
        let isDown = hands.point != nil || hands.isSpent
        if let piece = hands.piece { day.letGo(piece, at: nil) }
        hands = RainFinger(isSpent: isDown)
        draw()
    }

    /// Anywhere but at its own place it is held out, in the nearer hand. The child wants the bucket, and takes it.
    private func letGo(_ piece: RainPiece, at point: CGPoint) {
        let isBack = distance(point, places.home(piece, order(of: piece))) < Touch.grasp
        if day.step == .bucket, !isBack { day.carry(piece, near: 1) }
        day.letGo(piece, at: isBack ? nil : point.x < places.child.x ? .left : .right)
        if day.offered.values.contains(piece) || day.hasBucket { tap() }
    }

    /// The same without a drag.
    private func tapped(_ piece: RainPiece) {
        guard !day.offered.values.contains(piece) else { return }
        day.carry(piece, near: day.step == .bucket ? 1 : 0)
        day.letGo(piece, at: .left)
        tap()
    }

    private func putOnBoot() {
        let was = day.bootsOn
        day.putOnBoot()
        if day.bootsOn != was { tap() }
    }

    // MARK: The buttons

    /// What his finger would do, in one press.
    public func act() {
        isHere()
        guard canAct else { return }
        endTouch()
        day.act()
        if day.step != .yard { tap() }
        draw()
    }

    /// One, two, three: the long press, for as long as it takes to count.
    public func bigSplash() {
        isHere()
        guard canAct, day.step == .yard, hands.counting == nil else { return }
        endTouch()
        hands.counting = 0
    }

    // MARK: In the yard

    /// `seconds` with his finger down, or with the button counting. A press ends only when he lifts it.
    func hold(for seconds: Double) {
        guard day.step == .yard else { return }
        if let counted = hands.counting {
            count(from: counted, for: seconds)
            hands.counting = counted + seconds
            if counted + seconds >= Touch.count * 2.6 {
                hands.counting = nil
                if let fullest = day.puddles.max(by: { $0.water < $1.water }) {
                    day.splash(at: fullest.place, strength: 3, by: .button)
                }
            }
        } else if let point = hands.point {
            if hands.hasMoved {
                walk(to: places.spot(point), for: seconds)
            } else {
                count(from: hands.held, for: seconds)
                hands.held += seconds
            }
        }
    }

    /// A soft tap at "two" and at "three".
    private func count(from held: Double, for seconds: Double) {
        if strength(of: held + seconds) > strength(of: held), !day.areAllEmpty { tap() }
    }

    private func strength(of held: Double) -> Int { min(3, 1 + Int(held / Touch.count)) }

    // MARK: Where things are

    /// Where his finger is shown to be: near the child's middle it stays on the side it came from.
    var shownFinger: CGPoint? {
        hands.point.map { point in
            let across = point.x - places.child.x
            return CGPoint(x: places.child.x + hands.side * max(1, across * hands.side), y: point.y)
        }
    }

    /// What lies on the porch in this step.
    var pieces: [RainPiece] {
        let hats: [RainPiece] = [.woollyHat, .rainHat]
        return (day.step == .boots ? day.pairs.map(RainPiece.boots) : []) + hats + (day.hasBucket ? [] : [.bucket])
    }

    func order(of piece: RainPiece) -> Int {
        guard case .boots(let boots) = piece else { return 0 }
        return day.pairs.firstIndex(of: boots) ?? 0
    }

    private func place(of piece: RainPiece) -> CGPoint {
        if day.onHisArm == piece { return places.arm }
        if let hand = RainHand.allCases.first(where: { day.offered[$0] == piece }) { return places.hand(hand) }
        return places.home(piece, order(of: piece))
    }

    /// One boot in each hand.
    var handOfNextBoot: RainHand { day.bootsOn == 0 ? .left : .right }

    func distance(_ one: CGPoint, _ other: CGPoint) -> Double {
        ((one.x - other.x) * (one.x - other.x) + (one.y - other.y) * (one.y - other.y)).squareRoot()
    }
}
