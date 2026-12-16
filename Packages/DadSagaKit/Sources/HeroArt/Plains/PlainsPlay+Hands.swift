import CoreGraphics
import DesignSystem

/// His hands, his pocket, and what lies over or under them.
extension PlainsPlay {
    // MARK: His hands

    func handScale(at spot: PlainsLawn.Spot) -> Double { 0.86 * PlainsLawn.scale(at: spot.y) }

    /// The blades part around it, when it is in the grass.
    var partedAt: PlainsLawn.Spot? {
        switch moment.act {
        case .grass(let part): part < 1 ? moment.hand : nil
        case .walking: moment.way == .twoFeet ? nil : moment.hand
        case .sitting, .onceRound, .drum, .bench: moment.hand
        default: nil
        }
    }

    var hands: [Hand] {
        switch moment.act {
        case .grass(let part): return pocketing(part: (part - 0.7) / 0.3) ?? open
        case .walking:
            guard isTogether else { return open }
            return (moment.way == .twoFeet ? [finger(childPose.stance)] : open) + slidingHand
        case .sitting, .onceRound, .drum, .bench: return open
        case .lookingBack: return moment.way == .twoFeet && moment.hand != nil ? [finger(childPose.stance)] : open
        case .stick(let part):
            return part >= 1 ? open : palm(part)
        case .ant(let part):
            guard moment.hand != nil || part > 0 && part < 1 else { return [] }
            return [arm(.pinch, at: bridge.held, scale: handScale(at: child), isLeft: side < 0)]
        case .shadow:
            guard let hand = moment.hand else { return [] }
            // Over the grass, so that its shadow lies beside it.
            let scale = handScale(at: hand)
            let tip = PlainsLawn.point(of: hand).moved(x: -10 * scale, y: -66 * scale)
            return [arm(.open, at: tip, scale: scale, isLeft: side < 0)]
        case .holdingOutHand(let taken): return taken > 0 && moment.hand != nil ? [finger(childPose.stance)] : open
        case .goingOff: return open
        case .lift: return []
        }
    }

    /// Flat on the grass where his finger is.
    var open: [Hand] {
        guard let hand = moment.hand else { return [] }
        return [arm(.open, at: PlainsLawn.point(of: hand).moved(y: -14), scale: handScale(at: hand), isLeft: side < 0)]
    }

    /// Its palm up where his finger is, and beside the child once the stick is on its way.
    func palm(_ part: Double) -> [Hand] {
        let beside = palmTip, scale = handScale(at: child)
        guard let hand = moment.hand else {
            return part > 0 ? [arm(.palm, at: beside, scale: scale, isLeft: side < 0)] : []
        }
        let way = min(1, max(0, part) / 0.12), his = PlainsLawn.point(of: hand).moved(y: -14), size = handScale(at: hand)
        let tip = CGPoint(x: his.x + (beside.x - his.x) * way, y: his.y + (beside.y - his.y) * way)
        return [arm(.palm, at: tip, scale: size + (scale - size) * way, isLeft: side < 0)]
    }

    /// Pointing up beside it, for its hand to close on.
    func finger(_ stance: PlainsChildArt.Stance) -> Hand {
        arm(.finger, at: point(heldOut(stance)).moved(y: -9 * depth), scale: handScale(at: child), isLeft: side < 0)
    }

    /// The other one, at the blanket's corner.
    var slidingHand: [Hand] {
        guard moment.way == .blanket else { return [] }
        let corner = childPoint.moved(x: -side * 62 * depth, y: 12 * depth)
        return [arm(.open, at: corner, scale: handScale(at: child) * 0.95, isLeft: side > 0)]
    }

    var palmTip: CGPoint { palmPoint.moved(x: side * 2 * depth, y: -44 * depth) }

