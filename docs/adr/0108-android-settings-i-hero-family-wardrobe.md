# ADR-0108: Android's Settings, part one: the tab lists the three rows that exist (Your hero, Wardrobe, My family) and pushes each as a page held by its view model, not by a navigation library; "Your hero" saves at once, "My family" shows its removed children and asks before leaving unsaved work, the wardrobe draws iOS's detailed item icons, which come with a new golden; no new string, stored field, permission or library; one pull request

**Status:** Accepted (2026-12-09; proposed 2026-12-08). The architect drafted it for Android roadmap step 2.9a ("Settings I: your hero, my
family with removed children, wardrobe"), on `feature/android-settings`. It is parity with iOS's Settings pages as
ADR-0030, ADR-0044 and ADR-0065 §4 leave them, minus the fold's panes (§9). Language, appearance, haptics, the weekly
reminder, export and import, support, About and start over are 2.9b, and not in this ADR. The pull request (§1), the
system font for the wardrobe's block letters (§6) and keeping the tab bar while "My family" holds changes (§8) were
open questions; the session decided them (§Open questions, as decided).

It replaces the Settings placeholder, and changes:
- **ADR-0030 §1:** on Android the Settings tab lists one section, "Hero & family", with "Your hero", "Wardrobe" and
  "My family", in that order, as iOS has them. The other sections come with the screens that fill them (2.9b), in iOS's
  order, so no row is drawn that does nothing (§3). §5's hero page is §5 here.
- **ADR-0044 §2, §8:** "Your hero" saves at once on Android too, with the look's four menus; the wardrobe is a page
  pushed in Settings (§5, §6).
- **ADR-0061 §2, "Unsaved work":** "My family" doesn't hide the tab bar on Android. The page, with its draft, belongs to
  Settings' view model, so a tab switch or a second tap on the tab drops nothing, and Back asks first (§8). The hero
  above Settings' form (§4) is the fold's and waits for after 1.0.
- **ADR-0093 Deferred, "2.9a":** the wardrobe's detailed icons are ported, with the stitching's dashes and the blocks'
  letters, and recorded as a fifth golden, `items.json` (§6, §10).
- **ADR-0096 §5:** the Settings tab draws `SettingsRoute`; `TabPlaceholder` and `Placeholders.kt` go, and `RootRoute`
  takes its four tab factories as one `TabFactories` (§7).
- **ADR-0097 Deferred, "My family (2.9a)":** decided (§7); `HeroPicker` and `HeroOption` move from `onboarding` to
  `shared`, and the picker draws the dad's look when it is given one (§5).
- **ADR-0098 §2 and Deferred "2.9a, 2.9b":** the tabs' session holds Settings' view model beside home's, the
  timeline's and the map's, given `shows(SETTINGS)`; home reads again when Adventure shows, which is all "Your hero",
  the wardrobe and "My family" need to appear there.
- **ADR-0106 Consequences:** "Settings (2.9a) … use it too" is not so. Nothing in 2.9a reads or writes `HomeChoice`: a
  child removed or brought back is a fact home's next read meets (the use case falls back from a child who left,
  ADR-0087 §7). The reset when an import or a start over builds the tabs anew is 2.9b's, as ADR-0106 §8 says.

## Context
- **What exists on Android** (read on 2026-12-08):
  - **Application and Data: everything.** `GetHeroChoiceUseCase`, `UpdateHeroUseCase` (with `HeroEdit`),
    `GetProfileUseCase` (the profile carries `removedChildren`), `UpdateFamilyUseCase` (with `FamilyEdit`),
    `BringBackChildUseCase`, `DeleteChildForGoodUseCase`, `GetWardrobeUseCase` and `SetOutfitChoiceUseCase`, each
    with its `Default…`, and the store's `bringBack` and `deleteForGood`. **Nothing in Application or Data changes.**
  - **Presentation, shared:** `ChildDraft`, `FamilyDraft` (its comment names 2.9a), `ChildCardState`,
    `ChildEditorActions`, `ChildEditorCard`, `PartnerRow`, `SkinToneRow`, `DateRow`, `SheetError`,
    `ContentUnavailable`, `ReadableWidth`, `ScreenForegroundEffect`, `DiscardQuestion` with its dialog, `heroStyle`,
    `heroItem(look)`, `DadAppearance.heroFeatures`, `SagaTexts.skill`. `BirthDayEditorTests` says its My family cases
    come with 2.9a.
  - **Domain lacks three small rules** iOS's hero page uses: `DadAppearance.optionID(for:)`, `choosing(_:for:)` and
    `changingSkinTone(from:to:)`.
  - **`:heroart`** draws every item as the avatar wears it (`HeroItemArt.worn`), and its comments, `ArtStroke` (no
    dash), `ArtContent` (no text) and the contract helper (`HeroArtContract`, which refuses `text`) each say the
    detailed icons are 2.9a. `HeroItemIcon`, `HeroItemArt.icon` and the detailed variants don't exist, and no golden
    records them: `contract/hero-art/geometry/` has `dad.json`, `children.json` and `shapes.json`.
    iOS's `HeroArtContract` already writes a `text` field and a `dash` in a stroke.
  - **`:presentation`'s `HeroPicker`** draws each hero in the standard look and has no look menus; the skin tone row
    is drawn by `HeroStep`, not by it.
  - **The root:** `RootRoute(viewModel, onboardingFactory, homeFactory, timelineFactory, mapFactory)`, the tabs'
    session, `shows(tab)`; Settings draws `TabPlaceholder`. There is no navigation library and the build adds none
    (ADR-0096 §9).
  - **Strings: every one 2.9a needs is generated** (§10).
