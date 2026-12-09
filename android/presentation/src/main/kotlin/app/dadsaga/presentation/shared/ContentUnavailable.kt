package app.dadsaga.presentation.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.lineHeight
import app.dadsaga.designsystem.style

/**
 * A screen that has nothing to show yet, and one way on (iOS's `ContentUnavailableView`, ADR-0097 §9): a decorative
 * symbol, the title as a heading, an optional message and the [action], if any (Settings' pages have none, ADR-0108
 * §5). Centred while it fits, it scrolls at large text sizes so the action is always reachable.
 */
@Composable
fun ContentUnavailable(
    icon: Painter,
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(DSColor.background)
            .safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier
                .widthIn(max = ReadableWidth)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                // Inside the scroll: at least the screen's height, so the column is centred until it has to scroll.
                .heightIn(min = maxHeight)
                .padding(DSSpacing.l.dp),
            verticalArrangement = Arrangement.spacedBy(DSSpacing.m.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ContentUnavailableContent(icon, title, message, action)
        }
    }
}

/**
 * [ContentUnavailable]'s column without its screen (ADR-0098 §7): the symbol, the title as a heading, the message and
 * the action, centred. Home's empty adventure draws it inline, in its own column, with no action.
 */
@Composable
fun ContentUnavailableContent(
    icon: Painter,
    title: String,
    message: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Icon(
        icon,
        contentDescription = null,
        modifier = Modifier.size(DSFont.title.lineHeight() * 2),
        tint = DSColor.textPrimary,
    )
    Text(
        title,
        Modifier.semantics { heading() },
        style = DSFont.title.style,
        color = DSColor.textPrimary,
        textAlign = TextAlign.Center,
    )
    message?.let {
        Text(it, style = DSFont.body.style, color = DSColor.textSecondary, textAlign = TextAlign.Center)
    }
    action?.let { Box(Modifier.padding(top = DSSpacing.s.dp)) { it() } }
}
