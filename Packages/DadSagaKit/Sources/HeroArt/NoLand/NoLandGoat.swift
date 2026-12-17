import DesignSystem

/// The goat (ADR-0143): small, without horns, always on its own side of the fence. It stands on zero, facing us, in the
/// figures' units. Never a smile: it is unimpressed.
enum NoLandGoat {
    struct Pose: Equatable {
        /// Where it looks: -1 to 1 across, and up (-1) or down (1).
        var look = ArtVector.zero
        /// Its jaw to one side, -1 to 1.
        var jaw = 0.0
        /// The woolly hat in its mouth, or only the pompom.
        var hat = false
        var pompom = false
        /// The tongue out, for the rain.
        var isLicking = false
        var isWet = false
        /// Degrees of its head as it shakes itself.
        var shake = 0.0
        /// All four hooves off the ground.
        var isInTheAir = false
    }

    private static let coat = ArtPaint.solid(.ink(.chef)), shade = ArtPaint.solid(.ink(.chefShade))
    private static let patch = ArtPaint.solid(.ink(.wood)), hoof = ArtPaint.solid(.ink(.cloth))

    static func goat(_ pose: Pose) -> ArtNode {
        .group("goat", legs(pose) + [
            .shape("body", .ellipse, 36, 28, coat, y: -27),
            .shape("bodyEdge", .ellipse, 36, 28, .strokeBorder(.ink(.ink, 0.18), ArtStroke(width: 1)), y: -27),
            .shape("patch", .ellipse, 13, 11, patch, x: 10, y: -30)
        ] + (pose.isWet ? drips : []) + [head(pose)])
    }

    private static func legs(_ pose: Pose) -> [ArtNode] {
        let spread = pose.isInTheAir ? 1.0 : 0
        return [(-11.0, "far.left"), (11, "far.right"), (-6, "near.left"), (6, "near.right")].flatMap { x, name -> [ArtNode] in
            let isNear = name.hasPrefix("near")
            let foot = ArtVector(
                x: x * (1 + spread * (isNear ? 1.1 : 0.9)), y: (isNear ? -2 : -4) - spread * (isNear ? 5 : 12)
            )
            return [
                .limb("leg.\(name)", from: ArtVector(x: x, y: -18), to: foot, width: 5.5, isNear ? coat : shade),
                .shape("hoof.\(name)", .roundedRectangle(cornerRadius: 1.6), 6.5, 5, hoof, x: foot.x, y: foot.y)
            ]
        }
    }

    private static let drips: [ArtNode] = [(-13.0, -13.0), (-4, -10), (5, -11), (14, -14)].enumerated().map { index, place in
        .shape("drip.\(index)", .capsule, 2.2, 5.5, .solid(.ink(.steel)), x: place.0, y: place.1)
    }

    private static func head(_ pose: Pose) -> ArtNode {
        let across = pose.look.x, down = pose.look.y
        let droop = pose.isWet ? 34.0 : 12
        var parts: [ArtNode] = [-1.0, 1].map { side in
            .shape(side < 0 ? "ear.left" : "ear.right", .ellipse, 15, 7, side > 0 ? patch : shade, x: side * 15, y: -4,
                   rotation: .degrees(side * droop))
        }
        parts += [
            .shape("skull", .ellipse, 22, 25, coat),
            .shape("skullEdge", .ellipse, 22, 25, .strokeBorder(.ink(.ink, 0.18), ArtStroke(width: 1))),
            .shape("blaze", .ellipse, 9, 14, patch, x: 5, y: -5),
            .shape("tuft", .ellipse, pose.isWet ? 6 : 11, pose.isWet ? 9 : 6, shade, y: pose.isWet ? -9 : -12)
        ]
        parts += [-1.0, 1].map { side in
            .group(side < 0 ? "eye.left" : "eye.right", [
                .shape("white", .ellipse, 6.4, 5.6, .solid(.ink(.highlight))),
                // A goat's pupils lie flat.
                .shape("pupil", .capsule, 4.2, 2, .solid(.ink(.ink)), x: across * 1.1, y: down * 1.1),
                .shape("lid", .ellipseArc(start: 0.5, end: 1), 6.8, 5, .solid(.ink(.chefShade)), y: -1.2)
            ], x: side * 5.8 + across, y: -2)
        }
        parts += [
            .shape("beard", .trapezoid(topRatio: 1.9), 4.4, 9, shade, x: pose.jaw * 1.6, y: 15),
            .shape("muzzle", .ellipse, 14, 10.5, coat, x: pose.jaw * 1.2 + across, y: 8),
            .shape("muzzleEdge", .ellipse, 14, 10.5, .strokeBorder(.ink(.ink, 0.16), ArtStroke(width: 0.9)),
                   x: pose.jaw * 1.2 + across, y: 8),
            .shape("nostril.left", .ellipse, 1.8, 1.4, .solid(.ink(.ink, 0.7)), x: across - 2.3, y: 6),
            .shape("nostril.right", .ellipse, 1.8, 1.4, .solid(.ink(.ink, 0.7)), x: across + 2.3, y: 6),
            .shape("mouth", .capsule, 6, 1.2, .solid(.ink(.ink, 0.6)), x: pose.jaw * 1.6 + across, y: 10)
        ]
        if pose.isLicking {
            parts.append(.shape("tongue", .capsule, 4, 8, .solid(.ink(.blush)), x: across * 5 + 4, y: 11,
                                rotation: .degrees(-38)))
        }
        if pose.hat {
            var hat = NoLandPieceArt.woollyHat
            hat.offset = ArtVector(x: pose.jaw * 1.6 - 6, y: 18)
            hat.rotation = .degrees(118 + pose.jaw * 8)
            hat.scale = ArtScale(x: 0.72, y: 0.72)
            parts.append(hat)
        } else if pose.pompom {
            parts += NoLandPieceArt.pompom(y: 12)
        }
        return .group("head", parts, x: across * 2, y: -47 + down * 2, rotation: .degrees(pose.shake, y: 10))
    }
}
