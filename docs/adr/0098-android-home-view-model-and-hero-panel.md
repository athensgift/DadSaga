# ADR-0098: Android's home, part one: `HomeViewModel` reads home's one query when Adventure shows, on coming back and at midnight, and maps it to a view state of `:heroart`'s enums and `LocalizedText`; the tabs' view models live in one `ViewModelSession` the root keeps while it shows the tabs; the root says which tab shows, as a flow; `LocalizedText` gains `Joined`, `AndList` and `Day`, so dates and joined lines are resolved where they are drawn; the dad drawn with his look, gear and medals beside his children; the cards and the firsts shown, not yet opened; two pull requests, the model first

**Status:** Accepted (2026-12-02; proposed 2026-12-02). The architect drafted it for Android PR 2.6a (`android-plan.md` §5, Phase 2:
"Presentation | home I: view model, view state, cards, hero panel | L"), on `feature/android-home`. The row is more than
one review reads well, so §12 proposes two pull requests, as 2.5b was split (ADR-0097 §12). The owner agreed to the
split, to the firsts shown read-only in 2.6a, to `workspace_premium` for the title line and to the busy sample family:
- **2.6a-i:** the view model, the view state and its mapping, the root's tabs session and its "which tab shows",
  `LocalizedText`'s three new kinds, with their JVM tests and the strings' read-back, and this record.
- **2.6a-ii:** the screens, the wiring, the drawables, the debug build's busy sample family, and the device tests.

It answers ADR-0096's and ADR-0097's "Deferred" on the tabs' view models, on leaving Adventure, on dates a view model
formats and on `DadAppearance` → `HeroFeatures`, and changes:
- **ADR-0096:**
  - §2: `LocalizedText` gains `Joined(parts, separator)`, `AndList(parts)` and `Day(date)` (§6).
  - §3: `RootViewModel` gains `tabsSession()`, one `ViewModelSession` for the tabs' view models while it shows the tabs,
    ended when it leaves them (2.9b) or is cleared; and `shows(tab)`, a flow of whether that tab is the one shown (§2).
  - §5: `RootRoute` draws Adventure through home; Timeline, Map and Settings keep `TabPlaceholder`.
  - Deferred: the tabs' view models and their scope, leaving Adventure, and how a view model formats dates are decided.
- **ADR-0097:**
  - Deferred: the tabs' view models in a `ViewModelSession`, `DadAppearance` → `HeroFeatures` and dates a view model
    formats are decided.
  - §9: `ContentUnavailable`'s centred column is drawn inline too, for home's empty adventure, through one shared
    content composable.
- **ADR-0092:** §4: `IconLabel` becomes public with a font parameter: home's title line and its empty firsts are its
  second and third users.

## Context
- **What iOS's home does** (`Presentation/Home`, and in `Presentation/Shared`: `Companion`, `OnTheWayMark`,
  `HeroGearLook`, `DadAppearanceChoice`, `HeroLook+Avatar`, `Skill+Symbol`):
  - **`HomeViewModel`** is `loading`, `loaded(HomeContent)` or `failed(LoadFailure)`.
    - `onAppear` (each time the tab appears), `appBecameActive` (back from the background, and at midnight through
      `NSCalendarDayChanged` while home is on screen) and `selectChild` read `GetHomeOverviewUseCase` again.
    - `appBecameActive` does nothing while a load is under way or the state is loading.
    - Each load takes a number; only the latest may change the screen. Choosing a child moves the number on at once.
    - With no profile it fails with "No profile found."; a throw on the first load fails with "Content failed to load."
      and "Try again"; a throw once loaded keeps what home showed, and a child chosen for that load goes with it.
  - **`HomeContent`** holds:
    - the hero: his class's title ("Hero" without one), his tagline (none while the shown child isn't born), his
      look, skin tone, the dad's own look (`DadAppearance`), the gear he wears (`equippedGear`, by its content
      `look`, unknown looks dropped) and one medal per boss beaten with any child;
    - the companions: every child beside the dad, drawn at their stage today, with the traits their captured firsts
      give, and "Name, on the way" for VoiceOver before the birth;
    - the companion line: one child "Νίκος · 10 μηνών"; several, their names joined by " · ";
    - the child tabs (several children only) and the selected child's line, "Name · age", under them;
    - the dad's title line, "Level 4 · Steady hands", spoken with a comma (ADR-0059 §1), and the four skills, each
      with its symbol, its name and its growth; VoiceOver hears "Your skills" and the four names as a list ("…, Patience
      and Resilience"), never a number (ADR-0059 §2);
    - the world's title and tagline, the arrival line before the birth, the "coming soon" message beyond the content;
    - the cards: today's quests, then the world's bosses. A quest shows its skill, its tip's title as a hint and "Done
      N times"; a boss shows "BOSS" and, once recorded, "Defeated · badge" ("You were there · badge" for a situational
      one, ADR-0079);
    - "When life changes" (ADR-0053 §5), the offers (title card, film, reminder) and the world chosen on the map
      (ideal line, "Back to the current world");
    - the legendary moments: the number captured without a total (ADR-0020 §4), a gold card per first, newest first,
      "👣 First steps" over "Mar 5, 2026 · what he wrote", the date `Date.FormatStyle(date: .abbreviated)` in the
      phone's zone; the empty prompt before or after the birth; the add button, the cover and the photo viewer.
  - **`HomeView`** in one column (ADR-0066 on iPhones and iPads), at most `readableWidth`, padded `DSSpacing.m`:
    - the navigation bar's large title is the hero's title;
    - the hero panel: `FamilyStage` (the dad 210 pt at most, shrunk so he and his children fit the width; children at
      0.62 of his height, overlapping by 0.06; the first half of them on his left; each on his ground line; a tap
      selects a child and makes it cheer), on a radial glow of his tint (28 % to 0, from 10 pt out to 150 pt),
      `DSSpacing.xl` above; the companion line in headline, the tagline in subheadline; `StandingPanel` on the surface
      (the title line with `laurel.leading`; `SkillMarks`: four 36 pt circles scaled like headline, the symbol at 0.56
      of the side, pale above its fill level and the accent below it, all four in a row when they fit, else two by two,
      else one column with the name beside);
    - the adventure: the child picker (segmented), the offer, `WorldHeader`, the empty message, the cards, the
      situational row and the moments section;
    - the celebration, the Undo bar and the sheets.
