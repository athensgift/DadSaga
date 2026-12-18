import CoreGraphics
import HeroArt
import Metal
import SwiftUI
import Testing
@testable import WorldToys

/// The sea at dusk (ADR-0146): its limits, what it answers, and what is never in it.
/// A long run of frames gives the main actor up between them, so that the package's other tests on it keep their time limits.
@MainActor
@Suite("The Harbour's toy")
struct HarbourToyTests {
    nonisolated private static let phone = CGSize(width: 390, height: 844)
    nonisolated private static let shapes = [
        phone, CGSize(width: 844, height: 390), CGSize(width: 951, height: 669), CGSize(width: 320, height: 568),
        CGSize(width: 669, height: 951)
    ]

    private let sut = Harbour()
    private let felt = Felt()

    init() {
        sut.tap = { [felt] _ in felt.taps += 1 }
        sut.fit(Self.phone)
    }

    // MARK: Its limits

    @Test(
        "Given a frantic finger for a minute, then nothing of the harbour goes past its limits", arguments: shapes.prefix(3)
    )
    func frantic(_ size: CGSize) async {
        sut.fit(size)
        var finger = RandomFinger(seed: 11, isFrantic: true)
        for tick in 0..<3600 {
            finger.play(sut)
            sut.tick(1 / 60)
            await Task.yield()
            if tick.isMultiple(of: 6) { checkLimits() }
        }
    }

    @Test("Given an hour of touches, some of them taken away, when he touches it again, then it answers")
    func hour() async {
        // Small, so that its water has few columns.
        sut.fit(CGSize(width: 100, height: 170))
        var finger = RandomFinger(seed: 5, isFrantic: false)
        for tick in 0..<72_000 {
            finger.play(sut)
            sut.tick(1 / 20)
            await Task.yield()
            if tick.isMultiple(of: 100) { checkLimits() }
        }
        sut.lose()
        pass(5)
        let before = felt.taps, water = CGPoint(x: 70, y: 130)
        sut.touch(at: water)
        pass(0.1)
        #expect(felt.taps > before && sut.finger.power > 0.5)
        #expect(sut.sea.surface(at: water).height != 0)
    }

    private func checkLimits() {
        let map = sut.map, size = map.size
        #expect(sut.drops.count <= Harbour.mostDrops && sut.shoal.count <= Harbour.mostFish)
        #expect(sut.lights.count <= Harbour.mostLights)
        #expect(sut.lanterns.allSatisfy { abs($0.swing) <= 0.9 })
        for boat in sut.boats + [sut.voyage.boat] {
            #expect(abs(boat.roll.value) <= 0.5 && abs(boat.heave.value) < 40)
        }
        for boat in sut.boats {
            #expect(boat.place.x > -30 && boat.place.x < size.width + 30, "\(boat.kind)")
            #expect(boat.place.y > map.horizon && boat.place.y < size.height, "\(boat.kind)")
        }
        for x in stride(from: 0.1, to: 1, by: 0.2) {
            for y in stride(from: 0.4, to: 1, by: 0.2) {
                #expect(abs(sut.sea.surface(at: CGPoint(x: size.width * x, y: size.height * y)).height) <= Double(Sea.most))
            }
        }
        checkPier()
    }

    /// He, the teddy in his arms and its boat's place: on the pier, and beside it.
    private func checkPier() {
        #expect(sut.map.isPier(sut.map.dadFeet) && sut.map.isPier(CGPoint(x: sut.teddyInArms.x, y: sut.map.dadFeet.y)))
        #expect(sut.map.isWater(sut.map.mooring) && sut.voyage.value >= 0 && sut.voyage.value <= 1)
    }

    // MARK: His finger

    @Test("Given down, a pull and up with no frame between, then a wave runs from where he let go")
    func quickPull() {
        let end = CGPoint(x: 350, y: 600)
        sut.touch(at: CGPoint(x: 250, y: 600))
        sut.touch(at: end)
        #expect(sut.sea.surface(at: end).height < 1)
        sut.lift()
        #expect(sut.sea.surface(at: end).height > 5)
    }

    @Test("Given a tap, when he lets go where he touched, then no wave runs")
    func tapIsNoPull() {
        let place = CGPoint(x: 250, y: 600)
        sut.touch(at: place)
        sut.touch(at: place)
        sut.lift()
        #expect(sut.sea.surface(at: place).height == 0)
    }

    @Test("Given a fast pull or a long rest, when the system takes the touch away, then nothing starts", arguments: [true, false])
    func lost(_ isFast: Bool) {
        for tick in 0..<(isFast ? 20 : 240) {
            sut.touch(at: CGPoint(x: 200 + (isFast ? Double(tick) * 8 : 0), y: 600))
            sut.tick(1 / 60)
        }
        let before = felt.taps, leaps = sut.shoal.count { $0.leap != nil }, high = sut.sea.surface(at: sut.finger.light).height
        sut.lose()
        #expect(felt.taps == before && sut.shoal.count { $0.leap != nil } == leaps)
        #expect(sut.sea.surface(at: sut.finger.light).height == high && !sut.finger.isDown)
    }

