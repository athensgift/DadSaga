package app.dadsaga.presentation.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.getSelectedDate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.style
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * A day in a card row (iOS's `DateRow`, ADR-0097 §7): a birth day, or a first's day (ADR-0104 §2). The label and a
 * tonal pill with the day in the app's locale, as wide as its own date, the pill under the label when they don't fit
 * side by side. The two are one TalkBack button, which opens Material's date dialog: from [earliestDay], if any, up to
 * [latestDay], the calendar only, scrolling where it doesn't fit. Its mode toggle is off: the typing mode's field is
 * Material's own, marked for autofill, and focusing it starts a fill request. Whether the dialog is open outlives a
 * recreation; its half-made choice doesn't.
 *
 * @param caption a second line under the day, as "Date from your photo" (ADR-0101 §5): TalkBack hears it politely with
 *   the day each time it comes or the day changes.
 */
@Composable
fun DateRow(
    label: String,
    day: LocalDate,
    latestDay: LocalDate,
    onPick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    earliestDay: LocalDate? = null,
    caption: LocalizedText? = null,
    enabled: Boolean = true,
) {
    var isPicking by rememberUntilLink { false }
    val locale = appLocale()
    val written = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp)) {
        DayButton(label, written.format(day), enabled) { isPicking = true }
        caption?.let { line ->
            val spoken = Strings.dateFromYourPhotoOn(LocalizedText.Day(day)).text()
            Text(
                line.text(),
                Modifier.semantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = spoken
                },
                style = DSFont.subheadline.style,
                color = DSColor.textSecondary,
            )
        }
    }
    if (isPicking) {
        DayDialog(label, day, earliestDay, latestDay, onPick, onClose = { isPicking = false })
    }
}

@Composable
private fun DayButton(
    label: String,
    written: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    FlowRow(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            // A touch target of at least 48 dp, the content centred in it.
            .heightIn(min = TARGET_HEIGHT.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp, Alignment.CenterVertically),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        // Its own gap before the day: spaced between, the two touch once they fill the line at large text.
        Text(
            label,
            Modifier.padding(end = DSSpacing.s.dp),
            style = DSFont.body.style,
            color = DSColor.textPrimary,
        )
        Text(
            written,
            Modifier
                .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
                .padding(horizontal = PILL_SIDE.dp, vertical = PILL_TOP_AND_BOTTOM.dp),
            style = DSFont.body.style,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}

@Composable
private fun DayDialog(
    title: String,
    day: LocalDate,
    earliestDay: LocalDate?,
    latestDay: LocalDate,
    onPick: (LocalDate) -> Unit,
    onClose: () -> Unit,
) {
    val locale = appLocale()
    // Not `rememberDatePickerState`: it reads the configuration's locale, French on an `fr` phone showing English.
    val state =
        remember(locale, earliestDay, latestDay) {
            val shown = minOf(day, latestDay).let { shown -> earliestDay?.let { maxOf(shown, it) } ?: shown }
            DatePickerState(
                locale = locale,
                initialSelectedDate = shown,
                yearRange = dayYears(earliestDay, latestDay, shown),
                selectableDates = DayLimit(earliestDay, latestDay, shown),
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
            colors = DatePickerDefaults.colors(dividerColor = DSColor.divider),
        )
    }
}

/**
 * Days from [earliest], if any, up to [latest], today: a day outside can't be chosen. No time zone is involved: the
 * dialog works on UTC midnights.
 */
internal class DayLimit(
    private val earliest: LocalDate?,
    private val latest: LocalDate,
    private val shown: LocalDate = latest,
) : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long): Boolean {
        val day = utcDay(utcTimeMillis)
        return day <= latest && (earliest == null || day >= earliest)
    }

    override fun isSelectableYear(year: Int): Boolean = year in dayYears(earliest, latest, shown)
}

/**
 * The years the dialog offers, up to [latest]'s: from [earliest]'s, but not before [FIRST_BIRTH_YEAR] unless the day
 * [shown] is earlier (a first before birth dated by an old photo), since the dialog refuses a day outside its years.
 */
internal fun dayYears(
    earliest: LocalDate?,
    latest: LocalDate,
    shown: LocalDate = latest,
): IntRange = maxOf(earliest?.year ?: Int.MIN_VALUE, minOf(FIRST_BIRTH_YEAR, shown.year))..latest.year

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
