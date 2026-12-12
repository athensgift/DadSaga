# ADR-0092: Android draws with Compose and Material 3 from the Compose BOM; a theme whose every Material role is a token; DesignSystem's shared components ported; Material Symbols as drawables; the start-up entries Compose brings reviewed one by one; a showcase in the debug build only

**Status:** Accepted (2026-12-01; proposed 2026-12-01). The architect drafted it for Android PR 2.4a (`android-plan.md` §5, Phase 2:
"DesignSystem: shared components alone (cards, rows, buttons, sheets' chrome), on the 1.5b theme"). The plan is
`2.4a-plan.md`, in the owner's side-session notes, outside this repository. The owner split the row in two
(2026-12-01): **2.4a-i** brings the libraries, the manifest, the privacy changes, the theme and the showcase (§1–§3,
§6's JVM tests of the theme, §7, §8); **2.4a-ii** brings the components (§4, §5), the 1.5 font-scale threshold and its
test, the test-only libraries and the instrumented suite (§6).

It answers ADR-0086's "Deferred → Android PR 2.4a" and changes:
- **ADR-0086:**
  - §6: Compose arrives with the theme and the showcase (2.4a-i), ahead of the components (2.4a-ii).
  - §5: corners are circular, not smoothed; the contrast level is read as §5 says, through one composable.
  - Deferred, 2.4a: decided here (§1–§6). `Components.swift`'s sizes don't join the token file (§4).
  - Every Material colour role is a token or a tint washed over a ground at `washOpacity`; no new number (§3).
- **ADR-0084:**
  - §2: Compose comes from the Compose BOM through a `dadsaga.compose` convention plugin; compileSdk is 37.1, which
    Compose 1.13 requires; targetSdk stays 36.
  - §7, "Look": Material Symbols are vector drawables committed beside the code that draws them, not an icon library.
  - §9 (as ADR-0089 changed it): Compose's semantics and layout in `:designsystem` are also checked by instrumented
    tests on the emulator, run by hand. Still no Robolectric.
- **ADR-0083 §7:** the merged-manifest allow-list also lists each `androidx.startup` initializer and each
  `<uses-library>` and `<uses-native-library>`, so library code that runs at start-up, or a system library loaded into the app, is a reviewed line
  too.
- **ADR-0011:** on Android a sheet has no glass: it is drawn on the surface ground. A row stacks from a font scale of
  150 %.
- **ADR-0032** (Consequences): Android fills with the flat tint, without iOS's `.gradient`; Material's colour roles come
  from the tints, each pair under the rule.

## Context
- **What ADR-0086 left to this PR:** Compose and Material 3 with their manifest entries and privacy changes; the theme
  (`lightColorScheme` and `darkColorScheme` from the tokens, `Typography` from its §5 table); the contrast level; the
  corner shapes; the surfaces of sheets; a test that each colour role reaches the rule of its pair; whether
  `Components.swift`'s sizes join the token file.
- **What iOS's DesignSystem shares** (`Packages/DadSagaKit/Sources/DesignSystem`):
  - `Components.swift`: `PrimaryButton` (full width, `.glassProminent`, large, label `onTint`), `QuestCard` with its
    `Style` (quest or boss: the tint), `IconTile` (a symbol on a tint, 36 pt scaled like body text, hidden from
    VoiceOver) and `onTintLabel()` (`onTint` while enabled, the system's dimmed label when not).
  - `AdaptiveLayout.swift`: `AdaptiveStack` (a row that stacks from the accessibility text sizes) and `CardTitle` (a
    title with its badge, the badge under it from the same sizes).
  - `Tokens.swift`, `FilmTokens.swift` (1.5b), and `Haptics.swift`, `CelebrationBurst.swift`, `Sparkle.swift`,
    `ImageData.swift`, `FoldLayout.swift`, each first used by a later screen.
  - Sheets are Presentation's: each has `Button(role: .close)` in its toolbar and no background of its own, so iOS
    draws glass. The steps panel, the reward pill, `SheetError` and `UnsavedChangesGuard` are Presentation's too.
  - SF Symbols are passed by name. Their names live in Presentation (`Skill+Symbol.swift`), not in the content JSON.
- **Android today:** `:designsystem` holds the generated tokens, `ColorPair`, `DSFontSpec` and the contrast suites,
  with no library. No module uses Compose. The release build's merged manifest has no entry; the allow-list is empty.
  compileSdk is 36. There is no Activity.
- **What Google documents** (read 2026-12-01):
  - **Compose BOM** 2026.11.01 (published 2026-11-19) maps Compose UI, foundation, runtime and animation 1.13.0
    (2026-11-18) and Material 3 1.5.0 (2026-11-18); 2026.09.00 maps 1.12.1 (2026-09-09) and Material 3 1.4.0.
  - **Compose's requirements:** 1.12.0-alpha01 "Updated Compose `compileSdk` to API 37 … a minimum AGP version of 9.2.0
    is required"; 1.13.0-alpha03 "`compileSdk` for Compose libraries updated to 37.1 … This will require transitively
    updating `compileSdk` for all apps and libraries using Compose"; 1.13.0-beta01 "Libraries now target Kotlin 2.2"
    and "This version is required for bundled lifecycle runtime lint checks to run with AGP version 9.5.0-alpha04 or
    later". This build is on AGP 9.5.3 and Kotlin 2.4.21.
  - **AGP 9.5** supports API level 37. A minor SDK is set with `compileSdk { version = release(37) { minorApiLevel = 1 } }`
    (the Android 16 QPR2 setup page, for 36.1). Google's SDK repository lists `platforms;android-37.1` on the stable
    channel; GitHub's `ubuntu-24.04` image (20261122) has it installed.
  - **Built-in Kotlin** replaces only `kotlin-android`; `org.jetbrains.kotlin.plugin.compose` is applied as before, at
    the Kotlin version (`compose-compiler-gradle-plugin` 2.4.21 is on Maven Central).
  - **Icons:** the `material-icons` artifact "is no longer maintained or recommended … can also increase the build time
    of your apps significantly. Instead, we recommend using Google Font Icons and download the XML file". Material
    Symbols are Apache-2.0: "We'd love attribution in your app's about screen, but it's not required."
  - **What Compose brings into the manifest** (each library's own `AndroidManifest.xml` on `androidx-main`; Compose UI
    1.13.0 depends at run time on `core` 1.16.0, `emoji2` 1.7.0, `profileinstaller` 1.4.0, `window` 1.5.0,
    `lifecycle`, `savedstate`, `activity-ktx`, `autofill`, `navigationevent` and `customview-poolingcontainer`;
    Material 3 1.5.0 on `activity-compose` and `graphics-shapes`):
    - `androidx.startup.InitializationProvider`, not exported, carrying the initializers of `emoji2`
      (`EmojiCompatInitializer`), `lifecycle-process` (`ProcessLifecycleInitializer`) and `profileinstaller`
      (`ProfileInstallerInitializer`);
    - `androidx.profileinstaller.ProfileInstallReceiver`, **exported**, guarded by `android.permission.DUMP`, for
      benchmarks and `adb`;
    - from `core`: `<permission ${applicationId}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION>` (signature) and its
      `<uses-permission>`, and `android:appComponentFactory` on `<application>`;
    - from `window`: `<uses-library>` `androidx.window.extensions` and `androidx.window.sidecar`, both
      `required="false"`.
  - **emoji2** loads an emoji font from a font provider found by the intent action
    `androidx.content.action.LOAD_EMOJI_FONT` in a system app, on most phones Google Play services.
  - **`UiModeManager`:** `getContrast()` (API 34) returns "a float in [-1, 1]", 0 the default; its note says to query it
    "only if your application is doing its own rendering and does not rely on the material rendering pipeline", which
    this theme is. `addContrastChangeListener(Executor, ContrastChangeListener)` and `removeContrastChangeListener` are
    API 34. `setApplicationNightMode(int)` (API 31) sets and keeps the app's own night mode.
  - **`lightColorScheme` and `darkColorScheme`** take 48 roles, the fixed ones included, none deprecated.
    `surfaceColorAtElevation` lays `surfaceTint` over `surface` by elevation.
- **The checks today:** `:app:checkMergedManifest` reads the release variant's merged manifest only, so a debug source
  set is never in it. It lists permissions, components and package queries; not `<meta-data>` or `<uses-library>`.
  Instrumented tests run by hand on `spike36` (ADR-0089 §6, ADR-0090 §9, ADR-0091 §8), and `check` compiles them.
- **ADR-0006:** no component may show XP, a count towards something, a streak, a deadline or a lock.

## Decision

### 1. Compose from one BOM, through a convention plugin
- **The libraries:**
  - `androidx.compose:compose-bom` **2026.11.01** as a `platform()`, so Compose UI, foundation, runtime and animation
    are 1.13.0 and Material 3 is 1.5.0. The catalog names each artifact without a version; the BOM is its one exact
    version, as `junit-bom` is for JUnit.
  - `org.jetbrains.kotlin:compose-compiler-gradle-plugin` **2.4.21**, the catalog's `kotlin` version, on build-logic's
    classpath.
  - `androidx.activity:activity-compose` **1.13.0**, named for the debug showcase (§7). Material 3 already brings
    `activity` and `activity-compose` 1.8.2 into the release build, so the debug build runs 1.13.0 and the release
    build 1.8.2 until 2.5a's Activity makes it `implementation`, which moves the release build to 1.13.0 (a line in
    `data-safety.md` then).
  - In tests only, from 2.4a-ii: `androidx.compose.ui:ui-test-junit4` and `ui-test-manifest` from the BOM, with
    AndroidX Test's runner and `ext.junit` already in the catalog.
  - **Not added:** `material-icons-core` or `-extended` (§5); `ui-tooling` and `ui-tooling-preview` (§6).
- **`dadsaga.compose`**, a convention plugin, applies `org.jetbrains.kotlin.plugin.compose`, turns on
  `buildFeatures.compose` and adds the BOM to a library's `api` (an application's `implementation`), which every
  other classpath extends. `:designsystem` exposes `compose-ui` and `material3` as `api`, since its theme returns their
  types; `DSColor` read outside `DadSagaTheme` fails at once rather than drawing light colours.
  A module names the artifacts it uses. 2.4a applies it to `:designsystem` and `:app`; `:heroart` (2.4b),
  `:presentation` (2.5a) and `:widget` (3.3b) apply it with their first composable.
