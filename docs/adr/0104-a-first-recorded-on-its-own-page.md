# ADR-0104: A first is recorded on its own page: a tap on the grid opens it, one Save records it with its date, photos and note, and home's bar offers the Undo

**Status:** Accepted (2026-12-04; proposed 2026-12-04). The owner asked for it after trying ADR-0042's two steps, in three turns on one
branch: step 1 asked the date and step 2 asked it again; then no ✓ on the grid, a tap opening the first's page, and
nothing recorded until its Save; then "clean up what isn't needed, like the undo at that moment, and put the undo
after the save". The architect decided the rest. Changes:
- **ADR-0042 §5:** firsts are no longer two steps. The grid has no date, line or ✓; the page records the first. Its
  heading and line, "Not now", the in-sheet Undo and the celebration's wait go. A new first's question has no Save.
  Recording takes the first's note and photos.
- **ADR-0021 §3** (as ADR-0042 changed it): a first's Undo is on home's bar again, after its Save.
- **ADR-0043 §6:** a first's page has no heading. It splits only while it has a photo.
- **ADR-0050 §1–§2:** "a first's step 2" is now a first's page. A new first's page asks with Discard and Keep editing
  only, since its Save records. Its back button asks too.
- **ADR-0055 §3:** one Undo offer, on home's bar, a first's included. The sheet's Undo goes, with `undoMoment` and
  step 1's own swipe modifier.
- **ADR-0101 §1:** there is no step 1. A new first's page opens with no photo, so its photos date it until the dad sets
  the date there.
- **ADR-0100 §14:** on Android too, no in-sheet Undo or `undoMoment`; a first's celebration plays at once after its
  Save, and home's bar offers its Undo (§8).
- **ADR-0103 §11, §13:** Android's 2.6d-iii builds the same (§8). Three names leave `names.json`.

## Context
- **As built (ADR-0042 §5):**
  - Step 1 is the grid of firsts. ✓ records the first at once, with its XP.
  - The same sheet then moves to step 2: "Saved! Want to keep something more?" and its line, then photos, a note, the
    date, Save, "Not now", and "Saved · Undo" in the sheet.
  - Home's celebration waits for the sheet to close (`pendingMomentCelebration`, `sheetDismissed()`).
  - Step 2 saves through `UpdateMomentUseCase`, a second write.
- **Why the first was recorded at step 1:** so closing could never lose it. With nothing recorded before Save, the
  only thing to lose is what the dad changed on the page, and ADR-0050's question already guards that.
- **Recording can already take a note and photos.** `ProgressRecorder.record(_:childID:date:journal:)` passes them to
  `EventRecorder.record`:
  - It checks the rules (the first is offered, its day, at most five photos) before any photo is written.
  - It writes the photos first, then the event.
  - If the event can't be written, or the first was captured meanwhile (`addUnlessRecorded`), it deletes the photos.
  - Quests and bosses record this way. Capture passes `JournalInput.empty`.
  - A crash between the photos and the event leaves files that the launch sweep removes (ADR-0048 §6).
- **Picked photos stay in memory until Save** (`PhotoDrafts`, ADR-0042 §3). A page closed without saving wrote nothing.
- **ADR-0050 §2:** the question never records. `UnsavedChangesGuard` takes `onSave: nil` where saving would record (a
  quest, a boss).
- **ADR-0050's "My family"** keeps the system's back button and its swipe while nothing has changed. Once something
  has, it shows its own back button, which asks first.

## Decision

### 1. The grid, then the first's page, in one sheet
- The "+" and the empty prompt open the grid: the firsts offered at the child's age and not yet captured (ADR-0053 §3).
  Its title is the child's name, with Close. There is no ✓, no line, and no selected tile.
- **A tap on a first pushes its page** onto the sheet's `NavigationStack`, with the system's back button to the grid.
  Nothing is recorded by the tap.
