import CoreGraphics
import DesignSystem
import Foundation

/// Who has which hand where, at one moment on the lawn: what `PlainsScene` draws. Places are in the stage's canvas.
struct PlainsPlay {
    /// The figures' units in the canvas, at the front of the lawn.
    static let unit = 1.85
    /// The mouth of his pocket, in the corner away from the small shoes or the big ones.
    var pocket: CGPoint { CGPoint(x: isPocketLeft ? GameStage.width - 352 : 352, y: 268) }
    var isPocketLeft: Bool { moment.start.x > 0.5 }

    struct Hand {
        let shape: PlainsHandArt.Shape
        let point: CGPoint
        let scale: Double
        let isLeft: Bool
        let degrees: Double
        /// Under his fingers.
        var held: ArtNode?
    }

    struct Splash {
        let point: CGPoint
        let progress: Double
    }

    struct Ant {
        let bridge: PlainsBridge
        let point: CGPoint
        let tilt: Double
        let goesRight: Bool
        let stride: Double
    }

    let cast: PlainsCast
    let moment: PlainsMoment
    let time: TimeInterval?

    // MARK: The child

    var child: PlainsLawn.Spot {
        guard case .onceRound(let part, let middle) = moment.act else { return moment.child }
        return PlainsLawn.onceRound(middle, from: moment.child, progress: part)
    }

    /// His hand holds it, or goes with it. With no finger there is no hand.
    var isTogether: Bool {
        guard case .walking(isTogether: true, _) = moment.act else { return false }
        return moment.hand != nil
    }

    var childPoint: CGPoint { PlainsLawn.point(of: child).moved(x: leaningOut * 34 * depth) }

    /// At the blanket's edge, its palms on the grass beside it: -1 to 1. Back in the middle before the blanket moves.
    var leaningOut: Double {
        guard moment.way == .blanket else { return 0 }
        let side = moment.heading < 0 ? -1.0 : 1
        return switch moment.act {
        case .goingOff(let part): side * min(1, max(0, part))
        case .holdingOutHand(let taken): side * (1 - min(1, max(0, taken)))
        default: 0
        }
    }
    var depth: Double { PlainsLawn.scale(at: child.y) }
    var childScale: Double { Self.unit * depth }

    /// How near the middle of the child his hand is while it goes over to the other side, in lawn widths.
    private static let crossing = 0.1

    /// On which side of the child his hand is: -1 or 1, and between them only while it goes over to the other. Without one,
    /// where the lawn has more room. Once round, of where it set off: his hand stays the same one while the child goes past it.
    var side: Double {
        guard let hand = moment.hand else { return moment.child.x > 0.5 ? -1 : 1 }
        let across = (hand.x - moment.child.x) / Self.crossing
        // Only as they walk, with nothing in their hands: the stick never passes in front of its face.
        guard case .walking = moment.act else { return across < 0 ? -1 : 1 }
        return min(1, max(-1, across))
    }

    var sitsOnBlanket: Bool {
        if case .grass = moment.act { return true }
        return moment.way == .blanket
    }

    /// Blades over its feet, but none over a blanket, which lies on the grass.
    var hasGrassInFront: Bool {
        guard !sitsOnBlanket else { return false }
        let start = PlainsLawn.point(of: moment.start)
        return abs(childPoint.x - start.x) > 130 || childPoint.y < start.y - 50
    }

    /// In front of his hand and its arm, when it comes round them.
    var childIsInFront: Bool {
        guard case .onceRound(_, let middle) = moment.act else { return false }
        return child.y < (moment.hand ?? middle).y
    }

    /// Towards his hand, or up at him without one.
    var lookAtHim: ArtVector {
        guard let hand = moment.hand else { return ArtVector(x: 0, y: 0.1) }
        return look(at: PlainsLawn.point(of: hand))
    }

    func look(at point: CGPoint) -> ArtVector {
        ArtVector(
            x: min(1, max(-1, (point.x - childPoint.x) / (60 * depth))),
            y: min(1, max(-0.6, (point.y - childPoint.y + 40 * depth) / (70 * depth)))
        )
    }

    /// How many steps it has made.
    var stride: Double { time.map { $0 * 3.4 } ?? 0.5 }
    var beat: Double { time.map { GameMotion.wave($0 * 1.1) } ?? -1 }

    func stance(moves: Bool) -> PlainsChildArt.Stance {
        switch moment.way {
        case .allFours: .allFours(stride: moves ? stride : nil)
        case .twoFeet: .standing(stride: moves ? stride : nil)
        case .blanket, nil: .sitting
        }
    }

    var lean: Double { moment.way == .blanket ? 8 * moment.heading : 0 }

    /// A point of its own drawing in the canvas.
    func point(_ local: ArtVector) -> CGPoint {
        let scale = childScale * PlainsChildArt.scale(cast)
        return childPoint.moved(x: local.x * scale, y: local.y * scale)
    }

    // MARK: At the bench

    var atBench: PlainsBenchArt.Moment {
        guard case .lift(let part) = moment.act else {
            // Its eyes still follow his finger in the grass.
            let look = moment.hand.map { hand -> ArtVector in
                let point = PlainsLawn.point(of: hand)
                return ArtVector(x: min(1, max(-1, (point.x - 215) / 120)), y: 0.8)
            }
            return .sitting(look: look ?? ArtVector(x: -0.3, y: 0))
        }
        return part > 0 ? .lifting(part) : .waiting
    }
}
