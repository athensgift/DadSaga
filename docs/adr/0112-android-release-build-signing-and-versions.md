# ADR-0112: Android's release build is shrunk by R8, signed on the Mac with an upload key read from outside the repository, and each AAB sent to Play has its own versionCode, raised on a release branch

**Status:** Proposed (2026-12-09). It fills in ADR-0084 §9's "Releases" for the first build on Play's internal testing
track, and adds to ADR-0083 §2 the release branch of a testing build, which merges back with no tag; it changes no rule
of ADR-0083 §2 or §3.

## Context
- All of Android's MVP screens are on `develop` (Phase 2). The owner wants a build on Play's internal testing track,
  to install on their own phone and share with testers.
- `android/app/build.gradle.kts` had no release block: no R8, no signing. versionName `0.1.0` and versionCode `1` were
  set, never used.
- ADR-0084 §9 already says: the AAB is built and signed on the Mac with the upload key, Play App Signing holds the app's
  key, CI holds no keys, versionName is the shared `major.minor` with Android's own patch, versionCode only goes up,
  builds go to internal, then closed testing, then production. ADR-0083 §2: the version and build number change on a
  release branch only.
- Play refuses an AAB whose versionCode it has already seen, on any track. Internal testing builds use them up too.

## Decision
### 1. R8
- The release build runs R8 (`isMinifyEnabled`) with `proguard-android-optimize.txt` and the resource shrinker
  (`isShrinkResources`).
- **No keep rules of the app's own.** Every library brings its own (Room's generated code, AndroidX, the coroutines,
  `sqlite-bundled`'s native methods). Nothing in the app reaches a class by name: the JSON readers are written by hand
  (no serialization plugin), and the game content is Java resources read through the class loader, which R8 keeps.
- A rule is added only for a crash seen in a release build, with a comment naming it.
- **No language splits** (`bundle.language.enableSplit = false`): the dad picks the app's language in Settings
  (ADR-0109 §5), and on an English phone Play would have to fetch the Greek split after the change, or never. Two
  languages cost little.
- Checked on 2026-12-09 on `spike36` with the release APK: onboarding, a quest with a note and a title, the timeline,
  the map, a copy made, saved and imported back, the language set to Greek and the appearance to dark, a cold start
  reading both back. No crash. Not walked: a photo, a first and the film; the checklist walks them for every build.
  Every native library is 16 KB aligned (`zipalign -c -P 16`).
- The mapping file goes into the AAB (`BUNDLE-METADATA`), so Play shows readable stack traces with no extra upload.

### 2. The upload key
- **Play App Signing** holds the app's signing key; the owner keeps only the upload key, which Play can reset if it is
  lost.
- The owner makes it once with `keytool` (PKCS12, RSA 4096, 10,000 days), outside the repository, and types the
  password themselves. `docs/RELEASE-android.md` has the commands.
- **The build reads it from outside git:** the keystore's path (`storeFile`) and alias (`keyAlias`) from
  `android/keystore.properties`, git-ignored, or from `DADSAGA_UPLOAD_KEYSTORE` and `DADSAGA_UPLOAD_KEY_ALIAS`; the
  password from `DADSAGA_UPLOAD_KEYSTORE_PASSWORD` only, which the owner fills from the macOS Keychain in the shell that
  builds. A PKCS12 keystore has one password for the store and the key.
- Without all three the release is built **unsigned**: CI's `bundleRelease` and `check` need no key. When part of the
  key is named and a release task was asked for, the build warns. An empty value counts as missing.
  `.gitignore` also refuses `*.jks` and `*.keystore` anywhere.

### 3. Versions
- **versionName** is `major.minor.patch`: the shared `major.minor` (ADR-0083 §3) and Android's own patch. Builds sent
  to testing before Android's first production release keep `0.1.0`; their versionCode tells them apart.
- **versionCode** is a plain integer in `android/app/build.gradle.kts`, one per AAB sent to Play, on any track; it only
  goes up.
- **Every AAB sent to Play, internal testing included, is built from a `release/android/<version>` branch**, where
  versionCode is raised (ADR-0083 §2 as it stands). The branch merges back into `develop` through a pull request, so
  each versionCode Play has seen is a commit in `develop`'s history. The tag `android/v<version>` stays for the
  production rollout. The first build is `release/android/0.1.0`, as committed: `0.1.0` (1). Testing builds reuse
  that name, so the next is cut only once the previous branch has merged back and been deleted; a branch with no
  commit of its own is only deleted. This is the one case ADR-0083 §2 didn't describe: a release branch that merges
  back with no tag. iOS keeps its release branch open until a build is released (`docs/RELEASE.md`); Android's testing
  branches close after each upload, so `develop` never waits on one.
- On that branch `contract-pending.json` must be empty (ADR-0083 §6), as for any Android release.

## Rejected
- **A versionCode computed at build time** (a timestamp, the commit count): no commit says which build Play has, and
  the commit count differs between branches.
- **Raising versionCode on `develop` for testing builds:** it breaks ADR-0083 §2's "on a release branch only" and puts
  a one-line pull request in the way of every Phase 3 merge.
- **The passwords in `keystore.properties`:** a plain-text secret on disk, one `git add -f` from the repository.
- **Keys in CI:** ADR-0084 §9 keeps them off it.
- **Debug-signed builds for testers:** Play takes only release-signed AABs, and testers would miss what R8 changes.

## Consequences
- `docs/RELEASE-android.md` is written now, up to internal testing; the production steps stay a stub for Phase 5.
- CI's `android-release-build` (ADR-0084 §9: `bundleRelease` unsigned, the 16 KB alignment) is not in `ci.yml` yet; it
  is its own pull request.
- A release-only crash from R8 shows only in a release build: each release branch's checklist installs the signed
  release build (`:app:installRelease`, the same variant as the AAB) on the emulator and walks the main paths before
  uploading.
