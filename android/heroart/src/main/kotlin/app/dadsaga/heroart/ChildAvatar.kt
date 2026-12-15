package app.dadsaga.heroart

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dadsaga.heroart.art.ArtCanvas
import kotlin.time.Duration.Companion.milliseconds

/**
 * A child companion, drawn from the same description iOS draws (ADR-0094 §4): iOS's `ChildAvatar`. It idles 0.7 s
 * ahead of the dad, grows in from its feet 100 ms after appearing, and springs into a cheer for 450 ms when
 * [cheerTrigger] rises (ADR-0095). With the system's animations off it stands at rest, cheers at once and doesn't grow
 * in.
 *
 * Every stage is drawn on the same canvas with its feet on the same ground line, so children of different ages standing
 * side by side keep their real height difference.
 *
 * @param size the canvas's height. A [ChildStage.KID] fills most of it; a [ChildStage.BABY] about half.
 * @param cheerTrigger raise it to make the child cheer. Lowering it does nothing.
 * @param traits changes earned by legendary moments.
 * @param features the look the dad chose for the child; nothing chosen draws the child's age and gender.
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
    features: ChildFeatures = ChildFeatures.STANDARD,
    contentDescription: String? = null,
) {
    val motion = rememberAvatarMotion(cheerTrigger, growDelay = GROW_DELAY)
    ArtCanvas(
        ChildFigureArt.CANVAS,
        modifier
            .then(imageSemantics(contentDescription))
            .size(width = size * ChildAvatarDefaults.ASPECT_RATIO.toFloat(), height = size)
            .grownIn(motion.grow, TransformOrigin(pivotFractionX = 0.5f, pivotFractionY = 1f)),
    ) {
        avatarFrame(motion.clock.pose(lead = CHILD_LEAD_SECONDS), motion.cheer.progress.value) { pose, isCheering ->
            ChildFigureArt.figure(stage, gender, skin, traits, pose, isCheering, features)
        }
    }
}

/** iOS's `.delay(0.1)` on the child's growing in. */
private val GROW_DELAY = 100.milliseconds

/** The child still, on its design canvas, scaled to the modifier's height: the reference set's and the probes'. */
@Suppress("LongParameterList") // The figure's inputs, as the builders take them.
@Composable
internal fun ChildFigure(
    stage: ChildStage,
    gender: ChildGender,
    skin: AvatarSkin,
    traits: Set<ChildTrait>,
    pose: HeroPose,
    isCheering: Boolean,
    modifier: Modifier = Modifier,
    features: ChildFeatures = ChildFeatures.STANDARD,
) {
    val node =
        remember(stage, gender, skin, traits, pose, isCheering, features) {
            ChildFigureArt.figure(stage, gender, skin, traits, pose, isCheering, features)
        }
    ArtCanvas(ChildFigureArt.CANVAS, modifier) { node }
}

/** iOS's `ChildAvatar.aspectRatio` and `groundInset(forSize:)`. */
object ChildAvatarDefaults {
    /** The avatar's width against its height: the design canvas's. */
    val ASPECT_RATIO: Double = ChildFigureArt.CANVAS.width / ChildFigureArt.CANVAS.height

    /** Between the bottom of an avatar [size] high and the ground it stands on. */
    fun groundInset(size: Dp): Dp = size * (ChildFigureArt.GROUND_INSET / ChildFigureArt.CANVAS.height).toFloat()
}
