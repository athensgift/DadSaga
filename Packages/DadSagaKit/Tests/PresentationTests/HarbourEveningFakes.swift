import Application
import Domain
import Foundation
@testable import Presentation

/// A script whose lines are named after what happened, and as long as the real ones.
struct StubHarbourEvening: GetHarbourEveningUseCase {
    let lullaby: URL?

    func execute() async throws -> HarbourEveningMaterial {
        func pool(_ name: String) -> [GameLine] {
            (1...2).map { number in
                let text = "\(name) \(number) ".padding(toLength: 95, withPad: "- ", startingAt: 0)
                return GameLine(text: LocalizedText(el: text, en: text))
            }
        }
        return HarbourEveningMaterial(
            script: HarbourScript(
                opening: pool("opening"), openingBorn: pool("openingBorn"), crate: pool("crate"), choosing: pool("choosing"),
                gently: pool("gently"),
                seat: .init(
                    start: pool("seat.start"), gull: pool("seat.gull"), lowered: pool("lower"),
                    straightened: pool("straighten"), buckled: pool("buckle"), liftedOut: pool("liftOut")
                ),
                cot: .init(
                    start: pool("cot.start"),
                    gifts: Dictionary(uniqueKeysWithValues: HarbourGift.allCases.map { ($0, pool($0.rawValue)) }),
                    mattress: pool("press"), turnedDown: pool("turnDown")
                ),
                lamp: .init(
                    start: pool("lamp.start"),
                    helpers: Dictionary(uniqueKeysWithValues: HarbourHelper.allCases.map { ($0, pool($0.rawValue)) })
                ),
                song: .init(start: pool("song.start"), verse: pool("verse"), chorus: pool("chorus")),
                sea: pool("sea"), closing: pool("closing")
            ),
            lullaby: lullaby
        )
    }
}

extension GameDadLook {
    static let stub = GameDadLook(
        hero: .cool, heroSkin: .medium, heroAppearance: DadAppearanceChoice(DadAppearance()), gear: [], medals: 0
    )
}
