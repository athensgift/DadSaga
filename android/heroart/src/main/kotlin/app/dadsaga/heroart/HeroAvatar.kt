package app.dadsaga.heroart

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.LocalHapticsEnabled
import app.dadsaga.heroart.art.ArtCanvas
import kotlin.time.Duration

/**
 * The player's hero, drawn in code from the same description iOS draws (ADR-0093 §5): iOS's `HeroAvatar`. He idles,
 * grows in the first time he appears, and springs into a cheer for 450 ms when [cheerTrigger] rises or he is tapped
 * (ADR-0095). With the system's animations off he stands at rest, cheers at once and doesn't grow in. Each cheer that
 * starts plays a key tap through `LocalHapticFeedback`, unless `LocalHapticsEnabled` is off (ADR-0100 §7).
 *
 * @param size the avatar's height; its width is [HeroAvatarDefaults.ASPECT_RATIO] of it.
 * @param features the dad's hair, beard and glasses; `null` is the standard look, with the hair colour of [skin].
 * @param items earned gear to draw; at most one per slot (the last one wins).
 * @param medals boss medals on the chest; up to four are drawn.
 * @param cheerTrigger raise it to make the dad cheer. Lowering it does nothing.
 * @param contentDescription what TalkBack reads, as one image; `null` leaves the avatar out of the semantics.
 * @param hapticOnTrigger whether a cheer [cheerTrigger] starts plays the key tap too; home's celebrations play their
 *   own, so it plays with the dad scrolled out of view (ADR-0100 §7, as built). A tapped cheer always plays it.
 */
@Suppress("LongParameterList") // iOS's, with Compose's modifier and the description.
@Composable
fun HeroAvatar(
    style: HeroStyle,
    modifier: Modifier = Modifier,
    size: Dp = 200.dp,
    skin: AvatarSkin = AvatarSkin.MEDIUM_LIGHT,
    features: HeroFeatures? = null,
    items: List<HeroItem> = emptyList(),
    medals: Int = 0,
    cheerTrigger: Int = 0,
    contentDescription: String? = null,
    hapticOnTrigger: Boolean = true,
) {
    val haptics = LocalHapticFeedback.current
    val hapticsEnabled = LocalHapticsEnabled.current
    // iOS's `.impact` on each cheer: a light key tap, once per cheer that starts (ADR-0100 §7).
    val motion =
        rememberAvatarMotion(cheerTrigger, growDelay = Duration.ZERO) { byTap ->
            if (hapticsEnabled &&
                (byTap || hapticOnTrigger)
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
            }
        }
    val looks = features ?: HeroFeatures(hairColor = skin.naturalHair)
    val equipment = HeroEquipment(items, medals)
    ArtCanvas(
        HeroFigureArt.CANVAS,
        modifier
            .then(imageSemantics(contentDescription))
            // As iOS's tap: it adds no semantics, so TalkBack reads one image with no action. Before the growing in's
            // layer, so the whole frame is its target whatever the scale.
            .pointerInput(motion.cheer) { detectTapGestures { motion.cheer.tapped() } }
            .size(width = size * HeroAvatarDefaults.ASPECT_RATIO.toFloat(), height = size)
            .grownIn(motion.grow, TransformOrigin.Center),
    ) {
        avatarFrame(motion.clock.pose(lead = 0.0), motion.cheer.progress.value) { pose, isCheering ->
            HeroFigureArt.figure(style, skin, looks, equipment, pose, isCheering)
        }
    }
}

/** iOS's `HeroAvatar.aspectRatio` and `groundInset(forSize:)`. */
object HeroAvatarDefaults {
    /** The avatar's width against its height: the design canvas's. */
    val ASPECT_RATIO: Double = HeroFigureArt.CANVAS.width / HeroFigureArt.CANVAS.height

    /** Between the bottom of an avatar [size] high and the ground it stands on. */
    fun groundInset(size: Dp): Dp = size * (HeroFigureArt.GROUND_INSET / HeroFigureArt.CANVAS.height).toFloat()
}

/** The whole character still on its design canvas, scaled to the modifier's height: the reference set's. */
@Suppress("LongParameterList") // The figure's inputs, as the builders take them.
@Composable
internal fun HeroFigure(
    style: HeroStyle,
    skin: AvatarSkin,
    features: HeroFeatures,
    equipment: HeroEquipment,
    pose: HeroPose,
    isCheering: Boolean,
    modifier: Modifier = Modifier,
) {
    val node =
        remember(style, skin, features, equipment, pose, isCheering) {
            HeroFigureArt.figure(style, skin, features, equipment, pose, isCheering)
        }
    ArtCanvas(HeroFigureArt.CANVAS, modifier) { node }
}

/** One image node TalkBack reads as [contentDescription]; none when it is `null`. */
internal fun imageSemantics(contentDescription: String?): Modifier =
    if (contentDescription == null) {
        Modifier
    } else {
        Modifier.semantics {
            this.contentDescription = contentDescription
            role = Role.Image
        }
    }
