# ADR-0127: Android's release gates: the pending list on hotfix branches and on the signed bundle, `android-release-build` in CI, the candidate's instrumented tests

**Status:** Proposed (2026-12-13). It changes **ADR-0083** §6 (the gate: hotfix branches and the bundle itself) and
**ADR-0112** §3 (where the AAB's pending-list check runs). It puts ADR-0084 §9's `android-release-build` into
`ci.yml`, as ADR-0083 §5 already lists it.

## Context
The architecture audit of 2026-12-12 (S8, S9, S22) found three holes between Android's release rules and what runs:
- ADR-0083 §6's gate matched only `release/android/`. A `hotfix/android/<version>` branch (`docs/RELEASE.md`) shipped
  ungated. And the AAB Play gets is built on the Mac (ADR-0112 §2), where no `GITHUB_REF` is set, so the gate stopped
  the branch in CI but not the bundle. For the bundle itself it was a checklist line.
- ADR-0084 §9's `android-release-build` was not in `ci.yml` (ADR-0112's Consequences). R8 and the resource shrinker
  run only in the release variant, so a release-only break showed first on the Mac.
- CI runs `./gradlew check`, which only compiles the instrumented tests. The copy on the device, the photo codec, EXIF,
  the face detector, the film's read-back, renderer and save, the strings' read-back and the widget run only when a pull
  request touches them (`.claude/rules/android-device.md`). The candidate ran none of them.

## Decision
### 1. The pending list gates every Android build that can ship
- **Branches:** `ContractPending.isAndroidRelease` is true for a push to, or a pull request from, `release/android/` and
  `hotfix/android/`. The root `checkContractPending` (in `check`) fails there while `android/contract-pending.json`
  isn't `[]`.
- **The bundle:** `:app:checkContractPendingForRelease` runs before `packageReleaseBundle` and `bundleRelease`. It fails
  on a non-empty list when the release build type is signed with the upload key, or when CI builds for a release or
  hotfix ref. A refused bundle is never written.
- An unsigned bundle on `develop` or a feature branch isn't gated: a pending list is allowed there (ADR-0083 §6).

### 2. `android-release-build`
- It builds `:app:bundleRelease` unsigned on `ubuntu-latest`, with the JDK and Gradle setup of `android-tests`.
- Then every ELF `LOAD` segment of the bundle's arm64-v8a and x86_64 `.so` files must be aligned to at least 16 KB
  (0x4000). Play's 16 KB rule covers only 64-bit libraries, and Play aligns the zip entries of the APKs it builds.
- The step fails when the bundle is missing, when it holds no library (the bundled SQLite is native, so none means the
  bundle wasn't read), or when a library has no `LOAD` segment.
- It runs on pushes to `develop`, `release/android/**` and `hotfix/android/**`, not on pull requests, and it isn't a
  required check, like iOS's `release-build` (ADR-0083 §5).

### 3. The candidate runs the instrumented tests
`docs/RELEASE-android.md`'s "The release candidate" runs `connectedDebugAndroidTest` on `:data`, `:filmkit`,
`:presentation`, `:app`, `:widget`, `:designsystem` and `:heroart` on the candidate's commit, with only `spike36`
connected. The measurements skip themselves. A failure starts the candidate over with the fix.

## Rejected
- **Gating every `bundleRelease`:** `develop` may hold a pending list, and CI's unsigned build there would fail for
  nothing.
- **Instrumented tests in CI:** an emulator job is slow and flaky on hosted runners. Once per candidate catches what a
  pull request that didn't touch the code missed.
- **Checking the 32-bit libraries too:** Play doesn't require it. A future 4 KB 32-bit library would fail the job for
  nothing.

## Consequences
- The Mac can't build a signed AAB while a golden is pending; the checklist's line for it is gone.
- A Gradle TestKit test of the wiring would need a whole Android project; the signed path was checked by hand
  (2026-12-13): dummy upload-key variables and a non-empty list fail `:app:checkContractPendingForRelease`, and
  without them it passes.
