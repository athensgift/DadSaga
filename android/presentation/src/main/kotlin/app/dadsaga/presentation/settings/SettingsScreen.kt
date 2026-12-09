package app.dadsaga.presentation.settings

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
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
import app.dadsaga.presentation.datatransfer.DataExportRoute
import app.dadsaga.presentation.family.FamilyRoute
import app.dadsaga.presentation.hero.HeroSettingsRoute
import app.dadsaga.presentation.shared.AppearanceChoice
import app.dadsaga.presentation.shared.MenuOption
import app.dadsaga.presentation.shared.MenuRow
import app.dadsaga.presentation.shared.PreferencesChoice
import app.dadsaga.presentation.shared.ReadableWidth
import app.dadsaga.presentation.shared.RowIcon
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
    LifecycleStartEffect(viewModel) {
        viewModel.screenStarted()
        onStopOrDispose {}
    }
    when (val page = state.page) {
        null -> {
            val preferences by viewModel.preferences.collectAsStateWithLifecycle()
            SettingsScreen(state, preferences, viewModel.content, viewModel, rememberSettingsLinks())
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

        is SettingsPage.Data -> {
            // Its own Back handler consumes Back while a copy works (ADR-0109 §8).
            DataExportRoute(page.model, onBack = viewModel::closePage)
        }
    }
}

/**
 * Settings' list, stateless (ADR-0108 §3, ADR-0109 §6): the map's column, at most [ReadableWidth] wide and centred,
 * with the large title, then iOS's sections in iOS's order: Preferences, Hero & family, Your data, Support, About,
 * then Start over. Each is a heading, a card of rows and, for some, a footer. A row whose link isn't set is hidden.
 */
@Suppress("LongParameterList") // The state, the root's preferences, the content, the actions and the links.
@Composable
fun SettingsScreen(
    state: SettingsViewState,
    preferences: PreferencesChoice,
    content: SettingsContent,
    actions: SettingsActions,
    links: SettingsLinks,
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
        Column(
            Modifier.widthIn(max = ReadableWidth).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(DSSpacing.l.dp),
        ) {
            // iOS's large title, which scrolls away with the column here.
            Text(
                Strings.settings.text(),
                Modifier.padding(top = DSSpacing.m.dp).semantics { heading() },
                style = DSFont.largeTitle.style,
                color = DSColor.textPrimary,
            )
            PreferencesSection(state.language, preferences, actions)
            SettingsSection(Strings.heroFamily) {
                SETTINGS_ROWS.forEachIndexed { index, row ->
                    if (index > 0) RowDivider()
                    SettingsRowButton(row.title, row.icon) { actions.open(row.row) }
                }
            }
            SettingsSection(Strings.yourData) {
                SettingsRowButton(
                    Strings.exportAndImport,
                    R.drawable.symbol_hard_drive,
                ) { actions.open(SettingsRow.DATA) }
            }
            SupportSection(content, actions, links)
            AboutSection(content, links)
            StartOverSection(state, actions)
            Spacer(Modifier.height(DSSpacing.s.dp))
        }
    }
    if (state.isConfirmingStartOver) StartOverQuestion(actions)
    state.mailFallback?.let { MailFallbackAlert(it, actions) }
}

/** Language, Appearance and Haptics (ADR-0109 §4, §5). */
@Composable
private fun PreferencesSection(
    language: LanguageChoice,
    preferences: PreferencesChoice,
    actions: SettingsActions,
) {
    SettingsSection(Strings.preferences) {
        MenuRow(
            title = Strings.language,
            options = LANGUAGE_OPTIONS,
            selectedID = language.name,
            onSelect = { actions.setLanguage(LanguageChoice.valueOf(it)) },
            icon = R.drawable.symbol_language,
        )
        RowDivider()
        MenuRow(
            title = Strings.appearance,
            options = APPEARANCE_OPTIONS,
            selectedID = preferences.appearance.name,
            onSelect = { actions.setAppearance(AppearanceChoice.valueOf(it)) },
            icon = R.drawable.symbol_contrast,
        )
        RowDivider()
        HapticsRow(preferences.isHapticsEnabled, actions::setHapticsEnabled)
    }
}

