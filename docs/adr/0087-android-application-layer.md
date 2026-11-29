# ADR-0087: Android's Application layer: ports of suspend functions that grow with their callers, use cases as `fun interface`s, errors as values in one exception, and a write that has started finishes

**Status:** Proposed (2026-11-29). The architect drafted it for Android PR 2.1a (`android-plan.md` §5, Phase 2:
"ports, fakes, `ProgressRecorder`, the three recording use cases"), the first Application PR on Android. The plan is
`android-2.1a-plan.md`, in the owner's planning notes, outside this repository. Android PR 2.1b (undo and delete,
`android-2.1b-plan.md`) widened §4 to a deletion and an Undo while it was still Proposed.

It changes no accepted ADR. It says how three of them are written in Kotlin:
- ADR-0007's ports and use cases;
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
  stores keep that promise.

### 2. Use cases
- **A use case is a `fun interface` with one `suspend fun execute`**, plus a `Default…` class that takes the ports in
  its constructor. A view model's test stubs it with a lambda.
- What the Swift core keeps `internal` (`ProgressRecorder`, `EventRecorder`) is an `internal` class.
- **No dispatcher, scope or coroutine builder in `:application`.**
  - Data's implementations pick their threads: Room its own, files a `withContext(Dispatchers.IO)` of their own.
  - Presentation calls from `viewModelScope`.

### 3. Errors
- **An error is a sealed interface of values** (`data object`, or a `data class` for one with an id), **thrown in one
  exception that carries it**: `ProgressException(error)`, `MomentException(error)`, as `:domain` does.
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
  then the entry goes, then its photos. `TitleKeeper` opens the block after its two reads (the catalog, the kept
  record) and runs the removal inside it. So a deletion that has kept the title also deletes, and a deleted entry
  never leaves its photos to the orphan sweep.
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
- **Image data is a `ByteArray`, in a class with no generated equality.** `JournalInput` is a plain class: nothing
  compares two journals.
- **Text is trimmed through `:domain`'s `trimmingWhitespacesAndNewlines`**, now public, never `trim()`.

### 6. Tests and the contract
- **The Swift suites are ported under their names, on `runTest`.** A test whose use case comes in a later PR is
  ported in that PR.
- **The doubles live in `:application`'s `src/test`, under Swift's names, and use public API only.** The first other
  module that needs them, such as 2.1c's replay of a query in `:data`, moves them to a `testFixtures` source set
  unchanged.
- **A command gets no golden.**
  - ADR-0084 §3's rules row records "`Domain` and the Application queries".
  - Every rule a recording calls is already recorded in `:domain`: `UnlockRules.firsts`, `canDate`, `CalendarDay`,
    `DadProgress`, `FamilyMoments`, and the former-id lookups behind `ContentCatalog.canonical` (the fixture
    catalog's former ids, and `FormerIDRecordingTests`).
  - The order of a command's checks and its clean-up of photos are pinned by the ported tests.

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
- **`testFixtures` now.** No module but `:application` uses the doubles yet. Moving them later is a move, not a
  rewrite.
- **Ports that return `Flow`.** The Swift core reads once. Observing the store, if a screen ever needs it, is its own
  decision.

## Verification status
- **Built in 2.1a (2026-11-29):** `./gradlew check` is green with the ported suites and three Kotlin-only tests (the
  trim, and a cancelled quest and boss save). The quest's cancellation test fails when the write runs outside
  `NonCancellable` (checked by taking it out).
- **Built in 2.1b (2026-11-29):** `./gradlew check` is green with the ported `StandingUseCaseTests`,
  `UndoSequencesTests` (exactly 15,602 sequences, as Swift's step rules give) and the delete tests, plus three
  Kotlin-only tests: a cancelled Undo, a cancelled deletion, and an Undo whose put-back fails too. The first two fail
  when their block runs outside `NonCancellable`, the third when the put-back isn't guarded (checked by taking each
  out).
- **Read on 2026-11-29:**
  - **kotlinx.coroutines:** 1.11.0 is the latest release of `kotlinx-coroutines-core` and `kotlinx-coroutines-test`
    on Maven Central (8 May 2026). Its notes say it was built with Kotlin 2.2.20; a newer compiler reads it.
    `NonCancellable`'s reference: the patterns and pitfalls in Context.
  - **A `fun interface` with a `suspend` member** is in published AndroidX API (`androidx.appfunctions`'
    `SuspendingAppFunction`).
  - **JUnit's Kotlin `assertThrows`** is `inline`, and its lambda is neither `crossinline` nor `noinline`, so a
    suspend call inside it compiles in `runTest`.

To check on the emulator: whether `ZoneId.systemDefault()` follows a zone change made while the app runs. If it
doesn't, `AppContainer.kt`'s provider reads the zone that 3.1a's time-zone receiver refreshes; the use cases don't
change. A receiver declared in the manifest would change the allow-list, `data-safety.md` and both privacy pages
(ADR-0083 §7); one registered at run time changes none of them. 3.1a decides which.

## Consequences
- Every later Android Application PR follows these rules, and `reviewer-android` checks them.
- **On Android, a save, a deletion or an Undo that has started finishes,** even when its screen goes, as on iOS.
- **`kotlinx-coroutines-core` joins the app.** 2.1a updates `docs/play/data-safety.md` and both privacy pages
  (ADR-0083 §7). It is a jar with no manifest, so the allow-list doesn't change.
- `:domain`'s Foundation trim becomes public, so `:data` and `:presentation` use the same one later.
