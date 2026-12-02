package app.dadsaga.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * This font's current scale: its size in dp over its size in sp. Density's `toDp()` applies Android 14's non-linear
 * curve, so a size scaled by it grows exactly as this font's text does (iOS's `@ScaledMetric(relativeTo:)`).
 */
@Composable
@ReadOnlyComposable
internal fun DSFontSpec.scale(): Float {
    val size = style.fontSize
    return with(LocalDensity.current) { size.toDp() }.value / size.value
}

/**
 * One line of this font, in dp, as Compose lays it out under the current font scale. Also sizes a symbol beside or
 * above text, such as the calm screen's book (ADR-0096 §4).
 */
@Composable
@ReadOnlyComposable
fun DSFontSpec.lineHeight(): Dp {
    val style = style
    return lineHeight(with(LocalDensity.current) { style.fontSize.toDp() }, style)
}

/**
 * A line of [style] whose font draws [fontSize] tall: the line keeps its proportion to the size, as Compose's
 * `resolveLineHeightInPx` does under a non-linear font scale.
 */
internal fun lineHeight(
    fontSize: Dp,
    style: TextStyle,
): Dp = fontSize * (style.lineHeight.value / style.fontSize.value)

/** A size in dp that grows as [font]'s text grows: iOS's `@ScaledMetric(relativeTo:)` (ADR-0097 §8). */
@Composable
@ReadOnlyComposable
fun scaled(
    size: Int,
    font: DSFontSpec,
): Dp = size.dp * font.scale()
