# ADR-0086: Android's design tokens are generated in the build from `contract/design-tokens.json`, which a Swift test records from DesignSystem's numbers; iOS's contrast rules run again on them; Compose and the Material theme come with the first components

**Status:** Accepted (2026-11-29; proposed 2026-11-29). The architect drafted it for Android PR 1.5b (`android-plan.md` §5, Phase 1: "the
tokens export → a Kotlin theme; the contrast tests"). The plan is `android-1.5b-design-tokens-plan.md`, in the owner's
planning notes, outside this repository. Changed by ADR-0122 (the Deferred item "Android PR 4.4a" is decided:
`DSFilm`'s type, spacing and margin ratios are the file's fixed group `filmLayout`, written from a new `DSFilmLayout`
that `DSFilm` reads and generated as `DSFilmLayout`; the four weights stay in the painter). It changes:
- **ADR-0084:**
  - §1: iOS's `DesignSystem` gains numbers for what it drew from literals: the hero palette, the photo label, the
    film's shadow and the font roles. It also gains, beside the system colours iOS keeps drawing, the values those
    colours have in standard contrast (the grounds and primary text). A test exports them all. What iOS draws doesn't
    change.
  - §3, the "Tokens" row:
    - The file is recorded by `ContractDesignTokensTests` in `DesignSystemTests`.
    - Android's Kotlin is generated in the build, not committed.
    - The tokens are never pending.
    - The film's type and layout ratios join the file with Android's film renderer (4.4a), not now.
  - §7, "Look":
    - The grounds and primary text are iOS's values, not Material's baseline.
    - There is no dynamic colour.
    - Text styles map to Material 3's type scale.
    - There is no rounded font.
- **ADR-0011:** on Android, the system semantic colours are replaced by the values iOS's draw in standard contrast,
  from the tokens, and the system text styles by Material 3's type scale. The rounded design has no Android
  counterpart.
- **ADR-0032** (§1): the tint rule also runs in Kotlin, on Android's generated values. The grounds it is measured on
  are DesignSystem's numbers (`DSGround`), no longer constants inside the test.
- **ADR-0033** (§4): Android checks the same secondary-text pairs. It draws the Increase Contrast values when the
  system's contrast is above its default. Picking them is Android PR 2.4a's (Deferred).

## Context
- **What ADR-0084 §3 asks for:** "Tokens | `Tokens.swift`, `FilmTokens.swift` | `contract/design-tokens.json` →
  generated Kotlin | a stale export fails the Swift test". `android-plan.md` §3 says the same.
- **What `Tokens.swift` and `FilmTokens.swift` hold today:**
  - Numbers a test can read:
    - `DSTint`: four tints, `onTint`, `washOpacity` 0.15 and `ghostOpacity` 0.5.
    - `DSText`: secondary text and its Increase Contrast value.
    - `DSFilmInk`: the film's six colours and `scrimOpacity` 0.84.
    - `DSSpacing` and `DSRadius`, as `CGFloat`s.
  - SwiftUI values a test can't read:
    - the 22 hero colours (`Color(light:dark:)`);
    - the photo label (`Color.black.opacity(0.6)`, white);
    - the film's shadow (`opacity(0.5)` inline);
    - the eleven `DSFont` roles (`Font.system(.largeTitle, design: .rounded, weight: .bold)` and so on).
  - System colours: `background`, `surface` and `textPrimary` are `systemGroupedBackground`,
    `secondarySystemGroupedBackground` and `label`.
    - `DSTintContrastTests` measures against the values iOS draws for the first two in standard contrast: light
      `#F2F2F7` and `#FFFFFF`, dark `#000000` and `#1C1C1E`. These are constants inside that test.
    - `label` is black in light mode and white in dark.
- **`swift test` runs on macOS:** there `DSColor`'s system colours are AppKit's, and no test can resolve a UIKit colour
  or a `Font`. Only numbers can be exported.
- **The contract's harness** (`ContractTestSupport`):
  - `Contract.check` writes a file in record mode and compares bytes otherwise.
  - `ContractValues.fractionText` writes a fraction as its 64 bits in hex.
  - The tests' `hex()` writes colours without leading zeros (`#46C4E` for `xp`'s `#046C4E`).
- **Android today:**
  - `:designsystem` is an empty Android library, and `:heroart` depends on it.
  - No module uses Compose, and the version catalog has none.
  - `:localization` generates its resources in the build (ADR-0085), through AGP's variant API.
  - `ContractCoverageTests`, in `:data`, fails on a recorded file that no Kotlin test replays and the pending list
    doesn't name.
