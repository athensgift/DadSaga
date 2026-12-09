package app.dadsaga.presentation.shared

import app.dadsaga.heroart.HeroStyle
import app.dadsaga.localization.LocalizedText

/** A hero class offered, in the catalog's order. Every one is a look only, and equally strong (ADR-0006). */
data class HeroOption(
    val id: String,
    val title: LocalizedText,
    val tagline: LocalizedText,
    val style: HeroStyle,
)
