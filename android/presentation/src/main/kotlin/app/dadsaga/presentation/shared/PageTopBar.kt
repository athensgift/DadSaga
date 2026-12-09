package app.dadsaga.presentation.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R

/**
 * The top of a page pushed from a tab (ADR-0108 §5, §6, §8): the back arrow, named "Back", the inline title as a
 * heading, and the page's [actions] at the end, on the ground's colour (iOS's inline navigation title). On a wide
 * window they keep to the page's column, at most [ReadableWidth] wide and centred, rather than the window's edges.
 *
 * @param backEnabled `false` while the page saves, as iOS's back button.
 */
@Composable
fun PageTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backEnabled: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Box(
        modifier
            .fillMaxWidth()
            .background(DSColor.background)
            .windowInsetsPadding(TopAppBarDefaults.windowInsets),
        contentAlignment = Alignment.TopCenter,
    ) {
        TopAppBar(
            title = {
                Text(title, Modifier.semantics { heading() }, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            modifier = Modifier.widthIn(max = ReadableWidth + (DSSpacing.m * 2).dp).fillMaxWidth(),
            navigationIcon = {
                IconButton(onClick = onBack, enabled = backEnabled) {
                    Icon(painterResource(R.drawable.symbol_arrow_back), contentDescription = Strings.back.text())
                }
            },
            actions = actions,
            // The box took the insets: the bar, centred away from the edges, adds none of its own.
            windowInsets = WindowInsets(0, 0, 0, 0),
            colors = TopAppBarDefaults.topAppBarColors(containerColor = DSColor.background),
        )
    }
}
