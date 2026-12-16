import CoreGraphics
import DesignSystem

/// The three finds: where the stick, the ant and the shadow of his hand are.
extension PlainsPlay {
    // MARK: The stick

    /// Given, wanted back, given again: 0 in its hand, 1 in his palm.
    static func stickGiven(_ part: Double) -> Double {
        let keys: [(at: Double, given: Double)] = [(0, 0), (0.2, 1), (0.42, 1), (0.6, 0), (0.74, 0), (0.92, 1), (1, 1)]
        for (key, next) in zip(keys, keys.dropFirst()) where part <= next.at {
            let way = max(0, (part - key.at) / (next.at - key.at))
            return key.given + (next.given - key.given) * way * way * (3 - 2 * way)
        }
        return 1
    }

    static let offered = ArtVector(x: 30, y: -15)

    func giveStick(_ part: Double, _ pose: inout PlainsChildArt.Pose) {
        guard part < 1 else { return }
        let given = Self.stickGiven(part)
        // It lets go over his palm, and its hand goes back for the stick or to its lap.
        let wants = part < 0.2 || part > 0.42
        let hand = wants ? Self.offered : ArtVector(x: 20, y: -13)
        if side < 0 { pose.left = ArtVector(x: -hand.x, y: hand.y) } else { pose.right = hand }
        pose.look = ArtVector(x: side * (0.4 + 0.4 * given), y: 0.5)
        pose.isLaughing = part > 0.42 && part < 0.74
    }

    var stick: (point: CGPoint, degrees: Double)? {
        guard case .stick(let part) = moment.act, part < 1 else { return nil }
        let given = Self.stickGiven(part)
        let its = point(ArtVector(x: side * (Self.offered.x + 13), y: Self.offered.y + 1)), his = palmPoint
        return (
            CGPoint(x: its.x + (his.x - its.x) * given, y: its.y + (his.y - its.y) * given - 26 * given * (1 - given)),
            side * (10 - 22 * given)
        )
    }

    /// The hollow of his open palm, beside the child.
    var palmPoint: CGPoint { childPoint.moved(x: side * 88 * depth, y: -6 * depth) }

    // MARK: The ant

    var bridge: PlainsBridge {
        // In front of its feet, wherever his hand is: never near its skin.
        let hand = moment.hand.map { PlainsLawn.point(of: $0) } ?? childPoint.moved(x: side * 84 * depth)
        let across = max(70 * depth, abs(hand.x - childPoint.x))
        let end = CGPoint(x: childPoint.x + side * across, y: max(childPoint.y + 44 * depth, hand.y))
        return PlainsBridge(held: end, direction: -side, scale: depth)
    }

    var ant: Ant? {
        guard case .ant(let part) = moment.act else { return nil }
        let bridge = bridge
        // From the far end towards his hand, and off into the grass before his fingers.
        let place = bridge.place(min(1, max(0, part)))
        return Ant(
            bridge: bridge, point: place.point, tilt: place.tilt, goesRight: side > 0,
            stride: part * 22
        )
    }

    // MARK: The shadow

    /// The sun is low on the left.
    var shadow: Hand? {
        guard case .shadow = moment.act, let hand = moment.hand else { return nil }
        let ground = PlainsLawn.point(of: hand), scale = handScale(at: hand)
        return Hand(
            shape: .open, point: ground.moved(x: 66 * scale, y: -4 * scale), scale: scale, isLeft: side < 0, degrees: 30
        )
    }
}
