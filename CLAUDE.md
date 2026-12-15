# DadSaga

An iOS app for new dads, heading for the App Store (FAFOUTIS BROTHERS E.E.), and a portfolio piece. The native Android
client is in `android/`, checked against the Swift core through `contract/` (ADR-0083, ADR-0084).
Replies to the owner are in Greek.

## Commands (Done = green)
Each platform's commands are in a rule that loads with its files (ADR-0083 §8): iOS (`App`, `Widget`, `UITests`,
`SnapshotTests`, `Packages`, `Tools`, `project.yml`, `.swiftlint.yml`) in `.claude/rules/ios.md`, with the note on the
paused snapshots and accessibility audit; Android (`android/`) in `.claude/rules/android.md`, with `android-device.md`
and `android-build.md`. Before calling a change done, read the rule of each platform it touches and run its commands.

## Rules that aren't in the code
- The product rules in [ADR-0006](docs/adr/0006-no-pressure-game-design.md) are non-negotiable: XP for the dad's actions
  only, no penalties, no streaks, no milestone deadlines.
- Game content is JSON in `Packages/DadSagaKit/Sources/Data/Resources`, in `el` and `en`, never hardcoded in Swift.
- A new feature goes Domain → Application (use case protocol + `Default…`) → Data → Presentation (ViewModel,
  ViewState, View) → `App/DI/AppContainer.swift` ([ADR-0007](docs/adr/0007-clean-architecture.md)).
- Read [the architecture map](docs/ARCHITECTURE.md) first, then the [ADR index](docs/adr/README.md), before a feature or
  design question. A significant decision is a new ADR:
  accepted ones aren't rewritten but superseded; add its one-line index row and its number (and sections) under
  "Changed by" on any ADR it changes.
- A change in what either app handles always changes its declarations in the same PR: on iOS (a stored field, a
  framework or SDK, an Info.plist key, a required-reason API; ADR-0051) the privacy manifests, on Android (a stored
  field, library, permission or manifest component; ADR-0083 §7) the merged-manifest allow-list and
  `docs/play/data-safety.md`. Both privacy pages (`web/privacy`, `web/el/privacy`) change with it only when something
  they say stops being true or complete (ADR-0115). Releases follow `docs/RELEASE.md`.

## Engineering habits
- Subtract before you add: when new code covers an old path, delete the old path in the same change.
- Fix root causes: reproduce the bug in a test first, then fix the cause. A guard that hides the symptom is not a fix.
- Redesign, don't bolt on: for a new requirement, ask what you would have built had it been there from the start.

## Subagents
- `architect` plans first for a change across layers or one touching persistence, sync, media or the film; a one-layer
  change (a UI tweak, copy) skips the plan. For an Android port of something iOS has, call it with `model: sonnet` and a
  brief that names Android as the target, the Swift files to port and the ADRs, so it doesn't search for them.
- `reviewer` checks every PR before it is opened, small ones too. `reviewer-android` does the same for a PR touching
  `android/`, `contract/` or `docs/play/`; a PR entirely under `android/` or `docs/play/` gets it alone, any other it
  reads gets both (`contract/` too: the Swift tests write it). Both run on Opus; a PR touching persistence, migrations,
  sync or the film (on Android also the database, `StoredSaga` and its copy, `MediaCodec`) gets `model: fable`.
- One full review per PR. The re-review of its fixes (either reviewer) runs with `model: sonnet`, or Fable if the full
  review did, and its brief gives the last reviewed commit so it reads only `git diff <that commit>..HEAD`. Stop when
  only nits are left: nits don't start another round.
- `ui-check` (simulator, the iPhone Duo for the fold) and `ui-check-android` (emulator) draw every UI change before it
  is done and report only what they saw. The brief names the screen, how to reach it, and only the states the change
  touches (fold for layout, dark for colour, English for text length); a re-check names only what the fix changed.
  The main session never opens their screenshots: the paths are for the owner; a question goes back to the subagent.
- A brief names the ADRs that apply (the subagent reads no others); after an `architect` plan, they are the
  `ADRs that apply:` line of `.claude/plans/<branch>.md`, so no one searches the index again. It asks for a short
  report: findings, decisions and paths, without restating the brief, plan or diff.
- A fix that fails twice: stop and hand it to `fable-hard`. Fable is used normally (Max plan).
- `content` writes the cards; `fact-check` checks every card with health or safety information before the PR.

## Tokens
Everything in the main session's context is paid for again on every later call. For the main session
(`architect` and the reviewers still read whole ADRs and diffs):
- Read a file in ranges of at most ~80 lines after `grep -n`; never `cat` a whole ADR, `index.html` or generated file.
- Cut every command whose output is long or unknown: `| tail`, `| head`, `grep -m`, `-q`, `--stat | tail`.
- A question one search or one read answers is answered here, not by a subagent.
- Never stop to ask the owner for `/compact`: automatic compaction handles a full context. Write the plan down
  (the ADR, or `.claude/plans/<branch>.md`, which git ignores) so nothing depends on the conversation.
- A coordinator session lasts one day; the next starts fresh from the memory's `current-state`, kept current.
- The claude.ai connectors and the plugins and skills this project doesn't use are off in `.claude/settings.json`
  (`env`, `enabledPlugins`, `skillOverrides`); the owner turns a connector on per session from the connectors menu;
  a plugin or skill that becomes useful is turned back on in that file.

## Git
Gitflow ([ADR-0009](docs/adr/0009-gitflow.md), as [ADR-0083](docs/adr/0083-one-repository-two-apps.md) changes it):
`feature/<name>` (Android: `feature/android-<name>`) from `develop`, PR back into `develop`. No `main`: each app
releases from `release/<platform>/<version>`, tagged `<platform>/v<version>` (`docs/RELEASE.md`).
- Until both stores approve 1.0, read `feature/1.1` for `develop`: branches start from it, PRs go into it, and a
  reviewer's brief names it as the base ([ADR-0134](docs/adr/0134-work-after-1-0-gathers-on-one-branch.md)).
- Work touching the same files goes in one PR (e.g. the data model in one, all its UI in the next); past that, keep
  PRs small, each with its own review.
- One session per PR. Once its PR is opened, work for another PR is offered as a new session; only that PR's review
  fixes and failing checks stay.
- Alone in the repository: a feature branch in the main checkout, no worktree. Several sessions at once: each in its own
  worktree, never in another session's checkout.
- No "Generated with Claude Code" line in PR descriptions, no "Co-Authored-By: Claude" trailer in commits.
- Turn on Auto-fix for every PR as soon as it is opened, without asking.