/** A switch on the row's whole width, one node for TalkBack. */
@Composable
private fun HapticsRow(
    isEnabled: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = isEnabled, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = scaled(ROW_MINIMUM_HEIGHT, DSFont.body))
            .padding(horizontal = DSSpacing.m.dp, vertical = DSSpacing.s.dp),
        horizontalArrangement = Arrangement.spacedBy(DSSpacing.m.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowIcon(R.drawable.symbol_vibration)
        Text(Strings.haptics.text(), Modifier.weight(1f), style = DSFont.body.style, color = DSColor.textPrimary)
        Switch(checked = isEnabled, onCheckedChange = null)
    }
}

/** Contact us, Rate DadSaga and Tell a friend (ADR-0109 §6); hidden with none configured. */
@Composable
private fun SupportSection(
    content: SettingsContent,
    actions: SettingsActions,
    links: SettingsLinks,
) {
    val contact = content.contact
    val listing = content.playListing
    if (contact == null && listing == null) return
    SettingsSection(Strings.support) {
        if (contact != null) {
            SettingsRowButton(Strings.contactUs, R.drawable.symbol_mail, chevron = false) {
                if (!links.contact(contact)) actions.mailFailed()
            }
        }
        if (listing != null) {
            if (contact != null) RowDivider()
            SettingsRowButton(Strings.rateDadsaga, R.drawable.symbol_star, chevron = false) { links.rate(listing) }
            RowDivider()
            SettingsRowButton(Strings.tellAFriend, R.drawable.symbol_share, chevron = false) {
                links.tellAFriend(listing)
            }
        }
    }
}

/** The version, the privacy policy's link and the privacy statement (ADR-0109 §6). */
@Composable
private fun AboutSection(
    content: SettingsContent,
    links: SettingsLinks,
) {
    SettingsSection(Strings.about, footer = Strings.privacyStatement) {
        Row(
            Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {}
                .heightIn(min = scaled(ROW_MINIMUM_HEIGHT, DSFont.body))
                .padding(horizontal = DSSpacing.m.dp, vertical = DSSpacing.s.dp),
            horizontalArrangement = Arrangement.spacedBy(DSSpacing.m.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RowIcon(R.drawable.symbol_info)
            Text(Strings.version.text(), Modifier.weight(1f), style = DSFont.body.style, color = DSColor.textPrimary)
            Text(content.version, style = DSFont.body.style, color = DSColor.textSecondary)
        }
        content.privacyPolicy?.let { policy ->
            RowDivider()
            val url = policy.text()
            SettingsRowButton(Strings.privacyPolicy, R.drawable.symbol_back_hand, chevron = false) { links.open(url) }
        }
    }
}

/** The last section: the row in the destructive colour, its footer, and a failure's sentence (ADR-0109 §7). */
@Composable
private fun StartOverSection(
    state: SettingsViewState,
    actions: SettingsActions,
) {
    SettingsSection(
        title = null,
        footer = state.errorMessage ?: Strings.startOverFooter,
        isError = state.errorMessage != null,
    ) {
        SettingsRowButton(
            Strings.startOver,
            R.drawable.symbol_restart_alt,
            chevron = false,
            tint = MaterialTheme.colorScheme.error,
            textColor = MaterialTheme.colorScheme.error,
            enabled = !state.isStartingOver,
            onClick = actions::askToStartOver,
        )
    }
}

/** iOS's question: what goes, and that it can't be undone. Dismissing it is Cancel. */
@Composable
private fun StartOverQuestion(actions: SettingsActions) {
    AlertDialog(
        onDismissRequest = actions::cancelStartOver,
        title = { Text(Strings.startOverQuestion.text()) },
        text = { Text(Strings.startOverMessage.text()) },
        confirmButton = {
            TextButton(onClick = actions::startOver) {
                Text(Strings.deleteEverything.text(), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = actions::cancelStartOver) { Text(Strings.cancel.text()) } },
    )
}

/** No email app took the contact: the address, to copy (iOS's `MailFallback`). Copying needs no permission. */
@Composable
private fun MailFallbackAlert(
    fallback: MailFallback,
    actions: SettingsActions,
) {
    val clipboard = LocalClipboardManager.current
    AlertDialog(
        onDismissRequest = actions::closeMailFallback,
        title = { Text(fallback.title.text()) },
        confirmButton = { TextButton(onClick = actions::closeMailFallback) { Text(Strings.ok.text()) } },
        dismissButton = {
            TextButton(
                onClick = {
                    clipboard.setText(AnnotatedString(fallback.address))
                    actions.closeMailFallback()
                },
            ) { Text(Strings.copyAddress.text()) }
        },
    )
}

/** A section: its heading (none for Start over), its card of rows, and a footer in secondary text under it. */
@Composable
private fun SettingsSection(
    title: LocalizedText?,
    footer: LocalizedText? = null,
    isError: Boolean = false,
    rows: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp)) {
        if (title != null) {
            Text(
                title.text(),
                Modifier.padding(start = DSSpacing.m.dp).semantics { heading() },
                style = DSFont.subheadline.style,
                color = DSColor.textSecondary,
            )
        }
        Column(Modifier.fillMaxWidth().clip(DSShape.card).background(DSColor.surface), content = rows)
        if (footer != null) {
            Text(
                footer.text(),
                Modifier
                    .padding(horizontal = DSSpacing.m.dp)
                    .semantics { if (isError) liveRegion = LiveRegionMode.Polite },
                style = DSFont.caption.style,
                color = if (isError) MaterialTheme.colorScheme.error else DSColor.textSecondary,
            )
        }
    }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(Modifier.padding(start = DSSpacing.m.dp))
}

