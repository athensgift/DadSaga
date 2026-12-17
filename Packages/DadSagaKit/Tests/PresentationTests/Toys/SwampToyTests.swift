import CoreGraphics
import Foundation
import Testing
@testable import HeroArt
@testable import WorldToys

/// ADR-0146 §7: whatever his finger does, the two are safe.
@MainActor
@Suite("The Swamp's toy")
struct SwampToyTests {
    private static let chest = CGPoint(x: 110, y: 320), frame = 1.0 / 120
    private let night: Night

    init() {
        var chance = Chance(seed: 3)
        night = Night { Double.random(in: $0, using: &chance) }
    }

    // MARK: His hand

    @Test("Given the most frantic finger and phone, when a minute passes, then the sway keeps its limits")
    func frantic() {
        var chance = Chance(seed: 11)
        for _ in 0..<60 * 120 {
            let sway = night.scene.sway, lag = night.scene.lag, sleep = night.scene.sleep
            meddle(&chance, every: 2)
            night.tilt.feel(side: .random(in: -1...1, using: &chance), jolt: .random(in: 0...3, using: &chance), Self.frame)
            night.tick(Self.frame)
            let scene = night.scene
            #expect(abs(scene.sway) <= 1.05 && abs(scene.sway - sway) <= 2.3 * Self.frame + 1e-9)
            #expect(abs(scene.lag) <= 1.25 && abs(scene.lag - lag) <= 2.8 * Self.frame + 1e-9)
            #expect((-0.5...1.8).contains(scene.dip))
            #expect(scene.sleep - sleep <= Self.frame / 16 + 1e-9)
        }
    }

    @Test("Given he rocks harder, then the baby never sleeps sooner than in a quarter of a minute, and shaken not at all")
    func harder() {
        var seconds: [Double] = []
        for turn in [1.5, 2.5, 5, 9] {
            let night = Night()
            var time = 0.0
            while night.scene.sleep < 1, time < 60 {
                time += Self.frame
                night.touch(at: CGPoint(x: 195 + 95 * sin(time * turn), y: 350))
                night.tick(Self.frame)
            }
            seconds.append(time)
        }
        let isGentle = seconds.allSatisfy { $0 >= 16 && $0 < 60 }
        #expect(isGentle, "\(seconds)")
        let night = Night()
        for index in 0..<30 * 120 {
            night.touch(at: CGPoint(x: 195 + 130 * sin(Double(index) * Self.frame * 19), y: 350))
            night.tick(Self.frame)
        }
        #expect(night.scene.sleep == 0 && night.scene.alert > 0.5)
    }

    @Test("Given an hour of touches, losses and waiting, when he touches again, then it answers at once")
    func hour() {
        var chance = Chance(seed: 5)
        for _ in 0..<60 * 60 * 20 {
            meddle(&chance, every: 12)
            night.tick(1.0 / 20)
        }
        night.lift()
        var taps = 0
        night.tap = { _ in taps += 1 }
        night.touch(at: CGPoint(x: 200, y: 60))
        #expect(taps == 1 && night.scene.stars.last?.age == 0)
        night.lift()
        let drawn = [night.scene.sway, night.scene.dip, night.scene.fish.x, night.scene.fish.y]
            + night.scene.flies.flatMap { [$0.x, $0.y, $0.glow] } + night.scene.frogs.flatMap { [$0.x, $0.y, $0.stretch] }
        let isFinite = drawn.allSatisfy(\.isFinite)
        #expect(isFinite)
        #expect(night.scene.rings.count <= 14)
    }

    // MARK: Down to the cot

