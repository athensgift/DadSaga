---
paths:
  - "App/**"
  - "Widget/**"
  - "UITests/**"
  - "SnapshotTests/**"
  - "Packages/**"
  - "Tools/**"
  - "project.yml"
  - ".swiftlint.yml"
---
# iOS: commands (Done = green)
```bash
swiftlint --strict
(cd Packages/DadSagaKit && mkdir -p .build && log=.build/tests.log; xcrun swift test --build-system swiftbuild > $log 2>&1; code=$?
  grep -E "^/.*error:|^error:|✘|Test run with" $log; exit $code)
xcodegen generate && xcodebuild build -quiet -project DadSaga.xcodeproj -scheme DadSaga \
  -destination 'generic/platform=iOS Simulator' CODE_SIGNING_ALLOWED=NO
```
- A hook (`.claude/hooks/lint-changed.sh`) runs SwiftLint on every Swift file Claude edits; `swiftlint --strict`
  over the whole tree still runs before the PR.
- Green tests: exit status 0 and nine "Test run with" lines, one per test target, all passed.
- Keep command output out of the context: `xcodebuild` always with `-quiet`, tests filtered to failures and the summary
  as above. Read the full log only when the filtered one doesn't explain a failure.
- `xcrun swift`, never plain `swift`: the one in `PATH` is swiftly's toolchain, which doesn't build the package.
- One suite: `xcrun swift test --build-system swiftbuild --filter DeepLinkTests` (from `Packages/DadSagaKit`).
- **Paused until the big features are done** (owner, 2026-11-20): screen snapshots and the accessibility audit are not
  run during development. Once the work is close to final, run both, re-record the snapshots and look at every image,
  and offer to put the snapshots in CI (that needs a new ADR: ADR-0034 runs them on the Mac). Until then, `ui-check`
  drawing a UI change in the simulator is its only check.
  - Screen snapshots: `xcodebuild test -project DadSaga.xcodeproj -scheme DadSagaSnapshots -destination 'platform=iOS Simulator,name=iPhone 17,OS=27.2'`.
    A deliberate change: delete its images in `SnapshotTests/__Snapshots__`, run twice (record, then check).
  - Accessibility audit of the main screens (UI test, about five minutes):
    `xcodebuild test -project DadSaga.xcodeproj -scheme DadSaga -destination 'platform=iOS Simulator,name=iPhone 17,OS=27.2' -only-testing:DadSagaUITests`
- While iterating, run only the suite you're changing (`--filter`); run the whole package once before the PR.
- `DadSaga.xcodeproj`, `Info.plist` and the entitlements are generated: change `project.yml`, then `xcodegen generate`.
- Android's icon is made from `App/Resources/AppIcon.icon`: after changing it, draw Play's again and run Android's checks
  (`docs/play/listing/README.md`, "The icon").
