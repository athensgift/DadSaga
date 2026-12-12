# ADR-0125: What the layering rule allows in practice

**Status:** Proposed (2026-12-12). It changes **ADR-0007** (Application's imports and ports, the composition root, what
DesignSystem may hold), **ADR-0084** §10 (where Android's storage code sits), **ADR-0087** §2 (the shape of a use case),
**ADR-0114** §6 (which module reads the widget's state) and **ADR-0123** §6 (which module saves a film to the gallery).

## Context
A read-only audit of both apps (2026-12-12) found places where the code and the text of the layering ADRs differ. In
each the code is what we want and the text is stricter or silent. Without a record, the next review reports them again,
or new code copies them past the point where they make sense. So each one is written down with its reason and its limit.

## Decision
The dependency rule of ADR-0007 stands: dependencies point inward, and the compiler or `ModuleRules` enforces the module
graph. These six are part of it. None of them is a precedent beyond its limit.

### 1. iOS's Application names files by `URL`
- **What:** `SagaCopyFiles.read(fileAt:)`, `MadeSagaCopy.url`, `RestoreSagaUseCase.open(fileAt:)` and
  `Soundtrack.audioURL` are Foundation `URL`s. `RestoreSagaUseCase` also imports `Synchronization`, for the `Mutex`
  that collects the adopted photos' ids.
- **Why:** a `URL` is a Foundation value that says which file, as an id does. Wrapping it would add a type and two
  conversions and hide nothing. `Synchronization` is part of the Swift toolchain, not a framework with a world of its
  own. (`AppLink.url` is not a file: it is the app's own `dadsaga://` link.)
- **Limit:** Application passes the `URL` on and never opens, reads, writes or deletes by it: that is for Data, or for
  Presentation's player and share sheet and FilmKit's renderer. `Synchronization` is the one module allowed beyond `Domain` and Foundation.
  This is iOS's rule only: Android's Application stays plain Kotlin and names a picked file by text (`PickedFile`).

### 2. `App/DI/DeviceData.swift` is part of the composition root
- **What:** it names Data's concrete types and picks the store, the photo folder, the defaults and the notification
  scheduler, real or empty, for `AppContainer` to wire.
- **Why:** the choice of the device's own data against a test's is wiring, and apart from the container it can be read
  whole: it is what keeps a UI test off the dad's saga.
- **Limit:** it chooses and constructs, nothing else: no rule of the game and no use case. The only behaviour in it is
  the debug build's scheduler that does nothing.

### 3. `MediaStoreFilmSaver` is in `:presentation`
- **What:** it copies a made film into the phone's shared `Movies/DadSaga/` (ADR-0123 §6), behind `SagaFilmSaving`,
  which `:presentation` declares.
- **Why:** it is one of the two things the film sheet's buttons do with a finished file, beside "Share". The film is made
  in `:presentation` (ADR-0122), and no use case, rule or other layer needs to know where the dad put it.
- **Limit:** it only hands a copy of a film out of the app, at his tap. It stores nothing the app reads back. The saga,
  the photos, the settings and the copy of the saga stay in `:data` (ADR-0084 §10).

### 4. `:widget` uses DataStore for Glance's own state
- **What:** `WidgetChoice` (the child and the photo switch of one widget) reads and writes Glance's per-widget
  `Preferences`, so `:widget` depends on `datastore-preferences-core`. `:app`'s composition root reads and writes the
  same state through `WidgetChoice`, for the widget's settings page.
- **Why:** it is Glance's state, one file per widget, made and deleted by Glance (ADR-0114 §6). A port in Application
  and an implementation in Data would only pass Glance's own type through two more modules.
- **Limit:** only Glance's state of a placed widget, holding choices about what that widget draws. `:widget` still
  doesn't depend on `:data`: the saga and the app's preferences reach it through use cases.

### 5. A use case may have more than one member
- **What:** `LoadPhotosUseCase`, `MakeSagaCopyUseCase`, `RestoreSagaUseCase` and `UpdateWeeklyReminderUseCase` are
  plain interfaces, not `fun interface`s with one `execute`. Their tests' doubles are classes or objects.
- **Why:** their members are the steps of one operation over the same ports and files (make, save, discard; open,
  restore, discard; bring in a picked photo or a camera shot), or two ways into one write (the dad changes the reminder; the
  system's dialog is answered). One class per step would split the rule that holds them together.
- **Limit:** the members share ports and are steps of, or entries into, one operation. A screen's unrelated actions are
  separate use cases.

### 6. DesignSystem's looks are named after the game
- **What:** `QuestCard` and `DoneCardRow` with the styles `.quest` and `.boss`; the colours `DSColor.xp`, `legendary`,
  `boss`, `heroInk` and `heroHighlight`; the hero's inks, `DSHeroInk`; the film's `DSFilm.legendary` and `boss`; and
  their counterparts in Android's `:designsystem` (`QuestCardStyle`'s `QUEST` and `BOSS`, among them).
- **Why:** the names say what a look is for. DesignSystem still depends on nothing, so it cannot name a `Domain` type.
- **Limit:** names of looks only. DesignSystem imports no other target, decides nothing from the game (which card is a
  boss is Presentation's mapping) and holds no card's text or rule.

## Rejected
- **Change the code to fit the text:** a file type of our own on iOS, a gallery port in Application and Data, a
  widget-state port, one class per step and looks named `primary`/`secondary`. More files and indirection for the same
  behaviour, against ADR-0007's "every abstraction must earn its place".
- **Edit the older ADRs:** accepted ADRs are not rewritten (ADR-0001).

## Consequences
- No code changes.
- A review that meets one of these cites this record; one that finds a case past its limit reports it.
- Android's `MadeSagaCopy(java.io.File)` in Application is not one of them: it is to be changed, not allowed.
- Nor are `GetWeeklyHighlightsUseCase` and `RenewWeeklyRemindersUseCase`: each has one member and is a plain
  `interface`, where ADR-0087 §2 asks for a `fun interface`. They are to be made one.
