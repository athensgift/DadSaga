---
paths:
  - "android/**"
---
# Android: commands (Done = green)
```bash
# JAVA_HOME (Temurin 21) and ANDROID_HOME (platforms android-36 and android-37.1):
. /Volumes/LionDisk/Projects/DadSaga-planning/spike-swift-android/env.sh
(cd android && mkdir -p build && ./gradlew check -q > build/check.log 2>&1; code=$?
  grep -E "^e: |^w: |^/.*\.kts?:[0-9]+|FAILED|^> |^    |tests completed" build/check.log; exit $code)
```
- Green: exit status 0. `check` is what CI's `android-tests` runs: ktlint, detekt, Android lint and the tests of every
  module, build-logic's own tests, and the checks below.
- Keep command output out of the context: always `-q`, filtered as above. Read `android/build/check.log` only when
  the filtered lines don't explain a failure.
- One check while iterating: `./gradlew :build-logic:test`, `./gradlew :domain:test --tests '*ContentCatalogTests'`
  for a pure module, `./gradlew :data:testDebugUnitTest --tests '*ContractCatalogTests'` for an Android one,
  `./gradlew :app:checkMergedManifest`, `./gradlew :domain:checkModuleDependencies` (the root `check` runs it, a
  module's own `check` doesn't), `./gradlew :heroart:testDebugUnitTest --tests '*ContractHeroArtTests'` for the hero
  art's replay, `./gradlew :contractreplay:test` for the pending list and the coverage. Run the whole `check` once
  before the PR.
- The instrumented tests of the photo codec and the copy (ADR-0089 §6, ADR-0090 §9, ADR-0091 §8): `check` only
  compiles them. A pull request that changes `AndroidPhotoCodec`, `PixelSize`, `FilePhotoStore`'s save or adopt path, or
  anything in `data/sagacopy` (the copy's writer, reader, format or file) or in `data/reminder` (the weekly notes'
  alarms, channel and calendar) or in `data/photoanalysis` (the film's photo analyzer, ADR-0121 §6) also runs
  `./gradlew :data:connectedDebugAndroidTest -q` with `spike36` booted (below), and its description gives the result.
  So does one that changes `:designsystem`'s components or theme, with
  `./gradlew :designsystem:connectedDebugAndroidTest -q` (ADR-0092 §6), and one that changes `:heroart`'s renderer,
  its avatars (`HeroAvatar`, `ChildAvatar`, the cheer) or their builders, with
  `./gradlew :heroart:connectedDebugAndroidTest -q` (ADR-0093 §7, ADR-0094 §6). One that changes `:filmkit`'s writer, painter, pacing,
  sequencing or music runs `./gradlew :filmkit:connectedDebugAndroidTest -q` with only `spike36` connected (or `ANDROID_SERIAL`
  set to it), the read-back of every frame of the golden's longest film and of its sound, about three minutes
  (ADR-0118 §6, ADR-0119 §6). A phone is
  measured with `FilmMeasurementTests` (its comment has the command) in the test's own package, never the app's. One that changes the strings'
  generator, `names.json`'s format, `LocalizedText`'s resolver or `resourcesInAppLanguage` runs `./gradlew :app:connectedDebugAndroidTest -q`, the
  read-back of every string (ADR-0096 §10); so does one that changes how `MainActivity` takes a link (ADR-0113 §8) or
  `WidgetAlarms`, and one that changes `BundledMusic`, the tracks' folder in `:app`'s assets or its `noCompress`, for
  the film made with each bundled track (ADR-0121 §6), or the music's preview or `SharedFileProvider` (ADR-0123 §12). The analyzer is measured on a phone with
  `PhotoAnalysisMeasurementTests` (its comment has the command), in the test's own package. One that changes `:widget`'s views or its Glance widget runs
  `./gradlew :widget:connectedDebugAndroidTest -q` (ADR-0114 §11).
  One that changes the root (`presentation/root`) or `LocalizedText.text()`, or the film's renderer, cards, photo
  loader, sheet, player or save (`presentation/film`, ADR-0122 §8, ADR-0123 §12), runs
  `./gradlew :presentation:connectedDebugAndroidTest -q` with
  `spike36` (ADR-0096 §10). A whole film is measured on a phone with `SagaFilmMeasurementTests` (its comment has the
  command), in `:presentation`'s test package; `:heroart`'s `ArtStill` runs `:heroart`'s suite.
- A device test presses Back with `rule.pressBack()` (`presentation/src/androidTest/.../shared/PressBack.kt`), never with
  an injected key (`sendKeyDownUpSync`, Espresso's or UiDevice's `pressBack`): the system gives that key to whichever
  window holds its focus.
- Frozen with Android 1.0 (ADR-0083 §4, ADR-0088 §6, ADR-0089 §8, ADR-0090 §8): Room's schema `1.json`, the store
  1.0 wrote (`data/src/test/resources/store/v1/DadSaga.db`), the copy's fixture `sagacopy/v1/copy.zip` and the
  names in `FrozenNamesTests`, each pinned by a test. None is recorded again: a change to the store is version 2
  with a `Migration`, to the copy format 2 with a fixture of its own, to a name a migration of the file.
- The strings: `./gradlew :localization:generateStrings` (output in `android/localization/build/generated/strings/res`,
  `Strings.kt` in `…/strings/kotlin`;
  on a failure, `names.json` with a name suggested for every key that has none is in
  `android/localization/build/tmp/generateStrings/names-suggested.json`).
- The design tokens: `./gradlew :designsystem:generateDesignTokens` (output in
  `android/designsystem/build/generated/designTokens/kotlin`).
- The launcher icon and the launch's ground: `./gradlew :app:generateLaunchResources` (output in
  `android/app/build/generated/launch/res`), from iOS's `App/Resources/AppIcon.icon` and the design tokens. When iOS's
  icon changes, Play's is drawn again too (`docs/play/listing/README.md`).
