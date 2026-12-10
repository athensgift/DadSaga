package app.dadsaga.designsystem

/** Material 3's colour roles, in `lightColorScheme`'s order. Each is a token or a tint's wash (ADR-0092 §3). */
enum class DSColorRole {
    PRIMARY,
    ON_PRIMARY,
    PRIMARY_CONTAINER,
    ON_PRIMARY_CONTAINER,
    INVERSE_PRIMARY,
    SECONDARY,
    ON_SECONDARY,
    SECONDARY_CONTAINER,
    ON_SECONDARY_CONTAINER,
    TERTIARY,
    ON_TERTIARY,
    TERTIARY_CONTAINER,
    ON_TERTIARY_CONTAINER,
    BACKGROUND,
    ON_BACKGROUND,
    SURFACE,
    ON_SURFACE,
    SURFACE_VARIANT,
    ON_SURFACE_VARIANT,
    SURFACE_TINT,
    INVERSE_SURFACE,
    INVERSE_ON_SURFACE,
    ERROR,
    ON_ERROR,
    ERROR_CONTAINER,
    ON_ERROR_CONTAINER,
    OUTLINE,
    OUTLINE_VARIANT,
    SCRIM,
    SURFACE_BRIGHT,
    SURFACE_CONTAINER,
    SURFACE_CONTAINER_HIGH,
    SURFACE_CONTAINER_HIGHEST,
    SURFACE_CONTAINER_LOW,
    SURFACE_CONTAINER_LOWEST,
    SURFACE_DIM,
    PRIMARY_FIXED,
    PRIMARY_FIXED_DIM,
    ON_PRIMARY_FIXED,
    ON_PRIMARY_FIXED_VARIANT,
    SECONDARY_FIXED,
    SECONDARY_FIXED_DIM,
    ON_SECONDARY_FIXED,
    ON_SECONDARY_FIXED_VARIANT,
    TERTIARY_FIXED,
    TERTIARY_FIXED_DIM,
    ON_TERTIARY_FIXED,
    ON_TERTIARY_FIXED_VARIANT,
}

/** This role's value in [appearance], as 0xRRGGBB: ADR-0092 §3's table, and no other number. */
@Suppress("CyclomaticComplexMethod") // One branch per group of roles: the table, in one place.
internal fun DSColorRole.rgb(appearance: DSAppearance): Int =
    when (this) {
        DSColorRole.BACKGROUND, DSColorRole.SURFACE, DSColorRole.SURFACE_DIM, DSColorRole.SURFACE_TINT -> {
            DSGround.background.resolve(appearance)
        }

        DSColorRole.SURFACE_VARIANT, DSColorRole.SURFACE_BRIGHT,
        DSColorRole.SURFACE_CONTAINER_LOWEST, DSColorRole.SURFACE_CONTAINER_LOW, DSColorRole.SURFACE_CONTAINER,
        DSColorRole.SURFACE_CONTAINER_HIGH, DSColorRole.SURFACE_CONTAINER_HIGHEST,
        -> {
            DSGround.surface.resolve(appearance)
        }

        DSColorRole.ON_BACKGROUND, DSColorRole.ON_SURFACE, DSColorRole.INVERSE_SURFACE -> {
            DSText.primary.resolve(appearance)
        }

        DSColorRole.ON_SURFACE_VARIANT, DSColorRole.OUTLINE, DSColorRole.OUTLINE_VARIANT -> {
            secondaryText(appearance)
        }

        DSColorRole.PRIMARY, DSColorRole.SECONDARY, DSColorRole.TERTIARY,
        DSColorRole.ON_PRIMARY_CONTAINER, DSColorRole.ON_SECONDARY_CONTAINER, DSColorRole.ON_TERTIARY_CONTAINER,
        DSColorRole.ON_PRIMARY_FIXED, DSColorRole.ON_PRIMARY_FIXED_VARIANT,
        DSColorRole.ON_SECONDARY_FIXED, DSColorRole.ON_SECONDARY_FIXED_VARIANT,
        DSColorRole.ON_TERTIARY_FIXED, DSColorRole.ON_TERTIARY_FIXED_VARIANT,
        -> {
            DSTint.accent.resolve(appearance)
        }

        DSColorRole.ON_PRIMARY, DSColorRole.ON_SECONDARY, DSColorRole.ON_TERTIARY, DSColorRole.ON_ERROR -> {
            DSTint.onTint.resolve(appearance)
        }

        DSColorRole.PRIMARY_CONTAINER, DSColorRole.SECONDARY_CONTAINER, DSColorRole.TERTIARY_CONTAINER,
        DSColorRole.PRIMARY_FIXED, DSColorRole.PRIMARY_FIXED_DIM,
        DSColorRole.SECONDARY_FIXED, DSColorRole.SECONDARY_FIXED_DIM,
        DSColorRole.TERTIARY_FIXED, DSColorRole.TERTIARY_FIXED_DIM,
        -> {
            wash(DSTint.accent, appearance)
        }

        DSColorRole.ERROR, DSColorRole.ON_ERROR_CONTAINER -> {
            DSTint.boss.resolve(appearance)
        }

        DSColorRole.ERROR_CONTAINER -> {
            wash(DSTint.boss, appearance)
        }

        DSColorRole.INVERSE_ON_SURFACE -> {
            DSGround.surface.resolve(appearance)
        }

        DSColorRole.INVERSE_PRIMARY -> {
            DSTint.accent.resolve(appearance.copy(isDark = !appearance.isDark))
        }

        DSColorRole.SCRIM -> {
            SCRIM
        }
    }