- **What Android has:**
  - `GetHomeOverviewUseCase` (2.1c, ADR-0087 §7): one read, a `HomeOverview` built from its inputs with the app's
    rules, golden-checked for the child and world it chooses and the split of the bosses.
  - The root (ADR-0096): four tabs, `TabPlaceholder` for each; onboarding's view model in a `ViewModelSession`
    (ADR-0097 §5).
  - `:heroart`'s `HeroAvatar(style, size, skin, features, items, medals, cheerTrigger, contentDescription)` and
    `ChildAvatar(stage, gender, skin, size, cheerTrigger, traits, contentDescription)`, with their aspect ratios and
    ground insets; `HeroFeatures`, `HeroItem`, `ChildTrait`, `HeroStyle.tintInk`.
  - `:designsystem`'s `QuestCard`, `IconTile`, `CardTitle`, `AdaptiveStack`, `scaled`, the `xp`, `legendary` and
    `boss` tints, `DSTint`'s ghost and wash opacities; `IconLabel` internal.
  - `presentation/shared`: `AvatarLook` (skin, gender, `heroStyle(look)`, `bilingual()`), `CompanionStage`,
    `CompanionFigure` (without traits or a cheer), `ContentUnavailable`, `ReadableWidth`, `text()`, `appLocale()`.
  - Every string home shows in this PR already has a name in `names.json` (§9).
  - `LocalizedText` is `Resource`, `Plural`, `Verbatim` and `Bilingual`. Nothing joins two texts or formats a date.
- **What the platform documents** (read 2026-12-02):
  - `android.icu.text.ListFormatter`: API 26; `getInstance(Locale, Type, Width)` API 33; `format(Collection)` calls
    `toString()` on each item; English's three-item pattern is "{0}, {1}, and {2}".
  - `java.time.format.DateTimeFormatter.ofLocalizedDate(FormatStyle)`: API 26; "The exact format pattern used varies
    by locale"; the locale is the formatter's, set with `withLocale(Locale)`.
  - Material Symbols Rounded on `fonts.gstatic.com`: `extension` (filled), `hourglass`, `self_improvement`,
    `local_fire_department` (filled), `star` (filled), `auto_awesome` (filled), `workspace_premium` (filled) and
    `military_tech` exist; there is no `laurel`.
- **ADR-0006:** home shows no XP, no next title, no streak, no deadline and no total of firsts. The level beside the
  title is ADR-0059's, on home and the title card only.

## Decision

