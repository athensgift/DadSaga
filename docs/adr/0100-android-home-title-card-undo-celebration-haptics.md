# ADR-0100: Android's home, part three: a quest or boss recorded is celebrated on home (the skill that grew, a boss's badge and burst, the dad and the child cheering, a haptic) while its skill's mark waits, then rises; "Saved · Undo" for 6 seconds (15 with TalkBack, never under the phone's accessibility timeout) takes the card back whole; a calm card for a new title, closed with "Nice"; one flag for every write home makes; TalkBack hears the news through one live region; haptics through Compose's `LocalHapticFeedback`, with no permission

**Status:** Accepted (2026-12-03; proposed 2026-12-03); as built in 2.6c-i and 2.6c-ii (Verification status). The architect drafted it
for Android PR 2.6c (`android-plan.md` §5, Phase 2: "Presentation | home III: title card, undo bar, celebration,
haptics (no XP, no next-title hint, ADR-0055) | M–L"), on `feature/android-home-iii`. The owner chose two pull
requests, the model first (2.6c-i), then the screens (2.6c-ii), as 2.6a was split (§13); a boss's haptic is
`Confirm`, and haptics stay on until their switch in 2.9b (§7).

It answers ADR-0098 §8's and ADR-0099 §9's 2.6c rows and changes:
- **ADR-0099:**
  - §2: `HomeUseCases` gains `undoRecord` and `markTitleSeen`.
  - §3: `HomeSheet.isRecording` goes. `HomeViewState.Loaded.isSaving` is iOS's `isCompleting`: one flag for every write
    home makes (a sheet's save, an Undo, a title card's close). While it is set no sheet closes and no sheet's button
    works.
  - §4: `record` holds the card's skill mark before home reads again; `completeSelectedQuest` and `defeatSelectedBoss`
    celebrate the change it returns and offer to undo it. A card opened while an Undo runs opens, and is made again
    from the Undo's read.
  - §9's 2.6c row is decided.
- **ADR-0098:**
  - §2: `shows` false is iOS's `leftForAnotherTab`: a departure is counted and the Undo bar's offer ends.
  - §4: `Loaded` gains `titleCard`, `celebration`, `undo` and `news`; `SkillMark` gains `rises`.
  - §5: `HomeContentMaker` draws a mark where it waits for its celebration (§5).
  - §8's 2.6c row is decided.
- **ADR-0092,** §4 and Deferred: `Haptics`, `CelebrationBurst` and `Sparkle` with the celebration, and the haptics
  flag, are decided: `LocalHapticsEnabled` and `CelebrationBurst` come to `:designsystem`, the burst drawing its
  `Sparkle`.
- **ADR-0094 and ADR-0095,** §4 (ADR-0094's) and Deferred: the dad's cheer haptic is decided (§7). The haptics
  preference itself is read with its switch in 2.9b, not in 2.6c.
- **ADR-0096,** §3 and Deferred: the root reads no preference until 2.9b, not 2.6c. There it provides
  `LocalHapticsEnabled` from the preferences, with the switch. Until then the flag is its default, on.

## Context
- **What iOS's home does** (`Presentation/Home`: `HomeViewModel.swift`, `HomeViewModel+Undo.swift`,
  `HomeViewModel+TitleCard.swift`, `HomeViewModel+SpokenNews.swift`, `HomeViewModel+Standing.swift`,
  `HomeViewState.swift`, `HomeComponents.swift`, `OfferCard.swift`, `HomeView.swift`, `HomeView+Events.swift`,
  `HomeView+Buttons.swift`, `FamilyStage.swift`, `SkillMarks.swift`; `DesignSystem/CelebrationBurst.swift`,
  `DesignSystem/Haptics.swift`; `HeroArt/HeroAvatar.swift`):
  - **Recording** (`record`, `celebrate`): the card's skill mark is held where it was (`holdMark`, before home reads
    again), home reads again, the sheet closes, then the change is celebrated. A celebration has a new id. One it
    replaces has gone as surely as one whose time is up, so its mark rises. The Undo offer takes the celebration's id,
    only when the dad hasn't left home since the save began (`departures`), and only for a change that recorded an
    entry.
  - **The celebration** (`Celebration`, `CelebrationBadge`, `CelebrationOverlay`): "Your patience grew" (the card's
    skill, a boss's too) in headline in the `xp` tint; a boss's badge beside `rosette` in headline in the boss tint (a
    first's name with `star.fill` in the legendary tint is 2.6d's). It sits on glass, centred and fixed over home's
    scroll view, growing from 0.6 with opacity on a spring (response 0.4, damping 0.7); its symbols bounce once, not
    under Reduce Motion. It stays 2.2 s (3.2 s for a first), timed by home, not by the badge, so drawing it again
    doesn't restart it. A boss's has `CelebrationBurst` behind it in the boss tint (a first's in the legendary tint; a
    quest's none): 10 sparkles flying 120 pt after 0.35 s, "the card's sheet is still closing", eased out over 0.9 s,
    nothing under Reduce Motion. The dad cheers with the celebration's id as his trigger, and the selected child too.
    No XP, level, title or item (ADR-0055 §6).
  - **Haptics:** the dad's cheer plays `.impact` each time he cheers, tapped or triggered. A celebration plays nothing
    for a quest (the cheer already taps), `.impact(weight: .heavy)` for a boss and `.success` for a first
    (`Celebration.haptic(isEnabled:)`). All of them sit behind `isHapticsEnabled`, an environment value of
    DesignSystem that the root sets from the preferences (ADR-0030 §4). The title card plays none (ADR-0055 §6).
  - **The marks** (ADR-0059 §2): `waitingSkillGrowth` keeps a skill's growth from before each card it celebrates;
    `raiseMark` drops it and counts a rise as the celebration goes; `releaseMark` drops it with no rise when an Undo
    withdraws the celebration; `showSkillMarks` draws the marks again without reading. The view eases a level in and out
    over 1 s only with a new count of rises, and draws any other change at once; with Reduce Motion it just changes.
  - **The Undo bar** (`UndoBar`, `undoLastRecord`, `takeBack`, `leftForAnotherTab`):
    - It shows "Saved" with `checkmark.circle.fill` in `xp`, or "Couldn't undo. Please try again." with
      `exclamationmark.circle.fill` in the boss tint, then a borderless "Undo" with `arrow.uturn.backward` in headline,
      in the accent, in an `AdaptiveStack`. It sits on the surface (`DSRadius.card`) with a shadow (`heroInk` at 0.15,
      radius 12, 4 down), at most `readableWidth`, and slides up on a spring (response 0.35, damping 0.8).
    - It takes its own room under home, so it never covers the title card's button (ADR-0059 §3).
    - It stays 6 s, 15 s with VoiceOver. "Couldn't undo" is announced.
    - An Undo does nothing while a write is under way: the offer stays, so the tap can be made again. Otherwise the
      offer goes and the celebration it came with is withdrawn. `UndoRecordUseCase` returns the title he still holds:
      the cards closed in the session above it are forgotten, and a card still open above it is taken down. Home reads
      again, and a sheet open meanwhile for the same child is made again. On a failure the marks are drawn at once, and
      the offer comes back saying it failed, unless something newer took the bar or he has left since.
    - Leaving for another tab counts a departure and ends the offer (ADR-0021 as ADR-0055 and ADR-0061 changed it).
  - **The title card** (`TitleCard`, `OfferCard`, `closeTitleCard`): it comes from `overview.standing.news`, unless
    closed in this session. It says "You became “Steady hands”.", then "Level 4", then "You got: Changing bag." as a
    locale list (no line without new gear), with one button, "Nice". It is the first of the offers, after the child
    picker and before the world, a card on the surface padded `m`: `laurel.leading` beside the title in headline, the
    level in subheadline (primary), the message in subheadline (secondary), and the button `.glassProminent` in
    subheadline. It fades in and grows from 0.95. Closing it does nothing while a write is under way; otherwise it is
    remembered as closed and goes at once, and `MarkTitleSeenUseCase` runs as a write of its own. Its failure is
    dropped (`try?`): the card stays closed for the session.
  - **What VoiceOver hears** (`SpokenNews`): the celebration not yet read and the title card not yet read, joined by
    ". ", so neither cuts the other off. Nothing is read while a sheet is open. It is read 600 ms after it arrives,
    then marked read. A card an Undo takes down is heard again when it comes back.
- **What Android has:**
  - `UndoRecordUseCase` and `MarkTitleSeenUseCase` (2.1b), `DadStanding.news` with `TitleNews`,
    `ProgressChange.before` and `eventID`, `SkillGrowth.all`; `RoomStandingRepository.markSeen` on the profile's
    `seen_title_id` column (2.2a). No Application, Domain or Data change is needed.
  - Home's `record` returns the change (ADR-0099 §4); `shows` false does nothing yet (ADR-0098 §2).
  - `HeroAvatar` and `ChildAvatar` cheer on a raised trigger or a tap (ADR-0094, ADR-0095), with no haptic.
  - In `:designsystem`: `Sparkle`, `ShapePathCompose`, `AdaptiveStack`, `IconLabel`, `PrimaryButton` and
    `symbol_check_circle_fill`. In `:presentation`: `symbol_workspace_premium_fill`, `symbol_military_tech` and
    `symbol_star_fill`.
  - Every string 2.6c shows already has a name in `names.json`: `saved`, `undo`, `undo_failed`, `you_became`,
    `you_got`, `nice`, `level`, `your_care_grew`, `your_play_grew`, `your_patience_grew`, `your_resilience_grew`.
  - No preference is read yet (ADR-0096 §3). The haptics switch comes with Settings II (2.9b).
- **What the platform documents** (read 2026-12-03):
  - The haptics guide: the `View` approach "doesn't require the `VIBRATE` permission"; "All haptic feedback methods
    respect the user's touch feedback settings by default"; `performHapticFeedback` "honors the system setting
    `HAPTIC_FEEDBACK_ENABLED`". Playing through `Vibrator` needs `VIBRATE`, and the guide discourages one-shot and
    waveform vibrations as "often too loud". "The general expectation for a `CONFIRM` effect is a short and light
    vibration".
  - `HapticFeedbackConstants`: `CONFIRM` (API 30) is "the confirmation or successful completion of a user
    interaction"; `VIRTUAL_KEY` (API 5) is "pressed on a virtual on-screen key"; `LONG_PRESS` (API 3).
    `FLAG_IGNORE_GLOBAL_SETTING` is deprecated in API 33: "only privileged apps can ignore user settings for touch
    feedback".
  - Compose: `LocalHapticFeedback: ProvidableCompositionLocal<HapticFeedback>` (1.0.0); `HapticFeedbackType.Confirm`,
    `VirtualKey` and `Reject` were added in 1.8.0, `LongPress` in 1.0.0.
  - Android 16 (API 36, the app's targetSdk) "deprecates accessibility announcements, characterized by the use of
    `announceForAccessibility` or the dispatch of `TYPE_ANNOUNCEMENT`". Its alternatives are pane titles, and for
    "changes to critical UI" `Modifier.semantics { liveRegion = LiveRegionMode.[Polite|Assertive] }`, "used sparingly".
  - `LiveRegionMode.Polite`: "accessibility services should announce changes to this node". The `liveRegion` property's
    own example of proper use is a Snackbar.
  - `AccessibilityManager.getRecommendedTimeoutMillis(originalTimeout, uiContentFlags)` (API 29): "Controls should
    remain on the screen for at least this long to give users time to react", with `FLAG_CONTENT_ICONS`,
    `FLAG_CONTENT_TEXT` and `FLAG_CONTENT_CONTROLS`. `isTouchExplorationEnabled()` (API 14).
  - Material Symbols Rounded on `fonts.gstatic.com`: `undo` and `error` (filled) exist.
- **ADR-0006, ADR-0055 and ADR-0059:**
  - XP is never on screen.
  - No "level up" and no next title: the title card is the title's only voice.
  - No confetti, sound or haptic for a title.
  - An Undo is the dad taking back a tap, and the bar shows no count.
  - A mark never rises while its celebration shows, and an Undo lowers it at once.

## Decision

### 1. Where the code goes
- **`:presentation`, `app.dadsaga.presentation.home`:**
  - `HomeUseCases` gains `undoRecord` and `markTitleSeen`. `HomeActions` gains `undoLastRecord()`, `closeTitleCard()`
    and `spoke(news)`.
  - `HomeViewState` gains `Celebration`, `CelebrationHaptic`, `UndoOffer`, `TitleCard` and `SpokenNews`, `Loaded`'s new
    fields, and `SkillMark.rises`; `HomeSheet.isRecording` goes (§3).
  - `HomeContentMaker` gains the marks' holds and the title card (§5).
  - `HomeViewModel` (§4).
  - `UndoOfferTime.kt` (§4).
  - The screens: `HomeScreen.kt` (§6's layout); `Celebration.kt` (`CelebrationOverlay`, `CelebrationBadge`, the
    celebration's haptic); `UndoBar.kt`; `OfferCard.kt` (the title card); `HomeNews.kt` (§9); `AdventureList.kt` (the
    offer's item); `SkillMarks.kt` (the rise); `FamilyStage.kt` and `HeroPanel.kt` (the cheers); `HomeSheets.kt`
    (`isSaving`).
- **Two drawables in `:presentation`** (Material Symbols Rounded, weight 400, 24 px, ADR-0092 §5): `symbol_undo` (iOS's
  `arrow.uturn.backward`) and `symbol_error_fill` (`exclamationmark.circle.fill`). The title card reuses
  `symbol_workspace_premium_fill` (the title line's laurel), the badge `symbol_military_tech`, and the bar
  `:designsystem`'s `symbol_check_circle_fill`.
- **`:designsystem`:** `Haptics.kt` with `LocalHapticsEnabled`, a `staticCompositionLocalOf { true }` (iOS's
  `isHapticsEnabled`); `CelebrationBurst.kt` (§6). The showcase draws the burst.
- **`:heroart`:** `HeroAvatar` plays the cheer's haptic (§7). `ChildAvatar` plays none, as on iOS.
- **`:app`:** the container's `homeViewModelFactory` builds `DefaultUndoRecordUseCase(content, store.profiles,
  store.progress, store.standing, photos)` and `DefaultMarkTitleSeenUseCase(store.standing)` into `HomeUseCases`, and
  passes the Undo's time (§4).
- **No Application, Domain or Data change.** `ModuleRules` gains no arrow.

### 2. One flag for every write home makes
- **`Loaded.isSaving`** is iOS's `isCompleting`. It is set while a sheet's save, an Undo or a title card's close runs.
  While it is set, a second write of any of the three does nothing.
- **A sheet is saving** when `sheet != null && isSaving`. The host's `confirmValueChange`, `sheetGesturesEnabled`, Back,
  the scrim and the close button read it as they read `isRecording` (ADR-0099 §5), and the sheet's button waits. So a
  sheet opened while an Undo runs can't be closed, and records nothing, until the Undo ends, as on iOS.
- `selectCard` stays ignored while a sheet saves. While an Undo runs with no sheet open, it opens one (§4).

### 3. The view state
`HomeViewState.Loaded(content, sheet, situationalOpen, isSaving = false, titleCard: TitleCard? = null, celebration:
Celebration? = null, undo: UndoOffer? = null, news: SpokenNews? = null)`. Every read keeps all of them but the title
card, which each read makes again.
- **`Celebration(id: Int, skill: LocalizedText?, badge: LocalizedText?, moment: LocalizedText? = null)`:**
  - `skill` is `Strings.yourPatienceGrew` and its three siblings;
  - `highlight` is `QUEST`, `BOSS` or `MOMENT`, as iOS's;
  - `announcement` joins the three lines with ", ";
  - `haptic(isEnabled): CelebrationHaptic?` is iOS's rule as it is: `null` for a quest, `HEAVY` for a boss, `SUCCESS`
    for a first, nothing when off. The screen maps it (§7).
- **`UndoOffer(id: Int, didFail: Boolean = false)`:** the id is its celebration's. The entry's id stays in the view
  model, and "Saved", "Couldn't undo…" and "Undo" are read where drawn.
- **`TitleCard(titleID, title, level, message)`:**
  - `title` is `Strings.youBecame(name.bilingual())`;
  - `level` is `Strings.level(order)`;
  - `message` is `Strings.youGot(AndList(gear names))`, or `null` when nothing is new;
  - `announcement` is the title, the level with a full stop, then the message (iOS's);
  - `titleID` is the content's id, a `String`, which the close writes.
- **`SpokenNews(text: LocalizedText, celebrationID: Int?, titleID: String?)`:** iOS's (§9).
- **`SkillMark.rises: Int`:** how many times the mark has risen after a celebration.

### 4. The view model
- **The constructor** gains `undoTime: () -> Duration = { 6.seconds }`, read at each offer. The container passes
  `UndoOfferTime.reader(context)`, which reads `UndoOfferTime.of(touchExploration, recommended)`: 6 s, or 15 s while
  touch exploration is on (TalkBack), then never less than `getRecommendedTimeoutMillis(that, ICONS | TEXT |
  CONTROLS)`, so the dad's own "Time to take action" setting holds too. The rule is a pure function, tested on the JVM; the manager is read in `:presentation`, never in the view model,
  which imports no `android.*`.
- **Recording** (ADR-0099 §4, as iOS's):
  - `completeSelectedQuest` and `defeatSelectedBoss` note `departures`, then `record`;
  - `record` returns at once while `isSaving`, then sets it, holds the skill's mark (§5), reads again, closes the
    sheet, and clears `isSaving` in `finally`;
  - on a change, `celebrate(change, skill, badge, visit)`: a new celebration replaces any other (whose mark rises), its
    timer starts, and `undo` is `UndoOffer(celebration.id)` with its timer when `departures == visit` and
    `change.eventID != null`, else `null`.
- **Timers in the view model's scope:** the celebration's 2.2 s (`CELEBRATION_TIME`) and the offer's `undoTime()`, each
  a `Job` cancelled when replaced or withdrawn. They outlive a recreation, so a turned phone neither restarts the
  offer's time (ADR-0061) nor shows a celebration twice. `celebrationFinished(id)` and the offer's timer are private
  and ignore an id that is no longer the current one.
- **`undoLastRecord()`** is iOS's:
  - nothing while `isSaving` or without an offer;
  - otherwise the visit is noted, the offer and its timer go, its celebration is withdrawn (no rise), and `isSaving` is
    set;
  - `useCases.undoRecord.execute(eventID)`, then `takeBack(held)`: the closed set keeps only titles still held, and an
    open card for a title no longer held goes;
  - home reads again (`load().join()`), and an open sheet for the shown child is made again from the new overview;
  - an `Exception` draws the marks at once, and brings back `UndoOffer(id, didFail = true)` with a new timer when
    `undo` is still `null` and `departures == visit`. A `CancellationException` is rethrown. The write itself finishes
    in the use case's `NonCancellable` (ADR-0087).
- **`shows` false:** `departures += 1`, and the offer and its timer go. A celebration stays, its timer stopped; when
  Adventure shows again it plays its whole 2.2 s, as iOS's view task starts again with the tab, so its mark never rises
  where the dad can't see it (ADR-0059 §2). One that begins while Adventure is hidden (a save that ended after he left)
  starts its time only when he is back.
- **The title card:** each read sets `titleCard` from `overview.standing.news` unless its title is in `closedTitles`
  (the session's); only the latest read sets it (the generation, ADR-0098 §3). `closeTitleCard()` does nothing while
  `isSaving`. Otherwise it adds the id to `closedTitles`, clears the card, sets `isSaving` and runs `markTitleSeen`. An
  `Exception` is dropped (iOS's `try?`), a `CancellationException` is rethrown, and `isSaving` clears in `finally`. A
  card that goes, closed or taken down, clears `spokenTitleID`.
- **`spoke(news)`** marks the celebration and the card read (§9).

### 5. The marks wait, then rise
- **The holds are the view model's:**
  - `waiting: Map<Skill, List<Double>>`, each skill's growth before each card it celebrates;
  - `rises: Map<Skill, Int>`;
  - `celebrated: Map<Int, Skill>`, the skill each celebration grew.
- **`HomeContentMaker.make(overview, zone, holds = MarkHolds.NONE)`** draws each mark at `min(waiting first ?: growth,
  growth)`, so a deletion still lowers a waiting mark at once, with its `rises`. `skillMarks(skills, holds)` is public,
  so the view model draws the marks again without reading.
- **Holding, raising and releasing:**
  - `holdMark` runs before the read: the skill's growth from `change.before`, only for a change with an entry;
  - `raiseMark(id)` runs when a celebration ends or is replaced: it drops the oldest wait and counts a rise;
  - `releaseMark(id)` runs when an Undo withdraws a celebration: it drops the newest wait, with no rise;
  - `showSkillMarks()` runs after a rise and after a failed Undo.
- **The screen:** a mark's fill animates to its new level with `tween(1000, EaseInOut)` (iOS's `.easeInOut`, 1 s) only
  when `rises` went up since it was last drawn, and snaps otherwise. The choice is a pure function, tested on the JVM.

### 6. The screen
- **Home's layout:** one `Column` padded by the safe drawing area (the padding moves from the list to it). It holds a
  `Box` with the weight of the rest, and the bar under that box.
  - In the box: the list (ADR-0098 §7), then the celebration overlay and the news node over it, centred and fixed, as
    iOS's overlay is over its scroll view.
  - The bar takes its own room, so the list ends above it and its last card or the title card's button is never under
    it (ADR-0059 §3).
- **`CelebrationOverlay(celebration)`:** `AnimatedVisibility` growing from 0.6 with a fade on iOS's spring (response 0.4,
  damping 0.7, converted as ADR-0095's springs). Inside it:
  - **`CelebrationBadge`:** a column on the surface, `DSShape.card`, padded `l` at the sides and `m` above and below,
    with iOS's bar shadow, at most the width less `m` on each side. The skill line is in headline in `DSColor.xp`. The
    badge is an `IconLabel` with `symbol_military_tech` in `DSColor.boss`, in headline; its icon springs to 1.2 and back
    once per celebration. The text is centred and wraps; there is no glass (ADR-0092). It is one TalkBack node whose
    text is the celebration's announcement.
  - **`CelebrationBurst`** behind a boss's badge, in the boss tint, 10 sparkles, waiting 0.35 s for the sheet to finish
    closing: iOS's ring and sparkles (sizes 14 and 9, the far ones at 0.72, scaling `0.4 + 0.8 · (1 − |p − 0.4|)`,
    turning 90°, fading in over the first tenth and out over the last 40 %), eased out over 0.9 s. It has no semantics
    and takes no touches.
  - Each burst and haptic plays once per celebration id: the last id played is `rememberSaveable`, so a recreation
    while the badge shows plays neither again.
- **The cheers:**
  - `HeroAvatar(cheerTrigger = celebration?.id ?: 0)`.
  - The child shown cheers by `taps + celebration id` (for one child, the only child). Android's stage keeps `selected`
    for TalkBack only among several; the cheer uses `companion.id == selectedChildID`.
  - The trigger's first value starts no cheer (ADR-0094 §5), so a recreation cheers no one.
- **`UndoBar(offer, onUndo)`**, in `AnimatedVisibility` sliding up with a fade on iOS's spring (response 0.35,
  damping 0.8):
  - an `AdaptiveStack`, `m` apart: the message, an `IconLabel` in subheadline (`symbol_check_circle_fill` in `xp` with
    `Strings.saved`, or `symbol_error_fill` in `boss` with `Strings.undoFailed`), taking the rest;
  - then a `TextButton` with `symbol_undo` and `Strings.undo` in headline, in the accent;
  - on the surface, `DSShape.card`, padded `m` at the sides and `s` above and below, with the shadow, at most
    `ReadableWidth`, padded `m` at the sides and `s` below.
  - While `didFail`, the message is a polite live region (ADR-0097 §8's `SheetError`).
- **`OfferCard`**, the item `offer` of home's list, after the child picker and before the world, while `titleCard` is
  set:
  - a column on the surface, `DSShape.card`, padded `m`, `s` apart;
  - an `IconLabel` with `symbol_workspace_premium_fill` and the title in headline;
  - the level in subheadline, primary;
  - the message in subheadline, secondary;
  - then Material's `Button` with `Strings.nice` in subheadline at its own width: iOS's `.glassProminent` in an
    `AdaptiveStack`, ready for a decline button (3.1b, 4.4b).
  - It fades in and grows from 0.95 with `animateItem()`. Its texts are one TalkBack node; the button is its own.
- **Font scale:** no cap. The badge wraps, the bar stacks from 1.5 (`AdaptiveStack`), and the card wraps.

### 7. Haptics
- **Compose's `LocalHapticFeedback`**, never `Vibrator`. It is the platform's haptic call, which the guide says needs
  no `VIBRATE` and honours the phone's touch feedback setting. A test provides its own to record what plays. Nothing
  enters the merged manifest, and `:app:checkMergedManifest` would fail on a `VIBRATE` line.
- **Behind `LocalHapticsEnabled`** in every place. The root provides it from the preferences with the switch (2.9b);
  until then it is its default, on, the preference's default.
- **What plays:**
  - the dad's cheer plays `VirtualKey` once per cheer that starts (a tap, or a raised trigger), from `CheerState`'s
    start, so a tap during a cheer plays nothing;
  - a celebration plays `CelebrationHaptic` mapped: `HEAVY` (a boss) and `SUCCESS` (a first, 2.6d) both to `Confirm`,
    "the confirmation or successful completion of a user interaction", and nothing for a quest, whose cheer already
    played;
  - the title card, the bar and "Couldn't save" play nothing.
- Android names haptics by what happened, not by weight: iOS's heavy and success both become its "confirm", their
  strength the phone's.

### 8. Animations off
"Animations off" is `MotionDurationScale` at 0 (ADR-0095 §7), read in effects only.
- The burst draws nothing, as iOS under Reduce Motion.
- The badge and the bar appear and go at once; Compose ends every animation on its first frame at scale 0.
- The badge's icon doesn't spring.
- The marks change with no rise.
- The cheers show at once for 450 ms (ADR-0095).

The celebration's 2.2 s and the offer's time don't change.

### 9. TalkBack
- **The news is iOS's `SpokenNews`, made by the view model** into `Loaded.news`:
  - the celebration if not yet spoken, then the title card's announcement if not yet spoken, joined by ". ";
  - `null` while a sheet is open, and when both have been spoken.
- **`HomeNews`, one node in home's overlay, a polite live region,** always composed while home is loaded:
  - 600 ms after a news arrives, its text becomes the news and `spoke(news)` is called;
  - it keeps the text for 3 s, then has none, so TalkBack reads one change and doesn't stop on an empty node.
  - It sits outside the lazy list, so a title card scrolled away is still heard, and the card and the celebration are
    heard together.
- **No `announceForAccessibility`:** Android 16 deprecates it (Context).
- **"Couldn't undo"** is the bar's live region (§6). The badge and the title card are read as nodes when the dad moves
  to them.

### 10. Strings and icons
- **No new string** (Context). Nothing in `names.json` changes.
- **Two drawables** (§1).

### 11. Tests
- **On the JVM**, over the real use cases on `:application`'s doubles (`ControlledRecording` gains a controlled Undo
  that can fail or hold its next run, and a mark-seen that can fail), the timers in virtual time:
  - **`HomeCelebrationTests`** ("HomeViewModel, celebrations and title cards"), iOS's `skillGrew`, `hapticsOn`,
    `hapticsOff`, `titleCardAppears`, `titleCardWithoutGear`, `titleCardCloses`, `undoReturnsToBefore`,
    `closedCardComesAgainAfterUndo`, `undoOnlyTheLast`, `undoKeepsACardClosedForATitleStillHeld` and
    `closingTakesItsTurn`, plus Android's own: a celebration ends after 2.2 s, and a newer one keeps its own time.
  - **`HomeUndoTests`** ("HomeViewModel, undo offers"), iOS's `leavingForTheTimelineEndsTheBar` (on `shows` false),
    `leavingWhileAQuestSavesOffersNoUndo`, `leavingWhileAnUndoFailsOffersItNoMore`,
    `undoForgetsTheClosedCardWithoutAReload`, `undoTakesTheOpenCardWithoutAReload` and
    `staleLoadKeepsAClosedCardClosed`, plus Android's own:
    - the offer lasts `undoTime()`, and a failed offer starts its time again;
    - a card opened during an Undo is made again from its read;
    - an Undo cancelled with the scope isn't shown as a failure.
  - **`HomeSkillsTests`** gains `eachCardGrowsItsSkill`, `markWaitsForTheCelebration`, `undoReturnsMarkAndLevel`,
    `undoAfterTheRiseLowersAtOnce`, `failedUndoShowsTheGrowthAtOnce`, `deletionLowersAWaitingMark` (through a read
    after a deletion in the store), `riseAsTheBadgeGoes`, `twoQuickCardsRiseOneAtATime` and
    `replacedCelebrationStillRises`.
  - **`HomeSpokenNewsTests`** ("HomeViewModel, what TalkBack hears"): `nothingNew`, `celebrationAndTitleTogether`,
    `onlyTheCelebration`, `onlyTheCard`, `waitsForTheSheet` and `heardAgainAfterAnUndo`.
  - **`HomeViewModelTests`** gains `undoesCompletion`, `undoExpires` and `undoDuringSave`.
    **`HomeWhenThingsGoWrongTests`** gains `secondCelebrationOutlivesTheFirst`, `failedUndoSaysSoAndOffersItAgain` and
    `failedUndoLeavesAnOpenSheetAlone`. **`HomeSheetChildTests`** gains `undoKeepsTheSheetsChild`.
  - **`HomeSheetTests`** moves to `isSaving`: a sheet opened while an Undo runs can't be closed and records nothing
    until it ends.
  - **`UndoOfferTimeTests`:** 6 s; 15 s with touch exploration; the recommended timeout when longer. The mark's
    animate-or-snap rule has its own test.
- **Instrumented, by hand on `spike36`** (`:presentation`, `:designsystem` and `:heroart`'s
  `connectedDebugAndroidTest`):
  - **`HomeCelebrationDeviceTests`**, on `HomeScreen` with a recording `HapticFeedback` provided:
    - the skill line, and a boss's badge;
    - no text containing "XP", "Level up" or the next title;
    - a boss plays `Confirm` and a quest nothing, with `LocalHapticsEnabled` false nothing;
    - a recreation (`StateRestorationTester`) plays nothing again;
    - the burst only with animations on.
  - The bar's "Saved" and "Undo", the tap recorded, and "Couldn't undo…" a polite live region; at a font scale of 2
    the bar stacks and the list ends above it.
  - The title card's title, level, message and "Nice", the tap recorded, and its place before the world.
  - The news node: a polite live region with the joined text after 600 ms, none while a sheet is open, and empty
    after 3 s.
  - `HomeSheetDeviceTests` moves to `isSaving`.
  - **`:heroart`:** a tap on the dad plays `VirtualKey` once, a tap during the cheer nothing, a raised trigger plays
    it, `LocalHapticsEnabled` false plays nothing, and `ChildAvatar` never plays.
  - **`:designsystem`:** the burst draws nothing and has no semantics with animations off; `LocalHapticsEnabled` is
    on by default.
- **`ui-check-android`:** see §13.
- **As built in 2.6c-i** (the model): the JVM cases above are in five suites, not the ones the list names:
  `HomeCelebrationTests` (13), `HomeUndoTests` (14: the offer, its time, a failed and a cancelled Undo, leaving, the
  card opened during an Undo, the title cards an Undo takes, a late read, a sheet left alone by a failed Undo, a sheet
  for the other child), `HomeSpokenNewsTests` (6), `HomeSkillsTests` (ten new: the marks' waits and rises, each
  skill's own, a celebration waiting while Adventure is hidden, whether it began before he left or after) and
  `UndoOfferTimeTests` (3); `HomeSheetTests` reads `isSaving`. The mark's animate-or-snap rule and the instrumented
  suites come with the screens (2.6c-ii). `HomeSheetDeviceTests` shows a sheet saving through `Loaded.isSaving`.

### 12. Privacy
- **What the build does changes, and nothing it holds or links:**
  - home's Undo deletes the entry just recorded, and may move back which title card was closed last;
  - closing a title card writes which one was closed (`seen_title_id`, a column since 2.2a);
  - haptics go through the platform's view, with no permission;
  - the accessibility timeout is read, not stored.
  - No field, permission, component or library is new. The allow-list and `releaseRuntimeClasspath` stay as they are.
- **`docs/play/data-safety.md` version 10** and **both privacy pages** (`web/privacy`, `web/el/privacy`) say so in the
  pull request whose build first does it (2.6c-ii, or the one pull request): an entry can be undone right after it is
  recorded, which deletes it, and the app keeps which title card was closed last.

### 13. Pull requests and size
- **One pull request: about 2,900 lines,** about 1,300 of code and 1,600 of tests, more than 2.6b's 2,100.
- **Recommended, two:**
  - **2.6c-i, the model** (about 1,550 lines): `HomeUseCases`, `HomeViewState`, `HomeContentMaker`, `HomeViewModel`,
    `HomeActions`, `UndoOfferTime`; `HomeSheets.kt` and `HomeSheetDeviceTests` moved to `isSaving`; the container;
    §11's JVM tests; `docs/ROADMAP.md`; this record and its index row. Nothing new is drawn: a mark waits 2.2 s, then
    changes at once. It runs `./gradlew check` and `:presentation:connectedDebugAndroidTest`.
  - **2.6c-ii, the screens** (about 1,350 lines): `:designsystem`'s `Haptics.kt` and `CelebrationBurst.kt`;
    `:heroart`'s cheer haptic; `Celebration.kt`, `UndoBar.kt`, `OfferCard.kt`, `HomeNews.kt`, `HomeScreen.kt`,
    `AdventureList.kt`, `SkillMarks.kt`, `FamilyStage.kt`, `HeroPanel.kt`; the two drawables; the device tests;
    `data-safety.md` and both privacy pages. It runs `check` and the three modules' `connectedDebugAndroidTest`.
- **`ui-check-android`** draws a phone in light and dark, `el` and `en`, at a font scale of 2, and the rail on a wide
  window, with the busy family:
  - a quest (the badge, the dad and Νίκος cheering, the mark waiting, then rising; "Saved · Undo" under the list, above
    the tab bar), then Undo (the footnote, the mark and the title as before, at once);
  - a boss (the burst, the badge);
  - a fresh family's first quest bringing the title card ("You became “New to the journey”." with its level and the
    mug), and "Nice";
  - turning the phone with the bar shown (it stays, no second burst);
  - another tab and back (the bar gone);
  - animations off (no burst, no rise).

### 14. What 2.6c leaves
- **2.6d:**
  - a first's celebration (3.2 s, the legendary burst, `star`, `SUCCESS`), waiting for its sheet to close;
  - the moment sheet's own Undo, `undoMoment` and `deleteMoment` as two actions, a moment deleted on home ending the
    bar;
  - the open sheet's last journal made again after an Undo.
- **2.7:** the timeline's deletions, on another tab, so they never meet the bar.
- **2.9b:** the haptics switch, and the root providing `LocalHapticsEnabled`.
- **3.1b and 4.4b:** the reminder and film offers, waiting behind the title card in `OfferCard`'s place, offered once
  it closes.
- **3.2:** a link waits while `isSaving`.

## Risks
- **Coroutines:**
  - every state change runs on `Main.immediate`;
  - the timers are jobs in the view model's scope, cancelled when replaced, withdrawn or cleared;
  - `isSaving` clears in `finally`;
  - a cancelled write is rethrown, never shown as "Couldn't undo", and the use cases finish their writes in
    `NonCancellable` (ADR-0087);
  - only the latest read sets the title card, so a late read can't bring back a card closed meanwhile
    (`staleLoadKeepsAClosedCardClosed`).
- **One state for many things:** a read that rebuilt `Loaded` from the content alone would drop the celebration, the
  offer or `isSaving`. Every read copies them, and the JVM tests read with each set.
- **TalkBack and live regions:** the platform documents announcing *changes*. The news node exists before its text
  arrives, so its text is a change. Whether TalkBack reads a live region outside the focused window (the sheet still
  hiding) is why the text waits 600 ms after the sheet has gone. The device test checks the semantics; the owner hears
  it on a phone, as `spike36`'s image may lack TalkBack.
- **Haptics:** what `Confirm` and `VirtualKey` feel like is the phone's; the emulator plays none. The owner feels them
  on his phone. The system's touch feedback switch turns them off whatever the app says.
- **The undo time** reads `AccessibilityManager` at each offer, on the main thread, a cheap system call.
- **Room:** no schema change. The writes are the use cases' (2.1b, 2.2a).
- **API availability:** nothing above minSdk 33. `getRecommendedTimeoutMillis` is API 29; `HapticFeedbackType.Confirm`
  and `VirtualKey` are Compose 1.8.0, below the BOM's 1.13.0.
- **ADR-0006:**
  - no XP, level-up or next title in the celebration or the bar (the device test looks);
  - the title card plays no haptic;
  - an Undo takes back only the dad's own last tap;
  - nothing counts down on screen: the bar shows no timer.

## Rejected
- **`View.announceForAccessibility` or a `TYPE_ANNOUNCEMENT` event:** deprecated by Android 16, the app's targetSdk.
- **A live region on the title card in the list:** a lazy list doesn't compose a card scrolled away, and composes it
  again when it comes back.
- **The badge alone as the live region:** a title card with no celebration (home's first read of a launch) would go
  unheard, and the two would cut each other off.
- **The timers in the composition, as iOS's `.task`:** a recreation would restart the offer's time and replay the
  celebration.
- **`Vibrator` and `VibrationEffect`:** they need `VIBRATE`, a manifest line and the privacy papers, and the guide calls
  them often too loud.
- **`LocalView.current.performHapticFeedback` directly:** the same call, with no seam for a device test to record it.
- **`LongPress` for a boss's heavy impact:** it names a gesture the dad didn't make, and Android chooses haptics by
  what happened. It stays one line away if the owner prefers the heavier feel.
- **Reading the haptics preference now:** nothing can change it before its switch (2.9b).
- **`HomeSheet.isRecording` kept beside a private flag for the Undo and the close:** a sheet opened during an Undo would
  show a button that does nothing.
- **Material's `SnackbarHost` for the bar:** it floats over the content, where ADR-0059 §3 gives the bar its own room,
  with durations of its own.
- **Glass on the badge:** Android draws no glass (ADR-0092).

## Deferred
- §14's rows.
- **The boss's haptic:** the owner chose `Confirm` (2026-12-03); he feels it on his phone with 2.6c-ii.

## Verification status
2.6c-i (the model) is built: `./gradlew check` and `:presentation:connectedDebugAndroidTest` green on `spike36`
(2026-12-03).

2.6c-ii (the screens) built on 2026-12-03: `./gradlew check` green. On `spike36`, `:designsystem` (22),
`:heroart` (26) and `:presentation` (66) `connectedDebugAndroidTest` pass, with `CelebrationBurstDeviceTests`,
`HapticsDeviceTests`, `CheerHapticsDeviceTests` (5) and `HomeCelebrationDeviceTests` (11). On the JVM, `BurstFrameTests`
and `MarkChangeTests` (the mark's animate-or-snap rule) pass. `ui-check-android` drew a phone in light, in dark for colour, English at font scale 2 and the rail on a 2560×1600
window, with the busy family: a quest's badge and "Saved · Undo" in its own room above the tab bar, an Undo putting the
footnote back at once; a boss's burst; the bar kept through a turn with no second burst, and gone after another tab;
no burst with animations off; the title card before the world, gone with "Nice"; the bar stacked at font scale 2.
Not caught on screen: the cheers and the mark's rise, the hero being scrolled away above the cards (the JVM tests and
`MarkChangeTests` hold the rule); a fresh family's first title card (the busy family's card was drawn instead).

As built in 2.6c-ii, beside §6, §7 and §11:
- **The haptic of a celebrated cheer is home's, not the avatar's** (beside §7): the hero is a lazy item, gone from
  the composition once scrolled away, where iOS's stays in a plain stack and still plays. So `CelebrationOverlay` plays
  the cheer's `VirtualKey` for a quest and `Confirm` for a boss (instead of the cheer's tap, which it supersedes), once
  per id, the hero on screen or not. `HeroAvatar` plays `VirtualKey` for each cheer that starts (`CheerState`'s
  `onStart(byTap)`), a triggered one only with `hapticOnTrigger`, which home's stage turns off and onboarding's hero
  picker keeps on; `ChildAvatar` passes none. So §1's and §7's "the dad's cheer plays" hold for a tap, and for home's
  celebrations through the overlay.
- **The last id played** goes back to none once no celebration shows, so a new view model's ids (after process death)
  play again; a recreation while the badge shows still plays nothing. The badge's icon bounces only with its burst.
- **The badge has a hairline edge** (the secondary text at 0.25): in dark its surface is the cards' own and the
  shadow doesn't show (`ui-check-android`).
- **The news node** empties before each news, so the same text twice is still a change.
- **The burst and the haptic once per id:** `CelebrationOverlay` saves the last id played (`rememberSaveable`) and keeps
  the id bursting in plain `remember`, so the burst draws for the celebration that started it and not again after a
  recreation. A new view model's ids start again at 1, so the check is equality, never "greater than".
- **The badge's and the bar's shadow** is Compose's `dropShadow` with the hero ink at 0.15, radius 12, 4 dp down
  (`floatingShadow`), iOS's shadow; `iosSpring(response, dampingFraction)` converts iOS's springs as ADR-0095's do.
- **The bar's message** is its own row, the icon tinted and the text in the primary, as iOS's `Label`, since
  `IconLabel` draws both in one colour.
- **The title card** grows from 0.95 on a spring of its own the first time it shows (a saved flag, so scrolling it
  away and back doesn't grow it again); `animateItem()` fades it in and out.
- **The news node** is 1 dp, so TalkBack counts it as on screen; its text is its content description.
- **The device tests** for the burst with animations on and off are `:designsystem`'s, not `HomeCelebrationDeviceTests`'.
- The drawables' paths are the SVGs' own, in a group moved down by the viewBox's −960.

To check on a phone:
- `./gradlew check` green; the three modules' instrumented suites on `spike36`.
- On a phone: the boss's haptic and the dad's cheer; none with the system's touch feedback off; TalkBack hearing "Your
  care grew. You became “New to the journey”. Level 1. You got: Mug." once, and "Couldn't undo" on a failure.
- Turning the phone with the bar shown: the offer's time runs on, with no second burst or haptic.

Read on 2026-12-03:
- developer.android.com:
  - the haptics guide ("Add haptic feedback to events");
  - `HapticFeedbackConstants`;
  - Compose's `HapticFeedbackType` and `LocalHapticFeedback`;
  - Android 16's behaviour changes for all apps (accessibility announcements deprecated);
  - Compose's `LiveRegionMode`;
  - `AccessibilityManager` (`getRecommendedTimeoutMillis`, `isTouchExplorationEnabled`).
- Material Symbols Rounded on `fonts.gstatic.com`: `undo` and `error` (filled).

No Apple API is involved: iOS doesn't change.

## Consequences
- **Android celebrates what the dad did, as iOS does:**
  - the skill that grew, a boss's badge and burst, the dad and the child cheering;
  - a haptic that asks for no permission;
  - the mark rising only once the badge has gone.
- **A wrong tap is taken back whole** for a few seconds, longer with TalkBack or the phone's accessibility timeout,
  and never once the dad has left Adventure.
- **A new title has its calm card,** closed for good with "Nice", heard once with TalkBack.
- **Home's writes take turns through one flag,** as iOS's do.
- **The privacy pages say an entry can be undone** and the last title card closed is kept.
