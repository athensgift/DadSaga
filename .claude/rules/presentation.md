---
paths:
  - "Packages/DadSagaKit/Sources/Presentation/**"
  - "Packages/DadSagaKit/Sources/WidgetPresentation/**"
  - "Packages/DadSagaKit/Sources/HeroArt/**"
  - "Packages/DadSagaKit/Sources/WorldToys/**"
  - "Packages/DadSagaKit/Sources/DesignSystem/**"
  - "Packages/DadSagaKit/Sources/Localization/**"
  - "Widget/**"
  - "App/**"
---
- ViewModels are `@MainActor @Observable`, don't import SwiftUI, and expose display models only: no Domain types in views.
- Colours, spacing and fonts only through `DesignSystem` tokens (`DSColor`, `DSSpacing`, `DSFont`).
- A change to `Tokens.swift` or `FilmTokens.swift` records `contract/design-tokens.json` again
  (`DADSAGA_RECORD_CONTRACT=1 swift test --build-system swiftbuild --filter Contract`), and Android's build follows; a
  new token gets its line in `DesignTokensContract` (ADR-0086).
- UI text: `strings.text("English text")` plus an entry with `el` and `en` (state `translated`, `extractionState: manual`)
  in `Sources/Localization/Resources/Localizable.xcstrings`; plurals as catalog variations (ADR-0027).
- A new key, or a key whose English changes (here or in `Widget/Localizable.xcstrings`), also gives or moves its
  Android name in `android/strings/names.json` in the same PR, unless it names an Apple product; `android-tests` fails
  otherwise and prints the line to add (ADR-0085). A removed key, or one that comes to name an Apple product, deletes
  its entry, and any Kotlin that used it moves in the same PR. Check it with
  `./gradlew :localization:generateStrings -q`, run as `.claude/rules/android.md` runs Gradle.
- After changing how an avatar looks, regenerate the launch image, the website's images and the hero art's reference
  set in `contract/hero-art/reference/` (ADR-0025, ADR-0033, ADR-0094):
  `swift run --package-path Tools/LaunchLogo -Xswiftc -enable-testing LaunchLogo` from the repository root.
