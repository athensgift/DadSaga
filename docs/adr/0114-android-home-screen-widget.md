# ADR-0114: Android's home-screen widget: the presenter ported with its text left unresolved (3.3a), then a Glance widget in the app's process, Responsive in two sizes, its child chosen on a configuration page, refreshed when the app leaves the foreground, at the week's end by an alarm and on the system's broadcasts, with WorkManager coming in as Glance's library (3.3b)

**Status:** Accepted (2026-12-10; proposed 2026-12-10). The architect drafted it for Android roadmap step 3.3, in the two pull requests
ADR-0111 §1 planned: 3.3a on `feature/android-widget-presenter` (the content and the presenter, no Glance, no manifest, no
new library) and 3.3b (the widget). It is parity with iOS (ADR-0023), with Android's own mechanisms
where the platform differs. 3.3b is built on `feature/android-widget`, from §4 to §11, with the owner's answers
of 2026-12-10 (below) and what its devices showed (Verification status).

It changes:
- **ADR-0111:**
  - **§2 and Rejected:** WorkManager is in the app again, as Glance's library and for nothing else; the reminder stays on
    `AlarmManager`, for the timing reasons §2 gives.
  - **§10:** "No `WAKE_LOCK`, `FOREGROUND_SERVICE`, service, provider or initializer" no longer holds for the merged
    manifest (§10 below).
  - **§6:** `ReminderReceiver`'s run and `onLeftForeground` also refresh the widget (§8), as §1 said the second would.
    `ACTION_LOCALE_CHANGED` also arrives on a per-app language change.
- **ADR-0084:**
  - **§2:** WorkManager is back in the stack, as Glance's.
  - **§7, "Widget":** its sizes, its configuration page and its refresh are §5, §6 and §8.
- **ADR-0085 §2:** `:localization` no longer "depends on nothing": it uses `:domain` (§2), as Swift's `Localization` target
  depends on `Domain`.
- **ADR-0092:** WorkManager does come, its initializer removed (§4).
- **ADR-0105, Deferred:** the widget's moment link opens the first's page on the Adventure tab, as ADR-0113 §5 has every
  moment link do; nothing in the widget opens the timeline.
- **ADR-0113, Deferred:** the widget's links are done (§5).
- **ADR-0023 (on Android):**
  - **§1:** the child is chosen on a configuration page, and the widget is placed without asking (§6). In place of
    `privacySensitive()`, the widget asks not to be offered on the lock screen (§5).
  - **§2:** no App Group: the widget reads the app's own store, in the app's process (§7).
  - **§4:** the refresh is §8's.
  - **§5:** the presenter's text is resolved where it is drawn (§2).

It builds what ADR-0023, ADR-0084 §7, ADR-0111 §1 and ADR-0113 §2 leave to 3.3.

## Context
- **iOS** (`HomeWidgetContent`, `HomeWidgetPresenter`, `HomeWidgetPresenterTests`, `HomeWidgetProvider`, `HomeWidget`,
  `ChildSelection`): the presenter turns `WeeklyHighlights?` and `showsPhoto` into plain values already in the user's
  language: the quest tile (header, title, skill, "Done this week" or nothing, link), the moment tile (header, emoji,
  title, day, a photo only when asked, link) and a one-line message with no family. Placeholder and sample are
  presenter members; links are URLs, the bare `dadsaga://` where there is no family data. The provider asks for the
  highlights with a 720 px photo only for the medium size, shows one entry per timeline until `validUntil` (an hour on
  a failed read) and is reloaded when the app leaves the screen. The child and "Show photo" are an intent's parameters:
  the child defaults to the first, the photo to on.
- **Android today** (read 2026-12-10):
  - **`:widget`** has a `build.gradle.kts` (`:application`, `:domain`, `:designsystem`, `:localization`) and no source.
  - **`GetWeeklyHighlightsUseCase`** (3.1a-i) is ported whole, thumbnail included; `PhotoStore.thumbnail` returns a JPEG,
    the stored file itself when it is no larger than asked.
  - **`AppLink`** is `Quest`, `Moment` or `Child`, each with a child id. `AppLink.of("dadsaga://")` is `null`; the filter
    on `MainActivity` lists the hosts `quest`, `moment` and `child`, which no bare URL matches; `RootViewModel.open` drops
    what `AppLink.of` refuses. `MainActivity.linkIntent` names the Activity and carries `CLEAR_TOP`, which closes an open
    camera as any link does (ADR-0113 §2), while the app's icon does not.
  - **`AppContainer.onLeftForeground()`** sets the notes again; `ReminderReceiver` runs on boot, a set clock, a changed
    zone and a changed system language, under `goAsync()`.
  - **The strings** the presenter needs are generated already: `quest_of_the_week`, `legendary_moment`, `done_this_week`,
    `adventures_coming_soon`, `moments_empty`, `open_dadsaga_to_start_the`, `cuddle_time`, `first_steps` and, for the
    page, `widget_name`, `widget_description`, `widget_settings`, `widget_child`, `widget_child_explainer`,
    `widget_show_photo`.
  - **The skill's name** is `SagaTexts.skill` in `:presentation`, which `ModuleRules` does not let `:widget` reach.
  - **No WorkManager** is in the app (ADR-0111 §2); the allow-list has no service and no `WAKE_LOCK`.