- Formatting: `./gradlew ktlintFormat` (and `./gradlew -p build-logic ktlintFormat` for build-logic), then read the
  diff.
- The tools on the Mac are the Swift-SDK spike's leftovers, in the folder `env.sh` is in: the JDK, the Android SDK and
  the emulator. Don't download another copy. Gradle comes from the wrapper. Every module compiles against
  `platforms;android-37.1`, which Compose 1.13 requires (ADR-0092 §1); a new SDK package goes into that SDK with its
  own `sdkmanager`.

- **Compose** (ADR-0092 §1, kept by review, not the build): a module that draws applies `dadsaga.compose`, which
  brings the Compose BOM; it names Compose's artifacts without versions. No `material-icons`, `ui-tooling` or
  Robolectric: icons are Material Symbols drawables, and components are drawn in the debug build's showcase.

## Rules the build checks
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
  Android release branch and on its pull request into `develop`, a non-empty list fails `check`.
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

## The emulator (`ui-check-android`)
- The one virtual device is `spike36` (Android 16, API 36, Google APIs, arm64). Never create another.
  ```bash
  . /Volumes/LionDisk/Projects/DadSaga-planning/spike-swift-android/env.sh   # every new shell: adb, emulator, the JDK
  export ANDROID_AVD_HOME=/Volumes/LionDisk/Projects/DadSaga-planning/spike-swift-android/avd
  emulator -avd spike36 -no-snapshot-save &
  adb wait-for-device
  ```
- One instrumented run or `ui-check-android` at a time on `spike36`: each run installs its module's test package and
  starts its own activities, so a second one at the same time kills the first's process or takes its window. A session
  that shares the emulator asks the others first and says when it is done. A failure seen while another run was
  going on is run again alone before anyone chases it.
- Build and install, in a shell that has sourced `env.sh`: `(cd android && ./gradlew :app:installDebug -q)`.
- The app (ADR-0096 §11):
  ```bash
  adb shell am start -n app.dadsaga/.MainActivity                 # launch
  adb shell am start -n app.dadsaga/.SampleFamilyActivity         # debug only: a sample family unless one is stored, then the app
  adb shell am start -n app.dadsaga/.PinWidgetActivity            # debug only: the launcher's dialog that places the widget
  adb shell cmd locale set-app-locales app.dadsaga --locales el   # Greek (en: English); with no --locales, the system's again
  adb shell wm size 2560x1600 && adb shell wm density 320         # a wide window: the rail (`wm size reset`, `wm density reset`)
  # The calm screen, by the real path: with the app stopped, the store's folder aside and a file that isn't a database.
  adb shell am force-stop app.dadsaga
  adb shell "run-as app.dadsaga sh -c 'mv databases databases.kept && mkdir databases && yes B | head -c 4096 > databases/DadSaga.db'"
  adb shell "run-as app.dadsaga sh -c 'rm -r databases && mv databases.kept databases'"   # put it back
  ```
  `set-app-locales` works without a locale config.
- The debug build's showcase, with no launcher entry, draws the family moving, the heroes, the children, the reference
  set, then the design system (ADR-0092 §7, ADR-0093 §7, ADR-0094 §5, ADR-0095):
  `adb shell am start -n app.dadsaga/app.dadsaga.showcase.ShowcaseActivity`. The reference set puts each of iOS's 20
  PNGs in `contract/hero-art/reference/` beside Android's drawing of the same figure, each on its own appearance's
  ground, to be compared by eye. Dark:
  `adb shell cmd uimode night yes` (`no` back). Font size: `adb shell settings put system font_scale 2.0` (`1.0` back).
  Animations off ("Remove animations"): `adb shell settings put global animator_duration_scale 0` (`1` back); the
  avatars stand still (ADR-0095).
  Raised contrast: Settings → Accessibility → Color and motion → Contrast.