    /// `tip` is where its first finger ends. Its arm comes from under the picture, on its own side.
    func arm(
        _ shape: PlainsHandArt.Shape, at tip: CGPoint, scale: Double, isLeft: Bool, held: ArtNode? = nil
    ) -> Hand {
        let elbow = CGPoint(x: tip.x + (isLeft ? -70 : 70) * scale, y: 480)
        return Hand(
            shape: shape, point: tip, scale: scale, isLeft: isLeft,
            degrees: ArtRotation.fromDown(across: elbow.x - tip.x, down: elbow.y - tip.y), held: held
        )
    }

    // MARK: His pocket

    /// By the shoes on his pocket's side, where the bottle top turns up.
    var grassFind: CGPoint { PlainsLawn.point(of: moment.start.moved(x: isPocketLeft ? -0.2 : 0.2, y: 0.12)) }

    var hasLap: Bool {
        switch moment.act {
        case .grass, .stick: true
        default: false
        }
    }

    /// What is in it already.
    var pocketed: ArtNode? {
        switch moment.act {
        case .grass(let part) where part >= 1: PlainsThings.bottleTop
        case .stick(let part) where part >= 1: PlainsThings.stick
        default: nil
        }
    }

    /// On its way there between his fingers; `nil` before he has picked it up and once it is in.
    func pocketing(part: Double) -> [Hand]? {
        guard part > 0, part < 1 else { return nil }
        let place = grassFind
        let way = part * part * (3 - 2 * part)
        let point = CGPoint(
            x: place.x + (pocket.x - place.x) * way,
            y: place.y + (pocket.y - 14 - place.y) * way - 60 * way * (1 - way)
        )
        return [arm(.pinch, at: point, scale: 0.86, isLeft: isPocketLeft, held: PlainsThings.bottleTop)]
    }

    // MARK: Over everything

    /// What lies on top of both their hands: the stick, its fist round his finger.
    var things: ArtNode? {
        var parts: [ArtNode] = []
        if let stick { parts.append(thing(PlainsThings.stick, at: stick.point, scale: 1.05 * depth, degrees: stick.degrees)) }
        if let fist { parts.append(fist) }
        return parts.isEmpty ? nil : .group("things", parts)
    }

    /// The bottle top, once his brushing has turned it up.
    var inTheGrass: ArtNode? {
        guard case .grass(let part) = moment.act, part > 0.3, part <= 0.7 else { return nil }
        return thing(PlainsThings.bottleTop, at: grassFind, scale: 0.95)
    }

    func thing(_ node: ArtNode, at point: CGPoint, scale: Double, degrees: Double = 0) -> ArtNode {
        .group("on.\(node.part)", [node], x: point.x, y: point.y, rotation: .degrees(degrees),
               scale: ArtScale(x: scale, y: scale))
    }

    /// Its own hand where it must be seen: closed on his finger, on the stick, or held out open.
    var fist: ArtNode? {
        let pose = childPose
        let given = side < 0 ? pose.left : pose.right
        guard let given else { return nil }
        let isOpen: Bool
        switch moment.act {
        case .walking, .lookingBack: isOpen = false
        case .holdingOutHand(let taken): isOpen = taken <= 0 || moment.hand == nil
        case .stick(let part):
            guard Self.stickGiven(part) < 0.5, part < 1 else { return nil }
            isOpen = false
        default: return nil
        }
        let scale = childScale * PlainsChildArt.scale(cast), place = point(given)
        return .group("fist", PlainsChildArt.smallHand(cast.childSkin, isOpen: isOpen, side: side), x: place.x, y: place.y,
                      scale: ArtScale(x: scale, y: scale))
    }

    /// Dew thrown up: under its palms, and by his hand in the grass.
    var splashes: [Splash] {
        switch moment.act {
        case .drum(let part):
            let way = GameMotion.cycle(min(0.999, max(0, part)) * 3)
            return [-25.0, 25].map { Splash(point: point(ArtVector(x: $0, y: -4)), progress: way) }
        case .grass(let part):
            guard part > 0, part < 0.7, let hand = moment.hand else { return [] }
            return [Splash(point: PlainsLawn.point(of: hand).moved(y: -8), progress: GameMotion.cycle(part * 9))]
        default: return []
        }
    }
}
