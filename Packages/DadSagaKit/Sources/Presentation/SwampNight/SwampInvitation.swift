/// Home's one-line way into the Swamp's night, with the two who are in it (ADR-0133 §7).
public struct SwampInvitation: Equatable, Sendable {
    public let title: String
    public let detail: String
    public let players: SwampPlayers
}

/// The dad as he looks on home, and the child whose world is shown, drawn as a baby at any age.
public struct SwampPlayers: Equatable, Sendable {
    let hero: HeroLook
    let heroSkin: SkinToneChoice
    let heroAppearance: DadAppearanceChoice
    let gear: [HeroGearLook]
    let medals: Int
    let child: CompanionModel
}