- **iOS** (`SettingsView`, `SettingsViewModel`, `SettingsPages`, `HeroSettingsView`/`ViewModel`,
  `WardrobeView`/`ViewModel`, `FamilyView`/`ViewModel`): Settings' presenter builds each page's presenter when its row
  is tapped (`SettingsPages`), pushes it, and holds it; the page is where the dad left it when the tab shows again.
  - **Your hero:** the chosen hero drawn alone, "It's only your look…", the skin tone row, "Your look" (four menus),
    the hero grid drawn with the tone and the look. Each change shows and is stored at once; saves run one after
    another, each sends only what differs from what the store holds (`HeroEdit`), a failed one puts the page back to
    what is stored unless a newer change is on its way, and says "Couldn't save. Please try again."
  - **Wardrobe:** the hero with the gear he wears, a section per skill he has an item for (Automatic, Nothing, then
    each item as a large detailed icon), one save at a time per slot with the last tap winning; "What your hero earns
    will be here." while he has nothing; no XP and nothing locked (ADR-0055 §8). The page reads each time it shows.
  - **My family:** the children's cards, "Add a child" (never past four), the removed children by name only, each to
    bring back or delete for good after a calm question that shows no counts, the partner row and the footnote. Save
    sends a `FamilyEdit`; bringing back and deleting for good save at once and keep the dad's unsaved changes;
    leaving with unsaved changes asks (ADR-0050).
  - **Above the fold** on a half-open Duo the hero stands over Settings, the wardrobe and the hero page, and "My
    family" draws a portrait of the family; flat, a single column, which is all Android has until after 1.0.
- **The tests to port:** `HeroSettingsViewModelTests` (11), `WardrobeViewModelTests` (11), `FamilyViewModelTests` (15),
  `FamilyRemovedChildrenTests` (14), the My family cases of `BirthDayEditorTests` (4), `FamilyDraftBindingTests`, the
  Domain's `DadAppearanceTests`; of `SettingsViewModelTests`, the cases of the pages (§4).
- ADR-0006 holds for every screen here: the look and the wardrobe are free and never earned or locked; no XP or
  level on a page; removing and bringing back change no one's standing; no counts when deleting for good.

## Decision

### 1. One pull request, two halves
The size is the roadmap's L, and it has two independent halves, as 2.5, 2.6, 2.7 had; they are a commit
boundary in one pull request, which gets both reviewers and runs both instrumented suites:
1. **2.9a-i, the models and the icons** (no screen, nothing in the root): the three Domain rules; `FamilyDraft.of`;
   the four view models with their JVM tests; the detailed icons, their golden and their drawing. The golden changes
   `contract/`, and the renderer changes `:heroart`, so the PR gets both reviewers and runs
   `:heroart:connectedDebugAndroidTest`.
2. **2.9a-ii, the screens:** `HeroPicker` to `shared`, the four screens, the root, `AppContainer`, the device tests
   and the sample for `ui-check-android`. It changes `presentation/root`, so it runs
   `:presentation:connectedDebugAndroidTest`.
- The architect proposed two pull requests, since a contract change is read best beside Swift's side and the screens
  by eye on a device; the step's task asked for one, so the commits keep the two halves in order.

### 2. Where the code goes (ADR-0007)