- **compileSdk 37.1** for every Android module, as Compose 1.13 requires: `COMPILE_SDK` in build-logic, apart from
  `TARGET_SDK`. **targetSdk stays 36** (ADR-0084 §2): compileSdk only decides which APIs compile.
- **No dynamic colour** and no `MaterialExpressiveTheme` (still experimental).

### 2. What reaches the release manifest, entry by entry
`:app`'s manifest decides each entry Compose brings; the pull request lists what the release build's merged manifest
then holds, as read.

| Entry | From | Decision |
|---|---|---|
| `provider androidx.startup.InitializationProvider exported=false` | `startup-runtime`, through emoji2, lifecycle-process and profileinstaller | **Kept.** Not exported; it runs the initializers kept below, in the app's own process |
| `initializer androidx.emoji2.text.EmojiCompatInitializer` | emoji2 | **Removed** (`tools:node="remove"` on its `<meta-data>`). It would ask another app, usually Google Play services, for an emoji font. Emoji draw with the phone's own font. The library stays: Compose's text calls it, and it does nothing unconfigured |
| `initializer androidx.lifecycle.ProcessLifecycleInitializer` | lifecycle-process | **Kept.** It watches the app's own activities |
| `initializer androidx.profileinstaller.ProfileInstallerInitializer` | profileinstaller | **Kept.** It copies the app's own compiled-code profile from the APK to Android's runtime, on the phone, and keeps two small marker files in the app's `filesDir` (`profileinstaller_profileWrittenFor_lastUpdateTime.dat`, `profileInstalled`) that record only when the app was installed and whether the profile was written |
| `receiver androidx.profileinstaller.ProfileInstallReceiver exported=true` | profileinstaller | **Removed.** An exported component, there only for benchmarks and `adb` |
| `defines-permission` and `permission app.dadsaga.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | core | **Removed.** `core` uses it only below API 33, and minSdk is 33; it would also show on the Play listing's permissions |
| `uses-library androidx.window.extensions required=false`, `uses-library androidx.window.sidecar required=false` | window | **Kept.** The phone's own window libraries, optional; the fold postures (after 1.0) read them |
| `android:appComponentFactory` on `<application>` | core | Kept: an attribute, not a component |

- **The check sees more:** `ManifestRules` also lists `initializer <name>` (a `<meta-data android:value="androidx.startup">`
  inside `InitializationProvider`) and `uses-library` or `uses-native-library <name> required=<true|false>`. A library that adds start-up code,
  or a system library, then fails `checkMergedManifest` until it has its line, with `data-safety.md` and both privacy
  pages (ADR-0083 §7). The removals are `tools:node="remove"` in `:app`'s main manifest, beside Room's service, each
  with its reason.
- The allow-list gains five lines: the provider, two initializers and two shared libraries.

### 3. The theme
- **`DadSagaTheme(darkTheme = isSystemInDarkTheme(), increasedContrast = isIncreasedContrast(), content)`** provides
  `MaterialTheme` and DadSaga's own colours. 2.9b's appearance choice reaches `darkTheme` through
  `UiModeManager.setApplicationNightMode`, so the theme keeps reading the system.
- **One pure model:** `DSAppearance(isDark, isIncreasedContrast)` resolves every colour as `0xRRGGBB`, in plain Kotlin.
  `DSColorRole` is an enum of Material's 48 roles with one exhaustive `when` from tokens; the `ColorScheme` is built
  from it in one place, and `DSColor` (Compose `Color`s, as iOS's `DSColor`) reads the same model.
- **Every role is a token, or a tint washed over the surface ground at `DSTint.washOpacity`;** no Material baseline
  value stays and no number is new:

  | Material roles | Value |
  |---|---|
  | `background`, `surface`, `surfaceDim` | `DSGround.background`: screens and bars sit on iOS's grouped ground |
  | `surfaceContainerLowest` … `surfaceContainerHighest`, `surfaceBright`, `surfaceVariant` | `DSGround.surface`: cards, sheets, dialogs, menus, the navigation bar |
  | `surfaceTint` | `surface`'s value, so tonal elevation never shifts a colour |
  | `onBackground`, `onSurface` | `DSText.primary` |
  | `onSurfaceVariant`, `outline` | `DSText.secondary`, or `secondaryIncreased` while the contrast is raised |
  | `outlineVariant` | `outline`'s value until a screen draws a divider (Deferred) |
  | `primary`, `secondary`, `tertiary` | `DSTint.accent`: one tint, as on iOS |
  | `onPrimary`, `onSecondary`, `onTertiary`, `onError` | `DSTint.onTint` |
  | `primaryContainer`, `secondaryContainer`, `tertiaryContainer` and the six `…Fixed` / `…FixedDim` | accent washed over `DSGround.surface` |
  | `onPrimaryContainer`, `onSecondaryContainer`, `onTertiaryContainer` and the six `on…Fixed` / `on…FixedVariant` | `DSTint.accent` |
  | `error`; `errorContainer`; `onErrorContainer` | `DSTint.boss`, as iOS draws errors; boss washed over the surface; `DSTint.boss` |
  | `inverseSurface`; `inverseOnSurface`; `inversePrimary` | `DSText.primary`; `DSGround.surface`; the accent's other-mode value |
  | `scrim` | black |

- **Typography:** Material 3's own `Typography()`, its sizes and line heights in sp. A `DSFont` role draws as ADR-0086
  §5's table maps its text style, with the token's weight where it names one (ultraLight 100 … black 900). `rounded`
  draws as the default family; `serif` and `monospaced`, which no token uses, as the platform's.
- **Shapes:** DadSaga's components draw `DSRadius` as circular corners in dp (`DSShape.card`, `DSShape.tile`).
  Material's own `Shapes()` stay its defaults for its components: buttons stadium-shaped, sheets and dialogs 28 dp.
- **Increase Contrast:** `isIncreasedContrast()` reads `getContrast() > 0` on API 34 and later and follows
  `addContrastChangeListener` on the main executor while composed; on API 33 it is false (ADR-0086 §5).
- **Sheets' chrome is the theme's:** a `ModalBottomSheet` draws on `DSGround.surface` (its container roles), black
  scrim, `onSurfaceVariant` handle and Material's 28 dp top corners. The surface ground is what iOS's sheet draws in
  both modes at its elevated level, and a ground the contrast tests already measure. Each sheet, with its close button,
  error line and unsaved-changes guard, is Presentation's (2.6b), as on iOS.

### 4. The shared components: iOS's, and no others
In `:designsystem`, under iOS's names:
- `PrimaryButton(title, onClick, modifier, enabled)`: Material's `Button`, full width, label in `DSFont.headline`,
  padded `DSSpacing.m` above and below and `DSSpacing.l` at the sides, so it grows with the font.
- `QuestCard(title, subtitle, icon: Painter, modifier, onClick: (() -> Unit)?, badge, style: QuestCardStyle, footnote,
  hint, skill)` and `QuestCardStyle { QUEST, BOSS }` with its `tint`. It is one TalkBack node; with `onClick` it is a
  button whose ripple keeps to the card's corners. iOS wraps the card in a plain `Button`; on Android the card owns the
  click so its shape clips the ripple.
- `IconTile(icon: Painter, tint, modifier)`: 36 dp scaled as body text scales, the icon in `onTint`, no TalkBack node.
- `CardTitle(title, tint, modifier, badge)` and `AdaptiveStack(spacing, modifier, verticalAlignment, content)`, whose
  scope's `Modifier.fillRest()` is the row's weight or the column's full width.
- **The accessibility text sizes on Android are a font scale of 1.5 or more:** the first step past iOS's largest
  standard size (xxxLarge, about 135 %). One pure function decides it for both.
- **Not ported, and why:**
  - `onTintLabel()`: the scheme gives it. `onPrimary` is `onTint`, and Material's disabled colours are the system's.
  - iOS's `.gradient` on tints: Apple doesn't document its stops, and the flat tint is what ADR-0032's rule measures.
  - `Haptics`, `CelebrationBurst` and `Sparkle` come with the celebration (2.6c); `ImageData` with photos (2.6d);
    `FoldLayout` with the fold postures (after 1.0); `FilmTokens`' Compose side with the film (4.4a).
  - Presentation's shared views (`SheetError`, `UnsavedChangesGuard`, `JournalSection`, `DateRow`, `readableWidth`)
    come to `:presentation` with their first screen.
- **`Components.swift`'s sizes don't join the token file.** IconTile's 36 pt is its only number, and each platform
  scales it its own way. It is a named constant on Android that cites `Components.swift`. A second size there would
  bring a `size` group to the file.
- A label with an icon (`Label` on iOS) is `internal` to QuestCard until a second component or screen needs it.

### 5. Icons: Material Symbols as drawables
- **Passed as a drawable to `QuestCard`, as a `Painter` to `IconTile` and `IconLabel`.** Presentation maps a skill or a
  card to a drawable, as iOS maps it to an SF Symbol name. Each place that draws an icon asks for its own painter: a
  vector painter keeps one cached drawing, so one painter drawn at two sizes (the card's tile and its skill line) has
  each overwrite the other's, and the tile showed a small copy of its icon.
- **Each icon is a vector drawable from Google Fonts' Material Symbols,** Rounded, weight 400, grade 0, 24 px, filled
  where the SF Symbol's name ends in `.fill`. It is committed in the module that draws it: `:designsystem` for
  QuestCard's lightbulb and check circle, `:presentation` for the rest. No icon library, so no new library either.
- They are Apache-2.0, and attribution is optional.

### 6. Tests, with no Robolectric
- **On the JVM, in `check`:**
  - `DSColorRoleContrastTests`: each text role on each ground role it is drawn on, at 4.5:1, and `outline` on the
    grounds at 3:1, in all four appearances. Every role is in a pair or listed as drawn against nothing (`scrim`,
    `surfaceTint`, `outlineVariant` until the divider).
  - `DSThemeTests` (2.4a-i): the `ColorScheme` built for each appearance holds each role's value; ADR-0086 §5's type
    table and the weights; the contrast level above 0. Material's classes load on the host JVM.
  - The 1.5 font-scale threshold's test comes with the components (2.4a-ii).
  - The WCAG suites from 1.5b, unchanged. The wash's blend moves into main as the one implementation, and the tests'
    helper calls it.
- **Instrumented, in `:designsystem/src/androidTest`,** run by hand on `spike36` before a pull request that changes
  the components or the theme; `check` compiles them:
  - QuestCard is one node with every line's text, a button when it has a click, and the tile has no node;
  - at a font scale of 2, CardTitle's badge and AdaptiveStack's second view sit under the first, and beside it at 1;
  - `DadSagaTheme` with the contrast raised draws `secondaryIncreased`;
  - a disabled PrimaryButton isn't clickable.
- **No `@Preview`s and no `ui-tooling`.** No session renders them, and the showcase (§7) is where components are drawn.
  Phase 5's screenshot suite (5.2b) can't be Roborazzi, which runs on Robolectric; that choice is its own.

### 7. A showcase in the debug build only
- **`ShowcaseActivity`** in `:app/src/debug`, with its manifest entry in `:app/src/debug/AndroidManifest.xml`
  (exported, with a launcher filter until 2.5a's Activity exists), on a debug-only window theme: the platform's
  `Theme.DeviceDefault.DayNight` with no action bar, no AppCompat. It draws every component in light, dark, Greek and
  English sample text, a Material sheet with the theme's chrome, and the grounds with their text, under `DadSagaTheme`.
- **The release build never has it.** `checkMergedManifest` reads the release variant's merged manifest, which no debug
  source set reaches. The sample texts are literals in the debug source set, as iOS's `#Preview` texts are, and never
  ship (ADR-0085 covers text that ships).
