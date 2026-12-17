import CoreGraphics
@testable import HeroArt
import Metal
import SwiftUI
import Testing

@MainActor
@Suite("The Plains' morning, drawn")
struct PlainsArtTests {
    // MARK: The child

    /// Every look a child can have.
    private static let casts: [PlainsCast] = {
        let looks: [ChildFeatures] = [.standard]
            + ChildFeatures.Hair.allCases.flatMap { hair in
                [nil, .round, .square].map { ChildFeatures(hair: hair, glasses: $0) }
            }
            + ChildFeatures.Accessory.allCases.map { ChildFeatures(accessory: $0) }
            + ChildFeatures.HairColor.allCases.map { ChildFeatures(hair: .curly, hairColor: $0) }
        return ChildAvatar.Gender.allCases.flatMap { gender in
            looks.enumerated().map { index, look in
                PlainsCast(
                    childGender: gender, childSkin: AvatarSkin.allCases[index % AvatarSkin.allCases.count], childFeatures: look
                )
            }
        }
    }()

    /// From all fours to its bottom, facing every way, with its hands asked for anywhere round it.
    private static let poses: [PlainsCrawler] = [0.0, 0.4, 0.6, 1].flatMap { sitting in
        [-1.0, -0.4, 0, 0.7, 1].flatMap { turn in
            [CGPoint(x: -40, y: -80), CGPoint(x: 0, y: -60), CGPoint(x: 50, y: -50), CGPoint(x: 20, y: 5)].map { hand in
                var pose = PlainsCrawler()
                pose.sitting = sitting
                pose.turn = turn
                pose.look = CGVector(dx: turn, dy: -turn / 2)
                pose.laugh = abs(turn)
                pose.going = 1 - sitting
                pose.stride = turn
                pose.hands = [hand, hand]
                pose.reach = [1, 1]
                return pose
            }
        }
    }

    @Test("Given every look, whatever the child does, then its head is whole, with its face and its mouth")
    func wholeHead() {
        for cast in Self.casts {
            for pose in Self.poses {
                let parts = PlainsCrawlerArt(cast: cast, pose: pose, scale: 1).headParts
                for part in GameChildHead.reliedOn { #expect(parts.count { $0.part == part } == 1, "\(part)") }
                let face = parts.first { $0.part == "face" }?.children.map(\.part) ?? []
                for part in GameChildHead.reliedOnFace { #expect(face.contains(part), "\(part)") }
                for part in parts { checkNodeRules(part, "\(cast.childFeatures)") }
            }
        }
    }

    @Test("Given a hand asked for at its face, then it stays beside its head: nothing goes near its mouth")
    func handsOffTheFace() {
        for pose in Self.poses {
            let art = PlainsCrawlerArt(cast: Self.casts[0], pose: pose, scale: 1)
            let mouth = CGPoint(x: pose.head.x, y: pose.head.y + 8)
            for side in [-1.0, 1] {
                let tip = art.limb(side).tip
                #expect(hypot(tip.x - mouth.x, tip.y - mouth.y) > 18, "\(pose)")
            }
        }
    }

    @Test("Given every pose, then all of the child is drawn within its widest to each side, so the toy can keep it whole")
    func widest() throws {
        let margin = 80.0, high = 120.0
        for pose in Self.poses {
            var pose = pose
            pose.place = CGPoint(x: margin, y: high)
            pose.hands = pose.hands.map { CGPoint(x: $0.x + pose.place.x, y: $0.y + pose.place.y) }
            let view = Canvas { context, _ in PlainsCrawlerArt(cast: Self.casts[0], pose: pose, scale: 1).draw(in: context) }
                .frame(width: margin * 2, height: high + 20)
            let renderer = ImageRenderer(content: view)
            renderer.scale = 1
            let image = try #require(renderer.cgImage)
            let pixels = try #require(image.dataProvider?.data as Data?), row = image.bytesPerRow
            var widest = 0
            for y in 0..<image.height {
                for x in 0..<image.width where (0..<4).contains(where: { pixels[y * row + x * 4 + $0] != 0 }) {
                    widest = max(widest, abs(x - Int(margin)) + 1)
                }
            }
            #expect(Double(widest) <= PlainsCrawler.widest, "\(widest): \(pose)")
        }
    }

    // MARK: The grass

    private let phone = CGSize(width: 390, height: 845), wide = CGSize(width: 845, height: 390)

    @Test("Given a meadow he has stroked, when its size changes, then the dew stays off there and the daisies stay open")
    func newSize() throws {
        let sut = PlainsTurf()
        sut.lay(phone)
        let daisy = try #require(sut.daisies.first)
        stroke(sut, at: sut.root(of: daisy.blade))
        #expect(dryPart(of: sut) > 0.002)
        let before = (dry: dryPart(of: sut), open: sut.daisies.filter { $0.open > 0.5 }.count)
        sut.lay(wide)
        #expect(sut.size == wide)
        #expect(abs(dryPart(of: sut) - before.dry) < before.dry / 3)
        #expect(before.open > 0)
        #expect(sut.daisies.filter { $0.open > 0.5 }.count == before.open)
    }

    @Test("Given a place on the grass, when the size changes and changes back, then it is where it was")
    func moved() {
        let place = CGPoint(x: 100, y: 600), there = PlainsTurf.moved(place, from: phone, to: wide)
        let back = PlainsTurf.moved(there, from: wide, to: phone)
        #expect(there.y > PlainsTurf.top(in: wide) && there.y < wide.height)
        #expect(abs(back.x - place.x) < 0.001 && abs(back.y - place.y) < 0.001)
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
            sut.drops(where: { _ in true }, into: &drops)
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
