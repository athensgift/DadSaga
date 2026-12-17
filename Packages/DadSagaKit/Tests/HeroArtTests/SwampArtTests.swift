import CoreGraphics
import DesignSystem
import Testing
@testable import HeroArt

@Suite("The Swamp's toy, drawn")
struct SwampArtTests {
    private static let someDad = GameArtTests.dads[0]
    private static let scenes: [(name: String, scene: SwampLullaby)] = [
        ("left", scene { $0.sway = -1.05; $0.lag = -1.25 }), ("right", scene { $0.sway = 1.05; $0.lag = 1.25 }),
        ("on its way", scene { $0.carried = 0.5; $0.near = 0.65; $0.sleep = 1 }),
        ("over the cot", scene { $0.carried = 1; $0.near = 1; $0.sleep = 1 }),
        ("in the cot", scene { $0.isInCot = true; $0.carried = 1; $0.hands = 0; $0.sleep = 1 })
    ]

    // MARK: The dad

    @Test("Given any dad, when he sways and bends, then he is drawn whole, with the settled face and nothing over it")
    func dads() throws {
        for dad in GameArtTests.dads {
            for (name, scene) in Self.scenes {
                let art = SwampLullabyArt(cast: cast(dad), scene: scene), label = "\(dad.style), \(dad.features), \(name)"
                checkNodeRules(art.dad, label)
                checkNodeRules(art.held, label)
                let head = try #require(art.dad.node(at: ["body", "head"]))
                var pose = HeroPose.rest
                pose.look = scene.dadLook.dx * 1.7
                pose.eyeScale = scene.dadEyes
                pose.sway = -scene.lag * 5 - scene.near * 2
                let quiet = GameDadArt.quiet(dad, pose: pose)
                #expect(head.child("head") == quiet.node(at: ["body", "head"]), "\(label)")
                // What he wears on his body bends with it.
                let torso = try #require(art.dad.node(at: ["body", "torso"]))
                #expect(torso.child("hipItem") != nil && head.child("hipItem") == nil, "\(label)")
                #expect(art.held.child("shoulder") != nil && head.child("shoulderItem") == nil, "\(label)")
            }
        }
    }

    @Test("Given any hair or hat, then it is under the picture's top, upright and on its side")
    func hats() {
        for dad in GameArtTests.dads {
            for (name, scene) in Self.scenes {
                let dad = SwampLullabyArt(cast: cast(dad), scene: scene).dad
                guard let top = dad.highest(from: ["body", "head"]) else { continue }
                for size in [CGSize(width: 390, height: 844), CGSize(width: 844, height: 378), CGSize(width: 700, height: 510)] {
                    let seen = SwampLullaby.visible(in: size)
                    #expect(top + SwampLullaby.size.height / 2 > seen.minY + 4, "\(dad.part), \(name): \(top), \(size)")
                }
            }
        }
    }

    // MARK: The baby

    @Test("Given any moment until it is let go in the cot, then his arm or his hand is under its head",
          arguments: [HeroAvatar.Style.hero, .strong, .smart])
    func supportedHead(style: HeroAvatar.Style) {
        let dad = GameDad(style: style, skin: .light, features: .standard)
        let reach = SwampLullabyBaby.radius * SwampLullabyArt.babyScale + style.armWidth * SwampLullabyArt.dadScale / 2
        for part in stride(from: 0.0, through: 1, by: 0.05) {
            for (sway, dip) in [(0, 0), (-1.05, 0.2), (1.05, 0.2), (-1.05, 1.4)] {
                for (lag, near) in [(sway * 1.19, part * 1.3), (-sway * 0.6, part * 1.3 - 0.2)] {
                    let scene = Self.scene {
                        ($0.sway, $0.dip, $0.lag) = (sway, dip, lag)
                        ($0.carried, $0.near) = (part, min(1, max(0, near)))
                    }
                    let art = SwampLullabyArt(cast: cast(dad), scene: scene)
                    let far = distance(from: art.lying.head, to: art.leftArm)
                    #expect(far < reach, "\(part), \(sway), \(lag), \(near): \(far)")
                }
            }
        }
    }

    @Test("Given it lies in the cot, then it is on its back, level, and nothing but the baby is there")
    func cot() throws {
        let features = ChildFeatures(hair: .curly, accessory: .bow, glasses: .round)
        for sleep in [0.0, 1] {
            let scene = Self.scene { $0.isInCot = true; $0.carried = 1; $0.hands = 0; $0.sleep = sleep }
            let art = SwampLullabyArt(cast: cast(Self.someDad, features), scene: scene)
            #expect(art.lying.turn == -90 && art.lying.yaw >= 50)
            let baby = try #require(art.held.child("baby"))
            #expect(Set(baby.children.map(\.part)) == Self.bodyParts)
            #expect(baby.node(at: ["head", "glasses"]) == nil)
        }
    }

