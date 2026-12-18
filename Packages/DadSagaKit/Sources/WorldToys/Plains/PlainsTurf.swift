import Foundation
import HeroArt

/// The meadow's grass in motion: every blade a spring of its own, with its dew. It moves only in `tick`; HeroArt draws
/// what it leaves, `grass` (ADR-0146 §2).
@MainActor
final class PlainsTurf {
    /// What bends the grass: his hand, a knee, a hedgehog. It went from `from` to `end` since the last tick.
    struct Push {
        var from, end: CGPoint
        /// Units a second.
        var velocity: CGVector
        var radius: Double
        /// 0 to 1.
        var strength: Double
        var shedsDew: Bool

        init(from: CGPoint, to end: CGPoint, velocity: CGVector = .zero, radius: Double, strength: Double, shedsDew: Bool) {
            self.from = from
            self.end = end
            self.velocity = velocity
            self.radius = radius
            self.strength = strength
            self.shedsDew = shedsDew
        }
    }

    private typealias Blade = PlainsGrass.Blade
    private typealias Bend = PlainsGrass.Bend
    private struct Ring { let centre: CGPoint; let strength: Double; var radius = 0.0 }

    /// The grass as it stands, for the picture.
    private(set) var grass: PlainsGrass
    private var rings: [Ring] = []
    /// Reduce Motion: no breeze, and no glint that comes and goes.
    var isStill = false

    /// `spacing`: 1 in the picture; more where nobody looks at it and hours must pass quickly.
    init(spacing: Double = 1) { grass = PlainsGrass(spacing: spacing) }

    var size: CGSize { grass.size }
    var bends: [PlainsGrass.Bend] { grass.bends }
    var clock: Double { grass.clock }
    /// How many drops are in the air.
    var flying: Int { grass.drops.count }

    static func top(in size: CGSize) -> Double { PlainsGrass.top(in: size) }
    static func moved(_ point: CGPoint, from size: CGSize, to other: CGSize) -> CGPoint {
        PlainsGrass.moved(point, from: size, to: other)
    }
    func scale(at y: Double) -> Double { grass.scale(at: y) }
    func blade(near point: CGPoint, isTall: Bool = true) -> Int? { grass.blade(near: point, isTall: isTall) }
    func root(of blade: Int) -> CGPoint { grass.root(of: blade) }
    func place(on blade: Int, at part: Double) -> (point: CGPoint, angle: Double) { grass.place(on: blade, at: part) }

    /// Grows the meadow for a screen of `size`. One that was there goes on in the new size: its dew and its daisies.
    func lay(_ size: CGSize) {
        guard size != grass.size, size.width > 10 else { return }
        let old = (
            size: grass.size, rows: grass.rows, bends: grass.bends,
            daisies: grass.daisies.map { (daisy: $0, root: grass.blades[$0.blade].root) }
        )
        grass.grow(size)
        guard !old.rows.isEmpty else { return grass.plantDaisies() }
        for (index, row) in grass.rows.enumerated() {
            let before = old.rows[index * old.rows.count / grass.rows.count].blades
            for (place, blade) in row.blades.enumerated() {
                grass.bends[blade].dew = old.bends[before.lowerBound + place * before.count / row.blades.count].dew
            }
        }
        grass.daisies = old.daisies.compactMap { daisy, root in
            grass.blade(near: PlainsGrass.moved(root, from: old.size, to: size), isTall: false).map {
                PlainsGrass.Daisy(blade: $0, open: daisy.open, speed: daisy.speed, left: daisy.left, shown: daisy.shown)
            }
        }
        rings = []
        grass.drops = []
    }

    // MARK: Time

    /// A wave through the grass, from where something landed or let go.
    func ripple(at point: CGPoint, strength: Double) {
        if rings.count > 5 { rings.removeFirst() }
        rings.append(Ring(centre: point, strength: strength))
    }

    /// How much dew was shaken off, in blades.
    func tick(_ seconds: Double, pushes: [Push], child: CGPoint, face: CGPoint, faceReach: Double) -> Int {
        grass.face = (face, faceReach)
        grass.child = child
        if !isStill { grass.clock += seconds }
        let time = grass.clock
        var shed = 0
        for index in rings.indices { rings[index].radius += seconds * 300 }
        rings.removeAll { $0.radius > 250 }
        let gust = isStill ? 0 : 0.55 + 0.45 * sin(time * 0.43)
        for index in grass.blades.indices {
            let blade = grass.blades[index]
            var bend = grass.bends[index]
            // The breeze goes through in long waves.
            let wave = blade.root.x * 0.021 + blade.root.y * 0.013 - time * 1.7 + blade.dice * 0.9
            spring(&bend, blade, breeze: sin(wave) * 0.1 * gust, seconds)
            for ring in rings { swing(&bend, blade, ring, seconds) }
            for push in pushes where press(&bend, blade, push, seconds) && push.shedsDew && bend.dew > 0.25 {
                if bend.dew > 0.6 {
                    shed += 1
                    spray(blade, push.velocity)
                }
                bend.dew = 0
            }
            let square = bend.x * bend.x + bend.y * bend.y
            if square > 1.9 {
                let less = (1.9 / square).squareRoot()
                bend.x *= less
                bend.y *= less
            }
            // Back in about half a minute, each blade in its own time.
            bend.dew = min(1, bend.dew + seconds * (0.02 + 0.035 * blade.dice))
            grass.bends[index] = bend
        }
        follow(seconds)
        openDaisies(seconds, pushes, child)
        return shed
    }

