package app.dadsaga.presentation.reminder

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerLayoutType
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.scaled
import app.dadsaga.designsystem.style
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.shared.MenuRow
import app.dadsaga.presentation.shared.PageTopBar
import app.dadsaga.presentation.shared.ReadableWidth
import app.dadsaga.presentation.shared.RowDivider
import app.dadsaga.presentation.shared.SETTINGS_ROW_MINIMUM_HEIGHT
import app.dadsaga.presentation.shared.SettingsSection
import app.dadsaga.presentation.shared.SwitchRow
import app.dadsaga.presentation.shared.appLocale
import app.dadsaga.presentation.shared.text
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * The weekly reminder's page with its view model (ADR-0111 §8), pushed from Settings: it reads again whenever the page
 * resumes, and shows the system's dialog when the view model asks.
 */
@Composable
fun ReminderSettingsRoute(
    viewModel: ReminderSettingsViewModel,
    onBack: () -> Unit,
    onOpenPhoneSettings: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.appBecameActive()
        onPauseOrDispose {}
    }
    NotificationPermissionRequest(
        state.asksForNotifications,
        onAsked = viewModel::notificationsAsked,
        onAnswered = viewModel::permissionAnswered,
    )
    ReminderSettingsScreen(state, viewModel, onBack, onOpenPhoneSettings)
}

/**
 * The page, stateless (iOS's `ReminderSettingsView`): the switch, the day and the time while it is on, the explainer
 * under them, and the calm line when the phone doesn't allow notifications.
 */
@Composable
fun ReminderSettingsScreen(
    state: ReminderSettingsViewState,
    actions: ReminderSettingsActions,
    onBack: () -> Unit,
    onOpenPhoneSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier,
        containerColor = DSColor.background,
        topBar = { PageTopBar(Strings.weeklyReminder.text(), onBack) },
    ) { padding ->
        val page = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)
        if (!state.isLoaded) {
            Box(page, contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        Column(
            page.verticalScroll(rememberScrollState()).padding(horizontal = DSSpacing.m.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier.widthIn(max = ReadableWidth).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(DSSpacing.l.dp),
            ) {
                Spacer(Modifier.height(DSSpacing.s.dp))
                ReminderSection(state, actions)
                state.deniedMessage?.let { DeniedSection(it, onOpenPhoneSettings) }
                Spacer(Modifier.height(DSSpacing.l.dp))
            }
        }
    }
}

@Composable
private fun ReminderSection(
    state: ReminderSettingsViewState,
    actions: ReminderSettingsActions,
) {
    SettingsSection(title = null, footer = Strings.reminderSettingsExplainer) {
        SwitchRow(Strings.thisWeeksQuest, state.isEnabled, actions::setEnabled)
        AnimatedVisibility(state.isEnabled) {
            Column {
                RowDivider()
                MenuRow(
                    title = Strings.day,
                    options = state.weekdays,
                    selectedID = state.weekday.toString(),
                    onSelect = { actions.setWeekday(it.toInt()) },
                )
                RowDivider()
                TimeRow(state.hour, state.minute, actions::setTime)
            }
        }
    }
}

/** "Time", with the time as the phone writes it: a button that opens the clock. */
@Composable
private fun TimeRow(
    hour: Int,
    minute: Int,
    onChange: (hour: Int, minute: Int) -> Unit,
) {
    var isChoosing by rememberSaveable { mutableStateOf(false) }
    FlowRow(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) { isChoosing = true }
            .heightIn(min = scaled(SETTINGS_ROW_MINIMUM_HEIGHT, DSFont.body))
            .padding(horizontal = DSSpacing.m.dp, vertical = DSSpacing.s.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        // Its own gap before the time, as `DateRow`'s: spaced between, the two touch at large text.
        Text(
            Strings.time.text(),
            Modifier.padding(end = DSSpacing.s.dp),
            style = DSFont.body.style,
            color = DSColor.textPrimary,
        )
        Text(phoneTime(hour, minute), style = DSFont.body.style, color = DSColor.accent)
    }
    if (isChoosing) {
        TimeDialog(
            hour,
            minute,
            onChoose = { newHour, newMinute ->
                isChoosing = false
                onChange(newHour, newMinute)
            },
            onCancel = { isChoosing = false },
        )
    }
}

