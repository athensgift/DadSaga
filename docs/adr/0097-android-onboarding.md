# ADR-0097: Android's onboarding: the children, then the hero, as iOS asks for them; `OnboardingViewModel` lives in a `ViewModelSession` the root keeps for onboarding alone, and hands back through `onFinished`; the content's own text is `LocalizedText.Bilingual`; the screen owns each name in a `TextFieldState`, and no name is offered to autofill; the birth day comes from Material's date dialog, in the app's language and up to today; `adjustResize`; the APK keeps only `en` and `el` resources; "Import data" comes with the restore flow in 2.9b; two pull requests, the model first

**Status:** Accepted (2026-12-02; proposed 2026-12-02). The architect drafted it for Android PR 2.5b (`android-plan.md` §5, Phase 2:
"Presentation | onboarding | L"), on `feature/android-onboarding`. The row is more than one review can read well, so
§12 proposes two pull requests, following CLAUDE.md's "the data model in one, all its UI in the next":
- **2.5b-i:** the view model, its drafts and the root's hand-off, with their JVM tests, and this record.
- **2.5b-ii:** the screens, the wiring, the manifest and build changes, and the privacy texts.

It answers ADR-0096's "Deferred" on onboarding finished, on `windowSoftInputMode` and on the content's text, and
changes:
- **ADR-0096:**
  - §2: `LocalizedText` gains `Bilingual(el, en)`, the content's own text, resolved in the language the resources
    show.
  - §3: `RootViewModel` gains `onboardingFinished()`. It keeps a `ViewModelSession` for onboarding, ended when
    onboarding finishes or the root is cleared.
  - §5: Onboarding draws onboarding, and `OnboardingPlaceholder` goes. `RootScreen` gains an onboarding slot.
  - §8: `MainActivity` has `android:windowSoftInputMode="adjustResize"`.
  - Deferred:
    - onboarding finished, `windowSoftInputMode` and the content's text are decided;
    - the tabs' view models take a `ViewModelSession` of their own in 2.6a;
    - a control formats the day it shows; dates a view model formats are still 2.6a's.
  - §4: the calm screen is drawn through `ContentUnavailable` (§9), as it looked.
  - §8: `MainActivity` calls `RootRoute` with the onboarding factory (§5).
- **ADR-0092:**
  - §4: `scaled(size, font)`, iOS's `@ScaledMetric(relativeTo:)`, becomes public.
  - §5: when `:designsystem` already has a drawable (the check circle), `:presentation` draws it from that module's
    `R` instead of copying it.
- **ADR-0085:** the APK keeps only `en` and `el` resources (`androidResources.localeFilters`), so the libraries' own
  text follows the app's two languages. That covers Material's date dialog and the words Compose gives TalkBack.
- **ADR-0057 §8:** Android's onboarding gains "Import data" in 2.9b, with the restore flow, not in 2.5b.
- **ADR-0011:** on Android, iOS's `.glass` button is Material's `FilledTonalButton`.

## Context
- **What iOS's onboarding does** (`Presentation/Onboarding`, and in `Presentation/Shared`: `FamilyDraft`,
  `ChildEditor`, `HeroPicker`, `PartnerRow`, `DateRow`, `SheetError` and `LoadFailure`):
  - **`OnboardingViewModel`:**
    - Its states are `loading`, `loaded(content)` and `failed(LoadFailure)`, plus:
      - `step` (`child`, `hero`);
      - `family: FamilyDraft`;
      - `latestBirthDate`, which is now as last read;
      - `selectedHeroID`, `isSaving` and `errorMessage`.
    - `onAppear` loads the catalog; a throw shows "Content failed to load." with "Try again".
    - Today is read again on `addChild` and on `appBecameActive`.
    - A new child takes the last child's skin tone.
    - `continueToHero` needs every child named.
    - `selectHero` clears the error.
    - `finish()`:
      - builds `PlayerProfile(id: UUID(), children, heroClassID, dadSkinTone, hasPartner)`;
      - saves it through `SaveProfileUseCase`;
      - then calls `onFinished`;
      - on a throw it shows "Couldn't save. Please try again.".
  - **`FamilyDraft`:**
    - from one to four children (`PlayerProfile.maxChildren`), the partner on by default, the dad's skin tone medium
      light;
    - a `ChildDraft` defaults to a boy, medium light;
    - becoming born takes today unless a day was chosen;
    - a child not born has no day.
  - **The first step** is one scrolling column, at most `readableWidth` wide:
    - the hero (Super Dad, 170 pt), which VoiceOver skips;
    - "Welcome, hero" and "Every saga needs companions. Tell us about your kids.";
    - a card per child, kept by id:
      - the child's figure (76 pt), "Child N", and a remove button while there are two or more;
      - the name ("Name", or "Name or nickname" before birth);
      - "Not born yet";
      - once born, the date, the gender (segmented) and the skin tone (five swatches; the name beside them when it
        fits on one line, otherwise above);
    - "Add a child" (`plus`, glass) while fewer than four;
    - "I have a partner" with "Shows the cards for the two of you.";
    - "Continue", in the content rather than pinned, so it never sits on the keyboard;
    - "Import data" (ADR-0057 §8).
  - **The second step** is pushed, titled "Choose your hero":
    - "It's only your look. Every hero is equally strong.";
    - "Your skin tone";
    - an adaptive grid with a minimum of 150 pt, scaled like the headline font. Each card shows:
      - the hero at 120 pt, cheering when chosen;
      - his title and tagline;
      - when chosen, a border in his tint and a check;
    - a pinned bar with the error and "Start the adventure".
  - **The dad is drawn in the standard look for the tone** (ADR-0044 §2). Onboarding is a form and isn't split at a
    fold (ADR-0043). ADR-0038's sizing is a work-around for iOS's compact `UIDatePicker`.
