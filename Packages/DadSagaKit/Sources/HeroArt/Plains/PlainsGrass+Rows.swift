import Foundation

/// The blades as they are drawn: all of them, and once more those in front of whoever is in the grass.
extension PlainsGrass {
    /// Whom the grass covers up to the knees: where it stands, how wide it is and how high it shows over the grass.
    struct Standing { let place: CGPoint; let half, high: Double }

    /// Every blade, or only those in front of somebody and not over somebody nearer.
    func blades(inFrontOf standing: [Standing]?, into list: inout [PlainsBladeInstance]) {
        list.removeAll(keepingCapacity: true)
        guard !rows.isEmpty else { return }
        for row in rows {
            guard let standing else {
                for index in row.blades { draw(index, into: &list) }
                continue
            }
            let near = standing.filter { row.y + 6 * row.scale > $0.place.y && row.y - $0.place.y < 62 * row.scale }
            if near.isEmpty { continue }
            let nearer = standing.filter { row.y < $0.place.y }
            for index in row.blades where isInFront(blades[index], of: near, behind: nearer) { draw(index, into: &list) }
        }
    }

    /// How much of a blade is left standing where the child is: it sits on the grass, which lies flat round its legs.
    private func stands(_ x: Double, _ y: Double) -> Double {
        let size = PlainsCrawler.size * scale(at: child.y)
        let far = hypot((x - child.x) / (46 * size), (y - child.y - 5 * size) / (21 * size))
        let part = min(1, max(0, (far - 0.75) / 0.45))
        return part * part * (3 - 2 * part)
    }

    @inline(__always)
    private func isInFront(_ blade: Blade, of near: [Standing], behind nearer: [Standing]) -> Bool {
        let x = blade.root.x, y = blade.root.y
        return near.contains { y > $0.place.y && abs(x - $0.place.x) < $0.half + 34 * blade.scale }
            && !nearer.contains {
                y < $0.place.y && abs(x - $0.place.x) < $0.half && $0.place.y - y < $0.high + blade.height
            }
    }

    @inline(__always)
    private func draw(_ index: Int, into list: inout [PlainsBladeInstance]) {
        let blade = blades[index], bend = bends[index], x = blade.root.x, y = blade.root.y
        let stands = stands(x, y), top = Self.top(in: size)
        guard stands > 0.02 else { return }
        let drop = blade.hasDrop ? stands * dry(x + bend.x * blade.height * 0.8, y - blade.height * 0.8) : 0
        list.append(PlainsBladeInstance(
            root: SIMD2(Float(x), Float(y)), bend: SIMD2(Float(bend.x), Float(bend.y)), height: Float(blade.height * stands),
            width: Float(blade.width * min(1, stands * 2)), dew: Float(bend.dew), dice: Float(blade.dice),
            tone: Float(blade.tone), drop: Float(drop), tall: blade.isTall ? 1 : 0, depth: Float((y - top) / (size.height - top))
        ))
    }
}
