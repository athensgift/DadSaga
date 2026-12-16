import CoreGraphics
import Domain

// MARK: - What is drawn

extension HarbourEveningViewModel {
    /// The part of lifting the teddy out in which the harness opens.
    static let opening = 0.25
    /// The part of lowering it in, by the button, after which it is let go.
    private static let lettingGo = 0.8
    /// Degrees the teddy leans once it sits.
    private static let lean = 14.0

    func draw() {
        let now = drawn
        if picture != now { picture = now }
    }

    private var drawn: HarbourPicture {
        switch evening.stage {
        case .crate where evening.isDone: .crate(pulled: 1, lid: min(1, hands.pictureSeconds / 0.7))
        case .crate: .crate(pulled: evening.progress, lid: 0)
        case .choosing: .waiting
        case .rehearsing(.seat): seat
        case .rehearsing(.cot): cot
        case .rehearsing(.lamp): lamp
        // No note before his first.
        case .rehearsing(.song) where evening.current == .verse && evening.progress == 0: .waiting
        case .rehearsing(.song): .singing(gullJoins: evening.current != .verse || evening.isDone)
        case .sea: .sea
        }
    }

    // MARK: The seat

    private var seat: HarbourPicture {
        let progress = evening.progress
        switch evening.current {
        case .lower where evening.isDone:
            return .seat(.teddy(lean: Self.lean), closed: 0, carried: nil)
        case .lower:
            return .seat(evening.hasGullInSeat ? .gull : .nobody, closed: 0, carried: lowering)
        case .straighten:
            return .seat(.teddy(lean: Self.lean * (1 - progress)), closed: 0, carried: nil)
        case .buckle:
            return .seat(.teddy(lean: 0), closed: progress, carried: nil)
        case .liftOut where !hands.isOutOfSeat:
            return .seat(.teddy(lean: 0), closed: 1 - min(1, progress / Self.opening), carried: nil)
        default:
            // Out, or out already and still in his hand.
            return .seat(.nobody, closed: 0, carried: .finger(holding))
        }
    }

    private var lowering: HarbourPicture.Hold {
        let progress = evening.progress
        if hands.hasLetGo || progress >= Self.lettingGo { return .seat }
        return .finger(hands.finger?.place
            ?? way(from: hands.lastHeld ?? places.overTheSeat, to: places.atTheSeat, share: progress / Self.lettingGo))
    }

    /// Where a hand is that holds the teddy over the seat: 0 as it sits there, 1 all the way up.
    func over(seatBy share: Double) -> CGPoint { way(from: places.atTheSeat, to: places.overTheSeat, share: share) }

    func way(from start: CGPoint, to end: CGPoint, share: Double) -> CGPoint {
        CGPoint(x: start.x + (end.x - start.x) * share, y: start.y + (end.y - start.y) * share)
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
        return hands.leftAt[gift].map { .finger($0) } ?? .cot
    }

    /// It comes up by itself, looks in for a while, and goes down as it is turned down.
    private var peek: Double {
        min(1, hands.pictureSeconds / 0.8) * min(1, (1 - evening.progress) / 0.7)
    }

    private var lamp: HarbourPicture {
        let next: HarbourHelper? = if case .call(let helper) = evening.current, !evening.isDone { helper } else { nil }
        return .lamp(HarbourPicture.Light(answered: hands.answered, next: next, share: next == nil ? 0 : evening.progress))
    }
}
