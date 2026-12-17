import DesignSystem

/// The child of the Kingdom of Why's night (ADR-0144 §5): its own head, hair and glasses, on a body in its pyjama top, sitting
/// against its pillow. The middle of its seat is at zero, in the units of the preschooler's own drawing.
enum WhyChildArt {
    /// What is taken from the child's own drawing. `hairBehind` is there only for the hair that has it.
    static let reliedOnHead = ["head", "hair", "face"]

    private static let stage = ChildAvatar.Stage.preschooler
    private static let size = ChildFigureArt.Proportions(stage)
    static let head = ArtVector(x: 0, y: -size.torso.height - size.headRadius + 5)
    static let shoulder = ArtVector(x: size.torso.width / 2 - 1, y: -size.torso.height + 7)
    private static let sleeve = ArtPaint.solid(.clothes(stage, .shade))
    /// How far the cuff's end is from the middle of the hand, which is 5 to its edge.
    private static let wrist = 5.0
    private static let clothes = ArtPaint.gradient(.clothes(stage, .base), .clothes(stage, .shade))

    /// `look` goes from -1 to 1, across and down. `isReaching`: its right arm is drawn apart, over the table.
    static func child(_ cast: WhyCast, look: ArtVector, isReaching: Bool, idle: HeroPose = .rest) -> ArtNode {
        let head = headParts(cast, look: look, idle: idle)
        let arms = isReaching ? [arm("left", side: -1, cast)] : [arm("left", side: -1, cast), arm("right", side: 1, cast)]
        return .group(
            "child",
            head.filter { $0.part == "hairBehind" } + [torso] + arms.flatMap(\.self) + head.filter { $0.part != "hairBehind" }
        )
    }

    /// The arm that reaches the table, from the shoulder at zero to `hand`: bent at the elbow, thinner to the wrist, and its
    /// cuff on the hand however far that is.
    static func reaching(_ cast: WhyCast, to hand: ArtVector) -> ArtNode {
        let far = max(1, (hand.x * hand.x + hand.y * hand.y).squareRoot())
        let elbow = ArtVector(x: hand.x * 0.48, y: hand.y * 0.48 + 4 + far * 0.12)
        let fore = ArtVector(x: hand.x - elbow.x, y: hand.y - elbow.y)
        let long = max(1, (fore.x * fore.x + fore.y * fore.y).squareRoot())
        func before(_ distance: Double) -> ArtVector {
            let part = max(0, 1 - distance / long)
            return ArtVector(x: elbow.x + fore.x * part, y: elbow.y + fore.y * part)
        }
        let skin = ArtPaint.solid(.skin(cast.childSkin, .base))
        return .group("arm", [
            .limb("sleeve.upper", from: .zero, to: elbow, width: 9.5, sleeve),
            .limb("sleeve.lower", from: elbow, to: before(wrist), width: 7.5, sleeve),
            .limb("cuff", from: before(wrist + 1.5), to: before(wrist), width: 8.6, clothes),
            .shape("hand", .circle, 10, 10, skin, x: hand.x, y: hand.y),
            .shape("thumb", .capsule, 3.6, 7, skin, x: hand.x - 1, y: hand.y - 4.5, rotation: .degrees(28))
        ])
    }

    private static var torso: ArtNode {
        .group("torso", [
            .shape("body", .roundedRectangle(cornerRadius: 11), size.torso.width, size.torso.height, clothes),
            .shape("collar.left", .capsule, 11, 4.5, .solid(.ink(.highlight, 0.85)), x: -5, y: -11, rotation: .degrees(28)),
            .shape("collar.right", .capsule, 11, 4.5, .solid(.ink(.highlight, 0.85)), x: 5, y: -11, rotation: .degrees(-28)),
            .shape("button.top", .circle, 2.8, 2.8, .solid(.ink(.highlight, 0.85)), y: -3),
            .shape("button.bottom", .circle, 2.8, 2.8, .solid(.ink(.highlight, 0.85)), y: 5)
        ], y: -size.torso.height / 2)
    }

    /// Down to its lap, over the blanket's edge.
    private static func arm(_ name: String, side: Double, _ cast: WhyCast) -> [ArtNode] {
        let from = ArtVector(x: side * shoulder.x, y: shoulder.y), hand = ArtVector(x: side * 12, y: -4)
        return [
            .limb("sleeve.\(name)", from: from, to: ArtVector(x: side * 17, y: -8), width: 8.5, sleeve),
            .shape("hand.\(name)", .circle, 9, 9, .solid(.skin(cast.childSkin, .base)), x: hand.x, y: hand.y)
        ]
    }

    private static func headParts(_ cast: WhyCast, look: ArtVector, idle: HeroPose) -> [ArtNode] {
        let figure = ChildFigureArt.figure(
            stage: stage, gender: cast.childGender, skin: cast.childSkin, traits: .smile, features: cast.childFeatures,
            pose: idle, isCheering: false
        )
        let child = figure.children.first { $0.part == "child" }?.children ?? []
        return child.filter { $0.part == "hairBehind" || reliedOnHead.contains($0.part) }.map { part in
            var part = part.placed(part.part, x: head.x, y: head.y)
            guard part.part == "face" else { return part }
            // A little narrower as it turns, so that it stays on the round head.
            let across = min(1, max(-1, look.x)), down = min(1, max(-1, look.y))
            part.scale = ArtScale(x: 1 - 0.16 * abs(across), y: 1)
            part.offset = ArtVector(x: head.x + 5 * across, y: head.y + 3.5 * down)
            return part
        }
    }
}
