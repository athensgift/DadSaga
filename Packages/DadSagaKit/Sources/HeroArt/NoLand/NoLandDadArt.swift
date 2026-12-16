import DesignSystem

/// The dad of the rainy day (ADR-0143): his own drawing, kneeling behind the child with his hands held out, and then beside
/// it in the yard, in one pair of wellies that is the same for every hero. Nobody offered him a raincoat.
enum NoLandDadArt {
    /// Every part of the standing dad that is replaced or looked for here, apart from his face's (`GameDadArt`).
    static let reliedOn = [["body"], ["body", "legs"], ["body", "arm.left"], ["body", "arm.right"]]

    /// Where his body ends as he kneels, from the middle of his figure.
    static let floor = 58.0

    /// Both hands at the places given, from the middle of his figure. The legs are only his thighs: his feet are behind him.
    static func kneeling(
        _ dad: GameDad, left: ArtVector, right: ArtVector, look: Double, isTowelled: Bool = false, pose: HeroPose = .rest
    ) -> ArtNode {
        var still = pose
        still.look = look
        still.pump = 0
        still.bob = 0
        let figure = GameDadArt.quiet(dad, pose: still)
        var body = figure.children.first { $0.part == "body" } ?? .group("body", [])
        body.content = .group(body.children.map { part in
            part.part == "legs" ? thighs(dad) : part
        })
        body.offset = .zero
        let arms = [GameDadArm(dad, .left, hand: left), GameDadArm(dad, .right, hand: right)]
        return body.withArms(arms, holding: isTowelled ? [towel(dad)] : [])
    }

    private static func thighs(_ dad: GameDad) -> ArtNode {
        .group("legs", [-1.0, 1].flatMap { side -> [ArtNode] in
            let name = side < 0 ? "left" : "right"
            return [
                .limb("thigh.\(name)", from: ArtVector(x: side * 9, y: 37), to: ArtVector(x: side * 22, y: 50), width: 16,
                      .solid(dad.style.trousers)),
                .shape("knee.\(name)", .ellipseArc(start: 0, end: 0.5), 13, 8,
                       .stroke(.ink(.ink, 0.2), ArtStroke(width: 1.2, cap: .round)), x: side * 23, y: 49)
            ]
        })
    }

    private static func towel(_ dad: GameDad) -> ArtNode {
        let reach = dad.style.shoulderOffset - 2
        return .group("towel", [-1.0, 1].flatMap { side -> [ArtNode] in
            let name = side < 0 ? "left" : "right"
            let end = ArtVector(x: side * (reach - 5), y: 30)
            return [
                .limb("end.\(name)", from: ArtVector(x: side * (reach - 4), y: 4), to: end, width: 11, .solid(.ink(.highlight))),
                .shape("stripe.\(name)", .rectangle, 11, 2.2, .solid(.ink(.teal, 0.8)), x: end.x, y: end.y - 2)
            ]
        })
    }

    /// On his feet in the yard, `hand` for the child's and the other at his side, or up as the water flies.
    static func inTheYard(
        _ dad: GameDad, hand: ArtVector, isOnRight: Bool, isSplashing: Bool, pose: HeroPose = .rest
    ) -> ArtNode {
        var pose = pose
        pose.look = isOnRight ? -2 : 2
        pose.pump = 0
        if isSplashing { pose.eyeScale = 0.35 }
        let figure = HeroFigureArt.figure(
            style: dad.style, skin: dad.skin, features: dad.features, equipment: dad.equipment, pose: pose, isCheering: false
        )
        let reach = dad.style.shoulderOffset
        let free = isSplashing
            ? ArtVector(x: (isOnRight ? 1 : -1) * (reach + 20), y: 2)
            : ArtVector(x: (isOnRight ? 1 : -1) * (reach + 7), y: 35)
        return figure
            .replacing(["body", "legs"]) { legs in
                var legs = legs
                legs.content = .group(legs.children + wellies)
                return legs
            }
            .replacing(["body"]) { body in
                body.withArms([
                    GameDadArm(dad, isOnRight ? .left : .right, elbow: ArtVector(x: (isOnRight ? -1 : 1) * (reach + 6), y: 21),
                               hand: hand),
                    GameDadArm(dad, isOnRight ? .right : .left, hand: free)
                ])
            }
    }

    private static let wellies: [ArtNode] = [-1.0, 1].flatMap { side -> [ArtNode] in
        let name = side < 0 ? "left" : "right"
        return [
            .shape("welly.shaft.\(name)", .roundedRectangle(cornerRadius: 3.5), 16, 18, .solid(.ink(.greenShade)), x: side * 9.6,
                   y: 46),
            .shape("welly.top.\(name)", .capsule, 17.5, 4, .solid(.ink(.green)), x: side * 9.6, y: 38),
            .shape("welly.foot.\(name)", .capsule, 20, 11, .solid(.ink(.greenShade)), x: side * 11, y: 52.5),
            .shape("welly.sole.\(name)", .capsule, 20, 3, .solid(.ink(.ink)), x: side * 11, y: 57)
        ]
    }
}