    // MARK: The dad and the teddy

    @Test("Given the teddy in the air, when he touches it, then it comes down and goes back")
    func touchInTheAir() async throws {
        await moorTeddy()
        touchDadsTeddy()
        guard case .leaping = sut.voyage.teddy else {
            Issue.record("It doesn't leap: \(sut.voyage.teddy)")
            return
        }
        pass(0.4)
        tapDad()
        #expect(sut.voyage.isAskedBack)
        pass(Harbour.leapSeconds)
        guard case .hopping = sut.voyage.teddy else {
            Issue.record("It doesn't go back: \(sut.voyage.teddy)")
            return
        }
    }

    @Test("Given the teddy in his arms, when he leaves it alone, then it goes back by itself and nothing is felt")
    func teddyGoesByItself() async {
        await moorTeddy()
        touchDadsTeddy()
        pass(Harbour.leapSeconds + 0.2)
        #expect(sut.voyage.teddy == .held)
        let before = felt.taps
        var hasGone = false
        for _ in 0..<45 {
            pass(1)
            await Task.yield()
            if case .hopping = sut.voyage.teddy { hasGone = true }
        }
        #expect(hasGone && sut.voyage.teddy != .held && felt.taps == before)
    }

    @Test("Given nobody touches it, when minutes pass, then the dad does nothing by himself and no teddy comes")
    func leftAlone() async {
        for _ in 0..<1200 {
            pass(0.1)
            await Task.yield()
            #expect(sut.dad.wave == 0 && sut.dad.hold == 0 && sut.dad.hug == 0 && !sut.dad.hasTeddy)
        }
        #expect(sut.voyage.teddy == .away)
        tapDad()
        pass(0.5)
        #expect(sut.dad.wave > 0.5)
    }

    // MARK: What is there, and where

    @Test("Given the harbour, then its boats are these small ones, with no ship among them and nobody else in it")
    func noShip() {
        #expect(HarbourBoat.Kind.allCases == [.rowing, .sail, .fishing, .awning, .skiff])
        let parts = Mirror(reflecting: sut).children.compactMap { $0.label?.lowercased() }
        #expect(!parts.isEmpty)
        for word in ["ship", "baby", "child", "belly", "mother"] {
            #expect(!parts.contains { $0.contains(word) }, "\(word)")
        }
    }

    @Test("Given any screen, then he and the teddy are on the pier, and its boat beside it", arguments: shapes)
    func pier(_ size: CGSize) {
        sut.fit(size)
        checkPier()
        // What lies on the ground beside him too.
        let item = HarbourWaitingDad.groundItem * sut.map.dadScale
        for x in [item - 12 * sut.map.dadScale, item + 12 * sut.map.dadScale] {
            #expect(sut.map.isPier(CGPoint(x: sut.map.dadFeet.x + x, y: sut.map.dadFeet.y)))
            #expect(sut.map.dadFeet.x + x > 0)
        }
    }

    @Test("Given an evening half lit, when the screen changes its shape, then it goes on", arguments: shapes.dropFirst())
    func newShape(_ size: CGSize) async {
        await moorTeddy()
        let lit = sut.evening, stars = sut.stars.map(\.ember.level)
        sut.fit(size)
        #expect(sut.voyage.teddy == .moored && sut.evening.night == lit.night && sut.evening.isFestive)
        #expect(sut.lanterns.contains { $0.ember.level > 0 } && sut.windows.contains { $0.ember.level > 0 })
        #expect(sut.stars.map(\.ember.level) == stars)
        pass(1)
        checkLimits()
    }

    // MARK: Reduce Motion

    @Test("Given Reduce Motion, when he touches nothing, then nothing moves but his eyes")
    func calm() async {
        sut.isCalm = true
        pass(1)
        let boats = sut.boats.map(\.place), rolls = sut.boats.map(\.roll.value), gull = sut.gull.place
        let swings = sut.lanterns.map(\.swing), time = sut.seaLook.time, turn = sut.seaLook.turn
        var hints: [CGPoint] = []
        for _ in 0..<600 {
            pass(0.1)
            await Task.yield()
            if sut.hint.power > 0, hints.last != sut.hint.place { hints.append(sut.hint.place) }
            #expect(sut.sea.surface(at: sut.hint.place).height == 0)
        }
        #expect(sut.boats.map(\.place) == boats && sut.boats.map(\.roll.value) == rolls && sut.gull.place == gull)
        #expect(sut.lanterns.map(\.swing) == swings && sut.seaLook.time == time && sut.seaLook.turn == turn)
        #expect(sut.dad.breath == 0 && sut.dad.sway == 0 && sut.dad.dangle == 0)
        #expect(Set(hints.map(\.x)).count <= sut.boats.count, "The small light comes and goes, and doesn't wander")
        // And his touch still moves it.
        let water = CGPoint(x: 250, y: 600)
        sut.touch(at: water)
        pass(0.1)
        #expect(sut.sea.surface(at: water).height != 0)
    }

