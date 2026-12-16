extension ArtNode {
    /// A capsule from one joint to another, such as a forearm from the elbow to the hand.
    static func limb(
        _ part: String, from start: ArtVector, to end: ArtVector, width: Double, _ paint: ArtPaint
    ) -> ArtNode {
        let across = end.x - start.x, down = end.y - start.y
        let length = (across * across + down * down).squareRoot()
        return .shape(
            part, .capsule, width, length + width, paint, x: (start.x + end.x) / 2, y: (start.y + end.y) / 2,
            rotation: .degrees(ArtRotation.fromDown(across: across, down: down))
        )
    }
}

extension ArtRotation {
    /// How many degrees something hanging straight down turns to point along (`across`, `down`): the arctangent, within
    /// a tenth of a degree, from + − × ÷ alone (HeroArt's lint keeps the library's out, ADR-0093).
    static func fromDown(across: Double, down: Double) -> Double {
        guard across != 0 || down != 0 else { return 0 }
        // Positive degrees turn clockwise: the bottom goes left.
        let isSteep = abs(down) >= abs(across)
        let ratio = isSteep ? across / down : down / across
        let size = abs(ratio)
        let turn = 45 * ratio + ratio * (1 - size) * (14.02 + 3.79 * size)
        if isSteep { return down > 0 ? -turn : 180 - turn }
        return across > 0 ? turn - 90 : turn + 90
    }
}
