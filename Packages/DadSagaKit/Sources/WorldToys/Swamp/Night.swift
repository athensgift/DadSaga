import CoreGraphics
import Foundation
import HeroArt
import Observation

/// The night in the Swamp with no words, no steps and no end: his finger carries the two of them, even swaying brings the
/// sleep, and then the night itself is the toy. Safe as ADR-0133 has it: whatever the finger does, the sway has a top
/// speed and width, and the baby's head is always held; the cot is flat and holds only the baby, on its back.
///
/// What each part of the night does is in its own `Night+….swift`; what each remembers, in `NightParts.swift`.
@MainActor @Observable
final class Night: Toy {
    /// What is drawn, the one thing the picture reads: `scene` as it was at the end of the last tick.
    private(set) var shown = SwampLullaby()
    @ObservationIgnored var scene = SwampLullaby()
    @ObservationIgnored var tap: (Tap) -> Void = { _ in }
    @ObservationIgnored var isCalm = false {
        didSet {
            guard isCalm, !oldValue else { return }
            tilt.stop()
            fish.speed = .zero
        }
    }
    @ObservationIgnored let tilt = Tilt()
    @ObservationIgnored var visible = CGRect(x: 0, y: 0, width: 390, height: 567)

    @ObservationIgnored var finger: Finger?
    @ObservationIgnored var fingerSpeed = 0.0
    /// Where the finger was at the last tick.
    @ObservationIgnored var seen = CGPoint.zero
    @ObservationIgnored var idle = 1.2
    @ObservationIgnored var rocking = Rocking()
    @ObservationIgnored var bedtime = Bedtime()
    @ObservationIgnored var faces = Faces()
    @ObservationIgnored var frogs = [Frog(pad: 1), Frog(pad: 3), Frog(pad: 4)]
    /// Whose turn it is to sing.
    @ObservationIgnored var singer = 0
    @ObservationIgnored var padSpeeds: [Double]
    @ObservationIgnored var flies: [Firefly]
    @ObservationIgnored var sky = Sky()
    @ObservationIgnored var fish = Swim()
    /// How long the quiet sign has been calling him.
    @ObservationIgnored var calling = 0.0
    @ObservationIgnored let chance: (ClosedRange<Double>) -> Double
    @ObservationIgnored private var lastID = 0

    /// - Parameter chance: a number from anywhere in the range; a test gives its own.
    init(chance: @escaping (ClosedRange<Double>) -> Double = { .random(in: $0) }) {
        self.chance = chance
        let pads: [SwampLullaby.Pad] = [
            .init(x: 44, y: 503, size: 0.8), .init(x: 104, y: 541, size: 1.08), .init(x: 190, y: 510, size: 0.82),
            .init(x: 268, y: 543, size: 1.1), .init(x: 346, y: 508, size: 0.9),
            // Only where the screen is tall.
            .init(x: 60, y: 606, size: 1.15), .init(x: 190, y: 598, size: 1.1), .init(x: 322, y: 612, size: 1.2)
        ]
        let homes: [CGPoint] = [
            (36, 236), (214, 196), (16, 296), (246, 246), (330, 206), (212, 120), (30, 150), (362, 160), (250, 300), (232, 64),
            (20, 372), (340, 316), (132, 486), (300, 494), (226, 530), (60, 560)
        ].map { CGPoint(x: $0.0, y: $0.1) }
        padSpeeds = pads.map { _ in 0 }
        flies = homes.map { Firefly(home: $0) }
        scene.pads = pads
        scene.frogs = zip(frogs, [1.02, 1.1, 0.8]).enumerated().map { index, frog in
            .init(x: pads[frog.0.pad].x, y: pads[frog.0.pad].y, size: frog.1, tone: index)
        }
        scene.flies = homes.map { .init(x: $0.x, y: $0.y) }
    }

    // MARK: Time

    func tick(_ seconds: Double) {
        let step = min(seconds, 1 / 20)
        guard step > 0 else { return }
        scene.time += step
        idle += step
        if !isCalm {
            scene.drift += step
            tilt.read(step)
        }
        if tilt.moving > 0.4 { idle = 0 }
        follow(step)
        let parts = max(1, Int((step * 240).rounded(.up)))
        for _ in 0..<parts { sway(step / Double(parts)) }
        feelTurns()
        carry(step)
        sleep(step)
        moveFaces(step)
        moveFrogs(step)
        movePads(step)
        glow(step)
        swim(step)
        fade(step)
        call(step)
        shown = scene
    }

    /// Something begins at `point`, and fades.
    func mark(_ marks: inout [SwampLullaby.Mark], _ point: CGPoint, _ size: Double) {
        marks.append(.init(id: nextID(), x: point.x, y: point.y, size: size))
    }

    func nextID() -> Int {
        lastID += 1
        return lastID
    }

    private func fade(_ step: Double) {
        for index in scene.rings.indices { scene.rings[index].age += step / 1.9 }
        scene.rings.removeAll { $0.age >= 1 }
        for index in scene.glints.indices { scene.glints[index].age += step / 0.8 }
        scene.glints.removeAll { $0.age >= 1 }
        for index in scene.stars.indices { scene.stars[index].age += step / 3.2 }
        scene.stars.removeAll { $0.age >= 1 }
        sky.sinceFalling += step
        scene.falling?.age += step / 1.8
        if let falling = scene.falling, falling.age >= 1 { scene.falling = nil }
    }

    // MARK: Places

    var isHolding: Bool { !scene.isInCot }
    var isCarrying: Bool { finger?.grip == .carrying }
    var dadX: Double { SwampLullaby.dadHome + (SwampLullaby.dadAtCot - SwampLullaby.dadHome) * scene.near }

    func isOnBaby(_ point: CGPoint) -> Bool {
        if scene.isInCot { return point.x > 236 && point.x < 376 && point.y > 340 && point.y < 416 }
        guard scene.carried < 0.1 else { return false }
        return hypot(point.x - (dadX - 44 + scene.lag * 16), point.y - 320) < 36
    }

    func isOnDad(_ point: CGPoint) -> Bool {
        abs(point.x - dadX - scene.sway * 14) < 62 && point.y > 160 && point.y < 450
    }

    func isByTheCot(_ point: CGPoint) -> Bool {
        (point.x > 180 && point.x < 388 && point.y > 318 && point.y < 455) || isOnDad(point)
    }

    func isWater(_ point: CGPoint) -> Bool {
        point.y > 482 || (point.y > 262 && point.y < 400 && !isOnDad(point) && !isByTheCot(point))
    }

    /// The nearest of what lies so `far`, if any is within `reach`.
    func nearest(_ far: [Double], within reach: Double) -> Int? {
        guard let least = far.min(), least < reach else { return nil }
        return far.firstIndex(of: least)
    }
}
