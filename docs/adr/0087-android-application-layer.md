# ADR-0087: Android's Application layer: ports of suspend functions that grow with their callers, use cases as `fun interface`s, errors as values in one exception, and a write that has started finishes

**Status:** Accepted (2026-11-29; proposed 2026-11-29). The architect drafted it for Android PR 2.1a (`android-plan.md` §5, Phase 2: "ports,
fakes, `ProgressRecorder`, the three recording use cases"), the first Application PR on Android. The plan is
`android-2.1a-plan.md`, in the owner's planning notes, outside this repository. Android PR 2.1b (undo and delete,
`android-2.1b-plan.md`) widened §4 to a deletion and an Undo while it was still Proposed. Android PR 2.1c (the screen
queries, `android-2.1c-plan.md`) added §7 and moved the doubles to test fixtures (§6), also while Proposed. Android PR
2.1d (profile, family, wardrobe, edits, start over and the sweep, `android-2.1d-plan.md`, in two pull requests, 2.1d-i
and 2.1d-ii) widened §1, §2, §4, §5 and §6 and added §8, still while Proposed; the code for §4's edit and start over,
§5's `EntryPhoto` and §8 lands with 2.1d-ii.

It changes one accepted ADR, and only in how far a word reaches: ADR-0084 §3 records "every query", and §6 says which
queries that is. It says how six of them are written in Kotlin:
- ADR-0007's ports and use cases;
- ADR-0028 §1's screen queries, whose reads run one after another (§7);
- ADR-0030 §8's start over and ADR-0048 §6's orphan sweep, as what Android's stores must delete and keep (§8);
- ADR-0042 §1's rule that no photo outlives a failed save;
- ADR-0084 §2's "the standard library, coroutines and `java.time` only" for `:application`.

## Context
- **What Android has:** `:domain` holds the ported rules (Phase 1). `:application` holds only `AppLink`. Phase 2 ports
  the Swift `Application` target in four PRs: 2.1a recording, 2.1b undo and delete, 2.1c queries, 2.1d edits. About 50
  use cases and 15 ports follow the conventions the first PR sets.
- **What the Swift core does:**
  - Ports are `Sendable` protocols of `async throws` functions. Use cases are a protocol plus a `Default…` struct.
  - Errors are `Equatable` enums thrown, never returned.
  - The phone's zone is `TimeZone.autoupdatingCurrent`, and `now` is passed on each call.
  - Swift's cancellation is cooperative: an `await` runs to the end unless the callee checks. So `EventRecorder`'s
    order holds even when the screen's task is cancelled. That order is: write the photos, then the entry, and
    delete the photos again if the entry isn't stored (ADR-0042 §1).
  - A screen's query reads once (ADR-0028 §1), its reads started together with `async let`. Home reads again when
    its tab or the map's appears, when the app comes back from the background and at midnight; every screen reads
    again after its own command (ADR-0061). Nothing observes the store.
  - Two use cases delete what can't be got back. **Start over** erases the store in one save, its commit point, then
    the reminder's settings, the film answers, the waiting and shown notes, and last the photo folder (ADR-0030 §8,
    ADR-0036 §7). **The launch sweep** lists the photo files, then reads every entry's photo ids, and deletes only a
    `<UUID>.jpg` a day old that no entry names, never without a profile (ADR-0048 §6). Android keeps the same things
    in stores of its own: Room, `filesDir/MomentPhotos`, DataStore and WorkManager (ADR-0084 §4).
- **What Kotlin does differently:**
  - **Cancellation is prompt.** A suspend call in a cancelled coroutine throws `CancellationException` at its next
    suspension. A `withContext` that changes dispatcher throws it on return even when its block completed; one on
    the same dispatcher, as `withContext(NonCancellable)` here, returns the block's result.
    - A store could commit the entry and still throw, and the clean-up would then delete the photos of a saved entry.
    - A cancelled clean-up whose store switches thread would stop at once and leave orphans.
  - **`ByteArray` compares by identity**, so a data class holding one has an `equals` that lies.
  - **Kotlin's `trim()` is not Foundation's.** `:domain` has the one predicate that is (`FoundationWhitespace.kt`,
    contract/README.md "Names").
  - **`:domain` already throws errors as values in one exception:** `ProfileValidationException(error)` and
    `SagaCopyRuleException(error)`.