- **What Android has:**
  - ADR-0096's root shows `OnboardingPlaceholder` for `Onboarding`. `AppContainer.saveProfile` is built for 2.5b.
  - `DefaultLoadContentCatalogUseCase` and `BundledContentRepository` exist; the catalog's heroes are sorted by
    order.
  - `:heroart`'s `HeroAvatar` and `ChildAvatar` take plain enums. `features = null` is the standard look, with the
    hair colour of the skin.
  - `:designsystem`'s `PrimaryButton`.
  - Every key onboarding shows already has a name in `names.json`. "Back" is the one text missing: iOS's back button is
    the system's own.
- **What Google documents** (read 2026-12-02):
  - **Material 3 1.5.0** (stable, 2026-11-18):
    - The date pickers and their states lost their experimental annotations in 1.4.0-alpha18. Their `java.time` APIs
      (API 26+) did so in 1.5.0-alpha12.
    - `rememberDatePickerState` reads the configuration's locale.
    - The factory `DatePickerState(locale, initialSelectedDate: LocalDate?, …)` takes a locale of its own. Its
      reference warns that a locale other than the platform's may need the title and headline localized.
    - `SelectableDates` works on UTC midnight millis.
    - `TopAppBar` became stable in 1.5.0.
    - `SingleChoiceSegmentedButtonRow` with `SegmentedButton` exists.
    - `TextField(state: TextFieldState, …)` exists since 1.4.0. 1.6.0-alpha01 deprecates the `value`/`onValueChange`
      overloads: "Use the `TextFieldState` overloads".
  - **Compose foundation:** `FlowRow(modifier, horizontalArrangement, verticalArrangement, itemVerticalAlignment,
    maxItemsInEachRow, maxLines, content)`, stable since 1.8.0, wraps an item to the next line when it doesn't fit.
  - **Compose autofill:** "To indicate that a TextField is Autofill-enabled, set the ContentType semantics".
  - **Edge to edge:** "Set `android:windowSoftInputMode="adjustResize"` … This setting allows your app to receive IME
    insets".
  - **AGP 8.8** deprecated `resourceConfigurations` for `androidResources.localeFilters`. The project builds with AGP
    9.5.3.
  - **Material Symbols Rounded:** `add`, `arrow_back`, `do_not_disturb_on` (filled), `favorite` (filled) and
    `warning` exist as vector drawables on `fonts.gstatic.com`.
- **ADR-0006:** onboarding scores nothing, counts nothing and sets no deadline. Every hero is equal. A child not yet
  born is a full answer.

## Decision

### 1. Where the code goes
- **`:presentation`:**
  - `app.dadsaga.presentation.onboarding`: `OnboardingViewModel`, `OnboardingViewState`, `OnboardingActions`,
    `OnboardingScreen` with its `OnboardingRoute`, `ChildrenStep`, `HeroStep` and `HeroPicker`.
  - `app.dadsaga.presentation.shared`, which 2.9a's "My family" reuses as iOS's `Shared` does:
    - `FamilyDraft`, `ChildCardState`, `ChildEditorActions`, `CompanionStage`, `AvatarLook` and `ViewModelSession`;
    - `ChildEditorCard`, `DateRow`, `SkinToneRow`, `PartnerRow`, `OnTheWayMark`, `SheetError` and
      `ContentUnavailable`.
  - Five Material Symbols drawables in `res/drawable` (§11).
- **`:localization`:** `LocalizedText.Bilingual` (§6).
- **`:designsystem`:** `scaled(size, font)` becomes public; nothing else changes.
- **`:app`:**
  - the container's onboarding factory and `MainActivity`'s wiring;
  - the manifest's `windowSoftInputMode`;
  - `localeFilters`.
- **No Application or Data change:** `SaveProfileUseCase` and `LoadContentCatalogUseCase` do all that onboarding
  needs. `ModuleRules` gains no arrow.

### 2. The view model
- **The constructor:**
  `OnboardingViewModel(loadCatalog, saveProfile, onFinished: () -> Unit, now: () -> Instant = Instant::now,
  zone: () -> ZoneId = ZoneId::systemDefault, newID: () -> UUID = UUID::randomUUID, scope) : ViewModel(scope)`.
  - The scope defaults to a `SupervisorJob` on `Dispatchers.Main.immediate`, as the root's does.
  - It imports neither Compose nor `android.*`.
  - It implements `OnboardingActions` (§3).
- **It reads the catalog in `init`.** Success gives `Loaded`, on the children's step. An `Exception` gives
  `Failed(Strings.contentFailedToLoad, Strings.tryAgain)`. A `CancellationException` is rethrown.
- **"Today"** is `CalendarDay.of(now(), zone())`, read:
  - at start;
  - on `addChild()`;
  - on `onForeground()`, which the screen calls each time it starts again after a stop, as `RootRoute` does.
  It is the latest day the date dialog offers, and the day a child becomes born on.
