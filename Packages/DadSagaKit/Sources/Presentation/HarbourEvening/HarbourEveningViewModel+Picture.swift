import CoreGraphics
import Domain

// MARK: - What is drawn

extension HarbourEveningViewModel {
    /// The part of lifting the teddy out in which the harness opens.
    static let opening = 0.25
    /// The part of lowering it in after which it is let go by itself.
    private static let lettingGo = 0.8
    /// Degrees the teddy leans once it sits.
    private static let lean = 14.0

    func draw() {
        let now = drawn
        if picture != now { picture = now }
    }

    private var drawn: HarbourPicture {
        switch evening.stage {
        case .crate where evening.current == nil: .crate(pulled: 1, lid: min(1, hands.pictureSeconds / 0.7))
        case .crate: .crate(pulled: evening.progress, lid: 0)
        case .choosing: .waiting
        case .rehearsing(.seat): seat
        case .rehearsing(.cot): cot
        case .rehearsing(.lamp): lamp
        // In the pause after it, the last note is still in the air.
        case .rehearsing(.song): .singing(gullJoins: evening.current != .verse)
        // His eyes are shut while the lines have the teddy in his arms; the closing ones ask him something.
        case .sea: .sea(isHoldingClose: true)
        case .ended: .sea(isHoldingClose: false)
        }
    }

    // MARK: The seat

    private var seat: HarbourPicture {
        let progress = evening.progress
        switch evening.current {
        case .lower:
            return .seat(evening.hasGullInSeat ? .gull : .nobody, closed: 0, carried: lowering)
        case .straighten:
            return .seat(.teddy(lean: Self.lean * (1 - progress)), closed: 0, carried: nil)
        case .buckle:
            return .seat(.teddy(lean: 0), closed: progress, carried: nil)
        case .liftOut where !hands.isOutOfSeat:
            return .seat(.teddy(lean: 0), closed: 1 - min(1, progress / Self.opening), carried: nil)
        case .liftOut:
            let raised = max(0, progress - Self.opening) / (1 - Self.opening)
            return .seat(.nobody, closed: 0, carried: .finger(hands.finger?.place ?? over(seatBy: raised)))
        default:
            // Out, and still in his hand.
            let held = hands.finger?.place ?? hands.lastHeld ?? places.overTheSeat
            return .seat(.nobody, closed: 0, carried: .finger(held))
        }
    }

    private var lowering: HarbourPicture.Hold {
        let progress = evening.progress
        if hands.hasLetGo || progress >= Self.lettingGo { return .seat }
        return .finger(hands.finger?.place ?? over(seatBy: 1 - progress / Self.lettingGo))
    }

    /// Where a hand is that holds the teddy over the seat: 0 as it sits there, 1 all the way up.
    private func over(seatBy share: Double) -> CGPoint {
        let high = places.overTheSeat
        let low = places.seat.y + 10
        return CGPoint(x: high.x, y: low + (high.y - low) * share)
    }

    // MARK: The cot

    private var cot: HarbourPicture {
        let gifts = evening.gifts.map { gift in
            HarbourPicture.Gift(gift: gift, spot: spot(of: gift))
        }
        return switch evening.current {
        case .press: .cot(gifts, press: min(1, evening.progress * 4), peek: 0)
        case .turnDown: .cot(gifts, press: nil, peek: peek)
        default: .cot(gifts, press: nil, peek: 0)
        }
    }

    private func spot(of gift: HarbourGift) -> HarbourPicture.Spot {
        if hands.taken.contains(gift) { return .loft }
        if let finger = hands.finger, let held = finger.gift, held.gift == gift { return .finger(finger.place + held.grip) }
        return .cot
    }

    /// It comes up by itself, looks in for a while, and goes down as it is turned down.
    private var peek: Double {
        min(1, hands.pictureSeconds / 0.8) * min(1, (1 - evening.progress) / 0.7)
    }

    private var lamp: HarbourPicture {
        let next: HarbourHelper? = if case .call(let helper) = evening.current { helper } else { nil }
        return .lamp(HarbourPicture.Light(answered: hands.answered, next: next, share: evening.progress))
    }
}
