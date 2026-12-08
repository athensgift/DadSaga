package app.dadsaga.presentation.hero

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSShape
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.style
import app.dadsaga.heroart.HeroAvatar
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R
import app.dadsaga.presentation.shared.ContentUnavailable
import app.dadsaga.presentation.shared.HeroPicker
import app.dadsaga.presentation.shared.PageTopBar
import app.dadsaga.presentation.shared.ReadableWidth
import app.dadsaga.presentation.shared.SheetError
import app.dadsaga.presentation.shared.SkinToneRow
import app.dadsaga.presentation.shared.heroGlow
import app.dadsaga.presentation.shared.text

/** "Your hero" with its view model (ADR-0108 §5). [onBack] closes the page: a save under way still finishes. */
@Composable
fun HeroSettingsRoute(
    viewModel: HeroSettingsViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HeroSettingsScreen(state, viewModel, onBack)
}

/**
 * "Your hero", stateless (ADR-0108 §5): under the page's bar, one column at most [ReadableWidth] wide: the chosen hero
 * alone in the dad's look, which TalkBack skips, the error, "It's only your look…", the skin tone, "Your look" and
 * the heroes. Each change shows and is stored at once. A failed read offers no "Try again", as iOS.
 */
@Composable
fun HeroSettingsScreen(
    state: HeroSettingsViewState,
    actions: HeroSettingsActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier,
        containerColor = DSColor.background,
        topBar = { PageTopBar(Strings.yourHero.text(), onBack) },
    ) { padding ->
        val content = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)
        when (state) {
            HeroSettingsViewState.Loading -> {
                Box(content, contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }

            is HeroSettingsViewState.Failed -> {
                ContentUnavailable(painterResource(R.drawable.symbol_warning), state.message.text(), content)
            }

            is HeroSettingsViewState.Loaded -> {
                Loaded(state, actions, content)
            }
        }
    }
}

@Composable
private fun Loaded(
    state: HeroSettingsViewState.Loaded,
    actions: HeroSettingsActions,
    modifier: Modifier,
) {
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(DSSpacing.m.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.widthIn(max = ReadableWidth).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(DSSpacing.m.dp),
        ) {
            val hero = state.heroes.firstOrNull { it.id == state.selectedHeroID }
            if (hero != null) {
                // iOS's `HeroPreview`: the hero alone, without gear, so the look is what changes. Decoration.
                Box(
                    Modifier.fillMaxWidth().padding(vertical = DSSpacing.s.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    HeroAvatar(
                        hero.style,
                        Modifier.heroGlow(DSColor.pair(hero.style.tintInk.pair), PREVIEW_GLOW_RADIUS.dp),
                        size = PREVIEW_SIZE.dp,
                        skin = state.skin,
                        features = state.features,
                    )
                }
            }
            SheetError(state.error?.text())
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
                SkinToneRow(Strings.yourSkinTone.text(), state.skin, actions::setSkinTone)
            }
            LooksSection(state.looks, actions::selectOption)
            HeroPicker(
                state.heroes,
                state.skin,
                state.selectedHeroID,
                actions::selectHero,
                features = state.features,
            )
        }
    }
}

/** iOS's `HeroPreview`: 160 pt, on a glow fading out at 110. */
private const val PREVIEW_SIZE = 160
private const val PREVIEW_GLOW_RADIUS = 110

/** iOS's `.frame(minHeight: 52)` for the skin tone's card. */
private const val SKIN_TONE_ROW_HEIGHT = 52
