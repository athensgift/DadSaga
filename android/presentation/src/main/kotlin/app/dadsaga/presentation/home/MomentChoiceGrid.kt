package app.dadsaga.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSRadius
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.scaled
import app.dadsaga.designsystem.style
import app.dadsaga.presentation.shared.ReadableWidth
import app.dadsaga.presentation.shared.text

/**
 * The grid of firsts (ADR-0104 §1), iOS's `MomentChoiceStep`: the firsts offered at the child's age and not yet
 * captured, each tile one button that pushes its page. No date, no ✓, no line. The sheet's body itself: a lazy grid
 * can't sit in a scrolling column (ADR-0103, "2.6d-iii, as built" D3).
 */
@Composable
internal fun MomentChoiceGrid(
    firsts: List<MomentOption>,
    enabled: Boolean,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        // Grows with the text, so large sizes get fewer, wider tiles instead of words broken mid-word.
        columns = GridCells.Adaptive(maxOf(scaled(TILE_MIN_WIDTH, DSFont.caption), TILE_MIN_WIDTH.dp)),
        modifier = modifier.widthIn(max = ReadableWidth + (DSSpacing.m * 2).dp).fillMaxSize(),
        contentPadding = PaddingValues(DSSpacing.m.dp),
        horizontalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
        verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
    ) {
        items(firsts, key = { it.id }) { first -> FirstTile(first, enabled) { onPick(first.id) } }
    }
}

/** A first's emoji over its name on the surface; the emoji isn't read, the name is the button's label. */
@Composable
private fun FirstTile(
    first: MomentOption,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape((DSRadius.tile + TILE_EXTRA_RADIUS).dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(DSColor.surface)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(vertical = DSSpacing.s.dp, horizontal = DSSpacing.xs.dp),
        verticalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(first.emoji, Modifier.clearAndSetSemantics {}, style = DSFont.emoji.style)
        Text(
            first.title.text(),
            style = DSFont.caption.style,
            color = DSColor.textPrimary,
            textAlign = TextAlign.Center,
        )
    }
}

/** iOS's `@ScaledMetric(relativeTo: .caption) tileMinimumWidth = 104`. */
private const val TILE_MIN_WIDTH = 104

/** iOS's tile: `DSRadius.tile + 4`. */
private const val TILE_EXTRA_RADIUS = 4