/** A row: a button with its symbol and title and, when it opens a page, a chevron; TalkBack skips both symbols. */
@Suppress("LongParameterList") // The title, the symbol, the chevron, the two colours, whether it works, the tap.
@Composable
private fun SettingsRowButton(
    title: LocalizedText,
    @DrawableRes icon: Int,
    chevron: Boolean = true,
    tint: Color = DSColor.accent,
    textColor: Color = DSColor.textPrimary,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = scaled(ROW_MINIMUM_HEIGHT, DSFont.body))
            .padding(horizontal = DSSpacing.m.dp, vertical = DSSpacing.s.dp),
        horizontalArrangement = Arrangement.spacedBy(DSSpacing.m.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowIcon(icon, tint)
        Text(
            title.text(),
            Modifier.weight(1f),
            style = DSFont.body.style,
            color = textColor,
        )
        if (chevron) {
            Icon(
                painterResource(DesignSystemR.drawable.symbol_chevron_right),
                contentDescription = null,
                modifier = Modifier.size(DSFont.caption.lineHeight()),
                tint = DSColor.textSecondary,
            )
        }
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

/** The languages' own names, the same in both languages; "Automatic" is the catalog's. */
private val LANGUAGE_OPTIONS =
    listOf(
        MenuOption(LanguageChoice.AUTOMATIC.name, Strings.automatic),
        MenuOption(LanguageChoice.ENGLISH.name, LocalizedText.Verbatim("English")),
        MenuOption(LanguageChoice.GREEK.name, LocalizedText.Verbatim("Ελληνικά")),
    )

private val APPEARANCE_OPTIONS =
    listOf(
        MenuOption(AppearanceChoice.SYSTEM.name, Strings.automatic),
        MenuOption(AppearanceChoice.LIGHT.name, Strings.light),
        MenuOption(AppearanceChoice.DARK.name, Strings.dark),
    )

/** iOS's `.frame(minHeight: 52)`, grown with the text. */
private const val ROW_MINIMUM_HEIGHT = 52