- **What Apple documents** (read 2026-11-29):
  - `Font.system(_:design:weight:)` takes optional `design` and `weight`, from iOS 16.
  - `Font.TextStyle` is `CaseIterable` and `Sendable`. `Font.Weight` and `Font.Design` are `Sendable`.
  - The HIG's Dynamic Type sizes at Large, the default: largeTitle 34, title 28, title2 22, title3 20, headline 17
    (semibold), body 17, callout 16, subheadline 15, footnote 13, caption 12 and caption2 11 points.
- **What Google documents** (read 2026-11-29):
  - **AGP 9:** `variant.sources.kotlin!!.addGeneratedSourceDirectory(task, output)` adds a task's Kotlin output to a
    variant, with built-in Kotlin.
  - **Contrast:** `UiModeManager.getContrast()` (API 34) is "a float in [-1, 1]", 0 being the default contrast. Its note
    says an app needs it "only if your application is doing its own rendering and does not rely on the material
    rendering pipeline". `addContrastChangeListener` is also API 34. minSdk is 33.
  - **Type scale:** Material 3's (`TypeScaleTokens`): headlineLarge 32, headlineMedium 28, titleLarge 22, titleMedium
    16 (medium), bodyLarge 16, bodyMedium 14, bodySmall 12, labelSmall 11 (medium), in sp.
  - **Font scaling:** Android 14 scales fonts up to 200%, along a nonlinear curve for large text. Sizes in sp follow it.
  - **emoji2:** Compose's text resolves emoji through emoji2. `EmojiCompatInitializer` runs through `androidx.startup`'s
    `InitializationProvider` and loads a font from a downloadable-fonts provider in the system image.
- **Rounded fonts:** SF Pro Rounded is licensed for Apple platforms only (ADR-0084, Context). Android has no rounded
  system font. Downloadable fonts need a provider that ADR-0084 §6 rules out.

## Decision

