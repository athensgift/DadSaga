package app.dadsaga.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.dadsaga.application.AppLink
import app.dadsaga.designsystem.ColorPair
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSFontSpec
import app.dadsaga.designsystem.DSGround
import app.dadsaga.designsystem.DSPhotoLabel
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.DSText
import app.dadsaga.designsystem.DSTint
import app.dadsaga.designsystem.style
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.resolve
import app.dadsaga.localization.resourcesInAppLanguage

/**
 * iOS's `HomeWidgetView` (ADR-0114 §5): the message, the quest alone, or the quest with the moment beside it. Colours
 * are the tokens' light and dark pairs, which the launcher chooses between, so the widget follows the phone's look.
 */
@Composable
internal fun HomeWidgetView(
    shown: ShownWidget,
    intent: (Context, AppLink?) -> Intent,
) {
    val context = LocalContext.current

    fun opens(link: AppLink?) = GlanceModifier.clickable(actionStartActivity(intent(context, link)))

    val widget =
        GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(DSGround.surface.provider())
            .cornerRadius(android.R.dimen.system_app_widget_background_radius)
    when (val content = shown.content) {
        is HomeWidgetContent.Message -> {
            MessageTile(content.text, widget.then(opens(null)))
        }

        is HomeWidgetContent.Tiles -> {
            if (LocalSize.current.width >= HomeGlanceWidget.MEDIUM.width) {
                Row(widget) {
                    val half = GlanceModifier.defaultWeight().fillMaxHeight()
                    QuestTile(content.quest, content.childName, half.then(opens(content.quest.link)))
                    MomentTile(content.moment, shown.photo, half.then(opens(content.moment.link)))
                }
            } else {
                QuestTile(content.quest, content.childName, widget.then(opens(content.quest.link)))
            }
        }
    }
}

@Composable
private fun QuestTile(
    quest: HomeWidgetContent.QuestTile,
    childName: String?,
    modifier: GlanceModifier,
) {
    Column(modifier.padding(DSSpacing.m.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Symbol(R.drawable.symbol_escalator_warning, DSTint.accent, HEADER_SYMBOL)
            Spacer(GlanceModifier.width(DSSpacing.xs.dp))
            Line(quest.header.text(), DSFont.caption, DSTint.accent.provider(), maxLines = LABEL_LINES)
        }
        if (childName != null) Line(childName, DSFont.caption, DSText.secondary.provider())
        Spacer(GlanceModifier.defaultWeight())
        Line(quest.title.text(), DSFont.headline, DSText.primary.provider(), maxLines = TITLE_LINES)
        quest.skill?.let { Line(it.text(), DSFont.caption, DSTint.xp.provider()) }
        quest.doneText?.let { Line(it.text(), DSFont.caption, DSTint.xp.provider(), maxLines = LABEL_LINES) }
    }
}

/** One thing to TalkBack: the moment and its day. */
@Composable
private fun MomentTile(
    moment: HomeWidgetContent.MomentTile,
    photo: Bitmap?,
    modifier: GlanceModifier,
) {
    val title = moment.title.text()
    val date = moment.date?.text()
    val tile = modifier.semantics { contentDescription = listOfNotNull(title, date).joinToString() }
    if (photo != null) {
        Box(tile, contentAlignment = Alignment.BottomStart) {
            Image(ImageProvider(photo), null, GlanceModifier.fillMaxSize(), contentScale = ContentScale.Crop)
            // iOS fades the photo's lower half; a launcher draws no gradient from our tokens, so a band.
            Column(
                GlanceModifier
                    .fillMaxWidth()
                    .background(opaque(DSPhotoLabel.ground).copy(alpha = DSPhotoLabel.groundOpacity.toFloat()))
                    .padding(horizontal = DSSpacing.m.dp, vertical = DSSpacing.s.dp),
            ) {
                MomentCaption("${moment.emoji} $title", date, ColorProvider(opaque(DSPhotoLabel.text)))
            }
        }
    } else {
        Column(tile.background(DSTint.legendary.provider(DSTint.washOpacity)).padding(DSSpacing.m.dp)) {
            Line(moment.header.text(), DSFont.caption, DSTint.legendary.provider())
            Spacer(GlanceModifier.defaultWeight())
            Line(moment.emoji, DSFont.title, DSText.primary.provider())
            MomentCaption(title, date, DSText.primary.provider())
        }
    }
}

