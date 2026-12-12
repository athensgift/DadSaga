# ADR-0099: Android's home, part two: a card's tap opens its quest or boss sheet, a Material modal bottom sheet whose content, save and error live in home's one view state; the tip and the survival guide as numbered steps, the medical footer under a medical tip and under every guide; "I did it!" and "We made it through!" record with the sheet's own child, the sheet staying open with "Couldn't save" on a failure and closed by nothing while it saves; "When life changes" as one closed row the view model opens and closes; the note, photos and last journal on the sheets wait for 2.6d

**Status:** Accepted (2026-12-03; proposed 2026-12-03). The architect drafted it for Android PR 2.6b (`android-plan.md` §5, Phase 2:
"Presentation | home II: quest and boss sheets with tips, the medical footer, the situational section | L"), on
`feature/android-home-sheets`. The owner agreed (2026-12-03) to the journal on the sheets in 2.6d (§9), to one pull
request rather than a model and a screens PR (§11), and to the privacy pages changing in it (§10).

It answers ADR-0098 §8's 2.6b row and changes:
- **ADR-0098:**
  - §2: `shows` true also closes "When life changes" before home reads again.
  - §3: the constructor takes `HomeUseCases` (the overview, completing a quest, defeating a boss) in place of the one
    read; `load()` returns its `Job`, so a save waits for its read.
  - §4: `HomeViewState.Loaded` gains `sheet` and `situationalOpen`; `HomeContent` gains `situational`.
  - §7: the quest and boss cards are buttons (`QuestCard`'s `onClick`).
  - §8: the note and photos on the quest and boss sheets, the last journal and the unsaved-changes guard go to 2.6d.
- **ADR-0092:**
  - §3: the boss sheet draws on the background ground, as iOS's `BossSheet` does, its guide on the surface; the quest
    sheet keeps the surface. The unsaved-changes guard comes with the journal (2.6d), not with the first sheet.
  - §4: `isAccessibilityTextSize()` becomes public: the sheets' reward pill is its first user outside `:designsystem`.

## Context
- **What iOS's home does** (`Presentation/Home`: `HomeSheets.swift`, `HomeViewModel+QuestDetail.swift`,
  `HomeViewModel+Cards.swift`, `HomeViewModel.swift`, `HomeComponents.swift`, `HomeStrings.swift`, `HomeView.swift`;
  `Presentation/Shared`: `SheetError`, `ReadAndActPanes`, `JournalSection`, `UnsavedChangesGuard`):
  - **A card's tap** is `select(cardID:)`: a quest of `overview.quests` opens `QuestDetail`, a boss of
    `overview.bosses + overview.situationalBosses` opens `BossDetail`, both made from the overview home last showed.
    Each holds the child it was opened for, and records with it whatever home reads meanwhile
    (`HomeSheetChildTests`). Opening clears the last error. One sheet shows at a time (`HomeSheet`).
  - **`QuestSheet`**, a centred column at most `readableWidth`, padded `DSSpacing.l` at the sides and `m` below: a
    pill with the skill the quest grows in the accent ("Care", no XP, ADR-0055 §7); the title in `DSFont.title`, a
    header; the description in body, secondary; the last journal; the tip as `StepsPanel` (its title in headline, a
    header, then numbered steps), leading, on the accent at 0.08; the footer "General information. It does not replace a
    doctor's advice." in subheadline, secondary, only when the tip is medical; then the folded journal section,
    `SheetError` and `PrimaryButton("I did it!")`, disabled while saving.
  - **`BossSheet`**, leading, padded `m`, on `DSColor.background`: a pill with the badge in the boss tint; the title; the
    intro; the last journal; "Survival guide" as `StepsPanel` in the boss tint on the surface; the same footer, always;
    the journal section (until recorded), `SheetError` and `PrimaryButton("We made it through!")`. Once recorded with
    this child the button is `Label(recordedText, "rosette")` in headline and the xp tint: "Defeated · badge", or "You
    were there · badge" for a situational boss (ADR-0079 §2).
  - **`StepsPanel`:** each step a number in caption, `onTint`, on a circle of 24 pt scaled like caption, filled with the
    tint, beside the step in body, first baselines aligned; padded `m` on `DSRadius.card`. **`RewardPill`:** caption in
    the tint on the tint at 0.15 (`DSTint.washOpacity`), a capsule, a rounded rectangle of `DSRadius.tile` at the
    accessibility sizes.
  - **The chrome:** `Button(role: .close)` in the toolbar's cancellation place, disabled while saving; no background on
    the quest sheet, so it is system glass; the guard refuses a swipe while saving or while the journal holds changes
    (ADR-0050 as ADR-0055 changed it). `ReadAndActPanes` splits only around the iPhone Duo's fold.
  - **Recording** (`record`): nothing while a save is under way; `isCompleting` and the error cleared as it starts; the
    use case with the sheet's child, `now()` and the journal; home read again; then the sheet closes and the
    celebration and Undo offer follow (2.6c). Any throw shows "Couldn't save. Please try again." and the sheet stays.
  - **"When life changes"** (`SituationalRow`, ADR-0053 §5): a `DisclosureGroup` after the cards, on the surface,
    `DSRadius.card`, padded `m` at the sides and `s` above and below, at least 50 pt, its title in headline, the chevron
    secondary; the situational bosses as boss cards inside, `s` apart. No count. Its `@State` is keyed by an id of the
    child, the world and a visit number that goes up on `onAppear`, on choosing a child and on showing a world: it
    starts closed then, and stays as the dad left it through a save, coming back and midnight
    (`situationalRowStaysOpenThroughASave`).
  - **The medical footer** is a UI string, not the content's (ADR-0020 §1; "a doctor's advice" since `85cf8d1`).
