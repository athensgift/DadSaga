import DesignSystem

/// What is on the Plains' lawn this morning, small enough to be under a hand. Each is drawn about its own middle.
enum PlainsThings {
    /// Short and thick with round ends, no twigs, and clearly longer than the child's hand.
    static let stickLength = 40.0

    static var stick: ArtNode {
        .group("stick", [
            .shape("bark", .capsule, stickLength, 9.5, .gradient(.ink(.wood), .ink(.leather))),
            .shape("light", .capsule, 22, 2, .solid(.ink(.highlight, 0.28)), x: -3, y: -2),
            .shape("ring.0", .capsule, 1.4, 6, .solid(.ink(.ink, 0.25)), x: 9),
            .shape("ring.1", .capsule, 1.4, 5, .solid(.ink(.ink, 0.2)), x: -11)
        ])
    }

    /// Upside down in the grass, with its teeth: what he was looking for.
    static var bottleTop: ArtNode {
        .group("bottleTop", [
            .shape("edge", .ellipse, 19, 14, .stroke(.ink(.steelShade), ArtStroke(width: 3, dash: [2.4, 1.8]))),
            .shape("metal", .ellipse, 18, 13, .solid(.ink(.steel))),
            .shape("inside", .ellipse, 12.5, 8, .solid(.ink(.steelShade)), y: 0.5),
            .shape("glint", .capsule, 6, 1.8, .solid(.ink(.highlight, 0.9)), x: -3, y: -4.3, rotation: .degrees(-14))
        ])
    }

    /// One small black ant with a crumb over its head, on its way to the right. Its feet are at zero.
    static func ant(stride: Double) -> ArtNode {
        let black = ArtPaint.solid(.ink(.ink))
        let legs: [ArtNode] = (0..<3).flatMap { index -> [ArtNode] in
            let step = GameMotion.wave(stride + Double(index) * 0.33) * 1.1
            let x = Double(index) * 2.6 - 2.6
            return [.limb("leg.\(index)", from: ArtVector(x: x * 0.7, y: -3.4), to: ArtVector(x: x * 1.3 + step, y: 0),
                          width: 0.8, black)]
        }
        return .group("ant", legs + [
            .shape("back", .ellipse, 5.6, 4.2, black, x: -4.6, y: -4),
            .shape("middle", .ellipse, 3.6, 2.8, black, y: -3.8),
            .shape("head", .circle, 3.6, 3.6, black, x: 3.6, y: -4.4),
            .limb("feeler", from: ArtVector(x: 4.6, y: -5.6), to: ArtVector(x: 7, y: -7.2), width: 0.7, black),
            .shape("crumb", .roundedRectangle(cornerRadius: 2), 7, 5.6, .gradient(.ink(.gold), .ink(.wood)), x: 4, y: -9.4,
                   rotation: .degrees(-12))
        ])
    }

    /// A pair of shoes, the toes towards us, waiting. `size`: 1 for the dad's.
    static func shoes(_ paint: ArtColor, size: Double) -> ArtNode {
        .group("shoes", [("left", -1.0), ("right", 1.0)].map { name, side in
            .group("shoe.\(name)", [
                .shape("heel", .roundedRectangle(cornerRadius: 5), 15, 18, .solid(paint), y: -7),
                .shape("opening", .ellipse, 11, 7, .solid(.ink(.ink, 0.6)), y: -12),
                .shape("toe", .roundedRectangle(cornerRadius: 8), 18, 17, .solid(paint)),
                .shape("sole", .capsule, 19, 4.5, .solid(.ink(.ink, 0.75)), y: 7.5),
                .shape("lace.0", .capsule, 8, 1.6, .solid(.ink(.highlight, 0.85)), y: -4.5),
                .shape("lace.1", .capsule, 8, 1.6, .solid(.ink(.highlight, 0.85)), y: -1.5),
                .shape("edge", .roundedRectangle(cornerRadius: 8), 18, 17, .strokeBorder(.ink(.ink, 0.2), ArtStroke(width: 1)))
            ], x: side * 11, rotation: .degrees(side * -5))
        }, scale: ArtScale(x: size, y: size))
    }

    /// The hedgehog on its way to its nest, a leaf in its mouth: brisk and straight, seen from its side. `glance`, from 0
    /// to 1, is how far it turns its head to us, without stopping. The ground is at zero.
    static func hedgehog(stride: Double, glance: Double) -> ArtNode {
        let fur = ArtPaint.solid(.skin(.medium, .base)), ink = ArtPaint.solid(.ink(.ink))
        let legs: [ArtNode] = [-10.0, -4, 5, 11].enumerated().map { index, x in
            let step = GameMotion.wave(stride + (index.isMultiple(of: 2) ? 0 : 0.5)) * 2.4
            return .limb("leg.\(index)", from: ArtVector(x: x, y: -6), to: ArtVector(x: x + step, y: -1.5), width: 3.6, fur)
        }
        // Over its back from the tail to the forehead, in two rows.
        let spines: [ArtNode] = (0..<13).map { index in
            let way = Double(index) / 12 * 2 - 1
            let rise = 15.5 * (1 - way * way * way * way) - abs(way) * 2
            return .shape("spine.\(index)", .trapezoid(topRatio: 0), 5, 8, .solid(.ink(.leather)), x: way * 17 - 2,
                          y: -8 - rise, rotation: .degrees(way * 62 - 16))
        }
        let turn = min(1, max(0, glance))
        let face: [ArtNode] = [
            .shape("cheek", .ellipse, 16, 13, fur, x: 15, y: -8.5),
            .shape("snout", .ellipse, 12 - turn * 5, 6.5, fur, x: 22 - turn * 5, y: -7),
            .shape("nose", .circle, 3.4, 3.4, ink, x: 27.5 - turn * 8.5, y: -7.8),
            .shape("ear", .circle, 5, 5, .solid(.skin(.medium, .shade)), x: 10.5, y: -14)
        ] + (turn > 0.5 ? [-3.0, 3.6] : [2.0]).enumerated().map { index, x in
            .shape("eye.\(index)", .circle, 2.5, 2.5, ink, x: 16.5 + x, y: -11)
        }
        let leaf = ArtNode.group("leaf", [
            // By its stalk, with a point and veins, clear of the snout: close to it and round it was a duck's bill.
            .shape("stalk", .capsule, 9, 1.4, .solid(.ink(.leather)), x: 3.5),
            .shape("point", .trapezoid(topRatio: 0), 8, 8, .solid(.ink(.wood)), x: 22, rotation: .degrees(90)),
            .shape("blade", .ellipse, 16, 11, .gradient(.ink(.gold), .ink(.wood)), x: 14),
            .shape("vein", .capsule, 17, 1, .solid(.ink(.leather, 0.7)), x: 14.5),
            .shape("vein.up", .capsule, 5, 0.8, .solid(.ink(.leather, 0.6)), x: 14.5, y: -2, rotation: .degrees(-45)),
            .shape("vein.down", .capsule, 5, 0.8, .solid(.ink(.leather, 0.6)), x: 14.5, y: 2, rotation: .degrees(45))
        ], x: 25 - turn * 6, y: -4.6, rotation: .degrees(6))
        return .group("hedgehog", legs + spines + [
            .shape("back", .ellipseArc(start: 0.5, end: 1), 38, 38, .gradient(.ink(.leather), .ink(.beard)), x: -2, y: -5),
            .shape("belly", .capsule, 34, 7, fur, x: 0, y: -5.5)
        ] + face + [leaf])
    }
}
