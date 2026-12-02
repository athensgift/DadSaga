package app.dadsaga.presentation.root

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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.PrimaryButton
import app.dadsaga.designsystem.lineHeight
import app.dadsaga.designsystem.style
import app.dadsaga.presentation.R
import app.dadsaga.presentation.shared.ReadableWidth
import app.dadsaga.presentation.shared.text

/**
 * The calm screen (ADR-0026, ADR-0096 §4), iOS's `StoreUnavailableView`: the saga couldn't be opened, everything is
 * still on the phone, and "Try again" reads it again. It blames no one and offers no reset (ADR-0006). Centred while it
 * fits, it scrolls at large text sizes so the button is always reachable.
 */
@Composable
fun StoreUnavailableScreen(
    state: RootViewState.Unavailable,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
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
            Icon(
                painterResource(R.drawable.symbol_book),
                contentDescription = null,
                modifier = Modifier.size(DSFont.title.lineHeight() * 2),
                tint = DSColor.textPrimary,
            )
            Text(
                state.title.text(),
                Modifier.semantics { heading() },
                style = DSFont.title.style,
                color = DSColor.textPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                state.message.text(),
                style = DSFont.body.style,
                color = DSColor.textSecondary,
                textAlign = TextAlign.Center,
            )
            Box(Modifier.padding(top = DSSpacing.s.dp)) {
                PrimaryButton(state.retry.text(), onClick = onRetry)
            }
        }
    }
}