- **`ui-check-android` draws it:** `:app:installDebug`, then `am start` on it; dark through `cmd uimode night`, the font
  through `settings put system font_scale`, the contrast through Settings.
- **2.5a** decides whether it stays, behind `am start` alone, once the app has its own Activity.

### 8. Privacy
- `docs/play/data-safety.md` becomes version 6: the components and initializers kept and removed (§2), the libraries
  as `:app:dependencies --configuration releaseRuntimeClasspath` lists them, and its log row. The answers don't change:
  nothing is collected or shared.
- Both privacy pages, in their Android section: the screens are drawn with Google's Jetpack Compose and Material 3,
  with the small AndroidX libraries they bring; none sends anything; the profile installer keeps two small files that
  record only when the app was installed or updated and whether its code profile was written, nothing about the dad; the emoji-font request to another app is turned
  off.

## Rejected
- **BOM 2026.09.00 (Compose 1.12.1, Material 3 1.4.0)**: it needs compileSdk 37 too, and
  Compose's lifecycle lint checks need 1.13 on AGP 9.5. The newer BOM costs a short wait, not a workaround.
- **Explicit versions per Compose artifact:** about ten that must move together, which the BOM pins as one.
- **`material-icons-core` or `-extended`:** unmaintained, the older look, and slower builds, by Google's own page.
- **Keeping EmojiCompat:** an app with no internet permission would still ask Google Play services for a font.
- **Removing the whole start-up provider:** later libraries (WorkManager, 3.1a) start through it, and the two kept
  initializers do no harm. Each one is now a reviewed line instead.
