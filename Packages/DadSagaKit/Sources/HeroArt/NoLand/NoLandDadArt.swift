import DesignSystem

/// The dad of the puddles (ADR-0143, ADR-0146): his own drawing beside the child in the yard, in one pair of
/// wellies that is the same for every hero. Nobody offered him a raincoat.
enum NoLandDadArt {
    /// Every part of the standing dad that is replaced or looked for here, apart from his face's (`GameDadArt`).
    static let reliedOn = [["body"], ["body", "legs"], ["body", "arm.left"], ["body", "arm.right"]]

    /// On his feet in the yard, `hand` for the child's and the other at his side, or up as the water flies.
    static func inTheYard(
        _ dad: GameDad, hand: ArtVector, isOnRight: Bool, isSplashing: Bool, pose: HeroPose = .rest
    ) -> ArtNode {
        var pose = pose
        pose.look = isOnRight ? -2 : 2
        pose.pump = 0
        if isSplashing { pose.eyeScale = 0.35 }
        var figure = HeroFigureArt.figure(
            style: dad.style, skin: dad.skin, features: dad.features, equipment: dad.equipment, pose: pose, isCheering: false
        )
        // His shadow is the yard's, and what stood beside him at home would hop with him.
        figure.content = .group(figure.children.filter { !["shadow", "groundItem"].contains($0.part) })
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
