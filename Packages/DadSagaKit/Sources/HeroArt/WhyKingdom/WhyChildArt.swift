import CoreGraphics
import DesignSystem

/// The child of the Kingdom of Why's night (ADR-0144 §5): its own head, hair and glasses, on a body in its pyjama top, sitting
/// against its pillow. The middle of its seat is at zero, in the units of the preschooler's own drawing.
enum WhyChildArt {
    private static let stage = ChildAvatar.Stage.preschooler
    private static let size = ChildFigureArt.Proportions(stage)
    static let head = ArtVector(x: 0, y: -size.torso.height - size.headRadius + 5)
    static let shoulder = ArtVector(x: size.torso.width / 2 - 1, y: -size.torso.height + 7)
    private static let sleeve = ArtPaint.solid(.clothes(stage, .shade))
    private static let clothes = ArtPaint.gradient(.clothes(stage, .base), .clothes(stage, .shade))

    /// Watching the wall: both arms go wherever its hands are.
    static func watching(_ cast: WhyCast, pose: WhyToyChild.Pose) -> ArtNode {
        let head = headParts(cast, pose)
        return .group("child", [.group(
            "leaning",
            head.filter { $0.part == "hairBehind" } + [torso] + head.filter { $0.part != "hairBehind" }
                + bent("left", side: -1, to: pose.left, cast) + bent("right", side: 1, to: pose.right, cast),
            rotation: .degrees(pose.tilt)
        )])
    }

    /// Its own head as it is everywhere, with a fringe, and a mouth that can open.
    private static func headParts(_ cast: WhyCast, _ pose: WhyToyChild.Pose) -> [ArtNode] {
        var idle = HeroPose(time: pose.time)
        idle.sway = HeroPose(time: pose.airTime).sway
        let parts = GameChildHead.parts(
            stage: stage, gender: cast.childGender, skin: cast.childSkin, features: cast.childFeatures,
            look: ArtVector(x: pose.look.x, y: pose.look.y), isLaughing: false, idle: idle
        )
        return parts.map { part in
            var part = part
            part.offset = ArtVector(x: head.x + part.offset.x, y: head.y + part.offset.y)
            return switch part.part {
            case "hair": part.withFringe(radius: size.headRadius)
            case "face": part.replacing(["mouth"]) { laughing($0, pose.joy) }
            default: part
            }
        }
    }

    private static func laughing(_ mouth: ArtNode, _ joy: Double) -> ArtNode {
        var mouth = mouth
        mouth.content = .shape(
            .mouth(openness: 0.2 + 0.7 * joy), size: ArtSize(width: 8.5 + 2.5 * joy, height: 5 + 3 * joy),
            paint: .solid(.ink(.ink, 0.85))
        )
        return mouth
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
}

private extension ArtNode {
    /// A fringe of soft locks in place of the cap's straight edge over the eyes. All else of its hair stays: tails, braids
    /// and their parting, an afro, and what it wears in it. Curls, and a head with hardly any hair, have no such edge.
    func withFringe(radius: Double) -> ArtNode {
        guard case .group(let parts) = content, !parts.contains(where: { $0.part.hasPrefix("curl") }) else { return self }
        var node = self
        node.content = .group(parts.filter { $0.part != "fringe" }.map { part in
            guard part.part == "cap", case .shape(_, _, let paint) = part.content else { return part }
            return .group("cap", Self.fringe(paint, radius: radius))
        })
        return node
    }

    private static func fringe(_ paint: ArtPaint, radius: Double) -> [ArtNode] {
        let side = radius * 2 + 3
        func lock(_ index: Int, _ place: ArtVector, _ size: ArtSize, leaning: Double) -> ArtNode {
            .shape(
                "lock.\(index)", .ellipse, size.width, size.height, paint, x: place.x, y: place.y, rotation: .degrees(leaning)
            )
        }
        return [
            .shape("crown", .circle, side, side, paint, clip: .rect(x: 0, y: 0, width: side, height: radius * 0.5)),
            lock(0, ArtVector(x: -18.2, y: -9), ArtSize(width: 6.5, height: 14), leaning: 14),
            lock(1, ArtVector(x: -13.2, y: -12), ArtSize(width: 11, height: 12), leaning: 24),
            lock(2, ArtVector(x: -5.8, y: -12.8), ArtSize(width: 12, height: 11.5), leaning: 14),
            lock(3, ArtVector(x: 2, y: -13.2), ArtSize(width: 12, height: 11), leaning: 4),
            lock(4, ArtVector(x: 9.2, y: -12.8), ArtSize(width: 11.5, height: 11), leaning: -14),
            lock(5, ArtVector(x: 14.8, y: -11.4), ArtSize(width: 9.5, height: 12), leaning: -26),
            lock(6, ArtVector(x: 18.2, y: -9), ArtSize(width: 6.5, height: 14), leaning: -14)
        ]
    }
}
