import DesignSystem

/// How the games' teddy hangs or sits. Degrees are measured from straight down on the screen, clockwise: its head
/// turns about the place it is held by, its body about its neck, each limb about its own joint.
struct GameTeddyPose: Equatable, Sendable {
    /// One limb on each side of the body, as seen on the screen.
    struct Pair: Equatable, Sendable {
        var left, right: Double
    }

    var head = 0.0
    var body = 0.0
    /// How far each limb swings, on top of the way it is spread.
    var arms = Pair(left: 0, right: 0)
    var legs = Pair(left: 0, right: 0)
    var ears = 0.0
    /// 0 with its limbs hanging, 1 with them in the air as it drops.
    var lift = 0.0
    /// 0 hanging, 1 sitting with the soles of its feet towards us.
    var sit = 0.0
    /// How much longer it is than at rest, and as much narrower.
    var stretch = 0.0
    /// 0 facing us, 1 with its face turned to the right, to a light beside it.
    var turned = 0.0

    static let hanging = GameTeddyPose()
    static let sitting = GameTeddyPose(sit: 1)
}

/// The teddy of the worlds' games (ADR-0136 §2): it plays the baby in the Harbour's rehearsal, and itself in the Kingdom of
/// Why. Its face may turn but never changes: it has no parameter for one. Its centre is the top of its head, where it hangs
/// from his finger.
enum GameTeddyArt {
    /// What stands in front of a harness's straps is drawn after them.
    enum Layer { case whole, withoutArms, arms }

    static let neck = 42.0
    private static let shoulder = ArtVector(x: 16, y: 9)
    private static let hip = ArtVector(x: 10.5, y: 41)
    /// From the top of its head to its soles.
    static let hangingHeight = neck + 76

    private static let fur = ArtPaint.gradient(.hair(.blond), .hair(.blond))
    private static let furShade = ArtPaint.solid(.hair(.darkBlond))
    private static let plush = ArtPaint.solid(.skin(.light, .base))
    private static let plushShade = ArtPaint.solid(.skin(.light, .shade))

    static func teddy(_ pose: GameTeddyPose = .hanging, _ layer: Layer = .whole) -> ArtNode {
        let body: [ArtNode] = switch layer {
        case .whole: legs(pose) + trunk + arms(pose) + [ribbon]
        case .withoutArms: legs(pose) + trunk + [ribbon]
        case .arms: arms(pose)
        }
        let head = layer == .arms ? [] : head(pose)
        return .group("teddy", [
            .group("hung", [
                // The head hangs over the body, so a swing never opens a gap at the neck.
                // Its body gives as it lands, its face doesn't.
                .group("body", body, y: neck, rotation: .degrees(pose.body - pose.head),
                       scale: ArtScale(x: 1 - pose.stretch * 0.6, y: 1 + pose.stretch)),
                .group("head", head)
            ], rotation: .degrees(pose.head))
        ])
    }

    // MARK: Head

    private static func head(_ pose: GameTeddyPose) -> [ArtNode] {
        let centre = 22.0
        let ears: [ArtNode] = [("left", -1.0), ("right", 1)].map { name, side in
            // Each ear bends about its root.
            .group("ear.\(name)", [
                .shape("out", .circle, 19, 19, furShade),
                .shape("fur", .circle, 17, 17, fur),
                .shape("in", .circle, 9.5, 9.5, plushShade, y: 1)
            ], x: side * 17.5, y: 6.5, rotation: .degrees(pose.ears, x: side * -4, y: 6))
        }
        return ears + [
            .shape("edge", .ellipse, 49, 44, furShade, y: centre + 1),
            .shape("fur", .ellipse, 48, 43, fur, y: centre),
            .shape("seam", .capsule, 1.2, 12, .solid(.hair(.darkBlond, 0.7)), x: 12 * pose.turned, y: 8)
        ] + face(turned: pose.turned, centre: centre)
    }

