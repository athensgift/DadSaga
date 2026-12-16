import Testing
@testable import HeroArt

@Suite("The Plains' bench, drawn")
struct PlainsBenchArtTests {
    @Test("Given every hero and look, when he sits down, then each part that is replaced was there")
    func dadsParts() {
        for cast in PlainsCases.casts {
            let figure = HeroFigureArt.figure(
                style: cast.dad.style, skin: cast.dad.skin, features: cast.dad.features, equipment: cast.dad.equipment,
                pose: .rest, isCheering: false
            )
            for path in PlainsBenchArt.reliedOn { #expect(figure.node(at: path) != nil, "\(cast.dad.style): \(path)") }
        }
    }

    private static let moments: [(moment: PlainsBenchArt.Moment, stands: Bool)] =
        [(.waiting, true), (.waiting, false), (.sitting(look: .zero), false)]
            + stride(from: 0.05, through: 1, by: 0.19).map { (.lifting($0), true) }

    @Test("Given every family at the bench, then there is one child, his hands are free for it and his arms are in one piece")
    func atTheBench() throws {
        for cast in PlainsCases.casts {
            for (moment, stands) in Self.moments {
                let bench = PlainsBenchArt.bench(cast, moment, stands: stands)
                let drawn = parts(of: bench)
                #expect(drawn.count { $0 == "child" } == 1)
                for part in ["held", "arm.left", "arm.right", "groundItem", "trouser.left", "shoe.left"] {
                    #expect(!drawn.contains(part), "\(cast.dad.style): \(part)")
                }
                checkNodeRules(bench, "\(cast.dad.style) \(moment)")
                for side in ["left", "right"] {
                    #expect(bench.child("palm.\(side)") != nil)
                    // Where the upper arm ends and the forearm begins.
                    let upper = try #require(joint(in: bench, ["body", "upperArm.\(side)"], 1))
                    let fore = try #require(joint(in: bench, ["forearm.\(side)"], -1))
                    #expect(distance(upper, fore) < 1, "\(cast.dad.style) \(moment) \(side)")
                }
            }
        }
    }

    /// The joint at a limb's lower (1) or upper (-1) end.
    private func joint(in tree: ArtNode, _ path: [String], _ side: Double) -> ArtVector? {
        guard case let .shape(_, size, _)? = tree.node(at: path)?.content else { return nil }
        return tree.point(at: path, local: ArtVector(x: 0, y: side * (size.height - size.width) / 2))
    }

    @Test("Given the lift, then both his hands are at its chest, under its own hands, and on the bench one is on its far side")
    func liftByTheChest() throws {
        for cast in PlainsCases.casts {
            for (moment, stands) in Self.moments {
                let bench = PlainsBenchArt.bench(cast, moment, stands: stands)
                let left = try #require(bench.child("palm.left")).offset, right = try #require(bench.child("palm.right")).offset
                let torso = try #require(bench.point(at: ["child", "torso"]))
                let itsHands = try ["left", "right"].map { try #require(bench.point(at: ["child", "hand.\($0)"])) }
                #expect(right.x > torso.x && right.x - torso.x < 18, "\(moment)")
                #expect(abs(right.y - torso.y) < 8, "\(moment)")
                if case .sitting = moment { continue }
                #expect(left.x < torso.x && torso.x - left.x < 18 && abs(left.y - torso.y) < 8, "\(moment)")
                for (his, its) in zip([left, right], itsHands) { #expect(distance(his, its) > 12, "never by its hands") }
                #expect(itsHands.allSatisfy { $0.y < torso.y - 15 }, "its arms are up to him")
            }
        }
    }
}
