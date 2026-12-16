import Foundation
import Testing
@testable import HeroArt

@Suite("The Harbour's evening, drawn")
struct HarbourArtTests {
    private func parts(of node: ArtNode) -> [String] { [node.part] + node.children.flatMap(parts) }

    private static let teddyPoses: [HarbourTeddyPose] = [
        .hanging, .sitting,
        HarbourTeddyPose(head: 30, body: 60, arms: .init(left: -40, right: 50), legs: .init(left: 70, right: -20), ears: 20),
        HarbourTeddyPose(lift: 1, stretch: 0.2), HarbourTeddyPose(lift: -0.12, sit: 0.5, stretch: -0.2)
    ]

    // MARK: The dad

    @Test("Given every hero and look, when the Harbour reworks the standing dad, then each part it relies on is there")
    func dadsParts() {
        for dad in GameArtTests.dads {
            let figure = HeroFigureArt.figure(
                style: dad.style, skin: dad.skin, features: dad.features, equipment: dad.equipment, pose: .rest,
                isCheering: false
            )
            for path in HarbourDadArt.reliedOn {
                #expect(figure.node(at: path) != nil, "\(dad.style), \(dad.features): \(path)")
            }
        }
    }

    @Test("Given any dad, whatever he carries, when he holds the teddy, then there is one teddy and his hands are free for it")
    func holdsOneTeddy() {
        for dad in GameArtTests.dads {
            for isHugging in [false, true] {
                let holding = HarbourDadArt.holding(dad, isHugging: isHugging)
                let drawn = parts(of: holding)
                #expect(drawn.count { $0 == "teddy" } == 1)
                #expect(drawn.count { $0 == "palm.left" } == 1 && drawn.count { $0 == "palm.right" } == 1)
                #expect(holding.node(at: ["body", "arm.left"]) == nil && holding.node(at: ["body", "arm.right"]) == nil)
                #expect(!drawn.contains("held"), "nothing else in his hands")
                checkNodeRules(holding, "\(dad.style) holding")
            }
        }
    }

