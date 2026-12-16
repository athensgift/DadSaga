# Roadmap

Each phase lists what gets built and what it demonstrates. Done work is described in its ADR.

## Phase 1: Foundations ✅
Clean Architecture package, XcodeGen, CI, SwiftLint, tests per layer, bilingual content as data (ADR-0002–0007).

*Demonstrates:* architecture and testability before the first real screen.

## Phase 2: Core loop ✅
Onboarding and families, SwiftData persistence, quests → XP → levels, boss fights, legendary moments with photos,
child avatars, hero gear and wardrobe, world map, timeline, Liquid Glass and adaptive layout (ADR-0008–0019).

*Demonstrates:* end-to-end features, state management, persistence, tests.

## Phase 3: Polish ✅
- ✅ Card tips, evergreen cards, undo, journal on every card (ADR-0020–0022)
- ✅ Celebration animations + haptics
- ✅ Home-screen widget (ADR-0023), weekly notification (ADR-0024), app icon and launch screen (ADR-0025)
- ✅ Versioned on-device store with a calm "couldn't open" screen (ADR-0026)
- ✅ el/en String Catalog (ADR-0027); screen queries and the `HeroArt` target (ADR-0028); hero looks in the content
  (ADR-0029)
- ✅ Settings: language, appearance, haptics, reminder, hero and family, contact, about, start over (ADR-0030)
- ✅ Accessibility: Dynamic Type, readable tints and secondary text, an accessibility audit of the main screens
  (ADR-0032, ADR-0033)
- ✅ Snapshot / UI tests: the accessibility audit (ADR-0033) and screen snapshots (ADR-0034), both run on the Mac
- ✅ iPhone Duo half-open like a laptop: home, the saga film, the note editor, the quest and boss sheets, a first's
  page, the wardrobe and the timeline put what the dad looks at above the fold and what he touches below it
  (ADR-0043). Checked on a real iPhone Duo (2026-11-21), also in Split View, at the accessibility text sizes and with
  VoiceOver. The map and Settings are tabs and split at the fold too (ADR-0061). Half-open on its side, home is two
  columns; open flat, upright or on its side, and on iPads, home is one column where the hero and the cards scroll
  together (ADR-0066, drawn in the simulator; not yet checked on the device)

### Open items from the 2026-11 architecture review
- ✅ Checked on a device (2026-11-19): installing over a `develop` build, every screen and the widget in Greek and
  English, photos loading at their shown size.
- ✅ The "couldn't open your saga" screen (junk store file): tests (`StoreVersioningTests`,
  `StoreUnavailableRootTests`) and checked on a device (2026-11-22). A store that can't be opened is a row with nil in a
  column `SchemaV1` requires, or a junk file; a `develop` store whose profile was saved since version 6 migrates
  silently instead (ADR-0060 §6, "Verification status").
- ✅ The widget opening an older store read-only fails without touching it, tested from a test-only older schema
  (`OlderStoreTests`, ADR-0060), and from the store 1.0 wrote (`StoreV1FixtureTests`, ADR-0131 §4).
