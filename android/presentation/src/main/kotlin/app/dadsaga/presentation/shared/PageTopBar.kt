package app.dadsaga.presentation.shared

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import app.dadsaga.designsystem.DSColor
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R

/**
 * The top of a page pushed from a tab (ADR-0108 §5, §6, §8): the back arrow, named "Back", the inline title as a
 * heading, and the page's [actions] at the end, on the ground's colour (iOS's inline navigation title).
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
    TopAppBar(
        title = {
            Text(title, Modifier.semantics { heading() }, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        modifier = modifier,
        navigationIcon = {
            IconButton(onClick = onBack, enabled = backEnabled) {
                Icon(painterResource(R.drawable.symbol_arrow_back), contentDescription = Strings.back.text())
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = DSColor.background),
    )
}
