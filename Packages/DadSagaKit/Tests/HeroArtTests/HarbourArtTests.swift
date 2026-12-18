import Testing
@testable import HeroArt

@Suite("The dad on the pier, drawn")
struct HarbourArtTests {
    /// At rest, waving from one end to the other, and with the teddy on his arm and close to him.
    private static let poses: [HarbourWaitingDad.Pose] = [
        .init(), pose { $0.wave = 1.04; $0.swing = -1 }, pose { $0.wave = 1.04; $0.swing = 1; $0.look = 1 },
        pose { $0.wave = 1; $0.swing = -1; $0.look = -1 }, pose { $0.hold = 1; $0.hasTeddy = true },
        pose { $0.hold = 1.05; $0.hug = 1.05; $0.hasTeddy = true; $0.hasClosedEyes = true; $0.smile = 1 }
    ]

    private static func pose(_ change: (inout HarbourWaitingDad.Pose) -> Void) -> HarbourWaitingDad.Pose {
        var pose = HarbourWaitingDad.Pose()
        change(&pose)
        return pose
    }

    @Test("Given every dad, whatever he does, then he has two arms, and the teddy only when he holds it, over what he wears")
    func dads() throws {
        for dad in GameArtTests.dads {
            for pose in Self.poses {
                let figure = HarbourWaitingDad(dad: dad, pose: pose).figure
                let names = try #require(figure.child("body")).children.map(\.part)
                #expect(names.count { $0.hasPrefix("forearm.") } == 2 && !names.contains("arm.left"), "\(dad.style)")
                checkNodeRules(figure, "\(dad.style) \(dad.features)")
                let parts = try #require(figure.child("body")).children.map(\.part)
                let teddy = parts.firstIndex(of: "teddy")
                #expect((teddy != nil) == pose.hasTeddy, "\(dad.style)")
                guard let teddy else { continue }
                for worn in ["hipItem", "shoulderItem", "head"] {
                    #expect(try #require(parts.firstIndex(of: worn)) < teddy, "\(dad.style): \(worn)")
                }
                // His hands are round it.
                #expect(try #require(parts.firstIndex(of: "forearm.left")) > teddy, "\(dad.style)")
            }
        }
    }

    @Test("Given a hat, a turban, an afro or the bulb, when he waves, then his hand is beside it, not over it")
    func wavingHand() throws {
        let worn = ["toque", "hardHat", "turban", "cap", "headband", "bulb", "head"]
        for dad in GameArtTests.dads {
            for pose in Self.poses where pose.wave >= 1 {
                let body = try #require(HarbourWaitingDad(dad: dad, pose: pose).figure.child("body"))
                let palm = try #require(body.point(at: ["palm.right"]))
                let paths = worn.flatMap { name -> [[String]] in
                    guard let top = body.child(name) else { return [] }
                    return [[name]] + top.shapePaths.map { [name] + $0 }
                }
                for path in paths {
                    // Of his head, only an afro is as wide.
                    let isWorn = path.first != "head" || path.contains { $0.hasPrefix("afro") }
                    guard isWorn, let edges = body.edges(of: path) else { continue }
                    // Level with his hand, it ends before it.
                    guard edges.top < palm.y + 5.25, edges.bottom > palm.y - 5.25 else { continue }
                    #expect(edges.right < palm.x - 5.25, "\(dad.style), \(dad.features.hair): \(path)")
                }
            }
        }
    }

    @Test("Given every hero, then his feet are on the ground, and what lies there is beside them in the picture")
    func ground() throws {
        for dad in GameArtTests.dads {
            let figure = HarbourWaitingDad(dad: dad, pose: .init()).figure
            #expect(figure.child("body")?.offset.y == 12, "\(dad.style)")
            #expect(figure.child("groundItem")?.offset.x == HarbourWaitingDad.groundItem, "\(dad.style)")
        }
    }
}

private struct Edges {
    let right, top, bottom: Double
}

private extension ArtNode {
    /// The parts below this one, each from this one's children down.
    var shapePaths: [[String]] {
        children.flatMap { child in [[child.part]] + child.shapePaths.map { [child.part] + $0 } }
    }

    /// Where a shape below this one reaches, in this one's coordinates, as if it weren't turned. A symbol is as
    /// wide as its size in points.
    func edges(of path: [String]) -> Edges? {
        guard let node = node(at: path) else { return nil }
        let size: (width: Double, height: Double)
        switch node.content {
        case let .shape(_, shape, _): size = (shape.width, shape.height)
        case let .symbol(_, points, _): size = (points, points)
        default: return nil
        }
        guard let right = point(at: path, local: ArtVector(x: size.width / 2, y: 0)),
              let top = point(at: path, local: ArtVector(x: 0, y: -size.height / 2)),
              let bottom = point(at: path, local: ArtVector(x: 0, y: size.height / 2)) else { return nil }
        return Edges(right: right.x, top: min(top.y, bottom.y), bottom: max(top.y, bottom.y))
    }
}
