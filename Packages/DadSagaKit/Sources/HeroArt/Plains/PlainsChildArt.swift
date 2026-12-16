import DesignSystem

/// The child of the Plains' morning (ADR-0140): the head, hair and look `ChildFigureArt` draws, on a barefoot body that
/// sits, goes on all fours or stands. Its age never says which: the dad does. The ground under it is at zero, in the units
/// of its own stage (`ChildFigureArt.Proportions`).
enum PlainsChildArt {
    /// What is taken from the child's own drawing. `hairBehind` is there only for the hair that has it.
    static let reliedOnHead = ["head", "hair", "face"]
    static let reliedOnFace = ["eye.left", "eye.right", "blush.left", "blush.right", "mouth"]

    /// What the body does.
    enum Stance: Equatable {
        case sitting
        /// `stride`: how many steps it has made; `nil` while it stays where it is.
        case allFours(stride: Double?)
        case standing(stride: Double?)
        /// In his hands, its legs hanging.
        case held

        /// One for each, whatever its stride.
        var number: Int {
            switch self {
            case .sitting: 0
            case .allFours: 1
            case .standing: 2
            case .held: 3
            }
        }
    }

    struct Pose: Equatable {
        var stance = Stance.sitting
        /// Where its hands are, from the ground under it; `nil` where its stance leaves them.
        var left: ArtVector?
        var right: ArtVector?
        /// Where it looks: -1 to 1 across, and up (-1) or down (1).
        var look = ArtVector.zero
        /// Which way it goes: -1 left, 1 right.
        var side = 1.0
        /// Degrees to one side, on the blanket.
        var lean = 0.0
        /// It laughs.
        var isLaughing = false
    }

    static func child(_ cast: PlainsCast, _ pose: Pose, idle: HeroPose = .rest) -> ArtNode {
        let size = ChildFigureArt.Proportions(cast.childStage)
        let body = Body(cast: cast, pose: pose)
        let head = headParts(cast, pose: pose, idle: idle).map { part in
            var part = part
            part.offset = ArtVector(x: part.offset.x + body.head.x, y: part.offset.y + body.head.y)
            return part
        }
        return .group(
            "child",
            head.filter { $0.part == "hairBehind" } + body.parts + head.filter { $0.part != "hairBehind" } + body.raised,
            rotation: .degrees(pose.lean),
            scale: ArtScale(x: size.scale, y: size.scale)
        )
    }

    /// How large the child is drawn, from its own units to the figures'.
    static func scale(_ cast: PlainsCast) -> Double { ChildFigureArt.Proportions(cast.childStage).scale }

    /// The middle of its chest when it sits, stands or is held, where his hands go to lift it.
    static func chest(_ cast: PlainsCast, _ stance: Stance) -> (centre: ArtVector, halfWidth: Double) {
        let body = Body(cast: cast, pose: Pose(stance: stance))
        return (ArtVector(x: 0, y: body.torsoTop + 9), body.torso.width / 2)
    }

    /// Its shoulders' height: a hand held by a grown-up stays under it.
    static func shoulder(_ cast: PlainsCast, _ stance: Stance) -> Double {
        Body(cast: cast, pose: Pose(stance: stance)).torsoTop + 5
    }

    /// One small hand by itself, closed on something or held out open, for what lies between it and the child.
    static func smallHand(_ skin: AvatarSkin, isOpen: Bool, side: Double) -> [ArtNode] {
        let base = ArtPaint.solid(.skin(skin, .base)), shade = ArtPaint.solid(.skin(skin, .shade))
        guard isOpen else {
            return [.shape("palm", .ellipse, 12, 10.5, base)] + [-2.6, 0, 2.6].enumerated().map { index, place in
                .shape("crease.\(index)", .capsule, 5, 0.9, shade, x: side * 1.5, y: place)
            }
        }
        let fingers = [(7.0, -4.2), (8.6, -1.2), (8.2, 2.0)].enumerated().map { index, tip in
            ArtNode.limb("finger.\(index)", from: .zero, to: ArtVector(x: side * tip.0, y: tip.1), width: 3, base)
        }
        return fingers + [
            .limb("thumb", from: .zero, to: ArtVector(x: side * 2.5, y: -7), width: 3, base),
            .shape("palm", .circle, 10, 10, base),
            .shape("hollow", .circle, 5, 5, shade, opacity: 0.5)
        ]
    }

    // MARK: Head

