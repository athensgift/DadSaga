package app.dadsaga.presentation.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.getSelectedDate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.style
import app.dadsaga.localization.Strings
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * A birth day in a card row (iOS's `DateRow`, ADR-0097 §7): the label and a tonal pill with the day in the app's
 * locale, as wide as its own date, the pill under the label when they don't fit side by side. The two are one TalkBack
 * button, which opens Material's date dialog: up to [latestDay], the calendar only, scrolling where it doesn't fit. Its
 * mode toggle is off: the typing mode's field is Material's own, marked for autofill, and focusing it starts a fill
 * request. Whether the dialog is open outlives a recreation; its half-made choice doesn't.
 */
@Composable
fun DateRow(
    label: String,
    day: LocalDate,
    latestDay: LocalDate,
    onPick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    var isPicking by rememberSaveable { mutableStateOf(false) }
    val locale = appLocale()
    val written = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale) }
    FlowRow(
        modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) { isPicking = true }
            // A touch target of at least 48 dp, the content centred in it.
            .heightIn(min = TARGET_HEIGHT.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp, Alignment.CenterVertically),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = DSFont.body.style, color = DSColor.textPrimary)
        Text(
            written.format(day),
            Modifier
                .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
                .padding(horizontal = PILL_SIDE.dp, vertical = PILL_TOP_AND_BOTTOM.dp),
            style = DSFont.body.style,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
    if (isPicking) {
        BirthDayDialog(label, day, latestDay, onPick, onClose = { isPicking = false })
    }
}

@Composable
private fun BirthDayDialog(
    title: String,
    day: LocalDate,
    latestDay: LocalDate,
    onPick: (LocalDate) -> Unit,
    onClose: () -> Unit,
) {
    val locale = appLocale()
    // Not `rememberDatePickerState`: it reads the configuration's locale, French on an `fr` phone showing English.
    val state =
        remember(locale, latestDay) {
            DatePickerState(
                locale = locale,
                initialSelectedDate = minOf(day, latestDay),
                yearRange = birthYears(latestDay),
                selectableDates = BirthDayLimit(latestDay),
            )
        }
    DatePickerDialog(
        onDismissRequest = onClose,
        confirmButton = {
            TextButton(onClick = {
                state.getSelectedDate()?.let(onPick)
                onClose()
            }) { Text(Strings.ok.text()) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(Strings.cancel.text()) } },
    ) {
        DatePicker(
            state,
            // Scrolls where the dialog is shorter than the calendar, in landscape on a phone. Material sizes the month
            // to the height it is given; with none, the weeks are cut, so the content gets a bound it never reaches.
            Modifier.verticalScroll(rememberScrollState()).heightIn(max = CALENDAR_HEIGHT_BOUND.dp),
            title = { Text(title, Modifier.padding(TITLE_PADDING)) },
            showModeToggle = false,
        )
    }
}

/**
 * Birth days up to [latest], today: a day after it can't be chosen. No time zone is involved: the dialog works on UTC
 * midnights.
 */
internal class BirthDayLimit(
    private val latest: LocalDate,
) : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcDay(utcTimeMillis) <= latest

    override fun isSelectableYear(year: Int): Boolean = year <= latest.year
}

/** The years the dialog offers: from [FIRST_BIRTH_YEAR] to [latest]'s. */
internal fun birthYears(latest: LocalDate): IntRange = FIRST_BIRTH_YEAR..latest.year

/** The day of a UTC midnight as the dialog gives it. */
internal fun utcDay(utcTimeMillis: Long): LocalDate =
    Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()

/** Material's own first year. */
internal const val FIRST_BIRTH_YEAR = 1900

private const val TARGET_HEIGHT = 48

/** Far above the picker's own height at any font scale, so it is never the limit, only a bound. */
private const val CALENDAR_HEIGHT_BOUND = 2000

// iOS's compact picker's pill.
private const val PILL_SIDE = 12
private const val PILL_TOP_AND_BOTTOM = 7

/** `DatePickerDefaults`' title padding, which the default title has and ours keeps. */
private val TITLE_PADDING = PaddingValues(start = 24.dp, end = 12.dp, top = 16.dp)
