package app.dadsaga.presentation.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.CelebrationBurst
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSHeroInk
import app.dadsaga.designsystem.DSShape
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.LocalHapticsEnabled
import app.dadsaga.designsystem.lineHeight
import app.dadsaga.designsystem.style
import app.dadsaga.presentation.R
import app.dadsaga.presentation.shared.text
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.time.Duration.Companion.milliseconds

/**
 * What a card just recorded grew, centred and fixed over home's list (iOS's `CelebrationOverlay`, ADR-0100 §6): the
 * badge growing from 0.6 with a fade on iOS's spring, a boss's burst behind it, and its haptic. The burst and the
 * haptic play once per celebration: the last id played is saved, so a recreation while the badge shows plays neither
 * again. The haptic is home's, not the dad's avatar's: his cheer's key tap for a quest, `Confirm` for a boss, played
 * here so it plays with the hero scrolled out of the list too (ADR-0100 §7, as built). How long it shows is home's view
 * model's, not the badge's.
 */
@Composable
internal fun CelebrationOverlay(
    celebration: Celebration?,
    modifier: Modifier = Modifier,
) {
    // The last one shown, so the badge leaves with its own text.
    var shown by remember { mutableStateOf(celebration) }
    if (celebration != null) shown = celebration
    var played by rememberSaveable { mutableIntStateOf(NONE) }
    var bursting by remember { mutableStateOf<Int?>(null) }
    val haptics = LocalHapticFeedback.current
    val hapticsEnabled = LocalHapticsEnabled.current
    LaunchedEffect(celebration?.id) {
        val current = celebration
        if (current == null) {
            // Ids start again with a new view model (after process death): only one shown now is remembered.
            played = NONE
            return@LaunchedEffect
        }
        if (current.id == played) return@LaunchedEffect
        played = current.id
        bursting = current.id
        if (hapticsEnabled) {
            haptics.performHapticFeedback(current.haptic(isEnabled = true)?.feedback ?: HapticFeedbackType.VirtualKey)
        }
    }
    AnimatedVisibility(
        visible = celebration != null,
        modifier = modifier,
        enter =
            scaleIn(iosSpring(BADGE_RESPONSE, BADGE_DAMPING), initialScale = GROW_FROM) +
                fadeIn(iosSpring(BADGE_RESPONSE, BADGE_DAMPING)),
        exit =
            scaleOut(iosSpring(BADGE_RESPONSE, BADGE_DAMPING), targetScale = GROW_FROM) +
                fadeOut(iosSpring(BADGE_RESPONSE, BADGE_DAMPING)),
    ) {
        val current = shown ?: return@AnimatedVisibility
        Box(contentAlignment = Alignment.Center) {
            current.burstColor?.takeIf { bursting == current.id }?.let { color ->
                // Keyed, so each celebration plays its own burst once.
                key(current.id) {
                    CelebrationBurst(color, sparkles = BURST_SPARKLES, delay = BURST_DELAY)
                }
            }
            CelebrationBadge(current, bounces = bursting == current.id)
        }
    }
}

/**
 * The badge (iOS's `CelebrationBadge`): "Your patience grew" in headline in the XP tint, a boss's badge beside its
 * medal in the boss tint, or a first's "👣 First steps" beside a star in the legendary tint (ADR-0104 §4), centred and
 * wrapping, on the surface with the bar's shadow. No glass (ADR-0092), no XP, level or title (ADR-0055 §6). One
 * TalkBack node, the celebration's announcement.
 */
@Composable
internal fun CelebrationBadge(
    celebration: Celebration,
    modifier: Modifier = Modifier,
    bounces: Boolean = true,
) {
    val spoken = celebration.announcement.text()
    Column(
        modifier
            .padding(horizontal = DSSpacing.m.dp)
            .floatingShadow(DSShape.card, DSColor.pair(DSHeroInk.ink))
            .background(DSColor.surface, DSShape.card)
            // An edge, so the badge stands apart from the cards under it where the shadow doesn't show (dark).
            .border(Dp.Hairline, DSColor.textSecondary.copy(alpha = EDGE_OPACITY), DSShape.card)
            .padding(horizontal = DSSpacing.l.dp, vertical = DSSpacing.m.dp)
            .clearAndSetSemantics { contentDescription = spoken },
        verticalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        celebration.skill?.let {
            Text(it.text(), style = DSFont.headline.style, color = DSColor.xp, textAlign = TextAlign.Center)
        }
        celebration.badge?.let { BouncingLabel(it.text(), celebration.id, bounces) }
        celebration.moment?.let { MomentLabel(it.text()) }
    }
}