- **What Android has:**
  - `HomeOverview.situationalBosses`, `defeatedBossIDs` and `progress.lastJournal`; `CompleteQuestUseCase` and
    `DefeatBossUseCase` taking a `JournalInput`, on the container since 2.6a-ii (ADR-0098 §11); `ProgressException`.
  - Home's view model, state and screen (ADR-0098): the cards drawn with no `onClick`, the situational bosses kept out
    of the cards, `HomeTexts.recorded(boss)`.
  - `SheetError` (ADR-0097 §8), `PrimaryButton`, `QuestCard(onClick)`, `IconLabel`, `scaled`, `DSShape`,
    `DSTint.washOpacity`; `isAccessibilityTextSize()` internal to `:designsystem`.
  - Every string 2.6b shows already has a name in `names.json`: `i_did_it`, `we_made_it_through`, `survival_guide`,
    `medical_disclaimer`, `save_failed`, `when_life_changes`, `close`, `defeated`, `you_were_there`.
  - ADR-0032's rule, ported (ADR-0086), measures each tint as text on its own wash over both grounds, light and dark.
- **What the platform documents** (read 2026-12-03):
  - `ModalBottomSheet(onDismissRequest, modifier, sheetState, sheetMaxWidth, sheetGesturesEnabled, shape,
    containerColor, contentColor, tonalElevation, scrimColor, dragHandle, contentWindowInsets, properties, content)`
    is `@ExperimentalMaterial3Api`, as are `SheetState`, `rememberBottomSheetState` and `ModalBottomSheetProperties`.
    `onDismissRequest` "Executes when the user clicks outside of the bottom sheet, after sheet animates to `Hidden`";
    `sheetGesturesEnabled` is "Whether the bottom sheet can be interacted with by gestures"; by default "IME padding is
    handled through" `contentWindowInsets`.
  - Material 3 1.5.0 (stable 2026-11-18): `rememberModalBottomSheetState(skipPartiallyExpanded, confirmValueChange)` is
    deprecated for `rememberBottomSheetState(initialValue, enabledValues = setOf(Hidden, PartiallyExpanded, Expanded),
    confirmValueChange = { true })`, introduced in 1.5.0-alpha21 with "Deterministic Anchor Resolution"; the
    `SheetState` constructor taking `skipPartiallyExpanded` is "Deprecated in 1.5.0". `confirmValueChange` is
    "invoked to confirm or veto a pending state change"; `hide()` runs "If `confirmValueChange` returns true".
  - `ModalBottomSheetProperties(shouldDismissOnBackPress = true, shouldDismissOnClickOutside = true)` (1.4.0):
    "If true, pressing the back button will call onDismissRequest"; "Whether the modal bottom sheet can be dismissed by
    clicking on the scrim".
  - Compose semantics has `expand` and `collapse` actions. Android documents no Compose recipe for a disclosure's
    spoken state; a developer's report (Kotlin Slack) has TalkBack say "Collapsed" and "Expanded" when the node carries
    only the action that matches its state.
  - Material Symbols Rounded on `fonts.gstatic.com`: `close`, `chevron_right` and `military_tech` exist.