    private static let bodyParts: Set = [
        "thigh.far", "shin.far", "foot.far", "arm.far", "hand.far", "torso", "star", "thigh.near", "shin.near", "foot.near",
        "arm.near", "hand.near", "head"
    ]

    @Test("Given each hair a baby can have, then each is its own, at every turn of the head; another is drawn short")
    func hair() {
        for (name, scene) in Self.scenes {
            func drawn(_ hair: ChildFeatures.Hair?, _ color: ChildFeatures.HairColor? = nil) -> ArtNode {
                let art = SwampLullabyArt(cast: cast(Self.someDad, ChildFeatures(hair: hair, hairColor: color)), scene: scene)
                checkNodeRules(art.held, "\(name), \(String(describing: hair))")
                return art.held
            }
            let own = ChildFeatures.Hair.ofABaby.map { drawn($0) }
            for (index, one) in own.enumerated() { #expect(!own.dropFirst(index + 1).contains(one), "\(name)") }
            #expect(drawn(nil) == drawn(.little))
            for hair in ChildFeatures.Hair.allCases where !ChildFeatures.Hair.ofABaby.contains(hair) {
                #expect(drawn(hair) == drawn(.short))
            }
            for hair in ChildFeatures.Hair.ofABaby { #expect(drawn(hair, .red) != drawn(hair, .black)) }
        }
    }

    @Test("Given a child with glasses, then it wears them only in his arms and awake, and no accessory ever")
    func glasses() {
        for glasses in ChildFeatures.Glasses.allCases {
            func worn(_ change: (inout SwampLullaby) -> Void) -> Bool {
                let art = SwampLullabyArt(cast: cast(Self.someDad, ChildFeatures(glasses: glasses)), scene: Self.scene(change))
                checkNodeRules(art.held, "\(glasses)")
                return art.held.node(at: ["baby", "head", "glasses"]) != nil
            }
            #expect(worn { $0.sleep = 0 } && worn { $0.sleep = 0.2; $0.gaze = 1 })
            #expect(!worn { $0.sleep = 0.5 } && !worn { $0.carried = 0.1 } && !worn { $0.isInCot = true })
        }
        for accessory in ChildFeatures.Accessory.allCases {
            let one = SwampLullabyArt(cast: cast(Self.someDad, ChildFeatures(accessory: accessory)), scene: Self.scene())
            #expect(one.held == SwampLullabyArt(cast: cast(Self.someDad, .standard), scene: Self.scene()).held)
        }
    }

    // MARK: Pieces

    private static func scene(_ change: (inout SwampLullaby) -> Void = { _ in }) -> SwampLullaby {
        var scene = SwampLullaby()
        change(&scene)
        return scene
    }

    private func cast(_ dad: GameDad, _ child: ChildFeatures = .standard) -> SwampCast {
        SwampCast(dad: dad, childGender: .girl, childSkin: .medium, childFeatures: child)
    }

    private func distance(from point: ArtVector, to arm: SwampLullabyArt.Arm) -> Double {
        func away(_ one: ArtVector, _ other: ArtVector) -> Double {
            let across = other.x - one.x, down = other.y - one.y
            let part = ((point.x - one.x) * across + (point.y - one.y) * down) / max(1, across * across + down * down)
            let near = min(1, max(0, part))
            return hypot(one.x + across * near - point.x, one.y + down * near - point.y)
        }
        return min(away(arm.shoulder, arm.elbow), away(arm.elbow, arm.hand))
    }
}

private extension ArtNode {
    /// The least y any leaf below the node at `path` reaches, in the coordinates of this node's parent.
    func highest(from path: [String]) -> Double? {
        guard let top = node(at: path) else { return nil }
        let outer = path.indices.dropLast().reversed().compactMap { node(at: Array(path[...$0])) } + [self]
        return top.highest(under: outer)
    }

    /// `outer`: the nodes round this one, the nearest first.
    private func highest(under outer: [ArtNode]) -> Double {
        let size: ArtSize
        switch content {
        case .group(let children): return children.map { $0.highest(under: [self] + outer) }.min() ?? .infinity
        case .shape(_, let shape, _): size = shape
        case .symbol(_, let points, _), .text(_, let points, _): size = ArtSize(width: points, height: points * 1.3)
        }
        let corners = [-1.0, 1].flatMap { side in [-1.0, 1].map { ArtVector(x: side * size.width / 2, y: $0 * size.height / 2) } }
        return corners.map { corner in outer.reduce(placing(corner)) { $1.placing($0) }.y }.min() ?? .infinity
    }
}
