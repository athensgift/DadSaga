import DesignSystem

/// The dad on the bench, and the child he lifts up beside him (ADR-0140 §1): his own drawing with a quiet face, sitting
/// barefoot. The middle of his figure is at zero, in its own units; the child's figure has the same ones.
enum PlainsBenchArt {
    enum Moment: Equatable {
        /// The child in front of the bench with its arms up, and his hands open on either side of its chest, for as long as it
        /// takes.
        case waiting
        /// Both his hands round its chest, under its arms. From 0, on the ground, to 1, over the seat.
        case lifting(Double)
        /// Side by side, his arm round it. `look`: where the child looks, -1 to 1 across and down.
        case sitting(look: ArtVector)
    }

    /// Every part of the standing dad that is replaced here, apart from his face's (`GameDadArt`).
    static let reliedOn = [["body"], ["body", "legs"], ["body", "torso"], ["body", "arm.left"], ["body", "arm.right"]]

    /// The seat and the ground under it, from the middle of his figure.
    static let seat = 36.0
    static let ground = 65.0

    static func bench(_ cast: PlainsCast, _ moment: Moment, stands: Bool, pose: HeroPose = .rest) -> ArtNode {
        let child = child(cast, moment, stands: stands, pose: pose)
        let lean = Lean(moment, stands: stands)
        let arms = arms(cast, moment, child: child.node.offset, stance: child.stance, lean: lean)
        return .group(
            "bench",
            [body(cast.dad, upperArms: arms.upper, lean: lean, pose: pose), legs(cast.dad)]
                + arms.under + [child.node] + arms.over
        )
    }

    // MARK: The child

    /// On the seat it sits back against his side, its feet still on the wood.
    private static func seatPlace(_ dad: GameDad) -> ArtVector { ArtVector(x: dad.style.shoulderOffset + 10, y: seat) }

    private static func child(
        _ cast: PlainsCast, _ moment: Moment, stands: Bool, pose: HeroPose
    ) -> (node: ArtNode, stance: PlainsChildArt.Stance) {
        var drawn = PlainsChildArt.Pose()
        var place = ArtVector(x: 31, y: ground + 4)
        switch moment {
        case .waiting:
            drawn.stance = stands ? .standing(stride: nil) : .sitting
            drawn.look = ArtVector(x: -0.5, y: -1)
        case .lifting(let part):
            let way = min(1, max(0, part)), end = seatPlace(cast.dad)
            drawn.stance = .held
            drawn.look = ArtVector(x: -0.7, y: -0.5)
            // Up and out, clear of his face, then back against his side.
            let rise = min(1, way * 1.5)
            place = ArtVector(
                x: place.x + (end.x - place.x) * way + 52 * way * (1 - way), y: ground - 4 + (end.y - 4 - ground) * rise
            )
        case .sitting(let look):
            place = seatPlace(cast.dad)
            drawn.look = look
        }
        if moment.hasArmsUp {
            let shoulder = PlainsChildArt.shoulder(cast, drawn.stance)
            drawn.left = ArtVector(x: -29, y: shoulder - 22)
            drawn.right = ArtVector(x: 29, y: shoulder - 22)
        }
        var node = PlainsChildArt.child(cast, drawn, idle: pose)
        node.offset = place
        return (node, drawn.stance)
    }

    // MARK: His arms

    private struct Arms {
        var upper: [ArtNode] = []
        /// Behind the child.
        var under: [ArtNode] = []
        /// His hands, on it.
        var over: [ArtNode] = []
    }

    private static func arms(
        _ cast: PlainsCast, _ moment: Moment, child place: ArtVector, stance: PlainsChildArt.Stance, lean: Lean
    ) -> Arms {
        let dad = cast.dad
        let scale = PlainsChildArt.scale(cast)
        let chest = PlainsChildArt.chest(cast, stance)
        let middle = ArtVector(x: place.x, y: place.y + chest.centre.y * scale)
        let half = chest.halfWidth * scale
        var arms = Arms()
        if case .sitting = moment {
            // One hand on his own knee, the other arm behind its back with the hand on its far side.
            add("left", elbow: ArtVector(x: -31, y: 21), hand: ArtVector(x: -13, y: 33), dad, lean, to: &arms)
            add("right", elbow: ArtVector(x: middle.x + half + 6, y: middle.y - 9),
                hand: ArtVector(x: middle.x + half - 1, y: middle.y + 3), dad, lean, to: &arms)
            return arms
        }
        // Open before he takes it: a little away from its sides.
        let gap = moment == .waiting ? 5.0 : -1
        // One arm in front of him, the other behind the child and round to its far side.
        add("left", elbow: ArtVector(x: -15, y: 12 + middle.y * 0.4), hand: ArtVector(x: middle.x - half - gap, y: middle.y),
            dad, lean, to: &arms)
        add("right", elbow: ArtVector(x: middle.x + half + 12, y: middle.y - 15),
            hand: ArtVector(x: middle.x + half + gap, y: middle.y), dad, lean, to: &arms)
        return arms
    }