- **What kotlinx.coroutines documents** (checked 2026-11-29):
  - `NonCancellable` "is designed for `withContext` function to prevent cancellation of code blocks that need to be
    executed without cancellation".
  - It is not to be combined with a dispatcher in one context.
  - After leaving it, a caller checks `ensureActive()` before touching state.
- **Where the doubles are used on iOS:** in `ApplicationTests` only. `PresentationTests` stub use cases, and
  `DataTests` test the real stores.

## Decision

### 1. Ports
- **A port is a Kotlin `interface` of `suspend` functions** in `:application`, named and documented as the Swift
  protocol.
- **A port declares the members its use cases call, with the Swift signatures.** Each later PR adds the members its
  use cases call. None is changed once it is there.
- A sealed error grows the same way: a case comes with the code that throws it.
- A Swift `async` member that doesn't throw (`PhotoStore.delete`) says in its KDoc that it never throws, and the
  stores keep that promise. **"Never throws" means no failure of its own:** an I/O error is swallowed. A cancelled
  caller still gets `CancellationException` at a suspension, which a caller inside `NonCancellable` never sees (§4).

### 2. Use cases
- **A use case is a `fun interface` with one `suspend fun execute`**, plus a `Default…` class that takes the ports in
  its constructor. A view model's test stubs it with a lambda.
- What the Swift core keeps `internal` (`ProgressRecorder`, `EventRecorder`) is an `internal` class.
- **`execute` has the Swift signature from the PR that ports it,** a parameter only a later port reads included: the
  day of starting over and of deleting a child for good, from which the weekly reminder (3.1a) is renewed. The
  `Default…` constructor grows instead, as those ports arrive (the reminder's in 3.1a, the film answers' in 4.1b), so
  no caller and no stubbed lambda changes.
- **No dispatcher, scope or coroutine builder in `:application`.**
  - Data's implementations pick their threads: Room its own, files a `withContext(Dispatchers.IO)` of their own.
  - Presentation calls from `viewModelScope`.

### 3. Errors
- **An error is a sealed interface of values** (`data object`, or a `data class` for one with an id), **thrown in one
  exception that carries it**: `ProgressException(error)`, `MomentException(error)`, `ProfileEditException(error)`,
  `OutfitException(error)`, as `:domain` does.
  - Tests compare `.error`.
  - Presentation maps it with an exhaustive `when`.
- Not `Result`: Swift throws, and a store's own failure passes through unchanged, whatever it is.
- No throwable `object`: a throwable is mutable state (its stack trace and suppressed exceptions), and one shared by
  every throw would carry another throw's.

### 4. A write that has started finishes
- **The part of a use case that writes runs in `withContext(NonCancellable)`, with no dispatcher in that context.**
- **A recording:** the photos, then the entry, then the deletion of photos the entry won't keep. So cancelling the
  caller never leaves a stored entry without its photos, nor photos without an entry.
- **A deletion** (`DeleteEventUseCase`, and from 2.1d the deletion of a child for good): the title he holds is kept,
  then the entry or the child goes, then the photos. `TitleKeeper` opens the block after its two reads (the catalog, the
  kept record) and runs the removal inside it: for a child, the store's deletion and then each photo file it returned
  (from 4.1b the film answers forgotten, from 3.1a the renewal, between them). So a deletion that has kept the title
  also deletes, and a deleted entry never leaves its photos to the orphan sweep.
- **An edit** (`UpdateJournalUseCase`, `UpdateMomentUseCase`, through `EventRecorder.update`): the new photos, then
  the entry, then the deletion of the photos it no longer keeps, or of the new ones when the entry wasn't saved, all in
  one block. Cancelled after the store saved the entry, the new photos would otherwise be deleted under it.
- **Starting over:** the store's erase, then the photo folder (from 3.1a the reminder, from 4.1b the film answers
  between them), in one block from the erase on. An erase that throws ends the block, and nothing else is touched.
  Cancelled after the erase, the photos would stay, and the sweep never runs without a profile (§8).
- **Not the orphan sweep.** Each file it deletes is whole on its own, and what a cancelled sweep leaves is swept at
  the next launch.