- **What Google documents** (read 2026-12-10; URLs in Verification status):
  - **Glance:** 1.2.0 is stable (2026-08-26); 1.3.0-alpha02 (2026-07-01) adds only snap scrolling and needs compileSdk 37
    and AGP 9.2. Its POM brings `work-runtime-ktx` and `work-runtime` 2.7.1 (runtime), `datastore*` 1.0.0,
    `core-remoteviews` 1.1.0 and the proto artifacts. The reference says it outright: `provideGlance` "is run in the
    background as a `CoroutineWorker`", on the main thread, "subject to the typical WorkManager time limit" until
    `provideContent` is called, and the composition then runs "for about 45 seconds". "`update` and `updateAll` do not
    restart `provideGlance` if it is already running": load the first data before `provideContent`, then observe the
    data in the composition.
  - **WorkManager:** 2.12.0 is stable (2026-09-23, minSdk 24). Its manifest (`androidx-main`): permissions
    `WAKE_LOCK`, `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`; `WorkManagerInitializer` in the
    start-up provider; `SystemJobService` (exported, `BIND_JOB_SERVICE`), `SystemForegroundService`,
    `ForceStopRunnable$BroadcastReceiver`, `RescheduleReceiver`, `DiagnosticsReceiver` (exported, `DUMP`). On-demand
    initialization (remove the initializer, the `Application` implements `Configuration.Provider`) starts it "only when
    needed". 2.12.0-alpha01 fixed a crash on a network-constraint callback "due to missing `ACCESS_NETWORK_STATE`".
  - **Glance's own manifest** (`androidx-main`): activities `ActionTrampolineActivity` and
    `InvisibleActionTrampolineActivity`, receivers `ActionCallbackBroadcastReceiver`, `UnmanagedSessionReceiver` and
    `MyPackageReplacedReceiver`, service `GlanceRemoteViewsService` (exported, `BIND_REMOTEVIEWS`); no permission.
  - **Widgets:** `reconfigurable|configuration_optional` (API 31) place a widget without its page and keep "Reconfigure";
    `updatePeriodMillis` is never below 30 minutes and 0 turns it off; a Responsive widget carries several layouts and
    "the system doesn't have to wake up the app every time it displays the widget in a different size"; on a Pixel 4 two
    cells are 130 dp wide in portrait and four 276 dp; generated previews are API 35 (`setWidgetPreviews`, about two
    calls an hour), `previewLayout` 31, and `GlanceAppWidgetManager.getAppWidgetId`'s note says not to use the platform
    id as one's own identifier: keep the choice in the Glance state.
  - **Memory:** a widget's bitmaps must stay within "`6 * width * height` bytes", with an `IllegalArgumentException`
    enforced from Android 17; decode before `provideContent`; never `partiallyUpdateAppWidget` for an image.
  - **`ACTION_APPLICATION_LOCALE_CHANGED`** reaches a manifest receiver only with `READ_APP_SPECIFIC_LOCALES`: not ours.
- **ADR-0006 holds in every sentence:** no XP on a tile, nothing "left", "missed" or counted; a quest not done says
  nothing; no moment says a calm line with no age and no expectation; the note is never in the content.

## Decision

### 1. The two pull requests
| | Adds | Changes |
|---|---|---|
| **3.3a** | `:widget`: `HomeWidgetContent.kt`, `HomeWidgetPresenter.kt`, `HomeWidgetPresenterTests`; `:localization`: `SkillName.kt`, `SkillNameTests` | `ModuleRules` (one arrow), `:localization`'s build file, `SagaTexts` (loses `skill`) and its callers; this ADR and its index row |
| **3.3b** | `:widget`: `HomeWidgetSource`, `WidgetChoice`, `WidgetDependencies`, `HomeGlanceWidget`, `HomeWidgetView`, the error layout; `:presentation`: the settings page's view model, state and view; `:app`: `HomeWidgetReceiver`, `WidgetSettingsActivity`, `WidgetAlarms`, `home_widget_info.xml` in `res/xml` and `res/xml-v36`, the debug build's `PinWidgetActivity` | `AppContainer`, `DadSagaApplication`, `ReminderReceiver`, the manifest, the allow-list, `libs.versions.toml`, the build files, `.claude/rules/android.md`, `data-safety.md` v19, both privacy pages |

3.3a touches no manifest, stored field, library or permission, so neither privacy page nor `data-safety.md` changes with it
(ADR-0083 §7). No Swift file changes in either pull request.

### 2. The content and the presenter (3.3a)
In `:widget`, package `app.dadsaga.widget`, as Swift has them but with the language left out:

| Type | Shape |
|---|---|
| `HomeWidgetContent` | sealed interface: `Tiles(childName: String?, quest: QuestTile, moment: MomentTile)` and `Message(text: LocalizedText)` |
| `HomeWidgetContent.QuestTile` | data class: `header`, `title: LocalizedText`, `skill: LocalizedText?`, `doneText: LocalizedText?`, `link: AppLink?` |
| `HomeWidgetContent.MomentTile` | data class: `header: LocalizedText`, `emoji: String`, `title: LocalizedText`, `date: LocalizedText?`, `photo: WidgetPhoto?`, `link: AppLink?` |
| `WidgetPhoto` | `class WidgetPhoto(val jpeg: ByteArray)`: `equals` and `hashCode` by the bytes, `toString` the size only |
| `HomeWidgetPresenter` | `class HomeWidgetPresenter(zone: () -> ZoneId = ZoneId::systemDefault)`, `fun content(highlights: WeeklyHighlights?, showsPhoto: Boolean): HomeWidgetContent`, `fun sample(today: LocalDate): HomeWidgetContent`, `PHOTO_MAX_PIXEL_SIZE = 720` |

- **Text is `LocalizedText`, resolved where it is drawn** (ADR-0096 §2), not plain strings. A widget's content outlives a
  change of language only until the next refresh, but the presenter then needs no `Context` and no language, its tests
  run on the JVM, and the content is drawn in whatever `resourcesInAppLanguage()` says when it is. The domain's el/en
  text is `LocalizedText.Bilingual(el, en)` (written inline, as `WeeklyReminderText` does; moving `bilingual()` out of
  `:presentation` is a later chore), Greek or else English as iOS chooses; the strings are `Strings.…`; `childName` and
  `emoji` are plain: they are the dad's text and a character.
- **The day** is `LocalizedText.Day(instant.atZone(zone()).toLocalDate())`, the zone read at each call (ADR-0087 §5): the
  same text home's moments use, which is iOS's `.abbreviated` date.
- **The link is an `AppLink`,** not a URL. The bare `dadsaga://` has no Kotlin twin (Context): a `linkIntent` for it would
  close an open camera, which the icon does not. "Opens the app as it is" is therefore the icon's own intent
  (`Intent.makeMainActivity`, as ADR-0111 §9 did before links), never a link: a tile's `link` is `null`, which only the
  sample's are, and the message has no link at all.
- **No placeholder.** The provider's `initialLayout` is a static layout with no text (`glance_default_loading_layout`).
  **The sample** is the picker's preview (§9), made-up and never the family's: Swift's, with the day passed in.
- **The photo** is `WidgetPhoto`, a class of its own for the one thing a data class gets wrong, `ByteArray` equality
  (ADR-0087 §5), so `MomentTile` keeps its generated `equals`. **720 px** is Swift's longest side, kept: about 2 MB
  decoded, far inside the memory limit (§7).
- **The skill's name** is in `:localization` as `skillName(skill: Skill): LocalizedText`, moved out of
  `SagaTexts.skill` (callers: `HomeContentMaker` twice, `HomeSheetMaker`, `WardrobeViewModel`, and `WardrobeViewModelTests`).
  That needs `:localization` to depend on `:domain`: `ModuleRules` gets the arrow, `:localization`'s build file the project
  dependency. A copy in `:widget` would be a second table of the four skills.
- **The empty moment's emoji** is U+2B50 U+FE0F, as Swift's.
- **No XP, no note** are fields: the content cannot carry them.

