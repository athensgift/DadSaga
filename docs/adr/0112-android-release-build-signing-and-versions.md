# ADR-0112: Android's release build is shrunk by R8, signed on the Mac with an upload key read from outside the repository, and each AAB sent to Play has its own versionCode, raised on a release branch

**Status:** Proposed (2026-12-09). It fills in ADR-0084 §9's "Releases" for the first build on Play's internal testing
track, and adds to ADR-0083 §2 that every testing upload is built from the version's release branch too; it changes
no other rule of ADR-0083 §2 or §3. §3 also adds to ADR-0083 §6's gate the hotfix branches and the signed bundle. §3
changed on 2026-12-12, at the owner's word, before the first upload: no `0.1.0` builds; every build is a candidate for
the production release whose versionName it carries.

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
- **versionName** is `major.minor.patch`: the shared `major.minor` (ADR-0083 §3) and Android's own patch. A build sent
  to testing already carries the versionName of the production release it is a candidate for: Android's first upload
  is `1.0.0` (1), and its versionCode alone tells it from the next candidate. There are no `0.1.0` builds.
- **versionCode** is a plain integer in `android/app/build.gradle.kts`, one per AAB sent to Play, on any track; it only
  goes up.
- **Every AAB sent to Play, internal testing included, is built from a `release/android/<version>` branch**, where
  versionName is set and versionCode raised (ADR-0083 §2 as it stands). The branch stays open from its first upload
  until that version's production rollout, as iOS's does (`docs/RELEASE.md`): a fix found in testing is made on it,
  with versionCode raised, and uploaded again. It takes only fixes; later work on `develop` waits for the next
  version. It then gets the tag `android/v<version>` and merges back into `develop`
  through a pull request with a merge commit, so each versionCode Play has seen is a commit in `develop`'s history.
  The first is `release/android/1.0.0`, cut from `develop` at 3ee4a53e; its one commit sets `1.0.0` (1).
- On that branch `contract-pending.json` must be empty (ADR-0083 §6), as for any Android release. The AAB Play gets is
  built on the Mac, where no `GITHUB_REF` names the branch, so CI's gate alone wouldn't stop it: `bundleRelease` fails
  while the list isn't empty whenever the bundle is signed with the upload key, and whenever it is built on CI for a
  `release/android/**` or `hotfix/android/**` branch. This adds to ADR-0083 §6's gate the hotfix branches
  (`docs/RELEASE.md`) and the bundle itself.

## Rejected
- **A versionCode computed at build time** (a timestamp, the commit count): no commit says which build Play has, and
  the commit count differs between branches.
- **Raising versionCode on `develop` for testing builds:** it breaks ADR-0083 §2's "on a release branch only" and puts
  a one-line pull request in the way of every Phase 3 merge.
- **The passwords in `keystore.properties`:** a plain-text secret on disk, one `git add -f` from the repository.
- **Keys in CI:** ADR-0084 §9 keeps them off it.
- **Testing builds as `0.1.0` until the first production release** (this ADR's first §3): the owner, 2026-12-12,
  wanted the build testers run to be the one that ships, under the name it ships with; a candidate that fails is
  replaced by a higher versionCode of the same versionName, so `0.1.0` said nothing versionCode didn't.
- **Debug-signed builds for testers:** Play takes only release-signed AABs, and testers would miss what R8 changes.

## Consequences
- `docs/RELEASE-android.md` is written now, up to internal testing; the production steps were added in Phase 5.
- CI's `android-release-build` (ADR-0084 §9: `bundleRelease` unsigned, the 16 KB alignment of every `LOAD` segment of
  the bundle's `.so` files) runs on pushes to `develop`, `release/android/**` and `hotfix/android/**`, not as a
  required check (ADR-0083 §5).
- A release-only crash from R8 shows only in a release build: each release branch's checklist installs the signed
  release build (`:app:installRelease`, the same variant as the AAB) on the emulator and walks the main paths before
  uploading.
