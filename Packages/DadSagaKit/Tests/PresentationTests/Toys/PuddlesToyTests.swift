import CoreGraphics
import HeroArt
import Testing
@testable import WorldToys

@MainActor
@Suite("The puddles, played")
struct PuddlesToyTests {
    private let yard = Yard()
    private let frame = 1.0 / 120

    // MARK: A touch answers

    @Test("Given a tap on a puddle, then they hop into it and the water flies; a longer press throws more")
    func hops() {
        tap(at: spot(0.5, 0.1))
        yard.tick(frame)
        #expect(isHopping)
        pass(1)
        #expect(yard.scene.child == spot(0.5, 0.1) && yard.scene.puddles[3].fill < 1)
        #expect(yard.thrown == nil, "a small one stays in the yard")
        press(at: spot(0.5, 0.1), seconds: 1.2)
        pass(1)
        #expect(yard.thrown?.strength == 3)
    }

    @Test("Given several quick taps while they are in the air, then the last one is hopped")
    func lastTapCounts() {
        tap(at: spot(0.2, 0.4))
        yard.tick(frame)
        for puddle in [spot(0.8, 0.26), spot(0.5, 0.1), spot(0.62, 0.46)] {
            tap(at: puddle)
            yard.tick(frame)
        }
        #expect(isHopping)
        pass(2)
        #expect(yard.scene.child == spot(0.62, 0.46))
    }

    @Test("Given a finger down, moved and up within one frame, then they go to where it let go")
    func quickPull() {
        yard.touch(at: NoLandYard.point(of: spot(0.3, 0.2)))
        lift(at: spot(0.75, 0.35))
        pass(3)
        #expect(away(yard.scene.child, spot(0.75, 0.35)) < 0.02)
    }

    @Test("Given a finger that is pressed, or that they run after, when the system takes it, then nothing comes of it")
    func loses() {
        yard.touch(at: NoLandYard.point(of: spot(0.8, 0.26)))
        pass(1)
        yard.lose()
        pass(0.5)
        #expect(yard.scene.child == spot(0.36, 0.2) && yard.scene.pair == .standing && yard.scene.waters.isEmpty)

        yard.touch(at: NoLandYard.point(of: spot(0.4, 0.2)))
        yard.touch(at: NoLandYard.point(of: spot(0.9, 0.2)))
        pass(0.1)
        yard.lose()
        pass(2)
        #expect(yard.scene.child.x < 0.6 && yard.scene.pair == .standing)
    }

    @Test("Given an hour of any touches, when he taps, then they hop")
    func anHour() {
        var chance = Chance(seed: 7)
        for _ in 0..<3600 * 30 {
            touchAnyhow(&chance, every: 12)
            yard.tick(1.0 / 30)
        }
        yard.lose()
        pass(10)
        tap(at: spot(0.2, 0.4))
        yard.tick(frame)
        #expect(isHopping || yard.scene.child == spot(0.2, 0.4))
        pass(1)
        #expect(yard.scene.child == spot(0.2, 0.4))
    }

    // MARK: What always holds (ADR-0143 §5)

    @Test("Given a frantic finger, then they stay side by side in the yard, on the house side of the fence",
          arguments: [1, 2, 3, 4] as [UInt64])
    func limits(seed: UInt64) {
        var chance = Chance(seed: seed)
        for _ in 0..<60 * 120 {
            touchAnyhow(&chance, every: 9)
            yard.tick(frame)
            let scene = yard.scene
            #expect((0.08...0.92).contains(scene.child.x) && (0...0.58).contains(scene.child.y))
            #expect((-1...1).contains(scene.across))
        }
        yard.lose()
        pass(3)
        #expect(abs(yard.scene.across) == 1)
    }

    @Test("Given big hops as fast as they come, and the goat's, then the glass is splashed often, but once a second at most")
    func splashesOnTheGlass() {
        var splashes: [Int] = [], last: Int?
        let puddles = yard.scene.puddles.map(\.spot)
        for count in 0..<60 * 120 {
            // From one puddle to the next, since each turns to mud for a while.
            let puddle = puddles[count / 110 % puddles.count]
            // Held for just long enough that a hop is a big one, and again as soon as they land: under a second apart.
            if count % 110 == 0 { yard.touch(at: NoLandYard.point(of: puddle)) }
            if count % 110 == 59 { lift(at: puddle) }
            if count % 600 == 599 { tap(at: spot(1.045, 0.875)) }
            yard.tick(frame)
            if yard.thrown?.id != last {
                last = yard.thrown?.id
                splashes.append(count)
            }
        }
        #expect(splashes.count > 30, "\(splashes.count)")
        #expect(zip(splashes, splashes.dropFirst()).allSatisfy { $1 - $0 >= 119 })
    }

