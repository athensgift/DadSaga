import CoreGraphics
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
    private static let clothes = ArtPaint.gradient(.clothes(stage, .base), .clothes(stage, .shade))

    /// Watching the wall: both arms go wherever its hands are.
    static func watching(_ cast: WhyCast, pose: WhyToyChild.Pose) -> ArtNode {
        let idle = HeroPose(time: pose.time)
        let head = headParts(cast, look: ArtVector(x: pose.look.x, y: pose.look.y), idle: idle).map { part in
            part.part == "hair" ? part.replacing([]) { $0.withFringe(.hair(cast.childSkin.naturalHair.tones.hair), radius: size.headRadius) }
                : part.part == "face" ? part.replacing(["mouth"]) { mouth in
                var mouth = mouth
                mouth.content = .shape(
                    .mouth(openness: 0.2 + 0.7 * pose.joy), size: ArtSize(width: 8.5 + 2.5 * pose.joy, height: 5 + 3 * pose.joy),
                    paint: .solid(.ink(.ink, 0.85))
                )
                return mouth
            } : part
        }
        return .group("child", [.group("leaning",
            head.filter { $0.part == "hairBehind" } + [torso] + head.filter { $0.part != "hairBehind" }
                + bent("left", side: -1, to: pose.left, cast) + bent("right", side: 1, to: pose.right, cast),
            rotation: .degrees(pose.tilt)
        )])
    }

    /// An arm of one length, that bends at the elbow as its hand comes near.
    private static func bent(_ name: String, side: Double, to hand: CGPoint, _ cast: WhyCast) -> [ArtNode] {
        let from = ArtVector(x: side * shoulder.x, y: shoulder.y), upper = 14.0
        var across = hand.x - from.x, down = hand.y - from.y
        let far = max(1, (across * across + down * down).squareRoot()), reach = min(far, 2 * upper - 0.5)
        across *= reach / far
        down *= reach / far
        // Out to its own side, or down for an arm held out.
        let out = (upper * upper - reach * reach / 4).squareRoot() / reach
        let elbow = ArtVector(x: from.x + across / 2 + side * abs(down) * out, y: from.y + down / 2 + abs(across) * out)
        let end = ArtVector(x: from.x + across, y: from.y + down)
        return [
            .limb("sleeve.\(name).upper", from: from, to: elbow, width: 9, sleeve),
            .limb("sleeve.\(name).lower", from: elbow, to: end, width: 8, sleeve),
            .shape("hand.\(name)", .circle, 9.5, 9.5, .solid(.skin(cast.childSkin, .base)), x: end.x, y: end.y)
        ]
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

    /// `look` goes from -1 to 1, across and down.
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

private extension ArtNode {
    /// Whole hair to the temples, with a fringe of soft locks: no straight edge over the eyes.
    func withFringe(_ color: ArtColor, radius: Double) -> ArtNode {
        var node = self
        let side = radius * 2 + 3
        // Where each lock hangs, how wide and long it is, and how it leans.
        let locks: [(x: Double, y: Double, width: Double, height: Double, turn: Double)] = [
            (-18.2, -9, 6.5, 14, 14), (-13.2, -12, 11, 12, 24), (-5.8, -12.8, 12, 11.5, 14), (2, -13.2, 12, 11, 4),
            (9.2, -12.8, 11.5, 11, -14), (14.8, -11.4, 9.5, 12, -26), (18.2, -9, 6.5, 14, -14)
        ]
        node.content = .group([
            .shape("cap", .circle, side, side, .solid(color), clip: .rect(x: 0, y: 0, width: side, height: radius * 0.5))
        ] + locks.enumerated().map { index, lock in
            .shape("lock.\(index)", .ellipse, lock.width, lock.height, .solid(color), x: lock.x, y: lock.y, rotation: .degrees(lock.turn))
        })
        return node
    }
}
