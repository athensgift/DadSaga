import Testing
@testable import HeroArt

@Suite("What the worlds' games share, drawn")
struct GameArtTests {
    /// Every hero with every hair, beard and pair of glasses, and every gear. Each game's own art tests start from them.
    static let dads: [GameDad] = {
        let looks: [HeroFeatures] = HeroFeatures.Hair.allCases.flatMap { hair in
            HeroFeatures.Beard.allCases.map { HeroFeatures(hair: hair, hairColor: .brown, beard: $0) }
        } + HeroFeatures.Glasses.allCases.map { HeroFeatures(hairColor: .brown, glasses: $0) }
        return HeroAvatar.Style.allCases.flatMap { style in
            looks.enumerated().map { index, features in
                GameDad(
                    style: style, skin: AvatarSkin.allCases[index % AvatarSkin.allCases.count], features: features,
                    items: index.isMultiple(of: 2)
                        ? [.burpCloth, .mug, .duck, .diaperBag] : [.burpClothGold, .thermos, .blocks, .megaBag],
                    medals: 4
                )
            }
        }
    }()

    @Test("Given every hero and look, when his face is quietened, then each part it relies on is there")
    func parts() {
        for dad in Self.dads {
            let figure = HeroFigureArt.figure(
                style: dad.style, skin: dad.skin, features: dad.features, equipment: dad.equipment, pose: .rest,
                isCheering: false
            )
            for path in GameDadArt.reliedOn {
                #expect(figure.node(at: path) != nil, "\(dad.style), \(dad.features): \(path)")
            }
        }
    }

    @Test("Given any dad, when calm or with his eyes closed, then each is a face of its own, and not his smile")
    func faces() {
        for dad in Self.dads {
            let smiling = HeroFigureArt.figure(
                style: dad.style, skin: dad.skin, features: dad.features, equipment: dad.equipment, pose: .rest,
                isCheering: false
            )
            let faces = [
                smiling, GameDadArt.quiet(dad, pose: .rest), GameDadArt.quiet(dad, hasClosedEyes: true, pose: .rest)
            ]
            for (index, face) in faces.enumerated() {
                #expect(!faces.dropFirst(index + 1).contains(face), "\(dad.style), \(dad.features): \(index)")
                checkNodeRules(face, "\(dad.style) \(index)")
            }
        }
    }

    @Test("Given a teddy that turns to the light, when drawn, then its face goes to that side, in the same order")
    func teddyTurns() throws {
        func across(_ turned: Double) -> [Double] {
            let teddy = GameTeddyArt.teddy(GameTeddyPose(sit: 1, turned: turned))
            checkNodeRules(teddy, "turned \(turned)")
            return ["eye.left", "nose", "eye.right"].compactMap { teddy.node(at: ["head", $0])?.offset.x }
        }
        // The Harbour's teddy faces us.
        #expect(across(0) == [-10.5, 0, 10.5])
        let turned = across(1)
        try #require(turned.count == 3)
        #expect(zip(across(0), turned).allSatisfy { $0 < $1 } && turned[0] < turned[1] && turned[1] < turned[2])
    }
}
