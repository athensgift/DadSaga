package app.dadsaga.presentation.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import app.dadsaga.designsystem.DSColor
import app.dadsaga.heroart.AvatarSkin
import app.dadsaga.heroart.ChildAvatar
import app.dadsaga.heroart.ChildAvatarDefaults
import app.dadsaga.heroart.ChildFeatures
import app.dadsaga.heroart.ChildGender
import app.dadsaga.heroart.ChildTrait
import app.dadsaga.presentation.R

/**
 * A child not born yet, beside the hero (ADR-0053 §2, ADR-0097 §7): a small heart in a circle, standing on the ground a
 * child would, in a frame the size of a child's. Decorative: the card around it names the child.
 *
 * @param size the canvas height a child would have here.
 */
@Composable
fun OnTheWayMark(
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val diameter = size * MARK_SHARE
    Box(
        modifier
            .size(width = size * ChildAvatarDefaults.ASPECT_RATIO.toFloat(), height = size)
            .padding(bottom = ChildAvatarDefaults.groundInset(size)),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            Modifier
                .size(diameter)
                .background(DSColor.surface, CircleShape)
                .border(max(1.dp, size * RING_SHARE), DSColor.accent.copy(alpha = RING_OPACITY), CircleShape)
                .padding(diameter * HEART_INSET),
        ) {
            Icon(
                painterResource(R.drawable.symbol_favorite_fill),
                contentDescription = null,
                tint = DSColor.accent,
            )
        }
    }
}

/**
 * A child as drawn (iOS's `CompanionFigure`): the code-drawn child, or [OnTheWayMark] while they are on the way, who
 * neither cheers nor wears a trait.
 *
 * @param features the look the dad chose for the child (ADR-0131 §2).
 * @param cheerTrigger raise it to make the child cheer.
 * @param traits what the child's captured firsts give them (ADR-0098 §5).
 */
@Suppress("LongParameterList") // ChildAvatar's, less its description.
@Composable
fun CompanionFigure(
    stage: CompanionStage,
    gender: ChildGender,
    skin: AvatarSkin,
    features: ChildFeatures,
    size: Dp,
    modifier: Modifier = Modifier,
    cheerTrigger: Int = 0,
    traits: Set<ChildTrait> = emptySet(),
) {
    val childStage = stage.childStage
    if (childStage == null) {
        OnTheWayMark(size, modifier)
    } else {
        ChildAvatar(
            childStage,
            gender,
            skin,
            modifier,
            size = size,
            cheerTrigger = cheerTrigger,
            traits = traits,
            features = features,
        )
    }
}

// iOS's OnTheWayMark, as shares of the child's canvas height and of the circle.
private const val MARK_SHARE = 0.34f
private const val RING_SHARE = 0.015f
private const val RING_OPACITY = 0.35f
private const val HEART_INSET = 0.26f