    @Test("Given a big splash right after another, then its water reaches the glass too, a little later")
    func lateWater() {
        press(at: spot(0.5, 0.1), seconds: 0.5)
        pass(0.6)
        let first = yard.thrown
        #expect(first?.strength == 2)
        tap(at: spot(1.045, 0.875))
        // The goat lands within the second.
        pass(0.55)
        #expect(yard.thrown?.id == first?.id)
        pass(0.5)
        #expect(yard.thrown?.strength == 4)
    }

    @Test("Given a tap on the goat, then it hops into its own puddle, and they stay where they are")
    func goat() {
        tap(at: spot(1.045, 0.875))
        pass(0.3)
        guard case .goingIn = yard.scene.goat else { return #expect(Bool(false), "\(yard.scene.goat)") }
        #expect(yard.scene.child == spot(0.36, 0.2) && yard.scene.goatFill == 1)
        pass(12)
        #expect(yard.scene.goat == .watching)
    }

    // MARK: Reduce Motion

    @Test("Given Reduce Motion, then no hop leaves the ground, and an untouched yard is one still picture")
    func calm() {
        yard.isCalm = true
        press(at: spot(0.5, 0.1), seconds: 1.2)
        while yard.scene.child != spot(0.5, 0.1) {
            yard.tick(frame)
            #expect(yard.scene.jump == 0)
        }
        pass(40)
        let still = yard.scene
        #expect(still.calling != nil, "a puddle still calls")
        for _ in 0..<240 {
            yard.tick(frame)
            #expect(yard.scene == still)
        }
        yard.isCalm = false
        yard.tick(frame)
        #expect(yard.scene.jump == 1)
    }

    // MARK: His finger

    private var isHopping: Bool { if case .hopping = yard.scene.pair { true } else { false } }

    private func spot(_ x: Double, _ y: Double) -> NoLandYard.Spot { .init(x: x, y: y) }

    private func away(_ one: NoLandYard.Spot, _ other: NoLandYard.Spot) -> Double { hypot(one.x - other.x, one.y - other.y) }

    private func tap(at spot: NoLandYard.Spot) {
        yard.touch(at: NoLandYard.point(of: spot))
        lift(at: spot)
    }

    /// As the screen tells it: a touch where it let go, the lift, and the end.
    private func lift(at spot: NoLandYard.Spot) {
        yard.touch(at: NoLandYard.point(of: spot))
        yard.lift()
        yard.lose()
    }

    private func press(at spot: NoLandYard.Spot, seconds: Double) {
        yard.touch(at: NoLandYard.point(of: spot))
        pass(seconds)
        lift(at: spot)
    }

    private func pass(_ seconds: Double) {
        for _ in 0..<Int((seconds / frame).rounded()) { yard.tick(frame) }
    }

    /// Any touch, once in so many frames on average: down or moved, let go, or taken away.
    private func touchAnyhow(_ chance: inout Chance, every frames: Int) {
        let point = CGPoint(x: Double.random(in: -60...450, using: &chance), y: Double.random(in: -40...400, using: &chance))
        switch Int.random(in: 0..<frames * 4, using: &chance) {
        case 0, 1: yard.touch(at: point)
        case 2: yard.lift()
        case 3: if Bool.random(using: &chance) { yard.lose() }
        default: break
        }
    }
}

/// The same chance every time (SplitMix64).
private struct Chance: RandomNumberGenerator {
    private var state: UInt64

    init(seed: UInt64) { state = seed }

    mutating func next() -> UInt64 {
        state &+= 0x9E37_79B9_7F4A_7C15
        var mixed = state
        mixed = (mixed ^ (mixed >> 30)) &* 0xBF58_476D_1CE4_E5B9
        mixed = (mixed ^ (mixed >> 27)) &* 0x94D0_49BB_1331_11EB
        return mixed ^ (mixed >> 31)
    }
}
