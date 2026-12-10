package app.dadsaga.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** An opaque 0xRRGGBB as a Compose colour. */
internal fun composeColor(rgb: Int): Color = Color(OPAQUE or rgb)

private const val OPAQUE = 0xFF shl 24

/** Material's colour scheme for [this] appearance, every role from [DSColorRole.rgb] (ADR-0092 §3). */
@Suppress("LongMethod") // The 48 roles, named once.
internal fun DSAppearance.colorScheme(): ColorScheme {
    fun c(role: DSColorRole) = composeColor(role.rgb(this))
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = c(DSColorRole.PRIMARY),
        onPrimary = c(DSColorRole.ON_PRIMARY),
        primaryContainer = c(DSColorRole.PRIMARY_CONTAINER),
        onPrimaryContainer = c(DSColorRole.ON_PRIMARY_CONTAINER),
        inversePrimary = c(DSColorRole.INVERSE_PRIMARY),
        secondary = c(DSColorRole.SECONDARY),
        onSecondary = c(DSColorRole.ON_SECONDARY),
        secondaryContainer = c(DSColorRole.SECONDARY_CONTAINER),
        onSecondaryContainer = c(DSColorRole.ON_SECONDARY_CONTAINER),
        tertiary = c(DSColorRole.TERTIARY),
        onTertiary = c(DSColorRole.ON_TERTIARY),
        tertiaryContainer = c(DSColorRole.TERTIARY_CONTAINER),
        onTertiaryContainer = c(DSColorRole.ON_TERTIARY_CONTAINER),
        background = c(DSColorRole.BACKGROUND),
        onBackground = c(DSColorRole.ON_BACKGROUND),
        surface = c(DSColorRole.SURFACE),
        onSurface = c(DSColorRole.ON_SURFACE),
        surfaceVariant = c(DSColorRole.SURFACE_VARIANT),
        onSurfaceVariant = c(DSColorRole.ON_SURFACE_VARIANT),
        surfaceTint = c(DSColorRole.SURFACE_TINT),
        inverseSurface = c(DSColorRole.INVERSE_SURFACE),
        inverseOnSurface = c(DSColorRole.INVERSE_ON_SURFACE),
        error = c(DSColorRole.ERROR),
        onError = c(DSColorRole.ON_ERROR),
        errorContainer = c(DSColorRole.ERROR_CONTAINER),
        onErrorContainer = c(DSColorRole.ON_ERROR_CONTAINER),
        outline = c(DSColorRole.OUTLINE),
        outlineVariant = c(DSColorRole.OUTLINE_VARIANT),
        scrim = c(DSColorRole.SCRIM),
        surfaceBright = c(DSColorRole.SURFACE_BRIGHT),
        surfaceContainer = c(DSColorRole.SURFACE_CONTAINER),
        surfaceContainerHigh = c(DSColorRole.SURFACE_CONTAINER_HIGH),
        surfaceContainerHighest = c(DSColorRole.SURFACE_CONTAINER_HIGHEST),
        surfaceContainerLow = c(DSColorRole.SURFACE_CONTAINER_LOW),
        surfaceContainerLowest = c(DSColorRole.SURFACE_CONTAINER_LOWEST),
        surfaceDim = c(DSColorRole.SURFACE_DIM),
        primaryFixed = c(DSColorRole.PRIMARY_FIXED),
        primaryFixedDim = c(DSColorRole.PRIMARY_FIXED_DIM),
        onPrimaryFixed = c(DSColorRole.ON_PRIMARY_FIXED),
        onPrimaryFixedVariant = c(DSColorRole.ON_PRIMARY_FIXED_VARIANT),
        secondaryFixed = c(DSColorRole.SECONDARY_FIXED),
        secondaryFixedDim = c(DSColorRole.SECONDARY_FIXED_DIM),
        onSecondaryFixed = c(DSColorRole.ON_SECONDARY_FIXED),
        onSecondaryFixedVariant = c(DSColorRole.ON_SECONDARY_FIXED_VARIANT),
        tertiaryFixed = c(DSColorRole.TERTIARY_FIXED),
        tertiaryFixedDim = c(DSColorRole.TERTIARY_FIXED_DIM),
        onTertiaryFixed = c(DSColorRole.ON_TERTIARY_FIXED),
        onTertiaryFixedVariant = c(DSColorRole.ON_TERTIARY_FIXED_VARIANT),
    )
}

