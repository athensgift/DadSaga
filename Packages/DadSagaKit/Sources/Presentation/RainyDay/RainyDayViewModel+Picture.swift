import CoreGraphics
import Domain

/// What the picture keeps of the day so far, and the rules don't.
struct RainTrail {
    /// How long the child holds its feet back, in seconds.
    static let keepingFeet = 1.6
    /// How long the goat shakes itself.
    static let shaking = 1.8

    /// The last "no", which melts as it goes.
    var refusal: RainRefusal?
    var refusing = 0.0
    var refusedAt: CGPoint?
    /// Seconds left.
    var keepsFeet = 0.0

    // The yard.
    var child = LawnSpot(x: 0.42, y: 0.02)
    /// Where they are drawn.
    var shown = LawnSpot(x: 0.42, y: 0.02)
    /// Where they hopped from.
    var from = LawnSpot(x: 0.42, y: 0.02)
    var isInTheAir = false
    /// The splashes seen so far.
    var splashes = 0
    var steps = 0.0
    var isWalking = false
    var prints: [LawnSpot] = []
    /// The puddle they are in.
    var inside: Int?
    /// Seconds since the water reached the goat.
    var goatWet: Double?
    var hasGoatSplashed = false
}

// MARK: - What the picture shows

extension RainyDayViewModel {
    private enum Yard {
        /// The part of a splash that is the hop.
        static let hop = 0.42
        /// How fast they walk, in widths a second, and how far it is between two prints and between two steps.
        static let speed = 0.5
        static let print = 0.075
        static let step = 0.05
        static let mostPrints = 36
        /// With Reduce Motion, how far apart two pictures of them are: one has faded in before the next.
        static let stride = 0.24
        /// The part of the goat's turn when it lands.
        static let goatLands = 0.4
    }

    var drawn: RainPicture {
        switch day.step {
        case .yard, .goatsPuddle: .yard(yard)
        default: .porch(porch)
        }
    }

    /// What goes on by itself in these `seconds`, after the rules have moved.
    func follow(for seconds: Double) {
        remember(refusedAt: shownFinger)
        if day.refusing == 0 { trail.refusing = max(0, trail.refusing - seconds * 3) }
        trail.keepsFeet = max(0, trail.keepsFeet - seconds)
        if let wet = trail.goatWet { trail.goatWet = wet + seconds }
        hop()
        if !movesInSteps || (!trail.isInTheAir && (day.splashing < 1 || trail.shown.distance(to: trail.child) > Yard.stride)) {
            trail.shown = trail.child
        }
        if hands.point == nil || !hands.hasMoved || trail.isInTheAir { trail.isWalking = false }
        if day.step == .goatsPuddle, day.progress >= Yard.goatLands, !trail.hasGoatSplashed {
            trail.hasGoatSplashed = true
            thrown = RainThrow(id: (thrown?.id ?? 0) + 1, strength: 4)
            thud()
        }
    }

    /// The costume stays while it melts: the rules have the next one ready by then.
    func remember(refusedAt point: CGPoint?) {
        guard day.refusing > 0 else { return }
        if day.refusing >= 0.4 || trail.refusing == 0 { trail.refusal = day.refusal }
        trail.refusing = day.refusing
        trail.refusedAt = point
    }

    // MARK: The porch

    private var porch: RainPorch {
        RainPorch(
            things: things, child: child, boots: Array(day.chosen.prefix(day.bootsOn)), hasBucket: day.hasBucket, coat: day.coat,
            goat: day.goat
        )
    }

    private var things: [RainPorch.Placed] {
        if day.step == .porch { return [.init(thing: .piece(.rainHat), place: .home(order: 0))] }
        var things = pieces.map { RainPorch.Placed(thing: .piece($0), place: place($0)) }
        if day.step == .puttingOn {
            things += day.chosen.indices.dropFirst(day.bootsOn).map { index in
                let isNext = index == day.bootsOn
                let place: RainPorch.Place = if isNext, hands.hasBoot, let finger = shownFinger { .finger(finger) } else {
                    .hand(index == 0 ? .left : .right)
                }
                return .init(thing: .boot(day.chosen[index], isFirst: index == 0), place: place)
            }
            if day.answer != .oneOfEach, let other = day.pairs.first(where: { $0 != day.favourite }) {
                things.append(.init(thing: .piece(.boots(other)), place: .home(order: order(of: .boots(other)))))
            }
        }
        return things
    }

    private func place(_ piece: RainPiece) -> RainPorch.Place {
        if hands.piece == piece, hands.hasMoved, let finger = shownFinger { return .finger(finger) }
        if day.onHisArm == piece { return .arm }
        if let hand = RainHand.allCases.first(where: { day.offered[$0] == piece }) { return .hand(hand) }
        // After the two noes the goat has it.
        if piece == .woollyHat, day.step == .bucket || day.step == .goingOut { return .goat }
        return .home(order: order(of: piece))
    }