- **ADR-0006:** a sheet shows the skill a quest grows and the badge a boss brings, never XP; recording is the dad's
  action and takes nothing away; the row shows no count; nothing is late.

## Decision

### 1. Where the code goes
- **`:presentation`, `app.dadsaga.presentation.home`:**
  - `HomeUseCases` (§2);
  - `HomeViewState` gains `HomeSheet`, `SheetCard`, `QuestDetail`, `TipDetail` and `BossDetail`, `Loaded`'s two fields
    and `HomeContent.situational` (§3);
  - `HomeSheetMaker`, pure: `quest(quest, overview)` and `boss(boss, overview)`, iOS's `detail(for:in:)`;
  - `HomeContentMaker` maps `overview.situationalBosses` through its `bossCards`;
  - `HomeViewModel` and `HomeActions` (§4);
  - `HomeSheets.kt`: `HomeSheetHost`, `QuestSheet`, `BossSheet`, `StepsPanel`, `RewardPill` and the close row (§5);
  - `AdventureList.kt`: the cards' taps and `SituationalRow` (§6); `HomeScreen` draws the host.
- **Drawables in `:presentation`** (Material Symbols Rounded, weight 400, 24 px, ADR-0092 §5): `symbol_close`,
  `symbol_chevron_right`, `symbol_military_tech` (iOS's `rosette`; `workspace_premium` is already the title line's).
- **`:designsystem`:** `isAccessibilityTextSize()` public. Nothing else.
- **`:app`:** the container's `homeViewModelFactory` builds `HomeUseCases` from its three getters.
- **No Application, Domain or Data change.** The recording use cases and the overview give everything. `ModuleRules`
  gains no arrow.

### 2. The use cases, bundled
`HomeUseCases(getOverview, completeQuest, defeatBoss)`, iOS's `HomeViewModel.UseCases`, so the constructor is
`HomeViewModel(useCases, shown, now, zone, scope)` and stays so while home's use cases grow: undo and the title seen
(2.6c), capture, update, photos and delete (2.6d), the reminder (3.1b), the film's offer (4.4b). A plain class, not a
data class: nothing compares it.

### 3. The view state
- **`HomeViewState.Loaded(content, sheet: HomeSheet? = null, situationalOpen: Boolean = false)`.** Each read keeps both
  as they were; a sheet and an open row exist only once home has loaded.
- **`HomeContent.situational: List<HomeCard>`:** the shown world's bosses for when life changes, as boss cards ("You
  were there · badge" once recorded with this child); empty, no row.
