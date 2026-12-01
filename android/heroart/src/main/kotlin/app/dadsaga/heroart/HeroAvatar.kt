package app.dadsaga.heroart

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dadsaga.heroart.art.ArtCanvas

/**
 * The player's hero, drawn in code from the same description iOS draws (ADR-0093 §5): iOS's `HeroAvatar`, still, at
 * rest. It cheers as iOS does under Reduce Motion (ADR-0094 §4): the cheering figure at once, for 450 ms, when
 * [cheerTrigger] rises or the dad is tapped. The idle, the cheer's spring and the growing in come with 2.4d.
 *
 * @param size the avatar's height; its width is [HeroAvatarDefaults.ASPECT_RATIO] of it.
 * @param features the dad's hair, beard and glasses; `null` is the standard look, with the hair colour of [skin].
 * @param items earned gear to draw; at most one per slot (the last one wins).
 * @param medals boss medals on the chest; up to four are drawn.
 * @param cheerTrigger raise it to make the dad cheer. Lowering it does nothing.
 * @param contentDescription what TalkBack reads, as one image; `null` leaves the avatar out of the semantics.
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
) {
    val cheer = rememberCheer(cheerTrigger)
    HeroFigure(
        style = style,
        skin = skin,
        features = features ?: HeroFeatures(hairColor = skin.naturalHair),
        equipment = HeroEquipment(items, medals),
        pose = HeroPose.REST,
        isCheering = cheer.isCheering,
        modifier =
            modifier
                .then(imageSemantics(contentDescription))
                // As iOS's tap: it adds no semantics, so TalkBack reads one image with no action.
                .pointerInput(cheer) { detectTapGestures { cheer.tapped() } }
                .size(width = size * HeroAvatarDefaults.ASPECT_RATIO.toFloat(), height = size),
    )
}

/** iOS's `HeroAvatar.aspectRatio` and `groundInset(forSize:)`. */
object HeroAvatarDefaults {
    /** The avatar's width against its height: the design canvas's. */
    val ASPECT_RATIO: Double = HeroFigureArt.CANVAS.width / HeroFigureArt.CANVAS.height

    /** Between the bottom of an avatar [size] high and the ground it stands on. */
    fun groundInset(size: Dp): Dp = size * (HeroFigureArt.GROUND_INSET / HeroFigureArt.CANVAS.height).toFloat()
}

/** The whole character on its design canvas, drawn from its description, scaled to the modifier's height. */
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
    ArtCanvas(node, HeroFigureArt.CANVAS, modifier)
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
