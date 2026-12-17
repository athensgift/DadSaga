import DesignSystem

/// The child of the rainy day (ADR-0143): the head, hair and look `ChildFigureArt` draws, in a raincoat, sitting on the low
/// step, saying "no" in five ways, and in the puddles. The ground under it is at zero, in the units of its own stage;
/// sitting, that is the floor it sits on, and its legs hang over the edge.
enum NoLandChildArt {
    enum Stance: Equatable { case sitting, standing, splashing, wrapped }

    enum Eyes: Equatable { case open, shut, peeking }

    struct Pose: Equatable {
        var stance = Stance.sitting
        /// Where its hands are; `nil` where the stance leaves them.
        var left: ArtVector?
        var right: ArtVector?
        /// One hand is a flat palm towards us, so large: 0 for none.
        var palm = 0.0
        var palmSide = 1.0
        /// Where it looks: -1 to 1 across, and up (-1) or down (1).
        var look = ArtVector.zero
        var eyes = Eyes.open
        /// The mouth wide open.
        var isLaughing = false
        /// Degrees of the head about the neck, and how many the hair is behind it.
        var headTurn = 0.0
        var hairLag = 0.0
        /// How far it has gone soft, from 0 to 1.
        var noodle = 0.0
        /// Its feet pulled back, from 0 to 1.
        var feetBack = 0.0
        /// The foot it holds out for a boot.
        var heldOut: Int?
        /// Degrees to one side.
        var lean = 0.0
    }

    /// What it wears.
    struct Outfit: Equatable {
        var coat = NoLandCoat.plain
        /// In the order they went on: each on the other foot than its own.
        var boots: [NoLandBoots] = []
        var hasBucket = false
    }

    static func child(_ cast: NoLandCast, _ pose: Pose, wearing outfit: Outfit, idle: HeroPose = .rest) -> ArtNode {
        let size = ChildFigureArt.Proportions(cast.childStage)
        let body = NoLandChildBody(cast: cast, pose: pose, outfit: outfit)
        var features = cast.childFeatures
        // Down both sides of the face it would read as the bucket's handle.
        if outfit.hasBucket, features.accessory == .headband { features.accessory = .off }
        var head = GameChildHead.parts(
            stage: cast.childStage, gender: cast.childGender, skin: cast.childSkin, features: features,
            look: pose.look, isLaughing: pose.isLaughing, idle: idle
        ).map { part -> ArtNode in
            guard part.part == "face", pose.eyes != .open else { return part }
            return shutting(part, pose.eyes)
        }
        if outfit.hasBucket { head.append(bucket(cast, size)) }
        let neck = size.headRadius - 4
        let turned = head.map { part -> ArtNode in
            var part = part
            let isHair = part.part.hasPrefix("hair")
            part.offset = ArtVector(x: part.offset.x + body.head.x, y: part.offset.y + body.head.y)
            // The bucket has a tilt of its own, and nobody turns their head under it.
            if part.part != "bucket" {
                part.rotation = .degrees(pose.headTurn - (isHair ? pose.hairLag : 0), y: neck)
            }
            return part
        }
        return .group(
            "child",
            turned.filter { $0.part == "hairBehind" } + body.parts + turned.filter { $0.part != "hairBehind" } + body.raised,
            rotation: .degrees(pose.lean),
            scale: ArtScale(x: size.scale, y: size.scale)
        )
    }

    static func scale(_ cast: NoLandCast) -> Double { ChildFigureArt.Proportions(cast.childStage).scale }

    /// The shoulders' height over the ground, in its own units: a hand that holds his finger stays under it.
    static func shoulder(_ cast: NoLandCast, _ stance: Stance) -> Double {
        NoLandChildBody(cast: cast, pose: Pose(stance: stance), outfit: Outfit()).shoulder
    }

    /// Where its hand is when it holds his finger in the yard: level with its shoulder, never over it. `side`: -1 left, 1 right.
    static func heldHand(_ cast: NoLandCast, _ stance: Stance, side: Double) -> ArtVector {
        ArtVector(x: side * 25, y: shoulder(cast, stance) + 2)
    }

    /// In front of the hair, tipped back, with its rim above the glasses and the eyes. On an afro it rides higher, or it would
    /// press it in, and it tips away from a bow or a tail, which are on the right.
    private static func bucket(_ cast: NoLandCast, _ size: ChildFigureArt.Proportions) -> ArtNode {
        let radius = size.headRadius
        let isAfro = cast.childFeatures.hair == .afro
        var bucket = NoLandPieceArt.bucket(width: radius * (isAfro ? 1.5 : 1.42))
        bucket.offset = ArtVector(x: -radius * 0.12, y: -radius * (isAfro ? 0.82 : 0.56))
        bucket.rotation = .degrees(-9)
        return bucket
    }