### 1. Where the code goes
- **`:presentation`:**
  - `app.dadsaga.presentation.home`: `HomeViewModel`, `HomeViewState` (with `HomeContent` and its parts),
    `HomeActions`, `HomeContentMaker` (the overview → `HomeContent` mapping), `HomeTexts` (iOS's `HomeStrings`),
    `SkillMarkLook`, `NextDay` (`untilNextDay`); in 2.6a-ii `HomeScreen` with `HomeRoute`, `HeroPanel`,
    `FamilyStage`, `StandingPanel` (with `TitleLine` and `SkillMarks`), `AdventureList` (with `ChildPicker`,
    `WorldHeader`, `EmptyAdventure`) and `MomentsSection` (with `MomentCard`).
  - `app.dadsaga.presentation.shared`: `AvatarLook` gains the look, gear and trait mappings (§5);
    `CompanionFigure` gains `cheerTrigger` and `traits`; `ContentUnavailable`'s column is shared (§7).
  - `app.dadsaga.presentation.root`: `tabsSession()` and `shows(tab)` (§2); `RootRoute`'s Adventure slot.
  - Seven Material Symbols drawables (§9).
- **`:localization`:** `LocalizedText`'s three new kinds and their branches in `resolve` (§6).
- **`:designsystem`:** `IconLabel` public, with `font: DSFontSpec = DSFont.caption`. Nothing else.
- **`:app`:** the container's `homeViewModelFactory(shown)`, `MainActivity`'s wiring; in the debug source set, the
  busy sample family (§11).
- **No Application, Domain or Data change.** `GetHomeOverviewUseCase` gives everything home shows. `ModuleRules`
  gains no arrow.

### 2. The tabs' session, and which tab shows
- **`RootViewModel.tabsSession()`** gives one `ViewModelSession` for the tabs' view models: home's now, the
  timeline's (2.7) and Settings' (2.9a) later; the map's is decided in 2.8. It follows onboarding's pattern (ADR-0097
  §5): made on first ask while the state is `Home`, kept across the Activity's recreations, `null` in any other state,
  ended when the root leaves `Home` (start over and import, 2.9b) and in `onCleared()`. iOS builds the tabs' presenters
  together when home begins and drops them for onboarding; one session is that.
- **`RootViewModel.shows(tab): Flow<Boolean>`** is `state.map { it is Home && it.selectedTab == tab }`,
  `distinctUntilChanged()`. The root owns the selection, so it says when a tab shows; a recreation of the Activity
  emits nothing new.
- **Home reads it.** The container passes `root.shows(ADVENTURE)` to home's factory. The view model collects it in its
  scope:
  - `true` is iOS's `onAppear`: home reads its query again (2.6b adds the situational row's new visit here, 2.8 the
    map's tab);
  - `false` is iOS's `leftForAnotherTab`: nothing in 2.6a; 2.6c counts the departures there for the Undo bar
    (ADR-0021, ADR-0061).

  So a tab switched back to reads again, as iOS's `.task` does, and a turned phone doesn't, as ADR-0061 asks.
- **`RootRoute(root, onboardingFactory, homeFactory)`:** for Adventure it gets `HomeViewModel` from the tabs session
  through the factory and draws `HomeRoute`; nothing is drawn when the session is `null`. `RootScreen`'s `tabContent`
  slot stays, so its device tests pass stubs.

### 3. The view model
- **The constructor:** `HomeViewModel(getOverview: GetHomeOverviewUseCase, shown: Flow<Boolean>, now: () -> Instant =
  Instant::now, zone: () -> ZoneId = ZoneId::systemDefault, scope) : ViewModel(scope), HomeActions`. The scope
  defaults to a `SupervisorJob` on `Dispatchers.Main.immediate`, as the root's and onboarding's do. It imports neither
  Compose nor `android.*`.
- **`load()`**, iOS's, on the main thread:
  - it takes the next generation number and counts itself under way;
  - it calls `getOverview.execute(selectedChildID, null, now())`; the world chosen on the map is 2.8's;
  - `null` → `Failed(Strings.noProfileFound, Strings.tryAgain)`;
  - an overview → `Loaded(HomeContentMaker.make(overview, zone()))`, and `selectedChildID` becomes the overview's
    child, only if its number is still the latest;
  - an `Exception` → when home has loaded before, it stays as it was and the selected child goes back to the one
    shown; otherwise `Failed(Strings.contentFailedToLoad, Strings.tryAgain)`. A `CancellationException` is rethrown.
- **Actions** (`HomeActions`, so the screen's device tests pass a recorder):
  - `retry()`: only from `Failed`. It moves to `Loading`, then loads.
  - `selectChild(id)`: nothing for the child already chosen. Otherwise the choice changes, the generation moves on at
    once (a load under way can't put the old child back), and it loads.
  - `onForeground()`: iOS's `appBecameActive`. It loads unless the state is `Loading` or a load is under way. The
    route calls it when the screen starts again after a stop, and at each midnight while home is started.
- **Midnight:** `untilNextDay(now, zone)`, a pure function, is the time to the start of the next day in `zone`
  (`now.atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone)`, which handles a day that starts after a DST gap),
  plus one second. `HomeRoute` runs a loop in `LifecycleStartEffect`: `delay(untilNextDay(...))`, then
  `onForeground()`; it is cancelled in `onStopOrDispose`, so it runs only while home is on screen. Coming back from a
  stop reads again anyway.
- **No `SavedStateHandle`:** the chosen child isn't kept across the process's death; home opens on the first child,
  as iOS does.

### 4. The view state
- **`HomeViewState`** is `Loading`, `Failed(message, retry)` (both `LocalizedText`) or `Loaded(content: HomeContent)`.
- **`HomeContent`:**
  - `heroTitle: LocalizedText`: the large title and the dad's name for TalkBack;
  - `hero: HomeHero(style: HeroStyle, skin: AvatarSkin, features: HeroFeatures, items: List<HeroItem>, medals: Int)`;
  - `heroTagline: LocalizedText?`;
  - `companionLine: LocalizedText`;
  - `companions: List<Companion>`, `Companion(id, spokenName: LocalizedText, stage: CompanionStage, gender:
    ChildGender, skin: AvatarSkin, traits: Set<ChildTrait>)`;
  - `selectedChildID: UUID`;
  - `childTabs: List<ChildTab>` (empty for one child), `ChildTab(id, name: LocalizedText)`;
  - `selectedChildLine: LocalizedText?` (several children only);
  - `title: TitleLine?`, `TitleLine(text, spoken)`;
  - `skills: SkillMarks(spoken: LocalizedText, marks: List<SkillMark>)`, `SkillMark(symbol: CardSymbol, name:
    LocalizedText, growth: Double)`;
  - `worldTitle`, `worldTagline`, `arrivalLine`, `emptyMessage`: each `LocalizedText?`;
  - `cards: List<HomeCard>`, `HomeCard(id, kind: CardKind, title, subtitle, symbol: CardSymbol,
    footnote: LocalizedText?, hint: LocalizedText?, skill: LocalizedText?)`, quests then bosses;
  - `moments: Moments(count: Int, cards: List<MomentCard>, emptyText: LocalizedText)`, `MomentCard(id: UUID, title,
    subtitle)`.
- **`CardSymbol`** is `CARE`, `PLAY`, `PATIENCE`, `RESILIENCE` or `BOSS` (iOS's `Skill.symbol` and `flame.fill`); the
  screen maps it to a drawable, so the state holds no resource id. `CardKind` is `QUEST` or `BOSS`.
- **No Domain type and no resolved string**, as onboarding's (ADR-0097 §3): `:heroart`'s enums, ids, numbers and
  `LocalizedText`. iOS's `HeroLook`, `SkinToneChoice`, `DadAppearanceChoice`, `HeroGearLook`, `GenderChoice` and
  `CompanionTrait` aren't ported.
- **Fixed labels are read where drawn:** "BOSS" (from `CardKind.BOSS`), "Legendary moments". The state carries what the
  view model decides.

### 5. The overview, mapped
`HomeContentMaker.make(overview, zone)` is pure and holds iOS's `makeContent`, `questCards`, `bossCards`,
`companions`, `makeTitleLine`, `makeSkillMarks` and `MomentsFormatter.section`:
- **The hero:** `catalog.hero(profile)` (the first class when his is gone); its `title.bilingual()`, or `Strings.hero`
  without one; its tagline only while the shown child is born; `heroStyle(look)`; `dadSkinTone.avatarSkin`;
  `dadAppearance.heroFeatures`; `equippedGear.mapNotNull { heroItem(it.look) }`; `progress.allDefeatedBossIDs.size`.
- **`AvatarLook` gains**, each tested both ways where both exist:
  - `DadAppearance.heroFeatures`: hair, hair colour, beard and glasses, case by case (the carried-over mapping);
  - `heroItem(look: String): HeroItem?`: `burpCloth`, `burpClothGold`, `mug`, `thermos`, `duck`, `blocks`,
    `diaperBag`, `megaBag`; any other look is `null`, as iOS drops it;
  - `childTrait(content: String): ChildTrait?`: `smile` and `laugh` → `SMILE`, `tooth`, `walk` → `WALKS`, `party-hat`
    → `PARTY_HAT`; `crawl` and the rest `null`.
- **The companions:** `profile.children` in order; `CompanionStage.of(child.age(overview.today))`; the traits of the
  child's captured firsts (`moments.capturedFirstIDs`); `spokenName` `Strings.namedOnTheWay(name)` on the way, else the
  name.
- **Ages** (`HomeTexts.age`, iOS's `ageText`): `Strings.onTheWay` before the birth, `Strings.newborn` at 0 months,
  `Strings.monthsOld(n)` up to 23, `Strings.yearsOld(n / 12)` from 24. The relative age is a string with a number,
  not a date.
- **Lines:** one child `Joined([Verbatim(name), age])`; several, `Joined(names)` and the selected child's line.
- **The title line:** `Joined([Strings.level(order), name])`, spoken `Joined(…, ", ")`; none without titles.
- **The skills:** the four in `Skill` order, `growth` the `SkillGrowth`'s value as it is (2.6c makes a mark wait for
  its celebration); spoken `Joined([Strings.yourSkills, AndList(names)], ", ")`.
- **The world:** `shownWorld`'s title and tagline; the arrival line (`Strings.unbornHint`) before the birth; the empty
  message (`Strings.adventuresComingSoon`) beyond the content.
- **The cards:** each quest of `overview.quests` with its skill's symbol and name, its tip's title as the hint and
  `Strings.doneTimes(n)` when done with this child; then each boss of `overview.bosses`, `BOSS`, with
  `Joined([Strings.defeated or Strings.youWereThere, badge])` once recorded with this child
  (`HomeTexts.recorded(boss)`, ADR-0079 §2). The content's text is `bilingual()`.
- **The moments:** `moments.moments(child.id)`, newest first; title `Joined([Verbatim(emoji), title], " ")`; subtitle
  `Joined([Day(date in zone), Verbatim(note)])`, the note left out when there is none; the count; the empty text
  `Strings.firstsEmptyUnborn` before the birth, `Strings.firstsEmpty` after.

### 6. Text that is joined, listed or dated
- **`LocalizedText` gains three kinds** in `:localization` (ADR-0096 §2):
  - `Joined(parts: List<LocalizedText>, separator: String = " · ")`: the parts resolved, then joined. iOS writes the
    same literal separators.
  - `AndList(parts: List<LocalizedText>)`: the parts resolved, then `ListFormatter.getInstance(locale, Type.AND,
    Width.WIDE).format(...)`, iOS's `.list(type: .and)`.
  - `Day(date: LocalDate)`: `DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)`, iOS's
    `.abbreviated` date ("Mar 5, 2026", «5 Μαρ 2026»).

  `locale` is the resources' first, which `resourcesInAppLanguage()` made the language shown, so a date follows the
  words around it. A phone in French reads English dates as `Locale.ENGLISH` ("Mar 5, 2026") where iOS's en_FR writes
  "5 Mar 2026": accepted, as the words around it are English too.
- **So a view model formats a date by choosing the day,** in the phone's zone, and the text is made where it is drawn,
  in the language shown. A view state outlives a change of language (ADR-0096 §2), and Glance and notifications resolve
  through the same resolver (3.1a, 3.3b). This answers ADR-0096's and ADR-0097's "dates a view model formats". A
  control that shows its own value still formats it itself (ADR-0097 §6).

### 7. The screen (2.6a-ii)
- **`HomeRoute(viewModel)`** collects the state with the lifecycle, calls `onForeground()` on a start after a stop
  (the root's pattern) and runs the midnight loop (§3). **`HomeScreen(state, actions)`** is stateless.
- **One column on every window** (ADR-0084 on ADR-0066): a `LazyColumn` filling the tab, its items at most
  `ReadableWidth` wide, centred, padded `DSSpacing.m`, inside the safe drawing area. On a phone the bar is below it; on
  a wide window the rail is beside it (ADR-0096 §5) and the column stays centred. Its list state is saveable, so the
  scroll outlives a switch of tab and a recreation (ADR-0096 §5's state holder).
- **In order:**
  - the hero's title in `DSFont.largeTitle`, a heading, at the start (iOS's large title, which scrolls away here);
  - **`HeroPanel`:**
    - `FamilyStage`, `DSSpacing.xl` below the title, on a 300 dp radial glow of the hero's `tintInk` (28 % to 0, from 10
      dp out to 150 dp, iOS's `startRadius: 10`). A custom `Layout` places the first half of the children, the dad, then
      the rest, left to right, overlapping, bottoms on the dad's ground line; the dad's height is
      `FamilyStageSize.heroSize(width, companions, atMost = 210.dp)`, a pure function, the children at 0.62 of it. The
      dad is `HeroAvatar(…, contentDescription = heroTitle)`, drawn over the children. Each child is `CompanionFigure(…,
      cheerTrigger = its taps, traits)`, one button node named by `spokenName`, selected when there are several; a tap
      cheers it and calls `selectChild`.
    - The companion line in headline, primary, and the tagline in subheadline, secondary, centred.
    - `StandingPanel` on the surface, `DSRadius.card`: `TitleLine` (`IconLabel` in headline with
      `workspace_premium`, one node read as `spoken`), then `SkillMarks`.
  - **`SkillMarks`:** each mark a circle of `scaled(36, DSFont.headline)` on the accent's wash, the symbol at 0.56 of
    it, drawn twice: pale (the accent at `ghostOpacity`) and, clipped to its bottom `SkillMarkLook.fillLevel`, in the
    accent; the name in caption, secondary, under it. A custom `Layout` measures the marks and chooses, through a pure
    `skillsArrangement(widths, spacing, available)`, the row, two by two, or one column with each name beside its
    symbol (iOS's `ViewThatFits`). One node, `clearAndSetSemantics { contentDescription = spoken }`. A growth that
    changes is drawn at once.
  - **`AdventureList`**, `DSSpacing.s` apart:
    - `ChildPicker`, several children only: `SingleChoiceSegmentedButtonRow`, one segment per child, the name on one
      line, no check icon; under it the selected child's line in subheadline, secondary;
    - `WorldHeader`: the world's title in `DSFont.title`, a heading; its tagline; the arrival line;
    - `EmptyAdventure` beyond the content: the map symbol, the message, and the arrival line when there is no world,
      centred, through `ContentUnavailable`'s shared column with no action;
    - the cards: `QuestCard` with no `onClick` in 2.6a, so TalkBack reads one node and nothing promises a sheet;
      `badge = Strings.boss` for a boss; the style from the kind;
    - **`MomentsSection`**, `DSSpacing.l` above: "Legendary moments" in `DSFont.title`, a heading, and the count in
      caption in the legendary tint beside it; the empty text, an `IconLabel` in subheadline with `auto_awesome` in a
      dashed legendary outline (not clickable until 2.6d); each `MomentCard` on the surface, `IconTile` with `star`
      in the legendary tint, `CardTitle` in it and the subtitle in subheadline, secondary, one node.
- **Loading** is the background ground, as the root's. **Failed** is `ContentUnavailable` with `warning`, the message
  and a tonal "Try again", as onboarding's.
- **No font cap:** the column scrolls; the family shrinks to the width; the skills fall to one column; `QuestCard`,
  `CardTitle` and `MomentCard` stack from 1.5 (ADR-0092 §4); the picker's names may end in an ellipsis, TalkBack
  reading them whole.
- **`ContentUnavailable`** keeps its full-screen form; its icon, title, message and action move into one
  `ContentUnavailableContent` that `EmptyAdventure` draws inline.

### 8. What 2.6a leaves to later rows
- **2.6b:** a card's tap and the quest and boss sheets with tips, the medical footer, recording and its errors; "When
  life changes", with the visit that closes it (on `shows` true and on a child chosen).
- **2.6c:** the celebration (the dad's `cheerTrigger`, the selected child's, the badge, haptics), the marks waiting for
  it and rising, the title card and the offers' place, the Undo bar with the departures counted on `shows` false.
- **2.6d:** the "+" and the empty prompt's tap, the two-step capture, a card's tap to its page, the cover thumbnail
  through `GetPhotoUseCase`, the photo count and "Show photos", the viewer, the section's `isComplete`.
- **2.8:** a world chosen on the map, its ideal line and "Back to the current world", home reading again when the
  map's tab shows, one child choice for both.
- **2.9a, 2.9b:** "My family" and "Your hero", which home reads again when Adventure shows; the tabs session ended on
  start over and import.
- **3.x and 4.x:** the reminder and film offers, links that wait for home (3.2).

### 9. Strings and icons
- **No new string.** Already named in `names.json`: `hero`, `level`, `your_skills`, `care`, `play`, `patience`,
  `resilience`, `on_the_way`, `newborn`, `months_old`, `years_old`, `named_on_the_way`, `unborn_hint`,
  `adventures_coming_soon`, `boss`, `defeated`, `you_were_there`, `done_times`, `legendary_moments`, `firsts_empty`,
  `firsts_empty_unborn`, `no_profile_found`, `content_failed_to_load` and `try_again`.
- **Drawables in `:presentation`** (Material Symbols Rounded, weight 400, 24 px, ADR-0092 §5): `symbol_extension_fill`
  (play, for `puzzlepiece.fill`), `symbol_hourglass` (patience), `symbol_self_improvement` (resilience, for
  `figure.mind.and.body`), `symbol_local_fire_department_fill` (a boss, for `flame.fill`), `symbol_star_fill`
  (a first), `symbol_auto_awesome_fill` (sparkles) and `symbol_workspace_premium_fill` (the title line: Material Symbols
  has no laurel). Care is the `symbol_favorite_fill` onboarding added; the empty adventure the tabs' `symbol_map`.

### 10. Tests
- **On the JVM, 2.6a-i**, over `DefaultGetHomeOverviewUseCase` and `:application`'s doubles with `now` fixed and the
  zone UTC, so the ages are the Swift tests', plus a gated and a failing overview for the races:
  - **`HomeViewModelTests`** ("HomeViewModel"): `loaded`, `english` (the line's parts, the language left to the
    read-back), `oneChild`, `twoChildren`, `noProfile`, `removedHeroClass`, `medal`, and from `earnsGear` the burp
    cloth a title brings (the unknown look dropped);
  - **`HomeWhenThingsGoWrongTests`**: `returningDuringALoadStartsNoOther`, `failedReloadKeepsHome`,
    `firstLoadFailureShowsTheError`, `returningToTheAppReloads`;
  - **`HomeSkillsTests`**: `newDad`, `voiceOver`, `english`, `firstGrowsNoSkill`;
  - **`HomeStringsTests`**: `doneTimes`, `ages`, `recordedBoss`, as the `Strings` member and argument chosen;
  - **`BeforeBirthPresentationTests`**: `homeBeforeBirth`, `noPartner`, `evergreenBossDefeatedLater`;
  - **`QuestTipsTests`**: `evergreenOnHome`, `cardMarker`;
  - **`SkillMarkLookTests`**: the six;
  - Android's own: a child chosen during a slower load is the one shown when that load ends last; a cancelled load
    isn't a failure; choosing the shown child reads nothing; `shows` true again reads again and a repeated value
    doesn't; a first recorded at 23:30 UTC reads the next day in Auckland; `untilNextDay` on an ordinary day and on
    one that starts after a DST gap; choosing another child when the read fails keeps home and the child shown;
    `HomeMomentsTests` and `DadLookPresentationTests` (iOS's names) for the traits per child, the dad's look, two
    moments newest first, a subtitle without a note and none captured;
  - **`AvatarLookTests`**: every look, gear look and trait, and an unknown one;
  - **`OnboardingAndHomeTests`** (the root): the tabs session `null` outside `Home`, made once, kept, ended by
    `onCleared()`; `shows` follows `select` and emits once per change.
- **On the JVM, 2.6a-ii:** `FamilyStageSizeTests` (iOS's `heroSize(fitting:)`: the cap, one to four children, the
  halves) and `SkillsArrangementTests` (row, two by two, column, the spacing counted).
- **Instrumented, by hand on `spike36`:**
  - **`StringsReadBackTests`** (2.6a-i): `Joined`, `AndList` and `Day` in `en`, `el`, `fr` (English) and `fr, el`
    (Greek), with a `Strings` text and a `Bilingual` among the parts.
  - **`HomeScreenDeviceTests`** (2.6a-ii), on `HomeScreen` with a recorder: the title a heading and the dad named by
    it; one button per child, selected among several, a tap recorded; the picker only for several; the title line
    read as spoken and the skills as one node with no digit; the world a heading, the arrival line, the empty message;
    the cards in order with "BOSS" and the footnotes; the moments' heading, count and a card's date; no text containing
    "XP" anywhere; failed with "Try again" recorded; at a font scale of 2, the moments scrolled to.
  - **`RootRouteDeviceTests`:** Adventure draws home from the tabs session.
- **`ui-check-android`** (2.6a-ii): a phone, light and dark, `el` and `en`, at font scale 2, and the rail on a wide
  window: one child; the busy family (§11) on each of its children; the empty adventure is reached only by a child
  past six, which the busy family has.

### 11. The busy sample family (debug build)
- `SampleFamilyActivity` with `--es family busy`: a dad with his own look (curly, red, short beard, round glasses),
  Νίκος about four months old, Μαρία about two and a half, a child not born yet and Ελένη past six; for Νίκος, his
  first offered quest done twice, a boss of his world beaten and a first captured with a note, through the real
  recording use cases. Without the extra it is as before.
- The container gains `completeQuest`, `defeatBoss` and `captureMoment` getters, which 2.6b and 2.6d use.
- The recipe line is for `.claude/rules/android.md`, which the owner changes.

### 12. Two pull requests
- **2.6a-i, the model** (about 1,800 lines, half of them tests): `localization/…/LocalizedText.kt`;
  `presentation/…/home/` `HomeViewModel.kt`, `HomeViewState.kt`, `HomeActions.kt`, `HomeContentMaker.kt`,
  `HomeTexts.kt`, `SkillMarkLook.kt`, `NextDay.kt`; `presentation/…/shared/AvatarLook.kt`;
  `presentation/…/root/RootViewModel.kt`; §10's JVM tests and the read-back's cases; `docs/ROADMAP.md`; this record and
  its index row. No screen changes. It runs `:app:connectedDebugAndroidTest` (the resolver) and
  `:presentation:connectedDebugAndroidTest` (the root).
- **2.6a-ii, the screens** (about 2,000 lines): `presentation/…/home/` `HomeScreen.kt`, `HeroPanel.kt`,
  `FamilyStage.kt`, `StandingPanel.kt`, `SkillMarks.kt`, `AdventureList.kt`, `MomentsSection.kt`;
  `presentation/…/shared/` `OnTheWayMark.kt` (`CompanionFigure`), `ContentUnavailable.kt`;
  `presentation/…/root/RootScreen.kt`; the seven drawables; `designsystem/…/Components.kt` (`IconLabel`);
  `app/…/AppContainer.kt`, `MainActivity.kt` and the debug `SampleFamilyActivity.kt`; §10's tests; `docs/ROADMAP.md`.
  It runs `:presentation:connectedDebugAndroidTest` and `:designsystem:connectedDebugAndroidTest`, and
  `ui-check-android` draws it.

### 13. Privacy
- **Nothing changes.** Home only reads. No permission, component, library or stored field: `ListFormatter` and
  `java.time` are the platform's, the composables Compose's and Material's, already shipped. The allow-list,
  `docs/play/data-safety.md` and both privacy pages stay as they are; "the screens that record your entries are still
  to come" stays true. The busy sample family is the debug build's, which `data-safety.md` already names.

## Risks
- **Coroutines:** every state change on `Main.immediate`; the overview read on Room's dispatcher and the content's IO;
  the generation number guards overlapping loads; `shows` collected in the view model's scope, cancelled with it; the
  midnight loop cancelled on stop; a cancelled load rethrown, never shown as a failure.
- **The mapping on Main:** `HomeContentMaker.make` runs on Main once Room's read resumes; 2.6a-ii times it with the
  busy family and moves it off Main if it shows.
- **Room:** no schema change, no write.
- **API availability:** `ListFormatter.getInstance(Locale, Type, Width)` is API 33, the minSdk; `java.time` API 26;
  `now.atZone(zone).toLocalDate()` rather than a newer `LocalDate` factory; `SingleChoiceSegmentedButtonRow` as
  onboarding uses it. An `@OptIn` found necessary is a finding, recorded here first.
- **Formats:** the medium date and the list may differ from iOS's in a punctuation mark; the read-back pins Android's,
  `ui-check-android` compares by eye.
- **The picker with four long names at font scale 2** may truncate each; `ui-check-android` judges it.
- **`delay` while the phone sleeps:** the loop runs only while home is started, and a start reads again, so a late
  midnight is read on coming back.
- **A time zone changed while home is on screen** is read at the next start or midnight; 3.1a decides a zone receiver
  (ADR-0087).
- **ADR-0006:** no XP on any card or mark (the device test looks for "XP"); no number for a skill; no next title; no
  streak or count of days; the firsts' count without a total; medals drawn, never counted in text; no date to reach.

## Rejected
- **Loading from a `LaunchedEffect` each time home is composed:** it would read again on every recreation, and 2.6b's
  row would close on a turn of the phone (ADR-0061).
- **`DisposableEffect` with `isChangingConfigurations` for leaving Adventure:** the Activity's lifecycle standing in for
  a selection the root already owns.
- **One session per tab:** iOS builds the tabs together and the map shares home's presenter; one store goes with the
  saga.
- **The view state carrying a `LocalDate` for the screen to format:** home, the timeline, the widget and the notes would
  each format their own; the resolver is the one place text is made.
- **Formatting in the view model with a `Locale`:** stale after a change of language (ADR-0096 §2).
- **An `ACTION_DATE_CHANGED` receiver for midnight:** a receiver for what a timer does while home is on screen.
- **Cards that open nothing until 2.6b,** and an empty prompt or "+" that opens nothing until 2.6d.
- **The cover thumbnails now:** their tap is the viewer's, and decoding them is 2.6d's.
- **The whole moments section in 2.6d:** the firsts are home's cards, and their date is the one a view model formats.
- **A collapsing top app bar for the title:** its nested scroll for a title iOS's one column lets scroll away.
- **Porting iOS's choice enums** (`HeroLook`, `DadAppearanceChoice`, `HeroGearLook`, `CompanionTrait`): `:heroart`'s
  are those choices, as ADR-0097 decided for onboarding's.
- **The hero's size in the view state:** it is layout, from the width.
- **`ContentUnavailable` as it is for the empty adventure:** it fills the screen.
- **One pull request:** about 3,800 lines.

## Deferred
- §8's rows.
- **The time zone receiver:** 3.1a (ADR-0087).
- **`.claude/rules/android.md`:** the busy family's recipe, and ADR-0097's "any screen in `:presentation` runs its
  device tests"; the owner makes both changes.
- **The fold postures** (ADR-0084 §5).

## Verification status
2.6a-i built on 2026-12-02: `./gradlew check` green (ktlint, detekt, lint, every module's JVM tests, the instrumented
tests compiled). Verified on the JVM: §2's `tabsSession()` and `shows(tab)`, §3's view model (the races with a gated
read, a failed read, a cancelled read, `shows`), §5's mapping over `DefaultGetHomeOverviewUseCase` and the real rules,
`untilNextDay` with Santiago's 2024 gap, the `AvatarLook` mappings. On `spike36`: `StringsReadBackTests`' three new
cases for `Joined`, `AndList` and `Day` pass with the platform's texts ("Mar 5, 2026", «5 Μαρ 2026», "Care, Play,
Patience, and Resilience", «Φροντίδα, Παιχνίδι, Υπομονή και Αντοχή»), with the rest of `:app:connectedDebugAndroidTest`
and `:presentation:connectedDebugAndroidTest`.

As built, beside the text above:
- The home tests' stub (`HomeDoubles.kt`) runs the real rules, so Νίκος is ten months by his birth day and his world
  spans 0–23 months, where iOS's `HeroStub` forces the adventure; the cards, ages and lines are iOS's.
- `HomeTexts` also holds `skill(skill)` and `symbol(skill)` (iOS's `Strings.skill` and `Skill.symbol`).
- `SkillMarkLook` has `SYMBOL_SCALE`, `LOWEST_LEVEL` and `HIGHEST_LEVEL`; iOS's `riseDuration` waits for 2.6c.
- The view model collects `shown.distinctUntilChanged()` too, so a repeated `true` from any flow reads nothing.
- `BeforeBirthPresentationTests` adds iOS's `situationalRow` case without its row (2.6b): a born child's tagline, no
  arrival line, the situational boss not among the cards.

2.6a-ii built on 2026-12-02: `./gradlew check` green. On `spike36`: `HomeScreenDeviceTests` (13) and
`RootRouteDeviceTests`' new case (Adventure draws home from the tabs session, one read) pass with the rest of
`:presentation:connectedDebugAndroidTest` (39) and `:designsystem:connectedDebugAndroidTest` (19). On the JVM,
`FamilyStageSizeTests` and `SkillsArrangementTests` pass.
- **The mapping on Main (Risks):** timed on `spike36` with the busy family through a log line left out of the PR:
  `HomeContentMaker.make` took 1.2 ms on the first read and 0.2 ms on the next three. It stays on Main.
- **`ui-check-android`** drew a phone in light and dark, `el` and `en`, at font scale 2, and the rail on a 2560×1600
  window: one child, and the busy family on each child (a tap on Μαρία on the stage cheers her and shows her world,
  Ελένη's empty adventure, Άννα's arrival line). Nothing clipped, no "XP". Noted: choosing a child not born yet scrolls
  the column up by the tagline's height, as the hero's item shrinks; the dark glow is faint on black, as iOS's; the
  skill marks follow their names' widths, as iOS's row.

As built in 2.6a-ii, beside §7, §10 and §11:
- **The midnight loop** runs in a `LaunchedEffect` with `repeatOnLifecycle(STARTED)`, not inside `LifecycleStartEffect`:
  the same start-to-stop span, with a coroutine of its own.
- **Coming back is kept in the view model,** not in the composition as the root does: `HomeRoute` tells it
  `screenStopped(forRecreation = isChangingConfigurations)` on a stop (not on a dispose while started, a switch of tab,
  which `shows` already tells) and `screenStarted()` on each start, which reads only after a stop for the background. A
  recreation while in the background (night mode at sunrise, a language changed in Settings) would otherwise lose the
  stop with its composition, and home would show yesterday on coming back; a turned phone still reads nothing.
- **The column's content** is `ReadableWidth` wide at most, the padding outside it, as iOS's
  `frame(maxWidth: readableWidth).padding(m)`. `IconLabel` also takes a `textAlign`, so the title line wraps centred.
- **The glow** is drawn behind the stage with its top padding, as iOS's background, so its centre counts the padding.
- **The empty adventure's arrival line** is drawn under `ContentUnavailableContent` in subheadline, `DSSpacing.xs`
  below the message, as iOS's `ArrivalLine`, not as the content's message.
- **`SkillMarks`** measures each mark's name with a `TextMeasurer` inside `BoxWithConstraints` and draws a `Row`, two
  `Row`s or a `Column`, rather than a custom `Layout`. `skillsArrangement(widths, rowSpacing, gridSpacing, available)`
  takes iOS's two spacings: `DSSpacing.s` in the row, `DSSpacing.l` between the grid's columns, each column as wide as
  its widest mark.
- **`FamilyStage`** sizes the dad from `BoxWithConstraints`' width and places the figures in a custom `Layout`; each
  child is keyed by its id, so a child's grow-in and cheer stay theirs when the family changes.
  `FamilyStageSize.leftCount(n)` is the first half, rounded down. A child's node clears its figure's semantics and sets
  the button role, the name, the selection among several and the click; the tap has no ripple, as on iOS.
- **The adventure and the firsts** are items of home's one `LazyColumn` (`adventureItems`, `momentsItems`), so a long
  list composes only what shows; there is no `AdventureList` composable.
- **`RootRoute(root, onboardingFactory, homeFactory)`** loses its `tabContent` parameter: it draws Adventure through
  home and the other tabs through `TabPlaceholder`; `RootScreen` keeps its slot for its device tests.
- **The container** gains `getHomeOverview`, and a fourth getter beside §11's three: `updateMoment`, since a capture
  records no note and the busy family's first has one (2.6d's second step needs it too). The busy family records only
  after a fresh save, and picks its quest, boss and first by the rules: the first offered quest, the first offered boss
  and the first first that gives a trait.

Read on 2026-12-02:
- Android's references of `android.icu.text.ListFormatter` and `java.time.format.DateTimeFormatter`.
- Material Symbols Rounded on `fonts.gstatic.com`: `hourglass`, `extension` (filled), `self_improvement`,
  `local_fire_department` (filled), `star` (filled), `auto_awesome` (filled), `workspace_premium` (filled) and
  `military_tech` exist; `laurel` returns 404.

No Apple API is involved: iOS doesn't change.

## Consequences
- **Android has a home:** the dad with his look, gear and medals beside his children, his title and skills, the world,
  the cards and the firsts, read again at the moments iOS reads.
- **The tabs' view models have a home of their own,** which 2.7 and 2.9a join and 2.9b ends.
- **Dates and joined lines are text like any other,** made where drawn in the language shown, for every later screen,
  the widget and the notes.
- **2.6b–2.6d add to one view model and one screen** whose actions, visits and slots are already in place.
