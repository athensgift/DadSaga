---
paths:
  - "android/*/src/androidTest/**"
  - "android/app/src/main/**"
  - "android/app/build.gradle.kts"
  - "android/build-logic/**/GenerateStrings*"
  - "Packages/DadSagaKit/Sources/SagaMusic/**"
  - "android/data/src/main/**/sagacopy/**"
  - "android/data/src/main/**/persistence/**"
  - "android/data/src/main/**/reminder/**"
  - "android/data/src/main/**/photoanalysis/**"
  - "android/data/src/main/**/*Photo*"
  - "android/designsystem/**"
  - "android/heroart/**"
  - "android/filmkit/**"
  - "android/localization/**"
  - "android/presentation/src/main/**/root/**"
  - "android/presentation/src/main/**/film/**"
  - "android/widget/**"
  - "docs/play/listing/**"
---
# Android: device tests and the emulator
Gradle runs as `android.md` says (source `env.sh` first).

## Instrumented tests
- The instrumented tests of the photo codec and the copy (ADR-0089 §6, ADR-0090 §9, ADR-0091 §8): `check` only
  compiles them. A pull request that changes `AndroidPhotoCodec`, `PixelSize`, `FilePhotoStore`'s save or adopt path, or
  anything in `data/sagacopy` (the copy's writer, reader, format or file), Room's schema or a migration (`data/persistence`,
  ADR-0131 §4), or in `data/reminder` (the weekly notes'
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
  `adb shell am start -n app.dadsaga/app.dadsaga.showcase.ShowcaseActivity`. The reference set puts each of iOS's 34
  PNGs in `contract/hero-art/reference/` beside Android's drawing of the same figure, each on its own appearance's
  ground, to be compared by eye. Dark:
  `adb shell cmd uimode night yes` (`no` back). Font size: `adb shell settings put system font_scale 2.0` (`1.0` back).
  Animations off ("Remove animations"): `adb shell settings put global animator_duration_scale 0` (`1` back); the
  avatars stand still (ADR-0095).
  Raised contrast: Settings → Accessibility → Color and motion → Contrast.
