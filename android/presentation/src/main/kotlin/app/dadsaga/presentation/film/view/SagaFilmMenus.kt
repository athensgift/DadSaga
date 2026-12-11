package app.dadsaga.presentation.film.view

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSRadius
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.lineHeight
import app.dadsaga.designsystem.scaled
import app.dadsaga.designsystem.style
import app.dadsaga.presentation.R
import app.dadsaga.presentation.film.SagaFilmMusicSetup
import app.dadsaga.presentation.shared.text
import app.dadsaga.designsystem.R as DesignSystemR

/** The tiles' and menus' corners on the sheet, iOS's `DSRadius.tile + 4`. */
internal val FilmTileShape = RoundedCornerShape((DSRadius.tile + TILE_CORNER_EXTRA).dp)

private const val TILE_CORNER_EXTRA = 4

/** One option of a [FilmMenu]: its title and, for a track, its mood under it. */
internal data class FilmMenuOption(
    val id: String,
    val title: String,
    val detail: String? = null,
)

/**
 * The chosen option on the surface, with the menu's symbol at the end, opening a Material menu of all of them (iOS's
 * `Menu` on the film sheet): a period, a track. One node for TalkBack, a dropdown list named by [label] with the
 * option as its state; the menu's items are radio buttons, the chosen one ticked.
 */
@Composable
internal fun FilmMenu(
    label: String,
    options: List<FilmMenuOption>,
    selectedID: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var isOpen by remember { mutableStateOf(false) }
    val chosen = options.firstOrNull { it.id == selectedID }
    val value = listOfNotNull(chosen?.title, chosen?.detail).joinToString(", ")
    Box(modifier) {
        Row(
            Modifier
                .clip(FilmTileShape)
                .background(DSColor.surface)
                .clickable { isOpen = true }
                .menuSemantics(label, value, isOpen) { isOpen = it }
                .padding(DSSpacing.m.dp),
            horizontalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp)) {
                Text(chosen?.title.orEmpty(), style = DSFont.body.style, color = DSColor.textPrimary)
                chosen?.detail?.let {
                    Text(it, style = DSFont.subheadline.style, color = DSColor.textSecondary)
                }
            }
            Icon(
                painterResource(R.drawable.symbol_unfold_more),
                contentDescription = null,
                modifier = Modifier.size(DSFont.caption.lineHeight()),
                tint = DSColor.textSecondary,
            )
        }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            FilmMenuItems(options, selectedID) {
                isOpen = false
                onSelect(it)
            }
        }
    }
}

/** The menu's options, the chosen one ticked; each a radio button for TalkBack. */
@Composable
private fun FilmMenuItems(
    options: List<FilmMenuOption>,
    selectedID: String,
    onSelect: (String) -> Unit,
) {
    options.forEach { option ->
        val isSelected = option.id == selectedID
        DropdownMenuItem(
            text = {
                Column {
                    Text(option.title, style = DSFont.body.style)
                    option.detail?.let {
                        Text(it, style = DSFont.subheadline.style, color = DSColor.textSecondary)
                    }
                }
            },
            onClick = { onSelect(option.id) },
            modifier =
                Modifier.semantics {
                    role = Role.RadioButton
                    selected = isSelected
                },
            trailingIcon =
                if (isSelected) {
                    {
                        Icon(
                            painterResource(DesignSystemR.drawable.symbol_check_circle_fill),
                            contentDescription = null,
                            tint = DSColor.accent,
                        )
                    }
                } else {
                    null
                },
        )
    }
}

private fun Modifier.menuSemantics(
    label: String,
    value: String,
    isOpen: Boolean,
    setOpen: (Boolean) -> Unit,
): Modifier =
    clearAndSetSemantics {
        role = Role.DropdownList
        contentDescription = label
        stateDescription = value
        onClick {
            setOpen(true)
            true
        }
        if (isOpen) {
            collapse {
                setOpen(false)
                true
            }
        } else {
            expand {
                setOpen(true)
                true
            }
        }
    }

/**
 * The film's music (ADR-0046 §2, §3), iOS's `SagaFilmMusicRow`: a menu of the tracks with their moods, and a round
 * button that plays the chosen one's start or stops it. The symbols swap without moving (ADR-0046 §3).
 */
@Composable
internal fun SagaFilmMusicRow(
    music: SagaFilmMusicSetup,
    onMusic: (String) -> Unit,
    onListen: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilmMenu(
            label = music.label.text(),
            options = music.choices.map { FilmMenuOption(it.id, it.title.text(), it.mood.text()) },
            selectedID = music.selectedID,
            onSelect = onMusic,
            modifier = Modifier.weight(1f),
        )
        PlayMusicButton(music, onListen, onStop)
    }
}

@Composable
private fun RowScope.PlayMusicButton(
    music: SagaFilmMusicSetup,
    onListen: () -> Unit,
    onStop: () -> Unit,
) {
    val label = music.actionTitle.text()
    // Grows with the text, and never under the 48 dp a finger needs.
    val side = maxOf(MINIMUM_TOUCH.dp, scaled(MINIMUM_TOUCH, DSFont.body))
    Box(
        Modifier
            .align(Alignment.CenterVertically)
            .size(side)
            .heightIn(min = MINIMUM_TOUCH.dp)
            .clip(CircleShape)
            .background(DSColor.accent)
            .clickable(role = Role.Button, onClickLabel = label) { if (music.isPlaying) onStop() else onListen() }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(if (music.isPlaying) R.drawable.symbol_stop_fill else R.drawable.symbol_play_arrow_fill),
            contentDescription = null,
            tint = DSColor.onTint,
        )
    }
}

private const val MINIMUM_TOUCH = 48