    @Test("Given a sleeping baby, when he sways along a slant and lets go anywhere, then it stays in his arms",
          arguments: [-45.0, -30, -15, 0, 15, 30, 45], [2.5, 5])
    func slantingSway(slant: Double, turn: Double) {
        putToSleep()
        for rest in 0..<12 {
            let start = CGPoint(x: 195, y: 350)
            for index in 0..<(200 + rest * 13) {
                let far = 95 * sin(Double(index) * Self.frame * turn), way = slant * .pi / 180
                night.touch(at: CGPoint(x: start.x + far * cos(way), y: start.y + far * sin(way)))
                night.tick(Self.frame)
            }
            night.lift()
            pass(2) { #expect(night.scene.carried == 0 && !night.scene.isInCot) }
        }
    }

    @Test("Given a sleeping baby, when he pulls down shortly and quickly, then it is laid down, however few frames saw it",
          arguments: [0, 1, 6])
    func quickPull(frames: Int) {
        putToSleep()
        pull(from: Self.chest, by: 50, frames: frames)
        pass(3)
        #expect(night.scene.isInCot && night.scene.carried > 0.998)
    }

    @Test("Given a sleeping baby, when his finger follows the quiet sign at its pace, then the baby is laid in the cot")
    func followTheSign() throws {
        putToSleep()
        var path: [CGPoint] = []
        for _ in 0..<Int(10 / Self.frame) where path.count < Int(2.2 / Self.frame) {
            night.tick(Self.frame)
            if (0.5...2.7).contains(night.calling), let sign = night.scene.call?.point { path.append(sign) }
        }
        try #require(path.count > 100 && !night.scene.isInCot)
        for point in path {
            night.touch(at: point)
            night.tick(Self.frame)
        }
        night.lift()
        pass(3)
        #expect(night.scene.isInCot)
    }

    @Test("Given a baby that is awake, when he pulls down all the way, then it stays in his arms")
    func awake() {
        pull(from: Self.chest, by: 200, frames: 60)
        pass(3) { #expect(!night.scene.isInCot) }
        #expect(night.scene.carried == 0)
    }

    @Test("Given any touches, then the baby is laid down only drowsy, only after his pull, and is always held until then")
    func onlyByHisHand() {
        var chance = Chance(seed: 23), laid = 0
        for _ in 0..<150 {
            putToSleep(to: .random(in: 0.5...1, using: &chance))
            let before = night.scene.isInCot
            let isPull = Bool.random(using: &chance)
            let way = isPull ? CGFloat.random(in: -200...200, using: &chance) : 0
            pull(from: Self.chest, by: way, frames: .random(in: 0...40, using: &chance))
            if Bool.random(using: &chance) { meddle(&chance, every: 1) }
            var wasIn = before
            pass(2) {
                let scene = night.scene
                if scene.isInCot, !wasIn {
                    laid += 1
                    #expect(isPull && way > 0 && scene.sleep > 0.66)
                }
                if !scene.isInCot { #expect(scene.hands == 1) }
                wasIn = scene.isInCot
            }
            night.lift()
            takeUp()
        }
        #expect(laid > 10)
    }

    @Test("Given it is on its way down, when he pulls it up again, then it comes back to his chest")
    func touchDuringTheWay() {
        putToSleep()
        pull(from: Self.chest, by: 80, frames: 2)
        pass(0.5)
        #expect(night.scene.carried > 0.1)
        pull(from: CGPoint(x: 200, y: 330), by: -150, frames: 0)
        pass(3) { #expect(!night.scene.isInCot) }
        #expect(night.scene.carried == 0)
    }

    @Test("Given it wakes on its way down, then it comes back to his chest")
    func wokenOnTheWay() {
        putToSleep(to: 0.7)
        pull(from: Self.chest, by: 80, frames: 2)
        pass(0.2)
        night.scene.sleep = 0.3
        pass(3) { #expect(!night.scene.isInCot) }
        #expect(night.scene.carried == 0)
    }

    @Test("Given it sleeps in the cot, when he pulls up quickly, then he takes it in his arms")
    func takenUp() {
        putToSleep()
        pull(from: Self.chest, by: 80, frames: 0)
        pass(5)
        #expect(night.scene.isInCot)
        pull(from: CGPoint(x: 280, y: 380), by: -60, frames: 0)
        pass(5)
        #expect(!night.scene.isInCot && night.scene.carried == 0)
    }

    // MARK: A touch the system takes away

    @Test("Given he is laying it down, when the system takes the touch away, then it goes back to his chest",
          arguments: [0.05, 0.6, 2])
    func lost(after seconds: Double) {
        putToSleep()
        night.touch(at: Self.chest)
        night.touch(at: CGPoint(x: Self.chest.x, y: Self.chest.y + 200))
        // Any longer, and it would lie on the sheet already.
        pass(min(seconds, 1.4))
        #expect(!night.scene.isInCot)
        night.lose()
        pass(3) { #expect(!night.scene.isInCot) }
        #expect(night.scene.carried == 0)
    }

    @Test("Given it lies in the cot, when the system takes a pull up away, then it is let be")
    func lostFromTheCot() {
        putToSleep()
        pull(from: Self.chest, by: 80, frames: 0)
        pass(5)
        night.touch(at: CGPoint(x: 280, y: 380))
        night.touch(at: CGPoint(x: 280, y: 250))
        pass(0.1)
        night.lose()
        pass(3) { #expect(night.scene.isInCot) }
    }

    // MARK: Reduce Motion

    @Test("Given Reduce Motion, when nobody touches it, then nothing moves but the faces; a touch still answers")
    func calm() {
        night.isCalm = true
        pass(2)
        let before = night.scene
        pass(20) { #expect(night.scene.kick < 0.001 && night.scene.breath == 0) }
        let after = night.scene
        func places(_ scene: SwampLullaby) -> [Double] {
            [scene.drift, scene.fish.x, scene.fish.y, scene.fish.angle, scene.fish.tail]
                + scene.flies.flatMap { [$0.x, $0.y] } + scene.pads.flatMap { [$0.dip, $0.tilt] }
                + scene.frogs.flatMap { [$0.x, $0.y, $0.height] }
        }
        let isStill = zip(places(before), places(after)).allSatisfy { abs($0 - $1) < 0.2 }
        #expect(isStill)
        var taps = 0
        night.tap = { _ in taps += 1 }
        let frog = after.frogs[1]
        pull(from: CGPoint(x: frog.x, y: frog.y - 10), by: 0, frames: 1)
        #expect(taps > 0)
        pass(1) { #expect(night.scene.frogs[1].height == 0 && night.scene.frogs[1].x == frog.x) }
    }

    // MARK: Playing

    private func pass(_ seconds: Double, _ check: () -> Void = {}) {
        for _ in 0..<Int(seconds / Self.frame) {
            night.tick(Self.frame)
            check()
        }
    }

    private func putToSleep(to sleep: Double = 1) {
        for index in 0..<60 * 120 where night.scene.sleep < sleep {
            night.touch(at: CGPoint(x: 195 + 95 * sin(Double(index) * Self.frame * 2.5), y: 350))
            night.tick(Self.frame)
        }
        night.lift()
        pass(0.5)
    }

    /// The finger lands, is seen at `frames` places on its way, and lets go, as `ToySession` tells it.
    private func pull(from start: CGPoint, by way: Double, frames: Int) {
        night.touch(at: start)
        for index in 0..<frames {
            night.touch(at: CGPoint(x: start.x, y: start.y + way * Double(index + 1) / Double(frames + 1)))
            night.tick(Self.frame)
        }
        night.touch(at: CGPoint(x: start.x + 4, y: start.y + way))
        night.lift()
        night.lose()
    }

    private func takeUp() {
        guard night.scene.isInCot else { return }
        pull(from: CGPoint(x: 280, y: 380), by: -100, frames: 0)
        pass(5)
        #expect(!night.scene.isInCot)
    }

    private func meddle(_ chance: inout Chance, every ticks: Int) {
        guard Int.random(in: 0..<ticks, using: &chance) == 0 else { return }
        switch Int.random(in: 0..<10, using: &chance) {
        case 0...1: night.lift()
        case 2: night.lose()
        default:
            let across = CGFloat.random(in: -20...410, using: &chance), down = CGFloat.random(in: -20...700, using: &chance)
            night.touch(at: CGPoint(x: across, y: down))
        }
    }
}

/// The same numbers on every run.
private struct Chance: RandomNumberGenerator {
    private var state: UInt64

    init(seed: UInt64) { state = seed }

    mutating func next() -> UInt64 {
        state &+= 0x9E3779B97F4A7C15
        var mixed = state
        mixed = (mixed ^ (mixed >> 30)) &* 0xBF58476D1CE4E5B9
        mixed = (mixed ^ (mixed >> 27)) &* 0x94D049BB133111EB
        return mixed ^ (mixed >> 31)
    }
}
