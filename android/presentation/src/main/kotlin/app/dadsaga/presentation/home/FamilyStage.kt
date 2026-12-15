package app.dadsaga.presentation.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.dadsaga.designsystem.DSColor
import app.dadsaga.heroart.ChildAvatarDefaults
import app.dadsaga.heroart.HeroAvatar
import app.dadsaga.heroart.HeroAvatarDefaults
import app.dadsaga.presentation.shared.CompanionFigure
import app.dadsaga.presentation.shared.text
import java.util.UUID

/**
 * The dad with his children beside him, left to right in the child picker's order (iOS's `FamilyStage`, ADR-0098 §7):
 * the first half of the children on his left, the rest on his right, overlapping a little, each on his ground line. It
 * shrinks to the width, so four children fit a narrow phone. A tap on a child cheers them and chooses them. The dad and
 * the child shown cheer with each celebration (ADR-0100 §6): its id is their trigger, whose first value starts no
 * cheer, so a recreation cheers no one. On a glow of the hero's colour.
 */
@Composable
internal fun FamilyStage(
    content: HomeContent,
    celebrationID: Int?,
    onSelect: (UUID) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cheer = celebrationID ?: 0
    val hero = content.hero
    val glow = DSColor.pair(hero.style.tintInk.pair)
    val taps = remember { mutableStateMapOf<UUID, Int>() }
    val companions = content.companions
    val several = companions.size > 1
    // The glow behind the padded stage, as iOS's background: its centre counts the padding above the family.
    BoxWithConstraints(Modifier.fillMaxWidth().drawBehind { drawGlow(glow) }.then(modifier)) {
        val heroSize = FamilyStageSize.heroSize(maxWidth, companions.size, atMost = MAX_HERO_SIZE)
        val childSize = heroSize * FamilyStageSize.CHILD_SCALE.toFloat()
        val left = companions.take(FamilyStageSize.leftCount(companions.size))
        val right = companions.drop(left.size)
        val heroName = content.heroTitle.text()
        Layout(
            content = {
                // Keyed, so a child's grow-in and cheer stay theirs when the family changes.
                (left + right).forEach { companion ->
                    key(companion.id) {
                        StageChild(
                            companion,
                            selected = if (several) companion.id == content.selectedChildID else null,
                            size = childSize,
                            heroSize = heroSize,
                            // The child shown cheers with the celebration too, as iOS's taps + id.
                            cheerTrigger =
                                (taps[companion.id] ?: 0) +
                                    if (companion.id == content.selectedChildID) cheer else 0,
                        ) {
                            taps[companion.id] = (taps[companion.id] ?: 0) + 1
                            onSelect(companion.id)
                        }
                    }
                }
                HeroAvatar(
                    hero.style,
                    Modifier.zIndex(1f),
                    size = heroSize,
                    skin = hero.skin,
                    features = hero.features,
                    items = hero.items,
                    medals = hero.medals,
                    cheerTrigger = cheer,
                    contentDescription = heroName,
                    // The celebration's haptic is home's, played with him scrolled away too (ADR-0100 §7).
                    hapticOnTrigger = false,
                )
            },
            measurePolicy = { measurables, constraints ->
                val loose = constraints.copy(minWidth = 0, minHeight = 0)
                val children = measurables.dropLast(1).map { it.measure(loose) }
                val dad = measurables.last().measure(loose)
                val ordered = children.take(left.size) + dad + children.drop(left.size)
                placeInRow(ordered, (heroSize * FamilyStageSize.OVERLAP.toFloat()).roundToPx(), constraints.maxWidth)
            },
        )
    }
}

/** Left to right, each [overlap] over the one before, centred in [width], bottoms on one line. */
private fun MeasureScope.placeInRow(
    ordered: List<Placeable>,
    overlap: Int,
    width: Int,
): MeasureResult {
    val rowWidth = ordered.sumOf { it.width } - overlap * (ordered.size - 1)
    val height = ordered.maxOf { it.height }
    return layout(width, height) {
        var x = (width - rowWidth) / 2
        ordered.forEach { placeable ->
            placeable.place(x, height - placeable.height)
            x += placeable.width - overlap
        }
    }
}

/**
 * A child on the stage: one button named by the child, [selected] among several (iOS's traits), standing on the dad's
 * ground line. No ripple, as iOS: the child's cheer answers the tap.
 *
 * @param selected `null` for an only child, who has no selection to say.
 */
@Suppress("LongParameterList") // The child, how they are drawn, and the tap.
@Composable
private fun StageChild(
    companion: Companion,
    selected: Boolean?,
    size: Dp,
    heroSize: Dp,
    cheerTrigger: Int,
    onTap: () -> Unit,
) {
    val name = companion.spokenName.text()
    CompanionFigure(
        companion.stage,
        companion.gender,
        companion.skin,
        companion.features,
        size,
        Modifier
            .clearAndSetSemantics {
                contentDescription = name
                role = Role.Button
                selected?.let { this.selected = it }
                onClick {
                    onTap()
                    true
                }
            }.clickable(interactionSource = null, indication = null, onClick = onTap)
            .padding(bottom = HeroAvatarDefaults.groundInset(heroSize) - ChildAvatarDefaults.groundInset(size)),
        cheerTrigger = cheerTrigger,
        traits = companion.traits,
    )
}

/** iOS's radial glow: the hero's colour at 28 % from 10 dp out, fading to nothing at 150 dp. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawGlow(tint: Color) {
    val radius = GLOW_RADIUS.dp.toPx()
    drawCircle(
        Brush.radialGradient(
            0f to tint.copy(alpha = GLOW_OPACITY),
            (GLOW_START / GLOW_RADIUS) to tint.copy(alpha = GLOW_OPACITY),
            1f to tint.copy(alpha = 0f),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = Offset(center.x, center.y),
    )
}

/** iOS's `FamilyStage.heroSize(fitting:)`: plain arithmetic, so the JVM tests read it. */
internal object FamilyStageSize {
    /** Children are drawn at this share of the dad's height: their canvas, which a baby fills about half of. */
    const val CHILD_SCALE = 0.62

    /** How much neighbours overlap, as a share of the dad's height. */
    const val OVERLAP = 0.06

    /** How many children stand on the dad's left: the first half, rounded down, so one child stands on his right. */
    fun leftCount(companions: Int): Int = companions / 2

    /** The dad's height at which he and [companions] children are [width] wide, or [atMost] if that is smaller. */
    fun heroSize(
        width: Dp,
        companions: Int,
        atMost: Dp,
    ): Dp {
        val widthPerHeroHeight =
            HeroAvatarDefaults.ASPECT_RATIO +
                companions * (CHILD_SCALE * ChildAvatarDefaults.ASPECT_RATIO - OVERLAP)
        return minOf(atMost, width / widthPerHeroHeight.toFloat())
    }
}

/** The dad's height when there is room for it (iOS's phone pane). */
private val MAX_HERO_SIZE = 210.dp
private const val GLOW_RADIUS = 150f
private const val GLOW_START = 10f
private const val GLOW_OPACITY = 0.28f
