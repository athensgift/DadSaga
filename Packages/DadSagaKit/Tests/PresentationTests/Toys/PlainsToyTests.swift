import CoreGraphics
@testable import HeroArt
import Testing
@testable import WorldToys

@MainActor
@Suite("The Plains' toy")
struct PlainsToyTests {
    private nonisolated static let upright = CGSize(width: 393, height: 852)
    /// Upright, on its side, and the iPhone Duo open.
    private nonisolated static let screens = [
        upright, CGSize(width: 852, height: 393), CGSize(width: 744, height: 1000), CGSize(width: 1000, height: 744)
    ]

    /// Blades far apart where only who lives there matters, so that hours pass quickly.
    private func meadow(_ screen: CGSize = upright, isFull: Bool = false) -> Meadow {
        let meadow = Meadow(turf: PlainsTurf(spacing: isFull ? 1 : 5))
        meadow.lay(screen)
        return meadow
    }

    /// Gives the main actor up after every frame, so that the package's other tests on it keep their time limits.
    private func pass(_ meadow: Meadow, _ seconds: Double, _ each: () -> Void = {}) async {
        for _ in 0..<Int((seconds * 60).rounded()) {
            meadow.tick(1.0 / 60)
            each()
            await Task.yield()
        }
    }

    // MARK: Safe, whatever he does (ADR-0140, ADR-0146 §7)

    private func expectSafe(_ meadow: Meadow) {
        let kid = meadow.kid, size = kid.scale(meadow.turf), area = meadow.turf.size, place = kid.pose.place
        // Whole in the picture, however wide it is drawn.
        let side = PlainsCrawler.widest * size
        let isCut = place.x - side < -0.001 || place.x + side > area.width + 0.001
        if isCut || place.y < PlainsTurf.top(in: area) || place.y > area.height {
            Issue.record("the child is cut by the edge at \(place) in \(area)")
        }
        #expect(meadow.scene.critters.count <= MeadowLife.most)
        let face = kid.pose.face(size), reach = PlainsCrawler.reach * size
        for critter in meadow.scene.critters where critter.shown > 0 {
            // Out of its reach on the ground, or, flying over it, as far from its face as it looks.
            let picture = CGPoint(x: critter.ground.x, y: critter.ground.y - critter.height)
            let gap = meadowGap(critter.ground, place), atFace = meadowGap(picture, face)
            if gap < reach, critter.height < 30 || atFace < reach {
                Issue.record("\(critter.kind) \(gap / size) from the child, \(atFace / size) from its face, \(critter.height) up")
            }
        }
    }

    @Test("Given a frantic finger for a minute, then there are only so many drops and animals, none near the child",
          arguments: screens)
    func frantic(screen: CGSize) async {
        let sut = meadow(screen, isFull: screen == Self.upright)
        var finger = RandomFinger(seed: 5, isFrantic: true), taps = 0
        sut.tap = { _ in taps += 1 }
        await pass(sut, 60) {
            finger.play(sut)
            expectSafe(sut)
            #expect(sut.turf.flying <= 170)
        }
        #expect(taps < 60 * 40, "never one buzz")
    }

    @Test("Given an hour of touches and losses, then everybody was safe all the time, and a touch still answers")
    func anHour() async {
        let sut = meadow()
        var finger = RandomFinger(seed: 11, isFrantic: false)
        for _ in 0..<3600 * 20 {
            finger.play(sut)
            sut.tick(1.0 / 20)
            expectSafe(sut)
            await Task.yield()
        }
        sut.lose()
        await pass(sut, 5)
        await expectAnswer(sut, at: CGPoint(x: 60, y: 700))
    }

    // MARK: Every touch answers

    private func expectAnswer(_ sut: Meadow, at point: CGPoint) async {
        var taps = 0
        sut.tap = { _ in taps += 1 }
        sut.touch(at: point)
        #expect(taps == 1)
        sut.tick(1.0 / 60)
        #expect(sut.scene.hand == point)
        #expect(sut.scene.handShown > 0)
        let before = sut.kid.pose.place
        await pass(sut, 2)
        sut.lift()
        await pass(sut, 2)
        #expect(sut.kid.pose.place != before, "the child comes to his hand")
    }

    @Test("Given the child on its way and an animal in the grass, when he touches, then the touch is taken")
    func touchDuringAnAct() async {
        let sut = meadow()
        stroke(sut, until: { !sut.scene.critters.isEmpty })
        sut.lift()
        await pass(sut, 0.5)
        #expect(sut.kid.doing == .crawling)
        await expectAnswer(sut, at: CGPoint(x: 330, y: 300))
    }

    @Test("Given a finger down, moved and up with no frame between, then the child comes to where it let go")
    func quickPull() async {
        let sut = meadow()
        sut.touch(at: CGPoint(x: 350, y: 250))
        let end = CGPoint(x: 70, y: 720)
        sut.touch(at: end)
        sut.lift()
        let before = meadowGap(sut.kid.pose.place, end)
        await pass(sut, 5)
        #expect(meadowGap(sut.kid.pose.place, end) < min(before, 120))
    }

