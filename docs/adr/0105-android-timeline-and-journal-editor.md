# ADR-0105: Android's timeline and journal editor: the tab's history by month with a child filter, an entry opening to edit its note and photos (a first on its own page, as from home), deleting after a question, the journal's loading, the unsaved-changes sheet and a first's page made shared with home; in two pull requests

**Status:** Accepted (2026-12-07; proposed 2026-12-07). The architect drafted it for Android PR 2.7 (`android-plan.md` §5, Phase 2:
"Presentation | timeline and the journal editor | M–L"), on `feature/android-timeline`. It is parity with iOS's
timeline as ADR-0017, ADR-0021 §4, ADR-0022 §4, ADR-0042 §4–§5, ADR-0055 §3 and ADR-0104 §2 leave it, minus what
Android doesn't have yet (§8). The two-pull-request split (§1) and the refactor of home's code (§4) are the
architect's choice; the owner decides both.

Changed by ADR-0123 (§9: "Make a film", left to 4.4b by this ADR's §8, is a button with the timeline's title, shown
while it shows an entry) and ADR-0129 (the timeline reads its children with its entries: `TimelineUseCases` has no
`getProfile`).

It replaces the Timeline placeholder, and changes:
- **ADR-0096:**
  - §5: the Timeline tab draws `TimelineRoute`, not `TabPlaceholder`; `RootRoute` takes a third factory.
    `TabPlaceholder` stays for Map (2.8) and Settings (2.9a).
  - §2: `LocalizedText` gains `MonthYear` (§6).
- **ADR-0098:**
  - §2: the tabs' session holds the timeline's view model beside home's; the container passes it
    `root.shows(TIMELINE)`.
  - Deferred: "the tabs' view models have a home of their own, which 2.7 and 2.9a join" is decided for 2.7.
- **ADR-0099 §5:** the sheet host's veto (the state that refuses Hidden while saving or with unsaved work, and asks)
  moves out of `HomeSheets.kt` into a shared `GuardedSheet` (§4). Home keeps its behaviour.
- **ADR-0100 §14:** the 2.7 row is decided: the timeline's deletions are on another tab, so they never meet home's
  Undo bar, which ends when Adventure is left (§7).
- **ADR-0103:**
  - §9: the journal's loading (`photosPicked`, `takePhoto`, the camera's two reports, `makeCover`, `removePhoto` and the
    epoch, the mutex and the job that go with them) moves from `HomeViewModel` into a shared `JournalWork`, which the
    timeline's view model uses too (§4).
  - §10: the question's dialog and the sheet's state become shared (§4). `UnsavedWork` still waits for 3.2.
  - §12: the viewer is also opened from a timeline row.
  - Deferred: "the timeline's note sheet reuses `JournalDraft`, the photos field and the viewer in 2.7" is decided.
- **ADR-0104 §8:** a first's page view (`MomentPageView`) and its `MomentPage` and `MomentEntry` move from `home` to
  `shared`, and `HomeMomentMaker.details` becomes `MomentPageMaker.recorded`, so the timeline opens the same page.
  What the page does is unchanged.

## Context
- **What exists on Android:**
  - `:application` has `GetTimelineUseCase`, `UpdateJournalUseCase`, `UpdateMomentUseCase`, `DeleteEventUseCase`,
    `GetPhotoUseCase`, `GetProfileUseCase` and `LoadPhotosUseCase`. Nothing in `:domain`, `:application` or `:data`
    changes.
  - `RootViewModel.tabsSession()` and `shows(tab)` exist (ADR-0098 §2) and nothing yet asks for `shows(TIMELINE)`.
  - `:presentation/shared` has the journal's pieces ADR-0103 §9 wrote "for the timeline's note sheet in 2.7":
    `JournalDraft`, `PhotoDrafts`, `JournalActions`, `JournalNoteField`, `JournalPhotosField`, `PhotoThumbnail`,
    `PhotoViewer`, `DateRow`, `EntryDateDraft` and `MomentDeletionPrompt`.