- **Actions** act only in `Loaded`, and each acts once. `onForeground()` alone reads today in any state, so the form
  opens on the right day:
  - `retry()`: only from `Failed`. It moves to `Loading`, then reads again.
  - `addChild()`: up to four. The new child is born today and takes the last child's skin tone.
  - `removeChild(id)`: only while there are two or more.
  - By child id:
    - `setName`;
    - `setBorn(id, born)`: once born, today unless a day was chosen;
    - `pickBirthDay(id, LocalDate)`: a day after today is ignored;
    - `setGender(id, ChildGender)`;
    - `setSkinTone(id, AvatarSkin)`.

    A write for an id that is no longer in the family is dropped. A card that is leaving may still report.
  - `setHasPartner`.
  - `continueToHero()`: only when every child has a name once trimmed.
  - `backToChildren()`: keeps the family and the chosen hero.
  - `setDadSkin(AvatarSkin)`.
  - `selectHero(id)`: also clears the error.
  - `finish()`: below.
- **`finish()`:**
  - It needs a chosen hero and no save already running.
  - It sets `isSaving` and clears the error before it suspends, so a second tap does nothing.
  - It builds `PlayerProfile(id = newID(), children, heroClassID, dadSkinTone, hasPartner)`. The look defaults to
    `DadAppearance.standard(dadSkinTone)` (ADR-0044 §2).
  - It calls `saveProfile.execute(profile, now())`.
  - On success, `onFinished()` is the last thing it does, and `isSaving` stays set, unlike iOS's `defer`: the view
    model is cleared with its session (§5), and a second tap before that must do nothing. On an `Exception`, `isSaving`
    goes back and the error is `Strings.saveFailed`. A `CancellationException` is rethrown.
  - **No `NonCancellable`:** the save is one Room transaction (ADR-0088). An Activity that finishes mid-save either
    commits it, so the next start opens home, or rolls it back, so onboarding opens again. ADR-0087 §4 doesn't list
    it.

### 3. The view state
- **`OnboardingViewState`** is one of:
  - `Loading`;
  - `Failed(message, retry)`, both `LocalizedText`;
  - `Loaded(step, children, canAddChild, canRemoveChild, canContinue, hasPartner, latestBirthDay: LocalDate,
    heroes, dadSkin: AvatarSkin, selectedHeroID, isSaving, error: LocalizedText?)`, with `canFinish`.
- **The types inside it:**
  - `OnboardingStep` is `CHILDREN` or `HERO`.
  - `ChildCardState(id, number, name, isBorn, birthDay: LocalDate, gender: ChildGender, skin: AvatarSkin,
    companion: CompanionStage)`.
  - `HeroOption(id, title, tagline, style: HeroStyle)`, the texts as `Bilingual`.
- **It carries `:heroart`'s enums and `java.time` days, never Domain types.** iOS's `HeroLook`, `SkinToneChoice`,
  `GenderChoice` and `DadAppearanceChoice` aren't ported: `HeroStyle`, `AvatarSkin` and `ChildGender` already are
  those choices.
- **`CompanionStage`** is `ON_THE_WAY`, `BABY` (under 12 months), `TODDLER` (under 36), `PRESCHOOLER` (under 72) or
  `KID`, as iOS's is. Each stage but `ON_THE_WAY` maps to a `ChildStage`.
- **`AvatarLook`** holds the mappings, each tested both ways:
  - `SkinTone` ↔ `AvatarSkin`;
  - `Gender` ↔ `ChildGender`;
  - a hero's `look` → `HeroStyle`, an unknown look `HERO`;
  - `bilingual()` from Domain's `LocalizedText(el, en)`.
- **Fixed labels aren't in the state.** The screen reads them from `Strings` where it draws them. The state carries
  what the view model decides: the failure, the error and the heroes' texts. iOS's `OnboardingContent`, the
  label structs, isn't ported. `Strings` still checks every label at compile time.
- **`OnboardingActions`** is an interface of §2's actions, so the screen's device tests pass a recorder. Its child
  actions are `ChildEditorActions`, in `presentation/shared`, which 2.9a's view model implements too.

### 4. The family draft
- **`ChildDraft(id, name, birthDay: CalendarDay, isDayChosen, isBorn, gender, skinTone)`** and **`FamilyDraft(children,
  dadSkinTone = MEDIUM_LIGHT, hasPartner = true)`** are immutable data classes in `presentation/shared`, with iOS's
  rules:
  - `hasName` trims;
  - `pickBirthDay` marks the day chosen;
  - `setBorn`;
  - `child()` gives no day before birth;
  - `canAddChild` (fewer than four), `canRemoveChild` (two or more), `isComplete`, `addingChild` and `removingChild`;
    a card's number is its place, counted where the view model makes the cards;
  - `updating(id) { }` returns the family unchanged for an unknown id.
- They hold Domain types: they are the view model's model, not the view state. Each `ChildDraft` maps to a
  `ChildCardState` with today's `CompanionStage`.

### 5. The root's hand-off
- **`ViewModelSession`**, in `presentation/shared`, is a `ViewModelStoreOwner` with its own `ViewModelStore`.
  `end()` clears it, so the view models it holds are cleared and their scopes cancelled. ADR-0096 points the tabs this
  way; onboarding uses it first.
- **`RootViewModel`:**
  - It keeps one session for onboarding, made when the onboarding screen first asks for it. `onboardingSession()` is
    `null` outside `Onboarding`, so a screen still drawn as it leaves never starts a session nothing would end.
  - `onboardingFinished()`, from `Onboarding` only, opens `Home` on Adventure without reading the store again: the
    save has just succeeded. It then ends the session and drops it.
  - `onCleared()` ends the session too.

  A later onboarding (start over, 2.9b) gets a new session, so it never meets a finished view model whose `isSaving`
  is still set.
- **`RootRoute(viewModel, onboardingFactory, tabContent)`:**
  - for `Onboarding`, it gets the `OnboardingViewModel` from the session through the factory and draws
    `OnboardingRoute`;
  - `RootScreen` takes `onboardingContent: @Composable () -> Unit`, so its device tests pass a stub;
  - `OnboardingPlaceholder` goes.
