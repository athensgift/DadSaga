# ADR-0106: Android's world map: the Map tab lists every world as a stop on a path, each open at any time, with its own view model that shares with home one small record of which child and world home shows; a tap shows the world on home and the root goes to Adventure; home gains the world's ideal line and "Back to the current world"; one column on every window; one pull request

**Status:** Accepted (2026-12-08; proposed 2026-12-07). The architect drafted it for Android roadmap step 2.8 (the Map tab, which ADR-0096 left a
placeholder until then), on `feature/android-map`. It is parity with iOS's map as ADR-0019 and ADR-0061 §2–§4
leave it, minus the fold's panes (§8). The one-pull-request choice (§1) and the shared record of home's choice (§3) are
the architect's; the owner decides both.

It replaces the Map placeholder, and changes:
- **ADR-0061:**
  - §2: "Home's presenter owns the map" is iOS's. On Android the map has a view model of its own (§4), and home's choice
    of child and world is a record both read (§3). What the map shows, when it reads and what a tap does are as ADR-0061
    has them.
  - §4: the half-open fold's preview, `onHorizontalFoldChange` and tap-to-preview are not ported: on Android a tap
    always opens the world, as on a flat iOS display (§8).
- **ADR-0096 §5:** the Map tab draws `MapRoute`, not `TabPlaceholder`, which Settings alone keeps until 2.9a;
  `RootRoute` takes a fourth factory.
- **ADR-0098:**
  - §2: the tabs' session holds the map's view model beside home's and the timeline's, given `shows(MAP)`; "the map's
    is decided in 2.8" is decided.
  - §3: `getOverview.execute(selectedChildID, null, now())` becomes `execute(choice.childID, choice.worldID, now())`; the
    world chosen on the map is no longer left to 2.8. `selectedChildID` and `shownChildID` move into `HomeChoice` (§3).
  - §4: `HomeContent` gains `idealLine` and `showsAnotherWorld` (§5); `HomeActions` gains `showCurrentWorld()`.
  - §7: `ChildPicker` moves from `AdventureList.kt` to `shared`, so the map draws the same one.
- **ADR-0105 §5:** the placeholder is Settings' alone; `RootRoute`'s factories are four.

## Context
- **What exists on Android:**
  - `GetHomeOverviewUseCase` takes `childID` and `worldID`, falls back and ignores a world chosen for another child
    (ADR-0087 §7); `HomeOverview` has `shownWorld`, `isShowingCurrentWorld`, `isShowingWorldAhead`, `adventure`
    (`age`, `currentWorld`, `reachedWorlds`) and `progress.progress(world, catalog, childID)`. The home golden
    (`rules/screen-queries.json`) records the world choice dropped, unknown, ahead and beyond content, and
    `rules/dad-progress.json` the per-world counts. **Nothing in Domain, Application or Data changes.**
  - `RootViewModel.tabsSession()`, `shows(tab)` and `backToAdventure()`; the strings `map`, `world_map`, `you_are_here`,
    `showing_now`, `back_to_the_current_world`, `before_birth`, `months_range`, `years_range`, `from_years`,
    `ideally_after_the_birth`, `ideally_from_months`, `ideally_from_years`, `quests_count`, `bosses_count`,
    `content_failed_to_load`, `no_profile_found` and `try_again` are generated already.
  - `HomeViewModel` passes `null` as the world: **home on Android cannot show another world**, and its world header has
    no ideal line and no way back. ADR-0098 left "the world chosen on the map" to this step.
- **iOS** (`WorldMapView`, `WorldMapPath`, `WorldMapPreview`, `HomeViewModel+WorldMap`):
  - The map is built by home's presenter with every load of home; the tab reloads home when it appears and when the app
    comes back from the background. `showWorld(id:)` ignores an unknown world, makes the current one `nil`, reloads, and
    the root moves to Adventure. A child chosen on the map is home's, and choosing a child clears the world.
  - A stop has its number, ages, title, tagline, a tag ("You are here" for the current world, "Showing now" for another
    one home shows), the ideal line for a world ahead and what was kept there (always for a world reached, for one ahead
    once something is done). The one home shows has a border; it is "selected" for VoiceOver.
  - Half-open on the Duo the path lies below the fold and a tap shows the world above it (ADR-0061 §4).
