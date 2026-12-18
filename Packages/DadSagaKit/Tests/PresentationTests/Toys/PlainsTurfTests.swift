import CoreGraphics
import HeroArt
import Metal
import Testing
@testable import WorldToys

/// The Plains' grass in motion (ADR-0146 §2): its dew, its daisies and its drops, as the toy moves it.
@MainActor
@Suite("The Plains' turf")
struct PlainsTurfTests {
    private let phone = CGSize(width: 390, height: 845), wide = CGSize(width: 845, height: 390)

    @Test("Given a meadow he has stroked, when its size changes, then the dew stays off there and the daisies stay open")
    func newSize() throws {
        let sut = PlainsTurf()
        sut.lay(phone)
        let daisy = try #require(sut.grass.daisies.first)
        stroke(sut, at: sut.root(of: daisy.blade))
        #expect(dryPart(of: sut) > 0.002)
        let before = (dry: dryPart(of: sut), open: sut.grass.daisies.filter { $0.open > 0.5 }.count)
        sut.lay(wide)
        #expect(sut.size == wide)
        #expect(abs(dryPart(of: sut) - before.dry) < before.dry / 3)
        #expect(before.open > 0)
        #expect(sut.grass.daisies.filter { $0.open > 0.5 }.count == before.open)
    }

    @Test("Given dew that jumps all round the child, then no drop in the air is over its face, and there is a limit to them")
    func dropsKeepOffTheFace() {
        let sut = PlainsTurf(), child = CGPoint(x: 200, y: 500), face = CGPoint(x: 210, y: 430), reach = 45.0
        sut.lay(phone)
        for step in 0..<600 {
            let across = Double(step * 37 % 300) - 150, down = Double(step * 53 % 240) - 80
            let end = CGPoint(x: child.x + across, y: child.y + down)
            let push = PlainsTurf.Push(
                from: CGPoint(x: end.x - 60, y: end.y), to: end, velocity: CGVector(dx: across * 6, dy: -down * 6), radius: 50,
                strength: 1, shedsDew: true
            )
            _ = sut.tick(1.0 / 60, pushes: [push], child: child, face: face, faceReach: reach)
            var drops: [PlainsOvalInstance] = []
            sut.grass.drops(where: { _ in true }, into: &drops)
            #expect(drops.count <= 170)
            for drop in drops where drop.half.x > 0 {
                #expect(hypot(Double(drop.centre.x) - face.x, Double(drop.centre.y) - face.y) >= reach)
            }
        }
    }

    @Test("Given a still meadow, when nobody touches it, then no blade moves")
    func still() {
        let sut = PlainsTurf()
        sut.isStill = true
        sut.lay(phone)
        pass(sut, 4)
        let before = sut.bends, clock = sut.clock
        pass(sut, 2)
        #expect(zip(before, sut.bends).allSatisfy { abs($0.x - $1.x) < 0.001 && abs($0.y - $1.y) < 0.001 })
        #expect(sut.clock == clock)
    }

    @Test("Given the grass's shader, then it compiles", .enabled(if: MTLCreateSystemDefaultDevice() != nil))
    func shader() async {
        await ToyShader.plainsTurf.compile()
        #expect(ToyShader.plainsTurf.pipelines?.keys.sorted() == ["blade", "oval"])
    }

    private func stroke(_ turf: PlainsTurf, at place: CGPoint) {
        let push = PlainsTurf.Push(from: place, to: place, radius: 50, strength: 1, shedsDew: true)
        for _ in 0..<60 { _ = turf.tick(1.0 / 60, pushes: [push], child: .zero, face: .zero, faceReach: 1) }
    }

    private func pass(_ turf: PlainsTurf, _ seconds: Int) {
        for _ in 0..<seconds * 60 { _ = turf.tick(1.0 / 60, pushes: [], child: .zero, face: .zero, faceReach: 1) }
    }

    private func dryPart(of turf: PlainsTurf) -> Double {
        Double(turf.bends.count { $0.dew < 0.5 }) / Double(max(1, turf.bends.count))
    }
}
