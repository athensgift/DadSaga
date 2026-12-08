package app.dadsaga.presentation.settings

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSShape
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.lineHeight
import app.dadsaga.designsystem.scaled
import app.dadsaga.designsystem.style
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R
import app.dadsaga.presentation.family.FamilyRoute
import app.dadsaga.presentation.hero.HeroSettingsRoute
import app.dadsaga.presentation.shared.ReadableWidth
import app.dadsaga.presentation.shared.text
import app.dadsaga.presentation.wardrobe.WardrobeRoute
import app.dadsaga.designsystem.R as DesignSystemR

/**
 * The Settings tab with its view model (ADR-0108 §4, §7): the list, or the page open over it. With a page open, Back
 * is the page's own: its handler is composed after the root's, so it wins; with none, Back is the root's (Adventure).
 */
@Composable
fun SettingsRoute(viewModel: SettingsViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    when (val page = state.page) {
        null -> {
            SettingsScreen(viewModel)
        }

        is SettingsPage.Hero -> {
            BackHandler(onBack = viewModel::closePage)
            HeroSettingsRoute(page.model, onBack = viewModel::closePage)
        }

        is SettingsPage.Wardrobe -> {
            BackHandler(onBack = viewModel::closePage)
            WardrobeRoute(page.model, onBack = viewModel::closePage)
        }

        is SettingsPage.Family -> {
            // My family asks first with unsaved work, and waits while it saves (ADR-0108 §8).
            BackHandler(onBack = page.model::goBack)
            FamilyRoute(page.model)
        }
    }
}

/**
 * Settings' list, stateless (ADR-0108 §3): the map's column, at most [ReadableWidth] wide and centred, with the large
 * title, then "Hero & family" and its card of three rows. No other row, section or placeholder: 2.9b adds them.
 */
@Composable
fun SettingsScreen(
    actions: SettingsActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .background(DSColor.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = DSSpacing.m.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = ReadableWidth).fillMaxWidth()) {
            // iOS's large title, which scrolls away with the column here.
            Text(
                Strings.settings.text(),
                Modifier.padding(top = DSSpacing.m.dp, bottom = DSSpacing.l.dp).semantics { heading() },
                style = DSFont.largeTitle.style,
                color = DSColor.textPrimary,
            )
            Text(
                Strings.heroFamily.text(),
                Modifier
                    .padding(start = DSSpacing.m.dp, bottom = DSSpacing.s.dp)
                    .semantics { heading() },
                style = DSFont.subheadline.style,
                color = DSColor.textSecondary,
            )
            Column(Modifier.fillMaxWidth().clip(DSShape.card).background(DSColor.surface)) {
                SETTINGS_ROWS.forEachIndexed { index, row ->
                    if (index > 0) HorizontalDivider(Modifier.padding(start = DSSpacing.m.dp))
                    SettingsRowButton(row.title, row.icon) { actions.open(row.row) }
                }
            }
            Spacer(Modifier.height(DSSpacing.l.dp))
        }
    }
}

/** A row: a button with its symbol and title, and a chevron TalkBack skips. */
@Composable
private fun SettingsRowButton(
    title: LocalizedText,
    @DrawableRes icon: Int,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = scaled(ROW_MINIMUM_HEIGHT, DSFont.body))
            .padding(horizontal = DSSpacing.m.dp, vertical = DSSpacing.s.dp),
        horizontalArrangement = Arrangement.spacedBy(DSSpacing.m.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(DSFont.body.lineHeight()),
            tint = DSColor.accent,
        )
        Text(title.text(), Modifier.weight(1f), style = DSFont.body.style, color = DSColor.textPrimary)
        Icon(
            painterResource(DesignSystemR.drawable.symbol_chevron_right),
            contentDescription = null,
            modifier = Modifier.size(DSFont.caption.lineHeight()),
            tint = DSColor.textSecondary,
        )
    }
}

private class SettingsRowItem(
    val row: SettingsRow,
    val title: LocalizedText,
    @DrawableRes val icon: Int,
)

/** "Hero & family", in iOS's order. */
private val SETTINGS_ROWS =
    listOf(
        SettingsRowItem(SettingsRow.HERO, Strings.yourHero, R.drawable.symbol_person),
        SettingsRowItem(SettingsRow.WARDROBE, Strings.wardrobe, R.drawable.symbol_checkroom),
        SettingsRowItem(SettingsRow.FAMILY, Strings.myFamily, R.drawable.symbol_group),
    )

/** iOS's `.frame(minHeight: 52)`, grown with the text. */
private const val ROW_MINIMUM_HEIGHT = 52
