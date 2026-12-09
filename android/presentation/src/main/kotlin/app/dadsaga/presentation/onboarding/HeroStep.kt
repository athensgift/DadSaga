package app.dadsaga.presentation.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSShape
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.PrimaryButton
import app.dadsaga.designsystem.style
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R
import app.dadsaga.presentation.shared.HeroPicker
import app.dadsaga.presentation.shared.ReadableWidth
import app.dadsaga.presentation.shared.SheetError
import app.dadsaga.presentation.shared.SkinToneRow
import app.dadsaga.presentation.shared.text

/**
 * Onboarding's second step (ADR-0097 §8): "Choose your hero" with Back, the dad's skin tone and the heroes, and a bar
 * pinned above the navigation bar with the error and "Start the adventure". It's only a look: every hero is equally
 * strong (ADR-0006).
 */
@Composable
internal fun HeroStep(
    state: OnboardingViewState.Loaded,
    actions: OnboardingActions,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier,
        containerColor = DSColor.background,
        topBar = {
            TopAppBar(
                title = { Text(Strings.chooseYourHero.text(), Modifier.semantics { heading() }) },
                navigationIcon = {
                    IconButton(onClick = actions::backToChildren) {
                        Icon(painterResource(R.drawable.symbol_arrow_back), contentDescription = Strings.back.text())
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DSColor.background),
            )
        },
        bottomBar = { FinishBar(state, actions) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .verticalScroll(rememberScrollState())
                .padding(DSSpacing.m.dp),
            verticalArrangement = Arrangement.spacedBy(DSSpacing.m.dp),
        ) {
            Text(
                Strings.lookIsOnlyCosmetic.text(),
                style = DSFont.subheadline.style,
                color = DSColor.textSecondary,
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(DSShape.card)
                    .background(DSColor.surface)
                    .heightIn(min = SKIN_TONE_ROW_HEIGHT.dp)
                    .padding(horizontal = DSSpacing.m.dp, vertical = DSSpacing.xs.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                SkinToneRow(Strings.yourSkinTone.text(), state.dadSkin, actions::setDadSkin)
            }
            HeroPicker(state.heroes, state.dadSkin, state.selectedHeroID, actions::selectHero)
        }
    }
}

/** The error above "Start the adventure", at most [ReadableWidth] wide, above the navigation bar. */
@Composable
private fun FinishBar(
    state: OnboardingViewState.Loaded,
    actions: OnboardingActions,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(DSColor.background)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .widthIn(max = ReadableWidth)
                .fillMaxWidth()
                .padding(horizontal = DSSpacing.l.dp, vertical = DSSpacing.s.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val error = state.error?.text()
            // Without an error the region is one dp high, with no space under it.
            SheetError(error, Modifier.padding(bottom = if (error == null) 0.dp else DSSpacing.s.dp))
            PrimaryButton(Strings.startTheAdventure.text(), actions::finish, enabled = state.canFinish)
        }
    }
}

/** iOS's `.frame(minHeight: 52)` for the skin tone's card. */
private const val SKIN_TONE_ROW_HEIGHT = 52