### 1. The source is DesignSystem's numbers
- **Every token becomes a number in `Tokens.swift` or `FilmTokens.swift`,** and the public SwiftUI values read them:
  - `DSGround`: `background` and `surface`, the values iOS's system colours draw in standard contrast. iOS keeps
    drawing the system colours, so Increase Contrast and the elevated level work there as before. Android draws these
    numbers. The contrast tests read them in place of their own constants.
  - `DSText.primary`: `label`'s values, black and white. iOS keeps drawing `label`.
  - `DSHeroInk`: the 22 hero colours as `ColorPair`s. `DSColor.heroGold` and the rest read them, and `HeroArt` doesn't
    change.
  - `DSPhotoLabel`: `ground` black, `groundOpacity` 0.6, `text` white.
  - `DSFilmInk.shadowOpacity`: 0.5.
  - `DSFontSpec` (`style`, `design`, `weight`, SwiftUI's own types) and `DSFontSpecs`, one per role. Each `DSFont` role
    is `.system(spec.style, design: spec.design, weight: spec.weight)`, the same call with the same arguments.
- **`DSTint`, `DSText`'s secondary pair, `DSFilmInk`'s colours and the spacing and radii don't move.**
- **Not exported now:** `DSFilm`'s type and layout ratios. They join the file with Android's film renderer (4.4a),
  which is their first reader.

### 2. The file
- **`contract/design-tokens.json`** is recorded by `ContractDesignTokensTests.recordedTokens`, in `DesignSystemTests`
  (`.serialized`, one writer), through `Contract.check`.
  - A stale file fails `package-tests`, as every recorded file does.
  - Recording is the README's command.
- **Its groups:**

  | Group | Holds |
  |---|---|
  | `ground` | name → pair |
  | `text` | name → pair |
  | `tint` | `colors` (name → pair), `onTint` (pair), `washOpacity` and `ghostOpacity` |
  | `photoLabel` | `ground`, `groundOpacity` and `text` |
  | `heroInk` | name → pair |
  | `filmInk` | `ground`, `text`, `secondaryText`, `legendary`, `boss`, `scrim`, `scrimOpacity` and `shadowOpacity` |
  | `spacing` | name → points |
  | `radius` | name → points |
  | `font` | name → `{textStyle, weight?, design?}` |

- **Its values:**
  - A colour is `#RRGGBB`: six uppercase hex digits, sRGB, opaque.
  - A pair is `{light, dark}`.
  - A fraction is its 64 bits in hex, as everywhere in the contract.
  - Points are whole numbers.
  - A font's names are SwiftUI's (`largeTitle`, `semibold`, `rounded`). A missing `weight` or `design` is the text
    style's own.
- **The checks a missing token can't pass:**
  - The export's tints must be `DSTint.all`, so a new tint can't stay behind.
  - A token that isn't whole, a colour out of range or a font name the export doesn't know fails the test.
  - The other groups are lists in the export, beside which each Swift token enum says so. Review catches a new token
    left out of them.

### 3. Generated in the build, in `:designsystem`
- **The task:** build-logic's `generateDesignTokens`, applied by a `dadsaga.design-tokens` plugin, reads the file. It
  writes `DesignTokens.kt` (package `app.dadsaga.designsystem`) into `:designsystem`'s build directory and adds it to
  every variant's Kotlin sources.
  - Nothing generated is committed.
  - Every build that compiles `:designsystem` runs it, and the root `check` names it.
- **What it writes:** one `object` per group, named as its Swift enum: `DSGround`, `DSText`, `DSTint`,
  `DSPhotoLabel`, `DSHeroInk`, `DSFilmInk`, `DSSpacing`, `DSRadius` and `DSFont` (whose values are `DSFontSpecs` in
  Swift). Its members keep the JSON's names, which are Swift's, so `DSTint.accent` reads the same in both apps.
  - Colours are `Int`s, `0xRRGGBB`, as Swift's `UInt32`s.
  - Pairs are a hand-written `ColorPair(light, dark)`.
  - Fractions are `Double`s, written as a decimal that reads back to the same bits.
  - Points are `Int`s, drawn as dp.
  - Fonts are a hand-written `DSFontSpec(textStyle, weight, design)` over three enums of SwiftUI's names.
  - `DSTint.all` holds the tints the rule applies to.
  - No Compose type: the module gains no library.
- **It is strict:**
  - Inside a name → value group, a new key needs no Android change.
  - An unknown group or field fails the build, as does a value of the wrong kind or a name Kotlin can't compile. The
    failure names the file and this ADR. The pull request that changes the file's shape changes the generator with
    it.
- **Never pending.** Android's values follow the file in the build, so nothing can lag behind it, and ADR-0083 §6's
  list doesn't apply. `ContractCoverageTests` counts the file as read by the build.

### 4. The contrast rules, on both sides
- **Kotlin runs iOS's pairs again on the generated values,** light and dark, in `:designsystem`'s tests, under the
  Swift suites' names:
  - `DSTintContrastTests`:
    - each tint as text on the grounds and on its own wash over them, at 4.5:1;
    - `onTint` on each tint, at 4.5:1;
    - white on the accent, at 3:1;
    - the ghost on its wash, at 2:1 each way, their product under 6.
  - `DSTextContrastTests`: primary and secondary text, both secondary values, on the grounds; the Increase Contrast
    value stronger.
  - `DSFilmContrastTests`: the film's text colours on its ground, and white over a white photo under the scrim, in
    linear light.
- **One pair is new on both sides:** the photo label, white on its ground over a white photo, at 4.5:1 (5.7:1 today).
  Its opacity is exported, so a wrong value has to fail somewhere.
- **The WCAG helper is ported as it is.** A channel's blend rounds half away from zero, as Swift's `.rounded()` does
  (`roundToInt()`, never `kotlin.math.round`). Its own test pins WCAG's known boundary: `#767676` on white passes
  4.5:1 and `#777777` doesn't.

### 5. What Android does with the values, decided now and built in 2.4a
- **Grounds and text:**
  - The grounds are `DSGround`'s.
  - Primary text is `DSText.primary`, and secondary text is `DSText.secondary`.
  - No Material baseline colour stands in for them.
- **Increase Contrast:** `DSText.secondaryIncreased` is drawn while `UiModeManager.getContrast()` is above 0, read on
  API 34 and later and followed through `addContrastChangeListener`. API 33 has no such setting, so it draws the
  standard value.
- **No dynamic colour.** Colours from the wallpaper would replace the tints that the contrast rule and iOS hold.
- **Typography:**
  - Each iOS text style takes the Material 3 role nearest its size at the default text size. A tie goes to the
    smaller size, and of two roles of one size, to the one whose own weight is nearer iOS's:

    | iOS | largeTitle | title | title2 | title3 | headline | body | callout | subheadline | footnote | caption | caption2 |
    |---|---|---|---|---|---|---|---|---|---|---|---|
    | Material 3 | headlineLarge | headlineMedium | titleLarge | titleLarge | titleMedium | bodyLarge | bodyLarge | bodyMedium | bodySmall | bodySmall | labelSmall |

  - The token's weight applies where it names one; otherwise the role keeps its own.
  - Sizes and line heights are the role's, in sp, so the system's font size applies.
- **The system font.** `design: rounded` has no Android counterpart and is dropped. A bundled font would need Greek
  glyphs, its licence in the app, its size and an ADR of its own.
- **Points are dp:**
  - Spacing and radii are drawn in dp.
  - iOS's corners are continuous. Whether Android's are circular or smoothed is 2.4a's.
- **The hero palette stays in `:designsystem`,** as iOS keeps it in DesignSystem (ADR-0032 §5). `:heroart` already
  depends on it. Hero colours are for drawing, never for text (ADR-0033 §5).

### 6. Compose comes with the first components (2.4a)
- **1.5b adds no library.** The theme's values are plain Kotlin, so the stored data, permissions, manifest, Data safety
  answers and privacy pages don't change.
- **The pull request that first draws** adds Compose and Material 3, and with them the theme. It also decides what
  their merged-manifest entries are allowed to do, and changes the allow-list, `docs/play/data-safety.md` and both
  privacy pages (ADR-0083 §7). The entries in question are `androidx.startup`'s provider and emoji2's initializer,
  which asks a downloadable-fonts provider for a font.

## Rejected
- **Committing the generated Kotlin and checking that regenerating changes nothing.** The JSON is already the committed
  copy, and Swift checks it. A second copy would need a Gradle run in every iOS session that touches a token, for drift
  that generating in the build removes (as ADR-0085 §2).
- **Hand-written Kotlin tokens with a replay that compares them to the file.** Every token change on iOS would then
  need an Android hand edit or a pending entry, for a copy a generator makes exactly.
- **Reading the JSON at run time:** a parse at launch, and no names for the compiler to check.
- **One JSON both sides generate from:** iOS would gain a build step or committed generated Swift, against ADR-0084's
  "Swift is the reference".
- **The Compose theme in 1.5b:** it brings Compose's libraries and manifest entries, a privacy decision, into a pull
  request that draws nothing. Nothing would use the theme until 2.4a, and no screen could check it.
- **Material's baseline colours, or dynamic colour, for the grounds and text:** a second set of numbers that iOS's
  rules never measured.
- **iOS's point sizes as sp:** Material's components draw with its type scale, and DadSaga's text would sit beside
  them on another ramp. Each platform's own styles is ADR-0011's rule.
- **A bundled rounded font:** see §5.
- **The hero palette in `:heroart`:** a second generated file in a second module, against iOS's layout.
- **Every group generic, its kind guessed from its values:** shapes like `tint`'s, with its pairs, `onTint` and
  opacities, don't fit, and a strict schema makes a shape change visible.

## Deferred
- **Android PR 2.4a:**
  - Compose and Material 3, with the manifest entries and the privacy changes they bring.
  - The theme: `lightColorScheme` and `darkColorScheme` from the tokens, and `Typography` from §5's table.
  - The contrast level, the corner shapes and the surfaces of sheets. iOS may draw those surfaces at an elevated level,
    which neither side's tests measure.
  - A test that each colour role the theme sets reaches the rule of its pair.
  - Whether `Components.swift`'s sizes join the file.
- **Android PR 2.4b:** how the hero geometry goldens name a colour, and whether `DSHeroInk` gains an `all` by name for
  them.
- **Android PR 4.4a:** `DSFilm`'s type and layout ratios in the file, with the film renderer.

## Verification status
Built in Android PR 1.5b (2026-11-29). Apple's and Google's pages were read the same day.
- `Tools/LaunchLogo` writes the same images after the hero palette moves: `og.png` comes out one level apart in one
  pixel from the committed file, and pixel for pixel the same as `develop` writes it on the same Mac.
- ktlint and detekt don't read the generated file: its font lines are past their 120 characters, and `check` passes.
- The recorded file reads with no violation in build-logic's tests, and the three contrast suites pass on Android's
  generated values.

## Consequences
- **Android's theme can't drift from iOS's numbers.**
  - A token edited on iOS is recorded in the same pull request, and Android's build follows it, with iOS's contrast
    rules run again in Kotlin.
  - A new hero colour, tint, spacing, radius or font role needs nothing on Android. A new group needs the generator, in
    the same pull request.
- **iOS changes no pixel.** `DesignSystem` holds a few more numbers, and `DesignSystemTests` depends on
  `ContractTestSupport`.
- **Android 2.4a is larger:** Compose, its privacy review and the theme wrapper join the first components.
- **On Android, display text isn't rounded,** and body text is 16 sp where iOS's is 17 pt.
- **No privacy change:** no stored field, permission, manifest component, library, Info.plist key or required-reason
  API.
