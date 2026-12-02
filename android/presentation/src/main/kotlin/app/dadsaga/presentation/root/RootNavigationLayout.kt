package app.dadsaga.presentation.root

/**
 * Where the tabs sit (ADR-0084 §5, ADR-0096 §5): a bar at the bottom when the window is compact in width (below
 * 600 dp) or in height (below 480 dp), a rail at the side otherwise. `NavigationSuiteScaffold`'s default rule, without
 * its library; its tabletop case comes with the fold postures.
 */
enum class RootNavigationLayout {
    BAR,
    RAIL,
    ;

    companion object {
        private const val COMPACT_WIDTH_DP = 600f
        private const val COMPACT_HEIGHT_DP = 480f

        fun of(
            widthDp: Float,
            heightDp: Float,
        ): RootNavigationLayout = if (widthDp < COMPACT_WIDTH_DP || heightDp < COMPACT_HEIGHT_DP) BAR else RAIL
    }
}
