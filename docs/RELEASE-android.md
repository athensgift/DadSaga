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
- [ ] **Store listing:** the text and icon in [`docs/play/listing/`](play/listing/README.md); the feature graphic
      and phone screenshots, which internal testing doesn't need.

## Each build sent to Play
Every AAB sent to Play, internal testing included, is built from a release branch, and each has a versionCode Play
hasn't seen (ADR-0112 §3).
- [ ] `android/contract-pending.json` is `[]` on `develop`.
- [ ] The previous build's release branch has merged back and been deleted: testing builds reuse the name
      `release/android/0.1.0`.
- [ ] Cut `release/android/<version>` from `develop`. On it, raise `versionCode` in `android/app/build.gradle.kts` by
      one (the first build, `0.1.0` (1), needs no change); `versionName` stays `0.1.0` until Android's first
      production release, then follows `docs/RELEASE.md`. Commit and push: CI's `android-tests` runs `check` on the
      branch.
- [ ] Build and sign it, with the password from the Keychain in this shell only:
  ```bash
  export DADSAGA_UPLOAD_KEYSTORE_PASSWORD="$(security find-generic-password -a "$USER" -s dadsaga-upload-key -w)"
  (cd android && ./gradlew :app:bundleRelease)
  ```
  The AAB is `android/app/build/outputs/bundle/release/app-release.aab`. A warning that part of the upload key is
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
- [ ] **Before Android's first production release,** compare with the last uploaded build: its release branch's
      commit. The build "changes the store or the ids" if Room's schema (`android/data/schemas/`), the copy's format 1
      or a content id changed since then (ADR-0083 §4: they freeze only at the first production release). If it
      does, its release notes say, in Greek and English, to uninstall DadSaga before updating, that what was recorded
      in earlier builds isn't kept, and, for the copy, that older copies don't import. Play updates in place, so
      without this a tester would be stuck on the calm screen.
- [ ] Keep the AAB's `mapping.txt` (`android/app/build/outputs/mapping/release/`): the AAB carries it to Play too.

## Internal testing
- [ ] **Test and release → Testing → Internal testing → Create new release.**
  - The first time: Play App Signing is offered with a key Google makes. Accept it (the default).
  - Upload `app-release.aab`. Release name: `<versionName> (<versionCode>)`, e.g. `0.1.0 (1)`.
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
- [ ] Merge `release/android/<version>` back into `develop` through a PR, with a merge commit, and delete the branch.
      A branch with no commit of its own (the first build) is only deleted. No tag: that waits for production.

## Production (Phase 5)
To be written in Phase 5 (ADR-0084 §9): closed testing, the store listing's graphics, what Android's first production
release freezes (Room's schema, the copy's format 1, the content record of `docs/RELEASE.md`), the staged rollout, the
tag `android/v<version>` and its GitHub Release.

Already known for it: the website (both languages, ADR-0031) has been written for both phones since 2026-12-11, the
owner's choice before Android is out: Google Play's badge, the film made "on your phone", TalkBack in the
accessibility line, the support answers' Android steps and the privacy pages' film section.
- [ ] Check every Android step and button name on the support pages (`web/support`, `web/el/support`) against the
      released app: saving a copy, the language, notifications, and keeping a film ("tap Share or save while it
      plays and save it to your photos, or send it to someone"). Android's film has two buttons under it, "Share" and
      "Save to gallery" (ADR-0123 §5, §6), which the step should name.
- [ ] On the A32, with real photos (ADR-0123's Verification status): a whole film from the sheet; shared to Messages,
      Drive and WhatsApp, each still reading it after the sheet is closed (if one can't, the film stays until the next
      launch and both privacy pages' "deleted when you close them" changes, ADR-0123 §7); saved and seen in the
      gallery; the screen kept on through the film; TalkBack on the sheet; the cards' scrim and the Greek line breaks
      over his photos (ADR-0122), and the faces' framing (ADR-0121).
- [x] Check the privacy pages' film section against Android's film: faces found by the platform's detector, no
      child/adult guess (ADR-0084). Checked with 4.4b (ADR-0123 §10): "finds faces, never whose they are" and the
      child-or-adult guess "on an iPhone" hold; nothing to change.