- **An Undo** (`UndoRecordUseCase`): the closed card goes back, then the entry and its photos go, then the card is put
  back if the entry stayed, all in one block.
  - Cancelled between the card and the entry, a card he closed would come back for a title he still holds.
  - Cancelled after the entry, the put-back would close again the card of the title the Undo took (ADR-0055 §3).
  - A put-back that fails is dropped, as Swift's `try?` drops it, so the delete's own failure is the one thrown. Without
    `runCatching`, the put-back's exception in its `finally` would replace it.
- Reads and checks before it stay cancellable. A check that refuses, such as too many photos, refuses before
  anything is written.
- **The use case returns its answer.** A caller that must not act after being cancelled checks `ensureActive()`
  itself. That is Presentation's choice, as ADR-0055 §3's "a card whose save began before he left is saved" is.
- Clean-up runs in `finally`, gated on what was kept, not in a `catch` of `Throwable`.

### 5. Time, ids, bytes and text
- **Types:**
  - Swift's `Date` is `java.time.Instant`.
  - `UUID` is `java.util.UUID`, written through `:domain`'s `uuidString`.
  - A day is `:domain`'s `CalendarDay`.
- **The phone's time zone is a `() -> ZoneId`, read on every call**, `ZoneId::systemDefault` by default, as Swift's
  `.autoupdatingCurrent` is. `now` is passed on each call, as in Swift. Tests pass UTC.
- **Image data is a `ByteArray`, in a class with no generated equality.** `JournalInput` and `EntryPhoto.Added` are
  plain classes: nothing compares two journals or two added photos (an editor tells its photos apart by their drafts'
  ids). `EntryPhoto.Kept` is a data class, its id a `String`.
- **Text is trimmed through `:domain`'s `trimmingWhitespacesAndNewlines`**, now public, never `trim()`.

### 6. Tests and the contract
- **The Swift suites are ported under their names, on `runTest`.** A test whose use case comes in a later PR is
  ported in that PR.
- **The doubles live in `:application`'s `testFixtures` source set, under Swift's names, and use public API only.**
  They moved there from `src/test` in 2.1c, whose replay of the screen queries in `:data` was the first other module
  to need them. `:application`'s own tests see them as before.
