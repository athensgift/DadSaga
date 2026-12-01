package app.dadsaga.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.LayoutScopeMarker
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * iOS's accessibility text sizes on Android: the first font scale past iOS's largest standard size, xxxLarge (about
 * 135 %) (ADR-0092 §4). Android 13's Settings stop at 1.3, so rows stack only from Android 14.
 */
internal const val ACCESSIBILITY_FONT_SCALE = 1.5f

/** Whether [fontScale] is one of iOS's accessibility text sizes, where a row has no room left for two views. */
internal fun isAccessibilityFontScale(fontScale: Float): Boolean = fontScale >= ACCESSIBILITY_FONT_SCALE

/** Whether the text is at the accessibility sizes: the font scale Compose's text draws with. */
@Composable
@ReadOnlyComposable
internal fun isAccessibilityTextSize(): Boolean = isAccessibilityFontScale(LocalDensity.current.fontScale)

/** What [AdaptiveStack]'s views can ask of it in either layout. */
@LayoutScopeMarker
@Stable
interface AdaptiveStackScope {
    /** The rest of the row (its weight), or the column's full width once stacked. */
    fun Modifier.fillRest(): Modifier
}

private class AdaptiveRowScope(
    private val row: RowScope,
) : AdaptiveStackScope {
    override fun Modifier.fillRest(): Modifier = with(row) { this@fillRest.weight(1f) }
}

private object AdaptiveColumnScope : AdaptiveStackScope {
    override fun Modifier.fillRest(): Modifier = fillMaxWidth()
}

/**
 * Its views side by side, or one under the other from the accessibility text sizes on, where a row has no room left
 * for both (iOS's `AdaptiveStack`). Stacked, it adds [DSSpacing.xs] above and below, so the stack doesn't touch the
 * row's edges. Give a label `Modifier.fillRest()` rather than a spacer, so the row reads the same in both layouts.
 */
@Composable
fun AdaptiveStack(
    spacing: Dp,
    modifier: Modifier = Modifier,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    content: @Composable AdaptiveStackScope.() -> Unit,
) {
    if (isAccessibilityTextSize()) {
        Column(
            modifier = modifier.padding(vertical = DSSpacing.xs.dp),
            verticalArrangement = Arrangement.spacedBy(spacing),
            horizontalAlignment = Alignment.Start,
        ) { AdaptiveColumnScope.content() }
    } else {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalAlignment = verticalAlignment,
        ) { AdaptiveRowScope(this).content() }
    }
}

/**
 * A card's title with its badge, e.g. "BOSS": the badge at the trailing edge, or under the title from the
 * accessibility text sizes on, so the title keeps the whole width (iOS's `CardTitle`).
 */
@Composable
fun CardTitle(
    title: String,
    tint: Color,
    modifier: Modifier = Modifier,
    badge: String? = null,
) {
    when {
        badge == null -> {
            TitleText(title, modifier.fillMaxWidth())
        }

        isAccessibilityTextSize() -> {
            Column(modifier, verticalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp)) {
                TitleText(title)
                BadgeText(badge, tint)
            }
        }

        else -> {
            // iOS's HStack(spacing: s) { title; Spacer(minLength: 0); badge } keeps `s` on both sides of the spacer.
            Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy((DSSpacing.s * 2).dp)) {
                TitleText(title, Modifier.weight(1f).alignByBaseline())
                BadgeText(badge, tint, Modifier.alignByBaseline(), singleLine = true)
            }
        }
    }
}

@Composable
private fun TitleText(
    title: String,
    modifier: Modifier = Modifier,
) {
    Text(title, modifier, style = DSFont.headline.style, color = DSColor.textPrimary)
}

@Composable
private fun BadgeText(
    badge: String,
    tint: Color,
    modifier: Modifier = Modifier,
    singleLine: Boolean = false,
) {
    Text(
        badge,
        modifier,
        style = DSFont.caption.style,
        color = tint,
        maxLines = if (singleLine) 1 else Int.MAX_VALUE,
        softWrap = !singleLine,
        overflow = TextOverflow.Clip,
    )
}