/** With no day it is the calm line of no moments yet: smaller, and room for all of it. */
@Composable
private fun MomentCaption(
    title: String,
    date: String?,
    color: ColorProvider,
) {
    if (date == null) {
        Line(title, DSFont.caption, color, maxLines = EMPTY_LINES)
    } else {
        Line(title, DSFont.smallSymbol, color, maxLines = 2)
        Line(date, DSFont.caption, color)
    }
}

@Composable
private fun MessageTile(
    text: LocalizedText,
    modifier: GlanceModifier,
) {
    Column(modifier.padding(DSSpacing.m.dp)) {
        Symbol(R.drawable.symbol_auto_awesome_fill, DSTint.legendary, MESSAGE_SYMBOL)
        Spacer(GlanceModifier.defaultWeight().height(0.dp))
        Line(text.text(), DSFont.subheadline, DSText.primary.provider(), maxLines = Int.MAX_VALUE)
    }
}

@Composable
private fun Symbol(
    @DrawableRes icon: Int,
    tint: ColorPair,
    size: Int,
) {
    Image(ImageProvider(icon), null, GlanceModifier.size(size.dp), colorFilter = ColorFilter.tint(tint.provider()))
}

@Composable
private fun Line(
    text: String,
    font: DSFontSpec,
    color: ColorProvider,
    maxLines: Int = 1,
) {
    Text(text.withRoomForItsTonos(), style = font.glanceStyle(color), maxLines = maxLines)
}

/**
 * The tonos of «Έ» is drawn to the left of where the line starts, and the launcher's `TextView` cuts what is outside
 * its text area, padding or not. A thin space moves the letter in.
 */
internal fun String.withRoomForItsTonos(): String = if (firstOrNull() in TONOS_CAPITALS) THIN_SPACE + this else this

/** In the app's language, not the launcher's: resolved here, at every refresh. */
@Composable
private fun LocalizedText.text(): String = resolve(LocalContext.current.resourcesInAppLanguage())

/** The token's size and nearest weight: a widget's text has three. */
private fun DSFontSpec.glanceStyle(color: ColorProvider): TextStyle {
    val style = style(typography)
    val weight = style.fontWeight?.weight ?: FontWeight.Normal.value
    return TextStyle(
        color = color,
        fontSize = style.fontSize,
        fontWeight =
            when {
                weight > FontWeight.Medium.value -> FontWeight.Bold
                weight == FontWeight.Medium.value -> FontWeight.Medium
                else -> FontWeight.Normal
            },
    )
}

private val typography = Typography()

private fun opaque(rgb: Int): Color = Color(OPAQUE or rgb)

private fun ColorPair.provider(opacity: Double = 1.0): ColorProvider =
    ColorProvider(
        day = opaque(light).copy(alpha = opacity.toFloat()),
        night = opaque(dark).copy(alpha = opacity.toFloat()),
    )

/** The alpha over a token's 0xRRGGBB. */
internal const val OPAQUE = 0xFF shl 24

internal val TONOS_CAPITALS = "ΆΈΉΊΌΎΏ".toSet()
private const val THIN_SPACE = "\u2009"
private const val TITLE_LINES = 3

/** One in English; «Αποστολή της εβδομάδας» and «✓ Έγινε αυτή την εβδομάδα» need a second at two cells. */
private const val LABEL_LINES = 2

/** iOS's line limit for the sentence shown when there is no moment yet. */
private const val EMPTY_LINES = 4
private const val HEADER_SYMBOL = 16
private const val MESSAGE_SYMBOL = 28