- **Material's baseline colours, dynamic colour or tonal elevation for any role** (ADR-0086 §5): numbers no contrast
  rule of ours measured.
- **Smoothed ("squircle") corners** through `graphics-shapes`: a custom shape for a difference of a pixel or two.
- **A sheet component or a close button in `:designsystem`:** iOS's DesignSystem has none; each sheet is
  Presentation's.
- **`@Preview`s with `ui-tooling`:** a debug library and functions nobody renders.
- **Robolectric, Paparazzi or Roborazzi now** (ADR-0089 §6): the instrumented suite checks what isn't pixels, and
  `ui-check-android` looks at the pixels.
- **`DSSize` in the token file now** (§4).
- **A smaller accessibility threshold (1.3):** iOS's xxxLarge still sets rows side by side.

## Deferred
- **`outlineVariant`** (dividers, outlined borders): with the first screen that draws one (2.9a), from iOS's separator
  as a recorded token; until then it is `outline`'s value, heavier than iOS's, never lighter.
- **The hero palette as Compose colours** and how the geometry goldens name them: 2.4b (ADR-0086, Deferred).
- **The showcase's place** once the app has its Activity: 2.5a.
- **The icon label made public, and Presentation's drawables:** 2.6a. Whether the content's emoji are all in Android
  13's font, now that EmojiCompat doesn't load a newer one: 2.6a, against the cards.