- **`HomeSheet(card: SheetCard, isRecording: Boolean = false, error: LocalizedText? = null)`:** the one sheet home shows
  (iOS's `HomeSheet`), with its save.
- **`SheetCard`**, sealed, each with `id` and `childID`, the child it was opened for:
  - `QuestDetail(id, childID, title, description, reward, tip: TipDetail?, footer: LocalizedText?)`: `reward` the
    skill's name; `TipDetail(title, steps)`; `footer` `Strings.medicalDisclaimer` when the tip is medical, else `null`.
  - `BossDetail(id, childID, title, intro, guide: List<LocalizedText>, reward, recorded: LocalizedText?)`: `reward` the
    badge; `recorded` `HomeTexts.recorded(boss)` once beaten with this child, else `null`.
  - The content's text is `bilingual()`. No Domain type, no resolved string (ADR-0098 §4).
- **Fixed labels are read where drawn:** "I did it!", "We made it through!", "Survival guide", the boss's footer
  (always shown), "When life changes", "Close". The state carries what the view model decides: the quest's footer,
  whether a boss is recorded, the error.

### 4. The view model
- **It keeps the overview** of the last read it showed, as iOS does, to build a sheet from.
- **`selectCard(id)`:** a quest of `overview.quests`, else a boss of `bosses + situationalBosses`, becomes
  `HomeSheet(card)` with no error, through `HomeSheetMaker`; nothing without an overview or for an unknown id.
- **`dismissSheet()`:** the sheet goes, unless it is saving: a save under way can't be closed (ADR-0055 on ADR-0050).
- **`completeSelectedQuest()`** for an open `QuestDetail`, **`defeatSelectedBoss()`** for an open `BossDetail` with
  `recorded == null`; each runs `record { useCase.execute(card.id, card.childID, now(), JournalInput.EMPTY) }`.
- **`record(action): ProgressChange?`**, iOS's:
  - nothing while the sheet is saving, so a second tap records once;
  - `isRecording` true and the error gone in one state change, so the same error again is a new announcement;
  - the use case runs; then home reads again and the save waits for that read (`load().join()`), so the card's footnote
    is there when the sheet goes; then the sheet closes;
  - an `Exception` leaves the sheet open with `Strings.saveFailed`; a `CancellationException` is rethrown;
    `isRecording` goes back in `finally`. A write that has started finishes in the use case's `NonCancellable`
    (ADR-0087);
  - it returns the change, which 2.6c celebrates and offers to undo.
- **Every read keeps the sheet and the row:** `Loaded(new content, sheet = before.sheet, situationalOpen =
  before.situationalOpen)`. A read while a sheet is open (coming back, midnight) leaves the sheet as it was opened.
- **`setSituationalOpen(open)`:** the dad's tap. **It closes, before the read, when `shows` turns true and when another
  child is chosen;** 2.8 adds a world shown. A save, coming back and midnight keep it. The view model holding the open
  state is iOS's visit number made one value.

### 5. The sheets
- **`HomeSheetHost(sheet, actions)`**, in `HomeScreen`'s loaded branch:
  - a `ModalBottomSheet` while `sheet` is set, one at a time, keyed by its card's id;
  - its state from `rememberBottomSheetState(Hidden, enabledValues = setOf(Hidden, Expanded), confirmValueChange =
    { it != Hidden || !saving })`, so it opens full height like iOS's large sheet and nothing hides it while it saves;
  - `sheetGesturesEnabled = !saving` and `ModalBottomSheetProperties(shouldDismissOnBackPress = !saving,
    shouldDismissOnClickOutside = !saving)`; `onDismissRequest` is `dismissSheet()`;
  - when the view model closes it, it hides with its animation and then leaves the composition;
  - the file's one `@OptIn(ExperimentalMaterial3Api::class)`.
- **The chrome:** Material's drag handle, then a row with a close `IconButton` (`symbol_close`, named
  `Strings.close`) at the start, iOS's cancellation place, disabled while saving. Below it one column that scrolls,
  `DSSpacing.m` apart, at most `ReadableWidth`, centred; the sheet at Material's maximum width.
