import DesignSystem

/// The hero's own colours, named as `design-tokens.json`'s `heroInk` (ADR-0093 §3). `HeroInkTests` checks the names
/// and the pairs against the token file.
enum HeroInk: String, CaseIterable, Sendable {
    case gold, orange, blue, beard, ink, highlight, cloth, steel, wood, purple, green, teal, tealShade, chef, chefShade
    case blush, steelShade, leather, navyShade, purpleShade, greenShade, capeShade

    var pair: ColorPair {
        switch self {
        case .gold: DSHeroInk.gold
        case .orange: DSHeroInk.orange
        case .blue: DSHeroInk.blue
        case .beard: DSHeroInk.beard
        case .ink: DSHeroInk.ink
        case .highlight: DSHeroInk.highlight
        case .cloth: DSHeroInk.cloth
        case .steel: DSHeroInk.steel
        case .wood: DSHeroInk.wood
        case .purple: DSHeroInk.purple
        case .green: DSHeroInk.green
        case .teal: DSHeroInk.teal
        case .tealShade: DSHeroInk.tealShade
        case .chef: DSHeroInk.chef
        case .chefShade: DSHeroInk.chefShade
        case .blush: DSHeroInk.blush
        case .steelShade: DSHeroInk.steelShade
        case .leather: DSHeroInk.leather
        case .navyShade: DSHeroInk.navyShade
        case .purpleShade: DSHeroInk.purpleShade
        case .greenShade: DSHeroInk.greenShade
        case .capeShade: DSHeroInk.capeShade
        }
    }
}