private const val SCRIM = 0x000000

/**
 * Which role is drawn on which (ADR-0092 §6): every role is in a pair or in [drawnAgainstNothing], and the tests hold
 * each pair to its rule in all four appearances.
 */
internal object DSColorRolePairs {
    private val grounds =
        listOf(
            DSColorRole.BACKGROUND,
            DSColorRole.SURFACE,
            DSColorRole.SURFACE_DIM,
            DSColorRole.SURFACE_BRIGHT,
            DSColorRole.SURFACE_VARIANT,
            DSColorRole.SURFACE_CONTAINER_LOWEST,
            DSColorRole.SURFACE_CONTAINER_LOW,
            DSColorRole.SURFACE_CONTAINER,
            DSColorRole.SURFACE_CONTAINER_HIGH,
            DSColorRole.SURFACE_CONTAINER_HIGHEST,
        )

    /** Each tinted container with the roles drawn on it. */
    private val containers: Map<DSColorRole, List<DSColorRole>> =
        mapOf(
            DSColorRole.PRIMARY_CONTAINER to listOf(DSColorRole.ON_PRIMARY_CONTAINER),
            DSColorRole.SECONDARY_CONTAINER to listOf(DSColorRole.ON_SECONDARY_CONTAINER),
            DSColorRole.TERTIARY_CONTAINER to listOf(DSColorRole.ON_TERTIARY_CONTAINER),
            DSColorRole.ERROR_CONTAINER to listOf(DSColorRole.ON_ERROR_CONTAINER),
            DSColorRole.PRIMARY_FIXED to listOf(DSColorRole.ON_PRIMARY_FIXED, DSColorRole.ON_PRIMARY_FIXED_VARIANT),
            DSColorRole.PRIMARY_FIXED_DIM to listOf(DSColorRole.ON_PRIMARY_FIXED, DSColorRole.ON_PRIMARY_FIXED_VARIANT),
            DSColorRole.SECONDARY_FIXED to
                listOf(DSColorRole.ON_SECONDARY_FIXED, DSColorRole.ON_SECONDARY_FIXED_VARIANT),
            DSColorRole.SECONDARY_FIXED_DIM to
                listOf(DSColorRole.ON_SECONDARY_FIXED, DSColorRole.ON_SECONDARY_FIXED_VARIANT),
            DSColorRole.TERTIARY_FIXED to listOf(DSColorRole.ON_TERTIARY_FIXED, DSColorRole.ON_TERTIARY_FIXED_VARIANT),
            DSColorRole.TERTIARY_FIXED_DIM to
                listOf(DSColorRole.ON_TERTIARY_FIXED, DSColorRole.ON_TERTIARY_FIXED_VARIANT),
        )

    /** (content, ground), at 4.5:1. */
    val text: List<Pair<DSColorRole, DSColorRole>> =
        buildList {
            add(DSColorRole.ON_BACKGROUND to DSColorRole.BACKGROUND)
            for (ground in grounds + containers.keys) {
                add(DSColorRole.ON_SURFACE to ground)
                add(DSColorRole.ON_SURFACE_VARIANT to ground)
            }
            for (ground in grounds) {
                listOf(DSColorRole.PRIMARY, DSColorRole.SECONDARY, DSColorRole.TERTIARY, DSColorRole.ERROR)
                    .forEach { add(it to ground) }
            }
            add(DSColorRole.ON_PRIMARY to DSColorRole.PRIMARY)
            add(DSColorRole.ON_SECONDARY to DSColorRole.SECONDARY)
            add(DSColorRole.ON_TERTIARY to DSColorRole.TERTIARY)
            add(DSColorRole.ON_ERROR to DSColorRole.ERROR)
            containers.forEach { (ground, contents) -> contents.forEach { add(it to ground) } }
            add(DSColorRole.INVERSE_ON_SURFACE to DSColorRole.INVERSE_SURFACE)
            add(DSColorRole.INVERSE_PRIMARY to DSColorRole.INVERSE_SURFACE)
        }

    /** (outline, ground), at 3:1, as WCAG's non-text contrast; Material's outlined buttons draw the variant. */
    val graphics: List<Pair<DSColorRole, DSColorRole>> =
        grounds.flatMap { listOf(DSColorRole.OUTLINE to it, DSColorRole.OUTLINE_VARIANT to it) }

    /** Drawn over other colours or not at all: the scrim and the elevation tint. */
    val drawnAgainstNothing: Set<DSColorRole> = setOf(DSColorRole.SCRIM, DSColorRole.SURFACE_TINT)
}