/** A first's title beside a star, both in the legendary tint, as iOS's `star.fill` label. */
@Composable
private fun MomentLabel(text: String) {
    val color = DSColor.legendary
    val font = DSFont.headline
    Row(horizontalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp), verticalAlignment = Alignment.Top) {
        Icon(
            painterResource(R.drawable.symbol_star_fill),
            contentDescription = null,
            modifier = Modifier.size(font.lineHeight()),
            tint = color,
        )
        Text(text, style = font.style, color = color, textAlign = TextAlign.Center)
    }
}

/**
 * A boss's badge beside `military_tech`, iOS's rosette: the symbol springs to 1.2 and back once per celebration, only
 * while [bounces] (not again after a recreation).
 */
@Composable
private fun BouncingLabel(
    text: String,
    id: Int,
    bounces: Boolean,
) {
    val bounce = remember { Animatable(1f) }
    // Keyed by both: the overlay marks the celebration bursting just after its first frame.
    LaunchedEffect(id, bounces) {
        if (!bounces) return@LaunchedEffect
        // With the system's animations off it stays still, as iOS's under Reduce Motion.
        if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) return@LaunchedEffect
        bounce.animateTo(BOUNCE_TO, iosSpring(BOUNCE_RESPONSE, BOUNCE_DAMPING))
        bounce.animateTo(1f, iosSpring(BOUNCE_RESPONSE, BOUNCE_DAMPING))
    }
    val color = DSColor.boss
    val font = DSFont.headline
    Row(horizontalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp), verticalAlignment = Alignment.Top) {
        Icon(
            painterResource(R.drawable.symbol_military_tech),
            contentDescription = null,
            modifier =
                Modifier.size(font.lineHeight()).graphicsLayer {
                    scaleX = bounce.value
                    scaleY = bounce.value
                },
            tint = color,
        )
        Text(text, style = font.style, color = color, textAlign = TextAlign.Center)
    }
}

/** The burst behind the badge, for moments bigger than a quest: a boss's tint, a first's legendary one. */
private val Celebration.burstColor: Color?
    @Composable
    get() =
        when (highlight) {
            Celebration.Highlight.QUEST -> null
            Celebration.Highlight.BOSS -> DSColor.boss
            Celebration.Highlight.MOMENT -> DSColor.legendary
        }

/** Android names haptics by what happened: iOS's heavy impact and success are both its "confirm" (ADR-0100 §7). */
internal val CelebrationHaptic.feedback: HapticFeedbackType
    get() =
        when (this) {
            CelebrationHaptic.HEAVY, CelebrationHaptic.SUCCESS -> HapticFeedbackType.Confirm
        }

/** iOS's floating shadow, the bar's and the badge's: [ink] (the hero ink) at 0.15, radius 12, 4 down. */
internal fun Modifier.floatingShadow(
    shape: Shape,
    ink: Color,
): Modifier =
    dropShadow(
        shape,
        Shadow(
            radius = SHADOW_RADIUS.dp,
            color = ink.copy(alpha = SHADOW_OPACITY),
            offset = DpOffset(0.dp, SHADOW_Y.dp),
        ),
    )

/** iOS's `.spring(response:dampingFraction:)` in Compose's terms: stiffness (2π / response)², at unit mass. */
internal fun <T> iosSpring(
    response: Double,
    dampingFraction: Float,
): SpringSpec<T> {
    val omega = 2 * PI / response
    return spring(dampingRatio = dampingFraction, stiffness = (omega * omega).toFloat())
}

private const val NONE = 0
private const val EDGE_OPACITY = 0.25f
private const val GROW_FROM = 0.6f
private const val BADGE_RESPONSE = 0.4
private const val BADGE_DAMPING = 0.7f
private const val BOUNCE_TO = 1.2f
private const val BOUNCE_RESPONSE = 0.3
private const val BOUNCE_DAMPING = 0.5f
private const val BURST_SPARKLES = 10

/** The card's sheet is still closing when the celebration starts. */
private val BURST_DELAY = 350.milliseconds
private const val SHADOW_RADIUS = 12
private const val SHADOW_OPACITY = 0.15f
private const val SHADOW_Y = 4
