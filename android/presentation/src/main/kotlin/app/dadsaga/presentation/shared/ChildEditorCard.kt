package app.dadsaga.presentation.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSShape
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.style
import app.dadsaga.heroart.ChildGender
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R
import java.time.LocalDate

/**
 * One child's details (iOS's `ChildEditorCard`, ADR-0097 §7), shared by onboarding and My family: the name, whether
 * the child is born yet and, once born, the birth day, the gender, the skin tone and, on My family, the look. While
 * "Not born yet" is on, only the name is asked (ADR-0053 §1). The caller keys it by the child's id, so the field's text
 * stays with its child.
 *
 * @param canRemove shows "Remove child", never on the only child.
 * @param latestBirthDay today: the latest day the date dialog offers.
 * @param onSelectLookOption a part of the look and the option chosen for it. Only My family's cards have a look
 *   (ADR-0131 §8).
 */
@Composable
fun ChildEditorCard(
    child: ChildCardState,
    canRemove: Boolean,
    latestBirthDay: LocalDate,
    actions: ChildEditorActions,
    modifier: Modifier = Modifier,
    onSelectLookOption: (part: String, option: String) -> Unit = { _, _ -> },
) {
    Column(modifier.fillMaxWidth().clip(DSShape.card).background(DSColor.surface)) {
        Header(child, canRemove, actions)
        NameRow(child, actions)
        CardRow {
            SwitchRow(Strings.notBornYet.text(), isOn = !child.isBorn) { actions.setBorn(child.id, !it) }
        }
        if (child.isBorn) {
            CardRow {
                DateRow(
                    Strings.dateOfBirth.text(),
                    child.birthDay,
                    latestBirthDay,
                    { actions.pickBirthDay(child.id, it) },
                )
            }
            CardRow { GenderPicker(child.gender) { actions.setGender(child.id, it) } }
            CardRow {
                SkinToneRow(Strings.skinTone.text(), child.skin, { actions.setSkinTone(child.id, it) })
            }
            child.look?.let { look ->
                // Its rows hold their own insets, so each answers on the card's whole width.
                Column {
                    RowDivider()
                    ChildLookEditor(look, child, onSelectLookOption)
                }
            }
        }
    }
}

/** The child's figure, which TalkBack skips, "Child N", and "Remove child" while there are two or more. */
@Composable
private fun Header(
    child: ChildCardState,
    canRemove: Boolean,
    actions: ChildEditorActions,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = HEADER_MINIMUM_HEIGHT.dp)
            .padding(start = DSSpacing.s.dp, end = DSSpacing.xs.dp, top = DSSpacing.xs.dp),
        horizontalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompanionFigure(child.companion, child.gender, child.skin, child.features, FIGURE_SIZE.dp)
        // As iOS's "\(childTitle) \(number)".
        Text(
            "${Strings.child.text()} ${child.number}",
            Modifier.weight(1f),
            style = DSFont.headline.style,
            color = DSColor.textSecondary,
        )
        if (canRemove) {
            IconButton(onClick = { actions.removeChild(child.id) }, Modifier.size(REMOVE_TARGET.dp)) {
                Icon(
                    painterResource(R.drawable.symbol_do_not_disturb_on_fill),
                    contentDescription = Strings.removeChild.text(),
                    tint = DSColor.boss,
                )
            }
        }
    }
}

/**
 * The name, "Name" or, before birth, "Name or nickname". The screen owns the text, so the cursor never waits for the
 * view model; each change is reported. The field takes no part in autofill ([NotForAutofill]): typing or focusing it
 * starts no autofill request, so the child's name isn't handed to an autofill service, and the dad's own name isn't
 * suggested (ADR-0097 §7).
 */
@Composable
private fun NameRow(
    child: ChildCardState,
    actions: ChildEditorActions,
) {
    val name = rememberTextFieldState(child.name)
    val currentActions by rememberUpdatedState(actions)
    LaunchedEffect(name, child.id) {
        snapshotFlow { name.text.toString() }.collect { currentActions.setName(child.id, it) }
    }
    val focus = LocalFocusManager.current
    Column {
        RowDivider()
        TextField(
            state = name,
            modifier = Modifier.fillMaxWidth().withoutAutofillMenuItem(),
            textStyle = DSFont.body.style,
            label = { Text(if (child.isBorn) Strings.name.text() else Strings.nameOrNickname.text()) },
            keyboardOptions =
                KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done,
                ),
            onKeyboardAction = { focus.clearFocus() },
            inputTransformation = NotForAutofill,
            lineLimits = TextFieldLineLimits.SingleLine,
            colors =
                TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    // The next row's inset divider closes the field; the line shows only while typing.
                    unfocusedIndicatorColor = Color.Transparent,
                ),
        )
    }
}

/** A label and a switch, one toggleable node with the switch role. */
@Composable
private fun SwitchRow(
    label: String,
    isOn: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .notForAutofill()
            .toggleable(value = isOn, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = ROW_MINIMUM_HEIGHT.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            Modifier.weight(1f).padding(end = DSSpacing.s.dp),
            style = DSFont.body.style,
            color = DSColor.textPrimary,
        )
        Switch(checked = isOn, onCheckedChange = null)
    }
}

/** "Boy" and "Girl", full width, named "Gender" for TalkBack. */
@Composable
private fun GenderPicker(
    selection: ChildGender,
    onSelect: (ChildGender) -> Unit,
) {
    val label = Strings.gender.text()
    val options = listOf(ChildGender.BOY to Strings.boy.text(), ChildGender.GIRL to Strings.girl.text())
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().semantics { contentDescription = label }) {
        options.forEachIndexed { index, (gender, title) ->
            SegmentedButton(
                selected = gender == selection,
                onClick = { onSelect(gender) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
                label = { Text(title) },
            )
        }
    }
}

/** A row under an inset divider, at least 50 dp high (iOS's `row`). */
@Composable
private fun CardRow(content: @Composable () -> Unit) {
    Column {
        RowDivider()
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = ROW_MINIMUM_HEIGHT.dp)
                .padding(horizontal = DSSpacing.m.dp, vertical = DSSpacing.xs.dp),
            contentAlignment = Alignment.CenterStart,
        ) { content() }
    }
}

private const val FIGURE_SIZE = 76
private const val HEADER_MINIMUM_HEIGHT = 44
private const val REMOVE_TARGET = 48
