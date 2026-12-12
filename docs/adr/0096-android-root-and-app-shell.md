# ADR-0096: Android's root: one launcher Activity whose `RootViewModel` (an AndroidX `ViewModel` with one `StateFlow`) opens onboarding, the four tabs or the calm screen; a navigation bar on a compact window and a rail otherwise, decided by hand; `AppContainer` built once per process by the `Application`; view states carry `LocalizedText`, made through typed accessors generated from `names.json`; the showcase behind `am start` alone

**Status:** Accepted (2026-12-02; proposed 2026-12-02). The architect drafted it for Android PR 2.5a (`android-plan.md` §5, Phase 2:
"Presentation, DI: `RootViewModel`, four tabs, the adaptive scaffold, the calm screen, `AppContainer.kt`;
`ui-check-android`'s first run"). The plan is `pr-2.5a-plan.md`, in the owner's side-session notes, outside this
repository. The owner split the row in two pull requests (2026-12-02): **2.5a-i** brings this record, text in Kotlin
(§2) and the read-back of every string (§10); **2.5a-ii** brings the rest, as written here.

Changed by ADR-0123 (§1 and §7: the root hosts the film sheet, and the start-up clean-up of this ADR's §7 also
deletes the films) and ADR-0124 (§5 and §10: in the bar and the rail each label is also kept whole, grown with the
font scale as far as its item's width allows and never below its size at a scale of 1, tested at a font scale of 2).

It answers ADR-0085's and ADR-0092's "Deferred → 2.5a" and ADR-0088 §4's note on the root, and changes:
- **ADR-0084:**
  - §2: `AppContainer` is built once per process, lazily, by `DadSagaApplication`. View models are AndroidX
    `ViewModel`s exposing one `StateFlow` of a view state, made by factories the container hands out.
  - §5: the tabs sit in a navigation bar when the window is compact in width or in height, in a navigation rail
    otherwise, decided by hand from the window's size, with no adaptive library.
- **ADR-0085:**
  - §2: `:localization` also holds Kotlin: `LocalizedText`, its resolver and the generated `Strings` accessors. Its
    `R` is imported nowhere else.
  - Deferred, 2.5a: decided (§2).
- **ADR-0092:**
  - §1: activity-compose 1.13.0 moves from the debug build to the release, which moves `androidx.activity` from 1.8.2 to
    1.13.0.
  - §7 and Deferred, the showcase's place: it stays in the debug build, reached by `am start` alone; its launcher filter
    goes.
  - Deferred, Presentation's drawables: the tabs' and the calm screen's come in 2.5a; the rest stay with 2.6a.
- **ADR-0011:** on Android the four tabs are a bar at the bottom when the window is compact in width or in height, and
  a rail at the side otherwise. The bar never hides on scroll.
- **ADR-0026:** Android's calm screen says "phone" («κινητό»), in Android's own catalog. Like iOS's, it tries again
  when the app comes back on screen.
- **ADR-0061:** on Android the four tabs carry Material Symbols, and Back from Map, Timeline or Settings returns to
  Adventure.

## Context
- **What iOS's root does** (`Presentation/Root`, `App/DadSagaApp.swift`, `App/DI/AppContainer.swift`):
  - `RootViewModel` is `loading`, `onboarding`, `home` or `unavailable`. `onAppear` reads the preferences, then the
    profile: none opens onboarding, a profile opens home, and a throw shows the calm screen. `retry` acts only from
    `unavailable`.
  - `RootView` draws a `ProgressView` while loading, `StoreUnavailableView` when unavailable, and otherwise a `TabView`
    of Adventure (`figure.and.child.holdinghands`), Map (`map`), Timeline (`clock.arrow.circlepath`) and Settings
    (`gearshape`), whose bar minimizes on scrolling down. The tabs are built when home begins and dropped for
    onboarding. While unavailable, it tries again when the scene becomes active.
  - `StoreUnavailableView` is a `ContentUnavailableView`: `book.closed` and "We couldn't open your saga" in the title
    font, a sentence saying that everything is still on this iPhone and nothing was changed, and "Try again" as a
    `PrimaryButton`.
  - The window's appearance follows the dad's choice (`overrideUserInterfaceStyle`, ADR-0049).
  - The view model also carries what later rows bring: a link waiting for home, unsaved work, onboarding finished, a
    saga imported, a world chosen, starting over, the preferences.
  - `DadSagaApp` builds the container and the root once. At launch it discards leftover films and copies, sweeps
    orphan photos and resumes sync.
- **What Android has:**
  - `GetProfileUseCase` and the Room store. `StoreConnection` opens on first use, throws unchanged, tries again on the
    next call and never recreates the store. ADR-0088 §4: "2.5a's root shows the calm screen for any throw of its first
    read; only `null` opens onboarding. The root logs it."
  - `discardCopies()` and the orphan sweep, which `data-safety.md` and both privacy pages already promise at the next
    start, "from 2.5a".
  - No Activity in the release build; the debug showcase holds the launcher filter. `:presentation` is empty, and
    `:localization` holds generated resources only.
  - ADR-0085 left to 2.5a how view states carry text, and whether the generator writes typed Kotlin accessors. ADR-0089
    moved the read-back of every string through Android's resources to 2.5a, as an instrumented test in `:app`.
  - The release's classpath already has lifecycle 2.10.0 (`lifecycle-runtime-compose`, `lifecycle-viewmodel`) through
    Compose UI 1.13.0, and `androidx.activity` 1.8.2 through Material 3 1.5.0.
- **What Google documents** (read 2026-12-02):
  - Lifecycle 2.11.1 is the latest stable release (2026-11-18). `ViewModel(viewModelScope: CoroutineScope)`, since
    2.8.0, takes the scope "to be canceled when the ViewModel is cleared"; the default `viewModelScope` is a
    `SupervisorJob` on `Dispatchers.Main.immediate`. `ViewModelProvider.create(owner, factory, extras)` and
    `get(KClass)` exist since 2.8.0, `LifecycleStartEffect` since 2.7.0.
  - Activity 1.13.0 is the latest stable release (2026-03-11). `BackHandler` isn't deprecated; 1.12.0 rebuilt it on
    NavigationEvent. 1.13.0 applies `enableEdgeToEdge` again on a configuration change.
  - Material 3 1.5.0's `NavigationBar` and `NavigationRail` aren't deprecated. `NavigationSuiteScaffold` is in another
    artifact, `material3-adaptive-navigation-suite`. By default it shows a "Navigation bar if the width or height is
    compact or if the device is in tabletop posture; Navigation rail for everything else".
  - Window size classes: a width below 600 dp is compact, and so is a height below 480 dp.
    `LocalWindowInfo.current.containerDpSize` is "generally the correct signal to drive the overall layout structure".
  - `UiModeManager.setApplicationNightMode` (API 31) "Sets and persist[s] the night mode for this application". The
    change arrives as a configuration change. The mode is kept until the app changes it, its data is cleared or it is
    uninstalled.
  - The principles of navigation: the start destination "is also the last screen the user sees when they return to
    the launcher after pressing the Back button"; a conditional screen such as onboarding isn't one.
  - `cmd locale set-app-locales <package> --locales <tags>` sets an app's languages from the shell (AOSP's
    `LocaleManagerShellCommand`).
- **ADR-0006:** nothing on the root may count, badge, lock or hurry. The calm screen blames no one and offers no reset.

## Decision

### 1. Where the code goes
- **`:presentation`**, package `app.dadsaga.presentation.root`: `RootViewModel`, `RootViewState`, `RootTab`,
  `RootScreen` with its `RootRoute`, `StoreUnavailableScreen`, `RootNavigationLayout` and the placeholders.
  - `app.dadsaga.presentation.shared`: `ReadableWidth` (560 dp, iOS's `readableWidth`) and `LocalizedText.text()`.
  - The tabs' and the calm screen's drawables in its `res/drawable`.
- **`:app`**, package `app.dadsaga`: `DadSagaApplication`, `AppContainer` (internal) and `MainActivity`. In the debug
  source set, the showcase and `SampleFamilyActivity` (§11).
- **`:data`:** `BundledContentRepository`, the `ContentRepository` that keeps the catalog once it has loaded, as the
  Swift core's does. `SaveProfileUseCase` is the first use case to ask for one: §11's sample family, then 2.5b's
  onboarding.
- **`:localization`:** §2's Kotlin.
- **`ModuleRules` gains no arrow.**

### 2. Text in view states (2.5a-i)
- **A view state carries `LocalizedText`, never a resolved `String`.** A view model outlives a change of language: the
  Activity is recreated and the view model kept, so text it had resolved would stay in the old language.
- **`LocalizedText`**, in `:localization`, is a sealed interface of data classes:
  - `Resource(id, args)`: a string resource with its arguments;
  - `Plural(id, count, args)`: a plurals resource, `count` choosing the form;
  - `Verbatim(text)`: text the dad wrote, such as a child's name.

  An argument is a `LocalizedText` or a number. Resolving a text resolves its arguments first.
- **`fun LocalizedText.resolve(resources: Resources): String`**, in `:localization`, is the one implementation:
  - `getString(id)` when there are no arguments. `getString(id, *emptyArray())` still formats, and throws on the bare
    `%` that ADR-0085 §5 writes;
  - `getString(id, *args)` otherwise;
  - `getQuantityString(id, count, *args)` for a plural.
- **The resources it reads are `Context.resourcesInAppLanguage()`'s**, in `:localization`, never `Context.resources`
  alone. Android picks a text from the languages it has, but a plural's form by the rules of the phone's first
  language: on a French phone the English "%lld quests" read "0 quest", and on a Japanese one, whose language has one
  form, "1 quests" (the read-back found the first). iOS uses the rules of the language it shows. So when the phone's
  first language is neither `en` nor `el`, the resources are made again for the first of the phone's languages the app
  has, or English: `fr, el` reads Greek, `fr` and `ja` English.

  Compose calls it through `@Composable fun LocalizedText.text(): String` in `:presentation`, which remembers
  `LocalContext.current.resourcesInAppLanguage()` for the configuration. Glance and notifications (3.1a, 3.3b) call it
  with their `Context`'s.
- **Typed accessors, generated:** `generateStrings` also writes `Strings.kt` into `:localization`'s generated Kotlin,
  from the same parse as the XML. It has one member per name in `names.json`, in camelCase
  (`we_couldnt_open_your_saga` → `weCouldntOpenYourSaga`):
  - a string without arguments is a property with a getter:
    `val tryAgain: LocalizedText get() = LocalizedText.Resource(R.string.try_again)`;
  - a string with arguments is a function whose parameters follow the key's signature (ADR-0085 §5): text as
    `LocalizedText`, a number as `Int`, named by kind and position (`text1`, `number2`);
  - a plural is a function of `count: Int` and of its other arguments;
  - each has a KDoc with the English key.

  So a new argument under a kept name breaks every caller at compile time.
  - Two names with the same camelCase form, or a name whose camelCase form is a Kotlin keyword, fail the build, as a
    missing name does.
  - The members are getters, not stored fields: there is no static initializer of 250 fields, and the library's
    non-final `R` ids are read when a member is used.
- **`app.dadsaga.localization.R` is imported only in `:localization`.** detekt's `ForbiddenImport` checks it; a fully
  qualified `app.dadsaga.localization.R.string…` gets past it and is left to review. Text reaches a screen through
  `Strings`, never through `stringResource(R.string…)`. The manifest's `@string/app_name` is XML, and stays.

### 3. The root's view model
- **`RootViewModel(getProfile, logUnavailable, scope) : ViewModel(scope)`.** It takes a `GetProfileUseCase`, a
  `(Throwable) -> Unit` and a scope that defaults to a `SupervisorJob` on `Dispatchers.Main.immediate`. It imports
  neither Compose nor `android.*`, so its tests run on the JVM without Robolectric.
- **One `StateFlow<RootViewState>`:**
  - `Loading`;
  - `Onboarding`, which 2.5b fills;
  - `Home(tabs, selectedTab)`, where `tabs` holds the four `RootTabItem(tab, title: LocalizedText)` in iOS's order;
  - `Unavailable(title, message, retry)`, each a `LocalizedText`.

  `RootTab` is `ADVENTURE`, `MAP`, `TIMELINE` or `SETTINGS`.
- **It is created loading and reads the profile in `init`:**
  - `null` → `Onboarding`;
  - a profile → `Home`, on Adventure;
  - any `Exception` → logged, then `Unavailable`.

  A `CancellationException` is rethrown, never shown as unavailable.
- **Actions:**
  - `retry()`: from `Unavailable` only. It moves to `Loading`, then reads again. A second tap while loading does
    nothing.
  - `onForeground()`: the same, called each time the screen starts again after a stop (iOS's
    `onChange(of: scenePhase)`), never at the first start or after a recreation on screen. A recreation while the app
    is in the background (a language changed meanwhile) doesn't read either; "Try again" does.
  - `select(tab)`: in `Home` only.
  - `backToAdventure()`: `select(ADVENTURE)`.
- **It reads no preference:** the appearance is the app's night mode (§6), and the haptics flag comes with 2.6c.
- **It is made by the container's factory** (`viewModelFactory { initializer { … } }`), through
  `ViewModelProvider.create(activity, factory)[RootViewModel::class]` in `MainActivity`. The screen collects it with
  `collectAsStateWithLifecycle()`, and `LifecycleStartEffect` calls `onForeground()`.
- **The selected tab isn't kept across the process's death:** the app comes back on Adventure, as iOS does.

### 4. The store that doesn't open: the calm screen
- **The path:** `StoreConnection` throws → `RoomProfileRepository` → `DefaultGetProfileUseCase` → the view model's catch
  → `Unavailable`. Nothing is deleted or recreated (ADR-0026 §1, ADR-0088 §4).
- **"Try again", and the app coming back on screen while unavailable, read again through a new open,** since
  `StoreConnection` keeps no failure.
- **The log:** `Log.e("DadSaga", …, error)`, passed in by the container. It holds the exception, never the dad's data.
- **`StoreUnavailableScreen`:** a centred column that scrolls, inside the safe drawing area, at most `ReadableWidth`
  wide, on the background ground, with:
  - Material Symbols' `book` (for iOS's `book.closed`) in primary text, as iOS's `Label` draws it, decorative, twice
    the title's line high (`DSFontSpec.lineHeight()`, made public in `:designsystem` for it);
  - the title in `DSFont.title`, in primary text, marked as a heading;
  - the message in `DSFont.body`, in secondary text;
  - one `PrimaryButton`, "Try again".
- **The text:** `we_couldnt_open_your_saga` and `try_again` come from the shared catalog. iOS's message names the
  iPhone (ADR-0085 §4), so Android's own catalog gains `saga_unavailable_message`:
  - en: "Everything you've recorded is still on this phone, and nothing was changed. Try again in a moment. If it keeps
    happening, check that your phone has some free storage."
  - el: «Ό,τι έχεις καταγράψει είναι ακόμα σε αυτό το κινητό και δεν αλλάξαμε τίποτα. Δοκίμασε ξανά σε λίγο. Αν
    συνεχίσει, δες αν το κινητό έχει ελεύθερο χώρο.»

### 5. The four tabs: a bar or a rail, and Back
- **The tabs are iOS's, in its order, under the shared names:** `adventure`, `map`, `timeline`, `settings`.
- **`RootNavigationLayout.of(widthDp, heightDp)`:** `BAR` when the width is below 600 dp or the height below 480 dp,
  `RAIL` otherwise. That is `NavigationSuiteScaffold`'s default rule without its library. Its tabletop case comes with
  the fold postures, after 1.0 (ADR-0084 §5).
  - It reads `LocalWindowInfo.current.containerDpSize` in `RootRoute`, which passes the size to `RootScreen` as a
    parameter, so tests set it.
- **The bar:** Material's `Scaffold` with a `NavigationBar` of four `NavigationBarItem`s. **The rail:** a `Row` of a
  `NavigationRail` and the content.
  - Both use the theme's roles (ADR-0092 §3), with no colour passed.
  - Labels are always shown, on one line. There is no badge, count or dot (ADR-0006).
  - The bar never hides on scroll (Rejected).
- **Icons:** Material Symbols Rounded, filled when selected and outlined otherwise, as Material does:
  - `escalator_warning`, an adult and a child holding hands, for `figure.and.child.holdinghands`;
  - `map`;
  - `history`, for `clock.arrow.circlepath`;
  - `settings`, for `gearshape`.

  They are the drawables `symbol_<name>[_fill]` (ADR-0092, Verification status). The label names the item for
  TalkBack; the icon is decorative.
- **Each tab's content** goes through `rememberSaveableStateHolder().SaveableStateProvider(tab)`, so its saved state, a
  scroll for instance, outlives a switch of tab and a recreation. `RootScreen` takes
  `tabContent: @Composable (RootTabItem) -> Unit`, which 2.6a–2.9a fill one tab at a time; a tab not built yet keeps
  `TabPlaceholder(item.title)`, with no second mapping of tabs to `Strings`. 2.5a's is `TabPlaceholder` for all four.
- **Back:** from Map, Timeline or Settings, a `BackHandler` selects Adventure. On Adventure none is installed, so Back
  leaves the app with the system's predictive animation. Adventure is the start destination; onboarding isn't one.
- **What each state draws in 2.5a:**
  - Loading: the background ground, nothing else. The system's splash covers a cold start.
  - Onboarding: "DadSaga" (`app_name`) in `DSFont.largeTitle` at the top start of the safe area, until 2.5b.
  - Each tab: its title in `DSFont.largeTitle` at the top start of the safe area, marked as a heading, on the
    background ground. Adventure keeps it until 2.6a, Timeline until 2.7, Map until 2.8 and Settings until 2.9a.
  - Unavailable: §4.

### 6. Appearance, language and edge to edge
- **`DadSagaTheme(darkTheme = isSystemInDarkTheme())`, unchanged.** iOS sets the window's style from the dad's choice.
  Android's twin is `UiModeManager.setApplicationNightMode`: Android keeps the mode for the app and turns it into the
  configuration that `isSystemInDarkTheme()` reads (ADR-0092 §3). 2.9b calls it. 2.5a has no choice to apply, and reads
  no preference at start.
- **The language** is Android's per-app language, set from the system's settings or, from 2.9b, from the app's.
  Resources follow it; nothing runs at start.
- **Edge to edge:** `enableEdgeToEdge()` before `setContent`. The bar and the rail take the system bars' insets as
  Material's defaults do; the content takes the rest through the scaffold's padding and `safeDrawing`. Android 15 forces
  edge to edge at targetSdk 35 and above, and the call styles the system bars' icons for light and dark on Android 13
  and 14.
- **No `android:configChanges`:** a change of night mode or language recreates the Activity. The view model and every
  tab's saved state survive it.

### 7. The container
- **`AppContainer(context: Context)`** is internal to `:app`, with plain constructor injection and no Hilt (ADR-0084
  §2). There is one per process, built lazily by `DadSagaApplication` (`android:name` on `<application>`). DataStore
  allows one instance per file (ADR-0089 §7), and the view models the container makes outlive their Activity.
- **What it builds in 2.5a**, each lazily and once:
  - the store: `LocalStore.at(context.getDatabasePath(LocalStore.FILE_NAME))` (ADR-0088 §4);
  - the photos: `FilePhotoStore.moments(context.filesDir)`;
  - the content: `BundledContentRepository()`;
  - the copies' files: `ZipSagaCopyFiles.inCache(cacheDir, contentResolver, "<versionName> (<versionCode>)")`, the
    version from `:app`'s `BuildConfig`;
  - `rootViewModelFactory`;
  - `saveProfile`, for §11's sample family and then 2.5b.

  A use case is built where it is used, behind a getter. The exception is one that keeps turns across calls
  (`RestoreSagaUseCase`, 2.9b), which is one instance. The preferences' DataStore comes with its first reader.
- **At start, once per process:** `startOnce()`, called from `MainActivity.onCreate` and never from
  `Application.onCreate`, so a process the system starts only to serve a file (2.9b's provider, sharing a copy)
  deletes nothing. It runs, one after the other:
  - `discardCopies()` (ADR-0091 §2);
  - the orphan sweep (ADR-0048 §6, ADR-0084 §4), which deletes nothing when the store can't be read.

  They run in an application scope (a `SupervisorJob` on `Dispatchers.Default`), and each failure is logged and
  dropped. The films' leftovers join with the film; sync is iOS only.

### 8. The Activity, the manifest and the showcase
- **`MainActivity : ComponentActivity`**, with no AppCompat. `onCreate` calls `enableEdgeToEdge()` and
  `container.startOnce()`, gets the view model, and calls `setContent { DadSagaTheme { RootRoute(viewModel) } }`.
- **The main manifest:**
  - `<application android:name=".DadSagaApplication" …>`;
  - `<activity android:name=".MainActivity" android:exported="true" android:theme="@style/Theme.DadSaga">` with the
    `MAIN`/`LAUNCHER` filter. The launcher label stays `@string/app_name`.
- **`Theme.DadSaga`** moves to `:app/src/main/res/values/themes.xml`: ADR-0092 §7's window theme, the platform's
  `Theme.DeviceDefault.DayNight` with no action bar. The debug file goes.
- **The allow-list** gains `activity app.dadsaga.MainActivity exported=true`. `android:name` on `<application>` is no
  entry.
- **The showcase stays in the debug build**, exported, on `Theme.DadSaga`, with its launcher filter removed: it is
  reached by `am start` alone. So the debug build has one DadSaga in the launcher, as the release does.

### 9. Libraries
- **`androidx.activity:activity-compose` 1.13.0**, already in the catalog, becomes `implementation` in `:app`
  (`setContent`, `enableEdgeToEdge`) and in `:presentation` (`BackHandler`). The release's `androidx.activity` moves
  from 1.8.2 to 1.13.0, with the NavigationEvent libraries it builds on.
- **`androidx.lifecycle:lifecycle-viewmodel` and `lifecycle-runtime-compose` at 2.10.0**, declared where they are
  used. That is the version the release already resolves, so no library joins and no version moves. 2.11.1 is a bump of
  its own.
- **Nothing else:** no Navigation, no `material3-adaptive` or `-navigation-suite`, no `lifecycle-viewmodel-compose`,
  no `core-splashscreen`, no Hilt and no AppCompat.
- **The release's runtime classpath is compared before and after** (`:app:dependencies --configuration
  releaseRuntimeClasspath`), and `data-safety.md` lists the difference. `checkMergedManifest` shows whether a library
  brings a manifest entry; none is expected.

### 10. Tests
- **On the JVM, in `check`:**
  - `OnboardingAndHomeTests` and `StoreUnavailableRootTests` (`:presentation`), named as iOS's files
    `OnboardingAndHomeTests.swift` and `StoreUnavailableRootTests.swift`, ported where they apply:
    - a new player opens onboarding;
    - a returning one opens home on Adventure, with the four tabs and their titles in order;
    - a read that throws shows the calm screen with its three texts, logged once;
    - "Try again" while the store still fails stays unavailable after reading again; after the store recovers, it
      opens home;
    - "Try again" and coming back on screen do nothing outside the calm screen; coming back while unavailable reads
      again;
    - two taps read once;
    - a cancelled read isn't unavailability;
    - selecting a tab, and back to Adventure; selecting outside home does nothing.
  - `RootNavigationLayoutTests`: either side of 600 dp in width and of 480 dp in height, a phone on its side included.
  - `BundledContentRepositoryTests` (`:data`, the suite there today): two calls load the catalog once, at the same time
    too; a failed load isn't kept, and the next call loads again.
  - build-logic: the accessor writer's output for a string, a string with text and number arguments and a plural, with
    its KDoc; a camelCase collision and a keyword fail.
- **Instrumented, run by hand on `spike36`; `check` compiles them:**
  - `RootRouteDeviceTests` (`:presentation`): the store is read again when the screen starts after a stop, never at
    its first start.
  - `RootScreenDeviceTests` (`:presentation`):
    - the bar and the rail at sizes either side of the rule, the four items in order and the selected one;
    - a tap selects; Back from Map returns to Adventure, and on Adventure isn't handled;
    - the calm screen has its three texts, the title as a heading and one action; at a font scale of 2 its button can
      be scrolled to and tapped;
    - the placeholders' titles are headings.
  - `StringsReadBackTests` (`:app`, 2.5a-i), ADR-0085's Deferred replay as ADR-0089 placed it:
    - every name in `names.json` is read back through its `Strings` member (by Java reflection) and
      `resourcesInAppLanguage()` on a phone in `en`, `fr` and `ja`, which read English, and in `el` and `fr, el`,
      which read Greek;
    - each is compared with its catalog value formatted as Swift formats it, with a fixed text for each `%@` and a
      fixed number for each `%lld`;
    - plurals at 0, 1, 2 and 5;
    - `de, en-GB, el` reads English and keeps its region, `el-CY` Greek; a `Strings` text inside an argument resolves
      in the same language.

    The three catalogs and `names.json` reach the test APK's assets through `StringCatalogsForTests`, a build-logic
    task, each catalog named by its id. A pull request that changes the generator, `names.json`'s format or the
    resolver runs it (`.claude/rules/android.md`).
- **No screenshot test** (ADR-0092 §6): `ui-check-android` looks at the pixels.

### 11. `ui-check-android`'s first run
- **`.claude/rules/android.md` gains the recipes**, in place of "The commands to launch the app and set its language
  come with its first screen (2.5a)":
  - launching: `adb shell am start -n app.dadsaga/.MainActivity`;
  - the language: `adb shell cmd locale set-app-locales app.dadsaga --locales el` (or `en`; with no `--locales` the app
    follows the system again);
  - a sample family: `adb shell am start -n app.dadsaga/.SampleFamilyActivity`;
  - the calm screen: with the app stopped, the store's folder is moved aside through `run-as` on the debug build, and a
    file that isn't a database is put in its place. Putting the folder back undoes it;
  - a wide window: `adb shell wm size 2560x1600` and `adb shell wm density 320`, then `reset` for each.
- **`SampleFamilyActivity`**, in the debug source set: exported, with no intent filter and no screen of its own. It
  saves a sample family through `SaveProfileUseCase` (a dad of the first hero class, one child about four months old),
  unless a family is stored, then opens `MainActivity`. Its texts are literals there and never ship.
- **The calm screen is reached by the real path:** a store file that doesn't open, never a debug flag.

### 12. Privacy
- **The allow-list** gains the activity line (§8).
- **`docs/play/data-safety.md` becomes version 7:**
  - the activity;
  - the libraries' versions, as the classpath comparison lists them;
  - the database file, now created at first launch and empty until onboarding;
  - the start-up deletions, now running;
  - the debug build's two activities, which the release doesn't have.

  The answers don't change: nothing is collected or shared.
- **Both privacy pages, in their Android section:** the app now has its first screen, and the store is created the
  first time it opens. Only what is no longer true changes.

## Rejected
- **`NavigationSuiteScaffold` (`material3-adaptive-navigation-suite`) and `currentWindowAdaptiveInfo()`
  (`material3-adaptive`):** two libraries, and WindowManager's code, for a rule of two thresholds that
  `containerDpSize` and one comparison state. They come back with the fold postures after 1.0, where reading the
  posture is the point.
- **Navigation Compose or Navigation 3:** four tabs and no back stack between them. A tab's own stack, if it has one,
  comes with its row.
- **`ShortNavigationBar` and `WideNavigationRail`:** Material's Expressive set, which ADR-0092 doesn't use.
- **`lifecycle-viewmodel-compose` (`viewModel()`):** the root's view model is made once, in the Activity. The tabs'
  view models and their scope are 2.6a's (Deferred).
- **Resolving text in the view model with a `Context` or `Resources`:** stale after a change of language, and the view
  model would hold Android.
- **`stringResource(R.string…)` in screens:** nothing checks the arguments, and it is a second way to say the same
  thing.
- **A hand-written `Strings` facade:** 250 names kept in step by hand.
- **Building the container in `MainActivity`:** a second Activity (a share target, 2.9b) or a recreated one would build
  a second DataStore and a second store connection.
- **Running the start-up clean-ups from `Application.onCreate`:** a process started only for a provider would delete a
  copy being shared.
- **`core-splashscreen`:** at minSdk 33 the splash is the system's. The icon and its ground are a later PR.
- **AppCompat and `AppCompatDelegate.setDefaultNightMode`:** a library for what `UiModeManager` does from API 31.
- **A debug flag that fakes the store's failure:** the recipe breaks the real file, so the screen is reached by the
  real path.
- **A bar that hides on scroll**, as iOS's minimizes: Material's `NavigationBar` has no such behaviour, and building one
  is a design of its own.
- **Restoring the selected tab after the process's death through `SavedStateHandle`:** iOS starts on Adventure too.
- **`android:configChanges` for night mode and language:** Compose would redraw without the Activity being recreated,
  but every later screen would then have to follow those changes by hand.

## Deferred
- **The tabs' view models and their scope:** 2.6a. The direction is a `ViewModelStore` the root keeps for the saga's
  session, dropped on starting over.
- **The root's other actions:** onboarding finished (2.5b); a saga imported and starting over (2.9b); the preferences
  and haptics (2.6c); a world chosen (2.8); leaving Adventure (2.6a); a link waiting for home and unsaved work (3.2).
- **The appearance choice through `setApplicationNightMode`**, its value after a device transfer, and the locale
  config: 2.9b.
- **The launcher icon, the splash's ground and the window's background:** done (2026-12-10). `:app`'s
  `generateLaunchResources` makes the adaptive icon from iOS's `AppIcon.icon` (ADR-0025, ADR-0084 §3) and both grounds
  from `ground.background` (ADR-0086), light and dark. The splash is the system's, with the launcher icon on it.
- **`windowSoftInputMode`:** 2.5b, with the first text field.
- **`launchMode`:** 3.2, with the first link.
- **How a view model chooses the content's el or en text and formats dates:** 2.6a. A `LocalizedText` that carries both
  languages is a candidate.

## Verification status
§2 and §10's read-back are built in 2.5a-i: `check` green, `StringsReadBackTests` 7 of 7 on `spike36`. The rest is
built in 2.5a-ii, but for §11's recipes in `.claude/rules/android.md`, which follow separately: `check` green,
`RootScreenDeviceTests` and `RootRouteDeviceTests` 11 of 11 on `spike36`. `ui-check-android` ran the recipes as §11
writes them; `set-app-locales` works without a locale config on Android 16. The release's runtime classpath,
compared before and after, moves `androidx.activity` (`activity`, `activity-ktx`, `activity-compose`) from 1.8.2 to
1.13.0 and adds `navigationevent-compose` 1.1.0; nothing else. The merged manifest gains only `MainActivity`.

Read on 2026-12-02:
- Google's pages: the Lifecycle and Activity release notes; the references of `ViewModel`, `ViewModelProvider`,
  `LifecycleStartEffect`, `BackHandler`, `NavigationBar`, `NavigationRail`, `LocalWindowInfo` and `LocalResources`;
  Material 3's release notes; "Build adaptive navigation" (`NavigationSuiteScaffold`); "Use window size classes";
  `UiModeManager.setApplicationNightMode`; "Principles of navigation".
- The POMs of `activity-compose` 1.13.0 and `material3-android` 1.5.0 on Google's Maven.
- AOSP's `LocaleManagerShellCommand`. Whether `set-app-locales` needs a locale config on Android 16 isn't documented;
  the first run says.
- Material Symbols Rounded's `escalator_warning` (filled) and `history` drawables on `fonts.gstatic.com`.
- detekt's `ForbiddenImport` for its next version (`forbiddenImports`, entries with `value` and `reason`), checked on
  2.0.0-alpha.6 in 2.5a-i: `config.validation` refused `imports` and named `forbiddenImports`. The value is matched whole, so
  `app.dadsaga.localization.R.*` is listed too: probe files in `:presentation` importing the `R` and `R.string` failed
  `detekt`. A fully qualified `R` isn't an import, and is left to review.
- `ResourcesImpl` chooses a plural's form by the configuration's first locale: the read-back on `spike36` (Android 16)
  read "0 boss" in `fr` before `resourcesInAppLanguage()`.
- No Apple API is involved: iOS doesn't change.

## Consequences
- **Android opens:** onboarding, the four tabs or the calm screen. Later rows fill the slots without touching the root's
  shape.
- **Every string a screen shows is checked at compile time against `names.json`,** and read back on the emulator.
- **The release manifest gains one activity,** and `androidx.activity` moves to 1.13.0.
- **`ui-check-android` can launch the app, set its language, give it a family and break its store.**
- **A store that doesn't open is reached by the real path,** on the emulator and in the JVM tests, never through a
  flag.
