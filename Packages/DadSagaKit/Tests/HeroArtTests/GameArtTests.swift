import CoreGraphics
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

    @Test("Given any dad, when calm, worried or with his eyes closed, then each is a face of its own, and not his smile")
    func faces() {
        for dad in Self.dads {
            let smiling = HeroFigureArt.figure(
                style: dad.style, skin: dad.skin, features: dad.features, equipment: dad.equipment, pose: .rest,
                isCheering: false
            )
            let faces = [
                smiling, GameDadArt.quiet(dad, pose: .rest), GameDadArt.quiet(dad, isWorried: true, pose: .rest),
                GameDadArt.quiet(dad, hasClosedEyes: true, pose: .rest)
            ]
            for (index, face) in faces.enumerated() {
                #expect(!faces.dropFirst(index + 1).contains(face), "\(dad.style), \(dad.features): \(index)")
                checkNodeRules(face, "\(dad.style) \(index)")
            }
        }
    }

    @Test("Given a stage of any size, when asked for the horizon, then it is inside it, where the drawing's water begins")
    func horizon() {
        let full = CGSize(
            width: GameStage.designSize.width, height: GameStage.designSize.height + GameStage.headroom
        )
        #expect(GameStage.horizon(in: full) == GameStage.headroom + GameStage.waterline)
        // Narrow: the drawing stands at the bottom.
        #expect(GameStage.horizon(in: CGSize(width: 195, height: 600)) == 494)
        #expect(GameStage.horizon(in: .zero) == 0)
        for size in [CGSize(width: 800, height: 1), CGSize(width: 1, height: 800)] {
            #expect((0...size.height).contains(GameStage.horizon(in: size)))
        }
    }
}