    /// Turned, each part goes round the head with the nose, the far eye the least and narrower.
    private static func face(turned: Double, centre: Double) -> [ArtNode] {
        let far = 1 - 0.35 * turned
        return [
            .shape("muzzle", .ellipse, 23 - 3 * turned, 17, plush, x: 12 * turned, y: centre + 8),
            .shape("eye.left", .circle, 6.4, 6.4, .solid(.ink(.ink)), x: -10.5 + 11 * turned, y: centre - 1.5),
            .shape("eye.right", .ellipse, 6.4 * far, 6.4, .solid(.ink(.ink)), x: 10.5 + 8.5 * turned, y: centre - 1.5),
            .shape("glint.left", .circle, 2, 2, .solid(.ink(.highlight)), x: -9.3 + 11 * turned, y: centre - 3),
            .shape("glint.right", .circle, 2 * far, 2 * far, .solid(.ink(.highlight)), x: 11.7 + 8 * turned, y: centre - 3),
            .shape("nose", .ellipse, 8.5, 6, .solid(.ink(.ink)), x: 15 * turned, y: centre + 4),
            .shape("stitch", .capsule, 1.4, 5, .solid(.ink(.ink)), x: 14 * turned, y: centre + 8.5),
            // Neither a smile nor a frown.
            .shape("mouth", .capsule, 9 - 2 * turned, 1.6, .solid(.ink(.ink)), x: 13.5 * turned, y: centre + 11.4)
        ]
    }

    // MARK: Body

    private static let trunk: [ArtNode] = [
        .shape("edge", .ellipse, 42, 53, furShade, y: 23),
        .shape("fur", .ellipse, 40, 51, fur, y: 22.5),
        .shape("belly", .ellipse, 26, 31, plush, y: 26),
        .shape("belly.seam", .capsule, 1.2, 21, .solid(.skin(.light, .shade)), y: 26),
        // Mended once, by someone who loved it.
        .shape("patch", .roundedRectangle(cornerRadius: 2), 10, 9, .solid(.ink(.blue)), x: 7, y: 33, rotation: .degrees(12)),
        .shape("patch.stitch", .roundedRectangle(cornerRadius: 1.4), 7.4, 6.4,
               .stroke(.ink(.highlight, 0.85), ArtStroke(width: 0.9, dash: [1.8, 1.4])), x: 7, y: 33, rotation: .degrees(12))
    ]

    private static let ribbon = ArtNode.group("ribbon", [
        .shape("band", .capsule, 27, 6, .solid(.ink(.capeShade)), y: 1),
        .shape("loop.left", .ellipse, 12, 8.5, .solid(.ink(.orange)), x: -7, y: 3, rotation: .degrees(-14)),
        .shape("loop.right", .ellipse, 12, 8.5, .solid(.ink(.orange)), x: 7, y: 3, rotation: .degrees(14)),
        .shape("knot", .circle, 6, 6, .solid(.ink(.capeShade)), y: 3)
    ])

    private static func arms(_ pose: GameTeddyPose) -> [ArtNode] {
        [("left", -1.0, pose.arms.left), ("right", 1, pose.arms.right)].map { name, side, swing in
            // Spread a little at rest, more as it drops, and round its belly as it sits.
            let spread = 20 + 92 * pose.lift - 4 * pose.sit
            return .group("arm.\(name)", [
                .shape("edge", .capsule, 15.5, 36, furShade, y: 12),
                .shape("fur", .capsule, 13.5, 34, fur, y: 12),
                .shape("pad", .ellipse, 8.5, 8, plush, y: 23)
            ], x: side * shoulder.x, y: shoulder.y, rotation: .degrees(swing - pose.body - side * spread))
        }
    }

    private static func legs(_ pose: GameTeddyPose) -> [ArtNode] {
        [("left", -1.0, pose.legs.left), ("right", 1, pose.legs.right)].map { name, side, swing in
            let spread = 7 + 46 * pose.lift + 30 * pose.sit
            // Sitting, its legs come towards us: shorter, with the sole in full.
            let length = 36 - 15 * pose.sit
            let sole = 13 + 8 * pose.sit
            return .group("leg.\(name)", [
                .shape("edge", .capsule, 19, length + 2, furShade, y: length / 2 - 8),
                .shape("fur", .capsule, 17, length, fur, y: length / 2 - 8),
                .group("foot", [
                    .shape("edge", .ellipse, 22, 14 + 9 * pose.sit, furShade),
                    .shape("fur", .ellipse, 20, 12.5 + 8.5 * pose.sit, fur),
                    .shape("sole", .ellipse, 12, sole * 0.62, plush, y: 1)
                ], x: side * 1.5, y: length - 13)
            ], x: side * (hip.x + 2 * pose.sit), y: hip.y, rotation: .degrees(swing - pose.body - side * spread))
        }
    }
}
