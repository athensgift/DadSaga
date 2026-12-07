package app.dadsaga.presentation.shared

import androidx.annotation.DrawableRes
import app.dadsaga.presentation.R

/**
 * The symbol of a card, a mark or a timeline row; the screen maps it to a drawable, so the state holds no resource id.
 * [STAR] is a first's, as iOS's timeline draws one.
 */
enum class CardSymbol { CARE, PLAY, PATIENCE, RESILIENCE, BOSS, STAR }

/** A card's, a mark's or a row's Material Symbol (ADR-0098 §9). */
@get:DrawableRes
internal val CardSymbol.drawable: Int
    get() =
        when (this) {
            CardSymbol.CARE -> R.drawable.symbol_favorite_fill
            CardSymbol.PLAY -> R.drawable.symbol_extension_fill
            CardSymbol.PATIENCE -> R.drawable.symbol_hourglass
            CardSymbol.RESILIENCE -> R.drawable.symbol_self_improvement
            CardSymbol.BOSS -> R.drawable.symbol_local_fire_department_fill
            CardSymbol.STAR -> R.drawable.symbol_star_fill
        }