    @inline(__always)
    private func spring(_ bend: inout Bend, _ blade: Blade, breeze: Double, _ seconds: Double) {
        let pull = blade.pace * blade.pace, rub = blade.pace * (blade.isTall ? 0.22 : 0.36)
        bend.speedX += ((blade.lean + breeze - bend.x) * pull - bend.speedX * rub) * seconds
        bend.speedY += (-bend.y * pull - bend.speedY * rub) * seconds
        bend.x += bend.speedX * seconds
        bend.y += bend.speedY * seconds
    }

    @inline(__always)
    private func swing(_ bend: inout Bend, _ blade: Blade, _ ring: Ring, _ seconds: Double) {
        let across = blade.root.x - ring.centre.x, down = (blade.root.y - ring.centre.y) * 1.4
        let far = (across * across + down * down).squareRoot()
        guard abs(far - ring.radius) < 20, far > 1 else { return }
        let kick = ring.strength * 34 * seconds * (1 - ring.radius / 250)
        bend.speedX += across / far * kick * 3
        bend.speedY += down / far * kick * 3
    }

    /// Whether it bent the blade enough to shake it.
    @inline(__always)
    private func press(_ bend: inout Bend, _ blade: Blade, _ push: Push, _ seconds: Double) -> Bool {
        let reach = push.radius * blade.scale, x = blade.root.x, y = blade.root.y
        // The nearest place of its way, so a quick hand leaves no gap.
        let wayX = push.end.x - push.from.x, wayY = push.end.y - push.from.y, length = wayX * wayX + wayY * wayY
        let part = length < 0.01 ? 1 : min(1, max(0, ((x - push.from.x) * wayX + (y - push.from.y) * wayY) / length))
        let across = x - push.from.x - wayX * part, down = (y - push.from.y - wayY * part) * 1.45
        guard abs(across) < reach, abs(down) < reach else { return false }
        let far = (across * across + down * down).squareRoot()
        guard far < reach else { return false }
        let near = 1 - far / reach, press = min(1, near * 2.1) * push.strength
        let speed = (push.velocity.dx * push.velocity.dx + push.velocity.dy * push.velocity.dy).squareRoot()
        let comb = min(1, speed / 260) * 0.85
        let away = far < 0.5 ? (x: blade.lean > 0 ? 1.0 : -1, y: 0.0) : (x: across / far, y: down / far)
        var wishX = away.x * (1.25 - comb * 0.55), wishY = away.y * (1.1 - comb * 0.5) + 0.12
        if speed > 1 {
            wishX += push.velocity.dx / speed * comb
            wishY += push.velocity.dy / speed * comb
        }
        let give = min(1, seconds * 34) * press
        bend.x += (wishX * press + blade.lean * (1 - press) - bend.x) * give
        bend.y += (wishY * press - bend.y) * give
        bend.speedX = bend.speedX * (1 - give) + push.velocity.dx * 0.012 * give
        bend.speedY = bend.speedY * (1 - give) + push.velocity.dy * 0.012 * give
        return press > 0.3
    }

    private func spray(_ blade: Blade, _ velocity: CGVector) {
        guard grass.drops.count < 170, grass.random() < (blade.hasDrop ? 0.75 : 0.16) else { return }
        let scale = blade.scale, way = (grass.random() - 0.5) * 150
        let drop = PlainsGrass.Drop(
            x: blade.root.x, y: blade.root.y - blade.height * 0.8,
            speedX: velocity.dx * (0.15 + grass.random() * 0.3) + way * scale,
            speedY: (min(0, velocity.dy * 0.2) - 95 - grass.random() * 150) * scale, ground: blade.root.y - 4 * scale,
            width: (2.2 + grass.random() * 2.8) * scale
        )
        // One whose way goes by the child's face never leaves the grass.
        for step in 0...14 {
            let after = Double(step) * 0.07, y = drop.y + drop.speedY * after + 215 * after * after
            if y > drop.ground + 10 { break }
            if grass.dry(drop.x + drop.speedX * after, y) < 1 { return }
        }
        grass.drops.append(drop)
    }

    private func follow(_ seconds: Double) {
        for index in grass.drops.indices {
            grass.drops[index].speedY += 430 * seconds
            grass.drops[index].x += grass.drops[index].speedX * seconds
            grass.drops[index].y += grass.drops[index].speedY * seconds
        }
        let grass = grass
        self.grass.drops.removeAll { ($0.speedY > 0 && $0.y > $0.ground) || grass.dry($0.x, $0.y) <= 0 }
    }

    /// They open where he strokes, and close again by themselves.
    private func openDaisies(_ seconds: Double, _ pushes: [Push], _ child: CGPoint) {
        let reach = 100 * grass.scale(at: child.y)
        for index in grass.daisies.indices {
            let root = grass.blades[grass.daisies[index].blade].root
            let isStroked = pushes.contains { push in
                push.shedsDew && hypot(root.x - push.end.x, (root.y - push.end.y) * 1.3) < push.radius * 1.15
            }
            var daisy = grass.daisies[index]
            daisy.left = (isStroked ? 26 : daisy.left) - seconds
            // No flower within the child's reach: it ducks into the grass until the child has gone.
            let isNear = hypot(root.x - child.x, root.y - child.y) < reach
            daisy.shown += ((isNear ? 0 : 1) - daisy.shown) * (1 - exp(-seconds * (isNear ? 7 : 1.5)))
            let wish = daisy.left > 0 ? 1.0 : 0, pull = (wish - daisy.open) * (wish > 0 ? 60 : 4)
            daisy.speed += (pull - daisy.speed * (wish > 0 ? 8 : 4)) * seconds
            daisy.open += daisy.speed * seconds
            grass.daisies[index] = daisy
        }
    }
}