    private static func headParts(_ cast: PlainsCast, pose: Pose, idle: HeroPose) -> [ArtNode] {
        let figure = ChildFigureArt.figure(
            stage: cast.childStage, gender: cast.childGender, skin: cast.childSkin, traits: .smile,
            features: cast.childFeatures, pose: idle, isCheering: false
        )
        let child = figure.children.first { $0.part == "child" }?.children ?? []
        return child.filter { $0.part == "hairBehind" || reliedOnHead.contains($0.part) }.map { part in
            let part = part.placed(part.part)
            return part.part == "face" ? looking(part, pose) : part
        }
    }

    /// The face moved to where it looks, a little narrower, so that it stays on the round head.
    private static func looking(_ face: ArtNode, _ pose: Pose) -> ArtNode {
        var face = face
        let across = min(1, max(-1, pose.look.x)), down = min(1, max(-1, pose.look.y))
        face.scale = ArtScale(x: 1 - 0.16 * abs(across), y: 1)
        face.offset = ArtVector(x: 5 * across, y: 3.5 * down)
        guard pose.isLaughing else { return face }
        return face.replacing(["mouth"]) { mouth in
            var mouth = mouth
            mouth.content = .shape(.mouth(openness: 0.85), size: ArtSize(width: 10, height: 7), paint: .solid(.ink(.ink, 0.85)))
            return mouth
        }
    }
}

// MARK: - The body

private struct Body {
    let cast: PlainsCast
    let pose: PlainsChildArt.Pose

    private static let sides: [(name: String, side: Double)] = [("left", -1), ("right", 1)]
    private var stage: ChildAvatar.Stage { cast.childStage }
    var torso: ArtSize { ChildFigureArt.Proportions(stage).torso }
    private var radius: Double { ChildFigureArt.Proportions(stage).headRadius }
    private var clothes: ArtPaint { .gradient(.clothes(stage, .base), .clothes(stage, .shade)) }
    private var sleeve: ArtPaint { .solid(.clothes(stage, .shade)) }
    private var skin: ArtPaint { .solid(.skin(cast.childSkin, .base)) }
    private static let legHeight = 15.0

    private var torsoBottom: Double {
        switch pose.stance {
        case .sitting, .held: -7
        case .allFours: -9
        case .standing: -Self.legHeight
        }
    }

    var torsoTop: Double { torsoBottom - torso.height }

    /// The middle of the head.
    var head: ArtVector {
        if case .allFours(let stride) = pose.stance {
            return ArtVector(x: pose.side * 21, y: -42 + abs(GameMotion.wave((stride ?? 0) / 2)) * 1.6)
        }
        return ArtVector(x: 0, y: torsoTop - radius + 5 - rise)
    }

    /// Up and down with every step.
    private var rise: Double {
        guard case .standing(let stride?) = pose.stance else { return 0 }
        return abs(GameMotion.wave(stride / 2)) * 1.8
    }

    var parts: [ArtNode] {
        switch pose.stance {
        case .sitting: sittingLegs + [torsoNode] + arms(raised: false)
        case .allFours(let stride): allFours(stride)
        case .standing(let stride): standingLegs(stride) + [torsoNode] + arms(raised: false)
        case .held: hangingLegs + [torsoNode] + arms(raised: false)
        }
    }

    /// Hands it holds up beside its head, over the hair.
    var raised: [ArtNode] {
        if case .allFours = pose.stance { [] } else { arms(raised: true) }
    }

    // MARK: Torso

    private var torsoNode: ArtNode {
        var parts: [ArtNode] = [
            .shape("body", .roundedRectangle(cornerRadius: stage == .baby ? 14 : 11), torso.width, torso.height, clothes)
        ]
        // The same badge as in the child's own drawing.
        if stage == .baby {
            parts.append(ArtNode(part: "star", content: .symbol("star.fill", pointSize: 9, color: .ink(.highlight, 0.85))))
        } else {
            parts.append(.shape("bib", .roundedRectangle(cornerRadius: 3), 16, 12, sleeve, y: 5))
            parts += Self.sides.map { name, side in
                .shape("button.\(name)", .circle, 3, 3, .solid(.ink(.gold)), x: side * 6)
            }
        }
        return .group("torso", parts, y: torsoBottom - torso.height / 2 - rise)
    }

    // MARK: Legs, always with bare feet

    /// Forward and out, the soles towards us.
    private var sittingLegs: [ArtNode] {
        Self.sides.flatMap { name, side -> [ArtNode] in
            [
                .shape("leg.\(name)", .capsule, 22, 12, clothes, x: side * 12, y: -5, rotation: .degrees(side * 14)),
                foot(name, x: side * 23, y: -4, turn: side * 14)
            ]
        }
    }

