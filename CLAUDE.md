# DadSaga

An iOS app for new dads, heading for the App Store (FAFOUTIS BROTHERS E.E.), and a portfolio piece. A native Android
client is starting in `android/`, in this repository, checked against the Swift core through `contract/` (ADR-0083,
ADR-0084).
Replies to the owner are in Greek.

## Commands (Done = green)
Each platform's commands are in a rule that loads when one of its files is read (ADR-0083 §8):
- iOS (`App`, `Widget`, `UITests`, `SnapshotTests`, `Packages`, `Tools`, `project.yml`, `.swiftlint.yml`):
  `.claude/rules/ios.md`. It also holds the note on the paused screen snapshots and accessibility audit.
- Android (`android/`): `.claude/rules/android.md`, which comes with Android's first PR.

Before calling a change done, read the rule of each platform it touches and run its commands.

## Rules that aren't in the code
- The product rules in [ADR-0006](docs/adr/0006-no-pressure-game-design.md) are non-negotiable: XP for the dad's actions
  only, no penalties, no streaks, no milestone deadlines.
- Game content is JSON in `Packages/DadSagaKit/Sources/Data/Resources`, in `el` and `en`. Never hardcode it in Swift.
- A new feature goes Domain → Application (use case protocol + `Default…`) → Data → Presentation (ViewModel + ViewState +
  View) → `App/DI/AppContainer.swift` ([ADR-0007](docs/adr/0007-clean-architecture.md)).
- Before a feature or a design question, check the [ADR index](docs/adr/README.md) for the ADRs on that topic.
- Record a significant decision as a new ADR in `docs/adr/`. Accepted ADRs aren't rewritten; a new one supersedes them.
  Add its row to the index, and note it under "Changed by" on any ADR it changes.
- A change in what the app handles (a stored field, a framework or SDK, an Info.plist key, a required-reason API)
  changes the privacy manifests and both privacy pages (`web/privacy`, `web/el/privacy`) in the same PR (ADR-0051).
  On Android the same holds from its first PR (ADR-0083 §7): a stored field, a library, a permission or a manifest
  component changes the merged-manifest allow-list, `docs/play/data-safety.md` and both privacy pages.
  Releases follow `docs/RELEASE.md`.

## Engineering habits
- Subtract before you add: when new code covers an old path, delete the old path in the same change.
- Fix root causes: reproduce the bug in a test first, then fix the cause. A guard that hides the symptom is not a fix.
- Redesign, don't bolt on: for a new requirement, ask what you would have built had it been there from the start.

## Subagents
- A change across layers, or one touching persistence, sync, media or the film: `architect` plans first. A change in
  one layer only (a UI tweak, copy) skips the plan. For an Android port of something iOS already has, `architect`
  is called with `model: sonnet`; its brief says Android is the target and names the Swift files to port and the ADRs
  that apply, so it doesn't search for them.
- `reviewer` checks every PR before it is opened, small ones too: it finds the most. It runs on Opus; for a PR touching
  persistence, migrations, sync or the film, call it with `model: fable`.
- `reviewer-android` does the same for every PR touching `android/`, `contract/` or `docs/play/`. A PR whose every
  file is under `android/` or `docs/play/` gets `reviewer-android` alone; any other PR it reads gets both reviewers,
  `contract/` included, since the Swift tests write it (ADR-0083 §8). It runs on Opus too; for a PR touching
  persistence, migrations, sync or the film (on Android: the database, `StoredSaga` and the copy, `MediaCodec`), call
  it with `model: fable`.
- One full review per PR. After fixing its findings, a re-review gets only the fixes: give it the last reviewed commit
  so it reads `git diff <that commit>..HEAD`, not the whole branch. Stop when only nits are left; nits don't start
  another round.
- `ui-check` draws every UI change in the simulator before it is called done (the iPhone Duo for the fold), and reports
  only what it saw, so the screenshots stay out of the main session. Its brief names only the states the change
  touches (the fold only for layout, dark only for colour, English only when text length matters). A re-check after a
  fix names only the screen and state the fix changed, not the whole first brief again. The main session never opens
  its screenshots: the paths in its report are for the owner; a question about one goes back to the subagent.
- `ui-check-android` draws every Android UI change on the emulator, with the same kind of brief and the same rule.
- A subagent's brief names the ADRs that apply; it doesn't read the others.
- A subagent's brief asks for a short report: findings, decisions and paths, without restating the brief, the plan or
  the diff. Every line of it is paid for again on each later call of the main session.
- If a fix fails twice, stop and hand it to `fable-hard`. Fable is used normally (Max plan).
- `content` writes the cards; `fact-check` checks every card with health or safety information before the PR.

## Tokens
What enters the main session is paid for again on every later call (see Git). These rules are for the main session;
`architect` and the reviewers still read whole ADRs and diffs.
- Read only what you need: a file in ranges of at most ~80 lines (`sed -n`, `Read` with `limit`), `grep` with `-m` or
  `| head`, never a whole ADR, `index.html` or generated file with `cat`. Find the line with `grep -n` first.
- No screenshots opened by the main session (see `ui-check` above).
- `/compact` is the owner's to type. Stop and ask for it, in one line, once the plan is written down (the ADR, or
  `.claude/plans/<branch>.md`, which git ignores) and again once the first full build is green; carry on after it
  from the files and the branch. The ask gives the owner the line to type, naming what must survive:
  `/compact keep the plan, every decision and why, open review findings, failing tests with their errors, the files
  changed and the branch; drop tool output already acted on`.
- A coordinator session lasts one day: the next day starts a fresh one from the `coordinator-session` memory, which is
  kept current as the day goes.
- The claude.ai connectors (Notion, Gmail and the rest) are off in this project (`.claude/settings.json`). When one is
  needed, the owner turns it on for that session from the connectors menu. Plugins and skills this project never uses
  are off there too (`enabledPlugins`, `skillOverrides`); one that becomes useful is turned back on in the same file.

## Git
Gitflow ([ADR-0009](docs/adr/0009-gitflow.md), as [ADR-0083](docs/adr/0083-one-repository-two-apps.md) changes it):
`feature/<name>` from `develop`, PR back into `develop`. Android work is `feature/android-<name>`. There is no `main`:
each app releases from `release/<platform>/<version>` and is tagged `<platform>/v<version>` (`docs/RELEASE.md`).
- Work that touches the same files goes in one PR rather than several (e.g. the data model in one, all its UI in the next).
  Past that, keep PRs small: a feature can land in several PRs, each with its own review.
- One session per PR: start a new session for the next one rather than carrying a long history into it. Every message
  re-sends the whole history, so a session that keeps going after its PR is the most expensive way to work. Once a
  session's PR is opened, work for a different PR (a new feature, a cleanup, a CI change) is offered as a new session,
  not done here; only that PR's own review fixes and failing checks stay.
- Alone in the repository: a `feature/<name>` branch in the main checkout, no worktree.
- Several sessions at once: each works in its own git worktree, never in another session's checkout, which may switch
  branch under it.
- PR descriptions have no "Generated with Claude Code" line, and commits no "Co-Authored-By: Claude" trailer.
- Turn on Auto-fix for every PR as soon as it is opened, without asking.