- **`QuestSheet`**, on the surface (the theme's sheet ground): centred text, padded `l` at the sides and `m` below:
  `RewardPill(reward, accent)`; the title in `DSFont.title`, a heading; the description in body, secondary; the tip's
  `StepsPanel` in the accent on the accent at 0.08 over the surface, its text leading; the footer in subheadline,
  secondary; `SheetError`; `PrimaryButton(Strings.iDidIt, enabled = !isRecording)`.
- **`BossSheet`**, `containerColor = DSColor.background`, as iOS's: leading, padded `m`: `RewardPill(reward, boss)`;
  the title, a heading; the intro; `StepsPanel(Strings.survivalGuide, guide, boss, surface)`; `Strings.medicalDisclaimer`
  in subheadline, secondary; `SheetError`; then `PrimaryButton(Strings.weMadeItThrough)`, or once recorded
  `IconLabel(recorded, symbol_military_tech, DSColor.xp, font = DSFont.headline)`, padded `s` above and below.
- **`StepsPanel(title, steps, tint, fill)`:** padded `m` on `DSShape.card`; the title in headline, a heading; each step
  a row, `m` apart, the number in caption, `onTint`, on a circle of `scaled(24, DSFont.caption)` filled flat with the
  tint (ADR-0092 §4), the step in body, primary, first baselines aligned; each step one TalkBack node.
- **`RewardPill(text, tint)`:** caption in the tint on the tint at `DSTint.washOpacity`, padded `s` at the sides and
  `xs` above and below; a capsule, and a `DSShape.tile` rectangle from a font scale of 1.5. ADR-0032's rule measures
  the tint on its own wash over both grounds.
- **The tip panel's 0.08** is iOS's literal, kept as a named constant beside the code, as 2.6a-ii keeps the dashed
  outline's: primary text on it is lighter than on the measured wash.
- **No font cap:** the sheet scrolls to its button; the pill becomes a rounded rectangle; the circles grow with caption.
- **The cards:** `QuestCard(onClick = { selectCard(card.id) })`, one button node each (ADR-0092 §4), quests, bosses and
  the row's cards alike.

### 6. "When life changes"
- **One item of home's list** after the cards (key `situational`), only while `content.situational` isn't empty: on the
  surface, `DSShape.card`, padded `m` at the sides and `s` above and below, at least 50 dp high, `s` above it.
- **Its header** is one clickable node: the title in headline, primary, and `symbol_chevron_right` in secondary at the
  end, turned a quarter towards the cards while open. A tap calls `setSituationalOpen(!situationalOpen)`.
- **Its cards** are revealed with `AnimatedVisibility` (at once with animations off, ADR-0095 §7), `s` apart, inside the
  same surface, as iOS's disclosure draws them. No count.
- **TalkBack:** the header carries only the action that matches, `expand` while closed and `collapse` while open, and
  TalkBack says "Collapsed" or "Expanded" itself. No new string.

### 7. Strings and icons
- **No new string** (Context). Nothing in `names.json` changes.
- **Three drawables** (§1).

### 8. Tests
- **On the JVM**, over `DefaultGetHomeOverviewUseCase` and the real `DefaultCompleteQuestUseCase` and
  `DefaultDefeatBossUseCase` on `:application`'s doubles (`SpyPhotoStore` among them), through a `ControlledRecording`
  that can fail the next save, hold it, and lists the children recorded with:
  - **`HomeSheetTests`** ("HomeViewModel, the sheets"), from iOS's `HomeViewModelTests` and
    `HomeWhenThingsGoWrongTests`: completing a quest (its sheet's title and skill; then no sheet, the title line
    risen, "Done 1 times" on its card); a boss's intro, guide and badge; defeating it ("Defeated · β" on its card, its
    sheet reopened recorded); a failed save keeps the sheet with `saveFailed`; a second try clears the old error while
    it saves; the second child's quest recorded with her. Android's own: a second confirm while saving records once;
    closing while saving keeps the sheet; a read on coming back keeps an open sheet; a recorded boss's confirm records
    nothing; the sheet goes only after home has read again.
  - **`HomeSheetChildTests`** (iOS's name): a quest and a boss opened while another child loads record with the first.
  - **`QuestTipsTests`** gains `medicalTip` and `noTip`.
  - **`BeforeBirthPresentationTests`** (home) gains `situationalRow` (the row's card, its sheet, "You were there ·
    badge" on the card and in the sheet once recorded) and `situationalRowStaysOpenThroughASave` (open; a save, coming
    back and midnight keep it; Adventure shown again closes it; another child closes it).
  - The `home(...)` helper takes `HomeUseCases`; the existing suites move to it unchanged.
- **Instrumented, by hand on `spike36`** (`:presentation:connectedDebugAndroidTest`; `:designsystem`'s too, for
  `isAccessibilityTextSize()`):
  - **`HomeSheetDeviceTests`**, on `HomeScreen` with a sheet in the state and a recorder: the quest's skill, its title a
    heading, the tip's title a heading, its numbered steps and the footer; no tip, no footer; the boss's badge,
    "Survival guide", the footer and "We made it through!"; a recorded situational boss reads "You were there · …" with
    no button; the button and the close tap recorded; while saving, both disabled; the error a polite live region; at a
    font scale of 2, the button scrolled to; no text containing "XP".
  - **`HomeScreenDeviceTests`:** each card a button whose tap is recorded; the row closed with the `expand` action and
    no card, a tap recorded as open; open with `collapse` and its cards.
- **`ui-check-android`:** see §11.

### 9. What 2.6b leaves to later rows, and the hooks it leaves
- **2.6c:** `record` returns the change: the celebration (the dad's and the child's cheer, the badge, haptics), the
  marks waiting for it, the title card and the Undo bar follow the sheet's closing in `completeSelectedQuest` and
  `defeatSelectedBoss`; the departures counted on `shows` false; `HomeUseCases` gains `undoRecord` and
  `markTitleSeen`; the host's hide is where the celebration waits for the sheet to go.
- **2.6d (owner's choice, recommended):** the folded "Note or photos (optional)" section on the quest and boss sheets
  with the moment sheet's, in the slot between the reading and the actions; `completeSelectedQuest` and
  `defeatSelectedBoss` taking the draft in place of `JournalInput.EMPTY`; the last journal ("Last time (3 Nov) you
  wrote:", its note and its photos' thumbnail and viewer), with its day and month written without a year as iOS's
  `Strings.day`; the unsaved-changes guard on close, Back, the scrim and a swipe; `MomentCapture` as a third
  `SheetCard`, so one sheet still shows at a time.
- **2.8:** a world shown closes the row. **3.2:** a link opens a card's sheet through `selectCard` once nothing would
  be lost.

### 10. Privacy
- **What the build does changes:** home's sheets record entries in the database the build already has: which card, the
  child, the day and time, the entry's own random id and the dad's id as its author, with no note or photo yet. No field, permission, component or
  library is new; the allow-list doesn't change.
- **`docs/play/data-safety.md` version 9** and **both privacy pages** (`web/privacy`, `web/el/privacy`) say so in the
  same PR: "The screens that record your entries are still to come" becomes that home records a quest done or a boss
  got through as an entry with its child and time, and that notes and photos on entries are still to come (2.6d).

### 11. One pull request
- **About 2,100 lines, nearly half of them tests:** `presentation/…/home/` `HomeUseCases.kt`, `HomeSheetMaker.kt`,
  `HomeViewState.kt`, `HomeContentMaker.kt`, `HomeViewModel.kt`, `HomeActions.kt`, `HomeSheets.kt`,
  `AdventureList.kt`, `HomeScreen.kt`; the three drawables; `designsystem/…/AdaptiveLayout.kt`; `app/…/AppContainer.kt`;
  §8's tests and doubles; `docs/play/data-safety.md`, both privacy pages, `docs/ROADMAP.md`; this record and its index
  row. It runs `./gradlew check`, `:presentation:connectedDebugAndroidTest` and `:designsystem:connectedDebugAndroidTest`.
- **If the owner prefers two** (as 2.6a was split): **2.6b-i**, the model (§2–§4, `HomeSheetMaker`, the container, the
  JVM tests, this record; about 1,100 lines); **2.6b-ii**, the screens (§5–§6, the drawables, the device tests, the
  privacy pages, `ui-check-android`; about 1,000). The privacy pages go with 2.6b-ii, the first build that records.
- **`ui-check-android`** draws a phone in light and dark, `el` and `en`, at a font scale of 2, and the rail on a wide
  window, with the busy family:
  - Νίκος: a quest with a medical tip (steps, footer) and one without; "I did it!" closing the sheet and the card
    reading "Done …"; a boss of his world (guide, footer, "We made it through!") and the one already beaten
    ("Defeated · …", no button);
  - "When life changes" on Νίκος (The Early Start) closed, opened, recorded ("You were there · …" on the card and in
    its sheet), still open after the save and after turning the phone with a sheet open; closed by choosing Μαρία (her
    own row) and by another tab and back;
  - dark for the boss sheet's background ground with its surface guide; English for the button and long titles.

## Risks
- **Coroutines:** every state change on `Main.immediate`; a save waits for its read (`load().join()`); the generation
  number still lets only the latest read change the screen; a cancelled save is rethrown, never shown as an error; the
  write itself finishes in `NonCancellable` (ADR-0087).
- **One state for three things:** a read that rebuilt `Loaded` from the content alone would drop an open sheet or close
  the row. Every read copies them, and a JVM test reads with a sheet open and with the row open.
- **Experimental Material API:** `ModalBottomSheet`, `SheetState`, `rememberBottomSheetState` and
  `ModalBottomSheetProperties` are `@ExperimentalMaterial3Api` in Material 3 1.5.0. The opt-in stays in `HomeSheets.kt`;
  a BOM move may change them, and the build says so. The reference read is the latest page: if 1.5.0's artifact lacks
  `rememberBottomSheetState`, the `SheetState` constructor with `enabledValues` is the same, and the deprecated
  `rememberModalBottomSheetState` is not used. Recorded as built.
- **Properties while shown:** whether a shown sheet applies new `properties` and `sheetGesturesEnabled` isn't
  documented. `confirmValueChange` vetoing `Hidden` and `dismissSheet()` ignoring a close while saving are the guards
  that hold either way.
- **TalkBack's "Collapsed" and "Expanded"** come from TalkBack, which `spike36`'s Google APIs image may not have; the
  device tests check the actions, and the owner hears it on a phone.
- **Room:** no schema change; the writes are the use cases' (2.1a, 2.2a).
- **API availability:** nothing above minSdk 33; Compose and Material only.
- **ADR-0006:** no XP on a sheet (the device test looks for "XP"); the pill names a skill or a badge; the row has no
  count; a situational boss is never "Defeated" (ADR-0079); nothing is late or lost.

## Rejected
- **The row's open state in the composition, keyed by an id holding a visit number** (iOS's): the view model already
  decides when it closes; holding the flag makes one value, tested on the JVM, kept across a recreation.
- **The sheet in the composition** (`rememberSaveable` of a card id): its save, error and child are the view model's,
  as on iOS.
- **`rememberModalBottomSheetState(skipPartiallyExpanded = true)`:** deprecated in Material 3 1.5.0.
- **A partly expanded sheet:** iOS's sheets open large.
- **A full-screen dialog or a navigation destination for a sheet:** iOS presents a sheet; Material's is the modal
  bottom sheet.
- **The note in 2.6b without its photos:** the journal section built twice, and its guard without the photos it
  guards.
- **The last journal's text in 2.6b:** nothing on Android writes a note before 2.6d, and its date without a year would
  be a new kind of `LocalizedText` for text no build could show.
- **The sheets' panel, pill or close button in `:designsystem`:** iOS's are Presentation's (ADR-0092, Rejected).
- **The measured wash (0.15) for the tip panel:** a visible step from iOS's 0.08 for a pair already lighter than one
  the rule measures.
- **Each use case its own constructor parameter:** the constructor would grow with every row to 4.4b.
- **"Expanded" and "Collapsed" as `stateDescription` strings:** two new strings in two languages for words TalkBack
  says itself.
- **Closing the row only when a new child's read arrives** (iOS's id): a failed pick then keeps it open on iOS, where
  Android closes it at once. Accepted: a pick fails only when the store can't be read.
- **Celebrating or offering Undo now:** 2.6c.

## Deferred
- §9's rows.
- **The opt-in** goes when Material marks the sheet stable.
- **`ReadAndActPanes`:** the sheets split around a fold with the fold postures, after Android 1.0 (ADR-0084 §5).

## Verification status
Built on 2026-12-03, as decided, with these details:
- `rememberBottomSheetState(initialValue, enabledValues, confirmValueChange)` is in Material 3 1.5.0's artifact (read
  with `javap`), so the `SheetState` constructor isn't needed. `ModalBottomSheetProperties(shouldDismissOnBackPress,
  shouldDismissOnClickOutside)` is too.
- `selectCard` is ignored while a save is under way, as `dismissSheet` is: nothing replaces a sheet that saves.
- The host remembers the sheet last shown and draws it while it hides; a sheet closed by the view model no longer
  counts as saving, so `confirmValueChange` lets it hide.
- `record` is a suspend function the two confirm actions launch, returning the `ProgressChange` for 2.6c.
- **"When life changes" also closes when a read brings another child or another world** (midnight across a world's
  edge, a pick that falls back), as iOS's id of the child and the world does; a read for the same child and world keeps
  it. `BeforeBirthPresentationTests` covers it.
- The sheet's content takes no top inset (the drag handle already sits below the status bar) and fills the sheet's
  height, so a short card opens as tall as iOS's large sheet. The row's header is a button to TalkBack, with its expand
  or collapse action.
- The ported iOS cases stay together in `HomeSheetTests` rather than in `HomeViewModelTests` and
  `HomeWhenThingsGoWrongTests`: one suite for the sheets, each case named for what iOS's checks.
- `HomeSheetDeviceTests` also draws the host through a changing state: closed by the view model, the sheet leaves;
  Back while saving keeps it and asks nothing; Back otherwise asks to close.
- Reopening the same card while its sheet hides would cancel the hide and leave it half shown; the modal window blocks
  that tap today. 3.2's links, which open a sheet through `selectCard`, must wait for the hide.
- `HomeSheetTests` (11), `HomeSheetChildTests` (2), `QuestTipsTests` (+2) and `BeforeBirthPresentationTests` (+3) pass
  on the JVM; `HomeSheetDeviceTests` (12) and `HomeScreenDeviceTests`' four new cases pass on `spike36`.
- `ui-check-android` drew it on `spike36`: a phone in light and dark, Greek and English, at a font scale of 2, turned,
  and a wide window; quests with a medical tip, a plain tip and none; bosses before and after; "When life changes"
  closed, open, recorded ("Ήσουν εκεί"), kept open through a save and a turn, closed by another tab and by Μαρία.

Read on 2026-12-03:
- developer.android.com: `ModalBottomSheet`, `ModalBottomSheetProperties`, `SheetState`, `rememberBottomSheetState`,
  `rememberModalBottomSheetState` (deprecated), and Material 3's release notes (1.5.0 stable on 2026-11-18;
  `rememberBottomSheetState` from 1.5.0-alpha21; the sheet still experimental).
- Material Symbols Rounded on `fonts.gstatic.com`: `close`, `chevron_right` and `military_tech`.
- A developer's report on Kotlin Slack on TalkBack and Compose's `expand` and `collapse` actions; not Android's own
  documentation, so heard on a phone before it is relied on.

No Apple API is involved: iOS doesn't change.

## Consequences
- **Android records:** a quest done and a boss got through, with the child the sheet was opened for, from home.
- **The tips, the survival guides and the medical footer are on screen,** from the content and one UI string, as on
  iOS.
- **The bosses for when life changes wait behind one closed row,** opened by the dad and closed again as iOS closes it.
- **Home's one state holds its sheet,** where 2.6c's celebration and 2.6d's moment sheet and journal join it.
- **The privacy pages say entries are recorded,** notes and photos still to come.
