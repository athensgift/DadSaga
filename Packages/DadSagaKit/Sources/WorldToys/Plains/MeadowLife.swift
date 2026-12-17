import CoreGraphics
import HeroArt

/// The animals his hand wakes. Each comes out of the grass, does its one thing and goes; none is caught, and none comes
/// within the child's reach.
@MainActor
struct MeadowLife {
    private var animals: [MeadowAnimal] = []
    private(set) var pushes: [PlainsTurf.Push] = []
    private var stroked = 0.0
    private var next = 130.0
    private var turnOf = 0
    private var lastID = 0
    private var chance = MeadowChance()

    /// No more than these at once.
    static let most = 4
    var critters: [PlainsCritter] { animals.map(\.critter) }

    private static let order: [PlainsCritter.Kind] = [
        .ladybird, .butterfly, .snail, .grasshopper, .hedgehog, .butterfly, .ladybird, .snail, .butterfly, .grasshopper
    ]

    /// The meadow has a new size: each goes on from where it was, out of the child's reach there too.
    mutating func move(from old: CGSize, in turf: PlainsTurf, child: CGPoint) {
        for index in animals.indices { animals[index].move(from: old, in: turf, child: child) }
    }

    mutating func stroke(_ units: Double) { stroked += units }

    mutating func tick(_ seconds: Double, _ around: MeadowAround) {
        pushes = []
        if stroked > next, animals.count < Self.most, let finger = around.finger { wake(finger, around) }
        for index in animals.indices { animals[index].tick(seconds, around, &chance, &pushes) }
        animals.removeAll { $0.isLeaving && $0.critter.shown <= 0 }
    }

    private mutating func wake(_ finger: Meadow.Touch, _ around: MeadowAround) {
        let kind = Self.order[turnOf % Self.order.count]
        let turf = around.turf, size = turf.size, child = around.kid.pose.place
        let turn = chance.next() < 0.5 ? -1.0 : 1
        // Well out of the child's reach.
        let keep = (kind == .snail ? 175.0 : 140) * turf.scale(at: child.y)
        var spot = spot(behind: finger, turn)
        if meadowGap(spot, child) < keep { spot.x = child.x + (child.x > size.width / 2 ? -keep : keep) }
        spot = CGPoint(
            x: min(size.width - 46, max(46, spot.x)), y: min(size.height - 30, max(PlainsTurf.top(in: size) + 34, spot.y))
        )
        guard meadowGap(spot, child) > keep * 0.85 || kind == .hedgehog else { return }
        guard kind != .hedgehog || !animals.contains(where: { $0.critter.kind == .hedgehog }) else { return }
        // A ladybird's blade is out of the child's reach too.
        let blade = kind == .ladybird ? turf.blade(near: spot) : nil
        guard kind != .ladybird || blade.map({ meadowGap(turf.root(of: $0), child) > keep * 0.85 }) == true else { return }
        turnOf += 1
        stroked = 0
        next = 300 + chance.next() * 260
        lastID += 1
        var animal = MeadowAnimal(critter: PlainsCritter(id: lastID, kind: kind, ground: spot))
        animal.critter.look = lastID
        animal.critter.side = (kind == .snail ? spot.x < size.width / 2 : spot.x > child.x) ? 1 : -1
        switch kind {
        case .ladybird: animal.blade = blade
        case .hedgehog:
            animal.critter.side = chance.next() < 0.5 ? -1 : 1
            animal.critter.ground = CGPoint(
                x: animal.critter.side > 0 ? -50 : size.width + 50, y: MeadowAnimal.hedgehogRow(in: turf, child: child)
            )
            animal.critter.shown = 1
        default: break
        }
        animals.append(animal)
        around.tap(.light(0.6))
    }

    /// Where his hand has just been, to one side of its way.
    private func spot(behind finger: Meadow.Touch, _ turn: Double) -> CGPoint {
        let speed = max(1, finger.speed), back = 34.0
        return CGPoint(
            x: finger.point.x - finger.velocity.dx / speed * back - finger.velocity.dy / speed * 26 * turn,
            y: finger.point.y - finger.velocity.dy / speed * back + finger.velocity.dx / speed * 26 * turn
        )
    }
}
