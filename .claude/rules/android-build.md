---
paths:
  - "android/build-logic/**"
  - "android/**/*.gradle.kts"
  - "android/gradle/**"
  - "android/app/src/main/AndroidManifest.xml"
  - "android/app/manifest-allowlist.txt"
  - "android/**/res/xml/**"
  - "android/contract-pending.json"
  - "android/strings/**"
  - "android/localization/**"
  - "android/designsystem/**"
  - "contract/**"
  - "android/contractreplay/**"
  - "android/*/src/test/**/Contract*"
  - "docs/play/**"
---
# Android: rules the build checks
The build fails when one is broken; this says why and what goes with it.

- **The dependency rule by module** (ADR-0007, ADR-0084 §2) is `ModuleRules.kt` in `android/build-logic`. `:domain` and
  `:application` are pure Kotlin/JVM: no Android plugin, and no library off that file's two lists. A new module or a new
  arrow between two changes that table, and `settings.gradle.kts` with it.
- **The merged manifest** (ADR-0083 §7, ADR-0084 §6): `:app:checkMergedManifest` reads the release build's. A new
  permission, component, `androidx.startup` initializer, `<uses-library>` or `<uses-native-library>` fails it until it
  has a line in `android/app/manifest-allowlist.txt` (ADR-0092 §2), and that line comes with `docs/play/data-safety.md`
  in the same PR. A new stored field or library changes `data-safety.md` too. Both privacy pages (`web/privacy`,
  `web/el/privacy`) change with it only when something they say stops being true or complete (ADR-0115). Nothing allows
  `INTERNET` or a Google service.
- **Cloud backup is off** (ADR-0084 §4): `data_extraction_rules.xml` excludes every domain and has no
  `<device-transfer>` section; the same task checks it.
- **`android/contract-pending.json`** (ADR-0083 §6) is `[]` unless a rule change recorded its goldens before its Kotlin
  port: then one `{"golden": "contract/<path>", "pullRequest": <number>}` per failing golden. In CI, on an
  Android release or hotfix branch and on its pull request, whatever the base, a non-empty list fails `check`, and
  `bundleRelease` fails there and on any bundle signed with the upload key (the Mac's).
- **The contract replay** (`contract/README.md`) is the `Contract…` suites in `android/data/src/test`,
  `android/heroart/src/test` and `android/presentation/src/test`, named as the Swift suites they replay, through the test-only `:contractreplay` module
  (ADR-0093 §6): `ModuleRules` lets a module use it from its tests alone. A module that replays applies
  `dadsaga.contract-replay`. Each replay goes through `ContractReplay.check`, which reads the pending list: a listed
  golden that fails shows as skipped, a listed one that passes fails until it leaves the list, an unlisted one that
  fails fails. `ContractCoverageTests` fails on a file under `contract/` that no Kotlin test replays, the build doesn't
  read (`design-tokens.json`) and the list doesn't name.
- **UI strings** (ADR-0085): `:localization` generates `values/` and `values-el/` in its build directory from the
  Localization and widget catalogs and `android/strings/Android.xcstrings`, under the names in
  `android/strings/names.json` (`android/strings/README.md`). No `<string>` or `<plurals>` is written by hand in any
  module. A shared string that names an Apple product isn't generated: Android says it in its own catalog. Kotlin
  reaches a string through the generated `Strings` (`Strings.tryAgain`, `Strings.questsCount(count)`), a
  `LocalizedText` resolved with `resolve(context.resourcesInAppLanguage())`; detekt refuses an import of
  `:localization`'s `R` (ADR-0096 §2).
- **Design tokens** (ADR-0086): `:designsystem` generates `DSGround`, `DSText`, `DSTint`, `DSHeroInk`, `DSFont` and
  the rest in its build directory from `contract/design-tokens.json`, which a Swift test records; nothing is
  hand-written or committed. A new group or fixed field fails the build until the generator knows it. Its tests run
  iOS's contrast rules again, light and dark.
- **Versions** are exact, in `android/gradle/libs.versions.toml`; the wrapper carries Gradle's SHA-256. To move Gradle,
  run `./gradlew wrapper --gradle-version <v> --gradle-distribution-sha256-sum <sha>` with the checksum gradle.org
  lists.
- Game content is read from `Packages/DadSagaKit/Sources/Data/Resources` in place, never copied into `android/`.