- A recorded first (from home's card, a link or the timeline) opens its page as the sheet's root, with Close, as it
  does now.

### 2. One page for a new first and a recorded one
- The page is `MomentDetailsStep`: photos, the note, the date row, and Save. The first's emoji and name are the inline
  title. There is no heading, no line and no "Not now".
- **A new first:**
  - Dated now, the instant the page opens.
  - Its range runs from its earliest day to now (`UnlockRules.earliestDay`, ADR-0078 §4). Before the birth, a first
    before birth has no lower bound (ADR-0053 §3).
  - It has no photo, so its photos date it until the dad sets the date himself (ADR-0101 §1–§6, unchanged).
  - It has no Delete.
- **A recorded first:** as now. The range runs from the earlier of its earliest day and its own day, to now. Photos
  date it only while it has none. It has Save and Delete.
- **On an iPhone Duo half-open like a laptop** (ADR-0043 §6), the page splits only while it has a photo: its cover
  above the fold, the rest below. Without a photo it is one column, so the upper half never shows an empty frame
  (ADR-0043 §5).

### 3. Save records a new first, in one write
- `CaptureMomentRequest` gains `journal: JournalInput`, with no default. Capture passes it to the recorder in place of
  `.empty`.
- So the first, its day, its note and its photos are written as a quest's are (Context): all or nothing.
  - A refused first (not offered, a day out of range, a future date, too many photos) writes no photo.
  - A first captured meanwhile, or a failed event write, deletes the photos written for it.
- **If Save fails,** the page stays with "Couldn't save. Please try again." and everything the dad entered.
- `UpdateMomentUseCase` is only for recorded firsts.
- `ProgressChange.moment` goes. Only step 2 read it, and the page now knows its first.

### 4. After Save, as after a quest
- The sheet closes. Home celebrates at once with the first's name and the legendary tint, for 3.2 s.
- Home's bar offers "Saved · Undo" (6 s, 15 s with VoiceOver). It is the last card's offer and replaces any older one.
- Undo is the bar's `undoLastRecord`. It takes the first back with its photos, and the title it brought (ADR-0055 §3),
  and withdraws its celebration.
- The bar's other rules don't change:
  - its offer ends on leaving for another tab, or on deleting a moment opened on home;
  - a failed Undo says so on the bar (ADR-0050 §5);
  - no offer is made for a visit he has left.
- The celebration no longer waits for the sheet to close. A quest's plays as its sheet slides away. The moment's had to
  wait only because its sheet stayed open after recording.

### 5. Ways out (ADR-0050)
- **The grid:** Close and the swipe close it silently. It holds nothing.
- **A new first's page with nothing changed:** the system's back button and its edge swipe return to the grid
  silently, and the swipe down closes the sheet silently. Picking a first is not a change: nothing was recorded, and
  nothing the dad wrote is lost.
- **A new first's page with something changed** (photos, the note, the date, or photos still arriving):
  - The system's back button is hidden, and its swipe with it. A back button named after the child takes its place
    and asks first. This is "My family"'s pattern, with no new string.
  - The sheet can't be swiped away.
  - The question offers **Discard and Keep editing, no Save**: saving a new first records it, with its XP, so only the
    page's own Save does that (ADR-0050 §2, ADR-0006 rule 1). Discard returns to the grid.
- **A recorded first's page:** as now. Close asks with Save, Discard and Keep editing.
- **While saving,** nothing closes or goes back.
- **A link waits** while the page holds changes or saves (ADR-0050 §4). Otherwise it closes the sheet, and nothing is
  recorded.

### 6. What goes
- **Strings,** el and en in `Localizable.xcstrings`, and their entries in `android/strings/names.json` (ADR-0085):

  | Key | Android name |
  |---|---|
  | "Next, if you like: photos or a few words." | `next_photos_or_words` |
  | "Saved! Want to keep something more?" | `saved_keep_more` |
  | "Photos or a few words, now or whenever you like." | `photos_or_a_few_words` |

  "Not now" stays: the film offer uses it. "Save", "Saved", "Undo", "When did it happen?" and "Couldn't undo. Please
  try again." stay too.
- **Code:**
  - `MomentChoice`, with its `nextLine` and `saveTitle`; `MomentCapture.Step`.
  - `MomentDetails`: `isNew`, `heading`, `line`, `notNowTitle`, `undoOffer`.
  - `MomentDetailsStep`: `Undo`, the in-sheet `UndoBar` and its motion, the "Not now" button, the header.
  - `MomentChoiceStep`'s selection, ✓, line, error and swipe modifier.
  - `HomeViewModel`: `captureMoment(firstID:)`, `saveMomentDetails`, `undoMoment()`, `momentUndoExpired(id:)`,
    `sheetDismissed()` and `pendingMomentCelebration`.
  - `ProgressChange.moment`.
- **From this branch's first draft:** `dateSetByHand`, `MomentOption.date(for:)` and step 1's range. Each is already
  gone.

### 7. Where the code goes

| Layer | Changes |
|---|---|
| Domain | nothing |
| Application | `CaptureMomentRequest.journal`; `DefaultCaptureMomentUseCase` records it; `ProgressChange.moment` and its lookup in `ProgressRecorder` go |
| Data | nothing: the photo store and the repositories are written as for a quest |
| Presentation | `MomentDetails.entry` (`.new(firstID:)` or `.recorded(momentID:deletion:)`) and `id`; `MomentCapture.firsts: [MomentOption]?` and `page: MomentDetails?`; `MomentsFormatter` builds a new first's page; `HomeViewModel.pickFirst(id:)`, `backToFirsts()` and `saveMoment(date:note:photos:)`; `celebrate` takes a moment's title; `MomentSheet` pushes the page; `MomentDetailsStep` knows whether it closes the sheet or goes back; `TimelineEditor.id` is the page's `id` |
| App | nothing: `AppContainer` builds the same use cases |

### 8. Android (2.6d-iii, ADR-0103 §11)
2.6d-iii builds it this way from the start:
- **The step's state:** `MomentStep.Choice` holds only the firsts. `MomentStep.Details` holds the page: a new first by
  its id, or a recorded one with Delete. It also holds `EntryDateDraft`, opened at now for a new first. There is no
  Undo in it.
- **The view model:**
  - `pickFirst(firstID)` and `backToFirsts()`.
  - `saveMoment()` records a new first through `CaptureMomentUseCase` with its `JournalInput(note, photos)`. Kotlin's
    `CaptureMomentRequest` gains `journal`, as Swift's does, and `ProgressChange.moment` goes. Then the sheet closes,
    the celebration plays at once, and home's bar (ADR-0100) offers the Undo. `celebrate` takes the first's name, for
    the first's 3.2 s (ADR-0103 §11).
  - A recorded first saves through `UpdateMomentUseCase`.
  - `captureMoment(firstID, date, dateSetByHand)`, `undoMoment()` and the in-sheet `UndoBar` aren't built.
- **The screens:**
  - Step 1 is the grid alone: no "When did it happen?", no line, no ✓.
  - The page has no "Saved! Want to keep something more?", no line and no "Not now".
- **Ways out,** as iOS's §5: a new first's page has no Close of its own, only Back to the grid; the grid has Close.
  - Back (the top bar's arrow and the system's Back) goes to the grid; the scrim and a swipe close the sheet.
  - Each asks while something would be lost (ADR-0103 §10). On a new first's page the question offers Discard and
    Keep editing only. Discard does what the way out was going to do: after Back it returns to the grid, after the
    scrim or a swipe it closes the sheet.
- **Strings:** the three names in §6 leave `names.json` in this PR. No Kotlin uses them yet.
- **Tests,** brought in line with Swift's in 2.6d-iii: `UndoSequencesTests` loses `CARD_IN_SHEET`, `UNDO_SHEET` and
  `CLOSE_SHEET` for a second card (`BIG_CARD`) and runs up to 6 steps; `TwoPlayersUseCaseTests`' capture test reads
  the stored event (`captureIsHis`); `MomentUseCaseTests` gains `capturesWithJournal`, `refusedCaptureWritesNoPhoto`
  and `repeatedCaptureKeepsNoPhoto`, and its helper records in one capture; `RecordingUseCases.kt`'s KDoc and
  `SampleFamilyActivity` follow the new request.

### 9. Strings and privacy
- No new string.
- **Privacy:** nothing new is stored, read or sent. The note, the photos and the date are a first's existing fields,
  only written in one Save. Photos picked for a page that is never saved are never written. No framework, Info.plist
  key, permission or required-reason API is added. Neither privacy manifest nor page changes (ADR-0051), and on
  Android neither the allow-list nor `data-safety.md` does (ADR-0083 §7).

## Risks
- **Swift 6:** nothing new crosses an actor.
  - `JournalInput` is `Sendable`. The photos' `Data` goes to the use case without being copied, as a quest's does.
  - The navigation binding's setter calls the `@MainActor` view model.
- **SwiftData:** no schema or stored field changes. A first's write is the quest's (`addUnlessRecorded`).
- **iOS 26 APIs** (Verification status):
  - The page's own back button hides the system's, so its edge swipe should stop too. Apple's page doesn't say so.
    "My family" relies on it (ADR-0050), and `ui-check` tries it.
  - `interactiveDismissDisabled` set on the pushed page must hold the sheet. Apple's page allows any view in the sheet,
    and `ui-check` tries it.
- **ADR-0006:**
  - XP comes only from the dad's Save.
  - The question never records.
  - Nothing asks for a photo or a note.
  - Nothing remarks on a page closed unsaved.
  - The date has no expected age.
- **A first the partner captured while the page was open** can't be saved: "Couldn't save. Please try again." stays,
  with his note and photos on the page. Rare (two parents on the same first within minutes); a message of its own is
  for a later change.
- **A dad who thinks the tap recorded the first** finds it still in the grid next time. He has lost a tap, nothing he
  wrote.

## Rejected
- **Recording at the tap and dating on the page** (this ADR's first draft): the owner asked to record only at Save.
- **Capture, then `UpdateMomentUseCase`, on one Save:** a failure between the two writes leaves a first without what
  the dad chose, celebrated and offered for Undo from a half-saved page. One write is how quests and bosses record.
- **Save in a new first's question:** it would record, with XP, from a question (ADR-0050 §2).
- **Close beside Back on the pushed page:** two ways out of one page, with different ends. The grid has Close, and
  the swipe down closes the sheet when nothing would be lost.
- **Swapping the grid for the page in place,** with a back button of our own: it loses the system's back button, its
  swipe and VoiceOver's escape, for nothing.
- **An Undo in the sheet:** the owner asked for it after Save, on home.
- **A heading for a new first's page,** to fill the upper pane: it would only repeat the title.

## Consequences
- **Tapping a first opens its page, and Save is the one thing that records.** He can add nothing and save a first with
  only its date. Nothing asks for more.
- **The ADR-0042 concern is gone:** a first dated today with nothing to say so. Its date row is on the page he saves.
- **One write per first.** The timeline, the widget and the film never see a first whose photos are still to come.
- Home shows a first's celebration and Undo just as it shows a quest's.
- **Tests:**
  - `UndoSequencesTests` loses the sheet's steps.
  - The moments, celebration and Undo suites are rewritten for the page.
- **Snapshots (paused):** the grid and a new first's page are drawn when they come back. The fixture records each
  first in one capture.

## Verification status
Apple's documentation, read on 2026-12-04:
- **`navigationDestination(isPresented:destination:)`:** iOS 16+, "Add this view modifier to a view inside a
  `NavigationStack`". Not inside a lazy container: it goes on the grid's scroll view, not in its `LazyVGrid`.
- **`interactiveDismissDisabled(_:)`:** iOS 15+. It may be applied to "any view in the sheet's view hierarchy".
- **`navigationBarBackButtonHidden(_:)`:** iOS 13+. It is silent on the edge swipe (Risks).
- **`ButtonRole.close`:** iOS 26+.

To try in the simulator (`ui-check`):
- With a change on a new first's page, neither the edge swipe nor the swipe down leaves it.
- With none, both do, silently.
- After Save, home's celebration and bar.
- The page on the Duo's fold, with and without a photo.
