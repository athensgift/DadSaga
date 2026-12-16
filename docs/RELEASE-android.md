# Releasing DadSaga for Android

The Android checklist that `docs/RELEASE.md` points to ([ADR-0084](adr/0084-android-native-client.md) §9). Branches,
tags and what a first release freezes are in `docs/RELEASE.md` and [ADR-0083](adr/0083-one-repository-two-apps.md);
the release build, the upload key and the version numbers in [ADR-0112](adr/0112-android-release-build-signing-and-versions.md).

The app is `app.dadsaga` in the Play Console of the organization account (FAFOUTIS BROTHERS E.E.). Builds go to
internal testing, then closed testing, then production.

The commands below run from the repository's root, in a shell that has the JDK and the Android SDK (on the owner's Mac:
`. /Volumes/LionDisk/Projects/DadSaga-planning/spike-swift-android/env.sh`).

## Once: the upload key
Play App Signing keeps the key that signs what phones install. The owner keeps only the **upload key**, which signs the
AAB sent to Play; if it is lost or leaks, Play can reset it (Test and release → App integrity → Play app signing →
"Request upload key reset"). It never goes in git, and CI never has it (ADR-0084 §9).

- [ ] Make it, outside the repository. `keytool` asks for the password twice: choose a long one and type it yourself.
  ```bash
  mkdir -p ~/.dadsaga && chmod 700 ~/.dadsaga
  keytool -genkeypair -v -storetype PKCS12 -keystore ~/.dadsaga/upload-key.jks -alias upload \
    -keyalg RSA -keysize 4096 -validity 10000 -dname "O=FAFOUTIS BROTHERS E.E., C=GR"
  chmod 600 ~/.dadsaga/upload-key.jks
  ```
- [ ] Keep the password in the Keychain (`-w` with no value asks for it), and a copy of the keystore and its password
      somewhere other than this Mac (the password manager).
  ```bash
  security add-generic-password -a "$USER" -s dadsaga-upload-key -w
  ```
- [ ] Tell the build where the key is: `android/keystore.properties`, which git ignores. It holds no password.
  ```properties
  storeFile=/Users/<you>/.dadsaga/upload-key.jks
  keyAlias=upload
  ```
  The path is absolute (a relative one is read from `android/`).
  (`DADSAGA_UPLOAD_KEYSTORE` and `DADSAGA_UPLOAD_KEY_ALIAS` in the environment do the same.)

## Once: the app in the Play Console
Done on 2026-12-01, kept here for a new account or a second app.
- [x] **Create app:** name DadSaga, default language English (United States), App, Free; the declarations
      (developer program policies, US export laws). The package name `app.dadsaga` is fixed by the first upload and
      can never change (ADR-0084 §2).
