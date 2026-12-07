package app.dadsaga.presentation.map

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.AdaptiveStack
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSShape
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.DSTint
import app.dadsaga.designsystem.IconLabel
import app.dadsaga.designsystem.scaled
import app.dadsaga.designsystem.style
import app.dadsaga.presentation.R
import app.dadsaga.presentation.shared.text
import app.dadsaga.designsystem.R as DesignR

/** iOS's marker is 44 pt, scaled with the headline. */
private const val MARKER_SIDE = 44

/** The path between two stops, secondary text at 0.3 (iOS's). */
private const val PATH_OPACITY = 0.3f
private val PATH_WIDTH = 2.dp

/** The border of the world home shows. */
private val SHOWN_BORDER = 2.dp

/**
 * One world on the map (ADR-0106 §6, iOS's `WorldMapPath.stop`): its numbered marker on the path, and its card, one
 * button for TalkBack, selected when it is the world home shows. The number and the path are hidden from TalkBack.
 *
 * @param isLast no path leaves the last stop.
 */
@Composable
internal fun WorldStopRow(
    stop: WorldStop,
    isLast: Boolean,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = stop.status.tint
    val side = scaled(MARKER_SIDE, DSFont.headline)
    val pathColor = DSColor.textSecondary.copy(alpha = PATH_OPACITY)
    Row(
        modifier.path(isLast, side, pathColor),
        horizontalArrangement = Arrangement.spacedBy(DSSpacing.m.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier.size(side).background(tint, CircleShape).clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) {
            Text(stop.number.toString(), style = DSFont.headline.style, color = DSColor.onTint)
        }
        StopCard(stop, tint, onTap, Modifier.padding(bottom = DSSpacing.m.dp))
    }
}

/** The line from the marker's bottom to the row's bottom, at the marker's centre: drawn, so TalkBack has nothing. */
private fun Modifier.path(
    isLast: Boolean,
    side: Dp,
    color: Color,
): Modifier =
    if (isLast) {
        this
    } else {
        drawBehind {
            val x = side.toPx() / 2
            drawLine(color, Offset(x, side.toPx()), Offset(x, size.height), PATH_WIDTH.toPx())
        }
    }

@Composable
private fun StopCard(
    stop: WorldStop,
    tint: Color,
    onTap: () -> Unit,
    modifier: Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(DSShape.card)
            .background(DSColor.surface)
            .then(if (stop.isShown) Modifier.border(SHOWN_BORDER, tint, DSShape.card) else Modifier)
            .clickable(role = Role.Button, onClick = onTap)
            .semantics(mergeDescendants = true) { selected = stop.isShown }
            .padding(DSSpacing.m.dp),
        verticalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp),
    ) {
        AdaptiveStack(DSSpacing.xs.dp) {
            Text(
                stop.ageRange.text(),
                Modifier.fillRest(),
                style = DSFont.caption.style,
                color = tint,
            )
            stop.tag?.let {
                Text(
                    it.text(),
                    Modifier
                        .background(tint.copy(alpha = DSTint.washOpacity.toFloat()), CircleShape)
                        .padding(horizontal = DSSpacing.s.dp, vertical = DSSpacing.xxs.dp),
                    style = DSFont.caption.style,
                    color = tint,
                )
            }
        }
        Text(stop.title.text(), style = DSFont.headline.style, color = DSColor.textPrimary)
        Text(stop.tagline.text(), style = DSFont.subheadline.style, color = DSColor.textSecondary)
        if (stop.idealLine != null || stop.progress != null) {
            Column(
                Modifier.padding(top = DSSpacing.xs.dp),
                verticalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp),
            ) {
                stop.idealLine?.let {
                    IconLabel(it.text(), painterResource(R.drawable.symbol_auto_awesome_fill), DSColor.textSecondary)
                }
                stop.progress?.let {
                    IconLabel(
                        it.text(),
                        painterResource(DesignR.drawable.symbol_check_circle_fill),
                        DSColor.textSecondary,
                    )
                }
            }
        }
    }
}

/** The world's colour by where it stands (the colours' names, not their meaning: no XP is shown). */
private val WorldStatus.tint: Color
    @Composable
    @ReadOnlyComposable
    get() =
        when (this) {
            WorldStatus.CURRENT -> DSColor.accent
            WorldStatus.VISITED -> DSColor.xp
            WorldStatus.AHEAD -> DSColor.textSecondary
        }
