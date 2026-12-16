import DesignSystem

/// The dad's own hero as he plays in a world's game (ADR-0136 §1): how he looks and what he wears, without a place or
/// anyone beside him.
public struct GameDad: Equatable, Sendable {
    let style: HeroAvatar.Style
    let skin: AvatarSkin
    let features: HeroFeatures
    let equipment: HeroEquipment

    public init(
        style: HeroAvatar.Style, skin: AvatarSkin, features: HeroFeatures, items: [HeroItem] = [], medals: Int = 0
    ) {
        self.style = style
        self.skin = skin
        self.features = features
        equipment = HeroEquipment(items: items, medals: medals)
    }
}
