package app.dadsaga.presentation.onboarding

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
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
import app.dadsaga.designsystem.style
import app.dadsaga.heroart.HeroAvatar
import app.dadsaga.heroart.HeroStyle
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R
import app.dadsaga.presentation.shared.ChildEditorCard
import app.dadsaga.presentation.shared.PartnerRow
import app.dadsaga.presentation.shared.ReadableWidth
import app.dadsaga.presentation.shared.text

/**
 * Onboarding's first step (ADR-0097 §7): the hero, the welcome, a card per child, "Add a child" while fewer than four,
 * the partner, and "Continue". One scrolling column, at most [ReadableWidth] wide, inside the safe drawing area, which
 * holds the keyboard's insets too: Compose brings the focused field above it. "Continue" is in the content, not pinned,
 * so it never sits on the keyboard (iOS's reason).
 */
@Composable
internal fun ChildrenStep(
    state: OnboardingViewState.Loaded,
    actions: OnboardingActions,
    modifier: Modifier = Modifier,
    onImport: (() -> Unit)? = null,
) {
    Column(
        modifier
            .fillMaxSize()
            .background(DSColor.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(DSSpacing.l.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.widthIn(max = ReadableWidth).fillMaxWidth().animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(DSSpacing.l.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            HeroAvatar(HeroStyle.HERO, size = HERO_SIZE.dp)
            Column(
                verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    Strings.welcomeHero.text(),
                    Modifier.semantics { heading() },
                    style = DSFont.largeTitle.style,
                    color = DSColor.textPrimary,
                    textAlign = TextAlign.Center,
                )
                Text(
                    Strings.childrenPrompt.text(),
                    style = DSFont.body.style,
                    color = DSColor.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }
            // By id, not by place: a card's text stays with its child when an earlier one is removed.
            state.children.forEach { child ->
                key(child.id) {
                    ChildEditorCard(child, state.canRemoveChild, state.latestBirthDay, actions)
                }
            }
            if (state.canAddChild) {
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
            PartnerRow(state.hasPartner, actions::setHasPartner)
            PrimaryButton(Strings.continueAction.text(), actions::continueToHero, enabled = state.canContinue)
            // A dad with a copy of his saga picks up where he left off (ADR-0109 §11).
            if (onImport != null) TextButton(onClick = onImport) { Text(Strings.importData.text()) }
        }
    }
}

private const val HERO_SIZE = 170