    private static func shutting(_ face: ArtNode, _ eyes: Eyes) -> ArtNode {
        (eyes == .peeking ? ["eye.left"] : ["eye.left", "eye.right"]).reduce(face) { face, name in
            face.replacing([name]) { open in
                var eye = open
                eye.content = .group([
                    .shape("lid", .ellipseArc(start: 0, end: 0.5), 7, 5, .stroke(.ink(.ink), ArtStroke(width: 1.8, cap: .round)),
                           y: -1)
                ])
                eye.scale = nil
                return eye
            }
        }
    }
}

// MARK: - The body

struct NoLandChildBody {
    let cast: NoLandCast
    let pose: NoLandChildArt.Pose
    let outfit: NoLandChildArt.Outfit

    private static let sides: [(name: String, side: Double)] = [("left", -1), ("right", 1)]
    private var size: ChildFigureArt.Proportions { ChildFigureArt.Proportions(cast.childStage) }
    private var isSitting: Bool { pose.stance == .sitting || pose.stance == .wrapped }
    private var skin: ArtPaint { .solid(.skin(cast.childSkin, .base)) }
    private var look: (base: ArtColor, shade: ArtColor) { NoLandPieceArt.coatColors(outfit.coat) }
    private var coat: ArtSize { ArtSize(width: size.torso.width + 2, height: size.torso.height + 4) }
    /// Soft, it sinks over the edge of the step.
    private var sink: Double { pose.noodle * 11 }

    private var torsoBottom: Double { (isSitting ? 2 : -size.legHeight + 3) + sink }
    private var torsoTop: Double { torsoBottom - coat.height }
    var shoulder: Double { torsoTop + 6 }

    /// The middle of the head.
    var head: ArtVector {
        ArtVector(x: pose.noodle * 5, y: torsoTop - size.headRadius + 6 + pose.noodle * 5)
    }

    var parts: [ArtNode] {
        if pose.stance == .wrapped { return legs + [towel] }
        return legs + [torso] + arms(raised: false)
    }

    var raised: [ArtNode] { pose.stance == .wrapped ? [] : arms(raised: true) }

    private var torso: ArtNode {
        var coat = NoLandPieceArt.coat(outfit.coat, size: coat)
        coat.offset = ArtVector(x: 0, y: (torsoTop + torsoBottom) / 2)
        coat.rotation = .degrees(pose.noodle * 9)
        return coat
    }

    /// Dry and warm: round its shoulders and crossed in front, never near its face.
    private var towel: ArtNode {
        let width = coat.width + 12, height = coat.height + 2
        return .group("towel", [
            .shape("wrap", .unevenRoundedRectangle(topLeading: 15, bottomLeading: 6, bottomTrailing: 6, topTrailing: 15),
                   width, height, .gradient(.ink(.highlight), .ink(.chefShade))),
            .shape("wrapEdge", .unevenRoundedRectangle(topLeading: 15, bottomLeading: 6, bottomTrailing: 6, topTrailing: 15),
                   width, height, .strokeBorder(.ink(.ink, 0.2), ArtStroke(width: 1))),
            .limb("fold", from: ArtVector(x: 8, y: -height / 2 + 5), to: ArtVector(x: -7, y: height / 2 - 4), width: 1.4,
                  .solid(.ink(.steelShade, 0.6))),
            .shape("stripe.0", .rectangle, width - 4, 2.4, .solid(.ink(.teal, 0.8)), y: height / 2 - 6),
            .shape("stripe.1", .rectangle, width - 4, 2.4, .solid(.ink(.teal, 0.8)), y: height / 2 - 10)
        ], y: (torsoTop + torsoBottom) / 2)
    }

    // MARK: Legs