| Layer | Changes |
|---|---|
| Domain | `DadAppearance.optionID(part)`, `choosing(id, part)`, `changingSkinTone(from, to)` (§5) |
| Application, Data | nothing |
| `:heroart` | `HeroItemIcon`, `HeroItemArt.icon` and the detailed variants, `ArtStroke.dash`, `ArtContent.Text` and their drawing (§6) |
| `contract/` | `hero-art/geometry/items.json`, its row in `contract/README.md`; Swift's `ContractHeroArtTests.recordedItems` (§10) |
| Presentation | `settings/`, `hero/`, `wardrobe/`, `family/` (§4–§8); `shared/HeroPicker` and `HeroOption` (moved), `shared/PageTopBar`, `FamilyDraft.of`; `GuardedSheet.kt`'s `DiscardChangesDialog` becomes internal; `root/` (§7) |
| App | `AppContainer.settingsViewModelFactory(shown)`; `MainActivity` passes `TabFactories` |

### 3. The Settings list in 2.9a
- One section, drawn as the map's column: the large title "Settings" as a heading (`Strings.settings`), then
  "Hero & family" as the section's heading (`Strings.heroFamily`, in secondary text), then one card of three rows:
  `Your hero`, `Wardrobe`, `My family`. A row is a button (`clickable(role = Role.Button)`, at least 52 dp scaled with
  the font), its Material Symbols icon, its title, a chevron TalkBack skips, separated by the inset dividers the child
  editor uses.
- **No other row, section, footer or disabled placeholder.** 2.9b adds "Preferences" above, then "Your data",
  "Support", "About" and "Start over" below, in iOS's order, as sections of the same list; nothing here is reshuffled
  by it. As home does, `SettingsContent` isn't ported: the titles are `Strings` read where drawn (ADR-0098 §4), and what 2.9b's rows
  say comes with them.
- The hero above the fold, `loadHero`, `SettingsHero` and `getHeroChoice` in iOS's `SettingsViewModel` are the fold's,
  and not ported (§9): flat iOS draws the form alone.