- **What does not exist, though ADR-0103 expected it:** the code that runs those pieces (loading a pick, the camera's
  turns, the epoch that keeps a late load out of a newer sheet, the sheet's veto, the question's dialog, a first's page
  view) is private to home: `HomeViewModel` (about 120 lines and three fields), `HomeSheets.kt` and
  `MomentPageView.kt`. "Reuse, add no new ones" can't be done without moving them.
- **iOS's timeline** (`TimelineViewModel`, `TimelineView`, `JournalEditorSheet`):
  - It loads again each time its tab appears (`.task`), for everyone or one child. A load that fails keeps what it
    showed; a read after a change that fails shows "The timeline failed to load." and not the old entries, which would
    open an editor that could save old words over new ones.
  - Entries are grouped by month, newest first, under a chronology line: each month is a node, each entry a dot with its
    icon and a card. The filter is a segmented picker with "All" and each child, shown only with several children.
  - A row's tap opens the entry's note and photos (a quest or boss) or the first's own page (ADR-0104 §2). A long
    press offers "Note and photos" and "Delete"; VoiceOver gets "Show photos" and "Delete". The row's photo is a
    button of its own that opens the viewer.
  - Delete always asks first, saying what goes with the entry (ADR-0021 §4, ADR-0055 §7). A first's page also has
    Delete. There is no Undo after a deletion from the timeline (ADR-0021 §3: only after recording).
  - Its load has no generation number (ROADMAP's list of small known issues).
- **The tests to port** are `TimelineViewModelTests` (with `+Firsts` and `+Loading`): 30 tests.

## Decision

### 1. Two pull requests: the model, then the screens
As 2.6a, 2.6c and 2.6d were. Each is shippable and reviewed alone.

| PR | What | Size |
|---|---|---|
| **2.7-i**, the model | `LocalizedText.MonthYear`; the shared pieces made shared (§4); `timeline/` view model, view state, actions and maker; the container's factory; the ported tests; this ADR | ~2,000 |
| **2.7-ii**, the screens | `GuardedSheet`, `MomentPageView` made shared; the list, its rows, the editors, the question and the failure alert; `RootRoute`'s third factory and the tab; the debug sample family; the device tests; `data-safety.md` and both privacy pages (their sentence on the timeline); ROADMAP | ~2,500 |

Why two: the first has the risky part (moving home's tested code out from under it) and nothing to see, the second
has the screens and the emulator. A single PR would put both reviews, two device-test runs and a refactor of home in
one diff.

### 2. Where the code goes (ADR-0007)

| Layer | Changes |
|---|---|
| Domain | nothing |
| Application | nothing: every use case exists, with its tests and goldens |
| Data | nothing |
| Presentation | `timeline/` (§3, §5); `shared/` (§4); `LocalizedText.MonthYear` in `:localization` (§6) |
| App | `AppContainer.timelineViewModelFactory(shown)`; `MainActivity` passes it to `RootRoute` (2.7-ii); `deleteEvent` becomes a getter beside `updateMoment` |

### 3. The view model
`TimelineViewModel(useCases: TimelineUseCases, shown: Flow<Boolean>, now, zone, scope) : ViewModel(scope),
TimelineActions`, iOS's presenter, in the root's tabs session. It imports neither Compose nor `android.*`.
- **`TimelineUseCases`** (a plain class, as `HomeUseCases`): `getProfile`, `getTimeline`, `getPhoto`, `deleteEvent`,
  `updateJournal`, `updateMoment`, `loadPhotos`.
- **`shown`** is `root.shows(TIMELINE)`: `true` is iOS's `onAppear` (a read each time the tab appears, never after a
  recreation); `false` does nothing. There is no read on coming back from the background: iOS has none, and nothing
  else writes the saga.
- **`TimelineViewState`:** `Loading`; `Loaded(content, editor, deletion, alert, isSaving)`; `Failed(message, retry)`.
  - `TimelineContent(filters, selectedFilter, sections)`; `TimelineSection(id "2026-11", title MonthYear, items)`;
    `TimelineItem(id, kind QUEST | BOSS | MOMENT, title, subtitle, symbol: CardSymbol?, photoIDs, photoCount)`. All text
    is `LocalizedText`; the fixed labels ("Timeline", "No memories yet", "All") are read where drawn.
  - The subtitle is `Joined([child, DayMonth(day), note or badge], " · ")`: the child's name only with several
    children and the filter on "All"; a boss's detail is its badge, then " · " and the note.
  - Symbols are home's `CardSymbol`: the quest's skill, `BOSS`, and `null` for a first, drawn as a star.
  - **No XP, no count and no streak anywhere** (ADR-0006, ADR-0055 §7).
- **Reading** (iOS's `load`, `onAppear`, `loadAfterChange`):
  - A read that fails keeps a timeline that loaded; before the first load it is `Failed`. After a save or a delete, a
    read that fails is `Failed` always, so no old entry can open an editor.
  - A filter on a child no longer in the profile goes back to "All".
  - **A generation number,** as home's (ADR-0098 §3): each read takes one and only the latest may change the screen.
    iOS has none, a known small issue; Android doesn't port it. A save's own read is joined before its editor closes.
- **Actions** (`TimelineActions : MomentPageActions`, so the screen's device tests pass a recorder): `retry`,
  `select(filter)`, `edit(id)`, `dismissEditor`, `discardChanges`, `keepEditing`, `saveJournal`, `requestDeletion(id)`,
  `cancelDeletion`, `confirmDeletion(id)`, `dismissAlert`, plus `JournalActions` and a first's `setMomentDay`,
  `saveMoment` and `deleteMoment`.
- **Editing:** `edit(id)` opens `TimelineEditor(page, journal, error, isAskingToDiscard)`:
  - `page` is `Journal(entryID, title)` for a quest or a boss, or `Moment(details)` (`MomentDetails`: the page and its date), the first's own page
    (`MomentPageMaker.recorded`, ADR-0104 §2): dated as recorded, its range from the earlier of its earliest day and its
    own, its photos dating it only while it has none.
  - `journal` is `JournalDraft.saved(note, photoIDs)`, so nothing is unsaved until the dad changes it.
  - Save is `UpdateJournalUseCase(eventID, note, photos.entryPhotos())` or `UpdateMomentUseCase(momentID, date, note,
    photos, now)`; it waits while a photo is on its way (`JournalDraft.canRecord`).
  - **One write path** (iOS's `perform`): nothing while a write is under way; then the timeline reads again and the
    editor closes once it shows what was written. A failure keeps the editor and its draft whole and says "Couldn't save. Please try again." (or
    "Couldn't delete." for a first's Delete) in it.
  - A boss or a quest's own entry only: another parent's entry (`NotYourEntry`) can't arise until co-op (§8).
- **Deleting** (iOS's `requestDeletion`, `confirmDeletion`): "Delete from the timeline?" with what goes with the entry
  and that his title stays (§5). A failure, with no editor open, is an alert, "Couldn't delete. Please try again.",
  with "OK". A deletion keeps the title he holds (`DeleteEventUseCase`, ADR-0055 §3). There is no Undo.

### 4. What home's code becomes: shared, not copied
"Subtract before you add": the timeline needs what home's sheets already do, so it moves.
- **`shared/JournalWork`:** the photo loading of `HomeViewModel` with its `orNull`, epoch, mutex and job: `noteChanged`,
  `photosPicked`, `takePhoto`, `cameraLaunched`, `cameraClosed`, `makeCover`, `removePhoto` and `end()`. It takes the
  scope, `LoadPhotosUseCase` and a small host (the draft now, whether it may change, whether a pick may read taken
  dates, and `update`). Behaviour, including ADR-0103 D6 and D7, is unchanged: the camera's two reports count while a
  save runs, every edit is ignored while one does, a late load never reaches a newer sheet. Home and the timeline each
  forward `JournalActions` to one.
- **`shared/MomentPageActions : JournalActions`** (`setMomentDay`, `saveMoment`, `deleteMoment`), which `HomeActions`
  extends in place of declaring them.
- **`shared/MomentPageView`, `MomentPage`, `MomentEntry`, `MomentPageMaker`** (from `home/MomentPageView.kt`,
  `HomeViewState.kt` and `HomeMomentMaker.kt`): the view takes the page, its date draft, the journal, the error and the
  saving flag, not a `HomeSheet`. `MomentStep.Details` stays in `home` and wraps them.
- **`shared/GuardedSheet`** (from `HomeSheets.kt`): the modal sheet whose state refuses Hidden while saving or with
  unsaved work and asks, the back handlers, the viewer's slot and the question's dialog (`DiscardChangesDialog`, with
  Save only where the editor offers it). The `@ExperimentalMaterial3Api` opt-in moves with it, still in one file.
- **`shared/EntryDeletionPrompt`** (from `MomentDeletionPrompt`): `of(hasPhotos, hasNote, isBoss)`; a boss adds "Its badge
  will be removed. Your title and what you got stay." in place of "Your title and what you got stay."
- **`EntryDateDraft.hasMoved(photos)`:** the sheet's and the editor's "date differs from the one it opened at".
- 2.7-i moves the model's parts (`JournalWork`, `MomentPageActions`, `EntryDeletionPrompt`, the page types and maker);
  2.7-ii the composables (`GuardedSheet`, `MomentPageView`, the top row). Home's JVM and device tests pass unchanged
  but for imports.

### 5. The screens (2.7-ii)
- **`TimelineRoute`** (view model, collected with the lifecycle) and **`TimelineScreen`** (state, photo loader, actions):
  - Loading: a centred progress ring. Failed: `ContentUnavailable` with the warning symbol, "The timeline failed to
    load." and "Try again", as home's.
  - Loaded: one `LazyColumn`, at most `ReadableWidth` wide and centred, on the background ground, keyed by month and
    entry. The large title "Timeline" is its first item, a heading; the segmented filter follows (Material's
    `SingleChoiceSegmentedButtonRow`, as home's child picker) when there are filters; then, for each month, a node and
    its rows. No sticky headers: iOS has none.
  - Empty (no sections): `ContentUnavailableContent`, "No memories yet" and "Everything you do with your kids will
    gather here."
- **The chronology line:** a 2 dp line in secondary text at 0.3 behind a rail as wide as the icon circle (36 dp at the
  default size, growing with the subheadline's text, as iOS's `@ScaledMetric`). It starts at the first month's node
  and ends at the last row; it is decoration, hidden from TalkBack. Each month node is a heading.
- **A row** is a card: the kind's tint (accent for a quest, boss, legendary), the icon in a circle, `CardTitle`, the
  subtitle, and a `PhotoThumbnail` when it has photos. It is one TalkBack button that opens the editor, with the photo
  count as its state and the actions "Show photos" (with photos), "Note and photos" and "Delete". A long press opens a
  menu of the last two (`combinedClickable` and a `DropdownMenu`). A tap on the thumbnail opens the viewer, as
  `MomentCard`'s does, a tap gesture and no node of its own.
- **The editor** is a `GuardedSheet`:
  - a quest or boss: Close at the start, the entry's title as a heading, the note and the photos field open (no fold:
    iOS's editor has none), "Couldn't save" and a Save button, a progress ring while it saves;
  - a first: Close and its title, then `MomentPageView` exactly as home's recorded page, Delete and its question
    included.
- **The question** "Discard the changes you just made?" offers Discard, **Save** (the entry is recorded already, so saving
  doesn't record: ADR-0050 §2) and Keep editing, on Close, Back, the scrim and a swipe (ADR-0103 §10). It never records
  anything, so ADR-0006 rule 1 is kept.
- **Deleting a row's entry:** a Material `AlertDialog` titled "Delete from the timeline?", the message of §3, "Delete"
  in the error colour and "Cancel".
- **Photos:** the list has one viewer for the rows, the editor its own (ADR-0103 §12); the rows' thumbnails decode off
  the main thread at the size drawn.
- **Wide windows:** the rail beside it, the list's column centred at the readable width.
- **The root** (`RootScreen.kt`, `RootRoute`): `RootTab.TIMELINE -> Timeline(viewModel, timelineFactory)`, as `Home`:
  the view model from the tabs session, nothing drawn without one. `Placeholders.kt`'s comment says Map and Settings.

### 6. `LocalizedText.MonthYear`
iOS titles a month "LLLL y" with its first letter in capitals, the stand-alone form ("Νοέμβριος 2026", not the
"Νοεμβρίου" inside a date). `MonthYear(month: YearMonth)` resolves with `DateTimeFormatter.ofPattern("LLLL y",
locale)`, 'L' being the stand-alone month, and capitalises the first letter in the language shown. ICU's `YEAR_MONTH`
("yMMMM") is the format form and is not used. The view model chooses the month in the phone's zone; the text is made where
it is drawn, as `DayMonth` is. The resolver's change runs `StringsReadBackTests` on the device (§9).

### 7. Home, the bar and other tabs
- **Undo:** home's bar ends when Adventure is left (ADR-0100 §2), so a deletion on the timeline never meets it.
- **Reads:** home reads again when Adventure shows, the timeline when it shows. Neither holds a stale entry across a
  switch. Nothing is written by both: a write is under way on one screen at a time.
- **Titles:** a deletion from the timeline keeps the title and its gear (ADR-0055 §3), through the use case.

### 8. What is left out, and the step that brings it
| iOS has | Android | When |
|---|---|---|
| "Make a film" in the toolbar and its sheet (ADR-0036) | no button; `filmTitle`, `filmRequest` and the film's sheet aren't built | 4.4b (the film's use cases 4.1b, the renderer 4.4a) |
| The entry above the fold, `TimelinePreview`, the fold's panes in the list and the editor (ADR-0043) | one column on every window | after Android 1.0 ("fold postures") |
| `isOpeningLink`, `linkWillOpen(editorHoldsChanges:)`, `UnsavedWork` and its scope `timelineEditor` (ADR-0050 §4) | the editor is modal and nothing outside can hide it; a link waiting comes with the first link | 3.2 |
| The widget's links into the timeline | none | 3.3 |
| The map (ADR-0061) | not part of the timeline | 2.8 |
| Rebuilding the tabs after an import or start over (`sagaGeneration`) | the timeline reads when it next shows; the tabs' session ends in 2.9b | 2.9b |
| Another parent's entries as read-only or `NotYourEntry` | one parent: none arises | iCloud and co-op, iOS only, after Android 1.0 |
- The tests of iOS's link behaviour (`linkClosesOnlyAClearEditor`, `linkClosesTheDeleteQuestion`,
  `linkClosesOnlyAClearFirstsPage`, `linkClosesTheFailureAlert`, `stayingEditorKeepsItsError`) and of the film
  (`noFilmForAnEmptyTimeline`, `filmOfTheFilteredChild`, `noFilmForAnEmptyFilter`) are ported with those steps.
- `tabTitles` is the root's, already Kotlin's (`OnboardingAndHomeTests`).

### 9. Strings, privacy and checks
- **Strings:** every string exists in the shared catalogs and in `names.json`, so none is added: `timeline`, `all`,
  `no_memories_yet`, `timeline_empty`, `the_timeline_failed_to_load`, `try_again`, `note_and_photos`, `delete`,
  `cancel`, `ok`, `save`, `close`, `delete_from_timeline_question`, the three `delete_entry_…_warning`s,
  `badge_removed_warning`, `title_kept_note`, `delete_failed`, `save_failed`, `show_photos`, `photos_count`, the
  journal's and the viewer's from ADR-0103 §13 and a first's page's from ADR-0104. `make_a_film` stays unused. No
  `<string>` is written by hand (ADR-0085).
- **Privacy** (ADR-0051, ADR-0083 §7): **no stored field, library, permission, manifest component or `<queries>`
  changes.** An entry's note, photos and date are stored since 2.6d; the timeline reads and edits the same fields and
  deletes entries as home's Undo does. `manifest-allowlist.txt` and `libs.versions.toml` are unchanged. Two sentences are
  stale and change in 2.7-ii: the privacy pages ("…which the quest and boss cards and a first's page use; the timeline
  will too") and `docs/play/data-safety.md`'s "the timeline's note sheet will", with a new log row (version 14).
- **Device tests the rule file requires:** `:app:connectedDebugAndroidTest` in 2.7-i (the resolver gains `MonthYear`);
  `:presentation:connectedDebugAndroidTest` in 2.7-ii (the root changes). 2.7-i runs the latter too, as a precaution,
  since home's journal code moves under its device tests.

## Risks
- **Coroutines:**
  - Moving the loading out of `HomeViewModel` must not change its order or its cancellation: tests that exist for the
    epoch, the mutex and "late load reaches nothing" stay green before the timeline uses it.
  - The timeline's reads are guarded by a generation; a save's read is joined so its editor never closes on stale
    entries; `isSaving` clears in `finally`.
  - A save that has started finishes in its use case's `NonCancellable` (ADR-0087).
- **Process death** loses an open editor's unsaved note and photos, as home's sheets do (ADR-0103, Risks); a rotation
  doesn't (the view model keeps the draft).
- **A long list of thumbnails:** the timeline is the first screen with hundreds of rows, each decoding a stored photo
  (ADR-0103 Deferred: "a thumbnail cache, if the A32's scrolling asks"). 2.7-ii measures a scroll through about 200
  entries with photos on the A32, and builds the cache only if it stutters.
- **`ModalBottomSheet`'s experimental API:** the veto that springs back and asks is the one ADR-0103 D8 verified; moving
  it into `GuardedSheet` keeps the code, and the device tests for Back, the scrim and Close run again.
- **The stand-alone month in Greek** is only read on a device (Verification status).
- **Long-press as the way to Delete** is invisible to a dad who doesn't try it (open question 1). TalkBack gets
  the actions list.
- **ADR-0006:**
  - No XP, level, count, streak or deadline on the list, the rows, the editors or the prompts.
  - Nothing asks for a note or a photo; an entry with neither is a plain row.
  - Editing a note or photos records nothing and gives nothing; changing a first's date moves its month only.
  - The question never records; Save in it saves what the dad already recorded.
  - Deleting is the dad's own entry (ADR-0021 §5), behind a question that says what goes, and keeps his title.

## Rejected
- **Copying home's journal code into `TimelineViewModel`:** about 120 lines twice, with the epoch and mutex a second
  time, and two places to fix the next camera bug.
- **Opening the timeline's editor through `HomeViewModel`:** home's state is built on an overview, a celebration and the
  Undo bar; the timeline is another tab with its own reads.
- **A visible Delete on every row:** ADR-0021 §4 chose the long press and the accessibility action.
- **Undo after a timeline deletion:** ADR-0021 §3 offers it only after recording, and ADR-0055 §3 keeps the title at
  deletion; an Undo would have to restore both.
- **Reading again on coming back from the background:** iOS has no such read, and nothing else writes the saga.
- **Sticky month headers:** iOS has none.
- **ICU's `YEAR_MONTH`:** the format form, "Νοεμβρίου 2026".
- **A full-screen page for the editor:** iOS opens a sheet and so does home.

## Deferred
- Everything in §8, each with its step.
- A thumbnail cache (Risks).
- iOS's missing generation number on the timeline's load: left on iOS (ROADMAP's known small issues).

## Open questions for the owner
1. **Delete only by long press and TalkBack's actions,** as iOS: keep, or add a visible way (an overflow button or a
   Delete in the quest and boss editor)? The plan keeps iOS's.
2. **The refactor of home inside this step** (§4). The alternative is to duplicate and clean up later, which this ADR
   rejects.

## Verification status
Sources read on 2026-12-07:
- `android.icu.text.DateFormat`: `YEAR_MONTH` is "yMMMM"; `getInstanceForSkeleton(String, Locale)` exists. Not used for
  the month (§6).
- `java.time.format.DateTimeFormatter` on Android: "Pattern letters 'L', 'c', and 'q' specify the stand-alone form of
  the text styles"; `M/L` is month-of-year.
- `Modifier.combinedClickable`: in `androidx.compose.foundation`'s modifiers, "clicks, double clicks and long clicks".
  Its experimental status in the version the build uses is checked when 2.7-ii compiles.
- `SingleChoiceSegmentedButtonRow`, `ModalBottomSheet`, `AlertDialog`: in use since 2.6a and 2.6d.

To try:
- On `spike36` with `el`: "Νοέμβριος 2026" for `MonthYear` (`StringsReadBackTests`); if the stand-alone form comes out
  as the genitive, the resolver changes to ICU's `DateFormat.getInstanceForSkeleton("yLLLL", locale)` with
  `DisplayContext.CAPITALIZATION_FOR_STANDALONE`.
- Back, the scrim, Close and a swipe on the timeline's editor with an unsaved note (`ui-check-android`).
- TalkBack's actions menu on a row.

As built (2.7-i):
- The editor stays open, saving, until the read after its write shows the change; iOS's `perform` closes it first. On
  purpose: the editor goes once its own read shows the change (a read the tab starts meanwhile shows it instead).
- `EditorPage.Moment(details: MomentDetails)`; `MomentDetails` is in `shared/MomentPageMaker.kt`, and
  `MomentStep.Details` takes one through a second constructor.
- No `MomentDraftSteps`: sharing about two lines would have taken `MomentSave.Update` out of its sealed interface.
- `edit` is ignored while an editor is open: no row can be tapped under the sheet.
- `AppContainer.timelineViewModelFactory` has no caller until 2.7-ii wires it into `RootRoute`.
- A change no read has shown yet makes the tab's next failed read fail as the change's own would, since a read the
  tab starts meanwhile supersedes it (the generation of §3).
- `discardChanges` acts only while the question shows, as home's.
- `StringsReadBackTests` on `spike36`: `MonthYear` reads "Νοέμβριος 2026" in `el` and "November 2026" in `en` and `fr`;
  java.time's stand-alone "LLLL" is kept.

As built (2.7-ii):
- PR #179's deferred nits: `CardSymbol` moves to `shared` with `STAR`, so a first's row has a symbol like the others
  (`TimelineItem.symbol` is no longer nullable); `HomeTexts` moves to `shared` as `SagaTexts`; `confirmDeletion`
  ignores a second tap while a deletion is under way (iOS has the same gap, left there).
- `GuardedSheet` takes its ways out as lambdas and its question as a `DiscardQuestion`; `HidingSheet` keeps the sheet
  last shown while it hides, for home and the timeline alike; `SheetTopRow` is the Close row and the first's top row.
- `MomentPageView(page, date, journal, error, saving, photos, actions: MomentPageActions, onOpen)`.
- `combinedClickable` is stable in the Compose the build uses: no opt-in.
- Tried on `spike36` (`ui-check-android`, device tests): Back, the scrim and Close with an unsaved note ask, and
  Discard, Save and Keep editing answer; TalkBack's row actions are Show photos, Note and photos and Delete. At 200 %
  text the filter's names are cut short, as home's child picker's are. Once, a Close tapped during the Activity's
  recreation after a font change closed the sheet without asking while the draft stayed; not reproduced since.
- The owner's A32 scrolls through about 200 entries with photos (`--es family long`) smoothly (2026-12-07): no
  thumbnail cache is built.
- The debug sample family gains a quest of Μαρία's a month back (months and a filter), and `--es family long`: about
  200 quests of Μαρία's over a year (Ελένη is past the last world's age: no quest) with a photo or two each, for the A32's scroll (Risks).

## Consequences
- The timeline is the dad's whole history, by month, with its photos, where he can correct or remove an entry.
- Home and the timeline share one journal, one sheet and one first's page: a fix lands once.
- `HomeViewModel` loses about 120 lines, and `HomeSheets.kt` and `MomentSheet.kt` shrink.
- Android lacks "Make a film", the fold's panes and links into the editor until 4.4b, after 1.0 and 3.2.
- The privacy pages stop saying the timeline "will" bring photos in.
