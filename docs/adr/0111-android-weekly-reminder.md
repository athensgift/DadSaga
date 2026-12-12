# ADR-0111: Android's weekly reminder: four notes ahead as inexact AlarmManager alarms (not WorkManager), one receiver, `POST_NOTIFICATIONS` asked only when the dad says yes, the use cases ported from Swift, Settings' "Weekly reminder" page and home's offer; three pull requests

**Status:** Accepted (2026-12-09; proposed 2026-12-09). The architect drafted it for Android roadmap step 3.1, on
`feature/android-weekly-reminder`, after ADR-0109 (2.9b, merged as PR #184). It is parity with iOS's reminder as
ADR-0024 and ADR-0072 leave it, with Android's own mechanisms where the platform differs (§2, §7, §9). It changes how
ADR-0084 §7 says the note is scheduled (§2): that ADR, accepted, names WorkManager; this one replaces it with
`AlarmManager`, for the reasons in §2, which the owner confirmed on 2026-12-09.

Changed by ADR-0123 (§9: home's film offer comes before the weekly reminder's of this ADR's §8, which waits while the
film's shows).

It executes what ADR-0100, ADR-0108 and ADR-0109 deferred to 3.1, and changes:
- **ADR-0024:**
  - **§2:** "non-repeating `UNCalendarNotificationTrigger`s" are, on Android, four one-time inexact alarms
    (`setAndAllowWhileIdle`) whose receiver posts the note; "ids `weekly-quest-0…3`" are request codes 0 to 3 (§5).
  - **§3:** iOS's three authorization states have no twin in the platform: Android can't say "never asked", so the app
    records that it asked once (§7). "If iOS denies … open the iPhone settings" is "Open phone settings" (§8).
  - **§4:** the table's Data and App rows are `DataStoreReminderSettingsRepository`, `AlarmNotificationScheduler`,
    `ReminderReceiver` (§3).
- **ADR-0084:**
  - **§2:** the stack list drops WorkManager; nothing in the app uses it (§2).
  - **§7, "Weekly note":** "One-time WorkManager work runs per note" is one `AlarmManager` alarm per note. "Scheduled
    again on `ACTION_TIMEZONE_CHANGED`" is also on boot, on a changed clock and on a changed system language (§6).
    "`POST_NOTIFICATIONS` is asked for only when the dad turns the reminder on" also covers his "Yes, send it" on
    home's card, which turns it on (§7).
- **ADR-0072 §3:** "scheduled again when the dad comes back with notifications allowed" is the Weekly reminder page
  resuming (§6); the due times of the notes are kept in the reminder's own DataStore file (§5).
- **ADR-0030 §1** (as ADR-0109 §6 changes it): Android's Settings gains "Weekly reminder" as the last row of
  Preferences, after Haptics, opening a page (§8).
- **ADR-0100 §6, §14:** the reminder offer takes `OfferCard`'s place after the title card has closed (§8).
- **ADR-0109:** "Weekly reminder" in Start over's message (§11), and the Deferred row for the reminder is done.
- **ADR-0092, Rejected, "Removing the whole start-up provider":** its reason names WorkManager, 3.1a. The provider
  stays for the two initializers it already runs; WorkManager doesn't come (§2).

## Context
- **What exists on Android** (read on 2026-12-09):
  - **Domain:** `WeeklyReminder` (`of`, `changed`, `nextDates(after, count, calendar)`, `DEFAULT` Saturday 10:00, off,
    not offered; weekday 1 = Sunday, mapped in `Weekday` alone), `WeeklyQuest` (`week`, `weekNumber`, `pick`,
    `isDone`), `UserCalendar(timeZone, firstWeekday)`, `DateInterval`, `FamilyFacts`, `FamilyMoments`, the content's
    `LocalizedText(el, en)`. Their goldens are replayed (`ContractWeeklyReminderTests`, `ContractWeeklyQuestTests`).
  - **Application:** `AppLink` (with the URL traps), the ports `ProfileRepository`, `ProgressRepository`,
    `ContentRepository`, `PhotoStore.thumbnail`. **Placeholders that name this step:** `StartOverUseCase`,
    `RestoreSagaUseCase`, `DeleteChildForGoodUseCase` and `UpdateFamilyUseCase` carry comments "3.1a: the reminder is
    renewed from `date`", and their `date: Instant` parameters exist already, so no caller changes. `WeeklyReminderUseCaseTests`
    holds only the three start-over tests. **Missing:** the reminder's ports and use cases, and
    `GetWeeklyHighlightsUseCase`: nothing on Android reads the quest of the week yet (home doesn't show it, the widget
    is 3.3).
  - **No `UserCalendar` factory exists** in any `src/main`: nothing has read the phone's first weekday (ADR-0084 §3
    names it a trap: it must come from the system's locales, not the per-app one).
  - **Data:** `DataStorePreferencesRepository` (one file, `datastore/preferences.preferences_pb`, a damaged file read as
    the defaults, one DataStore per file, ADR-0089 §7).
  - **Presentation:** `SettingsPages` (three-and-one factories), `SettingsViewModel`, `MenuRow`, `PageTopBar`,
    `ReadableWidth`, `OfferCard` (the title card), `AdaptiveStack`, `LocalizedText` (`DateTime`, `FileSize`, …),
    `resourcesInAppLanguage()`. `HomeUseCases` says "the reminder (3.1b)".
  - **App:** `AppContainer` (`restoreSaga` is the one instance that keeps turns across calls), `MainActivity` (calls
    `startOnce()`), a manifest with one activity, `CameraShotProvider` and the start-up provider;
    `manifest-allowlist.txt` lists `MainActivity`, `CameraShotProvider`, `InitializationProvider`, two initializers
    (`ProcessLifecycleInitializer`, `ProfileInstallerInitializer`) and two optional window libraries; no permission.
  - **Strings** already generated for this step: `weekly_reminder`, `this_weeks_quest`, `day`, `time`,
    `a_reminder_once_a_week`, `reminder_explainer` (`%@` = the day and time), `reminder_settings_explainer`,
    `yes_send_it`, `no_thanks`, `ok`, `cancel`. Not generated, for naming an Apple product: "Open iPhone Settings" and
    "DadSaga notifications are turned off in iPhone Settings." (ADR-0085 §4).
- **iOS** (`WeeklyReminderUseCases`, `WeeklyReminderPorts`, `UserNotificationScheduler`,
  `UserDefaultsReminderSettingsRepository`, `ReminderSettingsViewModel`/`View`, `WeeklyReminderText`,
  `HomeViewModel+Reminder`, `NotificationDelegate`, `DadSagaApp`, `AppContainer`):
  - `DefaultScheduleWeeklyRemindersUseCase` (one run at a time) asks `settings.noteTimes()` which of this week's notes
    are due by now; if one is, no other note falls in this week. It then takes `nextDates(after: now, count: 4)`, and
    for each date the child whose turn the week is (`weekNumber % children`, skipping a child with no quest), and drops
    the week when `isDone`. It replaces the pending notes and saves `arrived + pending` as the new note times. A saga
    that can't be read leaves the waiting notes as they are.
  - `Update` saves with `wasOffered = true`, asks the system once when the reminder is on and the system was never
    asked, then schedules. `Renew` schedules and removes the notes already shown. It runs when a child is removed or
    deleted for good, on a restore and on start over (which also deletes the settings first).
  - The app reschedules when the scene leaves the foreground, with a background task; the Weekly reminder page
    schedules again when it comes back from a denied state to an allowed one.
  - Home offers the reminder once, after a first quest is recorded, while the dad hasn't answered and the system never
    asked, and no title or film card shows. Either answer hides it for good; "Yes" turns the reminder on.
  - A tap hands `AppLink` to the root through an inbox; the note shows as a banner with the app open.
- **What Google documents** (read 2026-12-09):
  - **WorkManager's manifest** (`work-runtime` on `androidx-main`, read from source): `uses-permission` `WAKE_LOCK`,
    `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`; a `WorkManagerInitializer` `<meta-data>`
    in the start-up provider; services `SystemJobService` (exported, `BIND_JOB_SERVICE`) and `SystemForegroundService`;
    receivers `ForceStopRunnable$BroadcastReceiver`, `RescheduleReceiver` (`BOOT_COMPLETED`) and `DiagnosticsReceiver`
    (exported, `DUMP`). "Scheduled work is stored in an internally managed SQLite database." Its page lists
    AlarmManager "for alarms only … precise alarms or notifications such as calendar events".
  - **AlarmManager** ("Schedule alarms", the class reference): `set`, `setAndAllowWhileIdle` and `setWindow` are
    inexact and need no permission; they "never go off before the supplied trigger time", and "on Android 12 and
    higher, the system invokes the alarm within one hour … unless … battery saver or Doze". The page's own example for
    "a user-specified action that should happen after a specific time (even if the system is idle)" is
    `setAndAllowWhileIdle`; the reference's example is "a calendar notification that should make a sound". Dispatch
    is limited to about once a minute, "such as 15 minutes" in idle. Alarms "will be cleared if [the phone] is turned
    off and rebooted"; `RECEIVE_BOOT_COMPLETED` and an `ACTION_BOOT_COMPLETED` receiver restore them. A second alarm
    with an equal `PendingIntent` (`Intent.filterEquals`, extras ignored) replaces the first; `FLAG_NO_CREATE` finds
    it to cancel. `RTC_WAKEUP` is the clock-based type, and "if the user changes the device's time setting, it could
    cause unexpected behavior": the app reschedules.
  - **Exact alarms:** `SCHEDULE_EXACT_ALARM` is "granted by the user" in a special-access page and revocable;
    `USE_EXACT_ALARM` is "granted automatically", "subject to an upcoming Google Play policy" with "limited use
    cases". Both are for "a user-facing function … that requires precisely-timed actions".
  - **Manifest-declared receivers for system broadcasts** (the implicit-broadcast exceptions): `BOOT_COMPLETED`,
    `TIME_SET`, `TIMEZONE_CHANGED` and `LOCALE_CHANGED` are exempt; `ACTION_PACKAGE_REPLACED` is not.
  - **`POST_NOTIFICATIONS`** (API 33, "Notification runtime permission"): the app targeting 33 or higher controls when
    the dialog shows; "wait to show notification permission prompt … from a user action"; a swipe away "doesn't change
    the state"; "check whether your app can send notifications … `areNotificationsEnabled()`"; request through
    `rememberLauncherForActivityResult(RequestPermission())`.
  - **`NotificationChannel`:** `setShowBadge`, `setImportance` and the sound are "only modifiable before the channel is
    submitted"; the name may be updated, and "you can rename this channel when the system locale changes by listening
    for `ACTION_LOCALE_CHANGED`".
- **ADR-0006 holds in every sentence:** the note says "This week's quest" and the quest's title, with the child's name
  only with siblings; no count, no "you haven't", no days left, no badge, no second note in a week, four notes then
  silence, nothing recorded by a tap.

## Decision

### 1. Phase 3 and this ADR's pull requests
- **3.1, the weekly reminder, three pull requests** (the owner's plan has two, M each; 3.1a here is L alone and would
  put the Swift golden, the use cases, the DataStore, the alarms, the receiver and the manifest in one review):
  - **3.1a-i, the rules (Domain, Application, a Swift golden):** `WallClock`, the reminder's ports and use cases,
    `GetWeeklyHighlightsUseCase`, the Swift suites of those ported, one golden of what is scheduled (§12). New files
    only: the four existing use cases the placeholders name keep their constructors until 3.1a-ii, whose container has
    the repository and scheduler to give them. No manifest, no screen. M–L.
  - **3.1a-ii, the machinery (Data, `:app`):** the DataStore file, `SystemUserCalendar`, `AlarmNotificationScheduler`,
    `ReminderNotifier`, `ReminderReceiver`, the channel, the container's wiring and the reschedule when the app leaves
    the foreground, `renewReminders` joining start over, restore, delete-for-good and the family edit (with the Swift
    tests of those that name the reminder), the manifest and the allow-list, the privacy pages and `data-safety.md`
    v16. Reachable by `adb` only. M.
  - **3.1b, the screens (Presentation):** Settings' "Weekly reminder" row and page, the permission request, home's
    offer, the strings, the tap. M–L.
- **3.2, links:** `AppLink`'s `dadsaga://` intent filter on `MainActivity`, `launchMode`, `onNewIntent`, the root's link
  inbox (iOS's `NotificationInbox`), `UnsavedWork` and `UnsavedChangesGuard` (ADR-0050 §4: a link waits while something
  saves or an editor holds changes), `HomeViewModel.receive`, the data-transfer page holding links while it works, the
  note's tap reading the link 3.1b already puts in it (§9). One pull request, M–L; its own ADR.
- **3.3, the widget (ADR-0023, ADR-0084 §7):** 3.3a the presenter and `WeeklyHighlights`' consumers in `:widget`, tests
  ported; 3.3b the Glance widget, small and medium, the child chosen per widget, refreshed by the same
  "app left the foreground" hook §6 builds, the widget's links into the timeline (ADR-0105). Two pull requests; its
  own ADR.

### 2. How the notes are scheduled: `AlarmManager`, not WorkManager
The task is "show this text at about this clock time, four times": a calendar-style notification. ADR-0084 §7 chose
WorkManager before the manifest and the timing were read.

| | WorkManager one-time work with `setInitialDelay` | `AlarmManager.setAndAllowWhileIdle`, `RTC_WAKEUP` |
|---|---|---|
| Fit, by Google's own pages | "deferrable"; AlarmManager is named for "notifications such as calendar events" | the documented example for a user-set action at a time, "even if the system is idle" |
| Timing | a job: held to Doze's maintenance windows and the standby bucket; no promise of the hour | not before the time; within one hour on Android 12+ unless Doze or battery saver, then the system's idle limit (§Risks) |
| Reboot | its database restores the work | the app's own receiver sets the notes again (§6) |
| Clock or zone change | not re-read: the delay was fixed when it was enqueued | the same: the app sets them again (§6) |
| Merged manifest | four permissions (`WAKE_LOCK`, `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`), an initializer, two services (one exported), three receivers (one exported, `DUMP`): about ten allow-list lines | `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED` and one receiver: three lines |
| Listing and privacy | "view network connections" and "run foreground service" on the Play listing of an app that has no network code | "post notifications" and "run at startup" |
| Stored | a SQLite database of work in `databases/` | nothing of its own: the system holds the alarm until it fires or the phone restarts |
| Code | a `CoroutineWorker`, its factory and the library's initialization order | a `PendingIntent` per note and one receiver |

- **Decision:** one `AlarmManager` alarm per note, `setAndAllowWhileIdle(RTC_WAKEUP, due.toEpochMilli(), pending)`,
  four request codes (0 to 3), `PendingIntent.FLAG_IMMUTABLE | FLAG_UPDATE_CURRENT`, the intent explicit to
  `ReminderReceiver`. WorkManager isn't added.
- **`setAndAllowWhileIdle` rather than `set`:** a note that waited for the phone to leave Doze could come hours late; this
  one may go off in idle, throttled to about once in 15 minutes (§Context), and the notes are a week apart.
- **No exact alarm** (`SCHEDULE_EXACT_ALARM`, `USE_EXACT_ALARM`): iOS doesn't promise the minute either, and ADR-0024
  chose a morning hour, not an instant. `USE_EXACT_ALARM` is for alarm clocks and calendars under a Play policy this app
  can't meet; `SCHEDULE_EXACT_ALARM` is a special-access page the dad would have to find and could revoke. Both are a
  permission, a settings detour and a reason for the dad to be asked again: the opposite of ADR-0006's calm. The cost is
  a note that may arrive some minutes after 10:00, and at most an hour on a phone that isn't saving battery.
- **Four notes, then silence,** exactly as ADR-0024 §2: every reschedule cancels the four and sets at most four.

### 3. Where the code goes (ADR-0007)

| Layer | Adds | Changes |
|---|---|---|
| Domain (`:domain`) | `WallClock.instant(of: LocalDateTime, calendar)` (the gap rule `WeeklyReminder.due` has, shared), `WallClock.readBack` (a saved note time as Foundation's `Calendar.date(from:)` reads it) | `WeeklyReminder.due` uses `instant` |
| Application (`:application`) | `WeeklyReminderPorts.kt`: `ReminderSettingsRepository`, `NotificationAuthorization`, `PendingReminder`, `NotificationScheduler`, `ReminderTextProvider`; `WeeklyReminderUseCases.kt`: `WeeklyReminderStatus`, `GetWeeklyReminderUseCase` + `DefaultGetWeeklyReminderUseCase`, `UpdateWeeklyReminderUseCase` + `Default…`, `ScheduleWeeklyRemindersUseCase` + `Default…`, `RenewWeeklyRemindersUseCase` + `Default…`; `GetWeeklyHighlightsUseCase.kt`: `WeeklyHighlights`, `GetWeeklyHighlightsUseCase` + `Default…`; testFixtures `ReminderTestDoubles.kt` | in 3.1a-ii: `DefaultStartOverUseCase` (+ `reminderSettings`, `renewReminders`), `DefaultRestoreSagaUseCase` (+ `renewReminders`), `DefaultDeleteChildForGoodUseCase` (+ `renewReminders`), `DefaultUpdateFamilyUseCase` (+ `renewReminders`, between its two parameters, as Swift) |
| Data (`:data`, package `reminder`) | `ReminderDataStore`, `DataStoreReminderSettingsRepository`, `AlarmNotificationScheduler`, `AlarmPort` + `AndroidAlarmPort`, `ReminderNotifier`, `PendingNote` (the alarm's extras), `SystemUserCalendar` | none |
| `:localization` | `LocalizedText.WeekdayName`, `LocalizedText.WeekdayTime` (§8) | |
| Presentation (`:presentation`, package `reminder`) | `WeeklyReminderText`, `ReminderUseCases`, `ReminderSettingsViewModel`, `ReminderSettingsViewState`, `ReminderSettingsScreen`, `NotificationPermissionRequest` (a composable helper), `ReminderOffer` | `SettingsPages` (+ `makeReminder`), `SettingsPage`, `SettingsViewModel`, `SettingsScreen` (the row); `HomeUseCases` (+ `reminder`), `HomeViewState.Loaded` (+ `reminderOffer`, `asksForNotifications`), `HomeViewModel`, `HomeContentMaker`, `OfferCard` |
| App (`:app`) | `ReminderReceiver`, the notification's small icon (a Material Symbols drawable), manifest lines (§10) | `AppContainer`, `MainActivity` (the hook of §6), `manifest-allowlist.txt`, `build.gradle.kts` (`androidx.lifecycle:lifecycle-process` named; version unchanged) |
| Contract | `contract/rules/weekly-reminder-schedule.json` (§12) | `android/contract-pending.json` stays `[]` |
| Docs, web | | `docs/play/data-safety.md` v16 and v17, both privacy pages |

No new module and no arrow in `ModuleRules`. No Swift production code changes; Swift gains one test-only contract suite.

### 4. Application: ported as the Swift core has them, with four Android differences
`Instant` for `Date`, `() -> UserCalendar` (read at each use: the phone's zone and first weekday change while the process
lives) for `Calendar.autoupdatingCurrent`, a `Mutex` (fair, so first come first served) for `SerialQueue`, and the same
names. The differences:
1. **No authorization request in a use case.** The system's dialog needs an Activity. `UpdateWeeklyReminderUseCase` has
   `execute(reminder, on): WeeklyReminderStatus` and `permissionAnswered(on): WeeklyReminderStatus`, one queue for both.
   `WeeklyReminderStatus` gains `needsPermission` = enabled and `NotDetermined`. `execute` saves with
   `wasOffered = true` and schedules (which finds nothing allowed and sets nothing); the screen then asks, and
   `permissionAnswered` has the scheduler record that the dad was asked, then schedules.
2. **`NotificationScheduler`** is `authorization()`, `recordAsked()`, `replacePending(reminders)` and `removeDelivered()`;
   no `requestAuthorization`.
3. **`PendingReminder(time: LocalDateTime, due: Instant, title, body, link: AppLink.Quest)`.** iOS lets the system turn
   the wall-clock components into a moment; Android needs the moment now, from `nextDates`. `time` is the wall clock of
   `due` in the phone's zone, saved as a note time. A note time is read back by `WallClock.readBack`, as Swift's
   `Calendar.date(from:)` reads it (a time the clocks skip shifted later by the gap's length, which the golden's
   `savedTimeInAGap` pins; a due date is the jump itself), so ADR-0072 §3 holds: "due by the clock on the wall".
4. **The rotation is `Math.floorMod`**, where Swift writes `((n % c) + c) % c`.

**The caller's scope (3.1b).** Swift's `SerialQueue` runs each change in a task of its own, so a page that closes never
drops a change already asked for. A Kotlin call waiting on the `Mutex` is dropped if its caller is cancelled (a run that
has its turn finishes, in `NonCancellable`). So 3.1b calls `update` and `permissionAnswered` from a scope that outlives
the page, the container's application scope, never `viewModelScope`, and the page reads the status they return.

`DefaultScheduleWeeklyRemindersUseCase.weeksAhead` is 4. `GetWeeklyHighlightsUseCase` is ported whole, with the thumbnail
(`PhotoStore.thumbnail` exists), because 3.3a needs it and a second pull request would touch the same file.
`ReminderTextProvider` stays an Application port with Presentation's implementation (§8). `Renew` is `schedule` then
`removeDelivered`. Start over, after it erases the store, deletes the settings (the permission's "asked" flag stays, as
the system keeps the permission), then renews, as iOS.

### 5. Data
- **`ReminderDataStore`** opens `filesDir/datastore/weekly_reminder.preferences_pb` once per process (ADR-0089 §7: a
  second DataStore on one file breaks both), with `ReplaceFileCorruptionHandler { emptyPreferences() }`. A damaged
  file reads as `WeeklyReminder.DEFAULT`, no note times and "not asked".
  - **Keys:** `reminder.enabled`, `reminder.weekday`, `reminder.hour`, `reminder.minute`, `reminder.wasOffered`,
    `reminder.noteTimes` (the times as ISO local date-times, one text, no zone) and `notifications.asked`. A value of
    another type reads as the default, through `asMap()` and `as?` as `DataStorePreferencesRepository` does.
  - **It is not the preferences file:** the reminder is not part of the saga or a copy (`SagaCopy`'s comment), and a
    save in either must not rewrite the other's keys.
- **`DataStoreReminderSettingsRepository`** is the port: `fetch`, `save`, `noteTimes`, `saveNoteTimes`, `deleteAll`
  (deletes the reminder's keys and the note times, not `notifications.asked`). It never throws; a save that fails is
  dropped.
- **`AlarmNotificationScheduler(context, store, alarms: AlarmPort, notifier: ReminderNotifier)`:**
  - `authorization()`: `Allowed` if `NotificationManager.areNotificationsEnabled()`; else `NotDetermined` if
    `notifications.asked` is not set; else `Denied`. A channel the dad turned off in the system counts as `Allowed`
    here and shows nothing (it is his choice, and the page has nothing to say that his settings don't).
  - `replacePending`: `alarms.cancel(0..3)`, then for each note `alarms.set(index, due, PendingNote)`.
    `PendingNote` is the extras: `title`, `body`, the link's URL and the index. A scheduler that gets no notes
    cancels all four (the reminder off, or not allowed).
  - `removeDelivered`: cancels the active notifications with the scheduler's tag (`getActiveNotifications()`).
  - `recordAsked`: sets `notifications.asked`.
  - **`AlarmPort`** (`set(index, atMillis, note)`, `cancel(index)`) is the one seam over `AlarmManager`;
    `AndroidAlarmPort` is the only class that calls it. A fake makes the JVM tests.
- **`ReminderNotifier(context, channelName: () -> String, smallIcon: Int, launchIntent: () -> Intent)`**, in `:data`,
  with what only `:app` has passed in:
  - the **channel** `weekly_quest`: `IMPORTANCE_DEFAULT` (the default sound, as ADR-0024 §1), `setShowBadge(false)`,
    no vibration or lights asked for, no description; its name is `Strings.thisWeeksQuest` in the app's language.
    `ensureChannel()` runs before any alarm is set and before any note is posted; running it again with a new name
    renames the channel, which the system allows (§Context).
  - **`post(note)`**: `Notification.Builder(context, channelId)` (the platform's, API 26: no new library), `title`,
    `body`, `setSmallIcon`, `setCategory(CATEGORY_REMINDER)`, `setAutoCancel(true)`, the content intent of §9, shown
    with the tag `weekly-quest` and id = the index, only when `areNotificationsEnabled()`. A banner with the app open,
    as iOS.
  - The notification carries no count, no number, no actions, no group.
- **`SystemUserCalendar.current(): UserCalendar`:** `ZoneId.systemDefault()` and the first weekday from
  `android.icu.util.Calendar.getInstance(<the system's first locale>).firstDayOfWeek` (1 = Sunday), mapped by `Weekday`
  alone, with the locale read from `Resources.getSystem().configuration.locales` and never from the app's, which a
  per-app language changes (ADR-0084 §3). It is the one place that reads the phone's calendar. Its two traps are in
  §Verification.

### 6. When the notes are set again
One `ScheduleWeeklyRemindersUseCase` instance for the process (`by lazy` in the container, as `restoreSaga`), so its
`Mutex` orders every run:

| When | By | Through |
|---|---|---|
| The reminder or its day or time changed; the permission was answered | `UpdateWeeklyReminderUseCase` | `schedule` |
| The app leaves the foreground (iOS's moment; ADR-0024 §2), so a quest done this week drops its note and an Undo brings it back | a `ProcessLifecycleOwner` observer's `onStop`, registered by `AppContainer.startOnce()`, which calls `onLeftForeground()` (3.3b adds the widget's refresh to the same function, ADR-0023 §4) | `schedule` on the container's start scope |
| The Weekly reminder page resumes, was denied and now is allowed (iOS's `appBecameActive`; ADR-0072 §3) | the page | `schedule` |
| A child is removed, deleted for good; a saga restored; start over | the use cases of §3 | `renew`; start over after deleting the settings |
| The phone restarted (`BOOT_COMPLETED`); the clock was set (`TIME_SET`); the time zone changed (`TIMEZONE_CHANGED`); the system language changed (`LOCALE_CHANGED`: the text, and the channel's name) | `ReminderReceiver`, `goAsync()`, with an 8 s limit then `finish()`; a run that doesn't finish is repeated when the app next leaves the foreground | `schedule`; the language change also `ensureChannel()` |

- A change of the app's own language is covered by "leaves the foreground": the dad changes it on screen and leaves
  later, and the notes are written in the language then in use.
- The first weekday and the zone are read from `SystemUserCalendar` at each run. In a `TIMEZONE_CHANGED` receiver the
  process's default zone may still be the old one: the receiver calls `TimeZone.setDefault(null)` first, and a device
  test proves the new zone is the one read (§Verification).
- When the saga can't be read, the notes already waiting stay (ADR-0072 §3). A process killed in the middle of a run is
  safe: the alarms are replaced one at a time, and the next run sets all four again.
- **The note-due path opens no database:** `ReminderReceiver` on the note's action builds only `ReminderNotifier` from
  the alarm's extras. A phone that starts the process for a note doesn't open the saga.
- No foreground service and no wake lock of its own: a run is a read and four small system calls.
- **Not covered, and the same for any mechanism:** a force stop (Settings → Force stop, and some makers' "clear
  recent apps") removes the app's alarms until the next launch. WorkManager is no better there.

### 7. The permission
- **When:** only when the dad turns the reminder on: the switch on its page, or "Yes, send it" on home's card. Never
  at onboarding, never at launch, never from `onStop`. The system asks the dad again only through the dad (§Risks).
- **The flow** (ADR-0109 §8's pattern for the pickers: the screen launches, the view model records):
  1. `setEnabled(true)` or `answerReminderOffer(true)` calls `execute`; the status says `needsPermission`.
  2. The view state raises one flag (`asksForNotifications`); the route's `NotificationPermissionRequest` launches
     `ActivityResultContracts.RequestPermission` for `POST_NOTIFICATIONS`, once, and tells the view model the flag is
     consumed.
  3. The result, whatever it is, goes to `permissionAnswered`, which records that the dad was asked and schedules.
- **`NotDetermined` is the app's own fact:** the system gives no "never asked". A dialog dismissed by a swipe, which the
  system says changes nothing, reads as `false` and so is recorded as an answer: the page then shows §8's calm line.
  That costs a dad who swiped away one visit to the phone's settings; the alternative is an Activity-bound
  `shouldShowRequestPermissionRationale` that the view model can't hold.
- **Denied, or turned off in the phone's settings:** the page says so once, in a calm sentence, with "Open phone
  settings" (`ACTION_APP_NOTIFICATION_SETTINGS` with `EXTRA_APP_PACKAGE`; nothing opens if no activity answers, and no
  `<queries>` are needed, as ADR-0109 §6). The switch stays as the dad left it. The app never asks again on its own,
  never counts a refusal, never shows the offer again (it was answered), and schedules nothing.
- **A reminder that is on, with the dad never asked** (the process died while the dialog was open): opening the page asks
  once, since he had said yes.
- **Allowed by the system but the reminder off:** nothing is scheduled; the switch is the only way in.

### 8. Presentation (3.1b)
- **Settings' row** "Weekly reminder" (`Strings.weeklyReminder`, a Material Symbols `notifications`), the last row of
  the Preferences section after Haptics, opens `SettingsPage.Reminder(ReminderSettingsViewModel)`, pushed like the others
  (`PageTopBar`, `ReadableWidth`). It shows no value on the row, as iOS.
- **The page** (iOS's `ReminderSettingsView`):
  - while loading, a progress indicator; then a card with the switch "This week's quest" (`Strings.thisWeeksQuest`,
    `Role.Switch`, the whole row the target) and the footer `reminder_settings_explainer`;
  - while enabled, a "Day" `MenuRow` over the seven weekdays in the calendar's order (Monday first in Greece), and a
    "Time" row showing the time as the phone writes it (`DateFormat.getTimeFormat(context)`, so 24 hours when the phone
    is) that opens an `AlertDialog` holding Material's `TimePicker` (`is24Hour` from the phone, "OK", "Cancel", titled
    "Time"); each choice is saved at once, as iOS;
  - when it is enabled and `Denied`, a card with the sentence of §11 and "Open phone settings", a polite live region;
  - on `ON_RESUME`, `appBecameActive`, as §6.
- **`ReminderSettingsViewModel`** ports iOS's: `isLoaded`, the values, `deniedMessage` (a `LocalizedText?`), the weekday
  options, a save generation so a slow earlier save can't put back an older day or time, `savesUnderWay`, and
  `appBecameActive`. `calendar: () -> UserCalendar` orders the weekdays. It holds no `Context`: the weekday and the
  "when" are `LocalizedText.WeekdayName(weekday)` and `LocalizedText.WeekdayTime(weekday, hour, minute)`
  (`DayOfWeek.getDisplayName(FULL_STANDALONE)` and `ofLocalizedTime(SHORT)` with the resources' locale, in `:localization`
  as `DateTime` is, ADR-0109 §10; the offer's time follows the locale's pattern, not the phone's 24-hour switch, the
  deferral ADR-0109 records).
- **Home's offer** (`HomeContentMaker.reminderOffer`, `HomeViewModel.answerReminderOffer`): after the first quest the dad
  recorded (`DadProgress.questCompletions`), while `canOffer` (not offered, `NotDetermined`) and no title card shows, in
  `OfferCard`'s place: the title `Strings.aReminderOnceAWeek`, the message `Strings.reminderExplainer(WeekdayTime)`,
  "Yes, send it" (`Button`) and "No, thanks" (`TextButton`) in an `AdaptiveStack`, one TalkBack node for the texts and
  one for each button, fading in as the title card does. Either answer hides it for good, at once: the view model sets
  `reminderAnswered` before it saves, so a reload can't bring it back. "Yes" saves enabled and raises the flag of §7;
  "No" saves `wasOffered` with the reminder off, and no dialog.
- **ADR-0006 on the screens:** no count, no "you haven't", no nag, the decline is as large as the accept, and a "No" is
  final.

### 9. The tap, before links exist
The content intent is `Intent.makeMainActivity(ComponentName(context, MainActivity::class.java))` with
`FLAG_ACTIVITY_NEW_TASK`, in an immutable `PendingIntent.getActivity` with the note's index as its request code. A tap
starts the app, or brings its task forward, on whatever it showed; nothing is recorded. The note's URL (`AppLink.url`)
travels in the alarm's extras and in the intent as `app.dadsaga.extra.LINK`, which nothing reads in 3.1: 3.2 adds
`launchMode`, `onNewIntent` and the link's way to the quest's sheet, and changes only this intent. This is not iOS's
tap (which opens the quest), and the ADR says so rather than hide it.

### 10. The manifest, the allow-list and privacy (ADR-0083 §7, ADR-0092 §2)
`:app:checkMergedManifest` reads the release build. **3.1a-ii** adds:
- `<uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>`
- `<uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED"/>`
- `<receiver android:name=".ReminderReceiver" android:exported="false">` with intent filters for
  `android.intent.action.BOOT_COMPLETED`, `android.intent.action.TIME_SET`, `android.intent.action.TIMEZONE_CHANGED` and
  `android.intent.action.LOCALE_CHANGED` (all exempt from the implicit-broadcast limit, §Context). The note's own
  alarm reaches it by an explicit intent. A system broadcast reaches a non-exported receiver, as WorkManager's own
  `RescheduleReceiver` shows.

The allow-list gains:
```
permission android.permission.POST_NOTIFICATIONS         # the weekly note; asked only when the dad turns the reminder on (ADR-0111)
permission android.permission.RECEIVE_BOOT_COMPLETED     # sets the notes again after the phone restarts: alarms don't survive it
receiver app.dadsaga.ReminderReceiver exported=false     # shows a due note; sets the notes again after a restart, a changed clock, zone or system language
```
No `SCHEDULE_EXACT_ALARM`, `USE_EXACT_ALARM`, `WAKE_LOCK` (the alarm holds the CPU while `onReceive` runs), `INTERNET`,
`FOREGROUND_SERVICE`, service, provider or initializer. `lifecycle-process` is already in the release build
(`ProcessLifecycleInitializer`); `:app` now names it, at the same version.

**Privacy, with each pull request:**
- **3.1a-ii: `docs/play/data-safety.md` v16** (the "Permissions" row lists the two, the "Components" row the receiver,
  the "Stored on the device" row the reminder file `datastore/weekly_reminder.preferences_pb` with its `.tmp`, holding
  whether it is on, the weekday, the time, whether the offer was answered, the due times of the notes and whether the
  dad was asked, out of cloud backup with the rest of `files/`; "Libraries" notes `lifecycle-process` named by `:app`;
  the answers stay "No data collected, none shared": nothing leaves the phone). The text of a note (the child's name and
  the quest's title) is held by Android's alarm service until it is shown and then by the notification, and may show on the
  lock screen as the dad's lock-screen setting says. **Both privacy pages**, Android section: the notification is local,
  goes through no server, can show the child's name and the quest's title on the lock screen; what the reminder file
  holds; Android asks for the right to show notifications (from 1.0) and, to set the notes again, to run at start-up;
  start over deletes the reminder and keeps nothing of it but that the dad was asked.
- **3.1b: v17:** when the permission is asked (when he turns the reminder on or taps "Yes, send it"), that a refusal
  changes nothing and the app never asks again on its own, and the offer card. Both pages.

### 11. Strings (ADR-0085, ADR-0096)
Shared, generated already: the eleven of §Context. **Android's own, in `android/strings/Android.xcstrings` with
`names.json` entries** (`catalog: android`, el and en `translated`; names are suggestions for the generator):

| Name | en | el |
|---|---|---|
| `notifications_off_in_phone_settings` | DadSaga notifications are turned off in your phone's settings. | Οι ειδοποιήσεις του DadSaga είναι κλειστές στις ρυθμίσεις του κινητού σου. |
| `open_phone_settings` | Open phone settings | Άνοιγμα ρυθμίσεων κινητού |

The channel's name is `this_weeks_quest`; the note's title is the same string and its body the quest's title in the
language the app is in (`LocalizedText(el, en)` chosen by `resourcesInAppLanguage()`), joined with the child's name as
iOS joins them ("Λένα · Διάβασε ένα βιβλίο μαζί"). Start over's Android-only `start_over_message` (ADR-0109 §12) gains
iOS's "and the weekly reminder" («η ντουλάπα και η εβδομαδιαία υπενθύμιση»); its English is its key, so its `names.json`
line moves with it in 3.1b. Greek follows iOS's wording; the `content` agent checks the two sentences. No shared key
changes, so no Swift change and no `names.json` move for a shared key.

### 12. Tests (`.claude/rules/android.md`)
- **Ported from Swift, same names, Given/When/Then:** `WeeklyReminderUseCaseTests` (15, the three start-over tests
  already there), `WeeklyReminderChangesTests` (8: 5 in 3.1a-i, the family-edit and delete-for-good three in 3.1a-ii, with
  `renewReminders` in those use cases), `WeeklyHighlightsUseCaseTests` (13), `WeeklyQuestOrderTests` (5),
  `ReminderTestDoubles` (testFixtures), `ReminderSettingsRepositoryTests` (3, as `DataStoreReminderSettingsRepositoryTests`),
  `WeeklyReminderPresentationTests` (12), the reminder cases of `SettingsUseCaseTests`, `SagaCopyUseCaseTests` and
  `RemovedChildUseCaseTests`. Cases about the system's prompt become the two-step flow of §4.1.
- **Kotlin only:**
  - `AlarmNotificationSchedulerTests` over a fake `AlarmPort`: four cancelled then four set, the extras, none set when
    not allowed, the fifth never; `authorization` for the three states.
  - `WallClockTests` and `SystemUserCalendar`'s mapping (Sunday-first numbers to `DayOfWeek`).
  - `ReminderSettingsViewModelTests`: the flag of §7 is raised once and consumed; a denied page; two quick saves end with
    the newest; an older save finishing last changes nothing.
  - `HomeViewModelTests`' offer cases: after the first quest only, never with a title card, once, a reload during the
    answer doesn't bring it back.
- **The golden (3.1a-i; kept, the owner's answer 4):** `ContractWeeklyReminderScheduleTests` in Swift
  (`DataTests`, where the fixture catalog loads, as `ContractScreenQueriesTests`; `.serialized`, `DADSAGA_RECORD_CONTRACT=1`) records `contract/rules/weekly-reminder-schedule.json`
  on the frozen fixture catalog: seven scenarios (one child; two children taking turns, one past the content; this
  week's note already arrived; a quest done; Athens across both clock changes; Lord Howe), each with the family, the settings,
  the note times, the zone and first weekday, and `now`, and the pending notes out as wall-clock time, quest id, child
  id and body. Kotlin's `ContractWeeklyReminderScheduleTests` in `:data` replays it through the use cases over
  `:application`'s fixtures, as `ContractScreenQueriesTests` does. `ContractCoverageTests` finds it.
- **Instrumented, run by hand on `spike36`** (`check` compiles them): `:data:connectedDebugAndroidTest`
  `ReminderSchedulerDeviceTests` (`PendingIntent` found with `FLAG_NO_CREATE` after `replacePending`, none after an empty
  one; `dumpsys alarm` lists four `RTC_WAKEUP` alarms for `app.dadsaga`), `ReminderNotifierDeviceTests` (with
  `POST_NOTIFICATIONS` granted through `UiAutomation`: the channel has `canShowBadge() == false` and the default
  importance; a posted note is in `getActiveNotifications()` with the title, the body and the tap's intent;
  `removeDelivered` clears it). `:presentation:connectedDebugAndroidTest`: `ReminderSettingsScreenDeviceTests` (rows in
  order, the switch, the day menu and the dialog's semantics, the denied card), the offer's nodes. And
  `:app:connectedDebugAndroidTest`, since `LocalizedText`'s resolver gains two cases and the catalog two strings.
- **Drawn by `ui-check-android`:** Settings' row and page in `en` and `el`, dark, font 2.0, a wide window; the page
  denied, enabled, off; the time dialog in 12 and 24 hours; home's offer after a first quest, and its nodes with TalkBack;
  the real path: weekday today, time two minutes ahead, the note in the shade with the app closed, a tap bringing the app
  forward.

## Risks
- **Swift 6 strict concurrency, SwiftData migrations, iOS 26 API availability:** not touched. The one Swift file is a
  test-only suite in the existing `.serialized` contract pattern, with its own private `Sendable` fakes
  (`RecordedSettings`, `AllowedScheduler`, `EnglishReminderText`, `NoPhotos`); no Swift production code, schema or API
  changes; nothing is stored that SwiftData holds.
- **Kotlin concurrency:**
  - one `ScheduleWeeklyRemindersUseCase` and one `UpdateWeeklyReminderUseCase` instance per process, each on a fair
    `Mutex`, so a slow run can't set notes after a newer run cancelled them (ADR-0024 §2);
  - the receiver's `goAsync()` run is bounded (8 s) and always calls `finish()`, in `finally`; a broadcast whose process
    starts cold builds the container lazily, so the note-due path builds nothing;
  - `ReminderDataStore` is one per file; `AppContainer` builds it once.
- **Timing:** a note may arrive minutes after its time and, on Android 12 and later under battery saver or Doze, up to an hour
  or the idle limit later (§Context). That is the price of §2's no-exact-alarm decision, which the owner accepted (answer 2).
- **A force stop, or a maker's "clear recent apps",** removes the alarms until the next launch. The notes are four, then
  silence, by design (ADR-0006); a dad whose phone does this gets fewer, never more.
- **Zone and first-day traps (verified in 3.1a-ii on `spike36`, then the owner's A32):** `TIMEZONE_CHANGED` finds the new zone;
  `android.icu.util.Calendar` honours the phone's "first day of the week" setting (`-u-fw-` on the system locale) and
  not the app's per-app language; `adb install -r` (an update) keeps the alarms (`dumpsys alarm`), and if it doesn't,
  `ACTION_MY_PACKAGE_REPLACED`, which is delivered only to the app itself, joins the receiver's filters and the
  allow-list needs no line for it.
- **The dialog's swipe-away** (§7) and **the process dying under the dialog** (§7) are handled, calmly, at the cost of
  one visit to the settings or one more ask on the page.
- **Doze and the notification are the system's:** a Do Not Disturb the dad set silences or hides the note, as it should.
- **API availability** (read on 2026-12-09): `POST_NOTIFICATIONS` and the runtime request 33; `setAndAllowWhileIdle` 23;
  `NotificationChannel` 26; `areNotificationsEnabled` 24; `getActiveNotifications` 23; `ACTION_APP_NOTIFICATION_SETTINGS` 26;
  `android.icu.util.Calendar` 24; `java.time` 26 (never `LocalDate.ofInstant`, API 34, as `WeeklyReminder` already
  avoids). All inside minSdk 33. `TimePicker` and `rememberTimePickerState` are in Material 3 1.5.0; if its
  `TimePickerDialog` isn't stable there, the dialog is `AlertDialog` around `TimePicker`, which is what §8 says.
- **ADR-0006:** the note and the card name no count, streak, deadline or loss; four notes then silence; a done quest
  silences its week; a refusal is final and not counted; nothing records that a note was shown or tapped.
- **No Swift contract rule changes**, so `android/contract-pending.json` stays `[]`.

## Rejected
- **WorkManager** (ADR-0084 §7): a database, ten manifest lines, two exported components, a "network" permission on an
  app with no network code, and a timing no better than an inexact alarm's; the platform and Google's pages name
  `AlarmManager` for notifications at a time (§2).
- **Exact alarms:** a permission or a restricted Play policy, a settings detour, and a nag; iOS doesn't promise the
  minute either (§2).
- **`setInexactRepeating` or `setRepeating`:** a repeating alarm can't change its text or skip a week (ADR-0024 §2).
- **`ELAPSED_REALTIME`:** the notes are due at a time of day, which the clock gives and the boot clock doesn't.
- **A foreground service** to reschedule when the app leaves the screen: a permission, a component and a persistent
  notification for a tens-of-milliseconds job.
- **Text resolved when the note fires,** from stored quest ids: it would need the saga and the catalog opened by a
  receiver on every note, and the "done this week" check would have to move there too. The note is written when
  the app leaves the foreground, as iOS's is.
- **`WorkManager` for the reboot only:** one library for what a boot receiver does.
- **Asking for the permission at launch or at the first quest:** ADR-0024 §3 and Google's own advice.
- **Reading the first weekday from the app's locale or `WeekFields.of(Locale.getDefault())`:** a per-app language changes
  the app's default locale (ADR-0084 §3).
- **Storing the reminder in the preferences file or in Room:** a copy or a restore would carry it, or a save in one
  would rewrite the other; ADR-0024 §4 keeps it out of the profile too.
- **The offer before onboarding ends, or a second offer after a "No":** ADR-0024 §3.

## Deferred
- **3.2:** the `dadsaga://` filter, `launchMode`, the link to the quest's sheet from a tapped note, `UnsavedWork`,
  and, if the owner wants it, opening a copy by tapping the file (ADR-0109 Deferred).
- **3.3:** the widget; the weekly highlights' consumers; the "app left the foreground" function gains its refresh.
- **The film's offer beside the reminder's** (ADR-0037): 4.4b.
- **Notes for bosses, moments or new worlds, more than one a week:** ADR-0024's own Deferred.
- **The phone's 24-hour setting in the offer's time:** with ADR-0109's `LocalizedText` deferral.

## The owner's answers (2026-12-09)
1. **`AlarmManager`, not WorkManager** (§2): confirmed; ADR-0084 §7 changes as §2 says.
2. **No exact alarm:** a note some minutes late, at most about an hour on some phones, is acceptable.
3. **A dialog the dad swipes away counts as "no"** (§7): confirmed.
4. **The Swift golden of the schedule** (§12) stays in 3.1a-i: Kotlin replays what Swift records, as for every other
   rule (ADR-0083).

## As built in 3.1a-ii (2026-12-09)
Built as §1, §5, §6 and §10 say, with these departures, none of which changes a decision:
- **`WeeklyReminderText` arrives here, title and body only** (`:presentation`, package `reminder`): the one reschedule
  needs a `ReminderTextProvider` to run at all. Its weekdays and "when" come with the screens in 3.1b.
- **`AlarmNotificationScheduler(store, alarms, notifications: ReminderNotifications)`**, not `(context, store, alarms,
  notifier)`: `ReminderNotifications` (`enabled`, `ensureChannel`, `removeDelivered`) is the second seam, which
  `ReminderNotifier` implements, so `authorization`'s three states are JVM tests as §12 asks.
- **`ReminderNotifier.renameChannel()`** for `LOCALE_CHANGED`: it renames the channel only if it was ever made, so a
  phone whose reminder was never on gets no channel.
- **A debug-only `ReminderTryActivity`** turns the reminder on through `UpdateWeeklyReminderUseCase` (built once in the
  container now, as §6 says), for the device run before the screens exist; the release build never has it.
- **The device tests are one class,** `ReminderDeviceTests` in `:data`, with its own test manifest declaring
  `POST_NOTIFICATIONS`: the four alarms found and gone, the channel and a posted note, and the first weekday under
  another app language. `WeeklyReminderTextDeviceTests` in `:presentation` ports Swift's `notificationText`. The
  `TIMEZONE_CHANGED` and `dumpsys alarm` checks are done by hand on the devices, not as tests.
- **`SystemUserCalendar` is a class over `LocaleManager.systemLocales`,** not `Resources.getSystem()`: from API 33 a
  per-app language reaches the system's resources too, which is the trap §5 names.
- **A note carries its due time** and the receiver drops one whose week is over: a clock set forward fires every alarm
  it passed at once, and ADR-0006 allows no catch-up notes.
- **The scheduler drops a system service's refusal** (`RuntimeException`) in `replacePending` and `removeDelivered`, as
  Swift's port does, so a start over, restore or family edit that has committed always finishes its tidy-up.
- **The 8 s limit bounds the broadcast's wait, not the run:** the run is its own job on the start scope and finishes
  (ADR-0087 §4); `finish()` comes when it ends or at the limit.
- **On the devices:** `BOOT_COMPLETED` reaches an app only after the phone's first unlock (its files are encrypted
  until then), and Android 16 delivered it about three minutes after boot on `spike36`; the four alarms came back the
  same.

## Verification status
Read on 2026-12-09, before it was built:
- Google's pages: "Schedule alarms", the `AlarmManager` reference (`setAndAllowWhileIdle`, `cancel`, `filterEquals`),
  "Implicit broadcast exceptions", "Notification runtime permission", the `NotificationChannel` reference, WorkManager's
  "Persistent work" page and its manifest on `androidx-main`, read from source (the pinned version's merged manifest was
  not built).
- The Swift and Kotlin sources named in §Context, and ADR-0006, 0023, 0024, 0030, 0050, 0072, 0083, 0084, 0085, 0092,
  0096, 0100, 0105, 0108 and 0109.
- No Apple API is relied on.

To check on `spike36` (Android 16), then the owner's A32:
- `dumpsys alarm` shows the four alarms after a schedule and none after an empty one; they survive `adb install -r`; a
  reboot clears them and `BOOT_COMPLETED` sets them again.
- The merged manifest of the release build holds exactly the three lines of §10 and nothing from `lifecycle-process`
  that wasn't there.
- `TIMEZONE_CHANGED` (`adb shell cmd alarm set-timezone …`) leaves notes at the same wall-clock time in the new zone,
  and the receiver read the new zone.
- Under a per-app language `el` and a system `en`, the notes are in Greek; changing the system language renames the
  channel.
- `SystemUserCalendar`: the first weekday follows the phone's setting, not the app's language.
- The channel shows no dot or number on the launcher; `POST_NOTIFICATIONS` reset by the commands in Google's page, the
  dialog shown once, "Don't allow" leaves the page calm.
- TalkBack: the switch, the two rows, the dialog, the offer card's nodes and the denied line.

## Consequences
- **A dad on Android gets iOS's reminder:** one note a week with the quest of the week, four ahead then silence, none
  for a week whose quest is done, never a count or a chase, asked for only when he says yes.
- **The app gains three manifest lines, a small stored file and one receiver,** all in the allow-list, `data-safety.md`
  and both privacy pages; it gains no library and no network.
- **The notes may be late.** That is stated here and on no screen.
- **Phase 3 is placed:** the "app left the foreground" function is the one place the widget's refresh joins (3.3b), the
  link the note carries is what 3.2 reads, and `GetWeeklyHighlightsUseCase` is what 3.3a draws.

## As built in 3.1b (2026-12-10)
Built as §4, §7, §8, §9 and §11 say, with these details:
- **`ReminderUseCases` (`:presentation`) holds the application scope,** so neither view model can forget it: each change
  starts undispatched in that scope, which puts the page's change in the use case's queue before the caller goes on, so
  two quick changes keep their order on a pool of threads.
- **A page asks for the permission at most once,** whatever the store kept: if the "asked" flag can't be written, the
  dialog's answer would otherwise raise the dialog again.
- **Home reads the offer with every read, and shows it only when no title card does,** so closing the title card
  brings it with no second read. An Undo that takes the title card down drops the offer until the read that follows.
- **`LocalizedText.WeekdayName` and `WeekdayTime` take `DayOfWeek` and `LocalTime`,** not Swift's numbers: `Weekday`
  stays the one place that maps them.
- **Settings' section, divider and switch row are shared** (`presentation/shared/SettingsRows.kt`) with the new page.
- **`ReminderTryActivity` is deleted:** the page does what it did.
- **`symbol_notifications` moved from `:app` to `:presentation`,** whose row and offer draw it; the note's small icon is
  the same drawable. The start-over text keeps Android's «η ντουλάπα σου».
- **Home asks for the permission only while Adventure shows:** a dad who said yes and left first is asked by the
  reminder's page (§7), never by both.
- **The page's time is written in the app's language,** in 12 or 24 hours as the phone is set: not by `getTimeFormat`,
  which follows the phone's first language (ADR-0097 §10).
- **Swift's `WeeklyReminderPresentationTests` is split** over `HomeReminderOfferTests`, `ReminderSettingsViewModelTests`
  and `WeeklyReminderTextDeviceTests`, beside what each tests.
- **The time dialog on a phone on its side** isn't §8's `AlertDialog`: its title and buttons leave too little height for
  the dial. There the buttons stand beside the clock, and "Time" is the pane's title for TalkBack.