- **The tests to port:** `WorldMapTests` (7) and the map's four in `BeforeBirthPresentationTests`.

## Decision

### 1. One pull request
The change is small: one view model, one maker, one screen of stops, a shared record, and a few lines on home.
Splitting at "model, then screens" (as 2.6, 2.7) would leave a first PR whose only reader of `HomeChoice` is a tab
nothing shows. The commits go in the order of the plan, model first, so the review reads in two steps; the risky part,
home reading its choice from `HomeChoice`, is covered by home's existing tests, which pass unchanged.

### 2. Where the code goes (ADR-0007)

| Layer | Changes |
|---|---|
| Domain, Application, Data | nothing |
| Presentation | `map/` (§4, §6); `shared/HomeChoice`, `shared/ChildPicker`, `SagaTexts` gains three texts (§7); home's `HomeContent`, `HomeActions`, world header (§5) |
| App | `AppContainer.homeChoice` and `mapViewModelFactory(shown)`; `MainActivity` passes the fourth factory |

### 3. `HomeChoice`: which child and world home shows
iOS keeps `selectedChildID` and `viewedWorldID` in home's presenter, and the map reaches them through it. Android's map
has its own view model (§4), so what the two share is one small class in `shared/`, which both read and write, on the
main thread only (as the view models' actions are):
- `selection: Selection(childID: UUID?, worldID: String?)`, what the next read asks for, and `settled`, what the last
  read that succeeded showed.
- `chooseChild(id): Boolean` (false when it is the same child; a new child clears the world), `showWorld(id, overview)`
  (iOS's `showWorld`: an id the catalog doesn't have changes nothing; the current world's id is `null`),
  `settle(overview)` (iOS's `chooseWhatIsShown`: the overview's child, and its world unless it is the current one) and
  `revert()` (`selection = settled`, for a read that failed).
- The container holds one for the process. A choice that outlives what it names is harmless: the use case drops a child
  that left and a world chosen for another child (ADR-0087 §7). 2.9b resets it when an import or a start over builds
  the tabs anew.

`HomeViewModel` takes it (a default parameter, so its tests don't change) and loses `selectedChildID` and
`shownChildID`: `selectChild` is `choice.chooseChild`, a read asks for `choice.selection`, `show(overview)` settles, a
failed read reverts, and `showCurrentWorld()` is `choice.showWorld(null, overview)` then a read. The visit already ends
when a read brings another child or world (ADR-0102 §4), so no new visit bookkeeping.

### 4. The map's view model
`MapViewModel(useCases: MapUseCases, shown: Flow<Boolean>, choice: HomeChoice, now, scope) : ViewModel(scope),
MapActions`, in the root's tabs session. `MapUseCases` is a plain class holding `getOverview`. It imports neither
Compose nor `android.*`.
- **`shown`** is `root.shows(MAP)`: `true` is iOS's `.task`, a read each time the tab appears, never after a
  recreation. `screenStarted()` and `screenStopped(forRecreation)` read again after a stop for the background, as
  `appBecameActive` and as home's (ADR-0098 §3). No midnight read: iOS's map has none, and home reads when Adventure
  shows.
- **`MapViewState`:** `Loading`; `Failed(message, retry)`; `Loaded(content)`.
  - `MapContent(subtitle: LocalizedText, childTabs, selectedChildID, selectedChildLine, stops)`; the title "World map"
    is read where drawn. With several children the subtitle is empty and the picker shows; with one, the subtitle is
    "Νίκος · 10 months old", `Joined([Verbatim(name), SagaTexts.age(age)], " · ")`.
  - `WorldStop(id, number, title, tagline, ageRange, status CURRENT | VISITED | AHEAD, idealLine?, progress?, tag?,
    isShown)`, every text `LocalizedText`, the content's own text `Bilingual`.
  - iOS's `makeWorldMap` rules, unchanged: current is `adventure.currentWorld`, visited is reached, ahead is the rest;
    `idealLine` only for ahead; `progress` for every world reached and for one ahead once something is done there, never
    a total, never what is left (ADR-0020); `tag` "You are here" for the current world, else "Showing now" for the one
    home shows. A child beyond the last world has every world visited and no current one.
  - **No XP, level, count of days, streak or deadline anywhere** (ADR-0006).
- **Reading:** a generation number as home's (ADR-0098 §3); a read that fails keeps a map that loaded and reverts the
  choice (`choice.revert()`), before the first load it is `Failed` with "Content failed to load.", and no profile is
  "No profile found." `retry()` reads again.
- **Actions** (`MapActions`): `retry`, `selectChild(id)` (`choice.chooseChild`, then a read; the generation makes a
  read still running for the child before stale), `choose(worldID)` (`choice.showWorld(id, overview)`, nothing else).
- **What a tap does.** `MapRoute` runs `choose(id)` and then `onWorldChosen()`, which is `root.backToAdventure()`.
  The choice is set before the tab changes, so when Adventure shows, home's read (ADR-0098 §2) asks for the new world:
  iOS's `Task { await showWorld }; onWorldChosen()` without the second reload. Home's old content stays on screen for
  the length of that read, as iOS's does. A world already shown is chosen again with no harm.

### 5. Home: the world's ideal line and the way back
ADR-0061 §3 puts the ideal line under the name of a world ahead on home, above "Back to the current world", and the way
back is how a dad leaves a world he chose. Android's world header has neither, since it could not show another world.
- `HomeContent` gains `idealLine: LocalizedText?` (`overview.isShowingWorldAhead`, `SagaTexts.idealStart`) and
  `showsAnotherWorld: Boolean` (`!overview.isShowingCurrentWorld`); the label is read where drawn, as the other fixed
  labels are (ADR-0098 §4).
- `HomeActions.showCurrentWorld()`; the header draws the ideal line in secondary text, then a text button with
  `symbol_undo` and "Back to the current world". Choosing another child already returns to that child's current world
  (`chooseChild` clears it).
- A link from outside shows the card in the current world and clears the world (iOS's `+Links`); Android has no links
  until 3.2, which calls `choice.showWorld(null, …)`.

### 6. The screens
- **`MapRoute`** (view model, state collected with the lifecycle, `screenStarted` and `screenStopped` as home's, through
  a `ScreenForegroundEffect` that both use) and **`MapScreen(state, actions, onWorldChosen)`**, stateless.
  - Loading: a centred progress ring. Failed: `ContentUnavailable`, the warning symbol, the message and "Try again",
    as the timeline's.
  - Loaded: one `LazyColumn` at most `ReadableWidth` wide, centred, on the background ground, as the timeline's, with the
    large title "World map" as its first item, a heading; then the subtitle (one child) or the shared `ChildPicker`
    (several); then one item per stop. The list has a handful of items (one per world), but a lazy column is how the other tabs
    scroll.
- **A stop** is a row: the marker and the path on the start, the card beside it.
  - The marker is a circle in the world's tint with its number, `DSFont.headline`, `DSColor.onTint`, sized
    `scaled(44, DSFont.headline)` (iOS's `@ScaledMetric`), hidden from TalkBack. The tint is `accent` for the current
    world, `xp` for a visited one, `textSecondary` for one ahead (the colours' names, not their meaning: no XP is shown).
    iOS's subtle gradient on the circle is not ported: a flat tint.
  - **The path** is drawn behind the row with `Modifier.drawBehind`: a line 2 dp wide, secondary text at 0.3, from the
    marker's bottom to the row's bottom (the card's bottom padding included), at the marker's centre, on every row but
    the last. No intrinsic measurement, no second composable, nothing for TalkBack.
  - The card: surface ground in `DSShape.card`, a 2 dp border in the tint when it is the world home shows; the ages
    (tint, caption) and the tag in a tint capsule at 0.15, side by side or stacked at the accessibility text sizes
    (`AdaptiveStack`); the title (`headline`), the tagline (`subheadline`, secondary), then the ideal line with
    `symbol_auto_awesome_fill` and what was kept with `symbol_check_circle_fill` (`IconLabel`, caption, secondary).
    No new drawable.
- **TalkBack:** the title is a heading; each stop is one node, a button (`clickable(role = Role.Button)` with
  `mergeDescendants`), with `selected` when it is the world home shows, reading what it shows in the order it shows it:
  ages, tag, title, tagline, the lines. The number and the path are hidden. A tap leaves the tab, so nothing is
  announced. If the order proves wrong on the A32, the title comes first (ui-check-android and the owner decide; the
  texts are the same).
- **Fold, wide windows:** one column on every window, the rail beside it on a wide one, the column centred at
  `ReadableWidth` (ADR-0105 §5). iOS's `WorldMapPreview`, `previewedID`, the folded panes and the `Open this world` button
  wait for the fold postures after 1.0 (ADR-0084); `open_this_world` stays generated and unused, as `make_a_film` is.
- **The root:** `RootTab.MAP -> Map(viewModel, mapFactory, onWorldChosen = viewModel::backToAdventure)`, as `Home`: the
  view model from the tabs session, nothing drawn without one. `Placeholders.kt`'s comment says Settings alone.

### 7. Texts
iOS's `HomeStrings` has `ageRange`, `idealStart` and `worldProgress`; `SagaTexts` gets them, which home's ideal line
uses too (ADR-0098 §5). All three read strings that exist:
- `ageRange(span)`: `BeforeBirth` "before birth"; `Months(min, null)` "from {years(min)} years"; `Months(min, max)` with
  `max <= 24` "{min}–{max} months"; otherwise "{years(min)}–{years(max + 1)} years", `years(m)` being `m / 12` and a "½"
  from `m % 12 >= 6`.
- `idealStart(world)`: `null` before birth, "Ideally after the birth" at 0, "Ideally from N months" below 24, else
  "Ideally from {years} years".
- `worldProgress(quests, bosses)`: `Joined([questsCount(q), bossesCount(b)], " · ")`.

### 8. What is left out, and the step that brings it
| iOS has | Android | When |
|---|---|---|
| The preview above the fold, `onHorizontalFoldChange`, tap-to-preview, "Open this world" (ADR-0061 §4) | one column; a tap opens | after Android 1.0 ("fold postures") |
| A link that clears the shown world (`HomeViewModel+Links`) | no links yet | 3.2 |
| The tabs rebuilt after an import or start over | the choice is reset with the tabs' session | 2.9b |

### 9. Strings, privacy, contract, checks
- **Strings:** every string exists in the shared catalogs and `names.json`; none is added. `Android.xcstrings` and
  `names.json` are unchanged. `open_this_world` stays unused. No `<string>` is written by hand (ADR-0085).
- **Privacy** (ADR-0051, ADR-0083 §7): **no stored field, library, permission, manifest component or `<queries>` changes.**
  The choice is in memory, as on iOS, and gone with the process. `manifest-allowlist.txt`, `libs.versions.toml`,
  `data-safety.md` and both privacy pages are unchanged; none of them mentions the map.
- **Contract:** no new golden. The overview's world choice, ahead and beyond-content cases and the per-world counts the
  map reads are recorded already (`rules/screen-queries.json`, `rules/dad-progress.json`); the map's own text rules
  (§4, §7) are Presentation, as iOS tests them, and are tested in Kotlin only. `android/contract-pending.json` stays
  `[]`.
- **Tests, JVM** (`:presentation`): `WorldMapTests`, iOS's suite of that name, and the four map tests of
  `BeforeBirthPresentationTests`, each as its Given/When/Then; the reads (a read when the tab shows and none after a
  recreation, the generation, a failed read keeping the map and reverting the choice, `Failed` before the first read,
  retry); `HomeChoiceTests`; `HomeStringsTests`, as iOS's (the ranges "0–8 months", "9–24 months", "2–3½ years",
  "before birth", "from 0½ years", the ideal lines); home's `showCurrentWorld`, ideal line and `showsAnotherWorld`; and the whole path
  with two view models and one choice: the map chooses a world, Adventure shows, home reads it.
- **Device tests** (`:presentation:connectedDebugAndroidTest`, required because `presentation/root` changes,
  `.claude/rules/android.md`): `MapScreenDeviceTests` (the heading, one button per stop with `selected` on the shown
  one, a tap sends the id, the number and the path hidden, Failed with "Try again", the picker with two children, 200 %
  text) and `RootRouteDeviceTests` for the fourth factory. `:app` and `:designsystem` suites are not required: neither the
  strings' generator nor the design system changes.
- **Drawn by `ui-check-android`:** the Map tab in `en` and `el`, dark, at font 2.0, on a wide window (2560 × 1600),
  with the sample family (Μαρία: visited, current and ahead; Ελένη, beyond the last world: every world visited, no
  current one) and a tap from the map to a world ahead on home with its line and the way back.

## Risks
- **Coroutines and threads:** `HomeChoice` is shared mutable state between two view models. Both run on
  `Dispatchers.Main.immediate` and every action is on the main thread, so no lock; the class says so, and a test uses
  one dispatcher for both view models. Each read takes a generation; `isSaving` doesn't exist here (the map writes
  nothing).
- **Order of choice and tab:** `choose(id)` must run before `backToAdventure()`; the route's lambda does both in that
  order and a test with the two view models checks that home's read asks for the world.
- **Home flashes the world it showed** for the length of its read after a tap, as iOS's does; if it reads badly on the
  A32 home shows `Loading`'s ground for that read instead (open question 1).
- **A failed read on the map after the dad chose a child there** reverts to what the last successful read showed, which
  may be home's, never an older map's.
- **Home's refactor** (`HomeChoice` replacing two fields) touches the child picker's read path: home's JVM tests
  and its device tests must pass unchanged, and `HomeActions` gains a member, so every recorder of it in the tests
  gains one line.
- **SwiftData, iOS 26 API availability and Swift 6:** not touched; nothing is stored, no iOS code changes.
- **Compose API availability:** `drawBehind`, `semantics { selected }`, `Role.Button` and `LazyColumn` are in use in
  the app already (Compose BOM 2026.11.01); nothing experimental is added, and no opt-in.
- **ADR-0006:**
  - No XP, level, streak or deadline on the map; no world locked or late; "Ideally from" names a start, never an end or
    a countdown (ADR-0061 §3).
  - Progress is what was kept, never what is left (ADR-0020); a world ahead shows none until something is done there.
  - Choosing a world records nothing and gives nothing; a card done in a world ahead counts as any card does.

## Rejected
- **Reusing `HomeViewModel` for the map (iOS's way):** home's view model is built on an overview, a sheet, a celebration
  and the Undo bar, and its `shown` flow means "Adventure shows" (a departure ends the Undo). A second signal for "Map
  shows" would reload home's whole state (its visit, its row, its sheet) for a screen that shows a list of worlds; the
  record of the choice is all the two have in common.
- **A map that keeps its own child and world:** the dad would choose a child on the map and see another on home.
- **A `StateFlow` of the choice that both observe:** the map and home read it when they read; nothing needs to react to
  it while it is off screen.
- **Drawing the path on a `Canvas` for the whole list:** the row's height comes from the card's text, which scales with
  the font; a line behind each row follows it for free.
- **Intrinsic-size rows with a stretching `Box` for the line:** a second measurement pass per row, for what
  `drawBehind` does with the size it is given.
- **Two pull requests** (§1).
- **Persisting the shown world:** iOS doesn't, and "Back to the current world" is one tap.

## Deferred
- Everything in §8, each with its step.
- The title-first order of a stop's TalkBack text, if the A32 asks (§6).

## Open questions for the owner
1. **Home's old content during its read after a tap on a world:** keep iOS's (the old world for a moment) or show the
   ground only? The plan keeps iOS's.
2. **The map's circle:** a flat tint, or a vertical gradient as iOS's `.gradient`? The plan: flat, with no invented
   numbers.

## Verification status
No Apple API is relied on (the change is Android's). Sources read on 2026-12-07:
- `GetHomeOverviewUseCase`, `HomeOverview`, `Adventure` and `DadProgress.progress` on Android: as §Context says.
- iOS's `WorldMapView`, `WorldMapPath`, `WorldMapPreview`, `HomeViewModel+WorldMap`, `HomeStrings` and `WorldMapTests`.
- The Compose APIs of §6 are used by the timeline and home already; `SemanticsPropertyReceiver.selected` is the one
  `selectable` sets, and is checked when `MapScreen` compiles.

To try:
- On `spike36`, `en` and `el`: the stops, the tags, the border on the shown world, a tap to a world ahead, home's line
  and the way back, and the way back to the current world.
- TalkBack on a stop: its order, "selected", the button role.
- A world chosen, then Back from Adventure and the map again: it marks the world home shows.

## As built (2.8)
- `MapContent.subtitle` is `null` with several children (the picker and its line say who), not an empty text.
- `ChildPicker` and its `ChildTab` moved to `shared`, with `ChildChoiceMaker`, the tabs and the "name · age" line home
  and the map both make from one overview.
- Each view model's generation only orders its own reads, and the choice is shared: `HomeChoice.version` moves on
  each time the choice changes (a child or world chosen, or a failure going back), not when a read settles it. A read
  keeps the version it started at and is dropped, neither shown, settled nor reverted, once that has moved on; a tab on
  screen whose latest read was dropped reads again at the choice as it is now. So a read still running in the hidden
  tab can't put back a child the other tab just chose, nor a map read a world just tapped, and a shown tab never waits
  in Loading for a read the other tab's failure overtook.
- Open question 1, answered by the owner (2026-12-07): home doesn't flash the world it showed. When Adventure shows and
  the choice is no longer what home's last read brought, `Loaded.awaitsChoice` draws only home's ground until that read
  ends. The state stays `Loaded`, so a celebration, a save or a sheet under way carries on; a failed read clears the
  flag and reverts the choice, as before. iOS does the same since ADR-0107.
- The map, likewise (the owner, 2026-12-07): shown again after home's choice changed, it marks home's world at once,
  remade from its last overview (`MapContentMaker.make(overview, shownID)`), before its read ends; another child chosen
  on home draws only the ground (`MapViewState.Loaded.awaitsChoice`) until the read for her ends.
- `HomeChoice` lives as long as the process; 2.9b, which builds the tabs anew after an import or a start over, gives it
  its reset.
- `HomeContent.idealLine` and `showsAnotherWorld` come last, with defaults (`null`, `false`), so the fixtures that
  build a home without them still compile.
- Tests: `WorldMapTests` (through both view models and one choice), `MapLoadingTests` (with the reads the other tab's
  choice overtook), the four map tests of `BeforeBirthPresentationTests`, `HomeChoiceTests`, the map's texts in
  `HomeStringsTests`, as iOS keeps them, `MapScreenDeviceTests`, home's ideal line and way back in
  `HomeScreenDeviceTests`, and a map case in `RootRouteDeviceTests` (whose "another tab" is now Settings).

## Consequences
- The dad can open any world's cards from the map, and see which he is in, as on iOS.
- Home gains the one thing it lacked to show a world ahead, its ideal line, and a way back.
- Home's choice of child and world is one class both tabs read; Settings (2.9a) and the links (3.2) use it too.
- Android lacks the fold's preview until after 1.0.
