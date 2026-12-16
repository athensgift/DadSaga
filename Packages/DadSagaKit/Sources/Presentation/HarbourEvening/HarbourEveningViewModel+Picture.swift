import CoreGraphics
import Domain
import HeroArt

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

    private var drawn: HarbourStage.Picture {
        switch evening.stage {
        case .crate:
            evening.current == nil
                ? .crate(pulled: 1, lid: min(1, hands.pictureSeconds / 0.7)) : .crate(pulled: evening.progress, lid: 0)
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

    private var seat: HarbourStage.Picture {
        let progress = evening.progress
        switch evening.current {
        case .lower:
            return .seat(evening.hasGullInSeat ? .gull : .nobody, closed: 0, carried: lowering)
        case .straighten:
            return .seat(.teddy(lean: Self.lean * (1 - progress)), closed: 0)
        case .buckle:
            return .seat(.teddy(lean: 0), closed: progress)
        case .liftOut where !hands.isOutOfSeat:
            return .seat(.teddy(lean: 0), closed: 1 - min(1, progress / Self.opening))
        case .liftOut:
            let up = max(0, progress - Self.opening) / (1 - Self.opening)
            return .seat(.nobody, closed: 0, carried: .finger(hands.finger?.place ?? Self.over(seatBy: up)))
        default:
            // Out, and still in his hand.
            let held = hands.finger?.place ?? hands.lastHeld ?? HarbourStage.overTheSeat
            return .seat(.nobody, closed: 0, carried: .finger(held))
        }
    }

    private var lowering: HarbourStage.Hold {
        let progress = evening.progress
        if hands.hasLetGo || progress >= Self.lettingGo { return .seat }
        return .finger(hands.finger?.place ?? Self.over(seatBy: 1 - progress / Self.lettingGo))
    }

    /// Where a hand is that holds the teddy over the seat: 0 as it sits there, 1 all the way up.
    private static func over(seatBy up: Double) -> CGPoint {
        let high = HarbourStage.overTheSeat
        let low = HarbourStage.seat.y + 10
        return CGPoint(x: high.x, y: low + (high.y - low) * up)
    }

    // MARK: The cot

    private var cot: HarbourStage.Picture {
        let gifts = evening.gifts.map { gift in
            HarbourStage.PlacedGift(HarbourStage.Gift(gift), spot(of: gift))
        }
        return switch evening.current {
        case .press: .cot(gifts, press: min(1, evening.progress * 4), peek: 0)
        case .turnDown: .cot(gifts, press: nil, peek: peek)
        default: .cot(gifts, press: nil, peek: 0)
        }
    }

    private func spot(of gift: HarbourGift) -> HarbourStage.GiftSpot {
        if hands.taken.contains(gift) { return .loft }
        if let finger = hands.finger, let held = finger.gift, held.gift == gift { return .finger(finger.place + held.grip) }
        return .cot
    }

    /// It comes up by itself, looks in for a while, and goes down as it is turned down.
    private var peek: Double {
        min(1, hands.pictureSeconds / 0.8) * min(1, (1 - evening.progress) / 0.7)
    }

    // MARK: The lamp

    /// From the boat that answered last to the next one.
    private var lamp: HarbourStage.Picture {
        let from = hands.answered.last.map { HarbourBoat($0).beam } ?? 0
        let to = if case .call(let helper) = evening.current { HarbourBoat(helper).beam } else { from }
        return .lamp(
            beam: from + (to - from) * evening.progress, answered: Set(hands.answered.map { HarbourBoat($0) })
        )
    }
}

// MARK: - The same things, drawn

extension HarbourStage.Gift {
    init(_ gift: HarbourGift) {
        self = switch gift {
        case .pillow: .pillow
        case .duvet: .duvet
        case .bumper: .bumper
        case .nest: .nest
        case .wedge: .wedge
        case .rabbit: .rabbit
        case .whale: .whale
        }
    }
}

private extension HarbourBoat {
    init(_ helper: HarbourHelper) {
        self = switch helper {
        case .food: .food
        case .roughHours: .roughHours
        case .knowsBabies: .knowsBabies
        }
    }
}