### 3. Tests of 3.3a (`.claude/rules/android.md`)
- **Ported, Given/When/Then:** `HomeWidgetPresenterTests`' nine: the suggested quest, the done quest, coming
  soon, no moment, a moment with a photo (and no note in `toString()`), photos switched off, no family, the name only with
  siblings, and the sample with no family data (the placeholder's half has no twin, §2). Swift's
  Greek and English assertions become equality of the `LocalizedText`s (`Strings.questOfTheWeek`,
  `Bilingual("Ώρα αγκαλιάς", "Cuddle time")`): the presenter no longer knows a language, and the resources' own wording
  is checked by `StringsReadBackTests` and the generator.
- **Kotlin only:** the day is the moment's in the zone given at the call, and a second call with another zone gives
  another day; `WidgetPhoto` equal by bytes, unequal by one byte; `SkillNameTests` (each skill is its own string).
- **Run:** `:widget:testDebugUnitTest`, `:localization:testDebugUnitTest`, `:presentation:testDebugUnitTest`,
  `:build-logic:test`, then the whole `check`. No device test: the resolver, the generator and `MainActivity` do not
  change.

### 4. Glance, and WorkManager with it (3.3b)
- **Artifacts:** `androidx.glance:glance-appwidget:1.2.0`, `api` in `:widget` (the receiver in `:app` extends its class),
  with `dadsaga.compose` on `:widget`. Not `glance-material3` (the look is the tokens), not the preview artifacts. Not
  1.3.0-alpha02: it adds nothing the widget uses.
- **WorkManager cannot be left out:** `provideGlance` runs as a `CoroutineWorker`. `androidx.work:work-runtime:2.12.0`
  is declared in `:app` (`libs.androidx.work.runtime`), which raises Glance's 2.7.1 and is what `Configuration.Provider`
  needs. `datastore-preferences` resolves to 1.3.0, our core's version, with no pin.
- **On-demand initialization:** `WorkManagerInitializer` is removed from the start-up provider and
  `DadSagaApplication` implements `Configuration.Provider` with the default configuration. WorkManager then starts only
  when a widget first updates: a dad with no widget runs none of it and gets no work database.
- **ADR-0111's argument, restated:** the reminder's timing and the manifest it would need were the reasons for
  `AlarmManager`; the first stands, the second is paid by Glance now, so the notes stay on alarms. The manifest cost is
  §10. Neither library brings `INTERNET` or a Google service (ADR-0084 §6 holds).

### 5. The widget (3.3b)
- **`HomeGlanceWidget : GlanceAppWidget`,** `sizeMode = SizeMode.Responsive(setOf(SMALL, MEDIUM))` with
  `SMALL = DpSize(110.dp, 110.dp)` and `MEDIUM = DpSize(250.dp, 110.dp)` (about two and four cells on a phone, in both
  orientations), and the same set as `previewSizeMode`. A composition at `LocalSize.current.width >= 250.dp` is iOS's
  medium (the quest on the left half, the moment on the right); otherwise the quest alone. Responsive, because both
  layouts travel to the launcher and a resize wakes no one; the generated-previews page says to prefer `Exact`, the
  build-UI page says Responsive "performs better": the docs disagree, so the resize is checked on the device (§11).
- **The provider** (`res/xml/home_widget_info.xml`): `targetCellWidth=2`, `targetCellHeight=2`, `minWidth` and
  `minHeight` 110 dp, `minResizeWidth` and `minResizeHeight` 110 dp, `resizeMode=horizontal|vertical`,
  `widgetCategory=home_screen`, `updatePeriodMillis=0` (§8),
  `initialLayout=@layout/glance_default_loading_layout`, `description=@string/widget_description`, `configure` and
  `widgetFeatures=reconfigurable|configuration_optional` (§6), `previewImage` and `previewLayout` absent (§9). The
  receiver's label is `@string/widget_name`.
- **Not on the lock screen** (ADR-0023, Deferred): `home_screen` alone doesn't keep it off, since from Android 16 a host may
  offer every widget there. `res/xml-v36/home_widget_info.xml` is the same provider with
  `widgetCategory=home_screen|not_keyguard`. The host is what respects it, so no text promises "never".
- **How it gets what it needs:** Glance makes the receiver by reflection, with no `Context`, and reads its
  `glanceAppWidget`. So there is one form, `HomeGlanceWidget(dependencies: (Context) -> WidgetDependencies)`, called only in
  `provideGlance`, `providePreview` and `onCompositionError`; `WidgetDependencies` is the source, the refresh flow, the intents and `onLoaded`
  (§8), and `:app` builds it from the container.
- **Look:** colours from `:designsystem`'s tokens as `ColorProvider(day, night)`, the container's corner
  `system_app_widget_background_radius`, our own padding (no content margins on Android); no accent or tint mode (Android
  has none). The moment tile with a photo is the photo, `ContentScale.Crop`, with a translucent band under the caption;
  without one, the tint, the emoji and the caption. Whole tile one `contentDescription` ("title, day").
- **Taps:** `actionStartActivity` with the intent `:app` gives for the tile's link, on each half in the medium size, on the
  whole quest tile in the small; the message tile, and a content with `link == null`, start the icon's intent, with
  `FLAG_ACTIVITY_NEW_TASK`. The widget never records (ADR-0006, ADR-0023). `:widget` does not know `MainActivity`: the intents come in from `:app` as
  `(Context, AppLink?) -> Intent`, which is `MainActivity.linkIntent(context, link.url)` or the icon's.

### 6. One child per widget: the configuration page (3.3b)
- **Placed with no question** (`configuration_optional`): the first child, the photo on, as iOS's `defaultResult` and
  `@Parameter(default: true)`. "Reconfigure" opens `WidgetSettingsActivity`.
- **Stored in the Glance state** (`PreferencesGlanceStateDefinition`, one file per widget, deleted by Glance when
  `onDelete` returns), as the platform's `getAppWidgetId` note asks: keys `child` (the id text, read by `uuidOrNull`)
  and `showsPhoto` (default true), as `WidgetChoice(childID: UUID?, showsPhoto: Boolean)`. It holds no name.
- **The page:** the view model, state and view are in `:presentation`, beside `AppLook` (ADR-0007); `:app` has only
  `WidgetSettingsActivity`. `:presentation` doesn't see `:widget`, and needs no port for it: the view model takes the stored
  child id and photo switch as plain values, reads the children through `GetProfileUseCase`, and gets a `save: suspend (UUID?, Boolean) -> Unit`. The Activity checks the id, reads `WidgetChoice` and passes a
  `save` that writes it. The page shows `widget_settings` as its title, `widget_child` with `widget_child_explainer` over one
  radio row per child (the family's names), `widget_show_photo` as a switch, and "Save"; no string is new. With no family
  yet, or a store that can't be read, it shows the widget's own line, `open_dadsaga_to_start_the`, and no Save. `save`
  writes the state, calls `update` for that widget and answers `RESULT_OK` with `EXTRA_APPWIDGET_ID`. Back changes nothing.
- **Which widget:** the id in the intent must be one of `AppWidgetManager.getAppWidgetIds(HomeWidgetReceiver)`:
  `getGlanceIdBy` accepts any number, and a Save for an unknown one would leave a state file nothing deletes. Any other id,
  or an extra that throws when read (ADR-0113 §3), answers `RESULT_CANCELED` and finishes.
- **Its own task:** `taskAffinity=""` and `excludeFromRecents`. Otherwise the launcher could start it as the root
  of DadSaga's task, and the `MainActivity` the icon then starts over it would close itself as a second one (ADR-0113).

| Case | What happens |
|---|---|
| Added | the first child, photo on; no page |
| Reconfigured | the page shows the stored choice, or the first child when that one is gone |
| The chosen child was removed, or start over, or a restore | `GetWeeklyHighlightsUseCase` falls back to the first child (ADR-0023); the stored id stays, so a restored child comes back |
| A widget is removed | its state goes with it; the last one cancels the alarms (`onDisabled`) |
| The phone is restored by device transfer | widget ids are new: the first child, photo on, unless Android copied the app's files and an old widget had the same id, whose choice it then takes; he changes it on the page |
| Two widgets | each has its choice |

### 7. Process, data and photos (3.3b)
- **The app's own process,** `GlanceAppWidget`, not `MultiProcessGlanceAppWidget`. The widget reads through the container
  (`GetWeeklyHighlightsUseCase` over the store the app opens) and writes nothing, so ADR-0068's one writer holds and there
  is no second connection. A process a widget starts builds the container lazily and does not call `startOnce()`: the
  orphan sweep stays the Activity's.
- **`HomeWidgetSource` (`:widget`)** is `HomeWidgetSource(getHighlights, presenter, now)` with
  `suspend fun load(choice: WidgetChoice): Loaded(content, retryAt: Instant?)`: the use case with `PHOTO_MAX_PIXEL_SIZE`
  when `showsPhoto`, then the presenter; a read that throws is the message of no family and `retryAt = now + 1 hour`
  (iOS's policy). The photo is asked for in both sizes: both layouts are bundled, a resize would otherwise have none.
- **The session rule.** `update` on a running session doesn't run `provideGlance` again; it only reloads the Glance state.
  So nothing that can change is captured there. `provideGlance` loads the first `Loaded` before `provideContent`, off the
  main thread it runs on. The composition then reads the choice with `currentState<Preferences>()` and collects
  `refreshes`, a process-wide `StateFlow<Long>` the container owns, and loads again when either changes: a Save made
  within a session shows at once, a photo turned off included. The refresh count is also a key where the text is resolved:
  after a change of language `load` returns equal `LocalizedText`s, which alone would recompose nothing.
- **The photo's bitmap** is decoded once per load, and a session loads once per refresh or choice though Glance composes both
  sizes (`SessionLoads`), in the load's step and off the main thread, never in the composition,
  with `ImageDecoder` as `PhotoImages.kt` does: `BitmapFactory` ignores EXIF rotation, and `thumbnail` returns a small
  stored file as it is. Only the medium layout draws it. At most 720 x 720 x 4 bytes, about 2 MB, against a cap of
  `6 x w x h` that is 5.5 MB even for a 720 x 1280 screen. A decode that fails is the tile without a photo.

### 8. When the widget refreshes (3.3b)
`AppContainer.refreshWidgets()` returns at once when `AppWidgetManager.getAppWidgetIds` is empty, before it touches Glance
(whose `getGlanceIds` writes a file even with no widget); otherwise it raises `refreshes` and calls `updateAll`.

**The load arms the alarms,** not `refreshWidgets()`: every load, whatever started it, calls `onLoaded`, which in `:app` is
`WidgetAlarms`. It sets the week's alarm for `WeeklyQuest.week(now, calendar).end`, which needs no read, and after a failed
read also the retry's, for `retryAt`. They have a request code each, so one widget's good read doesn't replace another's
retry. A widget placed after the dad left the app therefore has its alarm from its first load.

| When | By |
|---|---|
| The app leaves the foreground | `onLeftForeground()`, beside the reminder's run on the start scope (ADR-0111 §6, ADR-0023 §4) |
| The week changes (`validUntil`) | the week's alarm: one inexact `setAndAllowWhileIdle(RTC, …)`, an explicit broadcast to `ReminderReceiver` with its own action and request code, no permission (§2 of ADR-0111) |
| Boot, a set clock, a changed zone, a changed system language | `ReminderReceiver`'s four filters, its run now `rescheduleReminders` then `refreshWidgets()`; the alarms are gone after a boot, and the load sets the week's again |
| A widget added | Glance's `onUpdate` |
| A widget resized | nothing: both layouts are at the launcher |
| The app updated | the platform's own `APPWIDGET_UPDATE`, checked by hand (§11); Glance's `MyPackageReplacedReceiver` redraws nothing |
| The page saves | the page |
| A read failed | the message, and the retry's alarm in an hour |

- **Nothing shown depends on the day:** the quest is the week's, a moment's day is fixed. There is no midnight refresh.
- **A change of the app's own language** reaches the widget when the dad next leaves the app, as the notes do
  (ADR-0111 §6), and before that by `ACTION_LOCALE_CHANGED`, which Android sends the app on a per-app change too, also when
  it is made in the phone's settings with the app dead.
- **A force stop** clears the alarms until the next launch, like the notes'.
- `ReminderReceiver` keeps its name, its allow-list line changes its comment.

### 9. The picker's preview (3.3b)
- **Generated, from API 35:** `providePreview` composes `HomeWidgetPresenter.sample(today)`, which 3.3a built (§2).
  `AppContainer.startOnce()` publishes it with `GlanceAppWidgetManager.setWidgetPreviews`, once per process and only on API
  35 and above, ignoring a rate-limited answer. It doesn't ask whether one is published already: publishing again is how a
  change of language reaches the picker, at the next process, with nothing stored.
- **API 33 and 34 show the launcher's own tile** (icon, `widget_name`, `widget_description`): a static `previewLayout`
  would be a second copy of the look in hand-written colours, against ADR-0086, and a `previewImage` a picture that is
  never in Greek (the owner's answer 3).

### 10. The manifest, the allow-list and privacy (3.3b)
`:app:checkMergedManifest` reads the release build. The first step of 3.3b adds the libraries and runs it: the lines it
prints are the truth; what follows is what it printed.

`:app`'s manifest adds the receiver `.HomeWidgetReceiver` (not exported; `APPWIDGET_UPDATE`; the provider meta-data), the
activity `.WidgetSettingsActivity` (`APPWIDGET_CONFIGURE`; §6's task attributes; `exported=false`: the launcher opens it
through Android, as the app), and these
removals, each with the reason beside it:
- `androidx.work.WorkManagerInitializer` meta-data (on-demand start, §4);
- `androidx.work.impl.diagnostics.DiagnosticsReceiver` (exported, `DUMP`: for `adb` diagnostics only);
- `androidx.room.MultiInstanceInvalidationService`: WorkManager 2.12.0 brings Room 2.7.0, whose class is not the
  `androidx.room3` one the manifest removes already (ADR-0088 §9);
- `androidx.glance.appwidget.GlanceRemoteViewsService` (exported) and
  `androidx.core.widget.RemoteViewsCompatService`, for lazy lists the widget has none of;
- `ACCESS_NETWORK_STATE` (WorkManager's network trackers start only for a
  network constraint, which Glance's work does not have).

The allow-list's new lines (their reasons are in the file):
```
receiver app.dadsaga.HomeWidgetReceiver exported=false          # draws the home-screen widget; Android sends it the widget's updates
activity app.dadsaga.WidgetSettingsActivity exported=false      # the widget's page: which child, and the photo
permission android.permission.WAKE_LOCK                         # WorkManager, which runs Glance's updates
permission android.permission.FOREGROUND_SERVICE                # WorkManager's, never used by the widget
service androidx.work.impl.background.systemjob.SystemJobService exported=true      # only the system can bind it
service androidx.work.impl.foreground.SystemForegroundService exported=false
receiver androidx.work.impl.utils.ForceStopRunnable$BroadcastReceiver exported=false
receiver androidx.work.impl.background.systemalarm.RescheduleReceiver exported=false
activity androidx.glance.appwidget.action.ActionTrampolineActivity exported=false
activity androidx.glance.appwidget.action.InvisibleActionTrampolineActivity exported=false
receiver androidx.glance.appwidget.action.ActionCallbackBroadcastReceiver exported=false
receiver androidx.glance.appwidget.UnmanagedSessionReceiver exported=false
receiver androidx.glance.appwidget.MyPackageReplacedReceiver exported=false
```
`RECEIVE_BOOT_COMPLETED` is listed already. The comment of `ReminderReceiver`'s line also names the widget.

**Privacy (ADR-0083 §7):** `docs/play/data-safety.md` version 19:
- the Permissions, Components and Libraries rows (Glance 1.2.0, WorkManager 2.12.0 and its Room 2.7.0) gain what is above,
  saying it runs the home-screen widget;
- the Stored row gains Glance's files (the per-widget state, with the child's id and the photo switch and no name; its list
  of widgets; its per-widget layout file; their folders read on the device) and WorkManager's database. They exist only
  once a widget was placed and are out of cloud backup with the rest;
- **what the launcher receives:** a placed widget hands the child's name (with siblings), the quest, the moment and its
  photo to Android's widget service and to the home-screen app, which may be another company's. Play counts a transfer to
  another app on the phone as sharing, except where the user starts it and expects it. The dad places the widget himself,
  so the answers stay "No data collected, none shared", and version 19 records that reasoning.

**Both privacy pages**, Android section: what the widget shows, to whoever can see the home screen; that the phone's
home-screen app draws it and so receives it; what is stored for it; that DadSaga sends nothing over the network; that the
photo can be turned off.

### 11. Tests and checks of 3.3b
- **JVM:** `HomeWidgetSourceTests` over `:application`'s fixtures (the chosen child, the fallback, no photo asked for
  when the switch is off, a failed read is the message with `retryAt`); `WidgetChoiceTests` (absent keys are the defaults,
  a bad id text is `null`); in `:presentation`, the page's view model (the stored choice, the first child when that one is
  gone, no family, a failed read, Save).
- **Instrumented, by hand on `spike36`** (`check` compiles them; `.claude/rules/android.md` gains "a pull request that
  changes `:widget`'s views runs `:widget:connectedDebugAndroidTest`, and one that changes `WidgetAlarms`
  `:app:connectedDebugAndroidTest`"): `HomeGlanceWidgetDeviceTests`
  composes each content in each size and in both languages with `compose()`, inflates the `RemoteViews`, and finds the
  texts, the one image in the medium size only, and none in the small; in `:app`, `WidgetAlarmsDeviceTests` (each broadcast's
  `PendingIntent` is found with `FLAG_NO_CREATE`, `dumpsys alarm` lists it once, cancelling removes it).
- **`ui-check-android`:** a debug-only `PinWidgetActivity`, with no screen, asks for the launcher's dialog
  (`requestPinAppWidget`), so it can be driven; drawn: small and medium, with a photo, without, the message, two children (the
  name), Greek, dark, font 2.0, a resize from small to medium and back, "Reconfigure" and the page.
- **By hand on `spike36`, then the owner's phone:** the quest flips to done and back after an Undo; another child, and the
  photo turned off, saved within 45 seconds of leaving the app; a widget placed after leaving the app, then the week
  changes; an app update; a week change by
  `adb shell cmd alarm` and the device's clock; a reboot (the platform's own update after unlock, the alarm re-armed by
  `BOOT_COMPLETED`); a per-app language change (`adb shell cmd locale set-app-locales`): does the widget follow; a tap on
  each half opens the right sheet, also with the camera open (the quest's closes it, the message's does not); the work database's absence before the first widget.

## Risks
- **Swift 6 strict concurrency, SwiftData migrations, iOS 26 API availability:** not touched. No Swift file, schema or
  Apple API changes in either pull request.
- **Kotlin concurrency (3.3b):** `provideGlance` is on the main thread (hence `withContext`); the container's `refreshes`
  is one flow per process; `refreshWidgets()` runs on the start scope, and a run that has its turn finishes (ADR-0087 §4);
  the receiver's `goAsync()` run is bounded as ADR-0111 §6 has it; `HomeGlanceWidget`'s own receiver never calls `goAsync`.
- **Glance 1.2.0 against our toolchain (3.3b):** it is built with Kotlin 2.0.21 and Compose 1.7; ours are Kotlin 2.4.21,
  Compose 1.13 and AGP 9.5.3. 3.3b's first step proved that they work together (Verification status).
- **The session rule (§7):** a widget that read once in `provideGlance` would show a quest as not done after a recording
  made within 45 seconds of an earlier update. `HomeWidgetSourceTests` and the hand check "done and back" guard it.
- **Memory (§7):** the cap's width and height are the screen's per Google's Android skills repository, not a reference
  page; the photo is small enough not to depend on it. Android 17 enforces it with an exception: a widget that fails to
  draw would show the platform's error layout, so `onCompositionError`, which runs after the
  composition has failed, puts up a small hand-written `RemoteViews` layout with the message.
- **The page (§6)** isn't exported, so only the launcher's request through Android opens it. It still checks the id.
- **Alarms** are inexact: a new week may show an hour late on a phone under battery saver, as the notes may.
- **API availability:** `setWidgetPreviews` 35 (guarded), `reconfigurable` 31, `targetCellWidth` 31, generated
  `providePreview` Glance 1.2.0; all else inside minSdk 33.
- **ADR-0006:** §2 and the Context.

## Rejected
- **Plain strings in the content:** the presenter would need a language, and its tests a `Context`.
- **A Kotlin twin of the bare `dadsaga://`, or `linkIntent` for it:** §2.
- **A placeholder:** no caller (ADR-0087, Rejected, "Every Swift member in each port now").
- **A skill table in `:widget`,** or `:widget` depending on `:presentation`: §2.
- **Two providers, small and medium,** as iOS's two families: two receivers and two picker entries, for one widget the
  dad resizes.
- **`updatePeriodMillis` or WorkManager periodic work for the week's change:** a wake every 30 minutes or more to be
  right once a week; one alarm is exact enough and already how the notes work.
- **A midnight refresh:** nothing depends on the day.
- **`MultiProcessGlanceAppWidget`, or a second Room connection:** ADR-0068.
- **The choice in our own DataStore keyed by the platform widget id:** the platform says not to use the id, and Glance
  already deletes its state.
- **A static `previewLayout` or `previewImage`:** §9.
- **A one-time work request for the refresh from the app:** `update` is Glance's way in.
- **Listening for `ACTION_APPLICATION_LOCALE_CHANGED`:** it needs `READ_APP_SPECIFIC_LOCALES`.
- **Moving `bilingual()` to `:localization` now:** ten files of imports for a one-line constructor.

## Deferred
- A lock-screen widget, a large size and an "I did it" button in the widget (ADR-0023, Deferred).
- `bilingual()` in `:localization`.

## The owner's answers (2026-12-10)
1. **WorkManager is accepted as Glance's library,** with the manifest lines and permissions it brings, though ADR-0111
   rejected it for the reminder on those grounds. `ACCESS_NETWORK_STATE` was to be kept only if the widget needed it: it
   doesn't (§10). The alternative was a widget of `RemoteViews` built by hand.
2. **The widget is placed at 2 x 2, with the quest,** and stretched to 4 x 2, which also shows the moment.
3. **No preview in the widget picker on Android 13 and 14:** icon, name and description only (§9).

## Verification status
Read on 2026-12-10 (no Apple API is relied on):
- **Glance:** the release notes, https://developer.android.com/jetpack/androidx/releases/glance (1.2.0 stable
  2026-08-26; `providePreview` since 1.2.0-alpha01; WorkManager sessions since 1.0.0-beta01); the POM
  `https://dl.google.com/android/maven2/androidx/glance/glance-appwidget/1.2.0/glance-appwidget-1.2.0.pom`; the
  references `GlanceAppWidget`, `GlanceAppWidgetReceiver`, `GlanceAppWidgetManager`, `PreferencesGlanceStateDefinition`
  under https://developer.android.com/reference/kotlin/androidx/glance/; the guides
  https://developer.android.com/develop/ui/compose/glance/create-app-widget, `.../glance-app-widget`, `.../build-ui`,
  `.../configuration`, `.../generated-previews`; the sources
  https://android.googlesource.com/platform/frameworks/support/+/refs/heads/androidx-main/glance/glance-appwidget/src/main/AndroidManifest.xml
  and `.../work/work-runtime/src/main/AndroidManifest.xml`.
- **WorkManager:** https://developer.android.com/jetpack/androidx/releases/work (2.12.0, 2026-09-23);
  https://developer.android.com/develop/background-work/background-tasks/persistent/configuration/custom-configuration.
- **The lock screen:** https://android-developers.googleblog.com/2025/03/widgets-on-lock-screen-faq.html and the
  `AppWidgetProviderInfo` reference (`WIDGET_CATEGORY_NOT_KEYGUARD`, API 36).
- **Widgets:** https://developer.android.com/develop/ui/views/appwidgets/advanced, `.../layouts`, `.../previews`,
  `.../configuration`; https://developer.android.com/reference/android/content/Intent
  (`ACTION_APPLICATION_LOCALE_CHANGED`); the bitmap cap's width and height, from
  https://github.com/android/skills (`glance-appwidget-updates-and-memory`).
- **The code:** the Swift and Kotlin files named in the Context, and ADR-0006, 0023, 0084, 0087, 0105, 0111, 0113.

**Found in 3.3b (2026-12-10),** on `spike36` (Android 16, Pixel launcher):
- Glance 1.2.0 compiles and draws with Kotlin 2.4.21, Compose 1.13 and AGP 9.5.3. `datastore-preferences` resolves to
  1.3.0 by itself. WorkManager's Room 2.7.0 runs beside Room 3 on `androidx.sqlite` 2.7.1. The release build, with R8, draws,
  refreshes and opens its links.
- The manifest is §10's, with one library entry more, removed: `androidx.core.widget.RemoteViewsCompatService`. The
  widget runs without `ACCESS_NETWORK_STATE`, and the launcher opens the page with `exported=false`.
- Glance's files are in `files/datastore`: `appWidget-<id>.preferences_pb` (the choice), `appWidgetLayout-<id>` and
  `GlanceAppWidgetManager-app.dadsaga.preferences_pb`. WorkManager's database is `no_backup/androidx.work.workdb`. None
  exists before the first widget.
- `ACTION_LOCALE_CHANGED` reaches the receiver on a per-app change, with the app dead too: the widget follows at once.
- The week's alarm changed the quest with the app dead, a minute after the week's end. An app update and a restart keep
  the widget, and the alarm is set again.
- `SizeMode.Responsive`: a resize shows the other layout with no update.
- The launcher's `TextView` cuts the tonos of a line that starts with «Έ»: such a text gets a thin space before it
  (`withRoomForItsTonos`).

On the owner's A32 (Android 13, Samsung's launcher): placing at 2 x 2, a resize to 4 x 2 and back, a tap on each half, the page
from the widget's menu and a saved child, and a per-app language change with the app dead all work.

**Not verified:**
- The cap's width and height: Glance's page gives the formula and not its terms.
- Android 14 and 15, and launchers other than Pixel's (Android 16) and Samsung's (Android 13).
- On Samsung's launcher: the week's end, a restart and a moment with a photo.

## Consequences
- **3.3a** gives the widget its tested content and its words, ready for the views; the build rule gains one arrow.
- **A dad on Android** gets iOS's widget: the quest of the week, the latest moment with its photo if he wants it, one
  child per widget, never a count or a chase, and a tap that opens the right sheet and records nothing.
- **The app gains WorkManager and Glance (3.3b),** their manifest lines, a small stored state per widget and a work database
  that exists only once a widget has been placed; all in the allow-list, `data-safety.md` and both privacy pages. It
  gains no network.
- **The reminder is unchanged:** `AlarmManager`, one receiver, the same permissions.
