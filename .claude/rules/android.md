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
- Frozen with Android 1.0 (ADR-0083 §4, ADR-0088 §6, ADR-0089 §8, ADR-0090 §8): Room's schema `1.json`, the store
  1.0 wrote (`data/src/test/resources/store/v1/DadSaga.db`), the copy's fixture `sagacopy/v1/copy.zip` and the
  names in `FrozenNamesTests`, each pinned by a test. None is recorded again: a change to the store is version 2
  with a migration, to the copy format 2 with a fixture of its own, to a name a migration of the file. Version 2
  (`2.json`) and format 2 (`sagacopy/v2`) change in place until a 1.1 build is sent to Play (ADR-0131 §4, §5).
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

Two more rules load with their files: `android-device.md` (instrumented tests and the emulator `spike36`) and
`android-build.md` (what the build itself checks: modules, manifest, contract, strings, tokens, versions).