    private func standingLegs(_ stride: Double?) -> [ArtNode] {
        Self.sides.flatMap { name, side -> [ArtNode] in
            let swing = stride.map { GameMotion.wave($0 / 2) * side } ?? 0
            let lift = max(0, swing) * 4
            let x = side * 7 + swing * 2.5 * pose.side
            return [
                .shape("leg.\(name)", .roundedRectangle(cornerRadius: 4), 10.5, Self.legHeight + 5, clothes, x: side * 7,
                       y: -Self.legHeight / 2 - lift - 1),
                .shape("foot.\(name)", .capsule, 13, 7, skin, x: x + pose.side * 1.5, y: -2.5 - lift)
            ]
        }
    }

    private var hangingLegs: [ArtNode] {
        Self.sides.flatMap { name, side -> [ArtNode] in
            [
                .limb("leg.\(name)", from: ArtVector(x: side * 7, y: -10), to: ArtVector(x: side * 9, y: 5), width: 11, clothes),
                .shape("foot.\(name)", .capsule, 10, 11, skin, x: side * 9.5, y: 12)
            ]
        }
    }

    private func foot(_ name: String, x: Double, y: Double, turn: Double) -> ArtNode {
        .group("foot.\(name)", [
            .shape("sole", .ellipse, 10, 12, skin)
        ] + [-3.2, 0, 3.2].enumerated().map { index, place in
            .shape("toe.\(index)", .circle, 3.4, 3.4, skin, x: place, y: -5.8 + abs(place) * 0.3)
        } + [
            .shape("arch", .ellipse, 4.5, 5, .solid(.skin(cast.childSkin, .shade)), y: 1.5)
        ], x: x, y: y, rotation: .degrees(turn))
    }

    // MARK: Arms

    private func hand(_ side: Double) -> ArtVector {
        if let given = side < 0 ? pose.left : pose.right { return given }
        return switch pose.stance {
        // In its lap.
        case .sitting: ArtVector(x: side * 10, y: -12)
        default: ArtVector(x: side * (torso.width / 2 + 5), y: torsoTop + 22 - rise)
        }
    }

    /// One arm a side, from under the chin to the hand. Those raised over the chin are drawn over the head.
    private func arms(raised: Bool) -> [ArtNode] {
        Self.sides.filter { (hand($0.side).y < torsoTop) == raised }.flatMap { name, side -> [ArtNode] in
            let shoulder = ArtVector(x: side * (torso.width / 2 - 2), y: torsoTop + 6 - rise)
            return arm(name, from: shoulder, to: hand(side))
        }
    }

    private func arm(_ name: String, from shoulder: ArtVector, to hand: ArtVector, width: Double = 8.5) -> [ArtNode] {
        // The sleeve ends at the wrist.
        let wrist = ArtVector(
            x: shoulder.x + (hand.x - shoulder.x) * 0.78, y: shoulder.y + (hand.y - shoulder.y) * 0.78
        )
        return [
            .limb("sleeve.\(name)", from: shoulder, to: wrist, width: width, sleeve),
            .shape("hand.\(name)", .circle, 9, 9, skin, x: hand.x, y: hand.y)
        ]
    }

    // MARK: On all fours

    /// From its side, the head towards us: the far arm and leg first.
    private func allFours(_ stride: Double?) -> [ArtNode] {
        let side = pose.side
        let swing = stride.map { GameMotion.wave($0 / 2) } ?? 0
        let back = torsoBottom - torso.height / 2
        func place(_ x: Double, _ y: Double) -> ArtVector { ArtVector(x: side * x, y: y) }
        func leg(_ name: String, _ swing: Double, _ shift: Double) -> [ArtNode] {
            let knee = place(-14 + shift + swing * 5, -5 - max(0, swing) * 2)
            let foot = place(-30 + shift + swing * 5, -4)
            return [
                .limb("thigh.\(name)", from: place(-15 + shift, back + 3), to: knee, width: 12, sleeve),
                .limb("shin.\(name)", from: knee, to: foot, width: 10, sleeve),
                .shape("foot.\(name)", .ellipse, 11, 8, skin, x: foot.x - side * 5, y: foot.y)
            ]
        }
        return leg("far", -swing, 4)
            + arm("far", from: place(13, back), to: place(20 + swing * 5, -3 - max(0, swing) * 3))
            + [
                .group("torso", [
                    .shape("body", .roundedRectangle(cornerRadius: 12), torso.height + 17, 25, clothes),
                    .shape("seat", .circle, 27, 27, clothes, x: -side * 9, y: -1)
                ], x: -side * 2, y: back, rotation: .degrees(-side * 5))
            ]
            + leg("near", swing, 0)
            + arm("near", from: place(9, back + 2), to: place(11 - swing * 5, -2.5 - max(0, -swing) * 3))
    }
}