    /// How far he bends down to the child, about the seat.
    private struct Lean {
        let degrees, height: Double

        init(_ moment: Moment, stands: Bool) {
            // A child that sits on the grass is further down.
            let down = stands ? 1 : 1.8
            let much: Double = switch moment {
            case .sitting: 0
            case .lifting(let part): down * (1 - min(1, max(0, part)))
            case .waiting: down
            }
            degrees = 6 * much
            height = 1 - 0.07 * much
        }

        /// A point of the picture in his bent body, so that an arm that starts on it ends where it should.
        func inBody(_ point: ArtVector) -> ArtVector {
            // A small turn back: its sine and cosine from their series.
            let turn = -degrees * 0.017_453_3
            let sine = turn - turn * turn * turn / 6, cosine = 1 - turn * turn / 2
            let height = point.y - seat
            return ArtVector(x: point.x * cosine - height * sine, y: seat + (point.x * sine + height * cosine) / self.height)
        }
    }

    private static func add( // swiftlint:disable:this function_parameter_count
        _ name: String, elbow: ArtVector, hand: ArtVector, _ dad: GameDad, _ lean: Lean, to arms: inout Arms
    ) {
        let shoulder = ArtVector(x: (name == "left" ? -1 : 1) * (dad.style.shoulderOffset - 2), y: 5)
        let width = dad.style.armWidth, sleeve = dad.style.sleeve(dad.skin)
        let back = ArtVector(x: elbow.x - hand.x, y: elbow.y - hand.y)
        let length = max(1, (back.x * back.x + back.y * back.y).squareRoot())
        let cuff = ArtVector(x: hand.x + back.x / length * 6, y: hand.y + back.y / length * 6)
        arms.upper.append(.limb("upperArm.\(name)", from: shoulder, to: lean.inBody(elbow), width: width, sleeve))
        arms.under += [
            .limb("forearm.\(name)", from: elbow, to: cuff, width: width, sleeve),
            .shape("wrist.\(name)", .capsule, width + 1, 6, .solid(dad.style.cuff), x: cuff.x, y: cuff.y,
                   rotation: .degrees(ArtRotation.fromDown(across: -back.x, down: -back.y)))
        ]
        arms.over.append(
            .shape("palm.\(name)", .circle, 10.5, 10.5, .solid(.skin(dad.skin, .base)), x: hand.x, y: hand.y)
        )
    }

    // MARK: His body

    /// Without his legs, his arms and whatever those carry. Bending forward, his chest and head come down towards us.
    private static func body(_ dad: GameDad, upperArms: [ArtNode], lean: Lean, pose: HeroPose) -> ArtNode {
        var pose = pose
        pose.look = 1.5
        pose.pump = 0
        // He sits: only his breath moves him.
        pose.bob = 0
        let figure = GameDadArt.quiet(dad, pose: pose)
        var body = figure.children.first { $0.part == "body" } ?? .group("body", [])
        var parts = body.children
        let own = parts.firstIndex { $0.part == "arm.left" } ?? parts.endIndex
        parts.insert(contentsOf: upperArms, at: own)
        parts.removeAll { ["arm.left", "arm.right", "legs"].contains($0.part) }
        body.content = .group(parts)
        body.offset = .zero
        body.scale = ArtScale(x: 1, y: lean.height, pivot: ArtVector(x: 0, y: seat))
        body.rotation = .degrees(lean.degrees, y: seat)
        return body
    }

    /// Knees towards us, feet bare on the grass: the one new shape of his, in his own trousers.
    private static func legs(_ dad: GameDad) -> ArtNode {
        let trousers = ArtPaint.solid(dad.style.trousers), skin = ArtPaint.solid(.skin(dad.skin, .base))
        return .group("legs", [("left", -1.0), ("right", 1.0)].flatMap { name, side -> [ArtNode] in
            [
                .shape("foot.\(name)", .capsule, 17, 9.5, skin, x: side * 13.5, y: ground - 3),
                .shape("ankle.\(name)", .rectangle, 8, 9, skin, x: side * 12, y: ground - 9),
                .limb("shin.\(name)", from: ArtVector(x: side * 11.5, y: seat + 2),
                      to: ArtVector(x: side * 12, y: ground - 17), width: 14, trousers),
                .shape("knee.\(name)", .roundedRectangle(cornerRadius: 7.5), 17, 15, trousers, x: side * 11, y: seat),
                .shape("kneeEdge.\(name)", .ellipseArc(start: 0, end: 0.5), 14, 8,
                       .stroke(.ink(.ink, 0.18), ArtStroke(width: 1.2, cap: .round)), x: side * 11, y: seat + 3)
            ]
        })
    }
}

private extension PlainsBenchArt.Moment {
    var hasArmsUp: Bool { if case .sitting = self { false } else { true } }
}