- [x] **Policy and programs → App content:**
  - **Privacy policy:** `https://dadsaga.app/privacy/` (the Greek page, `https://dadsaga.app/el/privacy/`, is linked
    from it and from the app's Settings, ADR-0109 §6).
  - **App access:** all of the app is available with no sign-in.
  - **Ads:** no ads.
  - **Content rating:** the IARC questionnaire, category "All Other App Types", every answer No. Result: Everyone,
    PEGI 3. Redo it when the app adds an in-app purchase.
  - **Target audience and content:** 18 and over only. Not designed for children: it is for fathers.
  - **Data safety:** the answers in [`docs/play/data-safety.md`](play/data-safety.md): no data collected or shared.
    Check them against that file's latest version before each release; a PR that changes them says so in its log.
  - **Health apps:** "Medical reference and education" only. Advertising ID: not used. Government app: no.
    Financial features: none.
- [x] **Store settings:** category Parenting; contact `dev@fadak.gr` and `https://dadsaga.app/`.
- **Store listing:** the texts and the graphics in [`docs/play/listing/`](play/listing/README.md), entered before
  production (its item in "Production" below); internal testing doesn't need them.

## Each build sent to Play
Every AAB sent to Play, internal testing included, is built from a release branch, and each has a versionCode Play
hasn't seen (ADR-0112 §3).
- [ ] The version's first build: cut `release/android/<version>` from `develop`, with `versionName` the version it is a
      candidate for (`docs/RELEASE.md`; Android 1.0 is `1.0.0`) and `versionCode` one above the last uploaded, in
      `android/app/build.gradle.kts`. A later build of the same version (a fix found in testing): the fix and a
      `versionCode` one higher, on the same branch. Commit and push: CI's `android-tests` runs `check` on the branch.
- [ ] Build and sign it, with the password from the Keychain in this shell only:
  ```bash
  export DADSAGA_UPLOAD_KEYSTORE_PASSWORD="$(security find-generic-password -a "$USER" -s dadsaga-upload-key -w)"
  (cd android && ./gradlew :app:bundleRelease)
  ```
  The AAB is `android/app/build/outputs/bundle/release/app-release.aab`. A signed bundle isn't built while
  `android/contract-pending.json` lists a golden (ADR-0127 §1): port it first. A warning that part of the upload key is
  missing means the AAB is unsigned and Play will refuse it.
- [ ] Check that the upload key signed it: the line must read `Owner: O=FAFOUTIS BROTHERS E.E., C=GR`, not
      `CN=Android Debug`, and "Not a signed jar file" means it is unsigned.
  ```bash
  keytool -printcert -jarfile android/app/build/outputs/bundle/release/app-release.aab | grep -m1 Owner
  ```
- [ ] Walk the release build on the emulator, since R8 changes only the release (ADR-0112 §1): install it with
      `(cd android && ./gradlew :app:installRelease)` (the password still set in that shell), then onboarding, a quest
      with a note and a photo, a first, the timeline, the film, Settings (language, appearance, export and import),
      start over. Then `adb uninstall app.dadsaga` and `unset DADSAGA_UPLOAD_KEYSTORE_PASSWORD`.
- [ ] **Before Android's first production release,** compare with the last uploaded build: the commit in its
      release name. The build "changes the store or the ids" if Room's schema (`android/data/schemas/`), the copy's format 1
      or a content id changed since then (ADR-0083 §4: they freeze only at the first production release). If it
      does, its release notes say, in Greek and English, to uninstall DadSaga before updating, that what was recorded
      in earlier builds isn't kept, and, for the copy, that older copies don't import. Play updates in place, so
      without this a tester would be stuck on the calm screen.
- [ ] **Before the first 1.1 build goes to any track,** do the first three steps of "What Android 1.1
      freezes". A tester may have 1.0's saga on the phone, so uninstalling is no way out: after that build, a change
      to the store is version 3 and to the copy format 3.
- [ ] Keep the AAB's `mapping.txt` (`android/app/build/outputs/mapping/release/`): the AAB carries it to Play too.

## Internal testing
- [ ] **Test and release → Testing → Internal testing → Create new release.**
  - The first time: Play App Signing is offered with a key Google makes. Accept it (the default).
  - Upload `app-release.aab`. Release name: `<versionName> (<versionCode>) <commit>`, the commit it was built from
    (`git rev-parse --short HEAD`), e.g. `1.0.0 (2) 1a2b3c4d`. Testers don't see it; the freeze's check below reads
    it. (`1.0.0` (1), named before this rule, was built from `dcb68720`.)
  - Release notes, `en-US` and `el-GR`, a line or two each, inside `<en-US>` and `<el-GR>` tags.
  - Next, read the warnings (none should be errors; "native debug symbols" for SQLite's prebuilt libraries is
    expected and harmless), then Save and publish. Internal testing has no review wait for
    most builds; it reaches testers within minutes.
- [ ] **Testers:** in the same track's Testers tab, the email list "Internal testers" (made on 2026-12-01 with the
      owner's addresses). Add a tester's Google account address to the list (up to 100), save, then send them the
      opt-in link ("Copy link") from that tab. Each opens it signed in with that address, accepts, and installs from
      the Play Store link on the same page.
- [ ] On the owner's phone (the Samsung A32): install from Play, open it, and check that Settings' Version says
      `<versionName>`.
- The branch stays open: it is tagged at the production rollout and merged back after it ("Tag, GitHub Release and merge
  back").

## Production
Android's first production release is Android 1.0 (ADR-0084 §9, ADR-0112). One AAB goes all the way: built from
`release/android/<version>`, sent to internal testing, promoted to closed testing, then to production, so what reaches
phones is what the testers ran. Each later production release follows the same steps, without the freeze.

### Before: what is already checked
The website (both languages, ADR-0031) has been written for both phones since 2026-12-11, the owner's choice before
Android is out: Google Play's badge, the film made "on your phone", TalkBack in the accessibility line, the support
answers' Android steps and the privacy pages' film section.
- [x] Every Android step and button name on the support pages (`web/support`, `web/el/support`) against the app:
      saving a copy (Settings › Export and import › Make a copy, then Save; Import data on the first screen and Choose a
      copy), the language (Settings › Language, chosen in the app), notifications (the phone's settings for the app) and
      the film (Make a film on the Timeline, Make the film on Home's offer, the music heard first, Dates in the film).
      Checked on 2026-12-11 on `spike36`; the film's step named iOS's button only, and now names Android's two, "Save to
      gallery" and "Share" (ADR-0123 §5, §6). Check again when a release changes one of those screens.
- [x] On the A32, with real photos (ADR-0123's Verification status): a whole film made from the sheet, shared and saved.
      The owner on 2026-12-11: "works fully".
- [ ] On the A32, what "works fully" doesn't say: the film shared to Messages, Drive and WhatsApp, each still reading it
      after the sheet is closed (if one can't, the film stays until the next launch and both privacy pages' "deleted
      when you close them" changes, ADR-0123 §7); saved and seen in the gallery; the screen kept on through the film;
      TalkBack on the sheet (the listing's "Before pasting" counts on it); the cards' scrim and the Greek line breaks
      over his photos (ADR-0122), and the faces' framing (ADR-0121).
- [x] The privacy pages' film section against Android's film: faces found by the platform's detector, no child/adult
      guess (ADR-0084). Checked with 4.4b (ADR-0123 §10): "finds faces, never whose they are" and the child-or-adult
      guess "on an iPhone" hold; nothing to change.
- [ ] **The store listing** (Store presence → Store listings): the texts, the icon, the feature graphic and the
      screenshots of [`docs/play/listing/`](play/listing/README.md), in English and Greek, checked against the build as
      its "Before pasting" says. Production needs them; internal testing doesn't.
- [ ] **Data safety** entered as the listing's README says ("Data safety: what to enter") and matching
      `docs/play/data-safety.md`'s latest version.

### The release candidate
- The candidate is the version's release branch, open since its first build (ADR-0112 §3): `versionName` the shared
  `major.minor` whose features Android has and patch 0 (ADR-0083 §3). Android 1.0's is `release/android/1.0.0`, first
  uploaded as `1.0.0` (1) on 2026-12-12.
- [ ] Check what the first production release freezes (below) on that branch.
- [ ] The instrumented tests on the candidate's commit, which CI doesn't run (`check` only compiles them): the copy on
      the device, the photo codec, EXIF, the face detector, the film's read-back, renderer and save, the strings, the
      widget, the components and the hero art. With only `spike36` connected (`.claude/rules/android-device.md`):
      ```bash
      (cd android && ./gradlew :data:connectedDebugAndroidTest :filmkit:connectedDebugAndroidTest \
        :presentation:connectedDebugAndroidTest :app:connectedDebugAndroidTest :widget:connectedDebugAndroidTest \
        :designsystem:connectedDebugAndroidTest :heroart:connectedDebugAndroidTest -q)
      ```
      Green, or the candidate starts over with the fix. The measurements skip themselves.
- The candidate is the last build sent to internal testing: that AAB is promoted, never built again. A fix found from
  here on is made on the release branch, with `versionCode` raised again, built and sent to internal testing as in
  "Each build sent to Play", and the candidate starts over. Only fixes go on the branch (ADR-0083 §2): later work on
  `develop` waits for the next version.

### What the first production release freezes
From Android's first production release, phones keep what they stored, so these stop changing in place (ADR-0083 §4).
Each is compared with the commit the last AAB sent to Play was built from, the one in its release name (Internal
testing; `dcb68720` for `1.0.0` (1)).
```bash
git fetch origin
last=<the commit in the last release's name>
```
- [ ] **Room's schema** (ADR-0088 §6): `android/data/schemas/app.dadsaga.data.persistence.DadSagaDatabase/1.json`. If
      `git diff "$last" HEAD -- android/data/schemas` shows a change, the release notes say to uninstall first (the step
      in "Each build sent to Play"). After the release, a change to a stored column is version 2 with a migration and
      a test that opens version 1, never a destructive fallback.
- [ ] **The copy's format 1** (ADR-0090 §8): the format's code in `android/data/src/main/kotlin/app/dadsaga/data/sagacopy`
      and its fixture `android/data/src/test/resources/sagacopy/v1/copy.zip`. `git diff "$last" HEAD --
      android/data/src/test/resources/sagacopy` empty, or the same note. After the release, a change to what a copy
      holds is format 2, and format 1 is read forever.
- [ ] **The content record** of `docs/RELEASE.md` ("Once, at the first store release of either app"): if the App
      Store's first release hasn't happened, this release is the first of either app, and its branch writes
      `ShippedContentIDs.json` and its test as that section says, before the promotion to production, from the content of
      the commit in the candidate's release name. The record is a Swift test fixture, not in the AAB, so its commit
      needs no new build; the tag still goes on the commit the AAB was built from. If it has, the record exists and its
      test passes in CI.
- [ ] **`android/contract-pending.json` is `[]`** on the release branch: every golden the Swift side recorded is
      ported. CI's `android-tests` fails on a release or hotfix branch otherwise, and `bundleRelease` fails on a signed
      bundle.
- [ ] **The freeze's tests** pass in CI on the release branch, their pinned values unchanged since 1.0.0:
      `StoreVersioningTests` pins schema 1's identity hash, `StoreV1FixtureTests` opens the store 1.0 wrote
      (`android/data/src/test/resources/store/v1/DadSaga.db`) and reads it back whole, `SagaCopyV1FixtureTests` pins
      `copy.zip`'s SHA-256 and that the writer still makes it, and `FrozenNamesTests` the names of ADR-0089 §8 and
      the reminder's file. A change to a pinned value is never a new pin: the store's is version 2 with a migration,
      the copy's format 2 with its own fixture, a name's a migration of the file.

### What Android 1.1 freezes
Room's version 2 and format 2 of the copy (ADR-0131 §4, §5), on `release/android/1.1.0`, with the first 1.1 build sent
to Play, on any track: it migrates a saga 1.0 recorded, with no way back.
- [ ] `android/data/schemas/app.dadsaga.data.persistence.DadSagaDatabase/2.json`: its identity pinned by a test as
      `1.json`'s is, and `android/data/src/test/resources/store/v2`, the store that build writes, with looks on the
      dad and the children, and its test.
- [ ] `android/data/src/test/resources/sagacopy/v2/copy.zip`: recorded again with that build, then never again.
- [ ] Every comment and line `git grep -n "1.1 build is sent to"` lists says it is frozen.
- [ ] On a phone, with the candidate: 1.0 from Play with a family, entries, photos and a widget, then updated
      to this build. The widget before the app is opened and after; everything there after; a copy made by 1.0
      imported. Before that update, or on a phone kept on 1.0: a copy made by 1.1 with no new look opens in 1.0, and
      one with a new look is refused as a newer version's, with nothing changed.

### Closed testing
Google's rule of a closed test with at least 12 testers opted in for 14 days in a row before production applies to
"personal accounts created after November 13, 2023" ([Google's page](https://support.google.com/googleplay/android-developer/answer/14151465),
read 2026-12-11). DadSaga's is an organization account, so Play's rule doesn't apply to it. ADR-0084 §9's closed test is
kept, with no minimum:
- [ ] **Test and release → Testing → Closed testing:** the track Play makes ("Closed testing - Alpha"); in its Testers
      tab, the email list "Internal testers" and anyone added for this test. Then, in Internal testing, **Promote
      release → Closed testing** for the candidate.
- [ ] The testers install it from the track's opt-in link and use it for a week of real days: a quest, a first with a
      photo, the timeline, a film, the reminder and the widget.

### The production release
- [ ] In Closed testing, **Promote release → Production**. Release notes `<en-US>` and `<el-GR>`. The first time,
      Countries / regions: every country (the listing is in English and Greek, and nothing is local).
- [ ] **The first release goes to 100%:** there is no earlier version for the others to keep, the closed test was its
      first stage, and the site's Play badge links to it. A later release starts at 10% (below).
- [ ] Next, read the warnings, then Save, and in Publishing overview **Send changes for review**.

### Staged rollout (updates)
Play's [staged rollouts](https://support.google.com/googleplay/android-developer/answer/6346149) (read 2026-12-11), for
app updates: the percentage never rises by itself. Raise it in Production → Releases → **Manage rollout → Update
rollout**.
- [ ] 10% once the review passes; then **25%, 50% and 100%**, each after at least two days with nothing below holding.
      Look each time at Quality → Android vitals (crashes and ANRs; Play gathers them from phones whose owners share
      diagnostics, nothing in the app) and the new ratings and reviews.
- [ ] **Halt** (Manage rollout → **Halt rollout**) on any of: a crash at launch or on a main screen; the calm screen on
      an update; a copy that doesn't import; a film that can't be made where it could; a crash or ANR rate in Android
      vitals marked above Play's bad-behaviour threshold. Halting stops the version reaching more phones; phones that
      have it keep it. The fix goes out on `hotfix/android/<version>` from the last tag (`docs/RELEASE.md`) with a
      higher versionCode, as a new release that replaces the halted one; a halted rollout is resumed only when what
      stopped it turns out to be harmless.
- [ ] The first release, at 100%, can be halted too
      ([Google's page](https://support.google.com/googleplay/android-developer/answer/16285429), not read here: read it
      when it is needed). Halted, it can't be installed by anyone new until a fixed release, so the bar is higher: a crash
      at launch, data lost or the calm screen for every update.

### Tag, GitHub Release and merge back
- [ ] When the production rollout starts (ADR-0083 §2): tag the commit the AAB was built from (the one in its release name;
      `dcb68720` for `1.0.0` (1)) on the release branch and push it. A tag is never moved or deleted.
  ```bash
  git tag -a android/v<version> <commit> -m "DadSaga for Android <version> (<versionCode>)"
  git push origin android/v<version>
  ```
- [ ] Make its GitHub Release, with the release notes in English and Greek and no file attached (the AAB and its
      `mapping.txt` stay with the owner and Play):
  ```bash
  gh release create android/v<version> --verify-tag --title "DadSaga for Android <version>" --notes-file <notes.md>
  ```
- [ ] Merge `release/android/<version>` into `develop` through a PR, with a merge commit (never squashed or rebased, so
      the tagged commit stays in `develop`'s history), and delete the branch. For 1.0.0 it goes through `feature/1.1`
      instead, once both stores have approved (ADR-0134 §3).
- [ ] `docs/ROADMAP.md`: Android 1.0 released, with the date.
