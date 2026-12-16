# DadSaga's architecture

This file maps how DadSaga is built today, area by area, for whoever is about to change it.
The ADRs in [`adr/`](adr/README.md) decide; this file states each area's current rule and links the ADRs behind it.
A pull request that adds an ADR changing anything here updates this file in the same pull request.

1. [What DadSaga is](#1-what-dadsaga-is)
2. [Layers and modules](#2-layers-and-modules)
3. [Storage and migrations](#3-storage-and-migrations)
4. [The saga copy](#4-the-saga-copy)
5. [Sync and co-op](#5-sync-and-co-op)
6. [The film](#6-the-film)
7. [Content as data](#7-content-as-data)
8. [Progress and the game's rules](#8-progress-and-the-games-rules)
9. [Localization](#9-localization)
10. [UI shell](#10-ui-shell)
11. [Android and the contract](#11-android-and-the-contract)
12. [Privacy declarations](#12-privacy-declarations)
13. [The website](#13-the-website)
14. [Process](#14-process)

"Decided by" lists the ADRs latest first: where a later ADR changed an earlier one, the later one is the rule. An
ADR the index still marks Proposed is listed when the code follows it.

## 1. What DadSaga is

A game for new dads: he records quests, bosses and firsts for his children; the app turns them into a title, a hero,
a timeline and a film. One repository holds the iOS app (`App/`, the widget in `Widget/`, every layer in the SwiftPM
package `Packages/DadSagaKit`, the project generated from `project.yml`), the native Android app (`android/`), the
contract that keeps Android in step with the Swift core (`contract/`), the website (`web/`), the docs (`docs/`) and
the tools that make assets and test cases (`Tools/`). No account, server or analytics: the saga stays on the phone.

The product rules, on both apps and in the content:

- XP comes only from what the dad does: the cards he records.
- No penalties: nothing is lost for what he didn't do. He may delete his own entries.
- No streaks and no milestone deadlines: a card is "ideally from" an age, never late, and no world is locked.
- With two parents (iOS co-op, not in 1.0), each one's XP and title come from their own entries, and nothing compares
  the two.

Decided by: [ADR-0084](adr/0084-android-native-client.md), [ADR-0083](adr/0083-one-repository-two-apps.md),
[ADR-0067](adr/0067-1-0-ships-without-icloud.md), [ADR-0065](adr/0065-partner-co-op-sync.md),
[ADR-0061](adr/0061-map-and-settings-tabs-and-every-world-open.md),
[ADR-0021](adr/0021-undo-and-delete-entries.md), [ADR-0006](adr/0006-no-pressure-game-design.md),
[ADR-0004](adr/0004-offline-first-on-device-data.md).

## 2. Layers and modules

Both apps have the same four layers, with dependencies pointing inward: Domain (entities and rules) ← Application
(use cases and the ports they call) ← Data (the ports' implementations) and Presentation (view models and views).
Only a composition root knows every layer. iOS is SwiftUI on iOS 26, Swift 6 with complete strict concurrency, iPhone
only; Android is Kotlin and Compose with Material 3, minSdk 33, targetSdk 36, compileSdk 37.1.

### iOS

`Packages/DadSagaKit/Package.swift` declares the targets and their only allowed dependencies:

| Target | Depends on | What it holds, and what it may not import |
| --- | --- | --- |
| `Domain` | nothing | Entities and rules. Foundation only; its entities are not `Codable`. |
| `Application` | `Domain` | Use cases and the repository protocols (ports). A file is named by its `URL`, never opened here. |
| `Data` | `Application`, `Domain` | Repositories, DTOs, mappers, the content JSON, SwiftData, Vision. No SwiftUI. |
| `Presentation` | `Application`, `Domain`, `DesignSystem`, `HeroArt`, `Localization`, `FilmKit` | View models and SwiftUI views; draws the film. No `Data`, SwiftData or CloudKit. |
| `DesignSystem` | nothing | Tokens (`DSColor`, `DSSpacing`, `DSFont`) and reusable components. No game knowledge beyond the names of its looks (`boss`, `xp`, `legendary`, the hero's ink). |
| `HeroArt` | `DesignSystem` | The dad and children as descriptions (`ArtNode`) and their one renderer, and the worlds' games' places in plain SwiftUI, with what they share (`Games/`). |
| `WidgetPresentation` | `Application`, `Domain`, `Localization` | What the widget shows. No SwiftUI, no WidgetKit. |
| `Localization` | `Domain` | The UI String Catalog, shared by the app's and the widget's presenters. No SwiftUI. |
| `SagaMusic` | nothing | The film's tracks and `soundtracks.json`; linked by the app only. |
| `FilmKit` | nothing | Writes a film from pictures and music with Apple frameworks; knows no game type. |

`FilmTestSupport`, `ContractTestSupport`, `ContractCatalogSupport` and `ContractDomainSupport` are test support with
no product, so the app never builds them.

The composition roots are `App/DI/AppContainer.swift`, which builds every repository, use case and view model, with
`App/DI/DeviceData.swift` choosing the store, the photo folder, the defaults and the notification scheduler (the real
ones, or empty ones for UI tests); and `Widget/WidgetContainer.swift`, the widget's own, which links `Domain`, `Application`, `Data`,
`DesignSystem` and `WidgetPresentation`, never `Presentation`.

### Android

`android/settings.gradle.kts` includes `:domain`, `:application`, `:data`, `:designsystem`, `:localization`,
`:heroart`, `:filmkit`, `:presentation`, `:widget`, `:app` and the test-only `:contractreplay`. The table in
`android/build-logic/src/main/kotlin/app/dadsaga/buildlogic/ModuleRules.kt` mirrors the Swift targets:

| Module | Kind | May depend on | Its tests may also use |
| --- | --- | --- | --- |
| `:domain` | pure JVM | nothing | |
| `:application` | pure JVM | `:domain` | |
| `:data` | Android library | `:application`, `:domain` | `:contractreplay`, `:filmkit` |
| `:designsystem` | Android library | nothing | |
| `:localization` | Android library | `:domain` | |
| `:heroart` | Android library | `:designsystem` | `:contractreplay` |
| `:filmkit` | Android library | nothing | |
| `:presentation` | Android library | `:application`, `:domain`, `:designsystem`, `:localization`, `:heroart`, `:filmkit` | `:contractreplay`, `:data` |
| `:widget` | Android library | `:application`, `:domain`, `:designsystem`, `:localization` | |
| `:app` | application | every module but `:contractreplay` | |
| `:contractreplay` | pure JVM, test support | nothing | |

`CheckModuleDependencies`, registered by the root project on every module whatever plugins it applies, fails `check`
when a module's kind (read from its plugins) isn't the table's, when it declares a project dependency the table
doesn't allow (a "tests may use" module only from a test configuration), or when a pure module uses a library or files
off its lists: `kotlin-stdlib` and `kotlinx-coroutines-core` for main code, plus `kotlin-test`,
`kotlinx-coroutines-test` and JUnit 5 for tests; the test-support `:contractreplay` may also use the test libraries and
`kotlinx-serialization-json` in its main code. It checks libraries for pure modules only. `CheckModuleList` fails
when `settings.gradle.kts` and the table list different modules.

The composition root is `android/app/src/main/kotlin/app/dadsaga/AppContainer.kt`: plain constructor injection, one
per process, built lazily by `DadSagaApplication`; view models are AndroidX `ViewModel`s exposing one `StateFlow`, made
by the container's factories.

### The path of a feature

A new feature goes Domain → Application (a use case protocol, or Kotlin `fun interface`, with a `Default…`
implementation) → Data → Presentation (view model, view state, view) → the container. Each use case on one app has its
counterpart on the other (Android's `LoadPhotosUseCase` also does iOS's `GetPhotoTakenDateUseCase`). On Android a use
case with more than one member (steps of one operation) is a plain `interface`; ports are interfaces of `suspend`
functions; `:application` names no dispatcher and returns no `Flow`, and a write that has started finishes in
`NonCancellable`. Each screen reads what it shows through a query use case of its own (`GetHomeOverviewUseCase` for home
and the map's counts, `GetTimelineUseCase`, `GetWardrobeUseCase`, `GetHeroChoiceUseCase`, `GetFamilyUseCase`,
`GetSagaFilmUseCase`, `GetWeeklyHighlightsUseCase` for the widget). Progress is recorded one way: through
`ProgressRecorder`, and a note or photos through `EventRecorder`, on both apps. Two pieces of lasting platform storage
sit outside the data layer on purpose: Android's film is saved to the gallery by `:presentation`, and `:widget` keeps
each widget's choice in Glance's own state.

Decided by: [ADR-0125](adr/0125-layering-rule-in-practice.md), [ADR-0123](adr/0123-android-film-sheet.md),
[ADR-0122](adr/0122-android-film-renderer.md), [ADR-0118](adr/0118-android-film-frame-writer.md),
[ADR-0114](adr/0114-android-home-screen-widget.md), [ADR-0096](adr/0096-android-root-and-app-shell.md),
[ADR-0093](adr/0093-hero-art-as-a-description.md), [ADR-0087](adr/0087-android-application-layer.md),
[ADR-0085](adr/0085-android-strings-from-the-catalogs.md), [ADR-0084](adr/0084-android-native-client.md),
[ADR-0046](adr/0046-choosing-the-saga-films-music.md), [ADR-0037](adr/0037-saga-film-drawing-sheet-and-offer.md),
[ADR-0036](adr/0036-saga-video.md), [ADR-0028](adr/0028-screen-queries-and-hero-art-target.md),
[ADR-0027](adr/0027-ui-string-catalog.md), [ADR-0007](adr/0007-clean-architecture.md),
[ADR-0003](adr/0003-modular-spm-and-xcodegen.md), [ADR-0002](adr/0002-swiftui-ios26-swift6.md).

## 3. Storage and migrations

Everything is on the device. A store that can't be opened is never recreated or reset: the app shows a calm "couldn't
open" screen and tries again on "Try again" and when it comes back on screen. A write either saves whole or rolls back,
and every rule a write keeps (no family left without a child, the limit of four children on adding, a kept title never
lower) is checked inside it. At launch, photos no entry points to are swept; the sweep deletes nothing when the saga
can't be read.

### iOS

- **Store:** SwiftData, two stored versions (`Data/Persistence/Schema`), with every id `#Unique`: `SchemaV1` is 1.0's,
  and `SchemaV2` adds a child's look, four optional columns. `DadSagaMigrationPlan` moves a store between them with a
  lightweight stage.
- **One queue:** `StoreConnection`, an actor, opens the store on first use and shares one `ModelContext` and one
  `DefaultSerialModelExecutor` among the five repositories, the change feed and the sync applier; no repository is a
  `@ModelActor`. A save goes through `ModelContext+SaveAllOrNothing`, which rolls back on failure.
- **Where:** `DadSaga.store` and the `MomentPhotos` folder are in the App Group `group.app.dadsaga`'s
  `Library/Application Support`, shared with the widget. A release build without the App Group shows the calm screen;
  only a debug build falls back to the app's own folder. Photos are JPEGs downscaled to 2048 px.
- **Widget:** opens the store read-only and without the migration plan, fresh for every request. After an update that
  changes the schema it can't read the store until the app has opened once and migrated it.
- **Preferences:** the look, haptics, the reminder, the film's choices and the film offers' answers are in the app's
  own `UserDefaults`, outside the saga.
- **A schema change:** a released schema is never edited. A change to a stored property is a new version with a stage in
  `DadSagaMigrationPlan`, and a test that opens a store from the previous version read-write (the app) and read-only
  (the widget). Store fixtures are never regenerated. `SchemaV2` changes in place until
  a 1.1 build is on TestFlight.

### Android

- **Store:** Room 3 (`androidx.room3`) on the bundled SQLite driver, never the framework's, in `DadSaga.db` in the
  app's databases folder. `StoreConnection` opens it on first use with a single-connection pool, throws unchanged and
  tries again on the next call, and never recreates it. Every repository call is one transaction.
- **Schema:** version 2 (`profile`, `child`, `event`, `event_photo`, `outfit`), ids as Swift's uppercase strings.
  Version 1 is 1.0's, frozen; version 2 adds the child's look, four columns left `NULL` on every row 1.0 wrote, with an
  `AutoMigration`. Both are exported into `android/data/schemas` and committed; CI fails when the build changes that
  folder. The store 1.0 wrote is a test fixture (`data/src/test/resources/store/v1`), never recorded again. Version 2
  changes in place until a 1.1 build is sent to Play.
- **Photos:** `filesDir/MomentPhotos/<UUID>.jpg`, downscaled to 2048 px, written through a `.part` file renamed into
  place.
- **Preferences:** Preferences DataStore, one file per port in `filesDir/datastore`: `preferences`, `saga_film`,
  `saga_offers` and `weekly_reminder` (each `.preferences_pb`). The widget's choice of child is in Glance's own state.
- **Backup:** cloud backup excludes every domain; a device-to-device transfer is left as the system does it.

Decided by: [ADR-0131](adr/0131-more-looks-for-the-dad-and-the-child.md) §4,
[ADR-0116](adr/0116-ios-identifiers-app-dadsaga.md), [ADR-0111](adr/0111-android-weekly-reminder.md),
[ADR-0096](adr/0096-android-root-and-app-shell.md), [ADR-0089](adr/0089-android-photo-files-and-preferences.md),
[ADR-0088](adr/0088-android-saga-store-room.md), [ADR-0084](adr/0084-android-native-client.md),
[ADR-0083](adr/0083-one-repository-two-apps.md) §4, [ADR-0068](adr/0068-one-queue-for-the-saga-store.md),
[ADR-0065](adr/0065-partner-co-op-sync.md), [ADR-0060](adr/0060-nothing-ships-before-the-first-app-store-release.md),
[ADR-0053](adr/0053-v1-card-set-before-birth-audiences-and-retired-cards.md) §8,
[ADR-0048](adr/0048-data-before-testflight.md),
[ADR-0042](adr/0042-several-photos-viewer-and-firsts-in-two-steps.md),
[ADR-0034](adr/0034-screen-snapshots-pinned-ci-and-store-threads.md),
[ADR-0026](adr/0026-versioned-store-and-unavailable-screen.md), [ADR-0023](adr/0023-home-screen-widget.md),
[ADR-0016](adr/0016-moment-photos.md).

## 4. The saga copy

A copy of the saga is how the dad's data leaves the phone, by his hand: never asked for, never paid for. Each app has
its own format, and no copy moves between platforms. Restoring checks the whole copy, asks, then replaces the whole
saga in one write (`replaceAll`); the phone's own preferences stay. Every copy also passes the shared
`SagaCopyRules` (a recorded golden). A photo that isn't a JPEG the store takes travels as a missing one. The Settings
row and page are "Export and import".

| | iOS | Android |
| --- | --- | --- |
| File | `DadSaga <day>.dadsaga`, an Apple Archive (LZFSE) | `DadSaga <day>.dadsaga-android`, a ZIP made with `java.util.zip` |
| Entries | `manifest.json`, `saga.json`, `photos/<id>.jpg`, `checksums.json` | a stored `mimetype` first, `manifest.json`, `saga.json`, photos stored, `checksums.json` last |
| Kind, version | `app.dadsaga.saga-copy`, format 1, or 2 for a saga with a look 1.0 didn't have; both read | `app.dadsaga.android-copy`, format 1, or 2 for a saga with a look 1.0 didn't have; both read |
| Reading | every entry size checked before it is read; a newer format refused | once, front to back with `ZipInputStream`, never the central directory; an iPhone copy refused as `MadeOnIPhone` |
| Made in | a temporary folder of its own, emptied at launch and when the page closes | `cacheDir/SagaCopies`, deleted before a new copy, after an import, when the page closes and at the next start |
| Leaves through | the share sheet | the system's file picker (`CreateDocument`), opened with `OpenDocument` |

Decided by: [ADR-0131](adr/0131-more-looks-for-the-dad-and-the-child.md) §5,
[ADR-0109](adr/0109-android-settings-ii-preferences-data-about-start-over.md),
[ADR-0091](adr/0091-android-copy-made-and-restored.md), [ADR-0090](adr/0090-android-copy-format.md),
[ADR-0084](adr/0084-android-native-client.md), [ADR-0075](adr/0075-photos-that-cant-be-read.md),
[ADR-0065](adr/0065-partner-co-op-sync.md), [ADR-0063](adr/0063-export-and-import-name.md),
[ADR-0060](adr/0060-nothing-ships-before-the-first-app-store-release.md),
[ADR-0057](adr/0057-saga-copy-export-and-restore.md).

## 5. Sync and co-op

1.0 sends nothing anywhere. The iOS app has no iCloud entitlement (the App Group is its only one) and imports no
CloudKit. Its one `FamilySync` is `NoCloudFamilySync`, whose `resume()` at launch only trims the saga store's history.

What is built and unwired, in `Packages/DadSagaKit/Sources/Data/Sync`: the change feed over SwiftData's history
(`StoreChangeFeed`), the applier that writes fetched records on the store's one queue (`SwiftDataSyncApplier`), the
field merge, `SyncCoordinator` behind a protocol of the `CKSyncEngine` calls it uses (and of the records it reads
by name outside an engine, such as a photo this iPhone lacks), and its own store, `Sync.store` (`SyncSchemaV1`).
The saga store already carries what sync needs: a profile id, each entry's author, a child's `isRemoved`, `#Unique` ids.

The co-op version adds CloudKit: `SyncCoordinator` takes `NoCloudFamilySync`'s place behind the same port, which is
deleted; the family lives in a zone the inviting parent shares; each hero and title stays in its own parent's iCloud.
Android has no sync and no co-op, and a family can't be shared across platforms.

Decided by: [ADR-0128](adr/0128-a-photo-this-iphone-lacks-is-read-again.md),
[ADR-0084](adr/0084-android-native-client.md), [ADR-0081](adr/0081-1-0-trims-the-store-history.md),
[ADR-0069](adr/0069-co-op-answers-after-the-sync-core.md), [ADR-0068](adr/0068-one-queue-for-the-saga-store.md),
[ADR-0067](adr/0067-1-0-ships-without-icloud.md), [ADR-0065](adr/0065-partner-co-op-sync.md).

## 6. The film

The saga film is drawn frame by frame on the phone from the timeline when the dad asks, offered gently (a card on home
for a birthday or a world left, one offer for the family), and never kept by the app: it is written to a temporary
folder, then shared or saved by the dad, and the leftovers are deleted at launch. The scenes, their seconds and the
photos chosen are Domain's `SagaStoryboard`; the frames a scene takes, its fades (12 frames, 9 between two photos
alone), each photo's glide and the music's 3-second fade-out are Domain's `SagaFilmTiming`; the camera (the glide, the
1.4 subject zoom limit, the close-up) is Presentation's `SagaFilmMotion`. Photos are looked at on the device while the
film is made and nothing about them is stored; a photo that can't be read is left out. Dates on the cards are behind a
switch the sheet remembers, with the music: five bundled tracks, each with an el and en title and mood, each longer
than the longest film the content allows, previewed before choosing.

| | iOS | Android |
| --- | --- | --- |
| Drawing | `Presentation`'s `SagaFilmRenderer` (cards, photo loader), through `FilmKit` | `:presentation`'s script, clips and cards (`Canvas`, `StaticLayout`); the opening's family `:heroart`'s `ArtStill` |
| Encoding | `FilmKit` on `AVAssetWriter`; `MusicBed` lays the music | `:filmkit`: frames through a `HardwareRenderer` and `RenderNode` on `MediaCodec`'s surface; music decoded, faded and encoded as AAC beside them; one `MediaMuxer` |
| Photo analyzer | `VisionPhotoAnalyzer` (Data): rating, faces as child or adult, saliency; the camera aims at a child first | `FaceDetectorPhotoAnalyzer` (Data): faces only, no rating, no child; each entry keeps the dad's photo order |
| Music | the `SagaMusic` target, linked by the app only | `:app`'s assets, read in place from `SagaMusic/Resources`, uncompressed (`BundledMusic`) |
| Sheet | the film sheet: share sheet, "Save Video" to Photos | one sheet the root hosts; `MediaPlayer` on a `TextureView`; shared over `SharedFileProvider`, saved to `Movies/DadSaga` through `MediaStore`; stops when `ProcessLifecycleOwner` stops |

Decided by: [ADR-0135](adr/0135-an-android-film-sheet-deletes-only-its-own-film.md),
[ADR-0130](adr/0130-a-film-sheet-deletes-only-its-own-film.md),
[ADR-0123](adr/0123-android-film-sheet.md), [ADR-0122](adr/0122-android-film-renderer.md),
[ADR-0121](adr/0121-android-film-photo-analyzer-and-bundled-music.md),
[ADR-0119](adr/0119-android-film-music-bed.md), [ADR-0118](adr/0118-android-film-frame-writer.md),
[ADR-0084](adr/0084-android-native-client.md), [ADR-0078](adr/0078-birthday-wins-the-day-and-domain-review-rules.md),
[ADR-0075](adr/0075-photos-that-cant-be-read.md), [ADR-0052](adr/0052-saga-music-outlasts-the-longest-film.md),
[ADR-0047](adr/0047-choosing-and-framing-film-photos-on-device.md),
[ADR-0046](adr/0046-choosing-the-saga-films-music.md), [ADR-0041](adr/0041-dates-in-the-saga-film.md),
[ADR-0037](adr/0037-saga-film-drawing-sheet-and-offer.md), [ADR-0036](adr/0036-saga-video.md).

## 7. Content as data

Every card, world, title and look is bilingual JSON (`el` and `en`) in `Packages/DadSagaKit/Sources/Data/Resources`,
never Swift or Kotlin: `worlds.json`, `quests.json`, `bosses.json`, `firsts.json`, `heroes.json`, `gear.json`,
`titles.json`, `skills.json` and `appearance.json`; the tracks' `soundtracks.json` is in `SagaMusic/Resources`. Android
reads the same files in place (`:data`'s resources), never a copy. Each app validates the content at load with its own
`ContentValidator` against the same rules; both must refuse the cases in `contract/content/invalid/` and accept those
in `contract/content/valid/`.

- **Ids:** until the first store release of either app, ids, XP, titles and curves change as the work needs, a rename
  with no former id and a dropped card deleted. From then on an id never goes: a rename keeps the old one in
  `formerIDs`, and a card that leaves is `retired`.
- **Worlds:** a world before birth (`beforeBirth`), then 0–8, 9–23, 24–41 and 42–71 months.
- **Audiences:** `onlyFor` names who a card is for (`partner`, `olderSibling`, `youngerSibling`), every one of which
  must hold; cards about a pregnant partner are only for a dad with a partner.
- **Situational and evergreen:** a situational boss waits in "When life changes"; an evergreen card also shows in every
  later world; a quest with `"weekly": false` is never the weekly quest, and every world keeps one that is.
- **Tips:** one to six steps, checked at load; a medical tip carries a footer.
- **Looks:** `appearance.json` names each option of the dad's four parts (`hair`, `hairColor`, `beard`, `glasses`) and a
  child's four (`childHair`, `childHairColor`, `childAccessory`, `childGlasses`) once, in the order the menus show them:
  exactly the options the Domain lists (`LookPart.optionIDs`). An option's id is its stored value, but for the dad's
  glasses, where the menu's `none` and `round` are not 1.0's stored `none` and `round`, and a child's glasses' `none`,
  which is stored as no value. "Your hero" offers "The hero's own" glasses only on Smart and Cool Dad. A born
  child's card on "My family" offers theirs, "Automatic" (not chosen) first in all but the glasses, and a baby three
  hair styles; onboarding doesn't ask.
- **Titles and skills:** `titles.json` gives each title's order, cards and XP needed, and the gear it brings;
  `skills.json` how fast each of the four skills' marks grows (`halfGrownXP`).
- **The games' scripts (iOS):** each is a file in `Games/` (`swamp-night.json`, `harbour-evening.json`,
  `plains-morning.json`, `rainy-day.json`, `why-night.json`), outside the catalog, with a repository of its own and one
  check for all (`GameScriptValidator`; the Why stories' trees have `WhyStoryValidator` too), so a broken script closes
  only its game. A line about health or safety names its source card.
  Android packages only the files at the top of the folder, and `contract/` records none.

Decided by: [ADR-0144](adr/0144-a-night-in-the-kingdom-of-why.md) §3, [ADR-0143](adr/0143-off-to-the-puddles.md) §3,
[ADR-0140](adr/0140-a-morning-in-the-plains.md) §3, [ADR-0137](adr/0137-an-evening-in-the-harbour.md) §3,
[ADR-0136](adr/0136-what-the-worlds-games-share.md) §1,
[ADR-0133](adr/0133-a-night-in-the-swamp.md) §3,
[ADR-0131](adr/0131-more-looks-for-the-dad-and-the-child.md) §1, §3, §8,
[ADR-0084](adr/0084-android-native-client.md), [ADR-0083](adr/0083-one-repository-two-apps.md) §4,
[ADR-0082](adr/0082-new-sibling-waits-and-quests-never-weekly.md),
[ADR-0080](adr/0080-the-early-start-waits-when-life-changes.md),
[ADR-0078](adr/0078-birthday-wins-the-day-and-domain-review-rules.md),
[ADR-0073](adr/0073-tips-of-up-to-six-steps.md),
[ADR-0060](adr/0060-nothing-ships-before-the-first-app-store-release.md),
[ADR-0059](adr/0059-level-beside-the-title-and-skills-on-home.md), [ADR-0055](adr/0055-dad-titles-instead-of-levels.md),
[ADR-0054](adr/0054-before-birth-cards-for-a-partner.md),
[ADR-0053](adr/0053-v1-card-set-before-birth-audiences-and-retired-cards.md),
[ADR-0048](adr/0048-data-before-testflight.md), [ADR-0044](adr/0044-dad-appearance.md) §3,
[ADR-0029](adr/0029-hero-look-in-content.md),
[ADR-0020](adr/0020-card-tips-and-evergreen-cards.md), [ADR-0005](adr/0005-content-as-data.md).

## 8. Progress and the game's rules

The rules are Domain's, and Android's `:domain` answers the same goldens.

- **XP:** each quest, boss and first the dad records brings its card's XP (`DadProgress`); a boss or a first counts
  once per child. No XP is shown on screen.
- **Titles and level:** the title is the highest whose cards and XP are both reached (`TitleRules`); its gear comes with
  it (`GearRules`). The level is the title's order from 0, shown beside the title on home and on the title card only.
  A calm card says when the title changes.
- **Skills:** the four skills (`care`, `play`, `patience`, `resilience`) are marks on home that follow the entries
  (`SkillGrowth`), so an undo or a deletion can lower one.
- **Undo and delete:** the dad may undo and delete only his own entries. An Undo, offered on home's bar right after
  recording, goes back to before the card, its title included. A deletion never lowers the title: the highest title
  held is kept (`KeptStanding`).
- **Family:** up to four children, a child possibly not born yet. A removed child is marked, to be brought back or
  deleted for good.
- **Weekly quest:** the card on offer that came up longest ago, walked from the birth week by a hash of the child's
  id and the quest's (`WeeklyQuest`); nothing stored.
- **Worlds and ages:** a child's age (one Gregorian rule over a birth day) sets the current world and paces its cards;
  every world opens, one ahead offering all its cards "ideally from" its start. A first's earliest day is a Domain
  rule. On one child's day a birthday comes before a world's end.
- **A first:** recorded on its own page, its date, note and photos in one Save.

Decided by: [ADR-0104](adr/0104-a-first-recorded-on-its-own-page.md),
[ADR-0082](adr/0082-new-sibling-waits-and-quests-never-weekly.md),
[ADR-0078](adr/0078-birthday-wins-the-day-and-domain-review-rules.md),
[ADR-0072](adr/0072-weekly-quest-longest-ago.md), [ADR-0067](adr/0067-1-0-ships-without-icloud.md),
[ADR-0065](adr/0065-partner-co-op-sync.md), [ADR-0061](adr/0061-map-and-settings-tabs-and-every-world-open.md),
[ADR-0060](adr/0060-nothing-ships-before-the-first-app-store-release.md),
[ADR-0059](adr/0059-level-beside-the-title-and-skills-on-home.md), [ADR-0055](adr/0055-dad-titles-instead-of-levels.md),
[ADR-0048](adr/0048-data-before-testflight.md), [ADR-0021](adr/0021-undo-and-delete-entries.md),
[ADR-0012](adr/0012-families.md), [ADR-0006](adr/0006-no-pressure-game-design.md).

## 9. Localization

The apps speak Greek and English. iOS's UI text is in String Catalogs: `Localizable.xcstrings` in the `Localization`
target for the app's presenters, `Widget/Localizable.xcstrings` for the widget, `App/Resources/InfoPlist.xcstrings`
for the Info.plist's texts. Every key has `el` and `en`; plurals are catalog variations. The development region is
English everywhere (app, widget, project, package), so a phone in neither language gets English.

Android's strings are generated in the build by `:localization` from the Localization and widget catalogs and
`android/strings/Android.xcstrings` (Android's own sentences; InfoPlist isn't read), under the resource names in
`android/strings/names.json`. A key without `el` or `en`, or without a name, fails the build; a shared string that
names an Apple product isn't generated, and Android says it in its own catalog. Specifiers are always positional,
plurals `one` and `other` only. No `<string>` is written by hand; Kotlin reaches text through the generated `Strings`
and `LocalizedText`. The APK keeps `en` and `el` resources only, and the language is chosen in the app.

Wording: the Greek app says «boss», and a recorded situational boss reads "You were there", never "Defeated".
Android's own text follows the same word rules, saying phone where iOS says iPhone.

Decided by: [ADR-0109](adr/0109-android-settings-ii-preferences-data-about-start-over.md),
[ADR-0096](adr/0096-android-root-and-app-shell.md), [ADR-0085](adr/0085-android-strings-from-the-catalogs.md),
[ADR-0084](adr/0084-android-native-client.md), [ADR-0079](adr/0079-boss-in-greek-and-you-were-there.md),
[ADR-0077](adr/0077-development-region-english.md), [ADR-0027](adr/0027-ui-string-catalog.md).

## 10. UI shell

- **Tabs:** Adventure, Map, Timeline, Settings. Android: a bottom bar when the window is compact in width or height, a
  rail otherwise; Back returns to Adventure.
  [ADR-0096](adr/0096-android-root-and-app-shell.md), [ADR-0061](adr/0061-map-and-settings-tabs-and-every-world-open.md)
- **The fold (iOS):** panes above and below the fold only while the iPhone Duo is half-open; flat, home is one column.
  Android reads no fold posture in 1.0. [ADR-0066](adr/0066-home-one-column-when-flat.md),
  [ADR-0043](adr/0043-panes-above-and-below-the-fold.md), [ADR-0011](adr/0011-liquid-glass-and-adaptive-layout.md)
- **Design system:** system styling and Liquid Glass on iOS, Material 3 on Android, colours and sizes only through
  tokens; Android's are generated from `contract/design-tokens.json`, no dynamic colour; tints pass contrast rules on
  both. [ADR-0092](adr/0092-android-compose-theme-and-shared-components.md),
  [ADR-0086](adr/0086-android-design-tokens-from-the-contract.md), [ADR-0032](adr/0032-contrast-of-tints.md),
  [ADR-0011](adr/0011-liquid-glass-and-adaptive-layout.md)
- **Avatars:** the dad and the children are descriptions (`ArtNode` trees) that one renderer per platform draws.
  [ADR-0094](adr/0094-children-as-a-description.md), [ADR-0093](adr/0093-hero-art-as-a-description.md)
- **Widget:** the weekly quest and the latest moment for one chosen child; iOS a WidgetKit extension reading the App
  Group read-only, Android a Glance widget in the app's process.
  [ADR-0114](adr/0114-android-home-screen-widget.md), [ADR-0023](adr/0023-home-screen-widget.md)
- **Weekly notification:** one gentle note a week, four scheduled ahead; Android on inexact `AlarmManager` alarms.
  [ADR-0111](adr/0111-android-weekly-reminder.md), [ADR-0024](adr/0024-weekly-notification.md)
- **Links:** `dadsaga://quest`, `moment` and `child`, read by `AppLink` in Application; a link opens, never records.
  [ADR-0113](adr/0113-android-links.md), [ADR-0024](adr/0024-weekly-notification.md),
  [ADR-0023](adr/0023-home-screen-widget.md)
- **Unsaved changes:** every editor keeps them, a link waits for them, and the question never records.
  [ADR-0113](adr/0113-android-links.md), [ADR-0050](adr/0050-unsaved-changes-on-every-editor.md)
- **The worlds' games (iOS, debug builds only until their release):** home has one way in for whichever game the shown
  world has (`GameInvitation`, `OpenGame`). `GameScreen` is the screen around any game's picture and `GameNarrator` says
  its lines; the rules, script, gestures and place are each game's own. There is no engine.
  [ADR-0136](adr/0136-what-the-worlds-games-share.md)
- **The Swamp's game:** "A night in the Swamp" opens full screen from home while the
  Swamp is shown for a born child. The rules are Domain's `SwampNight` and `RockingMeter`, the picture HeroArt's
  `SwampStage` on `SwampBackdrop`, with no golden. Presentation reads the phone's tilt, only while the dad rocks or
  gives the bottle. Nothing is stored or earned. The baby calms because it is held; what he does goes on only
  under his hand, and the night ends as he lays it on its back in the cot.
  [ADR-0139](adr/0139-the-swamp-waits-for-him-too.md), [ADR-0133](adr/0133-a-night-in-the-swamp.md)
- **The Harbour's game:** "An evening in the Harbour", a rehearsal with a teddy on the pier, for any dad. Its rules are
  Domain's `HarbourEvening`, its picture HeroArt's `HarbourStage`. Three of four rehearsals at most, and its end is always
  the sea, with no ship and no baby. Nothing he does happens without him, and every line can be read.
  The last evening is kept in memory only, so the next one differs.
  [ADR-0138](adr/0138-the-harbours-screen.md), [ADR-0137](adr/0137-an-evening-in-the-harbour.md)
- **The Plains' game:** "Where to, chief?", a child who leads and a finger that is the hand it holds, for a child that has
  reached the Plains or is past them. Its rules are Domain's `PlainsMorning`, its picture HeroArt's `PlainsStage` on
  `PlainsBackdrop`, always in daylight. Every morning ends on the bench, some 48 seconds later. One hint serves the whole way.
  The last morning is kept in memory only, so the next one differs.
  [ADR-0142](adr/0142-the-plains-screen.md), [ADR-0140](adr/0140-a-morning-in-the-plains.md)
- **The Land of No's game:** "Off to the puddles", two things held out, a "no" in five costumes, and then every puddle, for a
  child that has reached the world or is past it. Its rules are Domain's `RainyDay`, its picture HeroArt's `NoLandStage` on
  `NoLandBackdrop`. The first puddle comes within 40 seconds, with every word read.
  [ADR-0143](adr/0143-off-to-the-puddles.md)
- **The Kingdom of Why's game:** "Why is it night?", three answers he gives a child's "why" by standing toys at the night
  light, and then the child's own, for a child that has reached the Kingdom or is past it. Its rules are Domain's
  `WhyNight`, its words `why-night.json`, whose stories are trees that the game takes with no change in code, its picture
  HeroArt's `WhyStage` on `WhyBackdrop`. How the toys move under his finger is Presentation's `WhyTable`, a value stepped with
  every frame. Nothing of his happens without him. The last night is kept in memory only.
  [ADR-0144](adr/0144-a-night-in-the-kingdom-of-why.md)

## 11. Android and the contract

The Swift core is the reference; `contract/` keeps Android in step with it, flowing one way, Swift to Kotlin
(`contract/README.md`). It holds the frozen fixture catalog (`catalog/`, by hand), valid and invalid content cases
(`content/`, made by `Tools/ContractCases/make-cases.py`), `content/catalog.json`, the catalog as Swift reads it
(recorded), the rule goldens (`rules/`, on the fixture catalog), the smoke golden of home and the timeline on the
bundled content (`smoke/`), `links.json`, the hero art's geometry and palette (`hero-art/`), its reference PNGs, and
`design-tokens.json`.

- **Who writes:** one Swift `Contract…` test per file. `DADSAGA_RECORD_CONTRACT=1` records; without it the same tests
  compare bytes; with `CI` set, recording fails.
- **Who replays:** the Kotlin `Contract…` suites of the same names in `:data`, `:heroart` and `:presentation`, through
  `:contractreplay`, compare parsed values. `design-tokens.json` is read by `:designsystem`'s build, not replayed.
  `ContractCoverageTests` fails on a file no Kotlin test replays, the build doesn't read and the pending list doesn't
  name.
- **Pending:** a rule change ports its Kotlin in the same pull request, or lists each failing golden in
  `android/contract-pending.json` (`{"golden": "contract/<path>", "pullRequest": <n>}`). A listed golden that fails is
  skipped, one that passes fails until it leaves. On a push to `release/android/…` or `hotfix/android/…` and on a
  pull request from one, whatever its base, a non-empty list fails `check`.
- **CI:** `package-tests` runs the Swift tests, so a stale golden fails there; `android-tests` runs `./gradlew check`
  on every pull request, which replays every golden. A card change other than its text records `smoke/` again.
- **Film goldens:** `rules/saga-film-timing.json` (`SagaFilmTiming`, `FilmClip`'s fades, `FilmTimeline`'s length),
  replayed by `:data`; `rules/saga-film-camera.json` (`SagaFilmMotion`), recorded by `PresentationTests` and replayed
  by `:presentation`.

Decided by: [ADR-0122](adr/0122-android-film-renderer.md), [ADR-0118](adr/0118-android-film-frame-writer.md),
[ADR-0093](adr/0093-hero-art-as-a-description.md), [ADR-0086](adr/0086-android-design-tokens-from-the-contract.md),
[ADR-0084](adr/0084-android-native-client.md), [ADR-0083](adr/0083-one-repository-two-apps.md).

## 12. Privacy declarations

Neither app has network code, an account, or an analytics or advertising SDK. What each declares:

| Where | What |
| --- | --- |
| `App/Resources/PrivacyInfo.xcprivacy`, `Widget/PrivacyInfo.xcprivacy` | No tracking, no data collected; the required-reason APIs used: `UserDefaults` (`CA92.1`) and file timestamps (`C617.1`) |
| `project.yml` | The entitlements (only the App Group), Info.plist keys (camera, adding to Photos, motion for the mini-game, the `dadsaga` URL scheme, no non-exempt encryption) |
| `android/app/manifest-allowlist.txt` | Every permission, component, link, initializer and system library the release build's merged manifest may hold; `:app:checkMergedManifest` fails on anything off it or a line the manifest no longer has, never allows `INTERNET` or a Google service, and checks that cloud backup excludes everything |
| `docs/play/data-safety.md` | Play's Data safety answers (nothing collected) and what the app handles |
| `web/privacy`, `web/el/privacy` | One privacy policy for both apps |

When each changes, in the same pull request as the code: on iOS, a stored field, a framework or SDK, an Info.plist
key or a required-reason API changes the privacy manifests; on Android, a stored field, library, permission or
manifest component changes the allow-list and `data-safety.md`. The privacy pages change only when something they say
stops being true or complete.

Decided by: [ADR-0133](adr/0133-a-night-in-the-swamp.md) §10,
[ADR-0115](adr/0115-privacy-pages-change-only-when-they-stop-being-true.md),
[ADR-0113](adr/0113-android-links.md), [ADR-0092](adr/0092-android-compose-theme-and-shared-components.md),
[ADR-0084](adr/0084-android-native-client.md), [ADR-0083](adr/0083-one-repository-two-apps.md) §7,
[ADR-0051](adr/0051-signing-versioning-and-privacy-manifest.md), [ADR-0004](adr/0004-offline-first-on-device-data.md).

## 13. The website

`web/` is the static site of both apps at dadsaga.app, which Cloudflare Pages serves as it is. Pages: home, privacy and
support, each in English and Greek (`web/el/`), and a 404. The home page is a showcase: whole screens of the real app
(five per language, light and dark) and a demo video per language that ends on the saga film. It runs only its own
`assets/site.js` and `assets/site.css`: `web/_headers` sets a Content-Security-Policy of `'self'` only, no third-party
script, no analytics; motion respects Reduce Motion.

Decided by: [ADR-0120](adr/0120-website-showcase-whole-screens-light-and-dark.md),
[ADR-0083](adr/0083-one-repository-two-apps.md), [ADR-0070](adr/0070-website-demo-video-and-real-screens.md),
[ADR-0040](adr/0040-website-script-tappable-family-timeline-clip.md), [ADR-0039](adr/0039-website-motion-in-css.md),
[ADR-0031](adr/0031-website-on-cloudflare-pages.md).

## 14. Process

- **Git:** `develop` is the one trunk; `feature/<name>` (Android `feature/android-<name>`) from it, pull request back.
  Until both stores approve 1.0, 1.1's branches start from `feature/1.1` and go back into it (ADR-0134).
  No `main`. Each app releases from `release/<platform>/<version>` (a fix from `hotfix/<platform>/<version>`), tags the
  commit that shipped `<platform>/v<version>`, and merges it back into `develop`. `major.minor` is shared by both
  apps, the patch per app. Every Play upload, internal testing included, is built from Android's release branch,
  which raises the versionCode.
- **CI** (`.github/workflows/ci.yml`): three required checks, `package-tests` (SwiftLint and the package tests) and
  `app-build` (the app, UI tests and snapshots built for the simulator) on the pinned Xcode image, and
  `android-tests` (`./gradlew check` and the committed Room schema) on `ubuntu-latest`. The two Swift jobs stop after
  their scope step on a pull request entirely under `android/` or `docs/play/`. `release-build` builds iOS's Release
  app after a merge into `develop` and on iOS release and hotfix branches. `rerun-unstarted.yml` re-runs a run whose
  jobs no runner took, up to the third attempt.
- **ADRs:** a significant decision is a new ADR; an accepted one is never rewritten but superseded; each adds its row
  to [the index](adr/README.md) and itself under "Changed by" on every ADR it changes, and updates this file.
- **Releases:** [`RELEASE.md`](RELEASE.md) for iOS, [`RELEASE-android.md`](RELEASE-android.md) for Android.

Where each release stands is in those two files. What freezes, and with which release:

| Freezes | With |
| --- | --- |
| Content ids, XP, titles and their orders, skill curves | the first store release of either app |
| `SchemaV1`, its `StoreV1` fixture and format 1 of iOS's copy | the first App Store release |
| `SchemaV2` and format 2 of iOS's copy, with its fixture | iOS 1.1's first TestFlight build |
| Room schema v1; the photo folder, the photo, preference and reminder file names and keys; format 1 of Android's copy and its fixture | the first Play production release |
| Room schema v2 and format 2 of Android's copy, with its fixture | the first 1.1 build sent to Play, on any track |

What ships is recorded at that release, as its checklist says.

Decided by: [ADR-0112](adr/0112-android-release-build-signing-and-versions.md),
[ADR-0110](adr/0110-ci-reruns-jobs-no-runner-took.md), [ADR-0090](adr/0090-android-copy-format.md) §4,
[ADR-0089](adr/0089-android-photo-files-and-preferences.md) §4, [ADR-0088](adr/0088-android-saga-store-room.md),
[ADR-0083](adr/0083-one-repository-two-apps.md), [ADR-0076](adr/0076-ci-required-checks-are-the-two-jobs.md),
[ADR-0074](adr/0074-ci-package-tests-and-app-build-side-by-side.md),
[ADR-0062](adr/0062-release-build-off-pull-requests.md),
[ADR-0060](adr/0060-nothing-ships-before-the-first-app-store-release.md),
[ADR-0051](adr/0051-signing-versioning-and-privacy-manifest.md),
[ADR-0034](adr/0034-screen-snapshots-pinned-ci-and-store-threads.md), [ADR-0009](adr/0009-gitflow.md),
[ADR-0001](adr/0001-record-architecture-decisions.md).