    private var child: RainPorch.Child {
        if trail.refusing > 0, let refusal = trail.refusal { return .refusing(refusal, trail.refusing, from: trail.refusedAt) }
        if trail.keepsFeet > 0, !day.isDeciding { return .keepingFeet }
        switch day.step {
        case .boots where day.isDeciding:
            let hand = RainHand.allCases.first { day.offered[$0] == .boots(day.favourite) } ?? .left
            return .choosing(day.answer, hand: hand, day.progress)
        case .hats where day.isDeciding: return .refusingHats(day.hatRefusals, day.progress)
        case .boots, .hats: return day.isAnswering ? .looking : .waiting
        case .puttingOn: return day.bootsOn < 2 ? .holdingOutFoot : .waiting
        case .bucket: return day.hasBucket ? .waiting : .wantingBucket
        case .goingOut: return .leaving(day.progress)
        case .yard, .goatsPuddle: return .waiting
        case .porch: return .wrapped
        }
    }

    // MARK: The yard

    private var yard: RainStamping {
        RainStamping(
            puddles: day.puddles.indices.map { index in
                let puddle = day.puddles[index]
                // The water goes when they land in it, not when they jump.
                let coming = trail.isInTheAir && index == day.lastPuddle ? day.strength : 0
                let fill = Double(puddle.water + coming) / Double(puddle.size.rawValue)
                return .init(place: puddle.place, size: puddle.size, fill: fill)
            },
            child: trail.shown, pair: pair, prints: trail.prints, goat: goat, boots: day.chosen, coat: day.coat
        )
    }

    private var pair: RainStamping.Pair {
        if trail.isInTheAir { return .hopping(min(1, day.splashing / Yard.hop)) }
        if day.splashing < 1 { return .splashing((day.splashing - Yard.hop) / (1 - Yard.hop), strength: day.strength) }
        if trail.isWalking { return .walking(trail.steps) }
        let held = hands.counting ?? (hands.point != nil && !hands.hasMoved ? hands.held : 0)
        return held > 0.2 && !day.areAllEmpty ? .bending(min(1, held / (Touch.count * 2))) : .standing
    }

    private var goat: RainStamping.Goat {
        if day.step == .goatsPuddle, day.progress > 0 { return .goingIn(day.progress) }
        if let wet = trail.goatWet, wet < RainTrail.shaking { return .wet(wet / RainTrail.shaking) }
        if day.areAllEmpty { return .eyeingPuddle }
        return trail.goatWet == nil ? .watching : .wet(1)
    }

    /// Into the puddle the rules chose, side by side.
    private func hop() {
        if day.splashes != trail.splashes {
            trail.splashes = day.splashes
            trail.from = trail.child
            trail.isInTheAir = true
        }
        guard trail.isInTheAir, let puddle = day.lastPuddle else { return }
        let place = day.puddles[puddle].place, part = min(1, day.splashing / Yard.hop)
        trail.child = between(trail.from, place, part)
        guard part >= 1 else { return }
        trail.isInTheAir = false
        trail.inside = puddle
        thrown = RainThrow(id: (thrown?.id ?? 0) + 1, strength: day.strength)
        thud()
        // The second one reaches the goat, and so does every big one after it.
        if day.splashes == 2 || (day.splashes > 2 && day.strength == 3) { trail.goatWet = 0 }
    }

    /// They stamp after his finger, and through whatever puddle is on the way.
    func walk(to goal: LawnSpot, for seconds: Double) {
        guard day.splashing >= 1 else { return }
        let left = trail.child.distance(to: goal), going = min(left, Yard.speed * seconds)
        trail.isWalking = left > 0.015
        guard trail.isWalking else { return }
        trail.child = between(trail.child, goal, going / left)
        trail.steps += going / Yard.step
        if trail.prints.last.map({ $0.distance(to: trail.child) >= Yard.print }) ?? true {
            trail.prints = trail.prints.suffix(Yard.mostPrints - 1) + [trail.child]
        }
        let inside = day.puddles.firstIndex { $0.holds(trail.child) }
        if inside != trail.inside {
            trail.inside = inside
            if let inside, day.puddles[inside].water > 0 { day.splash(at: day.puddles[inside].place, by: .walking) }
        }
    }

    private func between(_ one: LawnSpot, _ other: LawnSpot, _ part: Double) -> LawnSpot {
        LawnSpot(x: one.x + (other.x - one.x) * part, y: one.y + (other.y - one.y) * part)
    }
}

private extension Puddle {
    /// Whether a place is in it, as it is drawn: wide, and flat on the ground.
    func holds(_ spot: LawnSpot) -> Bool {
        let half = switch size {
        case .small: 0.09
        case .middle: 0.12
        case .big: 0.16
        }
        let across = (spot.x - place.x) / half, deep = (spot.y - place.y) / (half * 0.7)
        return across * across + deep * deep < 1
    }
}