- **The haptics flag:** 2.6c. **The appearance choice through `setApplicationNightMode`:** 2.9b.
- **The screenshot suite without Robolectric:** 5.2b.

## Verification status
Google's pages, the BOM's POMs, the AndroidX manifests on `androidx-main`, the SDK repository, the runner image's list
and Material Symbols' licence were read on 2026-12-01. The owner chose BOM 2026.11.01 the same day, 12 days after it
was published.

Built in 2.4a-i (2026-12-01):
- `platforms;android-37.1` installed in the SDK beside `env.sh`; every module compiles against it.
- The release build's merged manifest, read after the libraries were added, holds exactly §2's kept entries: the
  provider with the lifecycle-process and profile-installer initializers, and the two optional `uses-library` entries;
  nothing else.
- `lightColorScheme`, `darkColorScheme` and `Typography()` load on the host JVM: `DSThemeTests` runs there, and
  `DSColorRoleContrastTests` passes in all four appearances.
- `ui-check-android` drew the showcase on `spike36`: light, dark, a font scale of 2 and the sheet open; after the
  reviews' fixes, light and dark again, with no action bar. `getContrast()` follows the system: the secondary text
  measured #58585D and #98989F at contrast 0, and #48484A and #C7C7CC at contrast 1, light and dark.

