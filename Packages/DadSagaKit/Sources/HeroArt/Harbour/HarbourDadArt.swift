import DesignSystem

/// The dad of the Harbour's evening (ADR-0136 §1): his own drawing with a quiet face, pulling a rope or with the teddy in
/// his arms. He stands throughout, so his legs and what he wears stay his hero's.
enum HarbourDadArt {
    /// Every part of the standing dad that is replaced or looked for here, apart from his face's (`GameDadArt`).
    static let reliedOn = [["body"], ["body", "arm.left", "hand"], ["body", "arm.right", "hand"]]

    /// His feet, in the units of his body's centre: he leans about them.
    private static let feet = 57.0
    /// Where his body stands in the figure (`HeroFigureArt.figure`), and Super Dad's hover over it.
    private static func bodyHeight(_ dad: GameDad, _ pose: HeroPose) -> Double {
        12 + pose.bob + (dad.style == .hero ? pose.bob - 6 : 0)
    }

    /// With his arms at his sides and nothing in his hands: whatever he carries every day would be in the teddy's way.
    static func standing(_ dad: GameDad, pose: HeroPose = .rest) -> ArtNode {
        ["arm.left", "arm.right"].reduce(GameDadArt.quiet(dad, pose: prepared(pose, look: 1.4))) { figure, arm in
            figure.replacing(["body", arm, "hand"]) { hand in
                var hand = hand
                hand.content = .group(hand.children.filter { $0.part != "held" })
                return hand
            }
        }
    }

    // MARK: The rope

    /// Pulling it in, hand over hand: `hauled` is how many arm's lengths he has pulled, and each is one hand's turn.
    static func pulling(_ dad: GameDad, hauled: Double, pose: HeroPose = .rest) -> ArtNode {
        let hands = Hauling(hauled)
        let body = GameDadArt.quiet(dad, pose: prepared(pose, look: 1.6))
        return body.replacing(["body"]) { body in
            var body = withArms(body, [Arm(dad, .left, hand: hands.left), Arm(dad, .right, hand: hands.right)], holding: rope)
            body.rotation = .degrees(-hands.lean, y: feet)
            return body
        }
    }

    /// Through his hands and down to its coil.
    private static let rope: [ArtNode] = [
        ("edge", 2.8, ArtPaint.solid(.hair(.darkBlond))), ("fill", 1.7, .solid(.skin(.mediumLight, .base)))
    ].flatMap { name, width, paint -> [ArtNode] in
        [
            .limb("rope.\(name)", from: Hauling.tail, to: Hauling.far, width: width, paint),
            .limb("rope.tail.\(name)", from: Hauling.tail, to: ArtVector(x: -13, y: 61), width: width, paint)
        ]
    }

    /// Where the rope leaves him for the boat, from the centre of his figure.
    static func ropeEnd(_ dad: GameDad, hauled: Double, pose: HeroPose = .rest) -> ArtVector {
        // A small turn about his feet, as `pulling` gives him: radians from degrees, and the angle for its sine.
        let turn = -Hauling(hauled).lean * 0.017_453
        let far = Hauling.far
        return ArtVector(
            x: far.x - (far.y - feet) * turn, y: far.y + far.x * turn + bodyHeight(dad, pose)
        )
    }

    /// Where his hands are on the rope.
    private struct Hauling {
        static let far = ArtVector(x: 45, y: 8)
        static let tail = ArtVector(x: 0, y: 27)
        let left, right: ArtVector
        /// Degrees back from the boat, most in the middle of a pull.
        let lean: Double

        init(_ hauled: Double) {
            let turn = hauled / 2 - (hauled / 2).rounded(.down)
            // One hand comes in with the rope while the other goes back over it for more: each on its own stretch of it.
            right = Self.hand(turn, near: 0.5, far: 0.9)
            left = Self.hand(turn + 0.5 - (turn + 0.5).rounded(.down), near: 0.02, far: 0.3)
            let pull = (turn * 2 - (turn * 2).rounded(.down))
            lean = 2 + 14 * pull * (1 - pull)
        }

        private static func hand(_ turn: Double, near: Double, far: Double) -> ArtVector {
            let isPulling = turn < 0.5
            let way = isPulling ? turn * 2 : (turn - 0.5) * 2
            let eased = way * way * (3 - 2 * way)
            let place = isPulling ? far + (near - far) * eased : near + (far - near) * eased
            let lift = isPulling ? 0 : 22 * way * (1 - way)
            return ArtVector(
                x: tail.x + (Self.far.x - tail.x) * place, y: tail.y + (Self.far.y - tail.y) * place - lift
            )
        }
    }

    // MARK: The teddy

    /// With the teddy in his arms, hanging over them as `teddy` says. `isHugging`: close, with his eyes shut.
    static func holding(
        _ dad: GameDad, teddy: HarbourTeddyPose = .hanging, isHugging: Bool = false, pose: HeroPose = .rest
    ) -> ArtNode {
        let quiet = GameDadArt.quiet(dad, hasClosedEyes: isHugging, pose: prepared(pose, look: isHugging ? 0 : 1.2))
        return quiet.replacing(["body"]) { body in
            var held = HarbourTeddyArt.teddy(teddy)
            held.scale = ArtScale(x: 0.46, y: 0.46)
            held.offset = ArtVector(x: isHugging ? -9 : -12, y: isHugging ? -3 : 1)
            held.rotation = .degrees(isHugging ? 13 : 4)
            return withArms(body, [
                // One arm under its seat, the other round it.
                Arm(dad, .left, elbow: ArtVector(x: -27, y: 28), hand: ArtVector(x: 0, y: 34)),
                Arm(dad, .right, elbow: ArtVector(x: 29, y: 25),
                    hand: isHugging ? ArtVector(x: -3, y: 18) : ArtVector(x: 2, y: 23))
            ], holding: [held])
        }
    }

    // MARK: His arms

    private enum Side: String { case left, right }

    /// An arm that reaches for something: its upper half stays under what he wears on his shoulder, as his own arm does,
    /// and its lower half is in front of all of him.
    private struct Arm {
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

    /// His body with `arms` instead of its own, and whatever those carried taken away.
    private static func withArms(_ body: ArtNode, _ arms: [Arm], holding held: [ArtNode]) -> ArtNode {
        var body = body
        var parts = body.children
        let own = parts.firstIndex { $0.part == "arm.left" } ?? parts.endIndex
        parts.insert(contentsOf: arms.flatMap(\.upper), at: own)
        parts.removeAll { $0.part == "arm.left" || $0.part == "arm.right" }
        body.content = .group(parts + held + arms.flatMap(\.lower))
        return body
    }

    private static func prepared(_ pose: HeroPose, look: Double) -> HeroPose {
        var pose = pose
        pose.look = look
        pose.pump = 0
        return pose
    }
}
