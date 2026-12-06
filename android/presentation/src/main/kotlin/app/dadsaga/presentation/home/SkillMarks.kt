package app.dadsaga.presentation.home

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.DSTint
import app.dadsaga.designsystem.scaled
import app.dadsaga.designsystem.style
import app.dadsaga.presentation.R
import app.dadsaga.presentation.shared.text

/**
 * The dad's four skills under his title, each its symbol with its name under it (iOS's `SkillMarks`, ADR-0059 §2,
 * ADR-0098 §7): all four side by side when they fit, else two by two, else one column with each name beside its
 * symbol. One TalkBack node, "Your skills, Care, Play, Patience, and Resilience": never a number.
 */
@Composable
internal fun SkillMarks(
    skills: SkillMarks,
    modifier: Modifier = Modifier,
) {
    val spoken = skills.spoken.text()
    val names = skills.marks.map { it.name.text() }
    val side = scaled(MARK_SIDE, DSFont.headline)
    val measurer = rememberTextMeasurer()
    val captionStyle = DSFont.caption.style
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken },
        contentAlignment = Alignment.Center,
    ) {
        // Each mark's width with its name under it, on one line: what iOS's ViewThatFits measures.
        val widths =
            names.map { name ->
                val textWidth =
                    with(density) {
                        measurer
                            .measure(name, captionStyle)
                            .size.width
                            .toDp()
                    }
                maxOf(side, textWidth).value
            }
        val arrangement =
            skillsArrangement(widths, DSSpacing.s.toFloat(), DSSpacing.l.toFloat(), maxWidth.value)
        val marks = skills.marks.zip(names)
        when (arrangement) {
            SkillsArrangement.ROW -> {
                Row(horizontalArrangement = Arrangement.spacedBy(DSSpacing.s.dp)) {
                    marks.forEach { (mark, name) -> MarkUnder(mark, name, side) }
                }
            }

            SkillsArrangement.TWO_BY_TWO -> {
                TwoByTwo(marks, widths, side)
            }

            SkillsArrangement.COLUMN -> {
                Column(verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp)) {
                    marks.forEach { (mark, name) ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MarkSymbol(mark, side)
                            MarkName(name, TextAlign.Start)
                        }
                    }
                }
            }
        }
    }
}

/** Two by two, each column as wide as its widest mark, as iOS's Grid. */
@Composable
private fun TwoByTwo(
    marks: List<Pair<SkillMark, String>>,
    widths: List<Float>,
    side: Dp,
) {
    val columns = listOf(0, 1).map { column -> widths.filterIndexed { i, _ -> i % 2 == column }.max() }
    Column(verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp)) {
        marks.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(DSSpacing.l.dp)) {
                pair.forEachIndexed { column, (mark, name) ->
                    Box(Modifier.width(columns[column].dp), contentAlignment = Alignment.TopCenter) {
                        MarkUnder(mark, name, side)
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkUnder(
    mark: SkillMark,
    name: String,
    side: Dp,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp),
    ) {
        MarkSymbol(mark, side)
        MarkName(name, TextAlign.Center)
    }
}

@Composable
private fun MarkName(
    name: String,
    align: TextAlign,
) {
    Text(name, style = DSFont.caption.style, color = DSColor.textSecondary, textAlign = align)
}

/**
 * The symbol on its pale circle, drawn twice: pale, then in the accent clipped to its bottom
 * [SkillMarkLook.fillLevel], so it fills from its foot up like liquid. After a celebration the level rises to its new
 * height over 1 s; any other change (an Undo's, a deletion's) is drawn at once (ADR-0059 §2, ADR-0100 §5). The level is
 * read in the draw phase only.
 */
@Composable
private fun MarkSymbol(
    mark: SkillMark,
    side: Dp,
) {
    val accent = DSColor.accent
    val target = SkillMarkLook(mark.growth).fillLevel.toFloat()
    val level = remember { Animatable(target) }
    var drawnRises by remember { mutableIntStateOf(mark.rises) }
    LaunchedEffect(target, mark.rises) {
        val change = markChange(drawnRises, mark.rises)
        drawnRises = mark.rises
        when (change) {
            // With the system's animations off the tween ends on its first frame: no rise.
            MarkChange.RISE -> level.animateTo(target, tween(RISE_MILLIS, easing = EaseInOut))

            MarkChange.SNAP -> level.snapTo(target)
        }
    }
    val symbolSide = side * SkillMarkLook.SYMBOL_SCALE.toFloat()
    Box(
        Modifier.size(side).background(accent.copy(alpha = DSTint.washOpacity.toFloat()), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        // Each Icon its own painter: a painter holds its drawing, and two Icons sharing one overwrite each other's.
        Icon(
            painterResource(mark.symbol.drawable),
            contentDescription = null,
            modifier = Modifier.size(symbolSide),
            tint = accent.copy(alpha = DSTint.ghostOpacity.toFloat()),
        )
        Icon(
            painterResource(mark.symbol.drawable),
            contentDescription = null,
            modifier =
                Modifier.size(symbolSide).drawWithContent {
                    clipRect(top = size.height * (1 - level.value)) { this@drawWithContent.drawContent() }
                },
            tint = accent,
        )
    }
}

/** How a mark's level moves to a new growth. */
internal enum class MarkChange { RISE, SNAP }

/**
 * A mark rises gently only when it has risen after a celebration since it was last drawn ([rises] went up from
 * [drawnRises]); it snaps to anything else at once, as iOS's `.animation(.easeInOut, value: rises)`.
 */
internal fun markChange(
    drawnRises: Int,
    rises: Int,
): MarkChange = if (rises > drawnRises) MarkChange.RISE else MarkChange.SNAP

/** iOS's `.easeInOut` lasts a second. */
private const val RISE_MILLIS = 1000

/** How the four marks stand (iOS's `ViewThatFits`). */
internal enum class SkillsArrangement { ROW, TWO_BY_TWO, COLUMN }

/**
 * The first arrangement that fits [available]: every mark in one row [rowSpacing] apart; two by two, each column as
 * wide as its widest mark and the two [gridSpacing] apart; else one column. Widths in dp.
 */
internal fun skillsArrangement(
    widths: List<Float>,
    rowSpacing: Float,
    gridSpacing: Float,
    available: Float,
): SkillsArrangement {
    val row = widths.sum() + rowSpacing * (widths.size - 1).coerceAtLeast(0)
    val columns = listOf(0, 1).mapNotNull { column -> widths.filterIndexed { i, _ -> i % 2 == column }.maxOrNull() }
    val grid = columns.sum() + gridSpacing * (columns.size - 1).coerceAtLeast(0)
    return when {
        row <= available -> SkillsArrangement.ROW
        grid <= available -> SkillsArrangement.TWO_BY_TWO
        else -> SkillsArrangement.COLUMN
    }
}

/** A card's or a mark's Material Symbol (ADR-0098 §9). */
@get:DrawableRes
internal val CardSymbol.drawable: Int
    get() =
        when (this) {
            CardSymbol.CARE -> R.drawable.symbol_favorite_fill
            CardSymbol.PLAY -> R.drawable.symbol_extension_fill
            CardSymbol.PATIENCE -> R.drawable.symbol_hourglass
            CardSymbol.RESILIENCE -> R.drawable.symbol_self_improvement
            CardSymbol.BOSS -> R.drawable.symbol_local_fire_department_fill
        }

/** 36 dp at the default text size, growing with the headline style, never with the skill. */
private const val MARK_SIDE = 36
