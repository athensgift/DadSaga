/// The dad as he looks on home, for a game to draw him (ADR-0136 §3). Apart from the child: not every game draws one.
public struct GameDadLook: Equatable, Sendable {
    let hero: HeroLook
    let heroSkin: SkinToneChoice
    let heroAppearance: DadAppearanceChoice
    let gear: [HeroGearLook]
    let medals: Int
}