    @Test("Given any dad, when he stands or pulls, then his hands carry nothing else and there is no teddy or baby")
    func freeHands() {
        for dad in GameArtTests.dads {
            let figures = [HarbourDadArt.standing(dad)] + [0, 0.5, 1.3, 5.9].map { HarbourDadArt.pulling(dad, hauled: $0) }
            for figure in figures {
                let drawn = parts(of: figure)
                for part in ["held", "teddy", "baby"] { #expect(!drawn.contains(part), "\(dad.style): \(part)") }
                checkNodeRules(figure, "\(dad.style) pulling")
            }
        }
    }

    @Test("Given any moment of a pull, when one hand comes in, then the hands are apart and go on from where they were")
    func handsOnTheRope() throws {
        let dad = try #require(GameArtTests.dads.first)
        func hands(_ hauled: Double) throws -> [ArtVector] {
            let figure = HarbourDadArt.pulling(dad, hauled: hauled)
            return try ["palm.left", "palm.right"].map { try #require(figure.node(at: ["body", $0])).offset }
        }
        var last = try hands(0)
        for step in 1...600 {
            let now = try hands(Double(step) / 100)
            #expect(abs(now[0].x - now[1].x) + abs(now[0].y - now[1].y) > 8, "\(step): one hand on the other")
            for (hand, before) in zip(now, last) {
                #expect(abs(hand.x - before.x) < 2 && abs(hand.y - before.y) < 2, "\(step): a hand jumps")
            }
            last = now
        }
    }

    // MARK: The teddy

    @Test("Given any pose, when the teddy is drawn, then its face is the same: it has no opinion")
    func sameFace() {
        // Nothing above its face squashes it either.
        for pose in Self.teddyPoses {
            let teddy = HarbourTeddyArt.teddy(pose)
            for path in [[], ["hung"], ["hung", "head"]] { #expect(teddy.node(at: path).map { $0.scale == nil } == true) }
        }
        let face = ["muzzle", "eye.left", "eye.right", "glint.left", "glint.right", "nose", "stitch", "mouth"]
        for part in face {
            let first = HarbourTeddyArt.teddy().node(at: ["hung", "head", part])
            #expect(first != nil, "\(part)")
            for pose in Self.teddyPoses {
                #expect(HarbourTeddyArt.teddy(pose).node(at: ["hung", "head", part]) == first, "\(part)")
            }
        }
    }

    @Test("Given any pose, when described, then the nodes follow ArtView's rules, in the harness's two layers too")
    func teddyFollowsTheRules() {
        for pose in Self.teddyPoses {
            checkNodeRules(HarbourTeddyArt.teddy(pose), "\(pose)")
            let under = parts(of: HarbourTeddyArt.teddy(pose, .withoutArms)), over = parts(of: HarbourTeddyArt.teddy(pose, .arms))
            #expect(!under.contains("arm.left") && over.contains("arm.left"))
            #expect(under.contains("leg.left") && !over.contains("leg.left"))
        }
    }

    // MARK: The stage

    @Test("Given the lighthouse's beam, when it turns, then it falls on the three boats one after the other, inside its turn")
    func beamOrder() {
        let beams = HarbourBoat.allCases.map(\.beam)
        #expect(beams == beams.sorted() && Set(beams).count == beams.count)
        #expect(beams.allSatisfy { (0...1).contains($0) }, "\(beams)")
    }

    @Test("Given Reduce Motion, when he pulls, shines or presses, then the picture has a few steps, each with its own number")
    func reducedSteps() {
        let sweep = stride(from: 0.0, through: 1, by: 0.01)
        func steps(_ picture: (Double) -> HarbourStage.Picture) -> Int { Set(sweep.map { picture($0).settled.step }).count }
        #expect(steps { .crate(pulled: $0, lid: 0) } == 4)
        #expect(steps { .crate(pulled: 1, lid: $0) } == 2)
        #expect(steps { .lamp(beam: $0, answered: []) } == 3)
        #expect(steps { .seat(.teddy(lean: 14 * $0), closed: 0) } == 2)
        #expect(steps { .seat(.teddy(lean: 0), closed: $0) } == 2)
        #expect(steps { .cot([], press: nil, peek: $0) } == 2)
        let apart: [HarbourStage.Picture] = [
            .crate(pulled: 1, lid: 0), .crate(pulled: 1, lid: 1), .waiting,
            .seat(.nobody, closed: 0),
            .cot([], press: nil, peek: 0), .cot([], press: nil, peek: 1), .lamp(beam: 0, answered: []),
            .singing(gullJoins: false),
            .singing(gullJoins: true), .seat(.gull, closed: 0), .seat(.teddy(lean: 14), closed: 0),
            .seat(.teddy(lean: 0), closed: 0), .seat(.teddy(lean: 0), closed: 1),
            .sea
        ]
        #expect(Set(apart.map(\.settled.step)).count == apart.count)
    }

    @Test("Given any three gifts, when they lie in the cot, then they reach both its sides")
    func spread() throws {
        let all = HarbourStage.Gift.allCases
        for first in all {
            for second in all where second != first {
                for third in all where third != first && third != second {
                    let places = HarbourStage.Gift.places(in: [first, second, third])
                    let across = [first, second, third].filter { $0 != .bumper }.compactMap { places[$0]?.x }.sorted()
                    let middle = HarbourCot.place(CGPoint(x: 183, y: 0)).x
                    #expect(try #require(across.first) < middle - 15 && #require(across.last) > middle + 15)
                }
            }
        }
    }

    @Test("Given gifts in the cot, when they go up to the loft, then each has a place of its own")
    func loft() {
        let all = Set(HarbourStage.Gift.allCases)
        let places = all.map { $0.loft(with: all) }
        for (index, place) in places.enumerated() {
            #expect(!places.dropFirst(index + 1).contains(place))
        }
    }

    // MARK: What the games share

    @Test("Given any direction, when a limb is turned to it without trigonometry, then it is right within a tenth of a degree")
    func fromDown() {
        #expect(ArtRotation.fromDown(across: 0, down: 0) == 0)
        for degrees in stride(from: -179.0, through: 179, by: 1) {
            let angle = degrees * .pi / 180
            // Clockwise from straight down: the bottom goes left.
            let turn = ArtRotation.fromDown(across: -sin(angle) * 30, down: cos(angle) * 30)
            let off = (turn - degrees).remainder(dividingBy: 360)
            #expect(abs(off) < 0.12, "\(degrees): \(turn)")
        }
    }

    @Test("Given a stage of any size, when a finger is on the drawing, then it is at the same place of the canvas")
    func place() {
        let design = GameStage.designSize
        for size in [CGSize(width: 390, height: 352), CGSize(width: 195, height: 600), CGSize(width: 900, height: 352)] {
            let bottom = GameStage.place(of: CGPoint(x: size.width / 2, y: size.height), in: size)
            #expect(bottom == CGPoint(x: design.width / 2, y: design.height))
            let water = GameStage.place(of: CGPoint(x: size.width / 2, y: GameStage.horizon(in: size)), in: size)
            #expect(abs(water.y - GameStage.waterline) < 0.001)
            let edge = GameStage.place(of: CGPoint(x: (size.width - GameStage.width(in: size)) / 2, y: 0), in: size)
            #expect(abs(edge.x) < 0.001)
        }
        #expect(GameStage.place(of: CGPoint(x: 4, y: 4), in: .zero) == .zero)
    }
}