    @Test("Given Reduce Motion, when his light wakes the gull, then it stays, and flies once he touches it")
    func calmGull() {
        sut.isCalm = true
        sut.touch(at: CGPoint(x: sut.gull.place.x - 60, y: sut.gull.place.y - 20))
        pass(4)
        #expect(!sut.gull.isFlying && sut.gull.awake.value > 0.5)
        sut.lift()
        sut.touch(at: CGPoint(x: sut.gull.place.x, y: sut.gull.place.y - 24))
        #expect(sut.gull.isFlying)
    }

    // MARK: The shader

    @Test("Given a Mac with Metal, then the sea compiles", .enabled(if: MTLCreateSystemDefaultDevice() != nil))
    func shader() async {
        await ToyShader.sea.compile()
        #expect(ToyShader.sea.pipelines?["sea"] != nil)
    }

    @Test("Given no shader, then there is a sky and a sea, and the water shines under his finger")
    func withoutShader() throws {
        let place = CGPoint(x: 260, y: 600)
        pass(0.1)
        let before = try picture()
        sut.touch(at: place)
        pass(0.5)
        let after = try picture()
        #expect(after.light(at: place) > before.light(at: place) + 0.15)
        #expect(before.light(at: CGPoint(x: 200, y: 20)) < before.light(at: CGPoint(x: 200, y: 295)))
    }

    private func picture() throws -> NSBitmapImageRep {
        let picture = HarbourPicture(harbour: sut, dad: GameDad(style: .hero, skin: .light, features: .standard))
        let image = try #require(
            ImageRenderer(content: picture.frame(width: Self.phone.width, height: Self.phone.height)).cgImage
        )
        return NSBitmapImageRep(cgImage: image)
    }

    // MARK: Time and touches

    private func pass(_ seconds: Double) {
        for _ in 0..<Int((seconds * 20).rounded()) { sut.tick(1 / 20) }
    }

    /// Lights all of it, until the teddy's boat is at the pier.
    private func moorTeddy() async {
        for tick in 0..<4000 {
            let things = sut.lanterns.map { sut.map.lampPlace($0) } + sut.boats.map(\.place) + sut.windows.map(\.place)
            sut.touch(at: things[tick / 4 % things.count])
            sut.tick(1 / 20)
            await Task.yield()
            guard sut.voyage.teddy != .moored else { break }
        }
        sut.lift()
        #expect(sut.voyage.teddy == .moored)
    }

    private func touchDadsTeddy() {
        sut.touch(at: CGPoint(x: sut.voyage.boat.place.x, y: sut.voyage.boat.place.y - 34 * sut.map.unit))
        sut.tick(1 / 60)
        sut.lift()
    }

    private func tapDad() {
        sut.touch(at: CGPoint(x: sut.map.dadFeet.x, y: sut.map.dadFeet.y - 60 * sut.map.unit))
        sut.tick(1 / 60)
        sut.lift()
    }
}

@MainActor
private final class Felt {
    var taps = 0
}

/// Touches anywhere, the same for the same seed.
@MainActor
private struct RandomFinger {
    private var state: UInt64
    private let isFrantic: Bool
    private var left = 0, isDown = false, place = CGPoint.zero

    init(seed: UInt64, isFrantic: Bool) {
        state = seed
        self.isFrantic = isFrantic
    }

    private mutating func next() -> Double {
        state = state &* 6_364_136_223_846_793_005 &+ 1_442_695_040_888_963_407
        return Double(state >> 33) / Double(1 << 31)
    }

    private mutating func anywhere(in size: CGSize) -> CGPoint { CGPoint(x: next() * size.width, y: next() * size.height) }

    /// Before each frame.
    mutating func play(_ toy: Harbour) {
        let size = toy.map.size
        if left == 0 {
            if isDown { if next() < 0.3 { toy.lose() } else { toy.lift() } }
            isDown.toggle()
            left = 1 + Int(next() * (isFrantic ? 12 : isDown ? 60 : 200))
            place = anywhere(in: size)
        }
        left -= 1
        guard isDown else { return }
        if isFrantic { place = anywhere(in: size) }
        toy.touch(at: place)
    }
}

private extension NSBitmapImageRep {
    /// 0 to 1.
    func light(at point: CGPoint) -> Double {
        let scale = Double(pixelsWide) / 390
        let color = colorAt(x: Int(point.x * scale), y: Int(point.y * scale))?.usingColorSpace(.sRGB)
        return color.map { ($0.redComponent + $0.greenComponent + $0.blueComponent) / 3 } ?? 0
    }
}