- **The container:** `onboardingViewModelFactory(onFinished: () -> Unit)`. It builds the view model with
  `DefaultLoadContentCatalogUseCase(content)` and `saveProfile`.
- **`MainActivity`:** `RootRoute(root, container.onboardingViewModelFactory(root::onboardingFinished))`. The callback
  holds the root, which outlives the Activity; it never holds the Activity.
- **`onFinished` runs inside `finish()`'s coroutine, and ends the session that owns it.** Ending only cancels the
  scope, and nothing after `onFinished()` suspends, so the coroutine ends there.

### 6. The content's text: `LocalizedText.Bilingual`
- **`Bilingual(el: String, en: String)`** joins `LocalizedText` in `:localization`. It can be an argument, like the
  other kinds.
- **It resolves to `el`** when the language of the resources' first locale is `el`, and **to `en` otherwise.**
  - `resourcesInAppLanguage()` has already made that locale the language the app shows, so a hero's title follows
    the strings around it on an `fr, el` phone. iOS chooses the same way.
  - The choice is a pure function, tested on the JVM.
- **What this leaves to 2.6a:** dates a view model formats (relative ages, entries). A control that shows a value
  formats it itself, as iOS's date picker does (§7).

### 7. Step 1: the children
- **The column:**
  - It scrolls, centred, at most `ReadableWidth` wide, with `DSSpacing.l` padding.
  - It sits inside the safe drawing area, with `imePadding()`.
  - Its saved state sits in a `SaveableStateProvider` per step, so Back from the hero keeps the scroll.
