package app.dadsaga.heroart

import app.dadsaga.designsystem.ColorPair
import app.dadsaga.designsystem.DSHeroInk

/**
 * The hero's own colours, named as `design-tokens.json`'s `heroInk` (ADR-0093 §3), in iOS's order. `HeroInkTests`
 * checks the names and the pairs against the token file.
 */
enum class HeroInk {
    GOLD,
    ORANGE,
    BLUE,
    BEARD,
    INK,
    HIGHLIGHT,
    CLOTH,
    STEEL,
    WOOD,
    PURPLE,
    GREEN,
    TEAL,
    TEAL_SHADE,
    CHEF,
    CHEF_SHADE,
    BLUSH,
    STEEL_SHADE,
    LEATHER,
    NAVY_SHADE,
    PURPLE_SHADE,
    GREEN_SHADE,
    CAPE_SHADE,
    ;

    val pair: ColorPair
        get() =
            when (this) {
                GOLD -> DSHeroInk.gold
                ORANGE -> DSHeroInk.orange
                BLUE -> DSHeroInk.blue
                BEARD -> DSHeroInk.beard
                INK -> DSHeroInk.ink
                HIGHLIGHT -> DSHeroInk.highlight
                CLOTH -> DSHeroInk.cloth
                STEEL -> DSHeroInk.steel
                WOOD -> DSHeroInk.wood
                PURPLE -> DSHeroInk.purple
                GREEN -> DSHeroInk.green
                TEAL -> DSHeroInk.teal
                TEAL_SHADE -> DSHeroInk.tealShade
                CHEF -> DSHeroInk.chef
                CHEF_SHADE -> DSHeroInk.chefShade
                BLUSH -> DSHeroInk.blush
                STEEL_SHADE -> DSHeroInk.steelShade
                LEATHER -> DSHeroInk.leather
                NAVY_SHADE -> DSHeroInk.navyShade
                PURPLE_SHADE -> DSHeroInk.purpleShade
                GREEN_SHADE -> DSHeroInk.greenShade
                CAPE_SHADE -> DSHeroInk.capeShade
            }
}
