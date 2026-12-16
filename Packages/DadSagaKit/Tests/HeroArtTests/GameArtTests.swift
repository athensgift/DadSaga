import Testing
@testable import HeroArt

@Suite("What the worlds' games share, drawn")
struct GameArtTests {
    /// Every hero with every hair, beard and pair of glasses, whatever he carries.
    private static let dads = SwampArtTests.casts.map(\.dad)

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
}