/**
 * Material's clock, in 24 hours when the phone is. On a wide window the time stands beside the dial. On a low one too
 * (a phone on its side) an alert's title and row of buttons leave no room for the dial, and dragging on it turns the
 * hand rather than scroll: there the buttons stand beside the clock, and the title is TalkBack's alone.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(
    hour: Int,
    minute: Int,
    onChoose: (hour: Int, minute: Int) -> Unit,
    onCancel: () -> Unit,
) {
    val window = LocalWindowInfo.current.containerDpSize
    val isWide = window.width > window.height && window.width >= WIDE_WINDOW.dp
    val clock = rememberTimePickerState(hour, minute, DateFormat.is24HourFormat(LocalContext.current))
    val picker = @Composable {
        Box(Modifier.verticalScroll(rememberScrollState())) {
            TimePicker(
                clock,
                layoutType = if (isWide) TimePickerLayoutType.Horizontal else TimePickerLayoutType.Vertical,
            )
        }
    }
    val ok = @Composable {
        TextButton(onClick = { onChoose(clock.hour, clock.minute) }) { Text(Strings.ok.text()) }
    }
    val cancel = @Composable { TextButton(onClick = onCancel) { Text(Strings.cancel.text()) } }
    // The platform's own width is too narrow for the time beside the dial.
    val properties = DialogProperties(usePlatformDefaultWidth = false)
    if (isWide && window.height < LOW_WINDOW.dp) {
        Dialog(onCancel, properties) { LowTimeDialog(picker, ok, cancel) }
    } else {
        AlertDialog(
            onDismissRequest = onCancel,
            title = { Text(Strings.time.text()) },
            text = picker,
            confirmButton = ok,
            dismissButton = cancel,
            properties = properties,
        )
    }
}

@Composable
private fun LowTimeDialog(
    picker: @Composable () -> Unit,
    ok: @Composable () -> Unit,
    cancel: @Composable () -> Unit,
) {
    val title = Strings.time.text()
    Surface(
        Modifier.semantics { paneTitle = title },
        shape = AlertDialogDefaults.shape,
        color = AlertDialogDefaults.containerColor,
    ) {
        Row(Modifier.padding(DSSpacing.m.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f, fill = false)) { picker() }
            Column(Modifier.padding(start = DSSpacing.s.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                ok()
                cancel()
            }
        }
    }
}

/** The phone doesn't allow notifications: said once, calmly, with the way to its settings (ADR-0111 §7). */
@Composable
private fun DeniedSection(
    message: LocalizedText,
    onOpenPhoneSettings: () -> Unit,
) {
    SettingsSection(title = null) {
        Column(
            Modifier.padding(horizontal = DSSpacing.m.dp, vertical = DSSpacing.s.dp),
            verticalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp),
        ) {
            Text(
                message.text(),
                Modifier.padding(top = DSSpacing.xs.dp).semantics { liveRegion = LiveRegionMode.Polite },
                style = DSFont.body.style,
                color = DSColor.textSecondary,
            )
            TextButton(onClick = onOpenPhoneSettings) { Text(Strings.openPhoneSettings.text()) }
        }
    }
}

/**
 * [hour]:[minute] in 12 or 24 hours as the phone is set, in the language the app speaks: not `getTimeFormat`, which
 * writes AM and PM in the phone's first language under an English page.
 */
@Composable
private fun phoneTime(
    hour: Int,
    minute: Int,
): String {
    val locale = appLocale()
    val skeleton = if (DateFormat.is24HourFormat(LocalContext.current)) "Hm" else "hm"
    return DateTimeFormatter
        .ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
        .format(LocalTime.of(hour, minute))
}

/** Room for the time beside the dial (508), the two buttons beside them, and the dialog's padding. */
private const val WIDE_WINDOW = 640

/** Below this an alert's title and buttons, about 170 with the system's bars, leave less than the dial's 256. */
private const val LOW_WINDOW = 480