- **What it holds, in order:**
  - `HeroAvatar(HERO, 170.dp)`, which TalkBack skips.
  - "Welcome, hero" in `DSFont.largeTitle`, a heading, and the prompt in body, secondary, both centred.
  - The cards, each in `key(child.id)`. The column animates its size.
  - "Add a child", a `FilledTonalButton` with `add`, while there are fewer than four.
  - `PartnerRow`.
  - `PrimaryButton` "Continue", disabled until every child is named. It is in the content, not pinned (iOS's reason).

  There is no "Import data" yet (§Deferred).
- **`ChildEditorCard`** is drawn on the surface ground with `DSRadius.card` corners. Its rows sit under inset dividers,
  each at least 50 dp high:
  - **The header:**
    - the child's figure at 76 dp, which TalkBack skips: `ChildAvatar`, or `OnTheWayMark` (`favorite`, filled, in
      the accent, on a surface circle) before birth;
    - "Child N" in headline, secondary, made from `Strings.child` and the number, as iOS does;
    - while there are two or more children, an `IconButton` of 48 dp: `do_not_disturb_on`, filled, in the boss tint,
      named "Remove child".
  - **The name:** a Material `TextField(state)`.
    - Its label is "Name", or "Name or nickname" before birth. It has one line, capitalizes words, has no autocorrect,
      and `ImeAction.Done` closes the keyboard.
    - **It sets no `contentType`,** so it isn't autofill-enabled. The child's name is never offered to an autofill
      service, and the dad's own name is never suggested.
    - **The text lives in `rememberTextFieldState(child.name)`,** inside the card's key. A `snapshotFlow` reports each
      change to `setName`. Feeding the field from the view model's `StateFlow` would go through a collector, a frame
      late, and the cursor jumps.
  - **"Not born yet":** a `Switch` row, one toggleable node with the switch role.
  - **Once born:**
    - **`DateRow`:**
      - "Date of birth" and a tonal pill. The pill shows the day in the app's locale,
        `ofLocalizedDate(FormatStyle.MEDIUM)`, so it is as wide as its own date (ADR-0038's point).
      - The label and the pill are one TalkBack node.
      - The pill opens a `DatePickerDialog` with OK and Cancel (`Strings.ok`, `Strings.cancel`), holding a
        `DatePicker`:
        - its title is "Date of birth";
        - the mode toggle stays, so the day can be typed;
        - its state is `DatePickerState(locale = appLocale(), initialSelectedDate = day, yearRange =
          1900..today.year, selectableDates = up to today)`.
      - **No time zone is involved:** the dialog's UTC midnight converts to and from a `LocalDate`.
      - Whether the dialog is open is kept across a recreation. Its half-made selection isn't.
    - **The gender:** a full-width `SingleChoiceSegmentedButtonRow`, "Boy" and "Girl", with "Gender" as its TalkBack
      label.
    - **`SkinToneRow`:**
      - a `FlowRow` (`SpaceBetween`, items centred vertically) of the label and `SkinTonePicker`. The name stays
        beside the swatches when it fits on one line, and moves above them otherwise, as `ViewThatFits` does on iOS;
      - `SkinTonePicker` is a `selectableGroup` of five swatches:
        - each a 26 dp circle in `AvatarSkin`'s base colour, inside a 48 dp target, with iOS's 1 dp hairline in
          the primary text colour at 12 %, which keeps the lightest tone apart from the card;
        - the chosen one has a 2.5 dp ring in the accent;
        - each is a radio button named for its tone (`Strings.light` … `Strings.dark`).
- **`PartnerRow`** is a card holding "I have a partner" and the line under it, in secondary. It is one toggleable
  node.

### 8. Step 2: the hero
- **A Material `Scaffold`:**
  - `TopAppBar`, whose title "Choose your hero" is a heading, and whose navigation icon is `arrow_back`, named "Back".
  - The bottom bar, at most `ReadableWidth` wide, above the navigation bar: `SheetError` above
    `PrimaryButton` "Start the adventure", which is enabled by `canFinish`.
- **Back:**
  - the bar's button, and the system's Back through a `BackHandler` enabled on this step, both call
    `backToChildren()`;
  - from step 1, Back leaves the app, as it does from the root's Adventure.
  - The steps change through `AnimatedContent`, which slides forward and back. With animations off nothing moves
    (ADR-0095).
- **The content** scrolls with `DSSpacing.m` padding:
  - "It's only your look. Every hero is equally strong.", in subheadline, secondary, as iOS's `HeroPicker`;
  - `SkinToneRow` "Your skin tone", on a surface card;
  - `HeroPicker`.
- **`HeroPicker`:**
  - Its columns come from `heroColumns(width, minimum, spacing)`, a pure function: as many as fit at
    `scaled(150, DSFont.headline)` each, and at least one.
  - The rows are `heroes.chunked(columns)`, with equal weights, so a short last row keeps its columns' width.
    Each row is as tall as its tallest card.
  - It isn't lazy: six heroes sit in a scrolling column.
- **`HeroOptionCard`** is one node, a radio button in a `selectableGroup`, named by the title and the tagline:
  - `HeroAvatar(style, 120.dp, skin = dadSkin, features = null)`, which cheers on being chosen and which TalkBack
    skips;
  - the title in headline;
  - the tagline in caption, secondary;
  - when chosen, a 2.5 dp border in the hero's `tintInk` and `:designsystem`'s `symbol_check_circle_fill` in the
    accent.
- **`SheetError`:** the caption font in the boss tint, centred. It is a polite live region, so TalkBack reads a new
  error. Nothing is drawn when there is no error.

### 9. Loading and failure
- **Loading:** the background ground only, as the root's. The catalog is kept in memory once loaded.
- **Failed:** `ContentUnavailable`, iOS's `ContentUnavailableView`:
  - Material Symbols' `warning` (for `exclamationmark.triangle`), decorative;
  - the message as a heading;
  - a `FilledTonalButton` "Try again".
- **`StoreUnavailableScreen` becomes a call of `ContentUnavailable`,** with its book, title, message and
  `PrimaryButton`. The centred scrolling column is written once.

### 10. Keyboard, language and accessibility
- **`android:windowSoftInputMode="adjustResize"`** on `MainActivity`, so the IME's insets reach Compose. Step 1 pads
  for them, and Compose brings the focused field into view. It is an attribute, not an allow-list line.
- **`androidResources.localeFilters += listOf("en", "el")`** in `:app`. Without it, a French phone would draw
  Material's dialog and Compose's TalkBack words in French around English text. With it, they follow the app's
  language as `resourcesInAppLanguage()` chooses it.
- **`appLocale()`,** beside `LocalizedText.text()` in `shared/Text.kt`, is the first locale of
  `resourcesInAppLanguage()`. The date pill's format and the dialog's month names use it.
- **No font cap:**
  - both steps scroll;
  - the hero grid falls to one column;
  - `SkinToneRow` and `DateRow` wrap;
  - the dialog's mode toggle offers typing the day where the calendar is cramped.

  `ui-check-android` draws each at a font scale of 2.
- **TalkBack:**
  - the avatars are decorative;
  - "Welcome, hero" and "Choose your hero" are headings;
  - each switch row is one node;
  - the swatches and hero cards are radio buttons in groups;
  - the remove button and Back are named;
  - the error is a polite live region.

### 11. Strings and icons
- **Already named in `names.json`:** `welcome_hero`, `children_prompt`, `child`, `remove_child`, `name`,
  `name_or_nickname`, `not_born_yet`, `date_of_birth`, `gender`, `boy`, `girl`, `skin_tone`, `light`,
  `medium_light`, `medium`, `medium_dark`, `dark`, `add_a_child`, `i_have_a_partner`, `partner_cards_explainer`,
  `continue_action`, `choose_your_hero`, `look_is_only_cosmetic`, `your_skin_tone`, `start_the_adventure`,
  `save_failed`, `content_failed_to_load`, `try_again`, `ok` and `cancel`.
- **One new Android-only string,** in `android/strings/Android.xcstrings`, named `back` in `names.json`: en "Back",
  el «Πίσω». iOS's back button is the system's, so no iOS catalog has it. `StringsReadBackTests` reads it back with
  every other name.
- **Drawables in `:presentation`** (Material Symbols Rounded, weight 400, 24 px, ADR-0092 §5): `symbol_add`,
  `symbol_arrow_back`, `symbol_do_not_disturb_on_fill`, `symbol_favorite_fill` and `symbol_warning`. The check
  circle is `:designsystem`'s own, read through `app.dadsaga.designsystem.R` (detekt forbids only `:localization`'s
  `R`).

