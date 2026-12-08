package app.dadsaga.presentation.wardrobe

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSRadius
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.lineHeight
import app.dadsaga.designsystem.scaled
import app.dadsaga.designsystem.style
import app.dadsaga.heroart.HeroAvatar
import app.dadsaga.heroart.HeroItemIcon
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R
import app.dadsaga.presentation.shared.ContentUnavailable
import app.dadsaga.presentation.shared.PageTopBar
import app.dadsaga.presentation.shared.ReadableWidth
import app.dadsaga.presentation.shared.SheetError
import app.dadsaga.presentation.shared.drawable
import app.dadsaga.presentation.shared.gridColumns
import app.dadsaga.presentation.shared.heroGlow
import app.dadsaga.presentation.shared.text

/** The wardrobe with its view model (ADR-0108 §6). [onBack] closes the page: a save under way still finishes. */
@Composable
fun WardrobeRoute(
    viewModel: WardrobeViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    WardrobeScreen(state, viewModel, onBack)
}

/**
 * The wardrobe, stateless (ADR-0108 §6): under the page's bar, one column at most [ReadableWidth] wide: the hero with
 * the gear he wears and his medals on the glow of his colour, which TalkBack skips; the empty line while he has
 * nothing; a section per slot; the error; the footnote. No XP and nothing locked (ADR-0055 §8, ADR-0006).
 */
@Composable
fun WardrobeScreen(
    state: WardrobeViewState,
    actions: WardrobeActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier,
        containerColor = DSColor.background,
        topBar = { PageTopBar(Strings.wardrobe.text(), onBack) },
    ) { padding ->
        val content = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)
        when (state) {
            WardrobeViewState.Loading -> {
                Box(content, contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }

            is WardrobeViewState.Failed -> {
                ContentUnavailable(painterResource(R.drawable.symbol_warning), state.message.text(), content)
            }

            is WardrobeViewState.Loaded -> {
                Loaded(state, actions, content)
            }
        }
    }
}

@Composable
private fun Loaded(
    state: WardrobeViewState.Loaded,
    actions: WardrobeActions,
    modifier: Modifier,
) {
    val content = state.content
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(DSSpacing.m.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.widthIn(max = ReadableWidth).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(DSSpacing.l.dp),
        ) {
            Box(Modifier.fillMaxWidth().padding(vertical = DSSpacing.s.dp), contentAlignment = Alignment.Center) {
                HeroAvatar(
                    content.heroStyle,
                    Modifier.heroGlow(DSColor.pair(content.heroStyle.tintInk.pair), AVATAR_GLOW_RADIUS.dp),
                    size = AVATAR_SIZE.dp,
                    skin = content.skin,
                    features = content.features,
                    items = content.gear,
                    medals = content.medals,
                )
            }
            content.emptyMessage?.let {
                Text(it.text(), style = DSFont.body.style, color = DSColor.textSecondary)
            }
            content.slots.forEach { slot -> SlotSection(slot, actions) }
            SheetError(state.error?.text())
            Text(
                Strings.gearFromTitlesExplainer.text(),
                style = DSFont.caption.style,
                color = DSColor.textSecondary,
            )
        }
    }
}

/** A slot: its heading with the skill's symbol, then its options as a group of radio buttons in a grid. */
@Composable
private fun SlotSection(
    slot: WardrobeSlot,
    actions: WardrobeActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp)) {
        Row(
            Modifier.semantics(mergeDescendants = true) { heading() },
            horizontalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(slot.symbol.drawable),
                contentDescription = null,
                modifier = Modifier.size(DSFont.headline.lineHeight()),
                tint = DSColor.textPrimary,
            )
            Text(slot.title.text(), style = DSFont.headline.style, color = DSColor.textPrimary)
        }
        // Grows with the text, so at the largest sizes an item gets a row of its own rather than a name cut short.
        val minimum = scaled(OPTION_MINIMUM_WIDTH, DSFont.subheadline)
        val spacing = DSSpacing.s.dp
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = gridColumns(maxWidth, minimum, spacing)
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(spacing)) {
                slot.options.chunked(columns).forEach { row ->
                    Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                        row.forEach { option ->
                            OptionTile(
                                option,
                                onSelect = { actions.select(slot.id, option.id) },
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/** An option: a radio button of its slot, its icon (decoration), title and detail, the accent's border once chosen. */
@Composable
private fun OptionTile(
    option: WardrobeOption,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape((DSRadius.tile + TILE_RADIUS_EXTRA).dp)
    Column(
        modifier
            .clip(shape)
            .background(DSColor.surface)
            .border(SELECTED_BORDER.dp, if (option.isSelected) DSColor.accent else Color.Transparent, shape)
            .selectable(selected = option.isSelected, role = Role.RadioButton, onClick = onSelect)
            .heightIn(min = TILE_MINIMUM_HEIGHT.dp)
            .padding(horizontal = DSSpacing.s.dp, vertical = DSSpacing.xs.dp),
        verticalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        option.item?.let { HeroItemIcon(it, size = ICON_SIZE.dp) }
        Text(
            option.title.text(),
            style = DSFont.subheadline.style,
            color = DSColor.textPrimary,
            textAlign = TextAlign.Center,
        )
        option.detail?.let {
            Text(
                it.text(),
                style = DSFont.caption.style,
                color = DSColor.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** iOS's wardrobe: the hero at 200 on a glow fading out at 130; tiles at least 120 wide (scaled) and 52 high. */
private const val AVATAR_SIZE = 200
private const val AVATAR_GLOW_RADIUS = 130
private const val OPTION_MINIMUM_WIDTH = 120
private const val TILE_MINIMUM_HEIGHT = 52
private const val TILE_RADIUS_EXTRA = 4
private const val ICON_SIZE = 60
private const val SELECTED_BORDER = 2.5f
