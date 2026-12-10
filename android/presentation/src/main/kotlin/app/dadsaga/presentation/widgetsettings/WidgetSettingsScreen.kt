package app.dadsaga.presentation.widgetsettings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.scaled
import app.dadsaga.designsystem.style
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R
import app.dadsaga.presentation.shared.ContentUnavailable
import app.dadsaga.presentation.shared.PageTopBar
import app.dadsaga.presentation.shared.ReadableWidth
import app.dadsaga.presentation.shared.RowDivider
import app.dadsaga.presentation.shared.SETTINGS_ROW_MINIMUM_HEIGHT
import app.dadsaga.presentation.shared.SettingsSection
import app.dadsaga.presentation.shared.SheetError
import app.dadsaga.presentation.shared.SwitchRow
import app.dadsaga.presentation.shared.text

/** The widget's page with its view model (ADR-0114 §6), opened by the launcher: [onSaved] once the choice is stored. */
@Composable
fun WidgetSettingsRoute(
    viewModel: WidgetSettingsViewModel,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val currentOnSaved by rememberUpdatedState(onSaved)
    val isSaved = (state as? WidgetSettingsViewState.Loaded)?.isSaved == true
    LaunchedEffect(isSaved) { if (isSaved) currentOnSaved() }
    WidgetSettingsScreen(state, viewModel, onBack)
}

/** The page, stateless: a row per child, the photo's switch, and Save at the top. */
@Composable
fun WidgetSettingsScreen(
    state: WidgetSettingsViewState,
    actions: WidgetSettingsActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier,
        containerColor = DSColor.background,
        topBar = {
            PageTopBar(Strings.widgetSettings.text(), onBack) {
                if (state is WidgetSettingsViewState.Loaded) {
                    TextButton(onClick = actions::save, enabled = !state.isSaving) { Text(Strings.save.text()) }
                }
            }
        },
    ) { padding ->
        val page = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)
        when (state) {
            WidgetSettingsViewState.Loading -> {
                Box(page, contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }

            is WidgetSettingsViewState.Unavailable -> {
                ContentUnavailable(painterResource(R.drawable.symbol_auto_awesome_fill), state.message.text(), page)
            }

            is WidgetSettingsViewState.Loaded -> {
                Loaded(state, actions, page)
            }
        }
    }
}

@Composable
private fun Loaded(
    state: WidgetSettingsViewState.Loaded,
    actions: WidgetSettingsActions,
    modifier: Modifier,
) {
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(DSSpacing.m.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.widthIn(max = ReadableWidth).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(DSSpacing.l.dp),
        ) {
            SheetError(state.error?.text())
            SettingsSection(Strings.widgetChild, footer = Strings.widgetChildExplainer) {
                Column(Modifier.selectableGroup()) {
                    state.children.forEachIndexed { index, child ->
                        if (index > 0) RowDivider()
                        ChildRow(child.name, child.id == state.selectedID) { actions.selectChild(child.id) }
                    }
                }
            }
            SettingsSection(title = null) {
                SwitchRow(Strings.widgetShowPhoto, state.showsPhoto, actions::setShowsPhoto)
            }
        }
    }
}

@Composable
private fun ChildRow(
    name: String,
    isSelected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onSelect)
            .heightIn(min = scaled(SETTINGS_ROW_MINIMUM_HEIGHT, DSFont.body))
            .padding(horizontal = DSSpacing.m.dp, vertical = DSSpacing.s.dp),
        horizontalArrangement = Arrangement.spacedBy(DSSpacing.m.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, Modifier.weight(1f), style = DSFont.body.style, color = DSColor.textPrimary)
        RadioButton(selected = isSelected, onClick = null)
    }
}
