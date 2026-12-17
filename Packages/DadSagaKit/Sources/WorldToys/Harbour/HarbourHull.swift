import SwiftUI

/// How a boat stands: `side` 1 from the side, 0 bow on, and what its breadth adds as it turns.
struct HarbourStand {
    let side: Double, across: Double
    /// How wide something as deep as it is broad looks, as a part of its length.
    var part: Double { side + 0.42 * across }

    init(_ facing: Double) {
        side = min(1, abs(facing))
        across = (1 - side * side).squareRoot()
    }
}

/// A boat's outline, its bow to the right, turning towards us. Bow on it is the same left and right, so it can go over
/// to its other side there with nothing to see.
struct HarbourHull {
    let wide: Double, high: Double, bow: Double, dip: Double
    var foot = 4.0
    let stand: HarbourStand

    func at(_ x: Double, _ y: Double, _ bowX: Double, _ bowY: Double) -> CGPoint {
        CGPoint(x: x * stand.side + bowX * wide * 0.42 * stand.across, y: y * stand.side + bowY * (1 - stand.side))
    }

    var outline: Path {
        Path { path in
            addRim(to: &path)
            path.addCurve(
                to: at(wide * 0.3, foot, 0.28, foot), control1: at(wide * 0.47, -high * 0.3, 0.5, -high * 0.35),
                control2: at(wide * 0.4, foot, 0.42, foot)
            )
            path.addLine(to: at(-wide * 0.36, foot, -0.28, foot))
            path.addCurve(
                to: at(-wide / 2, -high, -0.5, -high), control1: at(-wide * 0.447, foot - 1.5, -0.42, foot),
                control2: at(-wide * 0.493, -high * 0.3, -0.5, -high * 0.35)
            )
        }
    }

    var rim: Path { Path { addRim(to: &$0) } }

    private func addRim(to path: inout Path) {
        path.move(to: at(-wide / 2, -high, -0.5, -high))
        path.addQuadCurve(
            to: at(wide / 2 + 3, -high - bow, 0.5, -high), control: at(wide * 0.1, -high + dip, 0, -high - bow * 1.2)
        )
    }

    /// Its stem: at the end from the side, down the middle bow on.
    var stem: Path {
        Path { path in
            path.move(to: at(wide / 2 + 2, -high - bow, 0, -high - bow * 0.6))
            path.addQuadCurve(to: at(wide * 0.3, foot, 0, foot), control: at(wide * 0.45, -high * 0.2, 0, -high * 0.3))
        }
    }
}
