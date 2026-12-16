import HeroArt

extension GameDad {
    init(_ look: GameDadLook) {
        self.init(
            style: look.hero.avatarStyle,
            skin: look.heroSkin.avatarSkin,
            features: look.heroAppearance.avatarFeatures,
            items: look.gear.map(\.heroItem),
            medals: look.medals
        )
    }
}
