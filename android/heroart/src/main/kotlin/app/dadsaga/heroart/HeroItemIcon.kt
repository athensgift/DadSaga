package app.dadsaga.heroart

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dadsaga.heroart.art.ArtCanvas

/**
 * The wardrobe's icon of [item] (ADR-0108 §6): iOS's `HeroItemArt.icon`, detailed, on its 24 × 24 canvas scaled to a
 * square [size]. Decoration: it adds no semantics, so the row that shows it names the item.
 */
@Composable
fun HeroItemIcon(
    item: HeroItem,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
) {
    val icon = remember(item) { HeroItemArt.icon(item) }
    ArtCanvas(HeroItemArt.CANVAS, modifier.size(size)) { icon }
}