- **A command gets no golden.**
  - ADR-0084 §3's rules row records "`Domain` and the Application queries".
  - Every rule a recording calls is already recorded in `:domain`: `UnlockRules.firsts`, `canDate`, `CalendarDay`,
    `DadProgress`, `FamilyMoments`, and the former-id lookups behind `ContentCatalog.canonical` (the fixture
    catalog's former ids, and `FormerIDRecordingTests`).
  - The order of a command's checks and its clean-up of photos are pinned by the ported tests.
- **A query gets one when it decides something beyond the rules it calls** (ADR-0084 §3's "every query"): home's
  child and world, its split of the bosses, the timeline's filter. It is recorded through the Swift use case and
  replayed through the Kotlin one over the doubles (§7).
- **A query that only gathers what recorded rules answer gets ported tests, not a golden:** the profile, the catalog,
  the preferences, the wardrobe (`DadStanding`'s gear and `GearRules.equipped`, both recorded) and the hero page
  (`ContentCatalog.hero`, a lookup). What each adds is a line (no progress before onboarding, the first hero for one
  the content no longer has, the profile read before the catalog), and its ported tests pin it.

### 7. A query reads once
- **A query is a use case whose `execute` reads and returns a value: a `suspend` call, never a `Flow`.** No port
  returns a `Flow` either. A screen asks again at the moments iOS's does (Context), and those moments are
  Presentation's.
- **Why not observe the store:**
  - On Android every write is one of the app's own commands. There is no sync, and the widget and the reminder
    write nothing, so nothing changes behind a screen that the screen didn't ask for.
  - A store that emits after each transaction would show what lies between a command's writes. Between an Undo's
    moved-back card and its deleted entry, home would show again the card of a title the dad still holds
    (ADR-0055 §3).
- **The reads run one after another, in the order the Swift core awaits them,** so the failure thrown is the one
  Swift throws. There is no `async` (§2).
  - Home reads the profile first and returns `null` without a family before reading anything else. Swift starts all
    its reads together and its `guard` drops the others: the outcome is the same, `nil` and no error.
  - These are separate reads, not a snapshot, as ADR-0028 §1 says of Swift's.
- **What a query derives is a public type built from its inputs** (`HomeOverview`, `Adventure`), as in Swift, so a
  view model's test that builds one gets the app's rules (ADR-0028 §1).
- **Its golden records what the query decides itself:**
  - on `contract/catalog/`, in `contract/rules/screen-queries.json`;
  - and, as ADR-0084 §3's one smoke golden, on the bundled content, in `contract/smoke/screen-queries.json`.

  Both are recorded by `ContractScreenQueriesTests` in `DataTests`, where both catalogs load, through the Swift use
  cases over an in-memory store seeded with the saga. The Kotlin suite of the same name replays them through the
  Kotlin use cases over the doubles. The rules underneath keep their own goldens.

### 8. What start over and the sweep ask of the stores
The use cases are the Swift core's. What they delete is said in the ports' KDocs, the contract Room (2.2a), the photo
store and DataStore (2.2b) meet; the doubles in the test fixtures do as the KDocs say.
- **Start over deletes, in this order** (ADR-0030 §8):
  1. **The saga in Room, in one transaction** (`WholeSagaRepository.eraseAll`): the profile, every child (the removed
     ones too), every entry with its photo rows, the outfit and the kept standing. This is the commit point: if it
     throws, nothing was deleted and nothing after it runs.
  2. From 3.1a, the reminder's settings and note times; from 4.1b, the film answers; then, from 3.1a, the notes
     waiting in WorkManager and those shown, through the one renewal, which finds the reminder off.
  3. **The photo folder, whole** (`PhotoStore.deleteAll`). It never throws: a file it leaves is named by nothing, and
     the next start over removes the folder.
- **Start over keeps what belongs to the phone:** the preferences in DataStore, the app's language (the system's, by
  `LocaleManager`), the film sheet's choices (4.4b), the notification permission and the widgets on the home screen.
- **The sweep deletes only** a regular file straight in the photo folder, named `<id>.jpg`, where `id` is a 36-character
  UUID of either case as Swift's `UUID(uuidString:)` reads one (never `UUID.fromString`, which takes `1-2-3-4-5`), taken
  as written (`save` names it with `:domain`'s `uuidString`); written at least a day before `now`; and named by no
  stored entry.
- **The sweep keeps:**
  - every id `ProgressRepository.referencedPhotoIDs` returns, read by a query of its own, never through
    `fetchEvents`' mapping (ADR-0048 §6): a removed child's
    entries, those of a child with no row and those of content the app no longer knows included;
  - a file younger than a day, dated in the future, or whose date can't be read;
  - everything, when the folder, the profile or the photo ids can't be read (each read throws before any deletion), or
    when there is no profile (an empty store may be one that was lost);
  - any other file: a save's temporary file, the camera's (which stays outside the folder, 2.6d). So `save` writes
    under another name (a `.part` file, or one in `cacheDir`) and renames it into place in one step: the sweep never
    lists a half-written photo, and a crashed save leaves nothing it can't name.
- **Files first, entries second:** the files are listed before the profile and the photo ids are read, so a photo
  saved with its entry in between is never seen without it.
- **A store's own checks run in its write's transaction** (ADR-0068 §3) and throw the use cases' exceptions, so
  Presentation maps one value whichever layer refused: `ProfileEditException` (`NoProfile`, `ProfileExists`,
  `NotRemoved`), `ProfileValidationException` (`NoChildren`, `TooManyChildren`) and `ProgressException(UnknownEvent)`.

## Rejected
- **Every Swift member in each port now.** The members later PRs need (2.1b to the film's 4.1b) would land with no
  caller, no implementation and no test. Types such as `StoredPhoto`, thumbnails and readable photos would be decided
  before the PRs that use them (ADR-0007: "every abstraction must earn its place").
- **`Result` or sealed result types as return values.** Every store failure would need wrapping, and the use cases
  would part from the Swift ones they are checked against.
- **An exception class per error case, or `object` exceptions.** It would differ from `:domain`, and see §3.
- **A dispatcher in `:application`.** It would pick threads for stores it doesn't know. Room already leaves the main
  thread.
- **Cancellable writes, with only the clean-up made non-cancellable.** Prompt cancellation after a committed entry
  would delete that entry's photos.
- **`testFixtures` from 2.1a.** No module but `:application` used the doubles until 2.1c's replay. Moving them then
  was a move, not a rewrite.
- **Ports or queries that return `Flow`** (§7). Observing the store would need something that writes behind a
  screen, such as sync, which Android doesn't have. It would be its own decision.
- **Reads in parallel** (`coroutineScope` and `async`, as Swift's `async let`). That would put a coroutine builder in
  `:application` (§2), for reads that take milliseconds.
- **One `readAll` for home** (one transaction, as the timeline reads it). The use case would part from the Swift one
  whose tests it ports, and on Android nothing writes between a screen's reads (§7).
- **A golden for the wardrobe and the hero page** (§6). Every rule they gather has one, and the screen queries' sagas
  would have to carry the hero and the look, so a hero class or a look option changed in the content would record
  the smoke golden again for what a ported test already pins.
- **Start over's photos outside its block, or its erase outside it** (§4). A cancel between the two would leave the
  photos of a saga that is gone, which the sweep leaves alone until the dad has onboarded again and a day has passed.
- **One `eraseAll` that also deletes the photos and DataStore's values.** A Room transaction can't hold files or
  DataStore. The commit point is the store's, as on iOS, and what follows it can't fail in a way that matters.
- **Use case signatures that gain a parameter in a later PR** (§2). Each caller and stubbed lambda would change then,
  for a day that costs nothing to pass now.

## Verification status
- **Built in 2.1a (2026-11-29):** `./gradlew check` is green with the ported suites and three Kotlin-only tests (the
  trim, and a cancelled quest and boss save). The quest's cancellation test fails when the write runs outside
  `NonCancellable` (checked by taking it out).
- **Built in 2.1b (2026-11-29):** `./gradlew check` is green with the ported `StandingUseCaseTests`,
  `UndoSequencesTests` (exactly 15,602 sequences, as Swift's step rules give) and the delete tests, plus three
  Kotlin-only tests: a cancelled Undo, a cancelled deletion, and an Undo whose put-back fails too. The first two fail
  when their block runs outside `NonCancellable`, the third when the put-back isn't guarded (checked by taking each
  out).
- **Built in 2.1c (2026-11-29):** `./gradlew check` and the Swift tests are green with the 23 ported query tests,
  three Kotlin-only ones (the zone read on every call, no family before an unreadable catalog, a stored profile) and
  both replays of `ContractScreenQueriesTests`. The zone test fails when the zone is read once, at construction
  (checked by taking it out). `:data`'s unit tests take `:application`'s test fixtures as they are, and detekt reads
  `src/testFixtures` once build-logic adds it (checked with a throwaway violation).
- **Built in 2.1d-i (2026-11-29):** `./gradlew check` is green with the 31 ported profile, family, wardrobe,
  preferences and catalog tests and five Kotlin-only ones (a cancelled deletion for good, the hero page before
  onboarding over unreadable content, an item asked for by its former id, an empty family edit with no profile, a
  slot cleared or hidden over unreadable content); 2.1c's Kotlin-only stored-profile test is gone, `savesValidProfile`
  reads back through the same use case. The cancelled deletion fails when the store's deletion and the photos run
  outside `TitleKeeper`'s block, and when only the photo loop does (checked by taking each out). Both its stores yield
  before deleting, as stores on disk suspend: a spy that never suspends sees no cancel, since a `withContext` on the
  same dispatcher returns normally to a cancelled caller.
- **Built in 2.1d-ii (2026-11-29):** `./gradlew check` is green with the 27 ported edit, start-over and sweep tests
  (start over's without the reminder's and the film's lines, which come with 3.1a and 4.1b) and three Kotlin-only ones:
  a cancelled edit, a cancelled start over, and an orphan exactly a day old swept while one a second younger stays.
  The cancelled edit fails when the edit runs outside `NonCancellable`, and when only the removed photos' deletion
  does; the cancelled start over fails when it runs outside the block, and when only the photos' deletion does
  (checked by taking each out). The cancelled edit runs over a photo store that deletes at once and one that yields
  first, the cancelled start over over one that yields. 2.1b's cancelled deletion had the blind spot 2.1d-i found: it
  passed with the entry's deletion moved out of `TitleKeeper`'s block. Its stores now yield before deleting, and it
  fails then (checked).
- **Built in 4.1b-ii (2026-12-10):** `./gradlew check` is green with the film's ported use-case tests, and with the film
  answers in start over, a deletion for good, a copy and a restore. The cancelled answer and the cancelled choice fail
  when their writes run outside `NonCancellable` (checked by taking it out).
- **Read on 2026-11-29:**
  - **kotlinx.coroutines:** 1.11.0 is the latest release of `kotlinx-coroutines-core` and `kotlinx-coroutines-test`
    on Maven Central (8 May 2026). Its notes say it was built with Kotlin 2.2.20; a newer compiler reads it.
    `NonCancellable`'s reference: the patterns and pitfalls in Context.
  - **A `fun interface` with a `suspend` member** is in published AndroidX API (`androidx.appfunctions`'
    `SuspendingAppFunction`).
  - **JUnit's Kotlin `assertThrows`** is `inline`, and its lambda is neither `crossinline` nor `noinline`, so a
    suspend call inside it compiles in `runTest`.
  - **Gradle's test fixtures:** `java-test-fixtures` makes a `testFixtures` source set that sees the main classes,
    and the project's own tests see the fixtures. Another project's tests take them with
    `testFixtures(project(":application"))`. Gradle's guide doesn't cover an Android module's unit tests taking a
    JVM module's fixtures, so 2.1c's first build checks it.
  - **detekt's `UnusedParameter`** skips a function with `override`, so a `Default…` class's `execute` may take the
    Swift signature's day before a port reads it (§2; read in detekt's source).
  - **Android's `File`:** `lastModified()` returns `0L` "if the file does not exist or if an I/O error occurs", and
    `listFiles()` returns `null` "if this abstract pathname does not denote a directory, or if an I/O error occurs".
    So 2.2b's `storedPhotos` can't take either at its word: `0L` is no date, and a `null` list is "no folder" only once
    the folder is known to be missing (§8).
  - **`java.util.UUID.fromString`** takes any five groups of hex digits split by four dashes (`1-2-3-4-5` reads as
    `00000001-0002-0003-0004-000000000005`), so it can't tell a photo's name: §8's check is the 36-character form
    Swift's `UUID(uuidString:)` reads, `:domain`'s `uuidOrNull`.

To check on the emulator: whether `ZoneId.systemDefault()` follows a zone change made while the app runs. If it
doesn't, `AppContainer.kt`'s provider reads the zone that 3.1a's time-zone receiver refreshes; the use cases don't
change. A receiver declared in the manifest would change the allow-list, `data-safety.md` and both privacy pages
(ADR-0083 §7); one registered at run time changes none of them. 3.1a decides which.

## Consequences
- Every later Android Application PR follows these rules, and `reviewer-android` checks them.
- **On Android, a save, an edit, a deletion, an Undo or a start over that has started finishes,** even when its screen
  goes, as on iOS.
- **Android's screens read their query again at the moments iOS's do.** 2.6's view models own those moments: on
  appearing, coming back from the background, at midnight and after a command.
- **On Android, start over and the sweep delete exactly what they delete on iOS,** from Android's own stores.
  `reviewer-android` reads 2.2a's Room repositories and 2.2b's photo store against §8.
- **A use case whose later ports aren't there yet** (the reminder, the film answers) has its Swift signature already,
  so 2.9's view models never change their calls when 3.1a and 4.1b fill in its constructor.
- **A card change records `contract/smoke/screen-queries.json` again,** any change but its text (an id, an age, an
  audience, XP, a skill, a flag, a world's span, a title or its gear, a card's place in its file). It is one command,
  and a change of text alone leaves the file as it is.
- **`kotlinx-coroutines-core` joins the app.** 2.1a updates `docs/play/data-safety.md` and both privacy pages
  (ADR-0083 §7). It is a jar with no manifest, so the allow-list doesn't change.
- `:domain`'s Foundation trim becomes public, so `:data` and `:presentation` use the same one later.
