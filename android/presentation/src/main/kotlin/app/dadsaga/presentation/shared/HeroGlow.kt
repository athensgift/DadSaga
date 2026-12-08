package app.dadsaga.presentation.shared

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The soft glow of the hero's colour behind him on "Your hero" and the wardrobe (iOS's `HeroPreview` and
 * `WardrobeView`): [tint] at 25 % from 10 dp out, fading to nothing at [radius]. Decoration only.
 */
fun Modifier.heroGlow(
    tint: Color,
    radius: Dp,
): Modifier =
    drawBehind {
        val outer = radius.toPx()
        drawCircle(
            Brush.radialGradient(
                0f to tint.copy(alpha = GLOW_OPACITY),
                (GLOW_START.dp.toPx() / outer) to tint.copy(alpha = GLOW_OPACITY),
                1f to tint.copy(alpha = 0f),
                center = center,
                radius = outer,
            ),
            radius = outer,
            center = center,
        )
    }

private const val GLOW_OPACITY = 0.25f
private const val GLOW_START = 10