/** DadSaga's own colours, under iOS's `DSColor` names, for what Material's roles don't name. */
@Immutable
class DSColors(
    val background: Color,
    val surface: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    /** The line between rows (ADR-0117): Material's own takes `outlineVariant`, which outlined buttons draw too. */
    val divider: Color,
    val accent: Color,
    val xp: Color,
    val legendary: Color,
    val boss: Color,
    val onTint: Color,
    val photoLabelGround: Color,
    val onPhoto: Color,
    private val appearance: DSAppearance,
) {
    /** [pair] in the theme's appearance, as iOS's `Color(pair)` adapts by itself: the hero's inks (ADR-0093 §5). */
    fun pair(pair: ColorPair): Color = composeColor(pair.resolve(appearance))

    companion object {
        internal fun of(appearance: DSAppearance): DSColors =
            DSColors(
                background = composeColor(DSGround.background.resolve(appearance)),
                surface = composeColor(DSGround.surface.resolve(appearance)),
                textPrimary = composeColor(DSText.primary.resolve(appearance)),
                textSecondary = composeColor(secondaryText(appearance)),
                divider = composeColor(secondaryText(appearance)).copy(alpha = dividerOpacity(appearance)),
                accent = composeColor(DSTint.accent.resolve(appearance)),
                xp = composeColor(DSTint.xp.resolve(appearance)),
                legendary = composeColor(DSTint.legendary.resolve(appearance)),
                boss = composeColor(DSTint.boss.resolve(appearance)),
                onTint = composeColor(DSTint.onTint.resolve(appearance)),
                photoLabelGround =
                    composeColor(DSPhotoLabel.ground).copy(alpha = DSPhotoLabel.groundOpacity.toFloat()),
                onPhoto = composeColor(DSPhotoLabel.text),
                appearance = appearance,
            )
    }
}

/** The divider's, by eye, light and dark; twice as strong while the contrast is raised (ADR-0117). */
internal fun dividerOpacity(appearance: DSAppearance): Float =
    if (appearance.isIncreasedContrast) DIVIDER_OPACITY_INCREASED else DIVIDER_OPACITY

private const val DIVIDER_OPACITY = 0.25f
private const val DIVIDER_OPACITY_INCREASED = 0.5f

// No default: a component drawn outside DadSagaTheme fails at once rather than in light colours.
private val LocalDSColors = staticCompositionLocalOf<DSColors> { error("DSColor is read outside DadSagaTheme.") }

/** The theme's DadSaga colours, as iOS's `DSColor`. */
val DSColor: DSColors
    @Composable
    @ReadOnlyComposable
    get() = LocalDSColors.current

/**
 * DadSaga's theme (ADR-0086 §5, ADR-0092 §3): Material 3 with every colour role from the tokens, Material's own type
 * scale and shapes, and no dynamic colour. Sheets and dialogs draw on the surface ground through their container roles.
 */
@Composable
fun DadSagaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    increasedContrast: Boolean = isIncreasedContrast(),
    content: @Composable () -> Unit,
) {
    val appearance = DSAppearance(darkTheme, increasedContrast)
    val colorScheme = remember(appearance) { appearance.colorScheme() }
    val colors = remember(appearance) { DSColors.of(appearance) }
    CompositionLocalProvider(LocalDSColors provides colors) {
        MaterialTheme(colorScheme = colorScheme) {
            // Outside a Surface, Material's content colour is black, and a ripple takes it: a pressed card would
            // darken in dark mode too. Primary text is what DadSaga draws on its grounds.
            CompositionLocalProvider(LocalContentColor provides colors.textPrimary, content = content)
        }
    }
}
