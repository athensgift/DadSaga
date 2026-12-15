package app.dadsaga.presentation.family

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.style
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R
import app.dadsaga.presentation.shared.ChildEditorCard
import app.dadsaga.presentation.shared.ContentUnavailable
import app.dadsaga.presentation.shared.DiscardChangesDialog
import app.dadsaga.presentation.shared.DiscardQuestion
import app.dadsaga.presentation.shared.PageTopBar
import app.dadsaga.presentation.shared.PartnerRow
import app.dadsaga.presentation.shared.ReadableWidth
import app.dadsaga.presentation.shared.ScreenForegroundEffect
import app.dadsaga.presentation.shared.SheetError
import app.dadsaga.presentation.shared.text

/**
 * "My family" with its view model (ADR-0108 §8): each start of the screen reads "today" again, so a child can be born
 * today. The page closes itself, through the view model's `onClose`.
 */
@Composable
fun FamilyRoute(viewModel: FamilyViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ScreenForegroundEffect(viewModel, viewModel::screenStarted) {}
    FamilyScreen(state, viewModel)
}

/**
 * "My family", stateless (ADR-0108 §8): under the page's bar (Back asks first with unsaved work; "Save" waits for a
 * change it can save), one column at most [ReadableWidth] wide: a card per child, "Add a child" while there is room,
 * the removed children, the partner row and the footnote. The error is pinned above the navigation bar. No counts.
 */
@Composable
fun FamilyScreen(
    state: FamilyViewState,
    actions: FamilyActions,
    modifier: Modifier = Modifier,
) {
    val form = (state as? FamilyViewState.Loaded)?.form
    Scaffold(
        modifier,
        containerColor = DSColor.background,
        topBar = {
            PageTopBar(
                Strings.myFamily.text(),
                actions::goBack,
                backEnabled = form?.isSaving != true,
            ) {
                if (form != null) {
                    TextButton(onClick = actions::save, enabled = form.canSave) { Text(Strings.save.text()) }
                }
            }
        },
        bottomBar = { form?.let { ErrorBar(it) } },
    ) { padding ->
        val content = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)
        when (state) {
            FamilyViewState.Loading -> {
                Box(content, contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }

            is FamilyViewState.Failed -> {
                ContentUnavailable(painterResource(R.drawable.symbol_warning), state.message.text(), content)
            }

            is FamilyViewState.Loaded -> {
                Form(state.form, actions, content)
            }
        }
    }
    form?.deletion?.let { DeletionDialog(it, actions) }
    if (form?.isAskingToDiscard == true) {
        DiscardChangesDialog(
            DiscardQuestion(
                onDiscard = actions::discard,
                onKeepEditing = actions::keepEditing,
                onSave = actions::save,
                canSave = form.canSave,
            ),
        )
    }
}

@Composable
private fun Form(
    form: FamilyForm,
    actions: FamilyActions,
    modifier: Modifier,
) {
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(DSSpacing.m.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.widthIn(max = ReadableWidth).fillMaxWidth().animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(DSSpacing.m.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // By id, not by place: a card's text stays with its child when an earlier one is removed.
            form.children.forEach { child ->
                key(child.id) {
                    ChildEditorCard(
                        child,
                        form.canRemoveChild,
                        form.latestBirthDay,
                        actions,
                        onSelectLookOption = { part, option -> actions.selectLookOption(child.id, part, option) },
                    )
                }
            }
            if (form.canAddChild) {
                FilledTonalButton(onClick = actions::addChild) {
                    Icon(
                        painterResource(R.drawable.symbol_add),
                        contentDescription = null,
                        modifier = Modifier.size(ButtonDefaults.IconSize),
                    )
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text(Strings.addAChild.text())
                }
            }
            if (form.removed.isNotEmpty()) RemovedChildrenCard(form, actions)
            PartnerRow(form.hasPartner, actions::setHasPartner)
            Text(
                Strings.removeChildKeepsProgress.text(),
                style = DSFont.caption.style,
                color = DSColor.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** The error, pinned above the navigation bar as onboarding's (iOS's `pinnedSheetError`), at most [ReadableWidth]. */
@Composable
private fun ErrorBar(form: FamilyForm) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(DSColor.background)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
            ),
        contentAlignment = Alignment.Center,
    ) {
        val error = form.error?.text()
        SheetError(
            error,
            Modifier
                .widthIn(max = ReadableWidth)
                .padding(horizontal = DSSpacing.l.dp, vertical = if (error == null) 0.dp else DSSpacing.s.dp),
        )
    }
}
