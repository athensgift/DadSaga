package app.dadsaga.heroart

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dadsaga.heroart.art.ArtCanvas

/**
 * A child companion, drawn from the same description iOS draws (ADR-0094 §4): iOS's `ChildAvatar`, still, at rest. It
 * cheers as iOS does under Reduce Motion: the cheering figure at once, for 450 ms. The idle and the cheer's spring come
 * with 2.4d.
 *
 * Every stage is drawn on the same canvas with its feet on the same ground line, so children of different ages standing
 * side by side keep their real height difference.
 *
 * @param size the canvas's height. A [ChildStage.KID] fills most of it; a [ChildStage.BABY] about half.
 * @param cheerTrigger raise it to make the child cheer. Lowering it does nothing.
 * @param traits changes earned by legendary moments.
 * @param contentDescription what TalkBack reads, as one image; `null` leaves the avatar out of the semantics.
 */
@Suppress("LongParameterList") // iOS's, with Compose's modifier and the description.
@Composable
fun ChildAvatar(
    stage: ChildStage,
    gender: ChildGender,
    skin: AvatarSkin,
    modifier: Modifier = Modifier,
    size: Dp = 120.dp,
    cheerTrigger: Int = 0,
    traits: Set<ChildTrait> = emptySet(),
    contentDescription: String? = null,
) {
    val cheer = rememberCheer(cheerTrigger)
    val isCheering = cheer.isCheering
    val node =
        remember(stage, gender, skin, traits, isCheering) {
            ChildFigureArt.figure(stage, gender, skin, traits, HeroPose.REST, isCheering)
        }
    ArtCanvas(
        node,
        ChildFigureArt.CANVAS,
        modifier
            .then(imageSemantics(contentDescription))
            .size(width = size * ChildAvatarDefaults.ASPECT_RATIO.toFloat(), height = size),
    )
}

/** iOS's `ChildAvatar.aspectRatio` and `groundInset(forSize:)`. */
object ChildAvatarDefaults {
    /** The avatar's width against its height: the design canvas's. */
    val ASPECT_RATIO: Double = ChildFigureArt.CANVAS.width / ChildFigureArt.CANVAS.height

    /** Between the bottom of an avatar [size] high and the ground it stands on. */
    fun groundInset(size: Dp): Dp = size * (ChildFigureArt.GROUND_INSET / ChildFigureArt.CANVAS.height).toFloat()
}
