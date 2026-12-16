import CoreGraphics
import SwiftUI

/// The blade of grass he holds as a bridge: up from the grass, down to it again, and on to his fingers. The ant gets off
/// where it touches the ground, so it never comes to anybody's skin (ADR-0140 §2).
struct PlainsBridge {
    /// Where his fingers hold it.
    let held: CGPoint
    /// Towards its far end: -1 left, 1 right.
    let direction: Double
    let scale: Double

    private var near: CGPoint { held.moved(x: direction * 34 * scale, y: 10 * scale) }
    private var far: CGPoint { held.moved(x: direction * 144 * scale, y: 10 * scale) }
    /// The middle of the arch's curve.
    private var top: CGPoint { held.moved(x: direction * 89 * scale, y: -30 * scale) }

    var path: Path {
        Path { path in
            path.move(to: far)
            path.addQuadCurve(to: near, control: top)
            path.addQuadCurve(to: held, control: near.moved(x: -direction * 15 * scale, y: 6 * scale))
        }
    }

    /// `part` of the way over, from its far end to where it meets the grass again, and how steep it is there.
    func place(_ part: Double) -> (point: CGPoint, tilt: Double) {
        let rest = 1 - part
        let point = CGPoint(
            x: rest * rest * far.x + 2 * rest * part * top.x + part * part * near.x,
            y: rest * rest * far.y + 2 * rest * part * top.y + part * part * near.y
        )
        let across = rest * (top.x - far.x) + part * (near.x - top.x), down = rest * (top.y - far.y) + part * (near.y - top.y)
        // From pointing down to pointing along.
        let turn = ArtRotation.fromDown(across: abs(across), down: down) + 90
        return (point.moved(y: -2 * scale), across < 0 ? -turn : turn)
    }
}