    @Test("Given a touch the system takes away, then nothing comes of it")
    func lost() async {
        let sut = meadow(), other = meadow()
        sut.touch(at: CGPoint(x: 60, y: 700))
        sut.lose()
        // Before the patch of sun comes to the one he didn't touch.
        await pass(sut, 0.6)
        await pass(other, 0.6)
        #expect(sut.kid.pose.place == other.kid.pose.place)
        #expect(sut.scene.handShown == 0)
        #expect(zip(sut.turf.bends, other.turf.bends).allSatisfy { $0.x == $1.x && $0.dew == $1.dew })
        // Losing what is already lost is nothing either.
        sut.lose()
        sut.tick(1.0 / 60)
        #expect(sut.scene.handShown == 0)
    }

    @Test("Given a still hand beside it, then the child pats it and holds on, until the hand runs away")
    func holding() async {
        let sut = meadow()
        await pass(sut, 0.5)
        let place = sut.kid.pose.place
        sut.touch(at: CGPoint(x: place.x - 62, y: place.y + 4))
        await pass(sut, 4)
        #expect(sut.kid.isHolding)
        sut.touch(at: CGPoint(x: 40, y: 250))
        await pass(sut, 0.5)
        #expect(!sut.kid.isHolding)
    }

    // MARK: A new size

    @Test("Given animals and a child on its way, when the phone turns or folds, then all go on, still apart", arguments: screens)
    func newSize(screen: CGSize) async {
        for seed in 1...12 {
            let sut = meadow()
            var finger = RandomFinger(seed: UInt64(seed), isFrantic: false)
            await pass(sut, Double(seed) * 5) { finger.play(sut) }
            let before = sut.scene
            sut.lay(screen)
            #expect(sut.scene.critters.map(\.id) == before.critters.map(\.id))
            #expect(sut.scene.child.sitting == before.child.sitting)
            let share = sut.scene.child.place.x / sut.turf.size.width
            #expect(abs(share - before.child.place.x / 390) < 0.1)
            await pass(sut, 20) {
                finger.play(sut)
                expectSafe(sut)
            }
        }
    }

    @Test("Given the child crawling after his hand to each edge, then it stops with all of it in the picture", arguments: screens)
    func edges(screen: CGSize) async {
        let sut = meadow(screen)
        let area = sut.turf.size, top = PlainsTurf.top(in: area)
        let corners = [
            CGPoint(x: 1, y: top + 2), CGPoint(x: area.width - 1, y: area.height - 1), CGPoint(x: 1, y: area.height - 1),
            CGPoint(x: area.width - 1, y: top + 2)
        ]
        for corner in corners {
            sut.touch(at: corner)
            await pass(sut, 12) { expectSafe(sut) }
            sut.lift()
            await pass(sut, 3) { expectSafe(sut) }
        }
    }

    // MARK: Reduce Motion

    @Test("Given Reduce Motion and nobody touching, then only the child's face moves")
    func calm() async {
        let sut = meadow()
        sut.isCalm = true
        await pass(sut, 5)
        let before = sut.scene
        var looks = Set<Double>()
        await pass(sut, 60) {
            looks.insert(sut.scene.child.look.dx)
            #expect(sut.scene.child.place == before.child.place)
            #expect(sut.scene.child.reach == [0, 0])
            #expect(sut.scene.child.bounce == 0)
            #expect(sut.scene.patchShown == 0)
            #expect(sut.scene.sun == before.sun)
            #expect(sut.scene.critters.isEmpty)
        }
        #expect(looks.count > 1)
        await expectAnswer(sut, at: CGPoint(x: 60, y: 700))
    }

    @Test("Given nobody touching, then a patch of sun strokes the grass, and goes as he touches")
    func patch() async {
        let sut = meadow()
        await pass(sut, 4)
        #expect(sut.scene.patchShown > 0.5)
        sut.touch(at: CGPoint(x: 100, y: 600))
        await pass(sut, 0.3)
        #expect(sut.scene.patchShown == 0)
    }

    private func stroke(_ sut: Meadow, until isDone: () -> Bool) {
        for step in 0..<600 where !isDone() {
            sut.touch(at: CGPoint(x: 60 + step * 7 % 120, y: 640 + step % 3 * 20))
            sut.tick(1.0 / 60)
        }
        #expect(isDone())
    }
}

/// A finger that wanders, lands, lets go and is taken away by chance: the same for the same seed.
@MainActor
private struct RandomFinger {
    private var seed: UInt64
    private let isFrantic: Bool
    private var isDown = false
    private var aim = CGPoint(x: 100, y: 300), place = CGPoint(x: 100, y: 300)

    init(seed: UInt64, isFrantic: Bool) {
        self.seed = seed
        self.isFrantic = isFrantic
    }

    private mutating func random() -> Double {
        seed = seed &* 6_364_136_223_846_793_005 &+ 1_442_695_040_888_963_407
        return Double(seed >> 40) / Double(1 << 24)
    }

    mutating func play(_ meadow: Meadow) {
        if random() < (isFrantic ? 0.1 : 0.012) {
            if isDown {
                if random() < 0.2 { meadow.lose() } else { meadow.lift() }
            }
            isDown.toggle()
        }
        if random() < (isFrantic ? 0.1 : 0.015) {
            aim = CGPoint(x: random() * meadow.turf.size.width, y: random() * meadow.turf.size.height)
        }
        let ease = isFrantic ? 0.4 : 0.03
        place.x += (aim.x - place.x) * ease
        place.y += (aim.y - place.y) * ease
        if isDown { meadow.touch(at: place) }
    }
}
