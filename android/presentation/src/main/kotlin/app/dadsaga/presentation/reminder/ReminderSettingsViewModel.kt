package app.dadsaga.presentation.reminder

import app.dadsaga.application.NotificationAuthorization
import app.dadsaga.application.WeeklyReminderStatus
import app.dadsaga.domain.UserCalendar
import app.dadsaga.domain.Weekday
import app.dadsaga.domain.WeeklyReminder
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.shared.MenuOption
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant

/**
 * The weekly reminder's page (ADR-0024, ADR-0111 §8).
 *
 * @property isLoaded the settings were read; until then the page shows only that it loads.
 * @property weekday 1 = Sunday … 7 = Saturday.
 * @property weekdays the seven days in the phone's order, Monday first in Greece; each id is the weekday's number.
 * @property deniedMessage the dad wants it but the phone doesn't allow notifications.
 * @property asksForNotifications the screen shows the system's dialog, once, and says so ([ReminderSettingsActions]).
 */
data class ReminderSettingsViewState(
    val isLoaded: Boolean = false,
    val isEnabled: Boolean = WeeklyReminder.DEFAULT.isEnabled,
    val weekday: Int = WeeklyReminder.DEFAULT.weekday,
    val hour: Int = WeeklyReminder.DEFAULT.hour,
    val minute: Int = WeeklyReminder.DEFAULT.minute,
    val weekdays: List<MenuOption> = emptyList(),
    val deniedMessage: LocalizedText? = null,
    val asksForNotifications: Boolean = false,
)

/** What the page does; each choice is saved at once. */
interface ReminderSettingsActions {
    fun setEnabled(isEnabled: Boolean)

    /** @param weekday 1 = Sunday … 7 = Saturday. */
    fun setWeekday(weekday: Int)

    fun setTime(
        hour: Int,
        minute: Int,
    )
}

/**
 * Presenter for the weekly reminder's page: on or off, day and time (ADR-0024), iOS's `ReminderSettingsViewModel`. A
 * plain class in Settings' scope (ADR-0108 §4). Its actions run on the main thread.
 *
 * @param calendar the phone's, read with every status: its first weekday orders the days.
 * @param scope Settings' scope; the changes themselves outlive it ([ReminderUseCases]).
 */
class ReminderSettingsViewModel(
    private val useCases: ReminderUseCases,
    private val calendar: () -> UserCalendar,
    private val scope: CoroutineScope,
    private val now: () -> Instant = Instant::now,
) : ReminderSettingsActions {
    private val mutableState = MutableStateFlow(ReminderSettingsViewState())
    val state: StateFlow<ReminderSettingsViewState> = mutableState.asStateFlow()

    private var reminder = WeeklyReminder.DEFAULT

    /**
     * Each save takes a number; only the latest one may update the page, so a slow earlier save that finishes last
     * can't put back an older day or time.
     */
    private var saveGeneration = 0
    private var savesUnderWay = 0

    /** The system's dialog was shown from this page: it never asks twice, whatever the store kept. */
    private var hasAsked = false

    init {
        scope.launch { refresh() }
    }

    /**
     * Back on the page, perhaps from the phone's settings with notifications allowed: the notes are scheduled at once.
     */
    fun appBecameActive() {
        if (!mutableState.value.isLoaded) return
        scope.launch {
            val wasDenied = mutableState.value.deniedMessage != null
            refresh()
            val state = mutableState.value
            if (wasDenied && state.isEnabled && state.deniedMessage == null) useCases.schedule(now())
        }
    }

    /** A save under way brings the newer status itself; the system's dialog, for one, pauses and resumes the app. */
    private suspend fun refresh() {
        if (savesUnderWay > 0) return
        val generation = saveGeneration
        val status = useCases.status()
        if (generation == saveGeneration) apply(status)
    }

    override fun setEnabled(isEnabled: Boolean) = save(reminder.changed(isEnabled = isEnabled))

    override fun setWeekday(weekday: Int) = save(reminder.changed(weekday = weekday))

    override fun setTime(
        hour: Int,
        minute: Int,
    ) = save(reminder.changed(hour = hour, minute = minute))

    /** The system's dialog is on its way: the flag is used up, so a recreated screen doesn't ask again. */
    fun notificationsAsked() {
        hasAsked = true
        mutableState.update { it.copy(asksForNotifications = false) }
    }

    /** The dialog closed, whatever the answer (ADR-0111 §7). */
    fun permissionAnswered() = change { useCases.permissionAnswered(now()) }

    private fun save(changed: WeeklyReminder) {
        reminder = changed
        mutableState.update { it.showing(changed) }
        change { useCases.update(changed, now()) }
    }

    private fun change(run: suspend () -> WeeklyReminderStatus) {
        saveGeneration += 1
        val generation = saveGeneration
        savesUnderWay += 1
        scope.launch {
            val status =
                try {
                    run()
                } finally {
                    savesUnderWay -= 1
                }
            if (generation == saveGeneration) apply(status)
        }
    }

    private fun apply(status: WeeklyReminderStatus) {
        reminder = status.reminder
        val isDenied = status.reminder.isEnabled && status.authorization == NotificationAuthorization.DENIED
        mutableState.update {
            it.showing(status.reminder).copy(
                isLoaded = true,
                weekdays = weekdays(calendar()),
                deniedMessage = if (isDenied) Strings.notificationsOffInPhoneSettings else null,
                asksForNotifications = status.needsPermission && !hasAsked,
            )
        }
    }

    private fun ReminderSettingsViewState.showing(reminder: WeeklyReminder) =
        copy(
            isEnabled = reminder.isEnabled,
            weekday = reminder.weekday,
            hour = reminder.hour,
            minute = reminder.minute,
        )

    private fun weekdays(calendar: UserCalendar): List<MenuOption> =
        List(DAYS_IN_WEEK) { offset ->
            val day = calendar.firstWeekday.plus(offset.toLong())
            MenuOption(Weekday.number(day).toString(), LocalizedText.WeekdayName(day))
        }

    private companion object {
        const val DAYS_IN_WEEK = 7
    }
}