- iCloud and partner co-op: designed in ADR-0065. ✅ Its PR 1 (a profile id, the entries' authors, a
  child's `isRemoved` and `#Unique` ids in `SchemaV1`, and the same in a copy), before the first App Store release
  branch. ✅ PR 2 (two players, every change says what changed) and ✅ PR 3 (removed children: removing marks,
  "Bring back" and "Delete for good" in My family, visible to a dad alone). 1.0 ships every part that doesn't touch
  iCloud (ADR-0067): PRs 1 to 3, and ✅ PR 4, the sync core (the change feed, the applier, the coordinator,
  `Sync.store`'s schema, tested against a fake cloud; ADR-0068, and ADR-0069 for what it left open), wired to nothing
  but the history trim at launch (ADR-0081). The
  co-op version is PR 5 (CloudKit) and PR 6
  (the iCloud and sharing screens), in Phase 5.
- ✅ The store's work runs off the main thread, now whatever the compiler's default (ADR-0034).
- ✅ CI pinned to Xcode 27.2 (ADR-0034).

*Demonstrates:* platform depth and product quality.

## Phase 3½: Saga video (ADR-0036) ✅
- ✅ What goes in a film and when to offer it (Domain); the film's one query (Application)
- ✅ An original theme made in code (`Tools/SagaMusic`), bundled in the `SagaMusic` target
- ✅ `FilmKit`: on-device video drawn frame by frame (Core Image, `AVAssetWriter`), Ken Burns photos, cross-fades, music
- ✅ Drawing the film (ADR-0037): an opening, a card for each first and boss, a montage of quest photos, credits; Reduce
  Motion keeps the photos still
- ✅ The film sheet (ADR-0037): choose a child, a period and 9:16 or 16:9, watch the film, then share or save it; it is
  never kept, and leaving the app stops it
- ✅ Triggers: on demand from the timeline; on home, one calm card for the family on a birthday or when a child grows
  into the next world (by age, never by quests or bosses done), with the weekly reminder card waiting behind it
- ✅ The dad chooses the film's music (ADR-0046): five original tracks with a mood line each, in el and en; a 20-second
  preview before choosing, never on its own; the last choice remembered. Every track is at least 130 s (ADR-0052; the
  owner confirmed it, and a test checks the bundled content)
- ✅ Vision on the device chooses and frames the film's photos (ADR-0047): an entry's best further photos, not the first
  ones; the glide aims at the children's faces before the adults', closing in on them up to 1.4
- ✅ Checked on an iPhone (2026-11-21): a 90-second film (time, memory, heat), leaving the app and locking the screen
  mid-film, "Save Video" asking for Photos in el and en, Messages and AirDrop, VoiceOver on the sheet

*Demonstrates:* media composition, which few mobile engineers have done.

## Phase 4: Ship
- TestFlight / App Store
- ✅ Demo video of the real app, in English and Greek, from a demo saga kept in `docs/demo`; real screens on the
  website; the case study in the README (ADR-0070)
- ✅ Dad titles instead of levels: no XP on screen, gear by title, a calm title card, the title in the film (ADR-0055)
- ✅ Nothing ships before the first App Store release: one store version, no shipped ids, gear only with titles;
  TestFlight testers start over when the store or an id changes (ADR-0060)
- At the first store release of either app: record the content ids that ship (ADR-0083 §4). At the first App Store
  release: record iOS's store and copy (ADR-0060 §5). Both in `docs/RELEASE.md`
- ✅ Privacy manifests, export compliance key, privacy URL, Release build in CI (ADR-0051, `docs/RELEASE.md`)
- ✅ Team ID in `project.yml` and the identifiers registered to the organization (ADR-0116)
- App Store Connect record, trader details (EU DSA)
- ✅ Export and import of the saga: one `.dadsaga` file from Settings › Export and import, imported there or on
  onboarding's first step (ADR-0057). A v1 requirement; checked on a device with a large saga (2026-11-22)
- Restore from an iCloud backup tested on a device: not tested, and hard for the owner to test. Until it is, the support
  pages (en and el) promise no more than export and import (ADR-0057): ✅ their iCloud Backup / Quick Start sentence
  is out (2026-11-24) and comes back only once the test passes
- Screen snapshots and the accessibility audit run again and re-recorded, with ADR-0042 §7's images and audit, never
  written (`docs/RELEASE.md`)
- ✅ App Store metadata in Greek and English and screenshots (iPhone and both iPhone Duo displays) in `docs/appstore/`;
  the age rating and privacy label go in once the App Store Connect record exists
- ✅ Pricing decision: 1.0 is free, with no in-app purchases; a "buy me a coffee" tip waits until after 1.0 (ADR-0071)

## Left from the review of 2026-11-25
What the whole-app review found that its six fix PRs (from #119) left open, and why it can wait. Not one of them blocks
1.0.

### Sync (the co-op version, not 1.0)
- `Data/Sync` writing a fetched record: nothing holds it to a copy's rules (photo limit, one photo on two entries, a
  blank name), so one bad record would make every export fail. Check in `FieldMerge` before CloudKit is wired.
- ✅ `ProfileRecord`: a gender or look this version doesn't know reads as the default and leaves in a copy as it.
  `WholeSagaRepository.readAll` now says so (`leavesOutNewerData`, with an entry or a wardrobe slot left out), and a
  made copy carries it; the sentence on the export page is ADR-0065 §9's PR 6.
- `SyncCoordinator+Offers`: renaming the film answers after a join deletes them all before writing any; a kill in
  between offers every film again. Mark the new ids first.
- A rebuilt zone sends rows of an unknown kind (ADR-0065 §1 says never); `accountReturned`'s rejoin rule is in no ADR;
  ADR-0069 §3's family with no child can't be copied; "Delete for good" says it is for both parents.
- `ProgressRecorder` stores an entry for a child not in the family; no 1.0 screen reaches it, a remote removal would.
- A photo's record stays in the zone when its entry's deletion and the photo's save cross between two iPhones (the
  deletion is sent before the photo is fetched): nothing knows the photo any more. It needs a sweep of photo records
  whose entry the zone lacks. (A photo whose write failed is read again by its record: ADR-0128.)
- For ADR-0065's PR 5, on devices: a real `CKSyncEngine` must be seen to send a change added again while
  `sentRecordZoneChanges` is handled (forum thread 829402 says not until a relaunch), and a batch that carries a
  deletion for a name the engine held as a save. The fake engine does both; the sync core relies on them.
- For ADR-0065's PR 5, on devices (ADR-0128 §3, §6): `CloudSync.records(_:in:of:)` answers each name by itself
  (`unknownItem`: the zone holds none; any other record error: no answer; only a request error throws). See what
  `records(for:desiredKeys:)` answers for a zone the database doesn't show, that a staged asset is still there in
  the chunk's turn, and a photo read from the zone a join left. Not covered by ADR-0128: a photo lacking when the
  family is rebuilt after the partner's sharing ended (no zone this iPhone can read holds it). Bound the asking in
  `CloudSync`: a chunk all unanswered (an unshown zone) doesn't end the read, and a record with a lasting error of its
  own is asked for at every family fetch end with no regard for a retry-after.
- For ADR-0065's PR 5 (S1, read of 2026-12-14): a follow that ends because `saga` names this iPhone's family again loses
  what the family's zone sent while it waited: `isOurs` drops it, the engine's state moves past it, and
  `SyncLedger.compare(saga:)` only clears the follow. End it as `accountReturned()` does, in the same save
  (`fullSendAfterFetch`, the zone and its engine's state forgotten), and have the coordinator make that engine again.
- For ADR-0065's PR 5 (S2, the same read): `accountChanged(.signIn)` takes every sign-in of the saga's own account for
  its return and makes the engine again from no state. **Check on a device** whether a `CKSyncEngine` made with no state
  reports a sign-in at its start: if it does, turning iCloud on makes engines without end and nothing is sent. Either
  way: call `accountReturned` only while `settings.pause == .signedOut`, otherwise only `give(ledger)`; have the port's
  `AccountChange.signIn` say an engine made with no state may report one at its start, and `FakeSyncEngine` do it.
- For ADR-0065's PR 5 (S3, the same read, minor): `SyncLedger.attach` overwrites `oldFamilyZoneID`. A join, a rebuild
  into a zone of one's own, then another join forget the zone the first join left: it is never deleted, nor read for
  the photos this iPhone lacks (ADR-0128 §6). Keep the zones left as a list.
- `FilePhotoStore.adopt` keeps a JPEG's metadata and orientation, so such a photo is sideways in the film only. Only a
  hand-made copy does it today; decide before sync whether to refuse it or decode with the transform.

### Nits
- Decided (owner, 2026-11-26): no `LICENSE` file; the README says the code and content are © FAFOUTIS BROTHERS
  E.E., public to read only.
- Data: `storedPhotos()` drops an unreadable file silently, against its comment; a copy has no cap on its total size
  (only a file the dad picks); `UserDefaultsSagaFilmChoicesRepository`'s "a stored switch carries over".
- Domain and Application: `Wardrobe.isEarned` and `SetOutfitChoiceUseCase` write one rule twice; the weekly highlights
  repeat `PlayerProfile.child(_:)`; `SagaPacing.init`'s ten unused parameters; stale comments in `PhotoStore`,
  `FirstMoment`, `DadAppearance`. None changes behaviour.
- Tests: names that promise XP or "one over" the limit without checking it; no test for `RestoreSagaUseCase.discard`
  with unreadable entries, export's cancellation, Undo with nothing closed; `SagaStoryboardTests`' one-second wall
  clock; `HomeMomentsTests` "counts all firsts"; `NoCloudFamilySyncTests.resumeLeavesAStoreItCannotOpen` passes with an
  empty `resume()`; `SagaCopyLimitsTests` names say more than they assert; `FilmBundledMusicTests` finds tracks by
  `.m4a`, and `Package.swift` still says FilmKit's tests check no content. The behaviour they cover is right.
- Film: the blurred backdrop is drawn again every frame (time on an old phone, unmeasured); `close()` empties the
  whole films folder (not reachable by hand); an interrupted music preview keeps "Stop" for up to 20 s; the sheet
  presenter's logic has no test.
- Screens: only home listens for midnight; "My family" asks to discard after a born box ticked back; every remove
  button reads "Remove child" to VoiceOver; "Couldn't load" without "Try again" in My family, Your hero, Wardrobe;
  "Last time" with no year; raw black and white in the photo viewer; the timeline's load has no generation; segmented
  child pickers don't grow with Dynamic Type. Each is small or rare.
- Cards, decided by the owner on 2026-11-26 and kept as they are (don't raise again): `f-roll-over` «Γύρισε
  μπρούμυτα», the 🧚 on `f-lost-tooth`, «τη νηπιαγωγό» in `b-w4-kindergarten`, `q-w3-dentist-run`, and no medical
  footer on `q-w2-barefoot`, `q-w2-phone-away`, `q-w3-bike-pilot`. Open, for the owner: «Έγραψε το όνομά του» for
  `f-wrote-name` reads wrong for a girl (firsts fit both, a test checks it), so the title stays «Έγραψε το όνομα».
- Website and privacy pages: Vision also looks for "what stands out", not only faces; the demo video has no pause; the
  Greek site's "Super Dad"; `www.dadsaga.app` doesn't redirect; `docs/demo/README.md`'s picker note.
- App and repository: the camera prompt's "stay on this device" is stricter than the privacy page; the owner's email
  on public commits; `StoreConnection` logs a store error as `.public` (local log only);
  `SagaCopyDamagedFilesTests` keeps a back-compat reason; ADR-0058 §7 says "large" where home uses `.automatic`.
- CI: the Mac's SwiftLint is older than CI's pinned one; upgrade it.

### Owner checks on a real phone
Done on 2026-11-26 on the owner's iPhone Duo (`docs/RELEASE.md`, "Open device checks", has each with its ADR). Two bugs
were found and fixed in the same PR: a tap on the weekly notification crashed the app, and the shaved head and the short
beard were drawn wrong; both checked again on the phone. Left: the film's time and the child/adult classification on the
oldest iPhone at hand (ADR-0047); a full disk; restoring an offloaded app (ADR-0023) and from an iCloud backup, both on
the first TestFlight build.

## Phase 5: Playground
- Android: a native Kotlin and Compose client in this repository, checked against the Swift core through a shared
  contract (ADR-0083, ADR-0084). It starts now, beside Phase 4, and comes before iOS co-op.
  - ✅ The Swift SDK for Android spike (2026-11-28): workable, but not now; native Kotlin stands (ADR-0084,
    "Verification status").
  - ✅ The film spike (2026-12-10; ADR-0084 §1): **go, by the owner's decision**; the film stays in Android 1.0.
    Time and memory passed. The heat threshold did not, which by §1's rule is a no-go: the owner overrode it
    after seeing the phone.
    - What ran: a separate release build on the owner's Galaxy A32 5G (SM-A326B, Android 13, 4 GB), at 100%
      battery and plugged in throughout. The film: 90 s, 1080 × 1920, 30 fps, 28 scenes, 22 generated 12 MP
      photos, one bundled track. 22 films were finished on the A32.

      | Threshold | Result on the A32 | |
      |---|---|---|
      | Made in under 180 s | 61–71 s at full speed; 110–115 s drawn at 30 fps | passed |
      | Peak under 400 MB | 311 MB at most, graphics included | passed |
      | No thermal throttling reported | status 1 (`LIGHT`) in 12 of the 22 films, never higher | not passed |

    - The time is about 42 s for the pictures (90 s at 30 fps) and 22 s for the music. The memory is the process's PSS
      plus the dma-bufs it holds, which PSS leaves out, sampled from inside the app every 0.1 to 2 s.
    - The heat:
      - Nine of the 12 films started with the phone already at status 1: four made straight after another film, where
        the skin sensor reached 39.8 °C, and five after a 10-minute rest. In the other three the status rose during
        the film, out of 13 that started at 0.
      - Status 1 came at about 38.4 °C on the system's skin sensor. In the rests that were logged the phone was
        between 34.8 and 38.5 °C, and a film added up to about 2 °C. At full speed the pictures took
        40–47 s at either status.
      - After 10 minutes of rest, five of six films at full speed reported it, three of them from the
        start. In a second series with lighter measuring, the four films that started at 0 stayed there, two at 30 fps
        and two at full speed. A last series of five at 30 fps was stopped during its first film, when the owner
        decided.
    - For the film's frame writer (Phase 4):
      - `lockHardwareCanvas()` can lose frames without an error: 105 of 2,700 at full speed. At least 4 ms between two
        posts brought that to one lost frame in 2 of 13 films. Drawing at 30 fps lost none in three films. Neither did
        `HardwareRenderer` in five, with our own vsync times at least 5 ms apart.
      - The surface stamps each frame with the clock, not the film's time, so the spike numbered the frames that came
        out. One lost frame then puts every later one 1/30 s early: the writer has to notice a loss, not only number.
      - For the same reason the encoder spends too few bits at full speed: 3.6 Mbit/s for the 6 asked.
    - The files: all 22 were read back. 19 had their 2,700 frames in order and on time, two had lost one and the first
      had lost 105. The sound was within 2 ms of the source track from start to end in all 22.
    - The emulator, for comparison: 21–25 s a film, four films with the frames spaced and none lost; one without the
      spacing lost 68. Its memory figure leaves the graphics out.
    - Not measured: the phone unplugged, another phone, the real hero art on the opening card.
  - The Play Console organization account: the owner's, in parallel with Phase 1.
  - "Two apps, one repository": the two ADRs, releases per platform (`docs/RELEASE.md`), CI's triggers and scope step,
    `reviewer-android` and `ui-check-android`. Then the owner's GitHub settings: the ruleset on `develop` only, a tag
    ruleset for `ios/v*` and `android/v*`, `main` deleted.
    - Seen on 2026-11-29, of what ADR-0083's "Verification status" leaves to the first pull requests:
      - `.claude/rules/ios.md` loaded into a session when it read `project.yml`.
      - On the Android-only pull request #131 (closed without a merge), `package-tests` and `app-build` ended at their
        scope step, in 10 s and 7 s, with the later steps skipped; `android-tests` ran in full on `ubuntu-latest`, in
        2 m 32 s.
      - The push to `develop` from merging #130 (run 46201446224) ran `package-tests`, `app-build`, `android-tests`
        and `release-build` in full, with no step skipped; all four passed.
      - Still to see: the tag ruleset refusing a moved tag, and Pages making no preview for an Android-only pull
        request.
  - Android Phases 1–5 to Android 1.0, with the film: foundations and the contract; the MVP on the internal testing
    track; the reminder, links and widget; the film; the Play release.
    - ✅ 1.1, the `android/` skeleton: every module with the dependency rule checked by module, ktlint and detekt, the
      merged-manifest check, cloud backup off, the `android-tests` job, `docs/play/data-safety.md`.
    - ✅ 1.2a, the contract's Swift side: `contract/README.md`, the harness that records and checks it, the fixture
      catalog in `contract/catalog/`, the invalid content in `contract/content/invalid/` with each expected error,
      the content that must still load in `contract/content/valid/`, and `ContentValidator` taking the checks only the
      bundled-content tests made. The suite that records is `.serialized`, with one writing test per file.
    - ✅ 1.2b, the content on Android and the contract's first replay: the content entities and `ContentCatalog` in
      `:domain`; the readers, mappers, `ContentDataError`, `ContentValidator` and the loader in `:data`, with the
      bundled JSON packaged in place; the `Contract…` suites replaying the recorded catalog and every case, the
      pending list read by the replay, and `ContractCoverageTests`; the Android section of both privacy pages.
    - ✅ 1.3a, the date rules on Android: `CalendarDay`, `ChildAge`, `Child`, `PlayerProfile`, `FamilyFacts`,
      `UnlockRules` and `WeeklyQuest`'s weeks in `:domain`; their goldens in `contract/rules/` (days across skipped and
      doubled midnights, months before year 0, weeks under every first weekday and calendar system, who a card is for,
      the cards on offer on the fixture catalog), replayed by `:data`'s `Contract…` suites; three more valid content
      cases.
    - ✅ 1.3b, the UUID traps on Android: `ProgressEvent`, `Timeline`, `FamilyMoments` and the rest of `WeeklyQuest`
      (the pick, `isDone` and its FNV-1a rank over the uppercase id) in `:domain`; their goldens in `contract/rules/`
      (ranks over non-ASCII ids and both halves of the 64-bit range, a year of weekly picks walked across a growing
      pool, a change of world and two skipped midnights, ties whose string and signed orders differ, a first captured
      by both parents), replayed by `:data`'s `Contract…` suites.
    - ✅ 1.3c, the family's edits on Android: `FamilyEdit`, `ChildEdit`, `HeroEdit` and `ProfileRules` in `:domain`;
      their goldens in `contract/rules/` (names trimmed as Foundation trims them, which error wins, the limit of four on
      adding only, a child back to not born yet), replayed by `:data`'s `Contract…` suites.
    - ✅ 1.4a, progress, titles and gear on Android: `DadProgress`, `SkillGrowth`, `TitleRules`, `KeptStanding`,
      `DadStanding`, `GearRules` and `Outfit` in `:domain`; their goldens in `contract/rules/` (each parent's progress
      from their own entries alone, a quest's last note and a boss's or a first's counted one, a skill's growth as exact
      bits, every title's thresholds, a kept title that never goes down, gear by slot and by the title that brings it),
      replayed by `:data`'s `Contract…` suites.
    - ✅ 1.4b, the reminder, the saga and links on Android: `WeeklyReminder`, `StoredSaga` and `SagaCopyRules` in
      `:domain`, `AppLink` in `:application`; their goldens (each weekday numbered from Sunday, dates at their wall-clock
      time across clock changes in Athens, New York, Havana, Santiago and Lord Howe, what every copy of the saga must be
      whatever its format, each link written and read with the URL traps), replayed by `:data`'s `Contract…` suites.
      On iOS, `nextDates` no longer skips a week at some clock changes (Lord Howe, Nuuk, Chatham), and `AppLink` no
      longer reads an id cut at a NUL or keeps a slash before a combining mark.
    - ✅ 1.5a, the UI strings on Android: `:localization` generates `values/` and `values-el/`, `<plurals>` included,
      at build time from the Localization and widget catalogs and `android/strings/Android.xcstrings`, under the names
      in `android/strings/names.json`. A key without el or en, or without a name, fails the build, and a shared string
      naming an Apple product isn't generated (ADR-0085).
    - ✅ 1.5b, the design tokens on Android: `contract/design-tokens.json`, recorded from DesignSystem's numbers,
      generates `:designsystem`'s values in the build, and iOS's contrast rules run again on them in Kotlin, light and
      dark; Compose and the theme come with 2.4a (ADR-0086).
    - ✅ 2.1a, recording on Android: the ports with what recording calls, `ProgressRecorder`, and the quest, boss and
      first use cases in `:application`, their Swift tests ported; a save that has started finishes (ADR-0087).
    - ✅ 2.1b, undo and delete on Android: `UndoRecordUseCase`, `DeleteEventUseCase` and `MarkTitleSeenUseCase` with
      `OwnEntries` and `TitleKeeper` in `:application`, their Swift tests ported, `UndoSequencesTests` included; a
      deletion or an Undo that has started finishes (ADR-0087).
    - ✅ 2.1c, the screen queries on Android: `GetHomeOverviewUseCase` with `HomeOverview` and `Adventure` (home and the
      map), `GetTimelineUseCase` and `GetProfileUseCase` in `:application`, their Swift tests ported; home's and the
      timeline's golden on the fixture catalog and the smoke golden on the bundled content, recorded by
      `ContractScreenQueriesTests` and replayed through the use cases over `:application`'s test fixtures; a query reads
      once (ADR-0087).
    - ✅ 2.1d-i, the profile, the family and the wardrobe on Android: `SaveProfileUseCase`, `UpdateHeroUseCase`,
      `UpdateFamilyUseCase`, `GetHeroChoiceUseCase`, `BringBackChildUseCase`, `DeleteChildForGoodUseCase`,
      `GetWardrobeUseCase`, `SetOutfitChoiceUseCase`, the preferences and `LoadContentCatalogUseCase` in `:application`,
      `Preferences` and `ContentCatalog.hero` in `:domain`, their Swift tests ported; a deletion for good that has
      started finishes (ADR-0087).
    - ✅ 2.1d-ii, editing entries, starting over and the photo sweep on Android: `UpdateJournalUseCase` and
      `UpdateMomentUseCase` with `EntryPhoto`, `StartOverUseCase` and `SweepOrphanPhotosUseCase` in `:application`,
      their Swift tests ported; an edit or a start over that has started finishes; what start over and the sweep delete
      and keep, written as the ports' contract for Room, the photo store and DataStore (ADR-0087 §8).
    - ✅ 2.2a-i, the saga's database on Android: Room 3 on the bundled SQLite in `:data`, schema v1 exported and
      committed, `StoreConnection`, which opens on first use and refuses a store it can't open without touching it; the
      privacy pages and `data-safety.md` (ADR-0088).
    - ✅ 2.2a-ii, the saga's repositories on Android: the five Room repositories and `LocalStore`, every call one
      transaction on one connection, every rule a write keeps checked in it and a failed write rolled back whole; the
      Swift store tests that have an Android twin ported (ADR-0088).
    - ✅ 2.2b, the photo files and the preferences on Android: `FilePhotoStore`, photos decoded upright, at most 2048 px,
      written whole by a rename into `filesDir/MomentPhotos`, with `GetPhotoUseCase`; the preferences in Preferences
      DataStore, a damaged file read as the defaults; the sweep over real files; the image code checked on the emulator;
      the privacy pages and `data-safety.md` (ADR-0089).
    - ✅ 2.3a, Android's copy format: a ZIP that names itself in a stored `mimetype` entry first, then the manifest,
      `saga.json`, the photos stored and SHA-256 checksums last; read front to back, every entry held to its limit by
      the bytes read, names compared exactly, nothing extracted; the writer refuses what the reader would; the Swift
      copy tests that test the file ported, an Android-only fixture, and the ZIP checked on the emulator (ADR-0090).
    - ✅ 2.3b, a copy made and restored on Android: `MakeSagaCopyUseCase` and `RestoreSagaUseCase`, the copy written to
      the app's cache as `.dadsaga-android`, the picked file read where it is, its photos adopted byte for byte, the
      saga replaced in one Room write, a cancel never leaving half a restore; an iPhone's copy refused calmly by its
      first bytes; the privacy pages and `data-safety.md` (ADR-0091).
    - ✅ 2.4a-i, Compose and the theme on Android: the Compose BOM and Material 3 through `dadsaga.compose`,
      compileSdk 37.1; `DadSagaTheme` with every Material colour role from the tokens, each pair under the contrast rule
      in all four appearances, Material's type scale and Increase Contrast; emoji2's font request and the exported
      profile receiver removed, the allow-list listing start-up initializers and system libraries; a showcase in the
      debug build; the privacy pages and `data-safety.md` (ADR-0092).
    - ✅ 2.4a-ii, the shared components on Android: iOS's `PrimaryButton`, `QuestCard`, `IconTile`, `CardTitle` and
      `AdaptiveStack`, rows stacking from a font scale of 1.5, icons growing with the text beside them; QuestCard's two
      Material Symbols as drawables; the components in the showcase, and an instrumented suite on the emulator for
      their TalkBack nodes, touch targets, font scales and the raised contrast (ADR-0092).
    - ✅ 2.4b-i, the dad as a description on iOS: `HeroArt`'s builders make an `ArtNode` tree that one SwiftUI
      `ArtView` draws, the old part views and the `heroFeatures` and `heroEquipment` environment values gone, iOS
      drawing close to before (sub-point shifts only); `ContractHeroArtTests` in a new `HeroArtTests` target records
      `contract/hero-art/` (13 figures, the custom shapes' paths, HeroArt's palette), pending for Android (ADR-0093).
    - ✅ 2.4b-ii, the dad's description in Kotlin: `:heroart`'s model, palette and builders, line for line in `Double`,
      the `ShapePath` elements and `Sparkle`'s outline in `:designsystem`; `ContractHeroArtTests` replays
      `contract/hero-art/` on the JVM to the bit, its pending entries gone; the contract's harness moved from `:data`'s
      tests to the test-only `:contractreplay` module (ADR-0093).
    - ✅ 2.4b-iii, the dad drawn on Android: one Compose `Canvas` walks the `ArtNode` tree through `ArtTransform`, the
      outline as four tinted layers and the glow as a blurred graphics layer; `HeroAvatar` still, at rest, one image
      node for TalkBack; `DSColor.pair`, `ShapePath`'s Compose `Path` and Material's `bolt`; the heroes in the showcase,
      and an instrumented suite probing the pixels at points the model gives (ADR-0093).
    - ✅ 2.4c-i, the children as a description on iOS: `ChildFigureArt`'s builders drawn through `ArtView`, `ChildHair`'s
      views, `heroGradient`, the `avatarSkin` environment value and the unused `DSColor.hero…` colours gone; one
      `ellipseArc` for the trimmed ellipses, the clothes in `palette.json`, the bow as two triangles;
      `contract/hero-art/geometry/children.json` (10 children) pending for Android, and the reference set, 20 PNGs from
      `Tools/LaunchLogo` (ADR-0094).
    - ✅ 2.4c-ii, the children drawn on Android: `ChildFigureArt` ported, `ChildAvatar` still, at rest; both avatars
      cheer through a trigger for 450 ms, as iOS under Reduce Motion, and the dad when tapped; `ellipseArc` for the
      halves, the clothes in the palette, Material's `star`; `children.json` replayed to the bit, the pending list
      empty; the reference set drawn in the showcase beside iOS's PNGs (ADR-0094).
    - ✅ 2.4d, the animations on Android: `HeroPose(time:)` on Compose's frame clock, the avatars in step, a child
      0.7 s ahead; the cheer's spring between the resting and cheering descriptions, number by number; the growing in,
      once per avatar; all still when the system's animations are off; a node with outline or glow kept in an
      offscreen layer, recorded again only when it changes; the family in the showcase (ADR-0095).
    - ✅ 2.5a-i, text in Kotlin: `generateStrings` also writes `Strings`, a typed member per name in `names.json`;
      view states carry `LocalizedText`, resolved through `resourcesInAppLanguage()` so a plural's form follows the
      language shown, not the phone's first; detekt keeps `:localization`'s `R` inside it; every string read back on
      the emulator in five phone languages (ADR-0096).
    - ✅ 2.5a-ii, the root on Android: `MainActivity` opens onboarding (a placeholder until 2.5b), the four tabs or
      the calm screen through `RootViewModel`; the tabs in a bar below 600 dp wide or 480 dp high and a rail
      otherwise, Back from another tab to Adventure; "Try again" and coming back on screen read the store again;
      `AppContainer` built once by `DadSagaApplication`, discarding old copies and sweeping orphan photos at start;
      `BundledContentRepository` keeps the catalog; a sample family for `ui-check-android` in the debug build
      (ADR-0096). The emulator's recipes in `.claude/rules/android.md` came with 2.5b-i.
    - ✅ 2.5b-i, onboarding's model on Android: `OnboardingViewModel` with the family draft (one to four children, not
      born yet, the partner), the hero and the dad's skin tone, saved through `SaveProfileUseCase`; the view state in
      `:heroart`'s enums and `java.time` days; the content's own text as `LocalizedText.Bilingual`, in the language
      the strings are in; the root keeps onboarding's view model in a `ViewModelSession` and opens home once it
      finishes, without reading the store again; the Swift suites ported (ADR-0097). The screens are 2.5b-ii.
    - ✅ 2.5b-ii, onboarding's screens on Android: the children's cards (the name owned by the screen and kept out of
      autofill, not born yet, Material's date dialog in the app's language up to today, the gender, the skin tone's
      swatches), the partner, then the hero grid with the dad's skin tone and "Start the adventure"; Back between the
      steps; the failed load and the calm screen through one `ContentUnavailable`; `adjustResize`; only English and
      Greek resources in the APK; data-safety.md v8 and both privacy pages (ADR-0097).
    - ✅ 2.6a-i, home's model on Android: `HomeViewModel` reads the home overview when Adventure shows, on coming back,
      at midnight and on a child chosen, the latest read alone changing the screen; the view state with the dad's look,
      gear and medals, the children, the title line and skills, the world, the cards and the firsts; the tabs' one
      `ViewModelSession` and the root's `shows(tab)`; `LocalizedText`'s `Joined`, `AndList` and `Day` (ADR-0098). The
      screens are 2.6a-ii.
    - ✅ 2.6a-ii, home's screens on Android: the dad with his look, gear and medals beside his children on his glow,
      a tap cheering and choosing a child; the title line and the four skill marks filling from their foot; the child
      picker, the world, the empty adventure, the quest and boss cards and the firsts, read-only until 2.6b and 2.6d;
      one column on every window; Adventure drawn from the tabs' session; the debug build's busy family (ADR-0098).
    - ✅ 2.6b, home's quest and boss sheets on Android: a card's tap opens its sheet (Material's modal bottom sheet),
      the tip and the survival guide as numbered steps, the medical footer; "I did it!" and "We made it through!"
      record with the sheet's own child, "Couldn't save" keeping the sheet open, nothing closing it while it saves;
      "When life changes" as one closed row; data-safety.md v9 and both privacy pages (ADR-0099). The note and photos
      on the sheets are 2.6d's.
    - ✅ 2.6c-i, home's celebrations and Undo in the model on Android: a quest or boss recorded is celebrated for 2.2
      seconds (the skill that grew, a boss's badge, never XP) while its skill's mark waits, then rises; "Saved · Undo"
      for 6 seconds (15 with TalkBack, never under the phone's accessibility timeout) takes the card back whole, and
      leaving Adventure ends it; a new title's calm card until "Nice"; one flag for every write home makes; the news
      TalkBack hasn't heard (ADR-0100). The screens, haptics and burst are 2.6c-ii.
    - ✅ 2.6c-ii, home's celebrations and Undo on screen on Android: the badge over home with a boss's burst and
      `Confirm` haptic, the dad (a key tap per cheer) and the child shown cheering, the skill's mark rising over 1 s
      once the badge has gone; "Saved · Undo" in its own room under the list, "Couldn't undo" read by TalkBack; the
      title card before the world with "Nice"; one polite live region for the news; haptics with no permission;
      data-safety.md v10 and both privacy pages (ADR-0100).
    - ✅ 2.6d-i, photos in on Android: a pick from the system's photo picker (no permission) or a shot from the phone's
      camera app through the app's own `CameraShotProvider` (no `CAMERA` permission) made a draft copy as it arrives,
      upright, 2048 px, JPEG 95, no metadata, its cached file deleted and both cache folders emptied at start; a picked
      photo's taken time read with the platform's `ExifInterface` and dated by ADR-0101 §4's rule
      (`LoadPhotosUseCase`); no screen uses it yet; data-safety.md v11 and both privacy pages (ADR-0103). The journal
      on the quest and boss sheets is 2.6d-ii, the firsts 2.6d-iii.
    - ✅ 2.6d-ii, the journal on the quest and boss sheets on Android: an optional note and up to five photos (picker,
      camera app), the last journal ("Last time (Nov 3) you wrote:"), a full-screen viewer, and "Discard the changes
      you just made?" on every way out; data-safety.md v12 and both privacy pages (ADR-0103).
    - ✅ 2.6d-iii, the firsts on Android: the "+" and the empty prompt open the grid of firsts (no date, no ✓); a tap
      pushes the first's page, whose Save records it with its date, note and photos in one write, celebrated at once
      with home's bar's Undo; a recorded first's page edits or deletes it; the cards' cover, count and viewer; a picked
      photo's taken date prefills the first's date with "Date from your photo" (parity with iOS, ADR-0101);
      data-safety.md v13 and both privacy pages (ADR-0104, over ADR-0103 §11).
    - ✅ Done cards collapse on Android (parity with iOS): a quest done and a boss recorded fold to one row on home,
      icon, title and done line, a tap opening it whole for the visit; one TalkBack button with an expand action
      (ADR-0102).
    - ✅ 2.7-i, the timeline's model on Android: `TimelineViewModel` reads the family's history when its tab shows (a
      generation guards overlapping reads; a failed reload keeps what loaded, one after a change says so), by month
      and child; opens an entry to edit its note and photos, or a first's own page; deletes after a question that says
      what goes with it and keeps his title; home's journal loading, a first's page's model and the deletion prompt
      made shared; `LocalizedText.MonthYear`; the Swift suites ported; no screen yet, no new string, stored field,
      library or permission (ADR-0105). The screens are 2.7-ii.
    - ✅ 2.7-ii, the timeline's screens on Android: the tab, its rows on a chronology line, filters and month
      headings, the editor sheet with the unsaved-changes question and the deletion question, home's sheet and
      first's page view made shared; data-safety.md and both privacy pages say the timeline keeps the journal
      (ADR-0105).
    - ✅ 2.8, the world map on Android: the Map tab lists every world as a stop on a path, each open at any time,
      with its ages, "You are here" or "Showing now", the ideal start of a world ahead and what was kept there; a tap
      shows the world on home, which gains its ideal line and "Back to the current world"; the map's own view model
      shares with home which child and world show (`HomeChoice`); one column on every window; no new string, stored
      field, library or permission (ADR-0106).
    - ✅ 2.9a, Settings I on Android: the Settings tab's "Hero & family" section with Your hero (the hero, the skin
      tone and four look menus, saved at once), Wardrobe (the gear earned from titles, each item drawn as iOS draws
      it, checked by a new golden) and My family (children, partner, removed children brought back or deleted for
      good, the unsaved-changes question); no new string, stored field, library or permission (ADR-0108). Language,
      appearance, haptics, about, start over, export and import are 2.9b.
    - ✅ 2.9b, Settings II on Android: Preferences (an in-app language menu over Android's per-app locale, the
      appearance and haptics, saved in DataStore and kept by Start over), Your data (Export and import: the copy saved
      with the system's file picker, a copy imported after a question), Support (Contact us, Rate DadSaga and Tell a
      friend on the Play listing), About, Start over, and onboarding's Import data; no new permission, component or
      library (ADR-0109).
    - ✅ 2.10, the release build for internal testing: R8 and the resource shrinker, the upload key read from outside
      git, versionCode raised only on a release branch, `docs/RELEASE-android.md` up to internal testing (ADR-0112).
    - ✅ 3.1a-i, the weekly reminder's rules on Android: the reminder's ports and use cases (`ScheduleWeeklyReminders`,
      `UpdateWeeklyReminder`, `RenewWeeklyReminders`) and `GetWeeklyHighlightsUseCase` in `:application`, the Swift suites
      ported, and one golden of the notes scheduled for a family (ADR-0111). No screen, no manifest change.
    - ✅ 3.1a-ii, the weekly reminder's machinery on Android: four notes ahead as inexact `AlarmManager` alarms (not
      WorkManager), one receiver that shows a note and sets them again after a restart or a changed clock, zone or
      language, a channel with no badge, the reminder's own DataStore file, and the reminder renewed by start over, a
      restore and a child removed; `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED` and the receiver in the allow-list,
      data-safety.md and both privacy pages (ADR-0111).
    - ✅ 3.1b, the weekly reminder's screens on Android: Settings' "Weekly reminder" page (switch, day, time, a calm line
      when notifications are off), the permission asked only when he turns it on or says "Yes, send it" on home's
      offer after a first quest, a tap opening the app; both privacy pages and `docs/play/data-safety.md` v17
      (ADR-0111).
    - ✅ 3.2, links on Android: `AppLink`'s `dadsaga://` filter on `MainActivity`, a tapped note opening the quest's
      sheet, and a link waiting while something saves or an editor holds changes (`UnsavedWork`, ADR-0050 §4); both
      privacy pages and `docs/play/data-safety.md` v18 (ADR-0113).
    - ✅ 3.3a, the widget's presenter on Android: `:widget`'s content and links from `WeeklyHighlights`, the Swift
      presenter tests ported (ADR-0023, ADR-0114).
    - ✅ 3.3b, the home-screen widget on Android: a Glance widget, small and medium, the child chosen per widget,
      refreshed when the app leaves the foreground and when the week changes; Glance's and WorkManager's lines, its
      receiver and its configuration activity in the allow-list, `docs/play/data-safety.md` v19 and both privacy pages
      (ADR-0114).
    - ✅ The icon on Android: the adaptive and themed launcher icon generated in the build from iOS's `AppIcon.icon`, the
      splash and the window on the app's ground in light and dark, and Play's 512 px icon in `docs/play/listing`
      (ADR-0025, ADR-0096's Deferred item).
    - ✅ Home's scroll and the lines between rows on Android: the family holds its pose while home scrolls, measured on
      the A32, and one softer `DSDivider` on every screen (ADR-0117).
    - ✅ 4.1a, the film's first rules on Android: `SagaPeriod`, `SagaOccasions` and `SagaPacing` in `:domain`, the Swift
      tests ported, and one golden of the periods, the offers and the pacing (ADR-0036, ADR-0078). No screen.
    - 4.1b, in two pull requests:
      - ✅ 4.1b-i, the storyboard on Android: `SagaStoryboard` with the photos chosen for it and `PhotoAnalysis` in
        `:domain`, the Swift tests ported, and a golden of the scenes, their seconds and the photos (ADR-0036, ADR-0047,
        ADR-0075). Nothing stored, no screen.
      - ✅ 4.1b-ii, what decides what goes in a film on Android: `GetSagaFilmUseCase` and the film's other use cases, the
        offers' answers and the film sheet's choices in two DataStore files, the answers in start over, a deletion for
        good, a copy and a restore, and `sagaOffer` in the screen queries' goldens (ADR-0037, ADR-0087, ADR-0090;
        `docs/play/data-safety.md` v20). No screen: no film is offered before 4.4b.
    - ✅ 4.2a, the frame writer: `:filmkit`'s port of `FilmKit`'s timeline, a `HardwareRenderer` on the encoder's
      surface paced at 30 fps, the slow zoom, the backdrop and the cross-fades; the film's timing as a Domain rule on
      both platforms with its golden, and a read-back of every frame on the emulator (ADR-0118). No music, no screen.
    - ✅ 4.2b, the music bed: the music decoded, looped or cut to the film's length, converted to the film's rate,
      faded out and encoded as AAC beside the paced pictures, both tracks through one muxer; the counts, the fade and
      the conversion tested on the JVM, the film's sound read back on the emulator (ADR-0119). No tracks, no screen.
    - ✅ 4.3, the photo analyzer and the bundled music: the platform's `FaceDetector` finds faces from their eyes,
      upright or lying on a side (no rating, no child, nothing but faces), `PhotoSubject` has its golden, and the five
      tracks are the app's uncompressed assets with their catalog, read in place; the faces of drawn photos and a film
      made with each track read back on the emulator, the analyzer measured on the Galaxy A32 (ADR-0121). No screen.
    - ✅ 4.4a, the film's renderer: a Saga becomes a film file, its cards drawn on `Canvas` from the tokens, which now
      hold the film's ratios, with a scrim chosen for Android's blending, the opening's family drawn still by the hero
      art, the photos looked at one clip ahead; the glides, the music's fade and the camera are rules with goldens on
      both platforms, and no photo is rated; cards and films read back in Greek and English on the emulator, a whole
      film measured on the Galaxy A32 (ADR-0122). No screen.
    - ✅ 4.4b, the film sheet: home's offer for a birthday or a world grown out of and the timeline's "Make a film"
      open one sheet over the tabs, where the dad chooses the child, the period, the format, the music (heard first)
      and the dates, makes the film and watches it with the platform's player; "Share" through Android's share sheet
      and the app's one file provider, "Save to gallery" into `Movies/DadSaga` with no permission; the film stops when
      the app leaves, as on iOS, and is deleted on closing and at launch; both privacy pages checked and unchanged
      (ADR-0123). Android's Phase 4 done.
    - ✅ 5.1, the Play release prepared: `docs/RELEASE-android.md`'s Production section (closed testing, which the
      organization account isn't required to run; what the first production release freezes and how each is checked;
      one AAB from internal through closed testing to production; the staged rollout of updates and when to halt; the
      tag, its GitHub Release and the merge back), a film made, shared and saved on
      the A32 (2026-12-11) ticked; the Play listing's eight phone screenshots in each language and its feature graphic, drawn by
      `Tools/PlayListing/` from the demo saga the debug build saves; the listing's texts with the film's gallery and
      sharing; the Data safety answers to enter; the support pages' film step naming "Save to gallery" and "Share".
    - 5.2, the Play release, by the owner: the upload key, the first internal testing build, the A32's remaining film
      checks (sharing per app, TalkBack), the listing and Data safety in the Console, a closed test, then production
      (`docs/RELEASE-android.md`).
  - ✅ The looks of 1.1 stored on Android, as on iOS: Room's version 2 migrating the store 1.0 wrote, format 2 of the
    copy written only for a look 1.0 didn't have, both formats read (ADR-0131 §4, §5).
  - ✅ The looks of 1.1 named and offered to the dad on "Your hero", on both apps: the names of his and the child's
    options in `appearance.json`, and a glasses menu that follows the hero (ADR-0131 §3, §8).
  - ✅ A child's look chosen on "My family", on iOS: a row on a born child's card, closed at first, saved with the
    page's Save (ADR-0131 §2, §8). Android's follows; no screen there offers it yet.
  - The fold postures on Android, after Android 1.0.
- iCloud sync and partner co-op, iOS only, after Android 1.0: the co-op version, ADR-0065's PR 5 (CloudKit) and PR 6
  (the iCloud and sharing screens), on the sync core 1.0 already carries (ADR-0067)
- AI quest suggestions, New Game+
- Worlds for ages 6+: drafted and parked. The JSON texts were added in `3b0f712` and removed in `61e0aef`; the plan
  (`docs/content-plan-6-plus.md`) is in git history up to `61e0aef`.
