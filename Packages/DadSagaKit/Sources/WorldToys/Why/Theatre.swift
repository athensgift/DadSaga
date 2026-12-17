import CoreGraphics
import HeroArt
import Observation

/// The shadow theatre: no words, no steps and no end. What he lets go of in the light comes alive on the wall.
/// Safe as ADR-0144 §5 has it: nothing is ever on, over or against the light, and the child stays in its bed.
///
/// Here are its state and the order of a frame; each part of the room moves in an extension of its own.
@MainActor @Observable
final class Theatre: Toy {
    struct Scene {
        var pieces: [Piece] = []
        /// The last one is at his finger while it is on the wall.
        var birds: [Bird] = []
        var marks: [Mark] = []
        var child = WhyToyChild.Pose()
        /// Seconds played, for the faces, and for all that moves by itself: that stands still with Reduce Motion.
        var time = 0.0, airTime = 0.0
        /// The room's one beat, in radians.
        var beat = 0.0
        /// How open the owl's eyes are.
        var eyes = [1.0, 1.0]
        var hint: TouchHint?
    }

    /// What is under his finger. `friend` is the owl or the child.
    enum Holding { case toy(Int, grip: CGPoint), bird, shadow, friend }

    struct Finger {
        let start: CGPoint
        var point: CGPoint
        var holding: Holding
        var held = 0.0
        var hasMoved = false
    }

    var scene = Scene()
    @ObservationIgnored var tap: (Tap) -> Void = { _ in }
    @ObservationIgnored var isCalm = false { didSet { onlooker.isCalm = isCalm } }
    /// Set by the picture, as it knows the screen.
    @ObservationIgnored var room = Room(CGSize(width: Room.narrowest, height: Room.height)) {
        didSet { if room != oldValue { settle() } }
    }

    /// From 0 up to 1.
    @ObservationIgnored let chance: () -> Double
    @ObservationIgnored var bodies: [PieceBody] = []
    @ObservationIgnored var finger: Finger?
    @ObservationIgnored var onlooker = Onlooker()
    /// Birds that have left his hand: where each sits in the tree, `nil` for one that flies away.
    @ObservationIgnored var perches: [Int?] = []
    /// Shed in this frame; they join the picture with the next step of the air.
    @ObservationIgnored var fresh: [Mark] = []
    @ObservationIgnored var touches = 0
    @ObservationIgnored var flapped = 0
    @ObservationIgnored var wink = 9.0
    @ObservationIgnored var hasFlown = false
    @ObservationIgnored private var idle = 1.2

    init(chance: @escaping () -> Double = { .random(in: 0..<1) }) {
        self.chance = chance
        bodies = Prop.allCases.map { PieceBody(home: room.homes($0)) }
        scene.pieces = Prop.allCases.map { Piece(prop: $0, place: room.homes($0)) }
    }

    /// The same toys in a room of another width.
    private func settle() {
        for prop in Prop.allCases where isLit(prop.rawValue) {
            bodies[prop.rawValue].goal = free(prop, near: bodies[prop.rawValue].goal) ?? room.homes(prop)
        }
        for prop in Prop.allCases where !isLit(prop.rawValue) {
            bodies[prop.rawValue].goal = room.homes(prop)
            if scene.time == 0 {
                bodies[prop.rawValue].place = PointSpring(room.homes(prop))
                bodies[prop.rawValue].last = room.homes(prop)
            }
        }
    }

    // MARK: His finger

    func touch(at point: CGPoint) {
        idle = 0
        guard var finger else {
            self.finger = Finger(start: point, point: point, holding: take(at: point))
            return
        }
        finger.point = point
        if far(point, finger.start) > 12, !finger.hasMoved {
            finger.hasMoved = true
            // Out of the shadow he touched comes a bird.
            if case .shadow = finger.holding {
                finger.holding = .bird
                hatch(at: point)
            }
        }
        self.finger = finger
    }

    func lift() {
        guard let finger else { return }
        self.finger = nil
        letGo(finger)
    }

    func lose() {
        guard let finger else { return }
        self.finger = nil
        cancel(finger)
    }

    // MARK: Time

    func tick(_ seconds: Double) {
        guard seconds > 0 else { return }
        let step = min(seconds, 1 / 20), air = isCalm ? 0 : step
        var next = scene
        next.time += step
        next.airTime += air
        idle += step
        wink += step
        finger?.held += step
        let music = next.pieces[Prop.box.rawValue].figure.life * next.pieces[Prop.box.rawValue].light
        next.beat += air * 2 * .pi * mix(0.72, 1, music)
        for index in next.pieces.indices { move(index, step, &next) }
        meet(next)
        spread(step, next)
        for index in next.pieces.indices { live(index, music, step, &next) }
        // Who carries comes before who is carried.
        for prop in Prop.carriersFirst { cast(prop.rawValue, step, &next) }
        fly(step, &next)
        drift(step, &next)
        next.child = onlooker.watch(next, finger?.holding, in: room, chance: chance, step)
        let blink = ease(wink, 0, 0.09) * (1 - ease(wink, 0.34, 0.5))
        let doze = next.time.truncatingRemainder(dividingBy: 5.3) < 0.16 ? 0.1 : 1
        next.eyes = [doze, doze * (1 - blink)]
        next.hint = hint(next)
        scene = next
    }

    /// Left alone: a ring round a toy on the rug; with something in the light already, now and then on the wall, for his hand.
    private func hint(_ next: Scene) -> TouchHint? {
        guard idle > 3, finger == nil else { return nil }
        let wait = idle - 3, part = (wait / 1.9).truncatingRemainder(dividingBy: 1), turn = Int(wait / 1.9)
        let rug = next.pieces.filter { $0.place.y > Room.rug }
        if rug.count < Prop.allCases.count, turn % 4 == 1 || rug.isEmpty, !hasFlown || rug.isEmpty {
            return TouchHint(place: CGPoint(x: room.width * 0.5, y: 120), part: part, size: 1.4, isStill: isCalm)
        }
        // The teddy first: everybody knows what to do with one.
        guard let toy = rug.first(where: { $0.prop == .teddy }) ?? rug.first else { return nil }
        return TouchHint(place: toy.place.moved(0, toy.prop == .stick ? -8 : -32), part: part, size: 1, isStill: isCalm)
    }
}
