package app.dadsaga.presentation.film.view

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.AdaptiveStack
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSShape
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.PrimaryButton
import app.dadsaga.designsystem.lineHeight
import app.dadsaga.designsystem.scaled
import app.dadsaga.designsystem.style
import app.dadsaga.presentation.R
import app.dadsaga.presentation.film.SagaFilmSetup
import app.dadsaga.presentation.shared.ReadableWidth
import app.dadsaga.presentation.shared.text

/**
 * The dad's choices (ADR-0037 §4, ADR-0041 §5, ADR-0046 §2), iOS's `SagaFilmChoicesView`: why the last film stopped,
 * the child (with several), the period, the format, the music, the dates, then "Make the film" or, for a period with
 * nothing in it, what will show up here.
 *
 * @param reduceMotion animations off as they are now, read at the tap (ADR-0095).
 */
@Composable
internal fun SagaFilmChoicesView(
    setup: SagaFilmSetup,
    actions: SagaFilmActions,
    reduceMotion: () -> Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.widthIn(max = ReadableWidth).fillMaxWidth().padding(DSSpacing.m.dp),
            verticalArrangement = Arrangement.spacedBy(DSSpacing.l.dp),
        ) {
            setup.notice?.let { Notice(it.text()) }
            if (setup.children.isNotEmpty()) {
                Choice(setup.childLabel.text()) {
                    OptionGrid(
                        setup.children.map { child ->
                            FilmOption(child.name, null, child.id == setup.selectedChildID) {
                                actions.selectChild(child.id)
                            }
                        },
                    )
                }
            }
            Choice(setup.periodLabel.text()) {
                FilmMenu(
                    label = setup.periodLabel.text(),
                    options = setup.periods.map { FilmMenuOption(it.id, it.title.text()) },
                    selectedID = setup.selectedPeriodID,
                    onSelect = actions::selectPeriod,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Choice(setup.formatLabel.text()) {
                OptionGrid(
                    setup.formats.map { format ->
                        FilmOption(format.title.text(), format.icon, format.id == setup.selectedFormat) {
                            actions.selectFormat(format.id)
                        }
                    },
                )
            }
            Choice(setup.music.label.text()) {
                SagaFilmMusicRow(
                    setup.music,
                    onMusic = actions::selectMusic,
                    onListen = actions::listenToMusic,
                    onStop = actions::stopMusic,
                )
            }
            DatesSwitch(setup, actions::setShowsDates)
            setup.emptyMessage?.let {
                Text(it.text(), style = DSFont.body.style, color = DSColor.textPrimary)
            }
            Text(setup.note.text(), style = DSFont.subheadline.style, color = DSColor.textSecondary)
            setup.makeTitle?.let {
                PrimaryButton(it.text(), onClick = { actions.makeFilm(reduceMotion()) })
            }
        }
    }
}

/** Why the last film wasn't finished, said by TalkBack as it shows. */
@Composable
private fun Notice(message: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(DSColor.surface, DSShape.card)
            .padding(DSSpacing.m.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.symbol_info),
            contentDescription = null,
            modifier = Modifier.size(DSFont.subheadline.lineHeight()),
            tint = DSColor.textPrimary,
        )
        Text(message, Modifier.weight(1f), style = DSFont.subheadline.style, color = DSColor.textPrimary)
    }
}

/** A choice's label as a heading, then the choice. */
@Composable
private fun Choice(
    label: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp)) {
        Text(
            label,
            Modifier.semantics { heading() },
            style = DSFont.headline.style,
            color = DSColor.textPrimary,
        )
        content()
    }
}

private class FilmOption(
    val title: String,
    @DrawableRes val icon: Int?,
    val isSelected: Boolean,
    val onClick: () -> Unit,
)

/**
 * Tiles as wide as the row shares out, at least [OPTION_MINIMUM_WIDTH] wide as the text grows: at the largest sizes
 * a name gets a row of its own rather than being cut short (iOS's adaptive grid).
 */
@Composable
private fun OptionGrid(options: List<FilmOption>) {
    BoxWithConstraints(Modifier.fillMaxWidth().selectableGroup()) {
        val minimum = scaled(OPTION_MINIMUM_WIDTH, DSFont.subheadline)
        val spacing = DSSpacing.s.dp
        val columns = columns(maxWidth, minimum, spacing)
        Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
            options.chunked(columns).forEach { row ->
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                ) {
                    row.forEach { OptionTile(it, Modifier.weight(1f).fillMaxHeight()) }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

private fun columns(
    width: Dp,
    minimum: Dp,
    spacing: Dp,
): Int = maxOf(1, ((width + spacing) / (minimum + spacing)).toInt())

/** One choice among a few, in the wardrobe's style: a tile with an accent border while it is the chosen one. */
@Composable
private fun OptionTile(
    option: FilmOption,
    modifier: Modifier,
) {
    Column(
        modifier
            .heightIn(min = OPTION_MINIMUM_HEIGHT.dp)
            .clip(FilmTileShape)
            .background(DSColor.surface)
            .border(if (option.isSelected) SELECTED_BORDER.dp else 0.dp, DSColor.accent, FilmTileShape)
            .selectable(selected = option.isSelected, role = Role.RadioButton, onClick = option.onClick)
            .padding(horizontal = DSSpacing.s.dp, vertical = DSSpacing.xs.dp),
        verticalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        option.icon?.let {
            Icon(
                painterResource(it),
                contentDescription = null,
                tint = if (option.isSelected) DSColor.accent else DSColor.textSecondary,
            )
        }
        Text(
            option.title,
            style = DSFont.subheadline.style,
            color = DSColor.textPrimary,
            textAlign = TextAlign.Center,
        )
    }
}

/** "Dates in the film", with what dates give away under it; TalkBack reads that with the switch (ADR-0041 §5). */
@Composable
private fun DatesSwitch(
    setup: SagaFilmSetup,
    onDates: (Boolean) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(DSShape.card)
            .background(DSColor.surface)
            .toggleable(value = setup.showsDates, role = Role.Switch, onValueChange = onDates)
            .semantics(mergeDescendants = true) {}
            .padding(DSSpacing.m.dp),
        verticalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp),
    ) {
        AdaptiveStack(spacing = DSSpacing.s.dp, modifier = Modifier.fillMaxWidth()) {
            Text(
                setup.datesLabel.text(),
                Modifier.fillRest(),
                style = DSFont.body.style,
                color = DSColor.textPrimary,
            )
            // The row is the switch: this one only shows it.
            Switch(checked = setup.showsDates, onCheckedChange = null)
        }
        // Read with the switch, the row being one node.
        Text(
            setup.datesNote.text(),
            style = DSFont.subheadline.style,
            color = DSColor.textSecondary,
        )
    }
}

private const val OPTION_MINIMUM_WIDTH = 120
private const val OPTION_MINIMUM_HEIGHT = 52
private const val SELECTED_BORDER = 2.5f