    /// A boot on each foot, or a sock. The first boot goes on its left foot as we see it.
    private var legs: [ArtNode] {
        Self.sides.enumerated().flatMap { index, named -> [ArtNode] in
            let (name, side) = named
            let foot = foot(index, side)
            let trousers = ArtPaint.solid(.ink(.cloth))
            let hip = ArtVector(x: side * 7, y: torsoBottom - 4)
            let leg = ArtNode.limb("leg.\(name)", from: hip, to: ArtVector(x: foot.x, y: foot.y - 9), width: 10, trousers)
            guard pose.stance != .wrapped, index < outfit.boots.count else {
                return [
                    leg,
                    .shape("ankle.\(name)", .roundedRectangle(cornerRadius: 3), 8, 9, .solid(.ink(.chef)), x: foot.x,
                           y: foot.y - 6),
                    .shape("sock.\(name)", .ellipse, 11.5, 8.5, .solid(.ink(.chef)), x: foot.x + side, y: foot.y - 3.5),
                    .shape("sockEdge.\(name)", .ellipse, 11.5, 8.5, .strokeBorder(.ink(.ink, 0.22), ArtStroke(width: 0.9)),
                           x: foot.x + side, y: foot.y - 3.5)
                ]
            }
            // On the wrong foot: the toes point apart.
            var boot = NoLandPieceArt.boot(outfit.boots[index], toe: side).placed("boot.\(name)", x: foot.x, y: foot.y)
            boot.rotation = .degrees(side * (pose.stance == .splashing ? 14 : 5), y: -8)
            return [leg, boot]
        }
    }

    /// Where the foot stands, or hangs when it sits.
    private func foot(_ index: Int, _ side: Double) -> ArtVector {
        switch pose.stance {
        case .sitting, .wrapped:
            let isOut = pose.heldOut == index
            return ArtVector(
                x: side * (isOut ? 14 : 9 + pose.noodle * 6),
                y: (isOut ? 14 : 20) - pose.feetBack * 9 + pose.noodle * 2
            )
        case .standing: return ArtVector(x: side * 8, y: 0)
        case .splashing: return ArtVector(x: side * 12, y: -1)
        }
    }

    // MARK: Arms

    private func hand(_ side: Double) -> ArtVector {
        if let given = side < 0 ? pose.left : pose.right { return given }
        return switch pose.stance {
        // On its knees; soft, they hang.
        case .sitting, .wrapped: ArtVector(x: side * (12 + pose.noodle * 9), y: torsoBottom - 6 + pose.noodle * 11)
        case .standing: ArtVector(x: side * (coat.width / 2 + 5), y: torsoTop + 22)
        case .splashing: ArtVector(x: side * (coat.width / 2 + 13), y: torsoTop + 2)
        }
    }

    /// Those raised over the chin, and a palm held up, are drawn over the head.
    private func arms(raised: Bool) -> [ArtNode] {
        Self.sides.filter { isRaised($0.side) == raised }.flatMap { name, side -> [ArtNode] in
            let start = ArtVector(x: side * (coat.width / 2 - 2) + pose.noodle * 2, y: shoulder), end = hand(side)
            let wrist = ArtVector(x: start.x + (end.x - start.x) * 0.8, y: start.y + (end.y - start.y) * 0.8)
            let arm: [ArtNode] = [
                .limb("sleeve.\(name)", from: start, to: wrist, width: 9.5, .solid(look.base)),
                .limb("sleeveEdge.\(name)", from: start, to: wrist, width: 9.5,
                      .strokeBorder(.ink(.ink, 0.22), ArtStroke(width: 1)))
            ]
            if side == pose.palmSide, pose.palm > 0 { return arm + [palm(at: end)] }
            return arm + [.shape("hand.\(name)", .circle, 9, 9, skin, x: end.x, y: end.y)]
        }
    }

    private func isRaised(_ side: Double) -> Bool { hand(side).y < torsoTop + 4 || (side == pose.palmSide && pose.palm > 0) }

    /// Towards us, so larger than its other hand.
    private func palm(at place: ArtVector) -> ArtNode {
        let shade = ArtPaint.solid(.skin(cast.childSkin, .shade))
        let fingers = [(-4.6, -9.0), (-1.6, -11), (1.6, -11), (4.6, -9.4)].enumerated().map { index, tip in
            ArtNode.limb("finger.\(index)", from: ArtVector(x: tip.0 * 0.8, y: 0), to: ArtVector(x: tip.0, y: tip.1),
                         width: 3.4, skin)
        }
        return .group("palm", fingers + [
            .limb("thumb", from: ArtVector(x: -2, y: 2), to: ArtVector(x: -9, y: -2.5), width: 3.6, skin),
            .shape("flat", .roundedRectangle(cornerRadius: 5), 13, 12.5, skin, y: 0.5),
            .shape("crease", .capsule, 8, 1, shade, y: 1)
        ], x: place.x, y: place.y, scale: ArtScale(x: 0.7 + 0.5 * pose.palm, y: 0.7 + 0.5 * pose.palm))
    }
}
