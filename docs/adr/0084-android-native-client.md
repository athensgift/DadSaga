# ADR-0084: Android as a native Kotlin and Compose client, checked against the Swift core through a shared contract

**Status:** Accepted (2026-11-29, by the owner, in its PR, #129, the same PR as ADR-0083). Proposed on 2026-11-28 and
revised the same day. On accepting it the owner decided that the film spike, which waits for the mid-range phone, no
longer comes before acceptance: it decides only whether the film is in Android 1.0 (§1).
Changed by ADR-0121 (§3's music row: the tracks are `:app`'s assets, read in place and stored uncompressed; the Data
layer's photo analyzer is `FaceDetectorPhotoAnalyzer`) and ADR-0122 (§7, Film: the opening's family is `:heroart`'s art drawn
still with no composition, the other cards `Canvas` and `StaticLayout`; §3's film-timing row: the golden also holds each clip's
glide and the music's fade, and `saga-film-camera.json` records the camera; `:presentation` may test with
`:contractreplay` and `:data`) and ADR-0123 (§7, Film: the film stops when `ProcessLifecycleOwner` stops, after its delay, and
not for a rotation, with no foreground service; "never stored" has one exception, a film the dad saves to `Movies/DadSaga`
with "Save to gallery").

The architect drafted it for the owner's first Android analysis (roadmap Phase 5: "Android (native or KMP)"); the
analysis is `android-plan.md`, in the owner's planning notes, outside this repository. It folds in:
- the owner's answers of 2026-11-28;
- his answers on the repository (ADR-0083);
- an independent review of the first draft.

What the owner decided:
- **Copies:** Android's copy of the saga is a format of its own. iOS's Apple Archive `.dadsaga` stays exactly as it is,
  and no copy moves between the two platforms.
- **Timing:** Android work starts now, not after iOS 1.0. Content ids freeze with the first store release of either app
  (ADR-0083 §4).
- **Scope:**
  - Android 1.0 ships with the film.
  - Android comes before iOS co-op.
  - The fold postures come after Android 1.0.
- **Identity and versions:**
  - applicationId `app.dadsaga`; minSdk 33.
  - Cloud backup is off; device-to-device transfer is left on but not promised.
  - `major.minor` is shared with iOS and the patch is Android's own; tags are `android/v<version>` (ADR-0083).
- **Spikes:** both one-day spikes run. The Swift SDK one ran before this ADR was accepted. The film one runs when the
  mid-range phone arrives, before the film's first PR (Phase 4).
- **Devices:** the emulator and a mid-range phone, no foldable.
- **Repository:** one repository (ADR-0083).

Nothing was built before the owner accepted this ADR. It changes:
- **ADR-0002** (Consequences): Android is a native client in Kotlin. The Swift Domain is the reference its rules are
  checked against; it isn't shared through KMP.
- **ADR-0003:** an `android/` Gradle project beside `DadSagaKit`, its layers as modules.
- **ADR-0004:** on Android, no `INTERNET` permission, no Google Play services and no cloud backup. "Optional sync will
  use the user's own iCloud" holds for iOS only.
- **ADR-0005:**
  - Android reads the same JSON in place.
  - Both validators reject the same invalid fixtures.
  - The checks that only the bundled-content tests make move into `ContentValidator`.
- **ADR-0007:** the same layers as Gradle modules, with `AppContainer.kt` as Android's composition root.
- **ADR-0011:** Android uses Material 3, not Liquid Glass. Until the fold postures come (§5), its screens adapt by window
  size only.
- **ADR-0023:** the widget is a Glance app widget in the app's own process.
- **ADR-0024:** on Android the weekly note goes through WorkManager:
  - on a channel that shows no badge;
  - at the same wall-clock times as on iOS, four weeks ahead and then silence;
  - scheduled again when the time zone changes.
- **ADR-0027:** the three string catalogs generate Android's strings under stable resource names. Android-only text
  lives in a catalog of its own.
- **ADR-0036, ADR-0047:**
  - On Android the film is drawn with `MediaCodec` and `Canvas`, its look and timings taken from the contract.
  - Only the platform's face detector looks at the photos: no rating, no child/adult classification, no saliency.
- **ADR-0051:** Android's Data safety answers, its Health apps declaration and the Play description's medical
  disclaimer live in `docs/play/`. ADR-0083 §7 makes them change with both privacy pages.
- **ADR-0057:** Android's copy of the saga is a format of its own. No copy moves between iOS and Android, and iOS's copy
  doesn't change.
- **ADR-0065:** co-op through CloudKit is iOS only, so a family can't be shared between iOS and Android. It comes after
  Android 1.0.
- **ADR-0066:** on Android too, a wide or unfolded window is one column.

## Context
- **What exists.** The iOS app runs entirely on the device: SwiftData `SchemaV1`, photos in the App Group, bilingual JSON
  content, three string catalogs, a code-drawn hero, a film drawn frame by frame, a widget, one weekly notification and
  a `.dadsaga` copy. It is about 30,000 lines of Swift and 1,400 tests.
  - Domain (about 2,600 lines, 224 tests) imports only Foundation.
  - Application (about 2,500 lines, 220 tests) imports only Domain.
  - The sync core (about 3,800 lines) ships unwired (ADR-0067, ADR-0081).
- **What already speaks of Android:**
  - ADR-0002: "Android comes later as a separate client. Domain rules are kept pure so they can be ported or shared
    (e.g. via KMP)."
  - ADR-0005: "The JSON is the single source for both iOS and the future Android client."
  - ADR-0007: the layers exist so that moving from iOS to Android doesn't rewrite the core.
  - ADR-0020: a future Android client must read the schema's optional fields.
- **Nothing has shipped, and nothing has to be frozen to start** (ADR-0060).
  - The spikes and Phase 1 port rules and content as they are on `develop`.
  - Every later rule change reaches Android through ADR-0083 §6: in the same PR, or as a pending golden that blocks
    Android's release.
  - Content ids freeze at the first store release of either app.
- **Rules a port can get wrong silently**, each found in the code:
  - **Uppercase UUID strings.** `WeeklyQuest.rank` hashes `childID.uuidString`, and `SagaOccasions.idPrefix` builds
    `"\(childID.uuidString)/"`. Both are uppercase in Swift; Kotlin's `UUID.toString()` is lowercase.
  - **UUID ordering.** `Timeline` breaks ties on date by comparing `uuidString`s, and so does `ProfileRecord`'s child
    order. Java's `UUID.compareTo` compares two signed `long`s, which isn't the same order.
  - **Rounding.** `SagaStoryboard` and the film's frame counts use Swift's `.rounded()`, which rounds half away from
    zero. Kotlin's `round()` rounds half to even, and `roundToInt()` rounds half up.
  - **Weekday numbers.** `WeeklyReminder.weekday` counts 1 = Sunday … 7 = Saturday, as `Calendar` does.
    `java.time.DayOfWeek` counts 1 = Monday … 7 = Sunday.
  - **The first day of the week** comes from the phone's region. On Android, a per-app language changes the app's
    default locale, so it must be read from the system's locales, not the app's.
  - **Reminders.** `WeeklyReminderUseCases.weeksAhead` is 4: four notes are scheduled ahead, then nothing until the app
    opens. Each note is due at a wall-clock time, which a fixed 7 × 24 h step misses across DST.
  - **Ages and authors.** Ages are counted on the Gregorian calendar, with floor division on negative days. A partner's
    entries count for no one on a dad's phone (ADR-0065 §3).
- **What Google documents (checked 2026-11-28):**
  - *Target API:* new apps and updates must target API 36 since 31 August 2026.
  - *Data safety:*
    - The form is required of every app, even one that collects nothing, with a privacy-policy link.
    - "Collect" means sending data off the device.
    - Data processed only on the device isn't disclosed, and a transfer the user starts himself isn't sharing.
  - *Health apps declaration:* required of every app. Its categories include "Medical Reference and Education" and
    "Emergency and First Aid", and "Medical Device Apps" for regulated ones.
  - *Health Content and Services:*
    - A health app that isn't a regulated device "must include a clear disclaimer in their app description" that it
      "is not a medical device and does not diagnose, treat, cure, or prevent any medical condition".
    - Apps "must also remind users to consult a healthcare professional".
  - *ML Kit:* even with bundled models, it sends device information, the package and version, and performance metrics
    to Google.
  - *`android.media.FaceDetector`* (API 1, not deprecated) finds faces on the device.
  - *Media3 Transformer* can't yet cross-fade.
  - *Folds:* `collectFoldingFeaturesAsState()` and `currentWindowAdaptiveInfoV2().windowPosture` report the tabletop
    and book postures.
  - *Auto Backup:*
    - It is on by default: up to 25 MB, to Google Drive.
    - `data-extraction-rules` set `<cloud-backup>` and `<device-transfer>` apart.
  - *16 KB pages:* from 1 February 2027, updates whose native libraries don't support 16 KB page sizes can't be
    released. Kotlin- and Java-only apps already comply, and AGP 8.5.1 or later aligns by default.
  - *Developer verification* is worldwide in 2027. Organizations need a D-U-N-S number.
  - *Closed testing:* the 12-tester, 14-day test is for personal accounts created after 13 November 2023.
  - *Trader status:* the EU Digital Services Act status is declared in the Play Console.
- **What Swift.org and JetBrains document:**
  - Swift 6.3 (March 2026) brought the first official Swift SDK for Android. In December 2025, Java interoperability was
    still being worked on and tests on an emulator were "underway".
  - Kotlin's Swift export is Alpha (Kotlin 2.4).
  - Skip has been open source since January 2026.
- **CloudKit is Apple-only.** `CKSyncEngine` and the share APIs exist only there, and ADR-0065 puts every field in
  `encryptedValues`.
- **SF Symbols and SF Pro** are licensed for Apple platforms only.
- **ADR-0006 rules out pressure:** XP only for the dad's actions, nothing lost, no streaks, no deadlines, one gentle
  weekly note, no badges.

## Decision

### 1. When, and in what order
1. **Two one-day spikes, with no merge.** The Swift SDK spike ran before this ADR was accepted, and its numbers are in
   the verification status. The film spike waits for the mid-range phone. It doesn't hold up acceptance or Phases
   1–3: it runs before the film's first PR (Phase 4), its numbers go into `docs/ROADMAP.md`, and it decides only
   whether the film is in Android 1.0.
   - **The film**, with `MediaCodec` and `lockHardwareCanvas` on the emulator and the mid-range phone: a 90-second
     1080 × 1920 film with music.
     - **Go:** under 2× the film's length to make it, a peak memory under 400 MB, and no thermal throttling the system
       reports during the 90 seconds.
     - **Otherwise no-go:** the film leaves Android 1.0, and the plan is revisited in a new ADR.
     - The owner may set other thresholds before the spike.
   - **The Swift SDK for Android:** `Domain` built for Android, then measured:
     - the AAB's size;
     - one call through JNI;
     - whether its `.so` files are 16 KB-aligned.

     If it is good enough, a later ADR may swap `:domain` for the Swift one under the same contract.
2. **ADR-0083 and this ADR are accepted, in one PR** (#129, 2026-11-29).
3. **Android Phases 1–5 lead to Android 1.0, with the film.** Phase 1 starts on the `develop` of the day; nothing has to
   be frozen.
4. **iOS co-op** follows (ADR-0065, PRs 5 and 6).
5. **The fold postures on Android** come last (§5).

No iOS production code changes for Android. iOS gains test-only contract exports, the validator taking the tests'
checks, docs, CI and the web pages.

### 2. A native client in Kotlin
- **Stack:** Kotlin, Jetpack Compose with Material 3, Room, DataStore, WorkManager, Glance, `MediaCodec`/Media3 and
  WindowManager.
- **No KMP, no Skip, no cross-platform UI.**
- **applicationId `app.dadsaga`**, permanent once published. **minSdk 33, targetSdk 36.**
- **Modules, with the dependency rule enforced by module** (ADR-0007):
  - `:domain` and `:application` are pure Kotlin/JVM: the standard library, coroutines and `java.time` only.
  - `:data`, `:presentation`, `:designsystem`, `:heroart`, `:filmkit` and `:widget`.
  - `:app` holds `AppContainer.kt`, with constructor injection and no Hilt.
  - View models expose display models only.

### 3. The Swift core is the reference, and a contract keeps the two in step
Swift tests write the contract in record mode and check it otherwise, in `.serialized` suites. Kotlin tests replay it.
How a rule change reaches Android is ADR-0083 §6: in the same PR, or listed in `android/contract-pending.json`, which
blocks Android's release.

| Shared | Source | Android | Check |
|---|---|---|---|
| Content | `Packages/DadSagaKit/Sources/Data/Resources/*.json` | Gradle `srcDir`, read in place | Kotlin loads the real files; both validators reject the files in `contract/content/invalid/`, each with its expected error |
| Rules | `Domain` and the Application queries | `:domain`, `:application` | `contract/rules/*.json` run on **a frozen fixture catalog** in `contract/catalog/`, so a card edit never re-records them. The inputs and expected outputs of every query: hand-written and seeded scenarios, weeks starting Monday and Sunday, a DST zone, and each trap in Context. Plus **one cheap smoke golden on the bundled content**, recorded again when cards change |
| UI strings | the three catalogs: `Localization/Resources/Localizable.xcstrings`, `Widget/Localizable.xcstrings`, `App/Resources/InfoPlist.xcstrings` | generated `strings.xml` (`values`, `values-el`) and `<plurals>`, under **stable resource names** kept in `android/strings/names.json` (the keys are English sentences); `android/strings/Android.xcstrings` for Android-only text | a key without el or en fails the build; a key without a name fails the build; a shared string naming iPhone, iOS, App Store, AirDrop, Files or iCloud can't be used from Android |
| Tokens | `Tokens.swift`, `FilmTokens.swift` | `contract/design-tokens.json` → generated Kotlin | a stale export fails the Swift test |
| Hero and children | `HeroArt` | Compose port | `contract/hero-art/geometry/*.json`: the shapes' frames, offsets and rotations per look and pose, written by a Swift test and compared exactly. A small pairwise set of reference PNGs, rendered by `Tools/LaunchLogo`, is checked by eye |
| Film timing | `FilmTimeline`, `SagaPacing` | `:filmkit` | timing goldens per storyboard, the rounding included |
| Links | `AppLink` | port | `contract/links.json` |
| Music, icon | `SagaMusic/Resources`, `AppIcon.icon/Assets` | Gradle assets, vector drawables | every track outlasts the longest film (ADR-0052) |

- Kotlin suites keep the Swift suites' names.
- A card change needs nothing on Android but the smoke golden.

### 4. The store, photos and copies on Android
- **Room v1** holds `SchemaV1`'s meaning: the profile with its id, children with `isRemoved`, events with an author,
  the outfit, and an `event_photo` table in order.
  - The exported schema is committed.
  - There is no destructive fallback.
  - A failed open shows the calm "couldn't open" screen and touches nothing (ADR-0026 §1).
  - There is one writer (ADR-0068).
  - It changes in place until Android's first Play production release (ADR-0083 §4).
- **Photos:**
  - kept in `filesDir/MomentPhotos/<UUID>.jpg`, as JPEG at 82, with EXIF applied when decoded;
  - up to five from the Photo Picker; `TakePicture` writes to our own `FileProvider`, so the app needs no camera
    permission;
  - the orphan sweep runs at launch.
- **The copy is Android's own.**
  - A ZIP holds a manifest, `saga.json`, the photos and SHA-256 checksums, with a `kind` and a `formatVersion` of its
    own, written and read with `java.util.zip`.
  - It is shared through `ACTION_SEND` and `FileProvider`, and opened through `ACTION_OPEN_DOCUMENT`.
  - Every older Android format is read; a newer one is refused (as ADR-0057 §3–§4).
  - An iOS copy, recognised by its first bytes, is refused with a calm sentence saying it was made on an iPhone.
  - iOS doesn't change. It doesn't read Android's copy.
- **Backup:**
  - `<cloud-backup>` excludes everything.
  - Device-to-device transfer stays, but nothing promises it.
  - Export and import is the promised way.

### 5. The fold postures come after Android 1.0
- Until then, screens adapt by window size class: compact, or one readable column (ADR-0066).
- View states stay free of layout, so that a later phase adds arrangements for the tabletop and book postures, not new
  state.

### 6. Privacy on Android
- **What the app doesn't have:** no `INTERNET` permission, no Google Play services, ML Kit, Firebase or Play Core.
- **CI** fails if the merged manifest gains `INTERNET` or a `com.google.android.gms` component.
- **Data safety:** "No data collected, no data shared". The answers live in `docs/play/data-safety.md` from Android's
  first PR.
  - Every Android PR that changes what the app stores, asks for or links updates that file and both privacy pages
    (ADR-0083 §7).
  - Phase 5 checks the pages; it doesn't write them.
- **Health apps declaration:** "Medical Reference and Education" is recommended, and "Emergency and First Aid" only if
  the first-aid cards count. The owner confirms in the Console.
- **The Play description** carries Google's disclaimer in el and en: not a medical device, does not diagnose, treat,
  cure or prevent any condition. It also says to ask the child's doctor, in the calm words the cards use. The text
  lives in `docs/play/`.
- **The privacy pages** get an Android section: no internet, no Google services, cloud backup off, the notification
  permission. The support pages say a copy can't move between an iPhone and an Android phone.

### 7. Platform parts
- **Film:**
  - Frames are drawn on the encoder's `Surface` with `lockHardwareCanvas()`: Ken Burns, cross-fades in our own frames,
    and cards drawn with `Canvas` and `StaticLayout`.
  - `MediaMuxer` writes them, and the music is mixed afterwards.
  - The film is never stored. It stops when the app leaves the screen.
- **Weekly note:**
  - The same rule as iOS: four notes ahead, each at its wall-clock time.
  - Times are computed with `ZonedDateTime` in the phone's zone, so DST doesn't move them. One-time WorkManager work runs
    per note.
  - The channel has `setShowBadge(false)`.
  - `POST_NOTIFICATIONS` is asked for only when the dad turns the reminder on.
  - The notes are scheduled again on `ACTION_TIMEZONE_CHANGED`.
  - The stored weekday keeps iOS's 1 = Sunday numbering, and is mapped to `DayOfWeek` in one place.
  - The first day of the week comes from the system's locales.
- **Widget:** Glance, small and medium, with a child chosen per widget.
- **Look:** Material 3 with DadSaga's tints and hero palette from the tokens, Material Symbols and the system font.
- **Settings:** the per-app language through `LocaleManager`, night mode, `HapticFeedback`. With animations off, the
  avatars and the film's photos stay still.

### 8. Co-op
- Co-op stays on CloudKit and iOS (ADR-0065) and comes after Android 1.0. Android 1.0 has no sync.
- Co-op on Android would need a transport that isn't CloudKit. That would be its own ADR, changing ADR-0004.

### 9. CI, releases and the agents
- **Branches, tags, the required checks and the scope step** are ADR-0083's.
- **`android-tests`** runs on `ubuntu-latest` with a pinned JDK and Gradle, the wrapper checksum verified. It runs:
  - ktlint and detekt;
  - every JVM and Robolectric test;
  - the contract and its pending list;
  - the strings generator;
  - the merged-manifest check.
- **`android-release-build`** runs `bundleRelease` with R8, unsigned, and checks the native libraries' 16 KB alignment.
- **Releases:**
  - The AAB is built and signed on the Mac with the upload key, and Play App Signing holds the app key. CI holds no
    keys.
  - versionName is the shared `major.minor` with Android's own patch. versionCode only goes up.
  - Builds go to internal testing, then closed testing, then production.
  - `docs/RELEASE-android.md` holds the steps.
- **The Play Console organization account** is started now, in parallel with Phase 1. It needs the company's D-U-N-S
  number, verification and the EU trader status.
- **Agents (ADR-0083 §8):**
  - `.claude/rules/android*.md`, for `android/**`, hold the commands and rules.
  - `reviewer-android` reviews every Android PR.
  - `ui-check-android` draws every Android UI change on the emulator.

### 10. Where the code goes
| Layer | Android adds | iOS changes |
|---|---|---|
| Domain | `:domain`, its tests ported | a contract export suite in `DomainTests` |
| Application | `:application`: use cases, ports, fakes | contract queries in `ApplicationTests` |
| Data | Room v1, repositories, `FilePhotoStore`, DataStore, Android's copy, the reminder scheduler, `PlatformPhotoAnalyzer`, bundled music | `ContentValidator` takes the checks only the tests made |
| Presentation | view models, view states, Compose views, the film renderer | none |
| WidgetPresentation / widget | the presenter port; the Glance widget | none |
| DesignSystem, HeroArt | a theme from the tokens; Compose avatars | the tokens export; the geometry export; `Tools/LaunchLogo` renders the reference set |
| App | `AppContainer.kt`, the manifest, `data-extraction-rules` | none |
| CI, docs, web | `android-tests`, `android-release-build`, `docs/play/`, `docs/RELEASE-android.md` | both privacy and support pages, PR by PR; README and ROADMAP |

The order and the roughly 55 PRs are in `android-plan.md` §5.

## Rejected
- **KMP with the core shared by iOS:**
  - it rewrites iOS's Domain and Application (about 5,000 lines, 440 tests);
  - Swift 6 code would call a Kotlin/Native framework whose Swift export is Alpha;
  - Gradle would join the iOS build.
- **KMP for Android only:** this same decision, with structure nothing uses.
- **Skip for the whole app:**
  - SwiftData, WidgetKit, AVFoundation, Vision, Liquid Glass and the fold reader need Android code anyway;
  - the iOS code would gain `#if os(Android)` branches.
- **The Swift core on Android through the official SDK, now:**
  - a bridge for about 50 use cases and 15 ports is open-ended;
  - Java interop and tests on a device are still maturing.

  The spike measures it, so it isn't closed for good.
- **Flutter, React Native, Compose Multiplatform UI:** both UIs would be rewritten, or iOS would lose SwiftUI.
- **One copy format for both platforms** (a shared ZIP, or Android reading Apple Archive): the owner keeps the iOS copy
  as it is, and Apple Archive isn't documented for third parties.
- **Rule goldens on the bundled content alone:** every card edit would record them all again and hide rule changes in
  the noise. They run on a frozen catalog instead, plus one smoke golden on the bundled content.
- **Hero art compared only as images:** a large matrix of PNGs, and pixel tolerance hides small geometry errors. The
  geometry goldens are exact, and a few images are checked by eye.
- **ML Kit for the film's photos:** it sends usage metrics to Google (ADR-0004).
- **A separate repository:** see ADR-0083.
- **Auto Backup to Google Drive:** its 25 MB limit would bring the store back without its photos, and the data would
  leave the phone without the dad's act.
- **The fold postures in Android 1.0:** there is no foldable to check them on (§5).
- **CloudKit Web Services for co-op on Android:** no `CKSyncEngine`, no pushes, and an unproven share flow.

## Deferred
- The fold postures (§5).
- Rating, child/adult and saliency for the film on Android, from an on-device model shown to send nothing.
- Opening a copy file with DadSaga directly (an intent filter).
- Moving a saga between iOS and Android. It needs a format both read, so it would be an ADR of its own.
- Co-op on Android (§8).

## Verification status
Not built. Google's, Swift.org's and JetBrains' pages were read on 2026-11-28.

**The Swift SDK for Android spike** (§1; 2026-11-28, Swift 6.4.3, NDK r30, emulator API 36 arm64):
- `Domain` builds for Android unchanged.
- A raw JNI call works: about 2 µs per call, and the library loads in about 30 ms.
- The `.so` files are 16 KB-aligned (ELF `LOAD` segments 0x4000, `zipalign -P 16` passes).
- Cost: with Foundation as `Domain` uses it, +52 MB per ABI, of which ICU is 34 MB. That is about +23 MB to download
  and +61 MB installed on arm64. With `FoundationEssentials` it is +11.5 MB (4.4 MB compressed), but that needs three
  changes to iOS's `Domain`.
- The bridge for the use cases (structs, collections) was not measured.

Verdict: workable, but not now. The decision for native Kotlin stands. A later ADR may revisit it once swift-java
matures and `Domain` moves to `FoundationEssentials`.

**The film spike** (§1): pending. It waits for the mid-range phone, so its go/no-go numbers aren't here yet. They go
into `docs/ROADMAP.md` when it runs, before the film's first PR.

To check:
- in the Play Console: whether it exempts organization accounts from the closed test, the Health apps category and the
  trader status;
- `ImageDecoder`'s EXIF handling;
- the first day of the week under a per-app language on a real phone;
- on the emulator and the mid-range phone:
  - every screen in Greek and English, with TalkBack, at 200% font;
  - a 90-second film;
  - an iOS copy refused calmly;
  - four reminders across a DST change.

## Consequences
- **A dad on Android** gets the same game, cards, titles and film, and nothing leaves his phone. Switching between an
  iPhone and an Android phone means starting over: no copy moves between them, and the support pages say so.
- **Every rule is written twice**, and the contract makes the second copy prove it agrees. A rule change ports Kotlin,
  or it lists its goldens and blocks Android's next release. A card change costs Android one smoke golden.
- **iOS changes only in tests, CI and docs.**
- **Ownership:**
  - a second reviewer and ui-check;
  - one more required check;
  - two privacy pages kept for both apps, PR by PR;
  - a Play Console with forms of its own.
- **iOS co-op waits for Android 1.0,** and a family can't be shared between iOS and Android.
- **Foldable owners** get one column on Android until the postures come.