### 12. Two pull requests
- **2.5b-i, the model** (about 1,500 lines, a third of them tests):
  - `localization/…/LocalizedText.kt`: `Bilingual` and its branch in `resolve`;
  - `presentation/…/shared/`:
    - `FamilyDraft.kt`;
    - `ChildCardState.kt`;
    - `CompanionStage.kt`;
    - `AvatarLook.kt`;
    - `ViewModelSession.kt`;
  - `presentation/…/onboarding/`:
    - `OnboardingViewModel.kt`;
    - `OnboardingViewState.kt`;
    - `OnboardingActions.kt`;
  - `presentation/…/shared/ChildEditorActions.kt`;
  - `presentation/…/root/RootViewModel.kt`: `onboardingFinished()` and the session; `RootViewState.kt`'s comment;
  - `docs/ROADMAP.md`'s 2.5b-i row, and `.claude/rules/android.md`'s recipes from 2.5a-ii (the owner's change);
  - §13's JVM tests, and the `Bilingual` case in `StringsReadBackTests`;
  - this record and its index row.

  No screen changes. Because the resolver and the root change, it runs `:app:connectedDebugAndroidTest` and
  `:presentation:connectedDebugAndroidTest` (`.claude/rules/android.md`).
- **2.5b-ii, the screens** (about 1,700 lines):
  - `presentation/…/onboarding/`:
    - `OnboardingScreen.kt`, with `OnboardingRoute`;
    - `ChildrenStep.kt`;
    - `HeroStep.kt`;
    - `HeroPicker.kt`, with `HeroOptionCard` and `heroColumns`;
  - `presentation/…/shared/`:
    - `ChildEditorCard.kt`;
    - `DateRow.kt`;
    - `SkinToneRow.kt`, with `SkinTonePicker`;
    - `PartnerRow.kt`;
    - `OnTheWayMark.kt`;
    - `SheetError.kt`;
    - `ContentUnavailable.kt`;
    - `Text.kt`, which gains `appLocale()`;
  - `presentation/…/root/`:
    - `RootScreen.kt`: the onboarding slot and the route's factory;
    - `StoreUnavailableScreen.kt`, now drawn through `ContentUnavailable`;
    - `Placeholders.kt`: `OnboardingPlaceholder` deleted;
  - the five drawables;
  - `designsystem/…/TextScale.kt`: `scaled` public;
  - `app/…/AppContainer.kt` (the factory; `saveProfile`'s comment), `MainActivity.kt`,
    `src/main/AndroidManifest.xml` (`adjustResize`) and `build.gradle.kts` (`localeFilters`);
  - `android/strings/Android.xcstrings` and `names.json` (`back`);
  - §13's device and JVM tests;
  - `docs/play/data-safety.md` v8, `web/privacy/index.html` and `web/el/privacy/index.html` (§14);
  - `docs/ROADMAP.md`.

  It runs `:presentation:connectedDebugAndroidTest`, and `ui-check-android` draws each step.

### 13. Tests
- **On the JVM, 2.5b-i:**
  - **`OnboardingViewModelTests`**, from the Swift suite "OnboardingViewModel" in `OnboardingAndHomeTests.swift`:
    - the Swift suite's eight tests: `tryAgain`, `loadsHeroes`, `blankNameBlocksContinue`,
      `eachOnboardingMakesAPlayer`, `todayMovesOn`, `finishSaves`, `severalChildren`, `finishFailure`;
    - and Android's own:
      - two taps on finish save once;
      - a cancelled load isn't a failure;
      - actions before the catalog loads change nothing;
      - Back keeps the family and the hero;
      - the error clears on the next try and on choosing a hero;
      - the heroes keep the catalog's order, with `Bilingual` texts and their style;
      - `onFinished` is called once, after the save;
      - a fifth child and removing the only one do nothing;
      - a new child is born today with the last child's skin tone.
      - a save cancelled with its view model shows no error and calls no `onFinished`.

    Each view model in a test runs in a scope of its own, since a cleared view model cancels the scope it was given.
  - **`BirthDayEditorTests`**, the onboarding cases: `onboardingDropsTheTimeOfDay` (Auckland),
    `pickerKeepsOnlyTheDay`, `bornTheNextDay`, and that a day after today is ignored; the Auckland case also just
    after midnight, where Auckland's day and UTC's differ. My family's cases come with
    2.9a.
  - **`BeforeBirthPresentationTests`**, `onboarding`: not born, and the partner off, give no day and no partner.
  - **`CompanionTests`** ("CompanionStage"): each stage's bounds, and before birth.
  - **`FamilyDraftBindingTests`:** `removedLastChild` and `removedEarlierChild`. A write by a removed id is dropped,
    and the others reach their own child.
  - **`AvatarLookTests`:**
    - every mapping, both ways;
    - each shipped look, and an unknown one;
    - for every tone, `DadAppearance.standard(tone)`'s hair colour is `AvatarSkin.naturalHair`. So the look onboarding
      draws (`features = null`) is the one it saves.
  - **`OnboardingAndHomeTests`** (the root):
    - `newPlayer`: `onboardingFinished()` opens home on Adventure;
    - it does nothing from `Loading`, `Home` or `Unavailable`, where there is no session;
    - it clears a view model in the session, and so does `onCleared()`;
    - the real hand-off: an `OnboardingViewModel` in the root's session, `onFinished = root::onboardingFinished`,
      saves once, opens home and is cleared from inside its own save.
  - **`BilingualTests`** (`:localization`): `el` → Greek; `en`, `fr` and an empty language → English.
- **On the JVM, 2.5b-ii:**
  - `HeroColumnsTests`: one column below the minimum, a phone's two, more when wider, the spacing counted, never zero;
  - `BirthDayLimitTests`: today selectable and tomorrow not, at UTC midnight; the years up to today's.
- **Instrumented, by hand on `spike36`:**
  - **`StringsReadBackTests`** (2.5b-i): a `Bilingual`, alone and as an argument, reads Greek in `el` and `fr, el`,
    and English in `en`, `fr` and `ja`.
  - **`OnboardingScreenDeviceTests`** (2.5b-ii), on `OnboardingScreen` with a recorder, and on `OnboardingRoute` with
    the doubles:
    - the headings;
    - Continue disabled until a name is typed, a blank one too;
    - "Add a child" gone at four, and "Remove child" from two;
    - "Child N" renumbered after a removal;
    - "Not born yet" as one switch node, hiding the day, the gender and the skin tone, the label becoming "Name or
      nickname";
    - the date dialog titled "Date of birth", tomorrow disabled, OK setting the pill;
    - five named swatches, one selected;
    - the partner switch on;
    - on the hero step:
      - the bar's and the system's Back keeping the family;
      - the hero cards as radio buttons;
      - "Start the adventure" disabled until one is chosen;
      - the error;
    - the failed load's text and button;
    - at a font scale of 2, Continue scrolled to and tapped, the bottom bar's button tapped, and one column.
  - **`RootScreenDeviceTests`:** the onboarding slot replaces the placeholder's heading.
- **`ui-check-android`** (2.5b-ii), on a phone, light and dark, `el` and `en`, at a font scale of 2:
  - step 1: empty; two children, one not yet born; four;
  - the date dialog, also at font scale 2 and with the app's language set to `fr`, where it must read English;
  - step 2: none chosen; one chosen;
  - the keyboard over a lower card;
  - and that no autofill prompt follows "Start the adventure".

### 14. Privacy (2.5b-ii)
- **The allow-list doesn't change.** No permission, component or library is added: `TextField`, the date dialog and
  `FlowRow` are in Material 3 and foundation, already shipped. The release's runtime classpath is compared before and
  after, and any difference goes into `data-safety.md`.
- **`docs/play/data-safety.md` becomes version 8.** The database line changes: it no longer stays empty until 2.5b,
  and onboarding saves the first family in it:
  - the children's names;
  - their birth days, none for a child not yet born;
  - their gender and skin tone;
  - the partner answer;
  - the hero class, and the dad's skin tone with its standard look;
  - the random ids.

  The name fields take no part in autofill, written there once `ui-check-android` has seen no prompt. Its log gains
  the 2.5b-ii row. The answers don't change: nothing is collected or shared.
- **Both privacy pages, Android section:** two sentences change. That the database "stays empty: the screens that set
  up your hero and record your entries aren't built yet" (Greek «αυτή μένει άδεια: οι οθόνες που στήνουν…») is
  reworded: onboarding fills it, and the screens that record entries are still to come (2.6). That the app "for now
  shows only the app's name, where setting up your hero will go" goes. Onboarding
  asks about the children, the partner, the hero and his skin tone, and keeps the answers only in the database
  already described. (`data-safety.md`'s log row for 2.5a-ii keeps its wording: it is history.)

## Risks
- **Coroutines and threading:**
  - every state change runs on the main thread (`Main.immediate`);
  - the catalog loads on IO inside `BundledContentRepository`, and the save on Room's own dispatcher;
  - `finish()` ends its own session through `onFinished` (§5), so nothing may follow that call;
  - a cancelled load or save is rethrown, never shown as a failure.
- **Room:** no schema change and no migration. The save is ADR-0088's one transaction.
- **API availability:**
  - everything used is stable in Material 3 1.5.0 and Compose 1.13 at minSdk 33, the `java.time` date APIs needing
    only API 26;
  - an `@OptIn(ExperimentalMaterial3Api::class)` found necessary is a finding, recorded here before it is added;
  - Material 3 1.6 will deprecate the value-based `TextField`, which this design doesn't use.
- **The date dialog at a font scale of 2, and in landscape on a phone,** may crop its calendar. The mode toggle is the
  way out; `ui-check-android` judges it.
- **A phone whose first language is neither `en` nor `el`:** `localeFilters` and the explicit locale keep the dialog
  in the app's language. `ui-check-android` checks it with the app's language set to `fr`.
- **The keyboard:** `adjustResize`, `imePadding()` and Compose's bring-into-view should keep the focused field above
  the keyboard on the lowest card. If not, it is a finding.
- **Autofill:** a field without a `contentType` should get no autofill session on the emulator's Google autofill.
  If one appears, the field gains an explicit opt-out before any privacy text says so.
- **ADR-0006:**
  - nothing counts, ranks, locks or hurries;
  - every hero is equal, and the screen says so;
  - the limit of four hides "Add a child" without a message;
  - "Not born yet" is a full answer;
  - the partner switch is on, with nothing asking why.

## Rejected
- **Navigation Compose or Navigation 3 for two steps:** one enum and a `BackHandler` do it.
- **A view model scoped to the Activity** (`ViewModelProvider.create(activity, …)`): it would outlive onboarding, and a
  second onboarding after starting over would get the finished one.
- **The value-based `TextField` fed from the `StateFlow`:** the text would arrive through a collector, a frame late,
  and Material deprecates that overload in 1.6.
- **`TextFieldState` in the view model:** a Compose type in a view model that imports no Compose.
- **`ContentType.PersonFirstName`,** iOS's `.givenName`: it would suggest the dad's own name for his child's and hand
  the child's name to an autofill service.
- **`rememberDatePickerState`:** it reads the configuration's locale, which on an `fr` phone is French while the app
  shows English.
- **A pinned Continue on step 1:** it would sit on the keyboard (iOS's reason).
- **The labels in the view state,** as iOS's `OnboardingContent`: they never change with the state, and `Strings`
  already checks them.
- **Porting `HeroLook`, `SkinToneChoice`, `GenderChoice` and `DadAppearanceChoice`:** `:heroart`'s enums are those
  choices.
- **Mapping `DadAppearance` to `HeroFeatures` now:** `features = null` is the standard look for the tone, which
  onboarding saves. The mapping comes with home (2.6a).
- **`LazyVerticalGrid`:** a lazy grid can't sit in a scrolling column without a fixed height, and there are six
  heroes.
- **`NonCancellable` around the save:** one transaction already commits or rolls back whole.
- **Keeping the draft across the process's death (`SavedStateHandle`):** iOS doesn't either.
- **"Import data" in 2.5b,** shown disabled or opening nothing.
- **A copy of the check circle in `:presentation`:** the same bytes twice.
- **One pull request:** about 3,200 lines, past what one review reads well.

## Deferred
- **"Import data" on Android's onboarding:** 2.9b, with the restore flow (the picker, the confirmation, the failures,
  "Made on an iPhone") and the root's `sagaImported`.
- **The tabs' view models in a `ViewModelSession`:** 2.6a.
- **`DadAppearance` → `HeroFeatures`, and dates a view model formats:** 2.6a.
- **My family (2.9a):** it reuses `FamilyDraft`, `ChildEditorCard`, `DateRow`, `SkinToneRow` and `PartnerRow`, and
  brings `BirthDayEditorTests`' My family cases.
- **The locale config and the in-app language choice:** 2.9b (ADR-0096).
- **A predictive Back animation between the steps,** and the fold postures (ADR-0084 §5).
- **`.claude/rules/android.md`:** a pull request that changes a screen in `:presentation` runs
  `:presentation:connectedDebugAndroidTest`, not only one that changes the root. The owner makes that change, as he
  did 2.5a's recipes.

## Verification status
- **2.5b-i, built (2026-12-02):** `./gradlew check` green; on `spike36`, `:app:connectedDebugAndroidTest` 8/8 (the
  read-back with its `Bilingual` case) and `:presentation:connectedDebugAndroidTest` 11/11. As built, a draft's
  number isn't on `FamilyDraft`; the view model numbers the cards.
- **2.5b-ii, built (2026-12-02):** `./gradlew check` green; on `spike36`, `:presentation:connectedDebugAndroidTest`
  25/25 (`OnboardingScreenDeviceTests` 14, the root's updated) and `:app:connectedDebugAndroidTest` 8/8 (the read-back
  with `back`). As built:
  - a day's cell in Material's dialog reads its whole date, so the device test finds it by that text;
  - the hero card's figure, which cheers when tapped, sits under a layer that takes no event, so the card's own
    selection gets every tap (iOS's `allowsHitTesting(false)`);
  - the safe drawing area already holds the keyboard's insets, so step 1 pads once, through `safeDrawingPadding()`;
  - **leaving out `contentType` wasn't enough** (§Risks, autofill): Compose 1.13 marks every text field as text for
    autofill and every toggleable as a toggle, and focusing one sent a fill request to Google's autofill on the
    emulator, the screen's names in it. `NotForAutofill` marks the name fields (their input transformation's
    semantics, applied after the field's own) and the switch rows (a semantics modifier before `toggleable`) as no
    data; with it, typing a name and tabbing through every field and switch started no request
    (`dumpsys autofill`), and the device test checks the mark. The name field's menu leaves out its "Autofill"
    item (`filterTextContextMenuComponents`), which asks the service whatever the mark says; a long-press on
    `spike36` showed only "Select all";
  - **the date dialog shows the calendar only** (§7 and "No font cap" kept its mode toggle): the typing mode's field
    is Material's own, marked for autofill, and focusing it started a request. With `showModeToggle = false` the
    calendar fits the phone at a font scale of 2, and the device test checks that the toggle is gone. In landscape on
    a phone (§Risks) the dialog is shorter than the calendar, which Material cuts, the first and last weeks out of
    reach: the picker now scrolls, under a height bound it never reaches (with none, Material cuts the weeks too).
    On `spike36`, in landscape at font scales 1 and 2, every day of the month could be scrolled to, and portrait is
    as before;
  - `SheetError` stays composed without an error, empty, as wide as its place and one dp high, so a new error is a
    change of its text: a node of no size isn't given to TalkBack, and the device test checks the region's size;
  - the date row's touch target is at least 48 dp, which the device test checks.

Read on 2026-12-02:
- **Google's pages:**
  - Material 3's release notes (1.4.0 to 1.6.0-alpha01);
  - the references of `DatePicker`, `rememberDatePickerState`, `DatePickerState`, `SelectableDates`,
    `DatePickerDialog`, `TextField`, `TopAppBar`, `SegmentedButton`, `FlowRow` and `LocalLocale`;
  - "Autofill in Compose";
  - "Display content edge-to-edge" (`adjustResize`);
  - AGP's `localeFilters`.
- **Material's source on androidx-main:** `defaultLocale()` is `LocalLocale.current.platformLocale`, and its strings
  are read through `LocalConfiguration` and `LocalResources`.
- **Material Symbols Rounded on `fonts.gstatic.com`:** `do_not_disturb_on` (filled), `arrow_back`, `favorite`
  (filled), `add` and `warning`.

No Apple API is involved: iOS doesn't change.

## Consequences
- **A new dad on Android can start his saga:** the children, the partner, the hero and his skin tone, saved through
  the use case the sample family already used.
- **The content's own text has one path to a screen,** `Bilingual`, chosen in the language the strings are in.
- **2.6a starts from a pattern:** the tabs' view models live in a `ViewModelSession`, as onboarding's does.
- **2.9a's My family reuses the family draft and its editor,** and 2.9b adds "Import data" to step 1.
- **The APK is smaller:** only English and Greek resources ship, so Material and Compose speak the app's languages.
- **The release manifest gains an attribute and no entry;** the privacy texts change their wording, not their answers.
