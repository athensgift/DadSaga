import DesignSystem

/// What lives on the Plains' lawn and has a drawing of its own.
enum PlainsThings {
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
