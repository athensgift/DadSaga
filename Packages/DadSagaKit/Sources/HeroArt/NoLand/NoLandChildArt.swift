import DesignSystem

/// The child of the puddles (ADR-0143, ADR-0146): the head, hair and look `ChildFigureArt` draws, in a raincoat and boots,
/// with a bucket on its head. The ground under it is at zero, in the units of its own stage.
enum NoLandChildArt {
    enum Stance: Equatable { case standing, splashing }

    struct Pose: Equatable {
        var stance = Stance.standing
        /// Where its hands are; `nil` where the stance leaves them.
        var left: ArtVector?
        var right: ArtVector?
        /// Where it looks: -1 to 1 across, and up (-1) or down (1).
        var look = ArtVector.zero
        var hasShutEyes = false
        /// The mouth wide open.
        var isLaughing = false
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
            part.part == "face" && pose.hasShutEyes ? shutting(part) : part
        }
        if outfit.hasBucket { head.append(bucket(cast, size)) }
        let placed = head.map { part -> ArtNode in
            var part = part
            part.offset = ArtVector(x: part.offset.x + body.head.x, y: part.offset.y + body.head.y)
            return part
        }
        return .group(
            "child",
            placed.filter { $0.part == "hairBehind" } + body.parts + placed.filter { $0.part != "hairBehind" } + body.raised,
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

    private static func shutting(_ face: ArtNode) -> ArtNode {
        ["eye.left", "eye.right"].reduce(face) { face, name in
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
    private var skin: ArtPaint { .solid(.skin(cast.childSkin, .base)) }
    private var look: (base: ArtColor, shade: ArtColor) { NoLandPieceArt.coatColors(outfit.coat) }
    private var coat: ArtSize { ArtSize(width: size.torso.width + 2, height: size.torso.height + 4) }

    private var torsoBottom: Double { -size.legHeight + 3 }
    private var torsoTop: Double { torsoBottom - coat.height }
    var shoulder: Double { torsoTop + 6 }

    /// The middle of the head.
    var head: ArtVector { ArtVector(x: 0, y: torsoTop - size.headRadius + 6) }

    var parts: [ArtNode] { legs + [torso] + arms(raised: false) }
    var raised: [ArtNode] { arms(raised: true) }

    private var torso: ArtNode {
        var coat = NoLandPieceArt.coat(outfit.coat, size: coat)
        coat.offset = ArtVector(x: 0, y: (torsoTop + torsoBottom) / 2)
        return coat
    }

    // MARK: Legs

    /// A boot on each foot. The first goes on its left foot as we see it.
    private var legs: [ArtNode] {
        zip(Self.sides, outfit.boots).flatMap { named, boots -> [ArtNode] in
            let (name, side) = named
            let foot = foot(side)
            let trousers = ArtPaint.solid(.ink(.cloth))
            let hip = ArtVector(x: side * 7, y: torsoBottom - 4)
            let leg = ArtNode.limb("leg.\(name)", from: hip, to: ArtVector(x: foot.x, y: foot.y - 9), width: 10, trousers)
            // On the wrong foot: the toes point apart.
            var boot = NoLandPieceArt.boot(boots, toe: side).placed("boot.\(name)", x: foot.x, y: foot.y)
            boot.rotation = .degrees(side * (pose.stance == .splashing ? 14 : 5), y: -8)
            return [leg, boot]
        }
    }

    private func foot(_ side: Double) -> ArtVector {
        switch pose.stance {
        case .standing: return ArtVector(x: side * 8, y: 0)
        case .splashing: return ArtVector(x: side * 12, y: -1)
        }
    }

    // MARK: Arms

    private func hand(_ side: Double) -> ArtVector {
        if let given = side < 0 ? pose.left : pose.right { return given }
        return switch pose.stance {
        case .standing: ArtVector(x: side * (coat.width / 2 + 5), y: torsoTop + 22)
        case .splashing: ArtVector(x: side * (coat.width / 2 + 13), y: torsoTop + 2)
        }
    }

    /// Those raised over the chin are drawn over the head.
    private func arms(raised: Bool) -> [ArtNode] {
        Self.sides.filter { isRaised($0.side) == raised }.flatMap { name, side -> [ArtNode] in
            let start = ArtVector(x: side * (coat.width / 2 - 2), y: shoulder), end = hand(side)
            let wrist = ArtVector(x: start.x + (end.x - start.x) * 0.8, y: start.y + (end.y - start.y) * 0.8)
            let arm: [ArtNode] = [
                .limb("sleeve.\(name)", from: start, to: wrist, width: 9.5, .solid(look.base)),
                .limb("sleeveEdge.\(name)", from: start, to: wrist, width: 9.5,
                      .strokeBorder(.ink(.ink, 0.22), ArtStroke(width: 1)))
            ]
            return arm + [.shape("hand.\(name)", .circle, 9, 9, skin, x: end.x, y: end.y)]
        }
    }

    private func isRaised(_ side: Double) -> Bool { hand(side).y < torsoTop + 4 }
}