### 4. View models: Settings holds the page, the page holds its own state
No navigation library (ADR-0096 §9): a page is a value in Settings' view state, so the tab keeps it across a switch
and the Activity's recreation, as iOS keeps the pushed page.
- **`SettingsViewModel(pages: SettingsPages, shown: Flow<Boolean>, scope) : ViewModel(scope), SettingsActions`**, in the
  root's tabs session, imports neither Compose nor `android.*`. `state: StateFlow<SettingsViewState>` is
  `SettingsViewState(page: SettingsPage?)`; `SettingsPage` is `Hero(model)`, `Wardrobe(model)` or `Family(model)`.
  - `open(row)` makes the page's view model through `SettingsPages` (iOS's `MakeHero`, `MakeWardrobe`, `MakeFamily`),
    once per tap, and ignores a tap while a page is open; `closePage()` clears it. `SettingsPages` is a plain class of
    three factories, so a test builds fakes; `MakeFamily` takes its `onSaved`, which is `closePage`.
  - **`shown`** (`root.shows(SETTINGS)`): on `true` the open page hears `settingsShown()`. The wardrobe reads again
    (iOS's `.task` runs again when the tab appears), unless one of its saves is under way; the other two ignore it.
    A recreation emits nothing.
- **A page's view model is a plain class** (`HeroSettingsViewModel`, `WardrobeViewModel`, `FamilyViewModel`), given
  Settings' scope, so what it started finishes when the page closes: a hero or outfit save under way when the dad goes
  back is stored, as iOS's presenter finishes its `Task`. None is an AndroidX `ViewModel`: nothing clears them; the
  closed one is simply unreferenced. Each exposes `state: StateFlow<…ViewState>`, one immutable snapshot per change,
  with `LocalizedText` for words and `:heroart`'s enums for drawings, never Domain types (ADR-0097 §3).
- **Reads and saves are the model's, as iOS's.** Saves that must reach the store in the order asked (the hero's) take a
  `Mutex`, which is fair (first come, first served); the wardrobe's per-slot queue (`savingSlots`, `nextChoices`) and
  "last tap wins" are ported as they are, on the main thread. A cancelled read or save shows nothing: a cancellation
  is rethrown, never an error (ADR-0088).
- **Tests, `SettingsViewModelTests`** (the pages' cases; iOS's others are 2.9b's): opening a page makes it once and
  ignores a second tap; closing clears it; the family's save closes the page; the wardrobe reads again when the tab
  shows and not while it saves; a recreation (a new collector) finds the page open.

### 5. "Your hero"
- **`HeroSettingsViewModel(getHeroChoice, updateHero, scope)`** is iOS's, line by line: a `Selection(heroID, skinTone,
  appearance)` with `edit(since:)` building a `HeroEdit` of only what differs; `current` (shown) and `stored`; a
  generation number; a failed save goes back to `stored` unless a newer change is on its way, with `Strings.saveFailed`.
  `selectHero(id)`, `setSkinTone(skin)` (the hair colour follows the tone while it is the old tone's own,
  `changingSkinTone`), `selectOption(row, option)` (an unknown part or option is ignored, `choosing`). No profile:
  `Strings.noProfileFound`; a failed read: `Strings.contentFailedToLoad`; neither offers "Try again", as iOS: going
  back and in builds a new model.
- **State:** `Loading`, `Failed(message)`, `Loaded(heroes: List<HeroOption>, selectedHeroID, skin: AvatarSkin,
  features: HeroFeatures, looks: List<LookRow>, error: LocalizedText?)`; `LookRow(part, title, options, selectedID)`
  with the content's option names as `LocalizedText.Bilingual`, in the content's order, the rows in the Domain's part
  order (iOS's `AppearanceSection`). `HeroSettingsActions`: `selectHero`, `setSkinTone`, `selectOption`.
- **Domain:** the three rules above, in `DadAppearance`, tested in `:domain` by `DadAppearanceTests` as the Swift
  suite of that name has them. They are Swift Domain rules without a golden (iOS tests them); the contract is unchanged.
- **Screen:** `HeroSettingsScreen(state, actions)` under a `PageTopBar` (back arrow, title "Your hero" as a heading), one
  column at most `ReadableWidth`: the chosen hero alone, `HeroAvatar(style, skin, features)` with no gear, large, hidden
  from TalkBack, as iOS's `HeroPreview`; `Strings.lookIsOnlyCosmetic`; the skin tone row in its card (`SkinToneRow`, as
  onboarding); "Your look" (§5's menus); the hero grid. The page's error above them, as `SheetError`.
- **`HeroPicker` and `HeroOption` move to `shared`**, and the picker gains `features: HeroFeatures?` (`null` in
  onboarding, which draws the standard look) so each card draws the dad's look. Its grid arithmetic (`heroColumns`,
  `HERO_CARD_MINIMUM`) is the wardrobe's too (§6) and is named for what it is, `gridColumns`.
- **"Your look":** a heading and a card of four rows; a row is the part's name at the start and, at the end, the chosen
  option and `symbol_unfold_more`; a tap opens a Material `DropdownMenu` of the part's options (stable API) anchored
  to the row, the chosen one marked. One node for TalkBack: `Role.DropdownList`, the part's name as its text and the
  option as its state ("Beard, Full"), the menu items radio buttons. The names are the content's, in the language shown.
  The row's name and value keep to one line each at the largest text sizes, wrapping to two lines instead of clipping
  (iOS's `fixedSize` note).

### 6. The wardrobe, and the detailed icons
- **`WardrobeViewModel(getWardrobe, setChoice, scope)`** is iOS's: `WardrobeContent(heroStyle, skin, features,
  gear: List<HeroItem>, medals, slots: List<WardrobeSlot>, emptyMessage)`; a slot per skill the hero has an item for,
  titled `SagaTexts.skill(skill)` with that skill's symbol, its options `automatic` ("Automatic", "The best one"),
  `hidden` ("Nothing") and each item by its id, `isSelected` matched through `item.has(id)` so a former id still shows
  as chosen (ADR-0048 §5). `select(slotID, optionID)` ignores an item not earned; the choice shows at once, then is
  stored one save at a time per slot. A failed read: `Strings.theWardrobeFailedToLoad`; a failed read after a good one
  (the tab shows again) keeps the wardrobe, as the map does, where iOS would say it failed. No XP, no "next title".
- **Screen:** `WardrobeScreen(state, actions)` under a `PageTopBar` ("Wardrobe"): the hero with his gear and his medals
  on a soft tint, `HeroAvatar(style, size = 200.dp, skin, features, items, medals)`, hidden from TalkBack; the empty
  line; a section per slot (heading with its symbol; a grid of tiles by `gridColumns`, minimum 120 dp scaled); the
  error; the footnote `Strings.gearFromTitlesExplainer`. A tile is a radio button of its slot's group
  (`selectableGroup`, `selectable(role = RadioButton)`), its icon (`HeroItemIcon`, 60 dp) hidden, the title, a border in
  the accent while chosen (2.5 dp).
- **The icons (ADR-0093 Deferred).** iOS's `HeroItemArt.icon(item)` is the worn art with `detailed: true`: stitching,
  buckles, letters and highlights, the steam at its fullest, a legendary item's glow part way. Android gets:
  - `HeroItemArt.icon(item)` and `HeroItemArt.item(item, detailed)`, ported node for node (design units, parts and
    names verbatim), and `HeroItemIcon(item, size)` in `:heroart`: the 24 × 24 canvas scaled to `size`.
  - **`ArtStroke.dash: List<Double>`** (empty by default) and **`ArtContent.Text(text, pointSize, color)`** in the model
    (the blocks' letters, iOS's `.text`, "black, rounded"), and their drawing in `ArtDrawing`: a dash is
    `PathEffect.dashPathEffect(intervals)` in design units (the leaf is drawn inside the root's scaled frame, and Skia
    dashes the path before that scale applies), stroke only, applying to a stroke and a strokeBorder alike;
    the text is `drawText` with a `TextMeasurer` (the API is stable since Compose 1.10), `FontWeight.Black`, centred in
    the node.
  - **The letters' typeface is the system's sans at Black, not iOS's SF Rounded.** Compose has no "rounded design", and
    a bundled font would add an asset for three letters at 5.5 units. The golden records the string, the size and the
    colour, not the glyphs, as it does for symbols, so it doesn't see the difference; the showcase draws the eight
    icons for the owner to compare with the simulator (open question 2).
- **Where it shows:** only the wardrobe draws an icon. The worn items on home and in the avatar keep `detailed:
  false`, so `dad.json` and `children.json` don't change.

### 7. The root, the container, and the Back button
- **`RootRoute(viewModel, onboardingFactory, tabs: TabFactories)`**, `TabFactories(home, timeline, map, settings)`:
  the fifth factory would make a seventh parameter, and each tab added one. `RootTab.SETTINGS -> Settings(viewModel,
  tabs.settings)`, as `Home` and `MapTab`: the view model from the tabs session, nothing drawn without one. The `else`
  branch, `TabPlaceholder` and `Placeholders.kt` are deleted; a device test that used the placeholder as "another tab"
  draws a plain `Text` through the slot.
- **`SettingsRoute(viewModel)`** collects the state with the lifecycle. With a page open it draws that page's route and
  installs a `BackHandler` for it (the page's own Back, §8); with none it draws the list, and Back is the root's:
  Adventure. The inner handler is registered later in the composition and so wins; a device test checks that Back from
  an open page returns to the list and the next Back to Adventure.
- **`AppContainer.settingsViewModelFactory(shown)`** builds `SettingsPages` from use cases already behind getters
  there: `DefaultGetHeroChoiceUseCase(content, store.profiles)`, `DefaultUpdateHeroUseCase(content, store.profiles)`,
  `DefaultGetWardrobeUseCase(content, store.profiles, store.progress, store.outfit, store.standing)`,
  `DefaultSetOutfitChoiceUseCase(…)` with the same five, `DefaultGetProfileUseCase(store.profiles)`,
  `DefaultUpdateFamilyUseCase(store.profiles)`, `DefaultBringBackChildUseCase(store.profiles)` and
  `DefaultDeleteChildForGoodUseCase(content, store.profiles, store.progress, store.standing, photos)`. As the others, a
  use case is built where it is used.
- **New Material Symbols drawables** in `:presentation` (ADR-0092): `symbol_unfold_more`, `symbol_person`,
  `symbol_checkroom`, `symbol_group`; the chevron is `:designsystem`'s `symbol_chevron_right`. No other asset.

### 8. "My family"
- **`FamilyViewModel(getProfile, updateFamily, bringBack, deleteForGood, onSaved, now, zone, scope) :
  ChildEditorActions`** is iOS's, with onboarding's and `ChildDraft`'s shared pieces. `ChildDraft.of(child, today)` and
  `FamilyDraft.of(profile, today)` are added (a stored day is `isDayChosen`; a child not born yet starts the picker at
  today), iOS's `init(_:today:)`.
  - `state`: `Loading`, `Failed(Strings.yourFamilyFailedToLoad` or `noProfileFound)`, `Loaded(FamilyForm)`;
    `FamilyForm(children: List<ChildCardState>, canAddChild, canRemoveChild, hasPartner, latestBirthDay, removed:
    List<RemovedChildRow>, isFamilyFull, canBringBack, canSave, hasUnsavedChanges, isSaving, error, deletion:
    DeletionPrompt?, isAskingToDiscard)`. `RemovedChildRow(id, name, bringBackLabel, deleteLabel)` carries the name and
    nothing else: no figure, date or count (ADR-0065 §4, ADR-0006).
  - `save()` sends `FamilyEdit.of(shown, …, edited, …)`, only what changed since the page opened or last saved; an
    edit made while it saves stays unsaved and the page stays open; a removal saved with the page staying open reads the
    profile again, so the child joins the removed ones. `bringBack(id)` and `confirmDeletion(id)` are acts that save at
    once (`act(on:)`): they read the family again and `rebase` the dad's unsaved changes on it, so a pending rename,
    removal, added child or partner switch stays pending. Only the act's own failure says it failed
    (`Strings.saveFailed`, `Strings.deleteFailed`); a failed read after it takes the row away and says
    `Strings.yourFamilyFailedToLoad`. Each act waits for the one under way. `requestDeletion(id)` asks with the name
    only (`Strings.deleteNamedForGoodQuestion`, `Strings.removeChildWarning`, "Delete for good", "Cancel").
  - **Leaving:** `goBack()` closes at once with nothing unsaved, else sets `isAskingToDiscard`; `discard()` closes,
    `keepEditing()` stays, and Save from the question saves, then closes (`onSaved`). Back is disabled while it saves
    or an act runs, as iOS's. `screenStarted()` after a stop reads `now()` again, so a child can be born today
    (`appBecameActive`).
- **Screen:** `FamilyScreen(state, actions)` under a `PageTopBar` with the back arrow (it asks first with unsaved work),
  the title "My family", and "Save" at the end (disabled until `canSave`). The column at most `ReadableWidth`: a
  `ChildEditorCard` per child keyed by id; "Add a child" while there is room; the removed children's card, if any, a
  heading "Removed from the family", `Strings.removedChildKept`, then per child the name and two buttons "Bring back"
  (hidden while the family is full, replaced once by `Strings.familyFull`) and "Delete for good", side by side or, at the
  accessibility text sizes, stacked (`AdaptiveStack`), named for TalkBack by the child (`bringBackNamed`,
  `deleteNamedForGood`); `PartnerRow`; the footnote `Strings.removeChildKeepsProgress`. The error is pinned above the
  navigation bar as onboarding's. The deletion question is a Material `AlertDialog` (a calm title naming the child, the
  message, the destructive "Delete for good", "Cancel"); the unsaved-changes question is the shared
  `DiscardChangesDialog` (§2) with Save, since Save is on the page.
- **The tab bar stays** (open question 3). iOS hides it so a second tap on the tab can't pop the page and drop the
  changes (ADR-0061 §2). Here `select` of the shown tab does nothing and the draft lives in Settings' view model, so
  another tab and back finds it; only the process ending loses it, as on iOS.
- **ADR-0006:** removing a child, bringing them back and deleting for good change no one's XP, title or standing; the
  question for deleting says what goes with no count; no message names a loss or a streak. Deleting is the dad's own act.

### 9. What is left out, and the step that brings it
| iOS has | Android | When |
|---|---|---|
| The hero above Settings' form, the wardrobe's and the hero page's panes, "My family"'s portrait above the fold (ADR-0043, ADR-0061 §4) | one column on every window, the rail beside it on a wide one | after Android 1.0 ("fold postures") |
| A link that arrives while an editor holds changes waits (ADR-0050 §4, `UnsavedWork`) | no links yet | 3.2 |
| Preferences, Your data, Support, About, Start over; the tabs rebuilt after an import or a start over and `HomeChoice`'s reset | not drawn | 2.9b |
| The reminder's row and page | not drawn | 3.1 |
| The tab bar hidden while "My family" holds changes | kept (§8) | open question 3 |

### 10. Strings, privacy, contract, checks
- **Strings: none is added.** Every one exists in the shared catalogs and `names.json` (`settings`, `hero_family`,
  `your_hero`, `wardrobe`, `my_family`, `your_look`, `hair`, `hair_colour`, `beard`, `glasses`, `look_is_only_cosmetic`,
  `your_skin_tone`, `automatic`, `the_best_one`, `nothing`, `hero_earnings_empty`, `gear_from_titles_explainer`,
  `the_wardrobe_failed_to_load`, `your_family_failed_to_load`, `add_a_child`, `removed_from_the_family`,
  `removed_child_kept`, `bring_back`, `bring_back_named`, `delete_for_good`, `delete_named_for_good`,
  `delete_named_for_good_question`, `remove_child_warning`, `family_full`, `remove_child_keeps_progress`, `save`,
  `save_failed`, `delete_failed`, `cancel`, `discard`, `keep_editing`, `discard_changes_question`, `back`,
  `no_profile_found`, `content_failed_to_load`, the skills' names). `Android.xcstrings` and `names.json` are unchanged;
  nothing is written by hand (ADR-0085). The content's option names (`appearance.json`) are `Bilingual`.
- **Privacy** (ADR-0051, ADR-0083 §7): **no stored field, library, permission, manifest component or `<queries>`
  changes.** The hero, the look, the wardrobe, the children and the removed children are stored and described
  already (`docs/play/data-safety.md`, both privacy pages, which name the removed children, the look and the
  wardrobe); this step is a screen that edits them. `manifest-allowlist.txt`, `libs.versions.toml`, `data-safety.md`
  are unchanged. Both privacy pages gain a sentence, and `data-safety.md`'s log a row, on what Settings changes and
  that a removed child is kept until deleted for good, which deletes their entries and photos, as each step has said
  what the build does.
- **Contract: one new golden**, `contract/hero-art/geometry/items.json`: the eight icons, `HeroItemArt.icon(item)` for
  each `HeroItem` case, in the grammar of `dad.json` (a leaf's `text` as `<text> <size> <colour>`, a stroke's `dash`),
  recorded by `ContractHeroArtTests.recordedItems` through a new `ItemsContract`. The Kotlin replay
  (`ContractHeroArtTests` in `:heroart`'s tests) lifts `HeroArtContract`'s refusals of `text` and `dash` and compares the
  eight trees by bits. Recorded and ported in one PR, so `android/contract-pending.json` stays `[]`. **`dad.json` and
  `children.json` stay byte for byte** (the worn items aren't detailed); a diff there is a bug in the port of Swift's
  recorder. `contract/README.md` gets its row; `ContractCoverageTests` passes because the golden is replayed.
- **Tests, JVM:** §4–§8: `SettingsViewModelTests`, `HeroSettingsViewModelTests`, `WardrobeViewModelTests`,
  `FamilyViewModelTests`, `FamilyRemovedChildrenTests`, the My family cases of `BirthDayEditorTests`,
  `FamilyDraftBindingTests`, `DadAppearanceTests` (`:domain`), `HeroItemArtTests` (the eight icons' parts, a dash and a
  letter only in the detailed ones), `ContractHeroArtTests.recordedItems` (Kotlin), and the Swift
  `ContractHeroArtTests.recordedItems`; each as its Given/When/Then.
- **Device tests** (`.claude/rules/android.md`): `:heroart:connectedDebugAndroidTest` (the renderer and an avatar's
  builders change: `HeroItemIconDeviceTests`: a dash and a letter draw, a legendary icon glows) in 2.9a-i;
  `:presentation:connectedDebugAndroidTest` (the root changes) in 2.9a-ii, with `SettingsScreenDeviceTests`,
  `HeroSettingsScreenDeviceTests`, `WardrobeScreenDeviceTests`, `FamilyScreenDeviceTests` and `RootRouteDeviceTests`
  for `TabFactories` and Back. `:designsystem`, `:app` and `:data` suites aren't required: the design system, the
  strings' generator and the photo and copy code don't change. `./gradlew :contractreplay:test` and the whole `check`
  once before each PR.
- **Drawn by `ui-check-android`** (2.9a-ii): Settings in `en` and `el`, dark, font 2.0, on a wide window
  (2560 × 1600); each page from its row and back; "Your hero" changing a menu, a tone and a hero; the wardrobe of the
  sample family (Μαρία: the gear her titles bring; a family with nothing earned: the empty line) and a tap on a tile; "My
  family" with a removed child (remove a child and Save, then bring back; delete for good from the question), at four
  children (no "Add a child", no "Bring back"), with a rename unsaved and Back asking, and Save from the question.
  The icons' showcase page against the simulator, by eye (2.9a-i).

## Risks
- **Coroutines and threads:** every action runs on the main thread (`Dispatchers.Main.immediate`); the hero's saves
  take a fair `Mutex`, and a failed one acts only if no newer change was asked (generation). A page's coroutines run in
  Settings' scope and outlive the page by design (a save in flight when the dad goes back finishes), and a read that
  ends after the page closed changes an unreferenced model. Tests use one dispatcher for Settings and its pages.
- **The family's rebase** (`act`, `rebase`, `FamilyEdit.appliedTo`) is the subtle part of iOS's `FamilyViewModel`: a
  pending removal or a draft's picker day must survive an act. Its 29 Swift cases are ported as they are, and the
  `NFC`/`NFD` rule of `FamilyEdit` and the zone (`BirthDayEditorTests`' Auckland and Los Angeles cases) are checked
  there.
- **A name field's text** belongs to the screen (`rememberTextFieldState`), as in onboarding: after a bring-back the
  existing cards keep their text through their ids; a card for a child new to the list starts from the model's.
- **Back handlers nest:** the page's `BackHandler` must win over the root's. A device test checks it; if it doesn't on
  the A32, `SettingsRoute` takes Back itself and calls the root's when no page is open.
- **The renderer:** a dash and a text leaf are new paths in `ArtDrawing`. A dash on a strokeBorder of an uneven
  rounded rectangle must follow the inset shape as iOS's does; checked on the device by eye and by the stitching's
  pixels. The text leaf measures with the system's font, which differs across phones by a pixel or two at 5.5 units.
- **The golden is recorded by Swift first:** a mistake in its grammar fails the Kotlin replay, not the Swift test; the
  replay names the first part that differs (`HeroArtContract`).
- **SwiftData migrations, Swift 6 strict concurrency, iOS 26 API availability:** not touched. The one Swift change is a
  contract test and its `ItemsContract` (`Encodable`, built from internal `HeroItemArt` through `@testable import`,
  as the other contracts are); nothing is stored and no Apple API is added.
- **Compose API availability** (read on 2026-12-08): `PathEffect.dashPathEffect(intervals, phase)` (since 1.0.0),
  `DrawScope.drawText(textMeasurer, …)` (no longer experimental, 1.10) and `DropdownMenu`, `AlertDialog` are stable in
  the BOM in use (2026.11.01, Compose 1.13); no opt-in is added.
- **ADR-0006:** the look and the wardrobe are free, never earned, locked or celebrated, and nothing says what the next
  title brings; "My family" names no loss, count or deadline; removing is reversible and deleting is asked once, calmly.

## Rejected
- **A navigation library (androidx.navigation) for three pages:** a dependency, a back stack beside the root's, and
  state that must be saved twice, for a stack of depth one.
- **A page per `ViewModel` in the tabs session:** one more session or store per page and a way to clear it on pop; the
  page is short-lived and Settings' scope is all it needs.
- **A `Settings` placeholder row for each 2.9b section:** a dead row says "coming"; nothing here promises (ADR-0096 §5).
- **Hiding the navigation bar while "My family" holds changes:** it needs the root to know a page's state and a
  second source for the bar; the draft's home makes it unnecessary.
- **The wardrobe drawing the worn items instead of the detailed icons:** no new golden, but the stitching, letters and
  highlights iOS gives the large size would be missing, against ADR-0093's plan, and "the same drawing at two sizes" is
  what iOS does.
- **Bundling a rounded font for three letters:** an asset, a licence and a check in the manifest-free build for 5.5 units
  of text.
- **A separate golden for the icons' tree and for the dashes:** one file, `items.json`, in `dad.json`'s grammar.
- **Reading `HomeChoice` from Settings:** nothing in 2.9a needs it (header).

## Deferred
- Everything in §9, each with its step.
- `outlineVariant` as a recorded token from iOS's separator (ADR-0092 Deferred named "the first screen that draws
  one, 2.9a"): the child editor already draws dividers with the theme's default, and Settings' list and cards use the
  same. Nothing in `:designsystem` changes here; the token goes with a design-system step of its own (open question 4).
- Reference PNGs of the eight icons beside iOS's in `contract/hero-art/reference/` (`Tools/LaunchLogo`): the showcase
  draws them for the eye; the PNGs would join the 20 already there if the owner wants them.

## Open questions, as decided (2026-12-08)
1. **One pull request (§1).** The step's task asked for one; 2.9a-i and 2.9a-ii are a commit boundary inside it.
2. **The blocks' letters in the system's Black sans (§6)**, measured at density 1 so the phone's font size leaves the
   art as it is; no bundled font for three letters.
3. **The navigation bar stays while "My family" holds changes (§8)**: the draft survives a tab switch.
4. **`outlineVariant` waits** for a design-system step of its own.

## Verification status
No Apple API is relied on (the change is Android's). Sources read on 2026-12-08:
- Android's use cases, `FamilyEdit`, `HeroEdit`, `DadAppearance`, `FamilyDraft`, `ChildEditorCard`, the root, the
  container and `:heroart`'s item art and its comments, as §Context says; iOS's Settings, Hero, Family and Wardrobe
  views, view models and `HeroItemArt`, `HeroItems`, `HeroPicker`, `HeroPickerContent`, `HeroArtContract`, and the
  names of their suites.
- Android Developers' references for `PathEffect.dashPathEffect` and `DrawScope.drawText` with a `TextMeasurer`, by
  search; both compile and draw on `spike36` (the dash stays in design units, §6).

To try (on `spike36`, then the owner's A32):
- Back from an open page, then from the list; the page after a tab switch and after rotating the phone.
- TalkBack on a look row ("Beard, Full"), a wardrobe tile ("selected"), a removed child's two buttons (named by the
  child) and the deletion question.
- The icons beside the simulator's: the stitching's dashes, A, B and C, the glow; at font 2.0 the tiles one per row.
- A Greek name with a combining accent, renamed, saved: one change in the stored edit (`NFC`/`NFD`).

## Consequences
- The dad can change his hero and look, choose what the hero wears, and edit his family, bring back or delete a child,
  as on iOS; Android's Settings has three rows and grows without a row being redrawn.
- `:heroart` gains the icons and two small model fields; `contract/` gains one golden, which a Swift change to an icon
  can't miss.
- The root's factories are one object, and the placeholder file is gone.
- Android lacks the fold's panes until after 1.0, and the partner's link waiting for unsaved work until 3.2.