On #151, the first `android-tests` run against `android-37.1` passed with no install step (the runner image carries
it).

Decided with 2.4a-ii's plan (2026-12-01), within §3–§6; Compose's sources on `androidx-main` read the same day:
- **The theme's content colour:** `DadSagaTheme` also provides `LocalContentColor` as `DSText.primary`. Outside a
  `Surface` Material's default is black, and `ripple()` takes that colour when given none, so a pressed card would
  ripple black on the dark surface ground.
- **Icons scale as the text beside them:** a tile is 36 dp times body's own scale (`fontSize.toDp()` over its sp, which
  applies Android 14's non-linear curve), never `fontScale` times 36. An icon is as tall as its text's line, computed as
  Compose draws a line under a non-linear scale (the line height's proportion to the size), never `lineHeight.toDp()`:
  24 dp for the tile's symbol, 16 dp for a label's. The 1.5 threshold reads `LocalDensity`'s font scale, the one
  Compose's text uses and `DeviceConfigurationOverride.FontScale` sets.
- **Drawables:** `symbol_<Material name>[_fill]` in `res/drawable`, from
  `fonts.gstatic.com/s/i/short-term/release/materialsymbolsrounded/<name>/<fill1|default>/24px.xml`, without the
  download's `android:tint="?attr/colorControlNormal"` (an AppCompat attribute; `Icon` tints).
- **The test manifest is `androidTestImplementation`:** a library's test APK instruments itself, so the activity it
  declares is found there, and no build of the app carries it. Google's page says `debugImplementation`, which in a
  library would reach the app's debug build.

Built in 2.4a-ii (2026-12-01):
- The instrumented suite (`ComponentsDeviceTests`, `DadSagaThemeDeviceTests`, 19 tests) passes on `spike36`, the test
  manifest on `androidTestImplementation`. The raised contrast is tested through `DadSagaTheme`'s parameter; the
  system setting reaching it was measured by `ui-check-android` in 2.4a-i.
- The release build's runtime classpath and merged manifest are unchanged: the test libraries are the library's
  `androidTest` only, and `androidx.test` resolves to the catalog's versions.

## Consequences
- **Android has its look:** iOS's grounds, text and tints in every Material role, measured by the same rules, and the
  five components iOS shares, in iOS's names.
- **The app carries Compose and Material 3** and their AndroidX libraries; `data-safety.md` and both pages say so. The
  release manifest gains one provider, two initializers and two optional system libraries, each on the allow-list;
  everything else Compose brings is removed by name.
- **Every Android module compiles against API 37.1.** The Mac's SDK needs that platform once.
- **A later library's start-up code or system library fails the build** until someone decides about it.
- **Emoji are the phone's own,** never a downloaded font: an emoji newer than the phone's Android shows as a box.
- **Phases 2–4 pass icons as `Painter`s** and add Material Symbols drawables as they go.
