import DesignSystem

/// An arm of the dad's that reaches for something in a game (ADR-0136 §1): its upper half stays under what he wears on his
/// shoulder, as his own arm does, and its lower half is in front of all of him.
struct GameDadArm {
    enum Side: String { case left, right }

    let upper: [ArtNode]
    let lower: [ArtNode]

    /// The elbow hangs between the shoulder and the hand, unless it is given.
    init(_ dad: GameDad, _ side: Side, elbow: ArtVector? = nil, hand: ArtVector) {
        let width = dad.style.armWidth, sleeve = dad.style.sleeve(dad.skin)
        let shoulder = ArtVector(x: side == .left ? -dad.style.shoulderOffset : dad.style.shoulderOffset, y: 4)
        let bend = elbow
            ?? ArtVector(x: shoulder.x + (hand.x - shoulder.x) * 0.32, y: max(shoulder.y, hand.y) + 9)
        // The cuff stands just before the hand, across the forearm.
        let back = ArtVector(x: bend.x - hand.x, y: bend.y - hand.y)
        let length = max(1, (back.x * back.x + back.y * back.y).squareRoot())
        let cuff = ArtVector(x: hand.x + back.x / length * 6, y: hand.y + back.y / length * 6)
        upper = [.limb("upperArm.\(side.rawValue)", from: shoulder, to: bend, width: width, sleeve)]
        lower = [
            .limb("forearm.\(side.rawValue)", from: bend, to: cuff, width: width, sleeve),
            .shape("wrist.\(side.rawValue)", .capsule, width + 1, 6, .solid(dad.style.cuff), x: cuff.x, y: cuff.y,
                   rotation: .degrees(ArtRotation.fromDown(across: -back.x, down: -back.y))),
            .shape("palm.\(side.rawValue)", .circle, 10.5, 10.5, .solid(.skin(dad.skin, .base)), x: hand.x, y: hand.y)
        ]
    }
}

extension ArtNode {
    /// The dad's body with `arms` instead of its own, and whatever those carried taken away. `held` is behind his hands.
    func withArms(_ arms: [GameDadArm], holding held: [ArtNode] = []) -> ArtNode {
        var body = self
        var parts = body.children
        let own = parts.firstIndex { $0.part == "arm.left" } ?? parts.endIndex
        parts.insert(contentsOf: arms.flatMap(\.upper), at: own)
        parts.removeAll { $0.part == "arm.left" || $0.part == "arm.right" }
        body.content = .group(parts + held + arms.flatMap(\.lower))
        return body
    }
}
